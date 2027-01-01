package ru.betterkb.mobile.input;

import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.inputmethod.CompletionInfo;
import android.view.inputmethod.CorrectionInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputContentInfo;

import java.util.ArrayList;
import java.util.List;

final class FakeInputConnection implements InputConnection {
    final List<String> calls = new ArrayList<>();
    final List<Integer> editorActions = new ArrayList<>();
    final List<KeyEvent> keyEvents = new ArrayList<>();
    final List<String> committed = new ArrayList<>();
    boolean actionResult = true;
    boolean keyResult = true;
    boolean throwAction = false;
    boolean throwKey = false;
    int selectionStart = -1;
    int selectionEnd = -1;
    int batchDepth = 0;
    int maxBatchDepth = 0;
    int readTextCalls = 0;
    String beforeText = "";

    @Override
    public boolean beginBatchEdit() {
        calls.add("beginBatchEdit");
        batchDepth++;
        if (batchDepth > maxBatchDepth) maxBatchDepth = batchDepth;
        return true;
    }

    @Override
    public boolean clearMetaKeyStates(int states) {
        calls.add("clearMetaKeyStates:" + states);
        return true;
    }

    @Override
    public void closeConnection() {
        calls.add("closeConnection");
    }

    @Override
    public boolean commitCompletion(CompletionInfo text) {
        calls.add("commitCompletion");
        return true;
    }

    @Override
    public boolean commitContent(InputContentInfo inputContentInfo, int flags, Bundle opts) {
        calls.add("commitContent");
        return true;
    }

    @Override
    public boolean commitCorrection(CorrectionInfo correctionInfo) {
        calls.add("commitCorrection");
        return true;
    }

    @Override
    public boolean commitText(CharSequence text, int newCursorPosition) {
        calls.add("commitText:" + text);
        committed.add(text == null ? "" : text.toString());
        return true;
    }

    @Override
    public boolean deleteSurroundingText(int beforeLength, int afterLength) {
        calls.add("deleteSurroundingText:" + beforeLength + "," + afterLength);
        return true;
    }

    @Override
    public boolean deleteSurroundingTextInCodePoints(int beforeLength, int afterLength) {
        calls.add("deleteSurroundingTextInCodePoints:" + beforeLength + "," + afterLength);
        return true;
    }

    @Override
    public boolean endBatchEdit() {
        calls.add("endBatchEdit");
        batchDepth--;
        return true;
    }

    @Override
    public boolean finishComposingText() {
        calls.add("finishComposingText");
        return true;
    }

    @Override
    public int getCursorCapsMode(int reqModes) {
        return 0;
    }

    @Override
    public ExtractedText getExtractedText(ExtractedTextRequest request, int flags) {
        return null;
    }

    @Override
    public Handler getHandler() {
        return null;
    }

    @Override
    public CharSequence getSelectedText(int flags) {
        return null;
    }

    @Override
    public CharSequence getTextAfterCursor(int length, int flags) {
        return "";
    }

    @Override
    public CharSequence getTextBeforeCursor(int length, int flags) {
        readTextCalls++;
        return beforeText;
    }

    @Override
    public boolean performContextMenuAction(int id) {
        calls.add("performContextMenuAction:" + id);
        return true;
    }

    @Override
    public boolean performEditorAction(int editorAction) {
        calls.add("performEditorAction:" + editorAction);
        editorActions.add(editorAction);
        if (throwAction) throw new IllegalStateException("performEditorAction failed");
        return actionResult;
    }

    @Override
    public boolean performPrivateCommand(String action, Bundle data) {
        return true;
    }

    @Override
    public boolean reportFullscreenMode(boolean enabled) {
        return true;
    }

    @Override
    public boolean requestCursorUpdates(int cursorUpdateMode) {
        return false;
    }

    @Override
    public boolean sendKeyEvent(KeyEvent event) {
        calls.add("sendKeyEvent");
        keyEvents.add(event);
        if (throwKey) throw new IllegalStateException("sendKeyEvent failed");
        return keyResult;
    }

    @Override
    public boolean setComposingRegion(int start, int end) {
        calls.add("setComposingRegion:" + start + "," + end);
        return true;
    }

    @Override
    public boolean setComposingText(CharSequence text, int newCursorPosition) {
        calls.add("setComposingText:" + text);
        return true;
    }

    @Override
    public boolean setSelection(int start, int end) {
        calls.add("setSelection:" + start + "," + end);
        selectionStart = start;
        selectionEnd = end;
        return true;
    }
}
