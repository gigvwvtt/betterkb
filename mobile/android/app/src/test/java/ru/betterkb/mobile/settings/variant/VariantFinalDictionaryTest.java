package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class VariantFinalDictionaryTest {
    private static final List<String> USER = Arrays.asList("привет", "Девочка");
    private static final List<String> BLOCKED = Arrays.asList("какао");
    private static final List<String> LEARNED = Arrays.asList("ёлка");

    @Test
    public void classifiesEmptyExistingAndNewWords() {
        assertEquals(VariantFinalDictionary.AddResult.EMPTY,
                VariantFinalDictionary.classify("   ", USER, BLOCKED, LEARNED));
        assertEquals(VariantFinalDictionary.AddResult.EXISTS_USER,
                VariantFinalDictionary.classify("  ПРИВЕТ ", USER, BLOCKED, LEARNED));
        assertEquals(VariantFinalDictionary.AddResult.EXISTS_BLOCKED,
                VariantFinalDictionary.classify("Какао", USER, BLOCKED, LEARNED));
        assertEquals(VariantFinalDictionary.AddResult.EXISTS_LEARNED,
                VariantFinalDictionary.classify("ЁЛКА", USER, BLOCKED, LEARNED));
        assertEquals(VariantFinalDictionary.AddResult.NEW_WORD,
                VariantFinalDictionary.classify("новое", USER, BLOCKED, LEARNED));
        assertEquals(1, VariantFinalDictionary.tabForResult(
                VariantFinalDictionary.AddResult.EXISTS_BLOCKED));
        assertEquals(2, VariantFinalDictionary.tabForResult(
                VariantFinalDictionary.AddResult.EXISTS_LEARNED));
        assertEquals(0, VariantFinalDictionary.tabForResult(
                VariantFinalDictionary.AddResult.NEW_WORD));
    }

    @Test
    public void filtersCaseInsensitivelyAndPreservesOrder() {
        List<String> source = Arrays.asList("Привет", "девочка", "поле");
        assertEquals(Collections.singletonList("Привет"),
                VariantFinalDictionary.filter(source, "ПР"));
        assertEquals(Arrays.asList("Привет", "поле"),
                VariantFinalDictionary.filter(source, "П"));
        assertEquals(source, VariantFinalDictionary.filter(source, " "));
        assertTrue(VariantFinalDictionary.filter(null, "x").isEmpty());
        assertTrue(VariantFinalDictionary.filter(Collections.emptyList(), "x").isEmpty());
        assertFalse(VariantFinalDictionary.containsIgnoreCase(null, "x"));
        assertFalse(VariantFinalDictionary.containsIgnoreCase(source, "  "));
    }

    @Test
    public void cachedLowercaseIndexFiltersIntoReusableList() {
        List<String> source = Arrays.asList("Привет", "девочка", "поле");
        List<String> lower = new java.util.ArrayList<>();
        VariantFinalDictionary.fillLower(source, lower);
        List<String> out = new java.util.ArrayList<>(Arrays.asList("stale"));
        VariantFinalDictionary.filterInto(source, lower, "ПР", out);
        assertEquals(Collections.singletonList("Привет"), out);
        VariantFinalDictionary.filterInto(source, lower, "", out);
        assertEquals(source, out);
        VariantFinalDictionary.filterInto(source, lower, "нет", out);
        assertTrue(out.isEmpty());
    }
}
