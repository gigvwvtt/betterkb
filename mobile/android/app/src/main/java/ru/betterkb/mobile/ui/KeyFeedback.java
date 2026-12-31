package ru.betterkb.mobile.ui;

/** Pure key-kind to feedback sound category policy. */
public final class KeyFeedback {
    public enum Sound { CLICK, STANDARD, SPACE, DELETE, RETURN }

    public static final int KIND_LETTER = 1;
    public static final int KIND_SHIFT = 2;
    public static final int KIND_ENTER = 3;
    public static final int KIND_SPACE = 5;
    public static final int KIND_DELETE = 6;
    public static final int KIND_MAGIC = 13;
    public static final int KIND_PUNCTUATION = 14;
    public static final int KIND_NUMBERS = 15;
    public static final int KIND_EMOJI = 16;
    public static final int KIND_ACTION = 17;
    public static final int KIND_CAPS_LOCK = 23;

    private KeyFeedback() {}

    public static Sound soundForKind(int kind) {
        switch (kind) {
            case KIND_SPACE:
                return Sound.SPACE;
            case KIND_DELETE:
                return Sound.DELETE;
            case KIND_ENTER:
                return Sound.RETURN;
            case KIND_LETTER:
            case KIND_SHIFT:
            case KIND_CAPSLOCK:
            case KIND_PUNCTUATION:
            case KIND_NUMBERS:
                return Sound.STANDARD;
            default:
                return Sound.CLICK;
        }
    }
}
