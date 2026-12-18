package rap;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.impl.campaign.RuleBasedInteractionDialogPluginImpl;

/**
 * The vanilla rule-driven dialog, started from our own trigger instead of
 * "OpenInteractionDialog" so the planet's normal docking flow never runs.
 * Everything inside a conversation is handled by rules.csv as usual; the only
 * things intercepted are our own "close the channel" option and the options
 * that would hand over a ship (see {@link HandoverGuard}).
 */
public class RadioLinkPlugin extends RuleBasedInteractionDialogPluginImpl {

	public static final String TRIGGER = "RAPOpenChannel";
	public static final String OPT_CUT = "rap_cutLink";

	private final RadioDialogPlugin console;
	private InteractionDialogAPI dialog;

	public RadioLinkPlugin(RadioDialogPlugin console) {
		super(TRIGGER);
		this.console = console;
	}

	@Override
	public void init(InteractionDialogAPI dialog) {
		this.dialog = dialog;
		super.init(dialog);
		guard();
	}

	@Override
	public void optionSelected(String text, Object optionData) {
		if (OPT_CUT.equals(optionData)) {
			console.disconnect();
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
}
