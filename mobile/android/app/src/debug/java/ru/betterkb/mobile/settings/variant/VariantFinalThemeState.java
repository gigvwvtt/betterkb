package ru.betterkb.mobile.settings.variant;

import ru.betterkb.mobile.theme.ThemeResolver;

/** Pure stored-theme state rules shared by the variant B shell and tests. */
public final class VariantFinalThemeState {
    private VariantFinalThemeState() {
    }

    public static String normalizeStored(String stored) {
        if (stored == null) return "";
        String value = stored.trim();
        if (value.isEmpty()) return "";
        return ThemeResolver.isSystem(value) ? ThemeResolver.SYSTEM_KEY : value;
    }

    public static String selectedKey(String storedPref, String engineThemeKey) {
        String stored = normalizeStored(storedPref);
        if (!stored.isEmpty()) return stored;
        return engineThemeKey == null ? "" : engineThemeKey.trim();
    }

    public static String resolveRequested(String storedPref, boolean nightMode) {
        String stored = normalizeStored(storedPref);
        if (stored.isEmpty()) return "";
        return ThemeResolver.resolveRequestedKey(stored, nightMode);
    }

    public static String storedAfterSelection(String requestedStored, String resolvedKey) {
        if (ThemeResolver.isSystem(requestedStored)) return ThemeResolver.SYSTEM_KEY;
        return resolvedKey == null ? "" : resolvedKey;
    }

    public static boolean matches(String storedPref, String themeKey, boolean isSystemEntry) {
        String stored = normalizeStored(storedPref);
        if (stored.isEmpty() || themeKey == null) return false;
        if (isSystemEntry) return ThemeResolver.SYSTEM_KEY.equals(stored);
        return stored.equals(themeKey);
    }
}
