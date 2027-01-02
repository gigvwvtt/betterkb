package ru.betterkb.mobile.settings.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HomeReadinessTest {
    @Test
    public void typingAloneDoesNotFakeEnableOrSelect() {
        HomeReadiness.State state = HomeReadiness.evaluate(
                false, false, true, false);
        assertFalse(state.allStepsDone());
        assertFalse(HomeReadiness.shouldCollapseChecklist(state));
        assertEquals(HomeReadiness.Warning.KEYBOARD_DISABLED,
                HomeReadiness.warning(state));
        assertEquals(1, state.completedSteps());
    }

    @Test
    public void allThreeRealStepsCollapseChecklist() {
        HomeReadiness.State state = HomeReadiness.evaluate(
                true, true, true, false);
        assertTrue(state.allStepsDone());
        assertTrue(HomeReadiness.shouldCollapseChecklist(state));
        assertEquals(HomeReadiness.Warning.NONE,
                HomeReadiness.warning(state));
        assertFalse(HomeReadiness.shouldShowWarning(state));
    }

    @Test
    public void notSelectedShowsWarningAndKeepsCardOpen() {
        HomeReadiness.State state = HomeReadiness.evaluate(
                true, false, true, false);
        assertFalse(HomeReadiness.shouldCollapseChecklist(state));
        assertEquals(HomeReadiness.Warning.KEYBOARD_NOT_SELECTED,
                HomeReadiness.warning(state));
        assertTrue(HomeReadiness.shouldShowWarning(state));
    }

    @Test
    public void engineFailureAlwaysWinsAndReexpandsCard() {
        HomeReadiness.State state = HomeReadiness.evaluate(
                true, true, true, true);
        assertFalse(HomeReadiness.shouldCollapseChecklist(state));
        assertEquals(HomeReadiness.Warning.ENGINE_FAILED,
                HomeReadiness.warning(state));
        assertTrue(HomeReadiness.shouldShowWarning(state));
        assertEquals(HomeReadiness.Warning.ENGINE_FAILED,
                HomeReadiness.warning(null));
    }

    @Test
    public void selectedKeyboardImpliesEnabledEvenIfDetectionMissed() {
        boolean enabled = HomeReadiness.effectiveEnabled(false, true);
        assertTrue(enabled);
        HomeReadiness.State state = HomeReadiness.evaluate(
                enabled, true, true, false);
        assertTrue(state.allStepsDone());
        assertTrue(HomeReadiness.shouldCollapseChecklist(state));
        assertEquals(HomeReadiness.Warning.NONE,
                HomeReadiness.warning(state));
        assertFalse(HomeReadiness.effectiveEnabled(false, false));
        HomeReadiness.State disabled = HomeReadiness.evaluate(
                false, false, true, false);
        assertEquals(HomeReadiness.Warning.KEYBOARD_DISABLED,
                HomeReadiness.warning(disabled));
    }

    @Test
    public void persistedTypingCompletionCountsWithoutCurrentText() {
        assertTrue(HomeReadiness.effectiveTestTyped(false, true));
        assertTrue(HomeReadiness.effectiveTestTyped(true, false));
        assertFalse(HomeReadiness.effectiveTestTyped(false, false));
        HomeReadiness.State state = HomeReadiness.evaluate(
                true, true, HomeReadiness.effectiveTestTyped(false, true), false);
        assertTrue(state.allStepsDone());
        assertEquals(3, state.completedSteps());
        assertTrue(HomeReadiness.shouldCollapseChecklist(state));
        assertEquals(HomeReadiness.Warning.NONE, HomeReadiness.warning(state));
        assertFalse(HomeReadiness.shouldClearPersistedTest(state));
    }

    @Test
    public void persistedTypingClearsOnlyOnReadinessBreak() {
        HomeReadiness.State ready = HomeReadiness.evaluate(false, false, true, false);
        assertTrue(HomeReadiness.shouldClearPersistedTest(ready));
        assertTrue(HomeReadiness.shouldClearPersistedTest(
                HomeReadiness.evaluate(false, true, true, false)));
        assertTrue(HomeReadiness.shouldClearPersistedTest(
                HomeReadiness.evaluate(true, false, true, false)));
        assertTrue(HomeReadiness.shouldClearPersistedTest(
                HomeReadiness.evaluate(true, true, true, true)));
        assertTrue(HomeReadiness.shouldClearPersistedTest(null));
        HomeReadiness.State healthy = HomeReadiness.evaluate(true, true, true, false);
        assertFalse(HomeReadiness.shouldClearPersistedTest(healthy));
    }

    @Test
    public void imeIdMatchingRequiresPackageAndService() {
        String pkg = "ru.betterkb.mobile";
        String service = "ru.betterkb.mobile.BetterKbService";
        assertTrue(HomeReadiness.matchesIme(pkg, service,
                "ru.betterkb.mobile/.BetterKbService"));
        assertTrue(HomeReadiness.matchesIme(pkg, service,
                "ru.betterkb.mobile/ru.betterkb.mobile.BetterKbService"));
        assertFalse(HomeReadiness.matchesIme(pkg, service,
                "ru.betterkb.mobile/.OtherService"));
        assertFalse(HomeReadiness.matchesIme(pkg, service,
                "com.example/.BetterKbService"));
        assertFalse(HomeReadiness.matchesIme(pkg, service, "bad"));
        assertFalse(HomeReadiness.matchesIme(pkg, service, null));
    }
}
