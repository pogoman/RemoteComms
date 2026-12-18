package rap;

import org.lwjgl.input.Keyboard;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.intel.contacts.ContactIntel;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.IntelUIAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI.TooltipCreator;
import com.fs.starfarer.api.ui.TooltipMakerAPI.TooltipLocation;
import com.fs.starfarer.api.util.Misc;

/**
 * A vanilla contact with one extra button: "Message contact".
 *
 * Never written to a save: {@link ContactSwapper} turns every one of these back
 * into a plain {@link ContactIntel} before the game saves, and back again after.
 */
public class RemoteContactIntel extends ContactIntel {

	public static final String BUTTON_MESSAGE = "rap_button_message";

	public RemoteContactIntel(PersonAPI person, MarketAPI market) {
		super(person, market);
	}

	private boolean canHaveButton() {
		if (!RAPConfig.contactButton()) return false;
		return state == ContactState.PRIORITY || state == ContactState.NON_PRIORITY
				|| state == ContactState.SUSPENDED;
	}

	/** Why the contact cannot be messaged right now, or null if they can. */
	String whyCannotMessage() {
		if (Global.getSector().getIntel().isInShowMap()) {
			return "Open the Intel screen to message a contact.";
		}
		// isShowingDialog() is true for the Intel screen itself; a real conversation
		// (docked, or mid-call) is an encounter dialog
		if (Global.getSector().getCampaignUI().getCurrentInteractionDialog() != null) {
			return "Not available while you are already in a conversation.";
		}
		if (market == null || market.getPrimaryEntity() == null) {
			return person.getNameString() + " can not be reached.";
		}
		return RadioRange.whyUnreachable(market);
	}

	/** True while vanilla's createSmallDescription is laying out this item's panel. */
	private transient boolean buildingDescription = false;

	@Override
	public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
		buildingDescription = true;
		try {
			super.createSmallDescription(info, width, height);
		} finally {
			buildingDescription = false;
		}
	}

	/**
	 * Vanilla adds "Delete contact" last, through this method. Slot "Message
	 * contact" in just before it, so it sits between Suspend and Delete.
	 */
	@Override
	public ButtonAPI addGenericButton(TooltipMakerAPI info, float width, String text, Object data) {
		if (buildingDescription && BUTTON_DELETE.equals(data) && canHaveButton()) {
			addMessageButton(info, width);
			info.addSpacer(-10f); // the same gap vanilla leaves before Delete
		}
		return super.addGenericButton(info, width, text, data);
	}

	private void addMessageButton(TooltipMakerAPI info, float width) {
		final String reason = whyCannotMessage();
		ButtonAPI button = super.addGenericButton(info, width, "Message contact", BUTTON_MESSAGE);
		button.setShortcut(Keyboard.KEY_H, true);
		if (reason != null) button.setEnabled(false);

		info.addTooltipToPrevious(new TooltipCreator() {
			public boolean isTooltipExpandable(Object tooltipParam) {
				return false;
			}
			public float getTooltipWidth(Object tooltipParam) {
				return TOOLTIP_WIDTH;
			}
			public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, Object tooltipParam) {
				if (reason != null) {
					tooltip.addPara(reason, Misc.getNegativeHighlightColor(), 0f);
					return;
				}
				tooltip.addPara("Open a channel to " + person.getNameString() + " over the comm relay "
						+ "network to talk, take on work and report back without flying there.", 0f);
				if (RAPConfig.blockHandovers()) {
					tooltip.addPara("Nothing can be handed over on a remote link: deliveries of cargo "
							+ "or ships still need a visit.", Misc.getGrayColor(), 10f);
				}
			}
		}, TooltipLocation.LEFT);
	}

	@Override
	public void buttonPressConfirmed(Object buttonId, IntelUIAPI ui) {
		if (BUTTON_MESSAGE.equals(buttonId)) {
			if (!canHaveButton() || whyCannotMessage() != null) {
				ui.updateUIForItem(this);
				return;
			}
			SectorEntityToken entity = market.getPrimaryEntity();
			ui.showDialog(entity, new ContactLinkPlugin(person, entity, this, ui));
			return;
		}
		super.buttonPressConfirmed(buttonId, ui);
	}
}
