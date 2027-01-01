package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VariantFinalThemeStateTest {
    @Test
    public void systemIsNormalizedAndResolvesByNightMode() {
        assertEquals("system", VariantFinalThemeState.normalizeStored(" Системная "));
        assertEquals("fresh", VariantFinalThemeState.resolveRequested("system", false));
        assertEquals("graphite", VariantFinalThemeState.resolveRequested("system", true));
        assertEquals("system", VariantFinalThemeState.storedAfterSelection("system", "graphite"));
    }

    @Test
    public void chosenThemeStaysSelectedAcrossRecomposition() {
        String stored = VariantFinalThemeState.storedAfterSelection("amoled", "amoled");
        assertEquals("amoled", stored);
        assertEquals("amoled", VariantFinalThemeState.selectedKey(stored, "fresh"));
        assertTrue(VariantFinalThemeState.matches(stored, "amoled", false));
        assertFalse(VariantFinalThemeState.matches(stored, "fresh", false));
        assertFalse(VariantFinalThemeState.matches(stored, "system", true));
    }

    @Test
    public void missingStoredPrefFallsBackToEngineKeyOnlyOnce() {
        assertEquals("graphite", VariantFinalThemeState.selectedKey("", "graphite"));
        assertEquals("", VariantFinalThemeState.resolveRequested("", false));
        assertEquals("", VariantFinalThemeState.selectedKey(null, null));
    }

    @Test
    public void systemSelectionMatchesSystemEntryNotResolvedEntry() {
        assertTrue(VariantFinalThemeState.matches("system", "system", true));
        assertFalse(VariantFinalThemeState.matches("system", "fresh", false));
        assertEquals("system", VariantFinalThemeState.selectedKey("system", "graphite"));
    }
}
