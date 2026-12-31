package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

public class EngineDeltaTest {
    @Test
    public void appendsAsciiSuffix() {
        assertEquals("привет!", Engine.applyTextDelta("привет", 6, 6, "!"));
    }

    @Test
    public void replacesWordSuffix() {
        assertEquals("вечером", Engine.applyTextDelta("веером", 2, 6, "чером"));
    }

    @Test
    public void appliesBackspaceDelete() {
        assertEquals("приве", Engine.applyTextDelta("привет", 5, 6, ""));
    }

    @Test
    public void countsSurrogatePairsAsTwoUtf16Units() {
        assertEquals("a😀x", Engine.applyTextDelta("a😀", 3, 3, "x"));
    }

    @Test
    public void reusesStringWhenTextIsUnchanged() {
        String text = "привет";
        assertSame(text, Engine.applyTextDelta(text, 6, 6, ""));
    }

    @Test
    public void rejectsStaleBaseText() {
        assertNull(Engine.applyTextDelta("old", 1, 2, "x"));
        assertNull(Engine.applyTextDelta("old", 5, 3, "x"));
        assertNull(Engine.applyTextDelta("old", 1, 3, null));
    }
}
