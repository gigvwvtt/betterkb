package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import ru.betterkb.mobile.engine.Engine;

public class KeyHitTest {
    private static Engine.Key key(float x, float y, float w, float h) {
        Engine.Key key = new Engine.Key();
        key.x = x;
        key.y = y;
        key.w = w;
        key.h = h;
        return key;
    }

    @Test
    public void verticalGapBetweenRowsFallsBackToNearestKey() {
        List<Engine.Key> keys = new ArrayList<>();
        keys.add(key(45f, 60f, 88f, 112f));
        keys.add(key(45f, 180f, 88f, 112f));
        // Rows span 4..116 and 124..236; 119..121 is a real layout gap.
        assertEquals(1, KeyHit.find(keys, 45f, 121f, true));
        assertEquals(0, KeyHit.find(keys, 45f, 119f, true));
    }

    @Test
    public void horizontalGapBetweenKeysFallsBackToNearestKey() {
        List<Engine.Key> keys = new ArrayList<>();
        keys.add(key(45f, 60f, 88f, 112f));
        keys.add(key(150f, 60f, 88f, 112f));
        // Key rectangles span 1..89 and 106..194, leaving a 17-unit gap.
        assertEquals(0, KeyHit.find(keys, 95f, 60f, true));
        assertEquals(1, KeyHit.find(keys, 102f, 60f, true));
    }

    @Test
    public void topAndBottomEdgesStillHitFirstAndLastRow() {
        List<Engine.Key> keys = new ArrayList<>();
        keys.add(key(45f, 60f, 88f, 112f));
        keys.add(key(45f, 420f, 88f, 112f));
        assertEquals(0, KeyHit.find(keys, 45f, 1f, true));
        assertEquals(1, KeyHit.find(keys, 45f, 479f, true));
    }

    @Test
    public void hiddenLetterRowsAreSkippedInPanelModes() {
        List<Engine.Key> keys = new ArrayList<>();
        keys.add(key(45f, 60f, 88f, 112f));
        keys.add(key(45f, 420f, 88f, 112f));
        assertEquals(-1, KeyHit.find(keys, 45f, 60f, false));
        assertEquals(1, KeyHit.find(keys, 45f, 420f, false));
        assertEquals(1, KeyHit.find(keys, 45f, 400f, false));
    }

    @Test
    public void farOutsideKeyboardDoesNotFallBackToAKey() {
        List<Engine.Key> keys = new ArrayList<>();
        keys.add(key(45f, 60f, 88f, 112f));
        keys.add(key(45f, 420f, 88f, 112f));
        assertEquals(-1, KeyHit.find(keys, 45f, 700f, true));
        assertEquals(-1, KeyHit.find(keys, 900f, 60f, true));
    }

    @Test
    public void arrayLookupMatchesListLookupForHitsAndGaps() {
        List<Engine.Key> keys = new ArrayList<>();
        keys.add(key(45f, 60f, 88f, 112f));
        keys.add(key(150f, 60f, 88f, 112f));
        keys.add(null);
        keys.add(key(45f, 420f, 88f, 112f));
        Engine.Key[] array = keys.toArray(new Engine.Key[0]);
        float[][] points = {
                {45f, 119f}, {95f, 60f}, {102f, 60f}, {45f, 1f}, {45f, 479f},
                {45f, 700f}, {900f, 60f}, {45f, 400f},
        };
        for (float[] point : points) {
            for (boolean allowTop : new boolean[]{true, false}) {
                assertEquals(KeyHit.find(keys, point[0], point[1], allowTop),
                        KeyHit.find(array, point[0], point[1], allowTop));
            }
        }
    }
}
