package rap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.util.Misc;

/** Works out whether the player can open a channel right now, and to where. */
class RadioRange {

	static class Result {
		/** Player is in range of a relay (or relays are not required). */
		boolean inRange;
		/** Name of the relay/system carrying the signal, for flavour text. May be null. */
		String via;
		/** Market entities that can be hailed, nearest first. */
		List<SectorEntityToken> targets = new ArrayList<SectorEntityToken>();
	}

	static Result compute() {
		Result r = new Result();
		final CampaignFleetAPI fleet = Global.getSector().getPlayerFleet();
		if (fleet == null) return r;

		boolean requireRelay = RAPConfig.requireRelay();
		boolean networkWide = RAPConfig.networkWide();
		float rangeLY = RAPConfig.hyperspaceRangeLY();

		final LocationAPI here = fleet.getContainingLocation();
		boolean inHyper = fleet.isInHyperspace();

		// every location that has a working relay, and the ones we can reach directly
		Set<LocationAPI> relayLocs = new HashSet<LocationAPI>();
		Set<LocationAPI> direct = new HashSet<LocationAPI>();
		float bestDist = Float.MAX_VALUE;

		if (requireRelay) {
			for (SectorEntityToken relay : Global.getSector().getCustomEntitiesWithTag(Tags.COMM_RELAY)) {
				if (relay.getMemoryWithoutUpdate().getBoolean(MemFlags.OBJECTIVE_NON_FUNCTIONAL)) continue;
				LocationAPI loc = relay.getContainingLocation();
				if (loc == null) continue;
				relayLocs.add(loc);

				if (loc == here && !inHyper) {
					r.inRange = true;
					direct.add(loc);
					if (bestDist > 0f) { bestDist = 0f; r.via = relay.getName(); }
				} else if (inHyper) {
					float d = Misc.getDistanceLY(fleet.getLocationInHyperspace(), relay.getLocationInHyperspace());
					if (d <= rangeLY) {
						r.inRange = true;
						if (!loc.isHyperspace()) direct.add(loc);
						if (d < bestDist) {
							bestDist = d;
							r.via = loc.isHyperspace() ? relay.getName() : loc.getNameWithLowercaseType();
						}
					}
				}
			}
			// vanilla's own idea of "in relay range" also counts
			if (!r.inRange && Global.getSector().getIntelManager().isPlayerInRangeOfCommRelay()) {
				r.inRange = true;
			}
			if (r.inRange && !inHyper && here != null) direct.add(here);
		} else {
			r.inRange = true;
		}

		if (!r.inRange) return r;

		for (MarketAPI market : markets()) {
			if (!eligible(market)) continue;
			SectorEntityToken entity = market.getPrimaryEntity();
			LocationAPI loc = entity.getContainingLocation();
			if (requireRelay) {
				boolean ok = direct.contains(loc) || (networkWide && relayLocs.contains(loc));
				if (!ok) continue;
			}
			r.targets.add(entity);
		}

		Collections.sort(r.targets, new Comparator<SectorEntityToken>() {
			public int compare(SectorEntityToken a, SectorEntityToken b) {
				return Float.compare(sortKey(a, fleet, here), sortKey(b, fleet, here));
			}
		});
		return r;
	}

	private static float sortKey(SectorEntityToken e, CampaignFleetAPI fleet, LocationAPI here) {
		if (e.getContainingLocation() == here) {
			// same location: order by in-system distance, always ahead of everything else
			return -1f / (1f + Misc.getDistance(fleet.getLocation(), e.getLocation()));
		}
		return Misc.getDistanceLY(fleet.getLocationInHyperspace(), e.getLocationInHyperspace());
	}

	private static Result cached = null;
	private static long cachedAt = 0L;
	private static final long CACHE_NANOS = 250L * 1000L * 1000L;

	/**
	 * {@link #compute()}, reused for a quarter of a second: the Intel screen asks
	 * once per colony entry when it draws and sorts the list.
	 */
	static Result computeCached() {
		long now = System.nanoTime();
		if (cached == null || now - cachedAt > CACHE_NANOS) {
			cached = compute();
			cachedAt = now;
		}
		return cached;
	}

	/** Why a channel to this market can not be opened right now, or null if it can. */
	static String whyUnreachable(MarketAPI market) {
		if (!eligible(market)) {
			return market == null ? "Nobody answers." : "The " + market.getName() + " comm exchange is not taking calls.";
		}
		Result range = computeCached();
		if (!range.inRange) {
			return "No carrier signal. Your fleet needs to be in a star system with a working comm relay, "
					+ "or in hyperspace within " + Misc.getRoundedValueMaxOneAfterDecimal(RAPConfig.hyperspaceRangeLY())
					+ " light-years of one.";
		}
		if (!range.targets.contains(market.getPrimaryEntity())) {
			return market.getName() + " is out of reach: its star system has no working comm relay.";
		}
		return null;
	}

	/** Every market in the economy, plus the extra stations whose market is kept outside it. */
	static List<MarketAPI> markets() {
		List<MarketAPI> list = Global.getSector().getEconomy().getMarketsCopy();
		for (String id : RAPConfig.extraStations()) {
			SectorEntityToken entity = Global.getSector().getEntityById(id);
			MarketAPI market = entity == null ? null : entity.getMarket();
			if (market != null && !list.contains(market)) list.add(market);
		}
		return list;
	}

	/** An extra station (settings "rap_extraStations") the player has found. */
	private static boolean isKnownExtraStation(MarketAPI market) {
		SectorEntityToken entity = market.getPrimaryEntity();
		if (entity == null || !RAPConfig.extraStations().contains(entity.getId())) return false;
		return !entity.isDiscoverable() && entity.getMarket() == market;
	}

	static boolean eligible(MarketAPI market) {
		if (market == null) return false;
		if (market.isPlanetConditionMarketOnly()) return false;
		if (market.isHidden() || !market.isInEconomy()) {
			// hidden bases stay hidden; only stations listed in settings get through
			if (!isKnownExtraStation(market)) return false;
		}
		if (market.getPrimaryEntity() == null) return false;
		if (market.getPrimaryEntity().getContainingLocation() == null) return false;
		if (market.getFaction() == null || market.getFaction().isNeutralFaction()) return false;
		if (!market.isPlayerOwned()) {
			// factions with no diplomatic presence (Threat, Remnant, Derelict, ...) do not
			// answer the phone, and listing their worlds would reveal where they are
			if (!market.getFaction().isShowInIntelTab()) return false;
			if (RAPConfig.excludedFactions().contains(market.getFactionId())) return false;
		}
		return true;
	}
}
