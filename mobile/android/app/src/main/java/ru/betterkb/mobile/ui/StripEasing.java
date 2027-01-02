package ru.betterkb.mobile.ui;

import ru.betterkb.mobile.settings.StripMotionSettings;

/** Pure easing helpers for the bounded candidate strip show/hide transition. */
public final class StripEasing {
    public static final int DEFAULT_EASE_PERCENT = StripMotionSettings.DEFAULT_EASE_PERCENT;

    private StripEasing() {}

    public static float clamp01(float value) {
        if (!(value > 0f)) return 0f;
        return Math.min(1f, value);
    }

    public static float progress(long elapsedMs, long durationMs) {
        if (durationMs <= 0L) return 1f;
        if (elapsedMs <= 0L) return 0f;
        return Math.min(1f, elapsedMs / (float) durationMs);
    }

    /**
     * Ease-out curve controlled by the generic slider bounds. At 0% the curve is
     * linear; at 100% it is cubic decelerate. The exponent moves smoothly from
     * 1 to 3 so the configured easing strength has a visible but bounded effect.
     */
    public static float easeOut(float fraction, int easePercent) {
        float t = clamp01(fraction);
        float strength = Math.max(0f, Math.min(1f, easePercent / 100f));
        float exponent = 1f + 2f * strength;
        if (exponent <= 1.0001f) return t;
        return 1f - (float) Math.pow(1f - t, exponent);
    }
}
