package ru.betterkb.mobile.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HapticSettingsTest {
    @Test
    public void clampsDurationIntoSupportedRange() {
        assertEquals(HapticSettings.MIN_DURATION_MS, HapticSettings.clampDuration(-5));
        assertEquals(HapticSettings.MIN_DURATION_MS, HapticSettings.clampDuration(0));
        assertEquals(25, HapticSettings.clampDuration(25));
        assertEquals(HapticSettings.MAX_DURATION_MS, HapticSettings.clampDuration(81));
        assertEquals(HapticSettings.MAX_DURATION_MS, HapticSettings.clampDuration(500));
    }

    @Test
    public void tickDurationsPreserveNominalValuesAtDefaultDuration() {
        int d = HapticSettings.DEFAULT_DURATION_MS;
        assertEquals(HapticSettings.TICK_CURSOR_NOMINAL_MS,
                HapticSettings.tickDuration(d, HapticSettings.TICK_CURSOR_NOMINAL_MS));
        assertEquals(HapticSettings.TICK_GESTURE_NOMINAL_MS,
                HapticSettings.tickDuration(d, HapticSettings.TICK_GESTURE_NOMINAL_MS));
        assertEquals(HapticSettings.TICK_LONG_NOMINAL_MS,
                HapticSettings.tickDuration(d, HapticSettings.TICK_LONG_NOMINAL_MS));
    }

    @Test
    public void tickDurationsScaleWithConfiguredDurationAndStayClamped() {
        int cursor = HapticSettings.tickDuration(50, HapticSettings.TICK_CURSOR_NOMINAL_MS);
        int longTick = HapticSettings.tickDuration(50, HapticSettings.TICK_LONG_NOMINAL_MS);
        assertTrue(cursor > HapticSettings.TICK_CURSOR_NOMINAL_MS);
        assertTrue(longTick > cursor);
        assertTrue(longTick <= HapticSettings.MAX_DURATION_MS);
        assertEquals(HapticSettings.MIN_DURATION_MS,
                HapticSettings.tickDuration(-10, HapticSettings.TICK_CURSOR_NOMINAL_MS));
        assertEquals(HapticSettings.MIN_DURATION_MS,
                HapticSettings.tickDuration(1, HapticSettings.TICK_LONG_NOMINAL_MS));
        assertEquals(HapticSettings.MAX_DURATION_MS,
                HapticSettings.tickDuration(500, HapticSettings.MAX_DURATION_MS));
    }
}
