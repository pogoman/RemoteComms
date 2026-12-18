package rap;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.RuleBasedInteractionDialogPluginImpl;
import com.fs.starfarer.api.impl.campaign.events.OfficerManagerEvent;
import com.fs.starfarer.api.ui.IntelUIAPI;
import com.fs.starfarer.api.util.Misc;

/**
 * A call to a colony's comm exchange, opened from its entry in the Intel
 * screen's Comms category.
 *
 * It is the vanilla rule-driven dialog, started from our own trigger instead of
 * "OpenInteractionDialog" so the colony's normal docking flow never runs (see
 * data/campaign/rules.csv). Everything inside a conversation is handled by
 * rules.csv as usual; the only things intercepted are our own "close the
 * channel" option and the options that would hand over a ship
 * (see {@link HandoverGuard}).
 */
public class RadioLinkPlugin extends RuleBasedInteractionDialogPluginImpl {

	public static final String TRIGGER = "RAPOpenChannel";
	public static final String OPT_CUT = "rap_cutLink";
	static final String MENU_STATE = "rapRadio";

	private final SectorEntityToken entity;
	private final IntelInfoPlugin intel;
	private final IntelUIAPI ui;
	private InteractionDialogAPI dialog;

	public RadioLinkPlugin(SectorEntityToken entity, IntelInfoPlugin intel, IntelUIAPI ui) {
		super(TRIGGER);
		this.entity = entity;
		this.intel = intel;
		this.ui = ui;
	}

	@Override
	public void init(InteractionDialogAPI dialog) {
		this.dialog = dialog;
		dialog.getTextPanel().addPara("Hailing %s...", Misc.getHighlightColor(), entity.getName());
		RemoteSession.begin(dialog, entity, MENU_STATE);
		spawnHireables(entity.getMarket());
		super.init(dialog);
		guard();
	}

	@Override
	public void optionSelected(String text, Object optionData) {
		if (OPT_CUT.equals(optionData)) {
			close();
			return;
		}
		if (HandoverGuard.refuse(dialog, optionData)) return;
		super.optionSelected(text, optionData);
		guard();
	}

	private void guard() {
		if (dialog != null && dialog.getPlugin() == this) {
			HandoverGuard.apply(dialog.getOptionPanel());
		}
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

	/**
	 * Vanilla only rolls officers, mercenaries and freelance administrators for hire
	 * when the player docks at a market. Run that same roll for a remote call, so the
	 * directory lists who it would list on arrival. The roll is seeded per market and
	 * month and has its own cooldown, so calling gives nothing docking would not.
	 */
	private static void spawnHireables(MarketAPI market) {
		if (market == null) return;
		try {
			for (OfficerManagerEvent event : Global.getSector().getListenerManager()
					.getListeners(OfficerManagerEvent.class)) {
				event.reportPlayerOpenedMarket(market);
			}
		} catch (Throwable t) {
			Global.getLogger(RadioLinkPlugin.class).warn("[Remote Comms] officer roll failed", t);
		}
	}
}
