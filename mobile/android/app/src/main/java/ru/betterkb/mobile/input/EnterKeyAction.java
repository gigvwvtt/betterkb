package ru.betterkb.mobile.input;

/**
 * Pure-Java Android Enter key decision. Mirrors the relevant InputType and
 * EditorInfo constants without depending on Android classes so the full matrix
 * is covered by JVM unit tests.
 */
public final class EnterKeyAction {
    public static final int TYPE_NULL = 0x00000000;
    public static final int TYPE_CLASS_MASK = 0x0000000f;
    public static final int TYPE_CLASS_TEXT = 0x00000001;
    public static final int TYPE_CLASS_NUMBER = 0x00000002;
    public static final int TYPE_CLASS_PHONE = 0x00000003;
    public static final int TYPE_CLASS_DATETIME = 0x00000004;

    public static final int TYPE_TEXT_FLAG_MULTI_LINE = 0x00020000;
    public static final int TYPE_TEXT_FLAG_IME_MULTI_LINE = 0x00040000;

    public static final int IME_MASK_ACTION = 0x000000ff;
    public static final int IME_ACTION_UNSPECIFIED = 0x00000000;
    public static final int IME_ACTION_NONE = 0x00000001;
    public static final int IME_ACTION_GO = 0x00000002;
    public static final int IME_ACTION_SEARCH = 0x00000003;
    public static final int IME_ACTION_SEND = 0x00000004;
    public static final int IME_ACTION_NEXT = 0x00000005;
    public static final int IME_ACTION_DONE = 0x00000006;
    public static final int IME_ACTION_PREVIOUS = 0x00000007;
    public static final int IME_FLAG_NO_ENTER_ACTION = 0x40000000;

    public enum Kind {
        NEWLINE,
        EDITOR_ACTION,
        KEY_EVENT
    }

    public static final class Decision {
        public final Kind kind;
        public final int actionId;
        public final String reason;

        Decision(Kind kind, int actionId, String reason) {
            this.kind = kind;
            this.actionId = actionId;
            this.reason = reason;
        }

        @Override
        public String toString() {
            return kind + "(" + reason + ", action=" + actionId + ")";
        }
    }

    private static final Decision NO_EDITOR_INFO =
            new Decision(Kind.NEWLINE, 0, "no_editor_info");

    private EnterKeyAction() {}

    public static boolean isMultilineText(int inputType) {
        if ((inputType & TYPE_CLASS_MASK) != TYPE_CLASS_TEXT) return false;
        return (inputType & (TYPE_TEXT_FLAG_MULTI_LINE
                | TYPE_TEXT_FLAG_IME_MULTI_LINE)) != 0;
    }

    public static boolean hasNoEnterAction(int imeOptions) {
        return (imeOptions & IME_FLAG_NO_ENTER_ACTION) != 0;
    }

    public static Decision noEditorInfo() {
        return NO_EDITOR_INFO;
    }

    public static Decision decide(int inputType, int imeOptions, int actionId,
                                  boolean hasActionLabel) {
        if (hasNoEnterAction(imeOptions)) {
            return new Decision(Kind.NEWLINE, 0, "no_enter_action");
        }
        int cls = inputType & TYPE_CLASS_MASK;
        if (cls == TYPE_CLASS_TEXT && (inputType & TYPE_TEXT_FLAG_MULTI_LINE) != 0) {
            return new Decision(Kind.NEWLINE, 0, "multiline_text");
        }
        if (cls == TYPE_CLASS_TEXT && (inputType & TYPE_TEXT_FLAG_IME_MULTI_LINE) != 0) {
            return new Decision(Kind.NEWLINE, 0, "multiline_ime");
        }
        if (hasActionLabel && actionId != 0) {
            return new Decision(Kind.EDITOR_ACTION, actionId, "custom_action");
        }
        int action = imeOptions & IME_MASK_ACTION;
        switch (action) {
            case IME_ACTION_GO:
                return new Decision(Kind.EDITOR_ACTION, action, "action_go");
            case IME_ACTION_SEARCH:
                return new Decision(Kind.EDITOR_ACTION, action, "action_search");
            case IME_ACTION_SEND:
                return new Decision(Kind.EDITOR_ACTION, action, "action_send");
            case IME_ACTION_NEXT:
                return new Decision(Kind.EDITOR_ACTION, action, "action_next");
            case IME_ACTION_DONE:
                return new Decision(Kind.EDITOR_ACTION, action, "action_done");
            case IME_ACTION_PREVIOUS:
                return new Decision(Kind.EDITOR_ACTION, action, "action_previous");
            case IME_ACTION_UNSPECIFIED:
            case IME_ACTION_NONE:
                break;
            default:
                return new Decision(Kind.EDITOR_ACTION, action, "action_other");
        }
        if (cls == TYPE_CLASS_TEXT) {
            if (action == IME_ACTION_NONE) {
                return new Decision(Kind.KEY_EVENT, 0, "single_line_none");
            }
            return new Decision(Kind.KEY_EVENT, 0, "single_line_unspecified");
        }
        if (inputType == TYPE_NULL) {
            return new Decision(Kind.KEY_EVENT, 0, "type_null_no_action");
        }
        return new Decision(Kind.KEY_EVENT, 0, "non_text_no_action");
    }
}
