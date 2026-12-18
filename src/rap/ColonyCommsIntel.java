package rap;

import java.awt.Color;
import java.util.Set;

import org.lwjgl.input.Keyboard;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.intel.BaseIntelPlugin;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.IntelUIAPI;
import com.fs.starfarer.api.ui.SectorMapAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI.TooltipCreator;
import com.fs.starfarer.api.ui.TooltipMakerAPI.TooltipLocation;
import com.fs.starfarer.api.util.Misc;

/**
 * One colony in the Intel screen's Comms category, with a "Hail colony" button.
 *
 * Never written to a save: {@link ColonyDirectory} takes every one of these out
 * of the intel list before the game saves and puts them back after.
 */
public class ColonyCommsIntel extends BaseIntelPlugin {

	public static final String TAG = "Comms";
	public static final String BUTTON_HAIL = "rap_button_hail";
	private static final float TOOLTIP_WIDTH = 400f;

	private final MarketAPI market;

	ColonyCommsIntel(MarketAPI market) {
		this.market = market;
	}

	MarketAPI getMarket() {
		return market;
	}

	/** Why the colony cannot be hailed right now, or null if it can. */
	String whyCannotHail() {
		if (Global.getSector().getIntel().isInShowMap()) {
			return "Open the Intel screen to hail a colony.";
		}
		// isShowingDialog() is true for the Intel screen itself; a real conversation
		// (docked, or mid-call) is an encounter dialog
		if (Global.getSector().getCampaignUI().getCurrentInteractionDialog() != null) {
			return "Not available while you are already in a conversation.";
		}
		return RadioRange.whyUnreachable(market);
	}

	private String locationName() {
		SectorEntityToken entity = market.getPrimaryEntity();
		if (entity == null || entity.getContainingLocation() == null) return "unknown";
		return entity.getContainingLocation().getNameWithLowercaseTypeShort();
	}

	private String distanceText() {
		CampaignFleetAPI fleet = Global.getSector().getPlayerFleet();
		SectorEntityToken entity = market.getPrimaryEntity();
		if (fleet == null || entity == null) return null;
		if (entity.getContainingLocation() == fleet.getContainingLocation()) return "in this system";
		float ly = Misc.getDistanceLY(fleet.getLocationInHyperspace(), entity.getLocationInHyperspace());
		return Misc.getRoundedValueMaxOneAfterDecimal(ly) + " light-years away";
	}

	@Override
	public String getName() {
		return market.getName();
	}

	@Override
	public String getSmallDescriptionTitle() {
		return market.getName();
	}

	@Override
	public void createIntelInfo(TooltipMakerAPI info, ListInfoMode mode) {
		info.addPara(getName(), getTitleColor(mode), 0f);

		Color tc = getBulletColorForMode(mode);
		FactionAPI faction = market.getFaction();
		bullet(info);
		info.addPara("Faction: %s", 3f, tc, faction.getBaseUIColor(), faction.getDisplayName());
		info.addPara("Location: %s", 0f, tc, Misc.getHighlightColor(), locationName());
		if (RadioRange.whyUnreachable(market) != null) {
			info.addPara("Out of relay range", Misc.getGrayColor(), 0f);
		}
		unindent(info);
	}

	@Override
	public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
		float opad = 10f;
		Color h = Misc.getHighlightColor();
		FactionAPI faction = market.getFaction();
		PersonAPI admin = market.getAdmin();

		if (admin != null && admin.getPortraitSprite() != null) {
			info.addImages(width, 128, opad, opad, admin.getPortraitSprite(), faction.getCrest());
		} else {
			info.addImages(width, 128, opad, opad, faction.getCrest());
		}

		String owner = market.isPlayerOwned() ? "you" : faction.getDisplayNameWithArticle();
		info.addPara(market.getName() + " is a size %s colony in the " + locationName()
				+ ", controlled by " + owner + ".", opad,
				new Color[] { h, faction.getBaseUIColor() }, "" + market.getSize(), owner);

		if (admin != null && admin.getNameString() != null && !admin.getNameString().isEmpty()) {
			info.addPara("Administrator: %s", opad, h, admin.getNameString());
		}
		String dist = distanceText();
		if (dist != null) info.addPara("Distance: %s", 3f, h, dist);

		final String reason = whyCannotHail();
		if (reason == null) {
			info.addPara("Within reach of the comm relay network.", Misc.getPositiveHighlightColor(), opad);
		} else {
			info.addPara(reason, Misc.getNegativeHighlightColor(), opad);
		}

		ButtonAPI button = addGenericButton(info, width, "Hail colony", BUTTON_HAIL);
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
				tooltip.addPara("Open a channel to the " + market.getName() + " comm exchange and browse "
						+ "its comm directory, as if you were docked.", 0f);
				if (RAPConfig.blockHandovers()) {
					tooltip.addPara("Nothing can be handed over on a remote link: deliveries of cargo "
							+ "or ships still need a visit.", Misc.getGrayColor(), 10f);
				}
			}
		}, TooltipLocation.LEFT);
	}

	@Override
	public void buttonPressConfirmed(Object buttonId, IntelUIAPI ui) {
		if (!BUTTON_HAIL.equals(buttonId)) return;
		if (whyCannotHail() != null) {
			ui.updateUIForItem(this);
			return;
		}
		SectorEntityToken entity = market.getPrimaryEntity();
		ui.showDialog(entity, new RadioLinkPlugin(entity, this, ui));
	}

	@Override
	public String getIcon() {
		return market.getFaction().getCrest();
	}

	@Override
	public Set<String> getIntelTags(SectorMapAPI map) {
		Set<String> tags = super.getIntelTags(map);
		tags.add(TAG);
		return tags;
	}

	@Override
	public String getSortString() {
		// colonies you can reach right now first, then by name
		return (RadioRange.whyUnreachable(market) == null ? "0 " : "1 ") + market.getName();
	}

	@Override
	public SectorEntityToken getMapLocation(SectorMapAPI map) {
		return market.getPrimaryEntity();
	}

	@Override
	public FactionAPI getFactionForUIColors() {
		return market.getFaction();
	}

	@Override
	public boolean shouldRemoveIntel() {
		return false;
	}
}
