package ru.betterkb.mobile.panels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import ru.betterkb.mobile.engine.Engine;

public class SnippetsModelTest {
    @Test
    public void pinnedKeepsOnlyPinnedNonEmptyEntriesAndDedupes() {
        Engine.ClipboardEntry first = new Engine.ClipboardEntry("hello@example.com", 2, true);
        Engine.ClipboardEntry second = new Engine.ClipboardEntry("plain", 3, false);
        Engine.ClipboardEntry blank = new Engine.ClipboardEntry("   ", 4, true);
        Engine.ClipboardEntry duplicate = new Engine.ClipboardEntry("hello@example.com", 5, true);
        Engine.ClipboardEntry third = new Engine.ClipboardEntry("Москва, ул. Пример, 1", 6, true);
        List<Engine.ClipboardEntry> pinned = SnippetsModel.pinned(
                Arrays.asList(first, null, second, blank, duplicate, third));
        assertEquals(2, pinned.size());
        assertEquals("hello@example.com", pinned.get(0).text);
        assertEquals("Москва, ул. Пример, 1", pinned.get(1).text);
        assertTrue(SnippetsModel.pinned(null).isEmpty());
        assertTrue(SnippetsModel.pinned(Collections.emptyList()).isEmpty());
    }

    @Test
    public void cardTitleFlattensNewlinesAndBoundsLength() {
        assertEquals("", SnippetsModel.cardTitle(null));
        assertEquals("", SnippetsModel.cardTitle("   "));
        assertEquals("line one line two", SnippetsModel.cardTitle("line one\nline two"));
        assertEquals("line one line two", SnippetsModel.cardTitle(" line one\r\nline two "));
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 120; i++) longText.append('x');
        String bounded = SnippetsModel.cardTitle(longText.toString());
        assertEquals(SnippetsModel.MAX_TITLE_CHARS, bounded.length());
        assertTrue(bounded.endsWith("…"));
    }
}
