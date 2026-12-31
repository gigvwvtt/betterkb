package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KeyboardSizeTest {
    @Test
    public void aliasesResolveToCanonicalKeys() {
        assertEquals("S", KeyboardSize.normalize("Small"));
        assertEquals("M", KeyboardSize.normalize("Medium"));
        assertEquals("M+", KeyboardSize.normalize("MediumBig"));
        assertEquals("L", KeyboardSize.normalize("Big"));
        assertEquals("M", KeyboardSize.normalize(null));
        assertEquals("M", KeyboardSize.normalize("nonsense"));
    }

    @Test
    public void factorsIncreaseWithSize() {
        float prev = 0f;
        for (String key : KeyboardSize.KEYS) {
            float factor = KeyboardSize.factor(key);
            assertTrue(key + " factor must grow", factor > prev);
            prev = factor;
        }
        assertEquals(1.0f, KeyboardSize.factor("M"), 0.0001f);
    }
}
