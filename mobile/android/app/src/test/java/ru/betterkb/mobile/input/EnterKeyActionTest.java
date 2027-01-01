package ru.betterkb.mobile.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import ru.betterkb.mobile.input.EnterKeyAction.Decision;
import ru.betterkb.mobile.input.EnterKeyAction.Kind;

public class EnterKeyActionTest {
    private static final int TEXT = EnterKeyAction.TYPE_CLASS_TEXT;
    private static final int MULTILINE =
            TEXT | EnterKeyAction.TYPE_TEXT_FLAG_MULTI_LINE;
    private static final int IME_MULTILINE =
            TEXT | EnterKeyAction.TYPE_TEXT_FLAG_IME_MULTI_LINE;
    private static final int NO_ENTER = EnterKeyAction.IME_FLAG_NO_ENTER_ACTION;

    private static Decision decide(int inputType, int imeOptions) {
        return EnterKeyAction.decide(inputType, imeOptions, 0, false);
    }

    private static void assertDecision(Decision decision, Kind kind, int actionId,
                                       String reason) {
        assertEquals(kind, decision.kind);
        assertEquals(actionId, decision.actionId);
        assertEquals(reason, decision.reason);
    }

    @Test
    public void constantsMatchAndroidContract() {
        assertEquals(android.text.InputType.TYPE_NULL, EnterKeyAction.TYPE_NULL);
        assertEquals(android.text.InputType.TYPE_CLASS_TEXT, EnterKeyAction.TYPE_CLASS_TEXT);
        assertEquals(android.text.InputType.TYPE_CLASS_NUMBER, EnterKeyAction.TYPE_CLASS_NUMBER);
        assertEquals(android.text.InputType.TYPE_CLASS_PHONE, EnterKeyAction.TYPE_CLASS_PHONE);
        assertEquals(android.text.InputType.TYPE_CLASS_DATETIME,
                EnterKeyAction.TYPE_CLASS_DATETIME);
        assertEquals(android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE,
                EnterKeyAction.TYPE_TEXT_FLAG_MULTI_LINE);
        assertEquals(android.text.InputType.TYPE_TEXT_FLAG_IME_MULTI_LINE,
                EnterKeyAction.TYPE_TEXT_FLAG_IME_MULTI_LINE);
        assertEquals(android.view.inputmethod.EditorInfo.IME_MASK_ACTION,
                EnterKeyAction.IME_MASK_ACTION);
        assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_NONE,
                EnterKeyAction.IME_ACTION_NONE);
        assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_GO,
                EnterKeyAction.IME_ACTION_GO);
        assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH,
                EnterKeyAction.IME_ACTION_SEARCH);
        assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_SEND,
                EnterKeyAction.IME_ACTION_SEND);
        assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT,
                EnterKeyAction.IME_ACTION_NEXT);
        assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_DONE,
                EnterKeyAction.IME_ACTION_DONE);
        assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_PREVIOUS,
                EnterKeyAction.IME_ACTION_PREVIOUS);
        assertEquals(android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION,
                EnterKeyAction.IME_FLAG_NO_ENTER_ACTION);
    }

    @Test
    public void singleLineTextMapsConcreteActionsToEditorAction() {
        assertDecision(decide(TEXT, EnterKeyAction.IME_ACTION_GO),
                Kind.EDITOR_ACTION, 2, "action_go");
        assertDecision(decide(TEXT, EnterKeyAction.IME_ACTION_SEARCH),
                Kind.EDITOR_ACTION, 3, "action_search");
        assertDecision(decide(TEXT, EnterKeyAction.IME_ACTION_SEND),
                Kind.EDITOR_ACTION, 4, "action_send");
        assertDecision(decide(TEXT, EnterKeyAction.IME_ACTION_NEXT),
                Kind.EDITOR_ACTION, 5, "action_next");
        assertDecision(decide(TEXT, EnterKeyAction.IME_ACTION_DONE),
                Kind.EDITOR_ACTION, 6, "action_done");
        assertDecision(decide(TEXT, EnterKeyAction.IME_ACTION_PREVIOUS),
                Kind.EDITOR_ACTION, 7, "action_previous");
    }

    @Test
    public void singleLineTextWithNoActionFallsBackToKeyEvent() {
        assertDecision(decide(TEXT, EnterKeyAction.IME_ACTION_UNSPECIFIED),
                Kind.KEY_EVENT, 0, "single_line_unspecified");
        assertDecision(decide(TEXT, EnterKeyAction.IME_ACTION_NONE),
                Kind.KEY_EVENT, 0, "single_line_none");
        assertDecision(decide(TEXT, 0),
                Kind.KEY_EVENT, 0, "single_line_unspecified");
    }

    @Test
    public void customActionLabelUsesActionId() {
        Decision d = EnterKeyAction.decide(TEXT, EnterKeyAction.IME_ACTION_UNSPECIFIED,
                100, true);
        assertDecision(d, Kind.EDITOR_ACTION, 100, "custom_action");

        Decision overBits = EnterKeyAction.decide(TEXT, EnterKeyAction.IME_ACTION_SEND,
                100, true);
        assertDecision(overBits, Kind.EDITOR_ACTION, 100, "custom_action");

        Decision noLabel = EnterKeyAction.decide(TEXT, EnterKeyAction.IME_ACTION_UNSPECIFIED,
                100, false);
        assertDecision(noLabel, Kind.KEY_EVENT, 0, "single_line_unspecified");

        Decision zeroId = EnterKeyAction.decide(TEXT, EnterKeyAction.IME_ACTION_UNSPECIFIED,
                0, true);
        assertDecision(zeroId, Kind.KEY_EVENT, 0, "single_line_unspecified");

        Decision labelWithStandardBits = EnterKeyAction.decide(TEXT,
                EnterKeyAction.IME_ACTION_DONE, 0, true);
        assertDecision(labelWithStandardBits, Kind.EDITOR_ACTION, 6, "action_done");
    }

    @Test
    public void multilineTextAlwaysInsertsNewline() {
        assertDecision(decide(MULTILINE, 0),
                Kind.NEWLINE, 0, "multiline_text");
        assertDecision(decide(MULTILINE, EnterKeyAction.IME_ACTION_SEND),
                Kind.NEWLINE, 0, "multiline_text");
        assertDecision(EnterKeyAction.decide(MULTILINE,
                        EnterKeyAction.IME_ACTION_UNSPECIFIED, 100, true),
                Kind.NEWLINE, 0, "multiline_text");
        assertDecision(decide(IME_MULTILINE, 0),
                Kind.NEWLINE, 0, "multiline_ime");
        assertDecision(decide(IME_MULTILINE, EnterKeyAction.IME_ACTION_GO),
                Kind.NEWLINE, 0, "multiline_ime");
        assertDecision(decide(MULTILINE | EnterKeyAction.TYPE_TEXT_FLAG_IME_MULTI_LINE,
                        EnterKeyAction.IME_ACTION_DONE),
                Kind.NEWLINE, 0, "multiline_text");
    }

    @Test
    public void noEnterActionFlagForcesNewlineEvenWithActions() {
        assertDecision(decide(TEXT, NO_ENTER | EnterKeyAction.IME_ACTION_SEND),
                Kind.NEWLINE, 0, "no_enter_action");
        assertDecision(decide(TEXT, NO_ENTER | EnterKeyAction.IME_ACTION_DONE),
                Kind.NEWLINE, 0, "no_enter_action");
        assertDecision(decide(MULTILINE, NO_ENTER | EnterKeyAction.IME_ACTION_SEND),
                Kind.NEWLINE, 0, "no_enter_action");
        assertDecision(EnterKeyAction.decide(TEXT, NO_ENTER, 100, true),
                Kind.NEWLINE, 0, "no_enter_action");
        assertDecision(decide(TEXT, NO_ENTER),
                Kind.NEWLINE, 0, "no_enter_action");
    }

    @Test
    public void nonTextAndNullTypesBehaveAsSingleLineFields() {
        int number = EnterKeyAction.TYPE_CLASS_NUMBER;
        int phone = EnterKeyAction.TYPE_CLASS_PHONE;
        int datetime = EnterKeyAction.TYPE_CLASS_DATETIME;
        assertDecision(decide(number, 0),
                Kind.KEY_EVENT, 0, "non_text_no_action");
        assertDecision(decide(phone, EnterKeyAction.IME_ACTION_NONE),
                Kind.KEY_EVENT, 0, "non_text_no_action");
        assertDecision(decide(datetime, EnterKeyAction.IME_ACTION_UNSPECIFIED),
                Kind.KEY_EVENT, 0, "non_text_no_action");
        assertDecision(decide(number, EnterKeyAction.IME_ACTION_NEXT),
                Kind.EDITOR_ACTION, 5, "action_next");
        assertDecision(decide(phone, EnterKeyAction.IME_ACTION_SEARCH),
                Kind.EDITOR_ACTION, 3, "action_search");
        assertDecision(decide(number, EnterKeyAction.TYPE_TEXT_FLAG_MULTI_LINE),
                Kind.KEY_EVENT, 0, "non_text_no_action");
        assertDecision(decide(number, EnterKeyAction.TYPE_TEXT_FLAG_IME_MULTI_LINE),
                Kind.KEY_EVENT, 0, "non_text_no_action");
        assertDecision(decide(number, NO_ENTER | EnterKeyAction.IME_ACTION_SEND),
                Kind.NEWLINE, 0, "no_enter_action");
        assertDecision(decide(EnterKeyAction.TYPE_NULL, 0),
                Kind.KEY_EVENT, 0, "type_null_no_action");
        assertDecision(decide(EnterKeyAction.TYPE_NULL, EnterKeyAction.IME_ACTION_GO),
                Kind.EDITOR_ACTION, 2, "action_go");
        assertDecision(decide(EnterKeyAction.TYPE_NULL,
                        NO_ENTER | EnterKeyAction.IME_ACTION_SEND),
                Kind.NEWLINE, 0, "no_enter_action");
    }

    @Test
    public void unknownActionBitsPassThroughAsEditorAction() {
        Decision d = decide(TEXT, 9);
        assertDecision(d, Kind.EDITOR_ACTION, 9, "action_other");
    }

    @Test
    public void noEditorInfoFallsBackToNewline() {
        Decision d = EnterKeyAction.noEditorInfo();
        assertDecision(d, Kind.NEWLINE, 0, "no_editor_info");
    }

    @Test
    public void snapshotDelegatesDecisionAndFlags() {
        EditorInfoSnapshot search = new EditorInfoSnapshot(
                TEXT, EnterKeyAction.IME_ACTION_SEARCH, 0, "", "com.example.search");
        assertEquals(Kind.EDITOR_ACTION, search.decision().kind);
        assertEquals(3, search.decision().actionId);
        assertFalse(search.multiline());
        assertFalse(search.noEnterAction());
        assertFalse(search.hasActionLabel());

        EditorInfoSnapshot custom = new EditorInfoSnapshot(
                MULTILINE, NO_ENTER, 77, "Send", "com.example.chat");
        assertTrue(custom.multiline());
        assertTrue(custom.noEnterAction());
        assertTrue(custom.hasActionLabel());
        assertEquals(Kind.NEWLINE, custom.decision().kind);
        assertEquals("no_enter_action", custom.decision().reason);
        assertEquals("com.example.chat", custom.packageName);
    }
}
