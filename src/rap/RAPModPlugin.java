package rap;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;

/**
 * Everything this mod registers is transient, and it stores nothing in the
 * save: the Comms entries are taken out of the intel list and contacts are
 * turned back into vanilla ones before every save. It can be added to or
 * removed from a game at any time.
 */
public class RAPModPlugin extends BaseModPlugin {

	@Override
	public void onGameLoad(boolean newGame) {
		RemoteSession.forget();
		Global.getSector().addTransientScript(new RemoteSession.Watchdog());
		Global.getSector().addTransientScript(new ContactSwapper());
		Global.getSector().addTransientScript(new ColonyDirectory());

		ColonyDirectory.reset();
		ColonyDirectory.sync();
		if (RAPConfig.contactButton()) ContactSwapper.upgradeAll();
	}

	@Override
	public void beforeGameSave() {
		// cannot normally happen (no saving with a call open), but never let a save
		// be written with the player's cargo parked in the stash
		RemoteSession.end();
		// saves only ever hold vanilla contacts, and no Comms entries
		ContactSwapper.downgradeAll();
		ColonyDirectory.removeAll();
	}

	@Override
	public void afterGameSave() {
		ColonyDirectory.sync();
		if (RAPConfig.contactButton()) ContactSwapper.upgradeAll();
	}
}
