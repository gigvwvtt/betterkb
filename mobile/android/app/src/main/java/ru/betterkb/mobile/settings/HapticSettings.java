package ru.betterkb.mobile.settings;

/** Shared haptic duration preference constants and clamping. */
public final class HapticSettings {
    public static final String PREFS = "betterkb_ui";
    public static final String DURATION_KEY = "haptic_duration_ms";
    public static final int DEFAULT_DURATION_MS = 25;
    public static final int MIN_DURATION_MS = 1;
    public static final int MAX_DURATION_MS = 80;
    public static final int TICK_CURSOR_NOMINAL_MS = 8;
    public static final int TICK_GESTURE_NOMINAL_MS = 12;
    public static final int TICK_LONG_NOMINAL_MS = 20;

    private HapticSettings() {
    }

    public static int clampDuration(int value) {
        return Math.max(MIN_DURATION_MS, Math.min(MAX_DURATION_MS, value));
    }

    /** Scale a nominal tick pulse with the configured key-vibration duration. */
    public static int tickDuration(int configuredMs, int nominalMs) {
        int duration = clampDuration(configuredMs);
        int scaled = Math.round(duration * (nominalMs / (float) DEFAULT_DURATION_MS));
        return Math.max(MIN_DURATION_MS, Math.min(MAX_DURATION_MS, scaled));
    }
}
