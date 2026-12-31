package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import ru.betterkb.mobile.engine.Engine;

public class TapRulesTest {
    private static Engine.Key key(int kind, String label) {
        Engine.Key key = new Engine.Key();
        key.kind = kind;
        key.label = label;
        return key;
    }

    @Test
    public void slopUsesLargerOfTouchSlopAndSixteenDp() {
        assertEquals(48f, TapRules.tapSlop(20, 3f), 0.0001f);
        assertEquals(32f, TapRules.tapSlop(20, 2f), 0.0001f);
        assertEquals(48f, TapRules.tapSlop(48, 2f), 0.0001f);
    }

    @Test
    public void sameKeyOrWithinSlopFires() {
        assertTrue(TapRules.acceptsTap(null, true, 200f, 200f, 32f,
                300f, 30f, 1000f));
        assertTrue(TapRules.acceptsTap(key(1, "a"), false, 10f, 10f, 32f,
                300f, 30f, 1000f));
        assertFalse(TapRules.acceptsTap(key(1, "a"), false, 40f, 0f, 32f,
                300f, 30f, 1000f));
    }

    @Test
    public void actionKeysKeepNarrowVerticalEdgeTolerance() {
        Engine.Key backspace = key(6, "\u232b");
        assertTrue(TapRules.acceptsTap(backspace, false, 79f, 0f, 32f,
                100f, 30f, 1000f));
        assertFalse(TapRules.acceptsTap(backspace, false, 81f, 0f, 32f,
                100f, 30f, 1000f));
        assertFalse(TapRules.acceptsTap(backspace, false, 50f, 0f, 32f,
                20f, 30f, 1000f));
        assertFalse(TapRules.acceptsTap(key(1, "a"), false, 10f, 0f, 32f,
                100f, 30f, 1000f));
    }

    @Test
    public void normalizedOffsetClampsInsideKeyBounds() {
        assertEquals(0f, TapRules.normalizedOffset(50f, 50f, 100f), 0.0001f);
        assertEquals(0.5f, TapRules.normalizedOffset(100f, 50f, 100f), 0.0001f);
        assertEquals(1f, TapRules.normalizedOffset(500f, 50f, 100f), 0.0001f);
        assertEquals(-1f, TapRules.normalizedOffset(-500f, 50f, 100f), 0.0001f);
        assertEquals(0f, TapRules.normalizedOffset(100f, 50f, 0f), 0.0001f);
    }
}
