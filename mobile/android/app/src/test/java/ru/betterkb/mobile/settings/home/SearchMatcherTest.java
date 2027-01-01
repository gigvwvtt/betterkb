package ru.betterkb.mobile.settings.home;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SearchMatcherTest {
    @Test
    public void matchesTrimmedCaseInsensitiveQuery() {
        assertTrue(SearchMatcher.matches("Звук и вибрация", "  ЗВУК "));
        assertFalse(SearchMatcher.matches("Звук и вибрация", "тема"));
        assertFalse(SearchMatcher.matches(null, "звук"));
        assertFalse(SearchMatcher.matches("Звук", "  "));
    }

    @Test
    public void rangeHighlightsFirstMatchRange() {
        assertArrayEquals(new int[]{7, 11}, SearchMatcher.range("Звук и Вибрация", "вибр"));
        assertArrayEquals(new int[]{0, 6}, SearchMatcher.range("Привет", "привет"));
        assertNull(SearchMatcher.range("Привет", "нет"));
        assertNull(SearchMatcher.range("Привет", ""));
        assertNull(SearchMatcher.range(null, "привет"));
    }
}
