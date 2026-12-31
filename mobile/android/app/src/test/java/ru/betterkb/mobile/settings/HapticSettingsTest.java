package ru.betterkb.mobile.settings;

import static org.junit.Assert.assertEquals;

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
}
