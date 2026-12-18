package rap;

import java.util.ArrayList;
import java.util.List;

import org.apache.log4j.Logger;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.intel.contacts.ContactIntel;

/**
 * Vanilla gives no way to add a button to a contact's intel panel, so each
 * vanilla {@link ContactIntel} is swapped for a {@link RemoteContactIntel}
 * carrying exactly the same state. The game files intel under every class it
 * extends, so all vanilla and modded lookups of contacts still find it.
 *
 * Swaps only happen when no dialog or core screen is open, so no conversation
 * can be holding on to the object being replaced. Before every save they are
 * all swapped back, so saves only ever contain vanilla contacts and the mod
 * can be removed at any time.
 *
 * Only exact {@link ContactIntel} instances are touched: other mods' own
 * contact subclasses (such as Nexerelin's special contacts) are left alone.
 */
final class ContactSwapper implements EveryFrameScript {

	private static final Logger log = Global.getLogger(ContactSwapper.class);
	private static boolean warned = false;

	public boolean isDone() {
		return false;
	}

	public boolean runWhilePaused() {
		return true;
	}

	public void advance(float amount) {
		CampaignUIAPI ui = Global.getSector().getCampaignUI();
		if (ui == null) return;
		if (ui.isShowingDialog() || ui.isShowingMenu() || ui.getCurrentCoreTab() != null) return;
		if (RAPConfig.contactButton()) {
			upgradeAll();
		} else {
			downgradeAll();
		}
	}

	/** Vanilla contacts -> contacts with the "Message contact" button. */
	static void upgradeAll() {
		if (!FieldCopier.available()) {
			if (!warned) {
				warned = true;
				log.error("[Remote Comms] reflection unavailable, contact button disabled", FieldCopier.initError());
			}
			return;
		}
		for (IntelInfoPlugin intel : contacts()) {
			if (intel.getClass() != ContactIntel.class) continue;
			if (intel.isEnding() || intel.isEnded()) continue;
			swap((ContactIntel) intel, true);
		}
	}

	/** Back to plain vanilla contacts (before saving, or when the button is turned off). */
	static void downgradeAll() {
		if (!FieldCopier.available()) return;
		for (IntelInfoPlugin intel : contacts()) {
			if (!(intel instanceof RemoteContactIntel)) continue;
			swap((ContactIntel) intel, false);
		}
	}

	private static List<IntelInfoPlugin> contacts() {
		return new ArrayList<IntelInfoPlugin>(
				Global.getSector().getIntelManager().getIntel(ContactIntel.class));
	}

	private static void swap(ContactIntel old, boolean toRemote) {
		IntelManagerAPI manager = Global.getSector().getIntelManager();
		if (!manager.hasIntel(old) || manager.hasIntelQueued(old)) return;

		PersonAPI person = old.getPerson();
		ContactIntel fresh = null;
		try {
			MarketAPI market = (MarketAPI) FieldCopier.read(old, ContactIntel.class, "market");
			if (person == null || market == null) return;

			// everything that can fail happens before the old item is touched
			fresh = toRemote ? new RemoteContactIntel(person, market) : new ContactIntel(person, market);
			FieldCopier.copy(old, fresh, ContactIntel.class);
		} catch (Throwable t) {
			if (fresh != null) Global.getSector().removeScript(fresh);
			log.error("[Remote Comms] could not convert contact " + (person == null ? "?" : person.getNameString()), t);
			return;
		}

		Long timestamp = old.getPlayerVisibleTimestamp();

		manager.removeIntel(old); // ContactIntel removes its own script here
		Global.getSector().removeScript(old);
		manager.addIntel(fresh, true);

		// addIntel stamps "now" on the item; put the original back
		fresh.setPlayerVisibleTimestamp(timestamp);
		if (!Global.getSector().getScripts().contains(fresh)) {
			Global.getSector().addScript(fresh);
		}
	}
}
