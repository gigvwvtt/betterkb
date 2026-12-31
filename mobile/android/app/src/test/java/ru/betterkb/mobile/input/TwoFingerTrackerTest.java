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

    @Test
    public void intentionalSynchronousTwoFingerTapIsTogglingTap() {
        TwoFingerTracker tracker = new TwoFingerTracker();
        tracker.primaryDown(0, 100f, 100f, 1000L);
        tracker.startTwoFinger(1, 300f, 100f, 1030L);
        tracker.updatePointer(0, 102f, 101f);
        tracker.updatePointer(1, 301f, 99f);
        tracker.pointerUp(0, 103f, 100f, 1110L);
        tracker.pointerUp(1, 302f, 100f, 1130L);
        assertEquals(TwoFingerGesture.Action.TAP,
                tracker.finish(1130L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(100L, tracker.durationMs());
        assertTrue(Math.abs(tracker.dx() - 2.5f) < 0.001f);
        assertTrue(Math.abs(tracker.dy()) < 0.001f);
    }

    @Test
    public void accidentalSecondFingerDuringTypingIsRejected() {
        // First key has been held for a while before the typing thumb lands.
        TwoFingerTracker lateSecond = new TwoFingerTracker();
        lateSecond.primaryDown(0, 100f, 100f, 0L);
        lateSecond.startTwoFinger(1, 300f, 100f, 150L);
        lateSecond.pointerUp(0, 100f, 100f, 180L);
        lateSecond.pointerUp(1, 300f, 100f, 200L);
        assertEquals(TwoFingerGesture.Action.NONE,
                lateSecond.finish(200L, TAP_SLOP, FLICK_DISTANCE));

        // Both fingers stay down only briefly, as in consecutive key taps.
        TwoFingerTracker briefOverlap = new TwoFingerTracker();
        briefOverlap.primaryDown(0, 100f, 100f, 1000L);
        briefOverlap.startTwoFinger(1, 300f, 100f, 1020L);
        briefOverlap.pointerUp(0, 100f, 100f, 1040L);
        briefOverlap.pointerUp(1, 300f, 100f, 1080L);
        assertEquals(TwoFingerGesture.Action.NONE,
                briefOverlap.finish(1080L, TAP_SLOP, FLICK_DISTANCE));
    }

    @Test
    public void asymmetricReleaseTimesRejectTap() {
        TwoFingerTracker tracker = new TwoFingerTracker();
        tracker.primaryDown(0, 100f, 100f, 0L);
        tracker.startTwoFinger(1, 300f, 100f, 20L);
        tracker.pointerUp(0, 100f, 100f, 140L);
        tracker.pointerUp(1, 300f, 100f, 280L);
        assertEquals(TwoFingerGesture.Action.NONE,
                tracker.finish(280L, TAP_SLOP, FLICK_DISTANCE));
    }

    @Test
    public void oppositePerFingerMovementCannotFakeATap() {
        TwoFingerTracker tracker = new TwoFingerTracker();
        tracker.primaryDown(0, 150f, 100f, 1000L);
        tracker.startTwoFinger(1, 250f, 100f, 1020L);
        tracker.updatePointer(0, 180f, 100f);
        tracker.updatePointer(1, 220f, 100f);
        tracker.pointerUp(0, 180f, 100f, 1100L);
        tracker.pointerUp(1, 220f, 100f, 1120L);
        assertEquals(TwoFingerGesture.Action.NONE,
                tracker.finish(1120L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(0f, tracker.dx(), 0.001f);
    }

    @Test
    public void synchronousTwoFingerFlicksStillWork() {
        TwoFingerTracker shift = new TwoFingerTracker();
        shift.primaryDown(0, 100f, 300f, 0L);
        shift.startTwoFinger(1, 300f, 300f, 10L);
        shift.updatePointer(0, 100f, 220f);
        shift.updatePointer(1, 300f, 220f);
        shift.pointerUp(0, 100f, 220f, 140L);
        shift.pointerUp(1, 300f, 220f, 150L);
        assertEquals(TwoFingerGesture.Action.SHIFT,
                shift.finish(150L, TAP_SLOP, FLICK_DISTANCE));

        TwoFingerTracker caps = new TwoFingerTracker();
        caps.primaryDown(0, 100f, 300f, 0L);
        caps.startTwoFinger(1, 300f, 300f, 10L);
        caps.updatePointer(0, 100f, 220f);
        caps.updatePointer(1, 300f, 220f);
        caps.pointerUp(0, 100f, 220f, 460L);
        caps.pointerUp(1, 300f, 220f, 470L);
        assertEquals(TwoFingerGesture.Action.CAPS_LOCK,
                caps.finish(470L, TAP_SLOP, FLICK_DISTANCE));

        TwoFingerTracker hide = new TwoFingerTracker();
        hide.primaryDown(0, 100f, 100f, 0L);
        hide.startTwoFinger(1, 300f, 100f, 10L);
        hide.updatePointer(0, 100f, 180f);
        hide.updatePointer(1, 300f, 180f);
        hide.pointerUp(0, 100f, 180f, 180L);
        hide.pointerUp(1, 300f, 180f, 190L);
        assertEquals(TwoFingerGesture.Action.HIDE,
                hide.finish(190L, TAP_SLOP, FLICK_DISTANCE));

        TwoFingerTracker left = new TwoFingerTracker();
        left.primaryDown(0, 200f, 100f, 0L);
        left.startTwoFinger(1, 400f, 100f, 10L);
        left.updatePointer(0, 120f, 100f);
        left.updatePointer(1, 320f, 100f);
        left.pointerUp(0, 120f, 100f, 220L);
        left.pointerUp(1, 320f, 100f, 230L);
        assertEquals(TwoFingerGesture.Action.LEFT,
                left.finish(230L, TAP_SLOP, FLICK_DISTANCE));
    }

    @Test
    public void thirdFingerCancelsGesture() {
        TwoFingerTracker tracker = new TwoFingerTracker();
        tracker.primaryDown(0, 100f, 100f, 0L);
        tracker.startTwoFinger(1, 300f, 100f, 10L);
        tracker.markExtraPointer();
        tracker.pointerUp(0, 100f, 100f, 150L);
        tracker.pointerUp(1, 300f, 100f, 160L);
        assertEquals(TwoFingerGesture.Action.NONE,
                tracker.finish(160L, TAP_SLOP, FLICK_DISTANCE));
    }
}
