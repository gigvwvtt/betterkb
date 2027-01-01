package ru.betterkb.mobile.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class HoldOptionsTest {
    @Test
    public void hintOnlyKeyStillHasSelectableOption() {
        List<String> opts = HoldOptions.merge("1", Collections.<String>emptyList());
        assertEquals(Arrays.asList("1"), opts);
        assertTrue(HoldOptions.hasAny("1", Collections.<String>emptyList()));
    }

    @Test
    public void accentsOnlyKeyKeepsExistingAlternatives() {
        List<String> opts = HoldOptions.merge("", Arrays.asList("ё"));
        assertEquals(Arrays.asList("ё"), opts);
        assertTrue(HoldOptions.hasAny("", Arrays.asList("ё")));
        assertTrue(HoldOptions.merge("", Arrays.asList("á", "ä"))
                .equals(Arrays.asList("á", "ä")));
    }

    @Test
    public void hintComesFirstThenAccentsAndDuplicatesAreDropped() {
        List<String> opts = HoldOptions.merge("5", Arrays.asList("ё"));
        assertEquals(Arrays.asList("5", "ё"), opts);
        assertEquals(Arrays.asList("1"), HoldOptions.merge("1", Arrays.asList("1")));
        assertEquals(Arrays.asList("@", "á"), HoldOptions.merge("@", Arrays.asList("@", "á")));
        assertEquals(Arrays.asList("A", "á"), HoldOptions.merge("A", Arrays.asList("a", "á")));
        assertEquals(Arrays.asList("ё"), HoldOptions.merge("ё", Arrays.asList("Ё", "ё")));
    }

    @Test
    public void symbolsDigitsAndRuntimeAccentListsArePreserved() {
        List<String> accents = new ArrayList<>(Arrays.asList(
                "á", "ā", "ä", "ã", "â", "å", "à", "ă", "ą", "ǎ", "ạ", "æ"));
        List<String> opts = HoldOptions.merge("@", accents);
        assertEquals(13, opts.size());
        assertEquals("@", opts.get(0));
        assertEquals("á", opts.get(1));
        assertTrue(HoldOptions.hasAny("₽", Collections.<String>emptyList()));
        assertFalse(HoldOptions.hasAny(null, Collections.<String>emptyList()));
        assertFalse(HoldOptions.hasAny("", Collections.<String>emptyList()));
        assertFalse(HoldOptions.hasAny(null, null));
    }
}
