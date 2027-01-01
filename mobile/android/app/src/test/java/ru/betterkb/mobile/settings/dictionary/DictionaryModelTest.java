package ru.betterkb.mobile.settings.dictionary;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class DictionaryModelTest {
    private static final List<String> USER = Arrays.asList("привет", "Девочка");
    private static final List<String> BLOCKED = Arrays.asList("какао");
    private static final List<String> LEARNED = Arrays.asList("ёлка");

    @Test
    public void classifiesEmptyExistingAndNewWords() {
        assertEquals(DictionaryModel.AddResult.EMPTY,
                DictionaryModel.classify("   ", USER, BLOCKED, LEARNED));
        assertEquals(DictionaryModel.AddResult.EXISTS_USER,
                DictionaryModel.classify("  ПРИВЕТ ", USER, BLOCKED, LEARNED));
        assertEquals(DictionaryModel.AddResult.EXISTS_BLOCKED,
                DictionaryModel.classify("Какао", USER, BLOCKED, LEARNED));
        assertEquals(DictionaryModel.AddResult.EXISTS_LEARNED,
                DictionaryModel.classify("ЁЛКА", USER, BLOCKED, LEARNED));
        assertEquals(DictionaryModel.AddResult.NEW_WORD,
                DictionaryModel.classify("новое", USER, BLOCKED, LEARNED));
        assertEquals(1, DictionaryModel.tabForResult(
                DictionaryModel.AddResult.EXISTS_BLOCKED));
        assertEquals(2, DictionaryModel.tabForResult(
                DictionaryModel.AddResult.EXISTS_LEARNED));
        assertEquals(0, DictionaryModel.tabForResult(
                DictionaryModel.AddResult.NEW_WORD));
    }

    @Test
    public void filtersCaseInsensitivelyAndPreservesOrder() {
        List<String> source = Arrays.asList("Привет", "девочка", "поле");
        assertEquals(Collections.singletonList("Привет"),
                DictionaryModel.filter(source, "ПР"));
        assertEquals(Arrays.asList("Привет", "поле"),
                DictionaryModel.filter(source, "П"));
        assertEquals(source, DictionaryModel.filter(source, " "));
        assertTrue(DictionaryModel.filter(null, "x").isEmpty());
        assertTrue(DictionaryModel.filter(Collections.emptyList(), "x").isEmpty());
        assertFalse(DictionaryModel.containsIgnoreCase(null, "x"));
        assertFalse(DictionaryModel.containsIgnoreCase(source, "  "));
    }

    @Test
    public void cachedLowercaseIndexFiltersIntoReusableList() {
        List<String> source = Arrays.asList("Привет", "девочка", "поле");
        List<String> lower = new java.util.ArrayList<>();
        DictionaryModel.fillLower(source, lower);
        List<String> out = new java.util.ArrayList<>(Arrays.asList("stale"));
        DictionaryModel.filterInto(source, lower, "ПР", out);
        assertEquals(Collections.singletonList("Привет"), out);
        DictionaryModel.filterInto(source, lower, "", out);
        assertEquals(source, out);
        DictionaryModel.filterInto(source, lower, "нет", out);
        assertTrue(out.isEmpty());
    }
}
