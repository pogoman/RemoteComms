package rap;

import java.util.HashSet;
import java.util.Set;

import org.json.JSONArray;

import com.fs.starfarer.api.Global;

/**
 * Central settings accessor. With LunaLib enabled, values come live from the
 * in-game settings menu; otherwise from the bundled data/config/settings.json.
 */
public class RAPConfig {

	public static final String MOD_ID = "remotecomms";

	private static Boolean lunaEnabled = null;

	public static boolean lunaAvailable() {
		if (lunaEnabled == null) {
			lunaEnabled = Global.getSettings().getModManager().isModEnabled("lunalib");
		}
		return lunaEnabled;
	}

	private static float f(String key, float def) {
		try {
			if (lunaAvailable()) {
				Float v = LunaConfigBridge.getFloat(key);
				if (v != null) return v;
			}
			return Global.getSettings().getFloat(key);
		} catch (Throwable t) {
			return def;
		}
	}

	private static int i(String key, int def) {
		try {
			if (lunaAvailable()) {
				Integer v = LunaConfigBridge.getInt(key);
				if (v != null) return v;
			}
			return Global.getSettings().getInt(key);
		} catch (Throwable t) {
			return def;
		}
	}

	private static boolean b(String key, boolean def) {
		try {
			if (lunaAvailable()) {
				Boolean v = LunaConfigBridge.getBoolean(key);
				if (v != null) return v;
			}
			return Global.getSettings().getBoolean(key);
		} catch (Throwable t) {
			return def;
		}
	}

	/** LWJGL key code that opens the comms console (35 = H). 0 or less = disabled. */
	public static int hotkey()               { return i("rap_hotkey", 35); }
	public static boolean showHint()         { return b("rap_showHint", true); }
	public static boolean requireRelay()     { return b("rap_requireRelay", true); }
	public static float hyperspaceRangeLY()  { return Math.max(0f, f("rap_hyperspaceRangeLY", 3f)); }
	public static boolean networkWide()      { return b("rap_networkWide", true); }
	public static boolean blockHandovers()   { return b("rap_blockHandovers", true); }
	public static boolean contactButton()    { return b("rap_contactButton", true); }

	private static Set<String> blockedOptions = null;

	/** Dialog option ids that hand over something that is not cargo (settings.json "rap_blockedOptions"). */
	public static Set<String> blockedOptions() {
		if (blockedOptions == null) {
			Set<String> set = new HashSet<String>();
			try {
				JSONArray arr = Global.getSettings().getJSONArray("rap_blockedOptions");
				for (int n = 0; n < arr.length(); n++) set.add(arr.getString(n));
			} catch (Throwable t) {
				Global.getLogger(RAPConfig.class).warn("[Remote Comms] could not read rap_blockedOptions", t);
			}
			blockedOptions = set;
		}
		return blockedOptions;
	}

	private static Set<String> excluded = null;

	/** Faction ids whose markets can never be hailed (settings.json "rap_excludedFactions"). */
	public static Set<String> excludedFactions() {
		if (excluded == null) {
			Set<String> set = new HashSet<String>();
			try {
				JSONArray arr = Global.getSettings().getJSONArray("rap_excludedFactions");
				for (int n = 0; n < arr.length(); n++) set.add(arr.getString(n));
			} catch (Throwable t) {
				set.add("threat");
			}
			excluded = set;
		}
		return excluded;
	}
}
