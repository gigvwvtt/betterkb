package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VariantFinalReadinessTest {
    @Test
    public void typingAloneDoesNotFakeEnableOrSelect() {
        VariantFinalReadiness.State state = VariantFinalReadiness.evaluate(
                false, false, true, false);
        assertFalse(state.allStepsDone());
        assertFalse(VariantFinalReadiness.shouldCollapseChecklist(state));
        assertEquals(VariantFinalReadiness.Warning.KEYBOARD_DISABLED,
                VariantFinalReadiness.warning(state));
        assertEquals(1, state.completedSteps());
    }

    @Test
    public void allThreeRealStepsCollapseChecklist() {
        VariantFinalReadiness.State state = VariantFinalReadiness.evaluate(
                true, true, true, false);
        assertTrue(state.allStepsDone());
        assertTrue(VariantFinalReadiness.shouldCollapseChecklist(state));
        assertEquals(VariantFinalReadiness.Warning.NONE,
                VariantFinalReadiness.warning(state));
        assertFalse(VariantFinalReadiness.shouldShowWarning(state));
    }

    @Test
    public void notSelectedShowsWarningAndKeepsCardOpen() {
        VariantFinalReadiness.State state = VariantFinalReadiness.evaluate(
                true, false, true, false);
        assertFalse(VariantFinalReadiness.shouldCollapseChecklist(state));
        assertEquals(VariantFinalReadiness.Warning.KEYBOARD_NOT_SELECTED,
                VariantFinalReadiness.warning(state));
        assertTrue(VariantFinalReadiness.shouldShowWarning(state));
    }

    @Test
    public void engineFailureAlwaysWinsAndReexpandsCard() {
        VariantFinalReadiness.State state = VariantFinalReadiness.evaluate(
                true, true, true, true);
        assertFalse(VariantFinalReadiness.shouldCollapseChecklist(state));
        assertEquals(VariantFinalReadiness.Warning.ENGINE_FAILED,
                VariantFinalReadiness.warning(state));
        assertTrue(VariantFinalReadiness.shouldShowWarning(state));
        assertEquals(VariantFinalReadiness.Warning.ENGINE_FAILED,
                VariantFinalReadiness.warning(null));
    }

    @Test
    public void selectedKeyboardImpliesEnabledEvenIfDetectionMissed() {
        boolean enabled = VariantFinalReadiness.effectiveEnabled(false, true);
        assertTrue(enabled);
        VariantFinalReadiness.State state = VariantFinalReadiness.evaluate(
                enabled, true, true, false);
        assertTrue(state.allStepsDone());
        assertTrue(VariantFinalReadiness.shouldCollapseChecklist(state));
        assertEquals(VariantFinalReadiness.Warning.NONE,
                VariantFinalReadiness.warning(state));
        assertFalse(VariantFinalReadiness.effectiveEnabled(false, false));
        VariantFinalReadiness.State disabled = VariantFinalReadiness.evaluate(
                false, false, true, false);
        assertEquals(VariantFinalReadiness.Warning.KEYBOARD_DISABLED,
                VariantFinalReadiness.warning(disabled));
    }

    @Test
    public void imeIdMatchingRequiresPackageAndService() {
        String pkg = "ru.betterkb.mobile";
        String service = "ru.betterkb.mobile.BetterKbService";
        assertTrue(VariantFinalReadiness.matchesIme(pkg, service,
                "ru.betterkb.mobile/.BetterKbService"));
        assertTrue(VariantFinalReadiness.matchesIme(pkg, service,
                "ru.betterkb.mobile/ru.betterkb.mobile.BetterKbService"));
        assertFalse(VariantFinalReadiness.matchesIme(pkg, service,
                "ru.betterkb.mobile/.OtherService"));
        assertFalse(VariantFinalReadiness.matchesIme(pkg, service,
                "com.example/.BetterKbService"));
        assertFalse(VariantFinalReadiness.matchesIme(pkg, service, "bad"));
        assertFalse(VariantFinalReadiness.matchesIme(pkg, service, null));
    }
}
