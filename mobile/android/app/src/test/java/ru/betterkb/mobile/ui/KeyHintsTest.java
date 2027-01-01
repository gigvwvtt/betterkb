package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KeyHintsTest {
    @Test
    public void defaultIsOnAndNormalizesNullSafely() {
        assertTrue(KeyHints.DEFAULT);
        assertTrue(KeyHints.normalize(null));
        assertTrue(KeyHints.normalize(Boolean.TRUE));
        assertFalse(KeyHints.normalize(Boolean.FALSE));
    }

    @Test
    public void shouldDrawRequiresEnabledFlagAndNonEmptyHint() {
        assertTrue(KeyHints.shouldDraw(true, "1"));
        assertTrue(KeyHints.shouldDraw(true, "@"));
        assertFalse(KeyHints.shouldDraw(false, "1"));
        assertFalse(KeyHints.shouldDraw(false, "@"));
        assertFalse(KeyHints.shouldDraw(true, ""));
        assertFalse(KeyHints.shouldDraw(true, null));
    }

    @Test
    public void prefKeyIsStable() {
        assertEquals("key_hints", KeyHints.PREFS_KEY);
    }
}
