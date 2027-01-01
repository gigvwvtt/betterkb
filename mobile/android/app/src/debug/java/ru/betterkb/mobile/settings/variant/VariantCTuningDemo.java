package ru.betterkb.mobile.settings.variant;

/**
 * Illustrative "превет -> привет" example driven by real Blood calibration
 * parameters and their catalog defaults. This never alters engine policy; it
 * only visualizes the current threshold values.
 */
public final class VariantCTuningDemo {
    public static final String KEY_CONFIDENCE = "calibration.confidence_oov.ru.medium";
    public static final String KEY_EVIDENCE = "calibration.evidence_oov.ru.medium";
    public static final String KEY_MARGIN = "calibration.margin_known.ru.short";

    public static final int REASON_FIXED = 0;
    public static final int REASON_AUTOCORRECT_OFF = 1;
    public static final int REASON_CONFIDENCE_ABOVE_DEFAULT = 2;
    public static final int REASON_EVIDENCE_ABOVE_DEFAULT = 3;
    public static final int REASON_MARGIN_ABOVE_DEFAULT = 4;

    private static final double EPSILON = 1e-9;

    public static final class Result {
        public final boolean corrected;
        public final int reason;
        public final boolean confidenceAboveDefault;
        public final boolean evidenceAboveDefault;
        public final boolean marginAboveDefault;

        Result(boolean corrected, int reason, boolean confidenceAboveDefault,
                boolean evidenceAboveDefault, boolean marginAboveDefault) {
            this.corrected = corrected;
            this.reason = reason;
            this.confidenceAboveDefault = confidenceAboveDefault;
            this.evidenceAboveDefault = evidenceAboveDefault;
            this.marginAboveDefault = marginAboveDefault;
        }
    }

    private VariantCTuningDemo() {}

    public static boolean isAboveDefault(double value, double defaultValue) {
        return value > defaultValue + EPSILON;
    }

    public static Result evaluate(boolean autoCorrect,
            double confidence, double confidenceDefault,
            double evidence, double evidenceDefault,
            double margin, double marginDefault) {
        boolean confHigh = isAboveDefault(confidence, confidenceDefault);
        boolean evHigh = isAboveDefault(evidence, evidenceDefault);
        boolean marginHigh = isAboveDefault(margin, marginDefault);
        int reason;
        if (!autoCorrect) {
            reason = REASON_AUTOCORRECT_OFF;
        } else if (confHigh) {
            reason = REASON_CONFIDENCE_ABOVE_DEFAULT;
        } else if (evHigh) {
            reason = REASON_EVIDENCE_ABOVE_DEFAULT;
        } else if (marginHigh) {
            reason = REASON_MARGIN_ABOVE_DEFAULT;
        } else {
            reason = REASON_FIXED;
        }
        return new Result(reason == REASON_FIXED, reason,
                confHigh, evHigh, marginHigh);
    }
}
