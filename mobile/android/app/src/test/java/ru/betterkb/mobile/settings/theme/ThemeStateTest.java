package ru.betterkb.mobile.settings.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ThemeStateTest {
    @Test
    public void systemIsNormalizedAndResolvesByNightMode() {
        assertEquals("system", ThemeState.normalizeStored(" Системная "));
        assertEquals("fresh", ThemeState.resolveRequested("system", false));
        assertEquals("graphite", ThemeState.resolveRequested("system", true));
        assertEquals("system", ThemeState.storedAfterSelection("system", "graphite"));
    }

    @Test
    public void chosenThemeStaysSelectedAcrossRecomposition() {
        String stored = ThemeState.storedAfterSelection("amoled", "amoled");
        assertEquals("amoled", stored);
        assertEquals("amoled", ThemeState.selectedKey(stored, "fresh"));
        assertTrue(ThemeState.matches(stored, "amoled", false));
        assertFalse(ThemeState.matches(stored, "fresh", false));
        assertFalse(ThemeState.matches(stored, "system", true));
    }

    @Test
    public void missingStoredPrefFallsBackToEngineKeyOnlyOnce() {
        assertEquals("graphite", ThemeState.selectedKey("", "graphite"));
        assertEquals("", ThemeState.resolveRequested("", false));
        assertEquals("", ThemeState.selectedKey(null, null));
    }

    @Test
    public void systemSelectionMatchesSystemEntryNotResolvedEntry() {
        assertTrue(ThemeState.matches("system", "system", true));
        assertFalse(ThemeState.matches("system", "fresh", false));
        assertEquals("system", ThemeState.selectedKey("system", "graphite"));
    }
}
