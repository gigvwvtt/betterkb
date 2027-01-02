package ru.betterkb.mobile.settings;

import ru.betterkb.mobile.settings.core.PrefsGateway;

/**
 * Persistent bounds, defaults and normalization for the candidate strip
 * show/hide animation. Values live in {@code betterkb_ui}.
 */
public final class StripMotionSettings {
    public static final String PREFS = "betterkb_ui";
    public static final String DURATION_KEY = "strip_anim_duration_ms";
    public static final String SLIDE_KEY = "strip_anim_slide_dp";
    public static final String EASE_KEY = "strip_anim_ease_pct";

    public static final int MIN_DURATION_MS = 60;
    public static final int MAX_DURATION_MS = 400;
    public static final int DEFAULT_DURATION_MS = 200;
    public static final int DURATION_STEP_MS = 10;

    public static final int MIN_SLIDE_DP = 0;
    public static final int MAX_SLIDE_DP = 12;
    public static final int DEFAULT_SLIDE_DP = 6;
    public static final int SLIDE_STEP_DP = 1;

    public static final int MIN_EASE_PERCENT = 0;
    public static final int MAX_EASE_PERCENT = 100;
    public static final int DEFAULT_EASE_PERCENT = 65;
    public static final int EASE_STEP_PERCENT = 5;

    private StripMotionSettings() {}

    public static final class Values {
        public final int durationMs;
        public final int slideDp;
        public final int easePercent;

        public Values(int durationMs, int slideDp, int easePercent) {
            this.durationMs = durationMs;
            this.slideDp = slideDp;
            this.easePercent = easePercent;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Values)) return false;
            Values that = (Values) other;
            return durationMs == that.durationMs && slideDp == that.slideDp
                    && easePercent == that.easePercent;
        }

        @Override
        public int hashCode() {
            int result = durationMs;
            result = 31 * result + slideDp;
            result = 31 * result + easePercent;
            return result;
        }

        @Override
        public String toString() {
            return "Values(durationMs=" + durationMs + ", slideDp=" + slideDp
                    + ", easePercent=" + easePercent + ")";
        }
    }

    public static int clampDuration(int value) {
        return Math.max(MIN_DURATION_MS, Math.min(MAX_DURATION_MS, value));
    }

    public static int clampSlide(int value) {
        return Math.max(MIN_SLIDE_DP, Math.min(MAX_SLIDE_DP, value));
    }

    public static int clampEase(int value) {
        return Math.max(MIN_EASE_PERCENT, Math.min(MAX_EASE_PERCENT, value));
    }

    public static Values normalize(int durationMs, int slideDp, int easePercent) {
        return new Values(clampDuration(durationMs), clampSlide(slideDp),
                clampEase(easePercent));
    }

    public static Values defaults() {
        return new Values(DEFAULT_DURATION_MS, DEFAULT_SLIDE_DP, DEFAULT_EASE_PERCENT);
    }

    public static Values load(PrefsGateway prefs) {
        if (prefs == null) return defaults();
        return normalize(
                prefs.getInt(DURATION_KEY, DEFAULT_DURATION_MS),
                prefs.getInt(SLIDE_KEY, DEFAULT_SLIDE_DP),
                prefs.getInt(EASE_KEY, DEFAULT_EASE_PERCENT));
    }

    public static void save(PrefsGateway prefs, int durationMs, int slideDp, int easePercent) {
        if (prefs == null) return;
        Values values = normalize(durationMs, slideDp, easePercent);
        prefs.edit()
                .putInt(DURATION_KEY, values.durationMs)
                .putInt(SLIDE_KEY, values.slideDp)
                .putInt(EASE_KEY, values.easePercent)
                .apply();
    }
}
