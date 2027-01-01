package ru.betterkb.mobile.logging;

/**
 * Pure-Java state transitions for the debug log share dialog checkboxes.
 * Keeping redaction and encryption on needs no confirmation. Turning either
 * off requires an explicit warning confirmation; cancelling keeps the
 * previous safe state so the checkbox returns to ON.
 */
public final class DebugLogSharePolicy {
    public enum Warning {
        NONE,
        UNENCRYPTED,
        UNREDACTED,
        UNENCRYPTED_AND_UNREDACTED
    }

    public static final class State {
        public final boolean redact;
        public final boolean encrypt;

        public State(boolean redact, boolean encrypt) {
            this.redact = redact;
            this.encrypt = encrypt;
        }
    }

    public static final class Transition {
        public final State state;
        public final State proposed;
        public final Warning warning;
        public final boolean needsConfirmation;

        Transition(State state, State proposed, Warning warning, boolean needsConfirmation) {
            this.state = state;
            this.proposed = proposed;
            this.warning = warning;
            this.needsConfirmation = needsConfirmation;
        }
    }

    private DebugLogSharePolicy() {}

    public static State defaults() {
        return new State(true, true);
    }

    public static Warning warningFor(boolean redact, boolean encrypt) {
        if (!redact && !encrypt) return Warning.UNENCRYPTED_AND_UNREDACTED;
        if (!encrypt) return Warning.UNENCRYPTED;
        if (!redact) return Warning.UNREDACTED;
        return Warning.NONE;
    }

    public static Transition requestChange(State current, boolean proposedRedact, boolean proposedEncrypt) {
        State safeCurrent = current == null ? defaults() : current;
        State proposed = new State(proposedRedact, proposedEncrypt);
        boolean turnsOffProtection = (safeCurrent.encrypt && !proposedEncrypt)
                || (safeCurrent.redact && !proposedRedact);
        Warning warning = warningFor(proposedRedact, proposedEncrypt);
        if (!turnsOffProtection || warning == Warning.NONE) {
            return new Transition(proposed, proposed, Warning.NONE, false);
        }
        return new Transition(safeCurrent, proposed, warning, true);
    }

    public static State confirm(State proposed) {
        return proposed == null ? defaults() : proposed;
    }

    public static State cancel(State current) {
        return current == null ? defaults() : current;
    }
}
