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
}
