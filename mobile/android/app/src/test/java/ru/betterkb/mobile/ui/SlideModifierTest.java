package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import ru.betterkb.mobile.engine.Engine;

public class SlideModifierTest {
    private static Engine.Key key(int kind, String label) {
        Engine.Key key = new Engine.Key();
        key.kind = kind;
        key.label = label;
        return key;
    }

    @Test
    public void recognizesShiftAndLayoutModifierKeys() {
        assertTrue(SlideModifier.isModifierKey(key(2, "shift")));
        assertTrue(SlideModifier.isModifierKey(key(15, "?")));
        assertTrue(SlideModifier.isModifierKey(key(17, "symbols")));
        assertTrue(SlideModifier.isModifierKey(key(17, "ABC")));
        assertFalse(SlideModifier.isModifierKey(key(17, "other")));
        assertFalse(SlideModifier.isModifierKey(key(1, "a")));
        assertFalse(SlideModifier.isModifierKey(null));
    }

    @Test
    public void shiftSlidesOnlyOntoLetters() {
        Engine.Key shift = key(2, "shift");
        assertTrue(SlideModifier.isTarget(shift, key(1, "\u0430")));
        assertFalse(SlideModifier.isTarget(shift, key(14, ".")));
        assertFalse(SlideModifier.isTarget(shift, key(13, "magic")));
        assertFalse(SlideModifier.isTarget(shift, key(1, "ab")));
    }

    @Test
    public void otherModifiersRejectShiftIconAndActionKeys() {
        Engine.Key symbols = key(17, "symbols");
        assertTrue(SlideModifier.isTarget(symbols, key(1, "\u0430")));
        assertTrue(SlideModifier.isTarget(symbols, key(14, ".")));
        assertTrue(SlideModifier.isTarget(symbols, key(13, "\u2605")));
        assertFalse(SlideModifier.isTarget(symbols, key(13, "magic")));
        assertFalse(SlideModifier.isTarget(symbols, key(1, "\u21e7")));
        assertFalse(SlideModifier.isTarget(symbols, key(6, "\u232b")));
        assertFalse(SlideModifier.isTarget(symbols, key(1, "")));
    }
}
