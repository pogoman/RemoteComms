package rap;

import java.util.List;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.listeners.CampaignInputListener;
import com.fs.starfarer.api.input.InputEventAPI;

/** Opens the comms console when the hotkey is pressed on the campaign map. */
public class RadioHotkeyListener implements CampaignInputListener {

	public int getListenerInputPriority() {
		return 0;
	}

	public void processCampaignInputPreCore(List<InputEventAPI> events) {
		int key = RAPConfig.hotkey();
		if (key <= 0) return;

		for (InputEventAPI e : events) {
			if (e.isConsumed()) continue;
			if (!e.isKeyDownEvent()) continue;
			if (e.getEventValue() != key) continue;
			if (e.isCtrlDown() || e.isAltDown() || e.isShiftDown()) continue;

			CampaignUIAPI ui = Global.getSector().getCampaignUI();
			if (ui == null) return;
			if (ui.isShowingDialog() || ui.isShowingMenu()) return;
			if (ui.getCurrentCoreTab() != null) return;
			if (Global.getSector().getPlayerFleet() == null) return;

			e.consume();
			ui.showInteractionDialog(new RadioDialogPlugin(), Global.getSector().getPlayerFleet());
			return;
		}
	}

	public void processCampaignInputPreFleetControl(List<InputEventAPI> events) {
	}

	public void processCampaignInputPostCore(List<InputEventAPI> events) {
	}
}
