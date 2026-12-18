package rap;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.util.Misc;

/**
 * Cargo handovers are stopped by {@link CargoStash}. Ships and other things
 * that are not cargo are handed over by specific dialog options, listed in
 * settings.json ("rap_blockedOptions"): on a remote link those options are
 * shown but disabled.
 */
final class HandoverGuard {

	static final String TOOLTIP = "This has to be handed over in person. Dock at the colony to do it.";

	private HandoverGuard() {
	}

	/** Disables every blocked option currently on offer. */
	static void apply(OptionPanelAPI options) {
		if (options == null || !RAPConfig.blockHandovers()) return;
		for (String id : RAPConfig.blockedOptions()) {
			if (!options.hasOption(id)) continue;
			options.setEnabled(id, false);
			options.setTooltip(id, TOOLTIP);
		}
	}

	/** True (with a note in the dialog) if the option must not run on a remote link. */
	static boolean refuse(InteractionDialogAPI dialog, Object optionData) {
		if (!RAPConfig.blockHandovers()) return false;
		if (!(optionData instanceof String)) return false;
		if (!RAPConfig.blockedOptions().contains(optionData)) return false;
		dialog.getTextPanel().addPara(TOOLTIP, Misc.getNegativeHighlightColor());
		return true;
	}
}
