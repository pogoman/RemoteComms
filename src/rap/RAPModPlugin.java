package rap;

import org.lwjgl.input.Keyboard;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.util.Misc;

/**
 * Everything this mod registers is transient, and it stores nothing in the
 * save (contacts are turned back into vanilla ones before every save), so it
 * can be added to or removed from a game at any time.
 */
public class RAPModPlugin extends BaseModPlugin {

	@Override
	public void onGameLoad(boolean newGame) {
		CargoStash.discard();
		ContactLinkPlugin.forget();
		Global.getSector().getListenerManager().addListener(new RadioHotkeyListener(), true);
		Global.getSector().addTransientScript(new CargoStash.Watchdog());
		Global.getSector().addTransientScript(new ContactSwapper());
		if (RAPConfig.contactButton()) ContactSwapper.upgradeAll();

		int key = RAPConfig.hotkey();
		if (RAPConfig.showHint() && key > 0) {
			String name = Keyboard.getKeyName(key);
			Global.getSector().getCampaignUI().addMessage(
					"Remote Comms: press " + name + " to open the comms console.",
					Misc.getTextColor(), name, null, Misc.getHighlightColor(), null);
		}
	}

	@Override
	public void beforeGameSave() {
		// cannot normally happen (no saving with a dialog open), but never let a
		// save be written with the player's cargo parked in the stash
		CargoStash.restore();
		ContactLinkPlugin.cleanUpAfterLink();
		// saves only ever hold vanilla contacts
		ContactSwapper.downgradeAll();
	}

	@Override
	public void afterGameSave() {
		if (RAPConfig.contactButton()) ContactSwapper.upgradeAll();
	}
}
