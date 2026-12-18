package rap;

import org.lwjgl.input.Keyboard;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.RuleBasedInteractionDialogPluginImpl;
import com.fs.starfarer.api.impl.campaign.intel.contacts.ContactIntel;
import com.fs.starfarer.api.ui.IntelUIAPI;
import com.fs.starfarer.api.util.Misc;

/**
 * A call to one contact, opened from the Intel screen.
 *
 * It is the vanilla rule-driven dialog pointed at the contact's colony with the
 * contact already on the line, started the same way picking them from the comm
 * directory starts it (the "OpenCDE" trigger). Everything said in it - greetings,
 * the mission list, turn-ins - is handled by rules.csv as usual.
 */
public class ContactLinkPlugin extends RuleBasedInteractionDialogPluginImpl {

	public static final String TRIGGER = "OpenCDE";
	static final String MENU_STATE = "rapContactLink";
	static final String OPT_RECALL = "rap_contactRecall";
	static final String OPT_CLOSE = "rap_contactClose";

	private final PersonAPI person;
	private final SectorEntityToken entity;
	private final ContactIntel intel;
	private final IntelUIAPI ui;
	private InteractionDialogAPI dialog;

	public ContactLinkPlugin(PersonAPI person, SectorEntityToken entity, ContactIntel intel, IntelUIAPI ui) {
		super(TRIGGER);
		this.person = person;
		this.entity = entity;
		this.intel = intel;
		this.ui = ui;
	}

	@Override
	public void init(InteractionDialogAPI dialog) {
		this.dialog = dialog;

		MarketAPI market = entity.getMarket();
		dialog.getTextPanel().addPara("You route a call through the relay network to %s "
				+ market.getOnOrAt() + " %s.", Misc.getHighlightColor(), person.getNameString(), market.getName());
		// the colony's "$menuState" keeps its docking menu out of the way when the conversation ends
		RemoteSession.begin(dialog, entity, MENU_STATE);

		entity.setActivePerson(person);
		super.init(dialog);
		afterRules();
	}

	@Override
	public void optionSelected(String optionText, Object optionData) {
		if (OPT_CLOSE.equals(optionData)) {
			close();
			return;
		}
		if (OPT_RECALL.equals(optionData)) {
			if (optionText != null) dialog.addOptionSelectedText(optionData);
			entity.setActivePerson(person);
			notifyActivePersonChanged();
			fireBest(TRIGGER);
			afterRules();
			return;
		}
		if (HandoverGuard.refuse(dialog, optionData)) return;

		super.optionSelected(optionText, optionData);
		afterRules();
	}

	@Override
	public void advance(float amount) {
		super.advance(amount);
		// never leave the player stuck in a dialog with nothing to click
		if (dialog != null && dialog.getPlugin() == this && !dialog.getOptionPanel().hasOptions()) {
			showChannelMenu();
		}
	}

	private void afterRules() {
		if (dialog.getPlugin() != this) return;
		if (dialog.getInteractionTarget().getActivePerson() == null) {
			// the conversation ended; the line is still open
			showChannelMenu();
			return;
		}
		HandoverGuard.apply(dialog.getOptionPanel());
	}

	private void showChannelMenu() {
		OptionPanelAPI options = dialog.getOptionPanel();
		options.clearOptions();
		options.addOption("Call " + person.getNameString() + " again", OPT_RECALL);
		options.addOption("Close the channel", OPT_CLOSE);
		options.setShortcut(OPT_CLOSE, Keyboard.KEY_ESCAPE, false, false, false, true);
	}

	private void close() {
		RemoteSession.end();
		dialog.dismiss();
		if (ui != null) {
			try {
				ui.updateIntelList(true);
				ui.updateUIForItem(intel);
			} catch (Throwable t) {
				// the intel screen may already be gone; nothing to refresh
			}
		}
	}
}
