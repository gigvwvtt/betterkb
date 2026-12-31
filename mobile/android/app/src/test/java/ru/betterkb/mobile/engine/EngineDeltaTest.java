package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

public class EngineDeltaTest {
    @Test
    public void appendsAsciiSuffix() {
        assertEquals("привет!", EngineDelta.applyTextDelta("привет", 6, 6, "!"));
    }

    @Test
    public void replacesWordSuffix() {
        assertEquals("вечером", EngineDelta.applyTextDelta("веером", 2, 6, "чером"));
    }

    @Test
    public void appliesBackspaceDelete() {
        assertEquals("приве", EngineDelta.applyTextDelta("привет", 5, 6, ""));
    }

    @Test
    public void countsSurrogatePairsAsTwoUtf16Units() {
        assertEquals("a😀x", EngineDelta.applyTextDelta("a😀", 3, 3, "x"));
    }

    @Test
    public void reusesStringWhenTextIsUnchanged() {
        String text = "привет";
        assertSame(text, EngineDelta.applyTextDelta(text, 6, 6, ""));
    }

    @Test
    public void rejectsStaleBaseText() {
        assertNull(EngineDelta.applyTextDelta("old", 1, 2, "x"));
        assertNull(EngineDelta.applyTextDelta("old", 5, 3, "x"));
        assertNull(EngineDelta.applyTextDelta("old", 1, 3, null));
    }
}
