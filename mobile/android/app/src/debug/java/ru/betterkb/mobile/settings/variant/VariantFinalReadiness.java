package ru.betterkb.mobile.settings.variant;

/** Pure readiness rules for the home onboarding card and warning line. */
public final class VariantFinalReadiness {
    public enum Warning {
        NONE,
        ENGINE_FAILED,
        KEYBOARD_DISABLED,
        KEYBOARD_NOT_SELECTED
    }

    public static final class State {
        public final boolean keyboardEnabled;
        public final boolean keyboardSelected;
        public final boolean testTyped;
        public final boolean engineFailed;

        State(boolean keyboardEnabled, boolean keyboardSelected, boolean testTyped,
                boolean engineFailed) {
            this.keyboardEnabled = keyboardEnabled;
            this.keyboardSelected = keyboardSelected;
            this.testTyped = testTyped;
            this.engineFailed = engineFailed;
        }

        public boolean allStepsDone() {
            return keyboardEnabled && keyboardSelected && testTyped;
        }

        public int completedSteps() {
            int done = 0;
            if (keyboardEnabled) done++;
            if (keyboardSelected) done++;
            if (testTyped) done++;
            return done;
        }
    }

    private VariantFinalReadiness() {
    }

    public static State evaluate(boolean keyboardEnabled, boolean keyboardSelected,
            boolean testTyped, boolean engineFailed) {
        return new State(keyboardEnabled, keyboardSelected, testTyped, engineFailed);
    }

    public static Warning warning(State state) {
        if (state == null) return Warning.ENGINE_FAILED;
        if (state.engineFailed) return Warning.ENGINE_FAILED;
        if (!state.keyboardEnabled) return Warning.KEYBOARD_DISABLED;
        if (!state.keyboardSelected) return Warning.KEYBOARD_NOT_SELECTED;
        return Warning.NONE;
    }

    public static boolean shouldShowWarning(State state) {
        return warning(state) != Warning.NONE;
    }

    /**
     * The checklist collapses only when all three real checks passed and the
     * data engine is healthy. Typing alone never hides a missing enable/select
     * step, and an engine failure always keeps the card visible.
     */
    public static boolean shouldCollapseChecklist(State state) {
        return state != null && !state.engineFailed && state.allStepsDone();
    }
}
