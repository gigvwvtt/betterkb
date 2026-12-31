package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SideDeleteGestureTest {
    @Test
    public void thresholdsUseDensityContentWidthAndTouchSlop() {
        assertEquals(108f, SideDeleteGesture.sideDx(2f, 1200f), 0.0001f);
        assertEquals(96f, SideDeleteGesture.sideDx(2f, 600f), 0.0001f);
        assertEquals(64f, SideDeleteGesture.sideDy(2f, 20), 0.0001f);
        assertEquals(48f, SideDeleteGesture.sideDy(1f, 20), 0.0001f);
    }

    @Test
    public void acceptsStraightLeftSwipeOnly() {
        assertTrue(SideDeleteGesture.isLeftSwipe(-120f, 20f, 2f, 1200f, 20));
        assertFalse(SideDeleteGesture.isLeftSwipe(-100f, 20f, 2f, 1200f, 20));
        assertFalse(SideDeleteGesture.isLeftSwipe(-120f, 70f, 2f, 1200f, 20));
        assertFalse(SideDeleteGesture.isLeftSwipe(120f, 0f, 2f, 1200f, 20));
    }
}
