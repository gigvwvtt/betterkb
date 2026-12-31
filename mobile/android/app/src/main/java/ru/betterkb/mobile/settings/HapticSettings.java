package ru.betterkb.mobile.settings;

/** Shared haptic duration preference constants and clamping. */
public final class HapticSettings {
    public static final String PREFS = "betterkb_ui";
    public static final String DURATION_KEY = "haptic_duration_ms";
    public static final int DEFAULT_DURATION_MS = 25;
    public static final int MIN_DURATION_MS = 1;
    public static final int MAX_DURATION_MS = 80;

    private HapticSettings() {
    }

    public static int clampDuration(int value) {
        return Math.max(MIN_DURATION_MS, Math.min(MAX_DURATION_MS, value));
    }
}
