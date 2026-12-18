package rap;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;

/**
 * "You can't hand a crate over the radio."
 *
 * While a remote channel is open, the player's cargo is moved into a holding
 * object so that every vanilla or modded conversation that wants goods finds
 * none and answers the way it normally does when you turn up empty-handed. It
 * is put back the moment the channel closes. Credits, crew and marines stay
 * put (payments work over comms; crew and marines never leave so nothing that
 * tracks them sees a change).
 *
 * The stash is only ever held while an interaction dialog is open - the game
 * cannot be saved in that state - and {@link Watchdog} restores it if the
 * dialog goes away by any route other than our own "close the channel".
 */
class CargoStash {

	private static CargoAPI stash = null;

	static boolean active() {
		return stash != null;
	}

	static void stash() {
		if (stash != null) return;
		CampaignFleetAPI fleet = Global.getSector().getPlayerFleet();
		if (fleet == null) return;
		CargoAPI cargo = fleet.getCargo();

		float credits = cargo.getCredits().get();
		int crew = cargo.getCrew();
		int marines = cargo.getMarines();

		CargoAPI held = Global.getFactory().createCargo(true);
		held.addAll(cargo);
		held.getCredits().set(0f);
		if (crew > 0) held.removeCrew(crew);
		if (marines > 0) held.removeMarines(marines);

		cargo.clear();
		cargo.getCredits().set(credits);
		if (crew > 0) cargo.addCrew(crew);
		if (marines > 0) cargo.addMarines(marines);

		stash = held;
	}

	static void restore() {
		if (stash == null) return;
		CargoAPI held = stash;
		stash = null;
		CampaignFleetAPI fleet = Global.getSector().getPlayerFleet();
		if (fleet == null) return;
		CargoAPI cargo = fleet.getCargo();
		float credits = cargo.getCredits().get();
		cargo.addAll(held);
		cargo.getCredits().set(credits);
	}

	/** Drop a stash left over from a different game session (a save was loaded). */
	static void discard() {
		stash = null;
	}

	/** Safety net: undoes a remote link if its dialog closed without us noticing. */
	static class Watchdog implements EveryFrameScript {
		public boolean isDone() { return false; }
		public boolean runWhilePaused() { return true; }
		public void advance(float amount) {
			if (stash == null && !ContactLinkPlugin.hasOpenLink()) return;
			if (ContactLinkPlugin.linkClosed() || !Global.getSector().getCampaignUI().isShowingDialog()) {
				restore();
				ContactLinkPlugin.cleanUpAfterLink();
			}
		}
	}
}
