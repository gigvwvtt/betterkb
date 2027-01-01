package ru.betterkb.mobile.settings.tuning;

/** Keys rendered as engine switches by the typing, gestures and precision screens. */
public final class TuningToggleGroups {
    public static final String[] CORRECTIONS = {
            "auto_correct", "autocorrect_after_punctuation", "typo_guard",
            "backspace_undo_autocorrection"};
    public static final String[] SPACES = {
            "smart_space", "doubleSpaceTapAddsPunctuation",
            "multipleSpaceTapAddsPunctuation", "autoCapsBox"};
    public static final String[] HINTS = {
            "next_word_predictions", "context_model", "emoji_suggestions",
            "auto_learn", "auto_yo"};
    public static final String[] PRIVACY = {"incognito"};
    public static final String[] PRECISION = {"record_gestures"};
    public static final String[] GESTURES = {
            "swipe_typing", "swipeLeft", "swipeRightToAddSpace",
            "holdSwipeDelete", "slide_modifiers"};

    private TuningToggleGroups() {
    }
}
