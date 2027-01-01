package ru.betterkb.mobile.ui;

import java.util.Locale;

/** Persisted icon style preference for vector keyboard icons. */
public final class IconStyle {
    public static final String PREFS_KEY = "icon_style";
    public static final String OUTLINE = "outline";
    public static final String FILLED = "filled";

    private IconStyle() {}

    public static String normalize(String value) {
        if (value == null) return OUTLINE;
        String v = value.trim().toLowerCase(Locale.ROOT);
        return FILLED.equals(v) ? FILLED : OUTLINE;
    }

    public static boolean isFilled(String value) {
        return FILLED.equals(normalize(value));
    }
}
