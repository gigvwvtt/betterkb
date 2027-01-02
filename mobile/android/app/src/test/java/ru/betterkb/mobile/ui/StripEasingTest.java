package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StripEasingTest {
    @Test
    public void easeOutIsBoundedMonotonicAndRespectsClamping() {
        assertEquals(0f, StripEasing.easeOut(-1f, 65), 0.0001f);
        assertEquals(1f, StripEasing.easeOut(2f, 65), 0.0001f);
        assertEquals(0f, StripEasing.easeOut(0f, 65), 0.0001f);
        assertEquals(1f, StripEasing.easeOut(1f, 65), 0.0001f);
        float previous = 0f;
        for (int i = 1; i <= 20; i++) {
            float value = StripEasing.easeOut(i / 20f, 65);
            assertTrue(value >= previous);
            assertTrue(value >= 0f && value <= 1f);
            previous = value;
        }
        assertEquals("0% easing is linear", 0.5f, StripEasing.easeOut(0.5f, 0), 0.0001f);
        assertEquals(0.5f, StripEasing.easeOut(0.5f, -20), 0.0001f);
        assertEquals(0.875f, StripEasing.easeOut(0.5f, 100), 0.001f);
        assertEquals(0.875f, StripEasing.easeOut(0.5f, 500), 0.001f);
        assertTrue(StripEasing.easeOut(0.25f, 65) > 0.25f);
    }

    @Test
    public void progressClampsAndHandlesZeroDuration() {
        assertEquals(0f, StripEasing.progress(-5, 100), 0.0001f);
        assertEquals(0f, StripEasing.progress(0, 100), 0.0001f);
        assertEquals(0.5f, StripEasing.progress(50, 100), 0.0001f);
        assertEquals(1f, StripEasing.progress(250, 100), 0.0001f);
        assertEquals(1f, StripEasing.progress(0, 0), 0.0001f);
        assertEquals(1f, StripEasing.progress(10, -5), 0.0001f);
    }
}
