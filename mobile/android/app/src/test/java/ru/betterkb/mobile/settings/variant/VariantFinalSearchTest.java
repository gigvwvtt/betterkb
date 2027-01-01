package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VariantFinalSearchTest {
    @Test
    public void matchesTrimmedCaseInsensitiveQuery() {
        assertTrue(VariantFinalSearch.matches("Звук и вибрация", "  ЗВУК "));
        assertFalse(VariantFinalSearch.matches("Звук и вибрация", "тема"));
        assertFalse(VariantFinalSearch.matches(null, "звук"));
        assertFalse(VariantFinalSearch.matches("Звук", "  "));
    }

    @Test
    public void rangeHighlightsFirstMatchRange() {
        assertArrayEquals(new int[]{7, 11}, VariantFinalSearch.range("Звук и Вибрация", "вибр"));
        assertArrayEquals(new int[]{0, 6}, VariantFinalSearch.range("Привет", "привет"));
        assertNull(VariantFinalSearch.range("Привет", "нет"));
        assertNull(VariantFinalSearch.range("Привет", ""));
        assertNull(VariantFinalSearch.range(null, "привет"));
    }
}
