package ru.betterkb.mobile.theme;

import java.util.Locale;

/**
 * Pure-Java resolution of the special System theme. The System choice is
 * persisted as "system" and resolves to the default light theme in light mode
 * or the default dark theme in dark mode.
 */
public final class ThemeResolver {
    public static final String SYSTEM_KEY = "system";
    public static final String DEFAULT_LIGHT_KEY = "fresh";
    public static final String DEFAULT_DARK_KEY = "graphite";
    public static final int UI_MODE_NIGHT_MASK = 0x30;
    public static final int UI_MODE_NIGHT_YES = 0x20;

    private ThemeResolver() {}

    public static boolean isSystem(String keyOrName) {
        if (keyOrName == null) return false;
        String s = keyOrName.trim().toLowerCase(Locale.ROOT);
        return SYSTEM_KEY.equals(s) || "системная".equals(s);
    }

    public static boolean isNightMode(int uiMode) {
        return (uiMode & UI_MODE_NIGHT_MASK) == UI_MODE_NIGHT_YES;
    }

    public static String resolveSystemKey(boolean nightMode) {
        return nightMode ? DEFAULT_DARK_KEY : DEFAULT_LIGHT_KEY;
    }

    public static String resolveRequestedKey(String keyOrName, boolean nightMode) {
        return isSystem(keyOrName) ? resolveSystemKey(nightMode) : keyOrName;
    }

    public static String storedPreference(String request, String resolvedKey) {
        return isSystem(request) ? SYSTEM_KEY : resolvedKey;
    }
}
