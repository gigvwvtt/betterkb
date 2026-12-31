package ru.betterkb.mobile.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TwoFingerGestureTest {
    private static final float TAP_SLOP = 24f;
    private static final float FLICK_DISTANCE = 48f;

    @Test
    public void classifiesQuickTapWithinSlop() {
        assertEquals(TwoFingerGesture.Action.TAP,
                TwoFingerGesture.classify(4f, -6f, 120L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(TwoFingerGesture.Action.TAP,
                TwoFingerGesture.classify(20f, 10f, 300L, TAP_SLOP, FLICK_DISTANCE));
    }

    @Test
    public void rejectsSlowOrDistantNonFlick() {
        assertEquals(TwoFingerGesture.Action.NONE,
                TwoFingerGesture.classify(0f, 0f, 301L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(TwoFingerGesture.Action.NONE,
                TwoFingerGesture.classify(25f, 0f, 100L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(TwoFingerGesture.Action.NONE,
                TwoFingerGesture.classify(40f, 30f, 150L, TAP_SLOP, FLICK_DISTANCE));
    }

    @Test
    public void flickUpTogglesShiftAndHoldSetsCaps() {
        assertEquals(TwoFingerGesture.Action.SHIFT,
                TwoFingerGesture.classify(5f, -80f, 150L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(TwoFingerGesture.Action.SHIFT,
                TwoFingerGesture.classify(0f, -80f, 449L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(TwoFingerGesture.Action.CAPS_LOCK,
                TwoFingerGesture.classify(0f, -80f, 450L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(TwoFingerGesture.Action.CAPS_LOCK,
                TwoFingerGesture.classify(0f, -80f, 1200L, TAP_SLOP, FLICK_DISTANCE));
    }

    @Test
    public void flickDownDismissesWithinFlickWindow() {
        assertEquals(TwoFingerGesture.Action.HIDE,
                TwoFingerGesture.classify(0f, 80f, 180L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(TwoFingerGesture.Action.HIDE,
                TwoFingerGesture.classify(-8f, 60f, 600L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(TwoFingerGesture.Action.NONE,
                TwoFingerGesture.classify(0f, 80f, 601L, TAP_SLOP, FLICK_DISTANCE));
    }

    @Test
    public void horizontalTwoFingerFlickDocksLeftOrRight() {
        assertEquals(TwoFingerGesture.Action.LEFT,
                TwoFingerGesture.classify(-80f, 5f, 250L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(TwoFingerGesture.Action.RIGHT,
                TwoFingerGesture.classify(80f, -5f, 250L, TAP_SLOP, FLICK_DISTANCE));
        assertEquals(TwoFingerGesture.Action.NONE,
                TwoFingerGesture.classify(50f, 55f, 150L, TAP_SLOP, FLICK_DISTANCE));
    }

    @Test
    public void twoFingerTapTogglesSymbolsMode() {
        assertEquals("symbols", TwoFingerGesture.symbolsTarget("letters"));
        assertEquals("symbols", TwoFingerGesture.symbolsTarget("numbers"));
        assertEquals("letters", TwoFingerGesture.symbolsTarget("symbols"));
    }

    @Test
    public void thresholdsScaleWithDensity() {
        assertEquals(24f, TwoFingerGesture.tapSlop(12, 2f), 0.01f);
        assertEquals(48f, TwoFingerGesture.flickDistance(12, 2f), 0.01f);
        assertTrue(TwoFingerGesture.flickDistance(40, 1f) > TwoFingerGesture.tapSlop(40, 1f));
    }
}
