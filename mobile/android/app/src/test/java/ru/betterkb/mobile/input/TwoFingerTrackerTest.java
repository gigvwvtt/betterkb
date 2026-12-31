package ru.betterkb.mobile.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TwoFingerTrackerTest {
    private static final float TAP_SLOP = 24f;
    private static final float FLICK_DISTANCE = 48f;

    @Test
    public void classifiesShortTapFromCentroidMovement() {
        TwoFingerTracker tracker = new TwoFingerTracker();
        tracker.start(100f, 100f, 1000L);
        tracker.update(105f, 104f);
        assertEquals(TwoFingerGesture.Action.TAP,
                tracker.finish(1100L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(5f, tracker.dx(), 0.0001f);
        assertEquals(4f, tracker.dy(), 0.0001f);
        assertEquals(100L, tracker.durationMs());
    }

    @Test
    public void upwardHoldBecomesCapsLockAndDownFlickHides() {
        TwoFingerTracker up = new TwoFingerTracker();
        up.start(100f, 200f, 0L);
        up.update(100f, 120f);
        assertEquals(TwoFingerGesture.Action.CAPS_LOCK,
                up.finish(500L, TAP_SLOP, FLICK_DISTANCE));

        TwoFingerTracker down = new TwoFingerTracker();
        down.start(100f, 100f, 0L);
        down.update(100f, 180f);
        assertEquals(TwoFingerGesture.Action.HIDE,
                down.finish(200L, TAP_SLOP, FLICK_DISTANCE));
    }

    @Test
    public void activeAndEvaluatedFlagsResetCleanly() {
        TwoFingerTracker tracker = new TwoFingerTracker();
        assertFalse(tracker.isActive());
        tracker.start(10f, 10f, 0L);
        assertTrue(tracker.isActive());
        tracker.markEvaluated();
        assertTrue(tracker.isEvaluated());
        tracker.reset();
        assertFalse(tracker.isActive());
        assertFalse(tracker.isEvaluated());
    }
}
