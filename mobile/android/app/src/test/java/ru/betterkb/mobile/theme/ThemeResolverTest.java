package ru.betterkb.mobile.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ThemeResolverTest {
    @Test
    public void systemChoiceResolvesToDefaultLightAndDark() {
        assertEquals("fresh", ThemeResolver.resolveSystemKey(false));
        assertEquals("graphite", ThemeResolver.resolveSystemKey(true));
        assertEquals("fresh", ThemeResolver.resolveRequestedKey("system", false));
        assertEquals("graphite", ThemeResolver.resolveRequestedKey("System", true));
        assertEquals("amoled", ThemeResolver.resolveRequestedKey("amoled", true));
    }

    @Test
    public void systemChoiceIsRecognizedByKeyAndLocalizedNames() {
        assertTrue(ThemeResolver.isSystem("system"));
        assertTrue(ThemeResolver.isSystem(" System "));
        assertTrue(ThemeResolver.isSystem("Системная"));
        assertFalse(ThemeResolver.isSystem("fresh"));
        assertFalse(ThemeResolver.isSystem("Graphite"));
        assertFalse(ThemeResolver.isSystem(null));
    }

    @Test
    public void storedPreferenceKeepsSystemAndStoresConcreteResolvedKey() {
        assertEquals("system", ThemeResolver.storedPreference("System", "graphite"));
        assertEquals("graphite", ThemeResolver.storedPreference("Graphite", "graphite"));
        assertEquals("amoled", ThemeResolver.storedPreference("AMOLED", "amoled"));
    }

    @Test
    public void nightModeMaskDetectsConfiguration() {
        assertTrue(ThemeResolver.isNightMode(0x20));
        assertTrue(ThemeResolver.isNightMode(0x21));
        assertFalse(ThemeResolver.isNightMode(0x10));
        assertFalse(ThemeResolver.isNightMode(0));
    }
}
