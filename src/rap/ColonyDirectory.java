package rap;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;

/**
 * Keeps one {@link ColonyCommsIntel} in the intel list for every colony that
 * could ever be hailed (whether or not it is in range right now), adding and
 * removing entries as colonies are founded, discovered or destroyed.
 *
 * The entries are taken out before every save and put back after, so saves
 * never contain them. Within a session the same objects are reused, so an entry
 * the player starred stays starred across saves.
 */
final class ColonyDirectory implements EveryFrameScript {

	private static final Map<String, ColonyCommsIntel> items = new LinkedHashMap<String, ColonyCommsIntel>();
	private static final float SYNC_INTERVAL = 1f;

	private float sinceSync = 0f;

	public boolean isDone() {
		return false;
	}

	public boolean runWhilePaused() {
		return true;
	}

	public void advance(float amount) {
		CampaignUIAPI ui = Global.getSector().getCampaignUI();
		if (ui == null) return;
		// never change the intel list while it may be on screen
		if (ui.isShowingDialog() || ui.isShowingMenu() || ui.getCurrentCoreTab() != null) return;
		sinceSync += Math.max(amount, 0.02f);
		if (sinceSync < SYNC_INTERVAL) return;
		sinceSync = 0f;
		sync();
	}

	/** Start of a game session: drop entries from the previous one, and any strays. */
	static void reset() {
		items.clear();
		IntelManagerAPI manager = Global.getSector().getIntelManager();
		for (IntelInfoPlugin intel : manager.getIntel(ColonyCommsIntel.class).toArray(new IntelInfoPlugin[0])) {
			manager.removeIntel(intel);
		}
	}

	static void sync() {
		IntelManagerAPI manager = Global.getSector().getIntelManager();
		Set<String> seen = new HashSet<String>();

		for (MarketAPI market : Global.getSector().getEconomy().getMarketsCopy()) {
			if (!RadioRange.eligible(market)) continue;
			seen.add(market.getId());
			ColonyCommsIntel item = items.get(market.getId());
			if (item != null && item.getMarket() != market) {
				manager.removeIntel(item);
				item = null;
			}
			if (item == null) {
				item = new ColonyCommsIntel(market);
				items.put(market.getId(), item);
			}
			if (!manager.hasIntel(item)) {
				manager.addIntel(item, true);
				item.setNew(false);
			}
		}

		Iterator<Map.Entry<String, ColonyCommsIntel>> it = items.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<String, ColonyCommsIntel> entry = it.next();
			if (seen.contains(entry.getKey())) continue;
			manager.removeIntel(entry.getValue());
			it.remove();
		}
	}

	/** Before a save: take every entry out of the intel list. */
	static void removeAll() {
		IntelManagerAPI manager = Global.getSector().getIntelManager();
		for (ColonyCommsIntel item : items.values()) {
			manager.removeIntel(item);
		}
		// and anything that slipped past the map
		for (IntelInfoPlugin intel : manager.getIntel(ColonyCommsIntel.class).toArray(new IntelInfoPlugin[0])) {
			manager.removeIntel(intel);
		}
	}
}
