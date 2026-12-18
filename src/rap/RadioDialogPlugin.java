package rap;

import java.awt.Color;
import java.util.Map;

import org.lwjgl.input.Keyboard;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.InteractionDialogImageVisual;
import com.fs.starfarer.api.campaign.BaseCampaignEntityPickerListener;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.impl.campaign.events.OfficerManagerEvent;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

/**
 * The comms console: pick a planet, then hand the dialog over to
 * {@link RadioLinkPlugin} (the vanilla rule-driven dialog, pointed at that
 * planet) so its comm directory works exactly as it does when docked.
 */
public class RadioDialogPlugin implements InteractionDialogPlugin {

	private static final String OPT_PICK = "rap_pick";
	private static final String OPT_CLOSE = "rap_close";

	private InteractionDialogAPI dialog;
	private TextPanelAPI text;
	private OptionPanelAPI options;
	private CampaignFleetAPI fleet;

	private SectorEntityToken linked;

	public void init(InteractionDialogAPI dialog) {
		this.dialog = dialog;
		this.text = dialog.getTextPanel();
		this.options = dialog.getOptionPanel();
		this.fleet = Global.getSector().getPlayerFleet();

		showConsoleVisual();
		text.addPara("Your comms officer brings up the long-range console.");
		showMain();
	}

	private void showConsoleVisual() {
		dialog.getVisualPanel().showImageVisual(
				new InteractionDialogImageVisual("illustrations", "comm_relay", 640, 400));
	}

	private void showMain() {
		options.clearOptions();
		final RadioRange.Result range = RadioRange.compute();
		Color h = Misc.getHighlightColor();
		Color bad = Misc.getNegativeHighlightColor();

		if (!range.inRange) {
			text.addPara("No carrier signal. Your fleet needs to be in a star system with a working "
					+ "comm relay, or in hyperspace within %s light-years of one.",
					bad, "" + Misc.getRoundedValueMaxOneAfterDecimal(RAPConfig.hyperspaceRangeLY()));
		} else if (range.targets.isEmpty()) {
			text.addPara("The link is up, but there is nobody on the network to talk to from here.", bad);
		} else {
			String via = "";
			if (RAPConfig.requireRelay() && range.via != null) via = " via " + range.via;
			text.addPara("Carrier signal acquired" + via + ". %s within reach.",
					h, range.targets.size() + (range.targets.size() == 1 ? " comm exchange" : " comm exchanges"));
		}

		options.addOption("Select a planet to hail", OPT_PICK);
		if (!range.inRange || range.targets.isEmpty()) {
			options.setEnabled(OPT_PICK, false);
			options.setTooltip(OPT_PICK, range.inRange
					? "No planets or stations can be reached from here."
					: "Not in range of a working comm relay.");
		}
		options.addOption("Shut down the console", OPT_CLOSE);
		options.setShortcut(OPT_CLOSE, Keyboard.KEY_ESCAPE, false, false, false, true);
	}

	public void optionSelected(String optionText, Object optionData) {
		if (optionText != null) dialog.addOptionSelectedText(optionData);

		if (OPT_CLOSE.equals(optionData)) {
			dialog.dismiss();
			return;
		}
		if (OPT_PICK.equals(optionData)) {
			RadioRange.Result range = RadioRange.compute();
			if (!range.inRange || range.targets.isEmpty()) {
				showMain();
				return;
			}
			dialog.showCampaignEntityPicker("Select a planet to hail", "Hailing:", "Open channel",
					Global.getSector().getPlayerFaction(), range.targets,
					new BaseCampaignEntityPickerListener() {
						public void pickedEntity(SectorEntityToken entity) {
							connect(entity);
						}
						public boolean canConfirmSelection(SectorEntityToken entity) {
							return entity != null && entity.getMarket() != null;
						}
						public String getMenuItemNameOverrideFor(SectorEntityToken entity) {
							return describe(entity);
						}
						public String getSelectedTextOverrideFor(SectorEntityToken entity) {
							return describe(entity);
						}
						public void createInfoText(TooltipMakerAPI info, SectorEntityToken entity) {
							MarketAPI market = entity.getMarket();
							if (market == null) return;
							info.setParaSmallInsignia();
							Color fc = market.getFaction().getBaseUIColor();
							String dist;
							if (entity.getContainingLocation() == fleet.getContainingLocation()) {
								dist = "in this system";
							} else {
								dist = Misc.getRoundedValueMaxOneAfterDecimal(Misc.getDistanceLY(
										fleet.getLocationInHyperspace(), entity.getLocationInHyperspace()))
										+ " light-years away";
							}
							info.addPara("%s, size %s, " + dist + ".", 0f,
									new Color[] { fc, Misc.getHighlightColor() },
									market.getFaction().getDisplayName(), "" + market.getSize());
						}
					});
		}
	}

	private static String describe(SectorEntityToken entity) {
		String loc = entity.getContainingLocation() == null ? ""
				: " - " + entity.getContainingLocation().getNameWithTypeShort();
		return entity.getName() + loc;
	}

	/** Point the dialog at the planet and let the vanilla rule engine drive it. */
	private void connect(SectorEntityToken entity) {
		if (entity == null || entity.getMarket() == null) {
			showMain();
			return;
		}
		linked = entity;
		options.clearOptions();

		text.addPara("Hailing %s...", Misc.getHighlightColor(), entity.getName());
		if (RAPConfig.blockHandovers()) {
			text.addPara("Remote link: you can talk, agree terms and move credits, but nothing can be "
					+ "handed over. Your cargo holds are out of reach until the channel closes.",
					Misc.getGrayColor());
			CargoStash.stash();
		}

		spawnHireables(entity.getMarket());

		dialog.setInteractionTarget(entity);
		RadioLinkPlugin link = new RadioLinkPlugin(this);
		dialog.setPlugin(link);
		link.init(dialog);
	}

	/**
	 * Vanilla only rolls officers, mercenaries and freelance administrators for hire
	 * when the player docks at a market. Run that same roll for a remote call, so the
	 * directory lists who it would list on arrival. The roll is seeded per market and
	 * month and has its own cooldown, so calling gives nothing docking would not.
	 */
	private void spawnHireables(MarketAPI market) {
		try {
			for (OfficerManagerEvent event : Global.getSector().getListenerManager()
					.getListeners(OfficerManagerEvent.class)) {
				event.reportPlayerOpenedMarket(market);
			}
		} catch (Throwable t) {
			Global.getLogger(RadioDialogPlugin.class).warn("[RAP] officer roll failed", t);
		}
	}

	/** Called by {@link RadioLinkPlugin} when the player closes the channel. */
	void disconnect() {
		CargoStash.restore();
		if (linked != null) {
			linked.setActivePerson(null);
			linked.getMemoryWithoutUpdate().unset("$menuState");
			linked = null;
		}
		dialog.setInteractionTarget(fleet);
		dialog.setPlugin(this);
		showConsoleVisual();
		text.addPara("You close the channel.");
		showMain();
	}

	public void optionMousedOver(String optionText, Object optionData) {
	}

	public void advance(float amount) {
	}

	public void backFromEngagement(EngagementResultAPI battleResult) {
	}

	public Object getContext() {
		return null;
	}

	public Map<String, MemoryAPI> getMemoryMap() {
		return null;
	}
}
