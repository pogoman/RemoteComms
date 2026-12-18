package rap;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.util.Misc;

/**
 * The call in progress, whether to a colony or to a contact.
 *
 * Calls are opened from the Intel screen, as sub-dialogs of that screen. While
 * one is open: the colony's "$menuState" keeps its docking menu out of the way,
 * and (with handovers blocked) the player's cargo sits in {@link CargoStash}.
 * {@link #end()} undoes both, and {@link Watchdog} calls it if the dialog goes
 * away by any route other than our own "close the channel".
 */
final class RemoteSession {

	private static SectorEntityToken entity = null;
	private static InteractionDialogAPI dialog = null;
	private static String menuState = null;

	private RemoteSession() {
	}

	static void begin(InteractionDialogAPI d, SectorEntityToken e, String state) {
		end();
		dialog = d;
		entity = e;
		menuState = state;
		e.getMemoryWithoutUpdate().set("$menuState", state, 0f);

		if (RAPConfig.blockHandovers()) {
			d.getTextPanel().addPara("Remote link: you can talk, agree terms and move credits, but nothing "
					+ "can be handed over. Your cargo holds are out of reach until the channel closes.",
					Misc.getGrayColor());
			CargoStash.stash();
		}
	}

	static boolean active() {
		return entity != null || CargoStash.active();
	}

	/** Gives the cargo back and resets the colony the call went through. Safe to call twice. */
	static void end() {
		CargoStash.restore();
		if (entity != null) {
			entity.setActivePerson(null);
			MemoryAPI memory = entity.getMemoryWithoutUpdate();
			if (menuState != null && menuState.equals(memory.getString("$menuState"))) {
				memory.unset("$menuState");
			}
		}
		entity = null;
		dialog = null;
		menuState = null;
	}

	/** Drop state left over from a different game session (a save was loaded). */
	static void forget() {
		CargoStash.discard();
		entity = null;
		dialog = null;
		menuState = null;
	}

	/** Safety net: ends the call if its dialog closed without us noticing. */
	static class Watchdog implements EveryFrameScript {
		public boolean isDone() { return false; }
		public boolean runWhilePaused() { return true; }
		public void advance(float amount) {
			if (!active()) return;
			// a call is a sub-dialog of the Intel screen, so "a dialog is showing" stays
			// true after it closes: ask the call's own dialog first
			boolean closed = dialog != null && dialog.isBeingDismissed2();
			if (closed || !Global.getSector().getCampaignUI().isShowingDialog()) {
				end();
			}
		}
	}
}
