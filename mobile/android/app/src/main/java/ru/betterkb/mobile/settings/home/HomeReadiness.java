package ru.betterkb.mobile.settings.home;

/** Pure readiness rules for the home onboarding card and warning line. */
public final class HomeReadiness {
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

    private HomeReadiness() {
    }

    /** A selected IME is logically enabled even if system list reading lags or fails. */
    public static boolean effectiveEnabled(boolean detectedEnabled, boolean selected) {
        return detectedEnabled || selected;
    }

    /** Completed typing is shown when the current field has text or the persisted flag is set. */
    public static boolean effectiveTestTyped(boolean currentHasText, boolean persistedTested) {
        return currentHasText || persistedTested;
    }

    /** Matches Android IME ids in both "pkg/.Service" and "pkg/full.Service" forms. */
    public static boolean matchesIme(String packageName, String serviceClassName, String id) {
        if (packageName == null || serviceClassName == null || id == null) return false;
        String value = id.trim();
        int slash = value.indexOf('/');
        if (slash <= 0 || slash >= value.length() - 1) return false;
        String pkg = value.substring(0, slash);
        if (!packageName.equals(pkg)) return false;
        String service = value.substring(slash + 1);
        if (service.startsWith(".")) service = pkg + service;
        else if (service.indexOf('.') < 0) service = pkg + "." + service;
        return serviceClassName.equals(service);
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
     * Normal reopen and rotation keep persisted typing completion. Any real
     * readiness warning (engine failure, keyboard disabled or not selected)
     * clears it; an explicit debug profile switch and app data clear reset it
     * through their own paths.
     */
    public static boolean shouldClearPersistedTest(State state) {
        return shouldShowWarning(state);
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
