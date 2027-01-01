package ru.betterkb.mobile.ui;

/** Pure-Java policy for the secondary key hint symbols (digits/symbols). */
public final class KeyHints {
    public static final String PREFS_KEY = "key_hints";
    public static final boolean DEFAULT = true;

    private KeyHints() {}

    public static boolean normalize(Boolean value) {
        return value == null ? DEFAULT : value;
    }

    public static boolean shouldDraw(boolean enabled, String hint) {
        return enabled && hint != null && !hint.isEmpty();
    }
}
