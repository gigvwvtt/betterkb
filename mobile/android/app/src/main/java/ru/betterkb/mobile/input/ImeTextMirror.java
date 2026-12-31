package ru.betterkb.mobile.input;

import android.view.inputmethod.InputConnection;

import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;

/**
 * Mirrors the engine text into the host field using the smallest suffix edit
 * and filters self-triggered selection updates.
 */
public final class ImeTextMirror {
    private String lastCommitted = "";
    private int lastSelection = -1;
    private int expectedSelection = -1;
    private boolean syncing = false;
    private boolean hadInput = false;

    public void resetForNewInput() {
        hadInput = false;
        lastSelection = -1;
        expectedSelection = -1;
    }

    public void finishInput() {
        hadInput = false;
    }

    public String readFieldText(InputConnection ic) {
        if (ic == null) return "";
        CharSequence before = ic.getTextBeforeCursor(4096, 0);
        return before == null ? "" : before.toString();
    }

    public void beginField(String text) {
        lastCommitted = text;
        lastSelection = -1;
        expectedSelection = -1;
        hadInput = true;
    }

    public String handleSelection(int newSelStart, int newSelEnd, InputConnection ic) {
        if (syncing) return null;
        if (!hadInput) return null;
        if (newSelStart != newSelEnd) {
            lastSelection = -1;
            expectedSelection = -1;
            return null;
        }
        if (expectedSelection >= 0 && newSelStart == expectedSelection) {
            lastSelection = newSelStart;
            expectedSelection = -1;
            return null;
        }
        lastSelection = newSelEnd;
        expectedSelection = -1;
        if (ic == null) return null;
        String text = readFieldText(ic);
        if (!text.equals(lastCommitted)) {
            lastCommitted = text;
            return text;
        }
        return null;
    }

    public void setSelection(InputConnection ic, int start, int end) {
        if (ic == null || syncing) return;
        syncing = true;
        try {
            ic.setSelection(start, end);
        } catch (RuntimeException ex) {
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("exception.selection_sync");
                DebugLog.w("betterkb.input", "ev=exception.selection_sync", ex);
            }
        } finally {
            syncing = false;
        }
    }

    /** Mirrors the engine text into the host field using the smallest suffix edit. */
    public void syncText(String text, InputConnection ic) {
        if (ic == null) {
            lastCommitted = text;
            expectedSelection = -1;
            return;
        }
        String old = lastCommitted;
        if (text.equals(old)) return;
        int prefix = 0;
        int min = Math.min(old.length(), text.length());
        while (prefix < min && old.charAt(prefix) == text.charAt(prefix)) {
            prefix++;
        }
        int deleteBefore = old.length() - prefix;
        int suffixLen = text.length() - prefix;
        String suffix = prefix < text.length() ? text.substring(prefix) : "";
        int expected = lastSelection >= 0 ? lastSelection - deleteBefore + suffixLen : -1;
        syncing = true;
        try {
            if (deleteBefore == 0 && prefix == old.length()) {
                if (suffixLen > 0) ic.commitText(suffix, 1);
            } else {
                ic.beginBatchEdit();
                try {
                    if (deleteBefore > 0) {
                        ic.deleteSurroundingText(deleteBefore, 0);
                    }
                    if (suffixLen > 0) {
                        ic.commitText(suffix, 1);
                    }
                } finally {
                    ic.endBatchEdit();
                }
            }
            lastCommitted = text;
            if (expected >= 0) {
                lastSelection = expected;
                expectedSelection = expected;
            }
        } finally {
            syncing = false;
        }
    }
}
