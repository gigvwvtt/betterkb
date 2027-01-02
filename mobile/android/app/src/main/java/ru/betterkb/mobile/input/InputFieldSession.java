package ru.betterkb.mobile.input;

/**
 * Tracks InputMethodService input lifecycle so a new editor field resets
 * transient layout modes while re-showing or restarting the same field keeps
 * the user-selected symbols/numbers mode.
 */
public final class InputFieldSession {
    private boolean pendingNewField;

    /** Android calls onStartInput with restarting=false for a new editor connection. */
    public void onStartInput(boolean restarting) {
        if (!restarting) {
            pendingNewField = true;
        }
    }

    public void onFinishInput() {
        pendingNewField = false;
    }

    /** True once for the next view start after a new field, then cleared. */
    public boolean consumeNewField() {
        boolean result = pendingNewField;
        pendingNewField = false;
        return result;
    }
}
