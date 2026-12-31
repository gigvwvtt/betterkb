package ru.betterkb.mobile.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FlickGestureTest {
    @Test
    public void classifiesVerticalFlicksBothDirections() {
        assertTrue(FlickGesture.vertical(4f, 40f, 30f, 1.2f));
        assertTrue(FlickGesture.vertical(-4f, -40f, 30f, 1.2f));
        assertEquals(1, FlickGesture.delta(40f));
        assertEquals(-1, FlickGesture.delta(-40f));
    }

    @Test
    public void rejectsTapsHorizontalAndDiagonalGestures() {
        assertFalse(FlickGesture.vertical(0f, 30f, 30f, 1.2f));
        assertFalse(FlickGesture.vertical(60f, 40f, 30f, 1.2f));
        assertFalse(FlickGesture.vertical(36f, 40f, 30f, 1.2f));
    }

    @Test
    public void acceptsHumanFlickDurationsUpTo400ms() {
        assertTrue(FlickGesture.withinDuration(80L));
        assertTrue(FlickGesture.withinDuration(220L));
        assertTrue(FlickGesture.withinDuration(320L));
        assertTrue(FlickGesture.withinDuration(400L));
        assertFalse(FlickGesture.withinDuration(401L));
        assertFalse(FlickGesture.withinDuration(-1L));
    }

    @Test
    public void thresholdScalesDownForShortKeys() {
        float full = FlickGesture.threshold(22f, 2.75f, 101f, 14f, 0.45f);
        float shortKey = FlickGesture.threshold(22f, 2.75f, 45f, 14f, 0.45f);
        assertTrue(full < 24f * 2.75f);
        assertTrue(shortKey < full);
        assertTrue(shortKey >= 22f);
    }
}
