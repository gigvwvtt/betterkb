package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import ru.betterkb.mobile.engine.Engine;

public class HoldPanelLayoutTest {
    private static Engine.Key key(float x, float y, float w, float h) {
        Engine.Key key = new Engine.Key();
        key.x = x;
        key.y = y;
        key.w = w;
        key.h = h;
        key.kind = 1;
        key.label = "a";
        return key;
    }

    @Test
    public void gridFlipsBelowKeyWhenTopWouldOverflow() {
        HoldPanelLayout layout = new HoldPanelLayout();
        layout.compute(key(500f, 100f, 100f, 100f), 5, 1f,
                1000f, 500f, 30f, 1f, 1f);
        assertEquals(4, layout.cols);
        assertEquals(420f, layout.left, 0.0001f);
        assertEquals(184f, layout.top, 0.0001f);
        assertEquals(580f, layout.right, 0.0001f);
        assertEquals(272f, layout.bottom, 0.0001f);
    }

    @Test
    public void gridClampsToContentEdges() {
        HoldPanelLayout layout = new HoldPanelLayout();
        layout.compute(key(10f, 420f, 80f, 80f), 3, 1f,
                1000f, 500f, 30f, 1f, 1f);
        assertEquals(3, layout.cols);
        assertEquals(4f, layout.left, 0.0001f);
        assertEquals(124f, layout.right, 0.0001f);
        assertEquals(362f, layout.top, 0.0001f);
        assertEquals(406f, layout.bottom, 0.0001f);
        assertTrue(layout.top >= 2f);
    }

    @Test
    public void hitMapsRowsAndColumnsAndRejectsEmptyCells() {
        HoldPanelLayout layout = new HoldPanelLayout();
        layout.compute(key(500f, 100f, 100f, 100f), 5, 1f,
                1000f, 500f, 30f, 1f, 1f);
        assertEquals(0, layout.hit(430f, 195f, 5));
        assertEquals(3, layout.hit(560f, 195f, 5));
        assertEquals(4, layout.hit(430f, 250f, 5));
        assertEquals(-1, layout.hit(560f, 250f, 5));
        assertEquals(-1, layout.hit(10f, 10f, 5));
        assertEquals(-1, layout.hit(430f, 195f, 0));
    }

    @Test
    public void missingKeyClearsGeometry() {
        HoldPanelLayout layout = new HoldPanelLayout();
        layout.compute(null, 3, 1f, 1000f, 500f, 30f, 1f, 1f);
        assertEquals(1, layout.cols);
        assertEquals(0f, layout.left, 0.0001f);
        assertEquals(-1, layout.hit(1f, 1f, 3));
    }
}
