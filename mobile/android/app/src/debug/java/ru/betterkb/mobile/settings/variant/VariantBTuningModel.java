package ru.betterkb.mobile.settings.variant;

/**
 * Pure illustration logic for the tuning example. Threshold values come from
 * the real Blood calibration catalog; the example only explains how those
 * knobs shift the demonstrated decision and never represents engine output.
 */
public final class VariantBTuningModel {
    public static final String WORD_BEFORE = "превет";
    public static final String WORD_AFTER = "привет";

    public enum Status {
        OFF,
        LEFT_STRICT,
        FIXED,
        FIXED_PUNCT
    }

    public static final class Example {
        public final String typedText;
        public final String fixedText;
        public final String beforeWord;
        public final String afterWord;
        public final Status status;
        public final boolean evidenceDictionary;
        public final boolean evidenceFrequency;
        public final boolean evidenceContext;
        public final int evidenceCount;
        public final boolean nextSuggestions;
        public final boolean emojiSuggestions;
        public final boolean swipeActive;

        Example(String typedText, String fixedText, String beforeWord, String afterWord,
                Status status, boolean evidenceDictionary, boolean evidenceFrequency,
                boolean evidenceContext, boolean nextSuggestions, boolean emojiSuggestions,
                boolean swipeActive) {
            this.typedText = typedText;
            this.fixedText = fixedText;
            this.beforeWord = beforeWord;
            this.afterWord = afterWord;
            this.status = status;
            this.evidenceDictionary = evidenceDictionary;
            this.evidenceFrequency = evidenceFrequency;
            this.evidenceContext = evidenceContext;
            this.evidenceCount = (evidenceDictionary ? 1 : 0)
                    + (evidenceFrequency ? 1 : 0) + (evidenceContext ? 1 : 0);
            this.nextSuggestions = nextSuggestions;
            this.emojiSuggestions = emojiSuggestions;
            this.swipeActive = swipeActive;
        }

        public boolean corrected() {
            return status == Status.FIXED || status == Status.FIXED_PUNCT;
        }
    }

    private VariantBTuningModel() {
    }

    public static Example evaluate(boolean autoCorrect, boolean autocorrectAfterPunctuation,
            boolean smartSpace, boolean nextWordPredictions, boolean contextModel,
            boolean emojiSuggestions, boolean swipeTyping, double confidenceKnown,
            double evidenceKnown, double marginKnown) {
        boolean thresholdsRelaxedEnough = confidenceKnown <= 0.50
                && evidenceKnown <= 0.75 && marginKnown <= 0.15;
        Status status;
        String fixed;
        String after;
        if (!autoCorrect) {
            status = Status.OFF;
            fixed = "привет " + WORD_BEFORE + " дела";
            after = WORD_BEFORE;
        } else if (!thresholdsRelaxedEnough) {
            status = Status.LEFT_STRICT;
            fixed = "привет " + WORD_BEFORE + " дела";
            after = WORD_BEFORE;
        } else if (autocorrectAfterPunctuation && smartSpace) {
            status = Status.FIXED_PUNCT;
            fixed = "привет, " + WORD_AFTER + ", дела.";
            after = WORD_AFTER;
        } else {
            status = Status.FIXED;
            fixed = "привет " + WORD_AFTER + " дела";
            after = WORD_AFTER;
        }
        boolean dict = autoCorrect && confidenceKnown <= 0.50;
        boolean freq = autoCorrect && evidenceKnown <= 0.65;
        boolean context = autoCorrect && contextModel && confidenceKnown <= 0.45;
        return new Example("привет " + WORD_BEFORE + " дела", fixed, WORD_BEFORE, after,
                status, dict, freq, context, nextWordPredictions, emojiSuggestions,
                swipeTyping);
    }

    public static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) return min;
        return Math.max(min, Math.min(max, value));
    }

    public static double snapToStep(double value, double min, double max, double step) {
        if (!(step > 0.0) || Double.isNaN(step)) return clamp(value, min, max);
        double snapped = min + Math.rint((value - min) / step) * step;
        if (snapped < min) snapped = min;
        if (snapped > max) snapped = max;
        return snapped;
    }

    public static boolean differs(double current, double reference, double step) {
        double tolerance = Math.max(1e-9, Math.abs(step) * 0.25);
        return Math.abs(current - reference) > tolerance;
    }
}
