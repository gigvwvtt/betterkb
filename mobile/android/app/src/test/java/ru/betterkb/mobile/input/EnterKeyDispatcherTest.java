package ru.betterkb.mobile.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import ru.betterkb.mobile.input.EnterKeyAction.Decision;
import ru.betterkb.mobile.input.EnterKeyDispatcher.Result;

public class EnterKeyDispatcherTest {
    private static Decision decision(int inputType, int imeOptions) {
        return EnterKeyAction.decide(inputType, imeOptions, 0, false);
    }

    @Test
    public void newlineDecisionDoesNotTouchInputConnection() {
        FakeInputConnection ic = new FakeInputConnection();
        Decision d = decision(EnterKeyAction.TYPE_CLASS_TEXT,
                EnterKeyAction.IME_FLAG_NO_ENTER_ACTION | EnterKeyAction.IME_ACTION_SEND);
        Result result = EnterKeyDispatcher.dispatch(ic, d, keyAction -> null);
        assertEquals(EnterKeyAction.Kind.NEWLINE, result.kind);
        assertEquals("newline", result.outcome());
        assertFalse(result.editorActionAttempted);
        assertFalse(result.keyEventAttempted);
        assertTrue(ic.calls.isEmpty());
    }

    @Test
    public void acceptedEditorActionUsesExactStandardAndCustomActionId() {
        FakeInputConnection ic = new FakeInputConnection();
        Decision send = decision(EnterKeyAction.TYPE_CLASS_TEXT,
                EnterKeyAction.IME_ACTION_SEND);
        Result result = EnterKeyDispatcher.dispatch(ic, send, keyAction -> null);
        assertEquals("editor_action", result.outcome());
        assertTrue(result.editorActionAccepted);
        assertFalse(result.keyEventAttempted);
        assertEquals(Collections.singletonList(4), ic.editorActions);
        assertTrue(ic.keyEvents.isEmpty());

        FakeInputConnection customIc = new FakeInputConnection();
        Decision custom = EnterKeyAction.decide(EnterKeyAction.TYPE_CLASS_TEXT,
                EnterKeyAction.IME_ACTION_UNSPECIFIED, 42, true);
        Result customResult = EnterKeyDispatcher.dispatch(customIc, custom, keyAction -> null);
        assertEquals("editor_action", customResult.outcome());
        assertEquals(Collections.singletonList(42), customIc.editorActions);
        assertTrue(customIc.keyEvents.isEmpty());
    }

    @Test
    public void rejectedEditorActionFallsBackToKeySequence() {
        FakeInputConnection ic = new FakeInputConnection();
        ic.actionResult = false;
        Decision d = decision(EnterKeyAction.TYPE_CLASS_TEXT,
                EnterKeyAction.IME_ACTION_SEARCH);
        Result result = EnterKeyDispatcher.dispatch(ic, d, keyAction -> null);
        assertEquals(EnterKeyAction.Kind.EDITOR_ACTION, result.kind);
        assertEquals("editor_action_fallback_key", result.outcome());
        assertTrue(result.editorActionAttempted);
        assertFalse(result.editorActionAccepted);
        assertTrue(result.fallback);
        assertTrue(result.keyEventAttempted);
        assertTrue(result.keyEventDownSent);
        assertTrue(result.keyEventUpSent);
        assertEquals(Collections.singletonList(3), ic.editorActions);
        assertEquals(2, ic.keyEvents.size());
        assertEquals(Arrays.asList("performEditorAction:3", "sendKeyEvent", "sendKeyEvent"),
                ic.calls);
    }

    @Test
    public void throwingEditorActionFallsBackAndReportsExceptionName() {
        FakeInputConnection ic = new FakeInputConnection();
        ic.throwAction = true;
        Decision d = decision(EnterKeyAction.TYPE_CLASS_TEXT,
                EnterKeyAction.IME_ACTION_DONE);
        Result result = EnterKeyDispatcher.dispatch(ic, d, keyAction -> null);
        assertEquals("editor_action_fallback_key", result.outcome());
        assertEquals("IllegalStateException", result.exception);
        assertTrue(result.fallback);
        assertEquals(2, ic.keyEvents.size());
    }

    @Test
    public void keyEventDecisionSendsDownThenUpSequence() {
        FakeInputConnection ic = new FakeInputConnection();
        Decision d = decision(EnterKeyAction.TYPE_CLASS_TEXT,
                EnterKeyAction.IME_ACTION_UNSPECIFIED);
        Result result = EnterKeyDispatcher.dispatch(ic, d, keyAction -> null);
        assertEquals(EnterKeyAction.Kind.KEY_EVENT, result.kind);
        assertEquals("key_event", result.outcome());
        assertFalse(result.editorActionAttempted);
        assertTrue(result.keyEventAttempted);
        assertTrue(result.keyEventDownSent);
        assertTrue(result.keyEventUpSent);
        assertFalse(result.fallback);
        assertTrue(ic.editorActions.isEmpty());
        assertEquals(2, ic.keyEvents.size());
        assertEquals(Arrays.asList("sendKeyEvent", "sendKeyEvent"), ic.calls);
    }

    @Test
    public void keyEventFailureReportsFailedOutcome() {
        FakeInputConnection ic = new FakeInputConnection();
        ic.keyResult = false;
        Decision d = decision(EnterKeyAction.TYPE_CLASS_TEXT,
                EnterKeyAction.IME_ACTION_NONE);
        Result result = EnterKeyDispatcher.dispatch(ic, d, keyAction -> null);
        assertEquals("key_event_failed", result.outcome());
        assertFalse(result.keyEventDownSent);
        assertFalse(result.keyEventUpSent);
    }

    @Test
    public void nullInputConnectionIsSafeForEveryDecision() {
        Result newline = EnterKeyDispatcher.dispatch(null,
                EnterKeyAction.noEditorInfo(), keyAction -> null);
        assertEquals("newline", newline.outcome());

        Result action = EnterKeyDispatcher.dispatch(null,
                decision(EnterKeyAction.TYPE_CLASS_TEXT, EnterKeyAction.IME_ACTION_SEND),
                keyAction -> null);
        assertEquals("no_connection", action.outcome());
        assertFalse(action.editorActionAttempted);
        assertFalse(action.fallback);
        assertNull(action.exception);

        Result key = EnterKeyDispatcher.dispatch(null,
                decision(EnterKeyAction.TYPE_CLASS_TEXT,
                        EnterKeyAction.IME_ACTION_UNSPECIFIED), keyAction -> null);
        assertEquals("no_connection", key.outcome());
        assertFalse(key.keyEventAttempted);
    }
}
