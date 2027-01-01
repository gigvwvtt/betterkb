package ru.betterkb.mobile.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.KeyEvent;
import android.view.inputmethod.InputConnection;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class EnterKeyDispatchTest {
    @Test
    public void keyEventDecisionSendsEnterDownThenUp() {
        RecordingConnection ic = new RecordingConnection();
        EnterKeyAction.Decision decision = EnterKeyAction.decide(
                EnterKeyAction.TYPE_CLASS_TEXT,
                EnterKeyAction.IME_ACTION_UNSPECIFIED, 0, false);
        EnterKeyDispatcher.Result result = EnterKeyDispatcher.dispatch(ic, decision);
        assertEquals("key_event", result.outcome());
        assertEquals(2, ic.keyEvents.size());
        KeyEvent down = ic.keyEvents.get(0);
        KeyEvent up = ic.keyEvents.get(1);
        assertEquals(KeyEvent.ACTION_DOWN, down.getAction());
        assertEquals(KeyEvent.KEYCODE_ENTER, down.getKeyCode());
        assertEquals(KeyEvent.ACTION_UP, up.getAction());
        assertEquals(KeyEvent.KEYCODE_ENTER, up.getKeyCode());
        assertTrue(ic.editorActions.isEmpty());
    }

    @Test
    public void acceptedEditorActionUsesCustomActionIdAndSkipsKeyEvents() {
        RecordingConnection ic = new RecordingConnection();
        EnterKeyAction.Decision decision = EnterKeyAction.decide(
                EnterKeyAction.TYPE_CLASS_TEXT,
                EnterKeyAction.IME_ACTION_UNSPECIFIED, 42, true);
        EnterKeyDispatcher.Result result = EnterKeyDispatcher.dispatch(ic, decision);
        assertEquals("editor_action", result.outcome());
        assertEquals(1, ic.editorActions.size());
        assertEquals(42, (int) ic.editorActions.get(0));
        assertTrue(ic.keyEvents.isEmpty());
    }

    @Test
    public void rejectedEditorActionFallsBackToEnterKeyEvents() {
        RecordingConnection ic = new RecordingConnection();
        ic.actionResult = false;
        EnterKeyAction.Decision decision = EnterKeyAction.decide(
                EnterKeyAction.TYPE_CLASS_TEXT,
                EnterKeyAction.IME_ACTION_SEND, 0, false);
        EnterKeyDispatcher.Result result = EnterKeyDispatcher.dispatch(ic, decision);
        assertEquals("editor_action_fallback_key", result.outcome());
        assertTrue(result.fallback);
        assertEquals(1, ic.editorActions.size());
        assertEquals(4, (int) ic.editorActions.get(0));
        assertEquals(2, ic.keyEvents.size());
        assertEquals(KeyEvent.ACTION_DOWN, ic.keyEvents.get(0).getAction());
        assertEquals(KeyEvent.ACTION_UP, ic.keyEvents.get(1).getAction());
        assertEquals(KeyEvent.KEYCODE_ENTER, ic.keyEvents.get(0).getKeyCode());
        assertEquals(KeyEvent.KEYCODE_ENTER, ic.keyEvents.get(1).getKeyCode());
    }

    @Test
    public void newlineDecisionDoesNotTouchInputConnection() {
        RecordingConnection ic = new RecordingConnection();
        EnterKeyAction.Decision decision = EnterKeyAction.decide(
                EnterKeyAction.TYPE_CLASS_TEXT | EnterKeyAction.TYPE_TEXT_FLAG_MULTI_LINE,
                EnterKeyAction.IME_ACTION_SEND, 0, false);
        EnterKeyDispatcher.Result result = EnterKeyDispatcher.dispatch(ic, decision);
        assertEquals("newline", result.outcome());
        assertFalse(result.editorActionAttempted);
        assertFalse(result.keyEventAttempted);
        assertTrue(ic.editorActions.isEmpty());
        assertTrue(ic.keyEvents.isEmpty());
    }

    private static final class RecordingConnection implements InputConnection {
        final List<Integer> editorActions = new ArrayList<>();
        final List<KeyEvent> keyEvents = new ArrayList<>();
        boolean actionResult = true;

        @Override public boolean beginBatchEdit() { return true; }
        @Override public boolean clearMetaKeyStates(int states) { return true; }
        @Override public void closeConnection() {}
        @Override public boolean commitCompletion(
                android.view.inputmethod.CompletionInfo text) { return true; }
        @Override public boolean commitContent(
                android.view.inputmethod.InputContentInfo inputContentInfo,
                int flags, android.os.Bundle opts) { return true; }
        @Override public boolean commitCorrection(
                android.view.inputmethod.CorrectionInfo correctionInfo) { return true; }
        @Override public boolean commitText(CharSequence text, int newCursorPosition) {
            return true;
        }
        @Override public boolean deleteSurroundingText(int beforeLength, int afterLength) {
            return true;
        }
        @Override public boolean deleteSurroundingTextInCodePoints(
                int beforeLength, int afterLength) { return true; }
        @Override public boolean endBatchEdit() { return true; }
        @Override public boolean finishComposingText() { return true; }
        @Override public int getCursorCapsMode(int reqModes) { return 0; }
        @Override public android.view.inputmethod.ExtractedText getExtractedText(
                android.view.inputmethod.ExtractedTextRequest request, int flags) {
            return null;
        }
        @Override public android.os.Handler getHandler() { return null; }
        @Override public CharSequence getSelectedText(int flags) { return null; }
        @Override public CharSequence getTextAfterCursor(int length, int flags) { return ""; }
        @Override public CharSequence getTextBeforeCursor(int length, int flags) { return ""; }
        @Override public boolean performContextMenuAction(int id) { return true; }
        @Override public boolean performEditorAction(int editorAction) {
            editorActions.add(editorAction);
            return actionResult;
        }
        @Override public boolean performPrivateCommand(String action, android.os.Bundle data) {
            return true;
        }
        @Override public boolean reportFullscreenMode(boolean enabled) { return true; }
        @Override public boolean requestCursorUpdates(int cursorUpdateMode) { return false; }
        @Override public boolean sendKeyEvent(KeyEvent event) {
            keyEvents.add(event);
            return true;
        }
        @Override public boolean setComposingRegion(int start, int end) { return true; }
        @Override public boolean setComposingText(
                CharSequence text, int newCursorPosition) { return true; }
        @Override public boolean setSelection(int start, int end) { return true; }
    }
}
