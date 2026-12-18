package rap;

import lunalib.lunaSettings.LunaSettings;

/**
 * Thin wrapper around LunaLib's settings API. This class references LunaLib
 * types directly, so it must ONLY be loaded when LunaLib is present - callers
 * gate every use behind {@link RAPConfig#lunaAvailable()}.
 */
class LunaConfigBridge {

	static Float getFloat(String key) {
		return LunaSettings.getFloat(RAPConfig.MOD_ID, key);
	}

	static Boolean getBoolean(String key) {
		return LunaSettings.getBoolean(RAPConfig.MOD_ID, key);
	}

	static Integer getInt(String key) {
		return LunaSettings.getInt(RAPConfig.MOD_ID, key);
	}
}
