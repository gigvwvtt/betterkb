package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class VariantADictionaryTest {
    @Test
    public void normalizeTrimsAndLowercases() {
        assertEquals("привет", VariantADictionary.normalizeWord("  ПрИвЕт \n"));
        assertEquals("", VariantADictionary.normalizeWord(null));
        assertEquals("", VariantADictionary.normalizeWord("   "));
    }

    @Test
    public void lookupFindsExistingWordsCaseInsensitivelyAcrossLists() {
        List<String> user = Arrays.asList("Привет", "мир");
        List<String> blocked = Collections.singletonList("Мир");
        List<String> learned = Collections.singletonList("слово");
        VariantADictionary.Lookup word = VariantADictionary.lookup(
                user, blocked, learned, "  МИР ");
        assertTrue(word.found());
        assertEquals("мир", word.word);
        assertTrue(word.user);
        assertTrue(word.blocked);
        assertFalse(word.learned);

        VariantADictionary.Lookup learnedOnly = VariantADictionary.lookup(
                user, blocked, learned, "СЛОВО");
        assertTrue(learnedOnly.found());
        assertFalse(learnedOnly.user);
        assertFalse(learnedOnly.blocked);
        assertTrue(learnedOnly.learned);
    }

    @Test
    public void lookupMissKeepsNormalizedWordForAdding() {
        VariantADictionary.Lookup missing = VariantADictionary.lookup(
                Collections.singletonList("привет"),
                Collections.<String>emptyList(),
                Collections.<String>emptyList(),
                "  Новое ");
        assertFalse(missing.found());
        assertEquals("новое", missing.word);
        assertFalse(missing.user);
        assertFalse(missing.blocked);
        assertFalse(missing.learned);
    }

    @Test
    public void nullListsAndEmptyInputAreSafe() {
        VariantADictionary.Lookup empty = VariantADictionary.lookup(null, null, null, " ");
        assertFalse(empty.found());
        assertEquals("", empty.word);
        VariantADictionary.Lookup missing = VariantADictionary.lookup(null, null, null, "test");
        assertFalse(missing.found());
        assertEquals("test", missing.word);
    }
}
