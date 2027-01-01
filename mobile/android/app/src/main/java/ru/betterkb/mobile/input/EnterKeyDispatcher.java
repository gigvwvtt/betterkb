package ru.betterkb.mobile.input;

import android.view.KeyEvent;
import android.view.inputmethod.InputConnection;

import java.util.function.IntFunction;

/** Applies an Enter decision to the host InputConnection after text sync. */
public final class EnterKeyDispatcher {
    public static final class Result {
        public final EnterKeyAction.Kind kind;
        public final int actionId;
        public final boolean editorActionAttempted;
        public final boolean editorActionAccepted;
        public final boolean keyEventAttempted;
        public final boolean keyEventDownSent;
        public final boolean keyEventUpSent;
        public final boolean fallback;
        public final String exception;

        Result(EnterKeyAction.Kind kind, int actionId, boolean editorActionAttempted,
               boolean editorActionAccepted, boolean keyEventAttempted,
               boolean keyEventDownSent, boolean keyEventUpSent, boolean fallback,
               String exception) {
            this.kind = kind;
            this.actionId = actionId;
            this.editorActionAttempted = editorActionAttempted;
            this.editorActionAccepted = editorActionAccepted;
            this.keyEventAttempted = keyEventAttempted;
            this.keyEventDownSent = keyEventDownSent;
            this.keyEventUpSent = keyEventUpSent;
            this.fallback = fallback;
            this.exception = exception;
        }

        public String outcome() {
            if (kind == EnterKeyAction.Kind.NEWLINE) return "newline";
            if (editorActionAccepted) return "editor_action";
            if (fallback) {
                return keyEventDownSent && keyEventUpSent
                        ? "editor_action_fallback_key" : "editor_action_fallback_failed";
            }
            if (kind == EnterKeyAction.Kind.EDITOR_ACTION) {
                return editorActionAttempted ? "editor_action_rejected" : "no_connection";
            }
            if (!keyEventAttempted) return "no_connection";
            return keyEventDownSent && keyEventUpSent ? "key_event" : "key_event_failed";
        }
    }

    private static final class KeyDelivery {
        final boolean attempted;
        final boolean down;
        final boolean up;
        final String exception;

        KeyDelivery(boolean attempted, boolean down, boolean up, String exception) {
            this.attempted = attempted;
            this.down = down;
            this.up = up;
            this.exception = exception;
        }
    }

    private static final KeyDelivery NONE_DELIVERY =
            new KeyDelivery(false, false, false, null);

    private EnterKeyDispatcher() {}

    public static Result dispatch(InputConnection ic, EnterKeyAction.Decision decision) {
        return dispatch(ic, decision,
                action -> new KeyEvent(action, KeyEvent.KEYCODE_ENTER));
    }

    static Result dispatch(InputConnection ic, EnterKeyAction.Decision decision,
                           IntFunction<KeyEvent> keyEvents) {
        if (decision == null) decision = EnterKeyAction.noEditorInfo();
        if (decision.kind == EnterKeyAction.Kind.NEWLINE) {
            return new Result(decision.kind, 0, false, false,
                    false, false, false, false, null);
        }
        if (decision.kind == EnterKeyAction.Kind.EDITOR_ACTION) {
            boolean attempted = ic != null;
            boolean accepted = false;
            String exception = null;
            if (ic != null) {
                try {
                    accepted = ic.performEditorAction(decision.actionId);
                } catch (RuntimeException ex) {
                    exception = ex.getClass().getSimpleName();
                }
            }
            if (accepted) {
                return new Result(decision.kind, decision.actionId, true, true,
                        false, false, false, false, null);
            }
            boolean fallback = attempted;
            KeyDelivery key = fallback
                    ? sendEnterKeyEvents(ic, keyEvents) : NONE_DELIVERY;
            return new Result(decision.kind, decision.actionId, attempted, false,
                    key.attempted, key.down, key.up, fallback,
                    exception != null ? exception : key.exception);
        }
        KeyDelivery key = sendEnterKeyEvents(ic, keyEvents);
        return new Result(decision.kind, decision.actionId, false, false,
                key.attempted, key.down, key.up, false, key.exception);
    }

    private static KeyDelivery sendEnterKeyEvents(InputConnection ic,
                                                  IntFunction<KeyEvent> keyEvents) {
        if (ic == null) return NONE_DELIVERY;
        boolean down = false;
        boolean up = false;
        String exception = null;
        try {
            down = ic.sendKeyEvent(keyEvents.apply(KeyEvent.ACTION_DOWN));
            up = ic.sendKeyEvent(keyEvents.apply(KeyEvent.ACTION_UP));
        } catch (RuntimeException ex) {
            exception = ex.getClass().getSimpleName();
        }
        return new KeyDelivery(true, down, up, exception);
    }
}
