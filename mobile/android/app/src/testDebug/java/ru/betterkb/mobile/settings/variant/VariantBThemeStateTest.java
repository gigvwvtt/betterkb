package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VariantBThemeStateTest {
    @Test
    public void systemIsNormalizedAndResolvesByNightMode() {
        assertEquals("system", VariantBThemeState.normalizeStored(" Системная "));
        assertEquals("fresh", VariantBThemeState.resolveRequested("system", false));
        assertEquals("graphite", VariantBThemeState.resolveRequested("system", true));
        assertEquals("system", VariantBThemeState.storedAfterSelection("system", "graphite"));
    }

    @Test
    public void chosenThemeStaysSelectedAcrossRecomposition() {
        String stored = VariantBThemeState.storedAfterSelection("amoled", "amoled");
        assertEquals("amoled", stored);
        assertEquals("amoled", VariantBThemeState.selectedKey(stored, "fresh"));
        assertTrue(VariantBThemeState.matches(stored, "amoled", false));
        assertFalse(VariantBThemeState.matches(stored, "fresh", false));
        assertFalse(VariantBThemeState.matches(stored, "system", true));
    }

    @Test
    public void missingStoredPrefFallsBackToEngineKeyOnlyOnce() {
        assertEquals("graphite", VariantBThemeState.selectedKey("", "graphite"));
        assertEquals("", VariantBThemeState.resolveRequested("", false));
        assertEquals("", VariantBThemeState.selectedKey(null, null));
    }

    @Test
    public void systemSelectionMatchesSystemEntryNotResolvedEntry() {
        assertTrue(VariantBThemeState.matches("system", "system", true));
        assertFalse(VariantBThemeState.matches("system", "fresh", false));
        assertEquals("graphite", VariantBThemeState.selectedKey("system", "graphite"));
    }
}
