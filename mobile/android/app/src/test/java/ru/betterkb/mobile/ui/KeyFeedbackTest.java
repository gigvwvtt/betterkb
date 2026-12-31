package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class KeyFeedbackTest {
    @Test
    public void mapsKeyKindsToSoundCategories() {
        assertEquals(KeyFeedback.Sound.SPACE, KeyFeedback.soundForKind(KeyFeedback.KIND_SPACE));
        assertEquals(KeyFeedback.Sound.DELETE, KeyFeedback.soundForKind(KeyFeedback.KIND_DELETE));
        assertEquals(KeyFeedback.Sound.RETURN, KeyFeedback.soundForKind(KeyFeedback.KIND_ENTER));
        assertEquals(KeyFeedback.Sound.STANDARD, KeyFeedback.soundForKind(KeyFeedback.KIND_LETTER));
        assertEquals(KeyFeedback.Sound.STANDARD, KeyFeedback.soundForKind(KeyFeedback.KIND_SHIFT));
        assertEquals(KeyFeedback.Sound.STANDARD, KeyFeedback.soundForKind(KeyFeedback.KIND_CAPSLOCK));
        assertEquals(KeyFeedback.Sound.STANDARD,
                KeyFeedback.soundForKind(KeyFeedback.KIND_PUNCTUATION));
        assertEquals(KeyFeedback.Sound.STANDARD, KeyFeedback.soundForKind(KeyFeedback.KIND_NUMBERS));
        assertEquals(KeyFeedback.Sound.CLICK, KeyFeedback.soundForKind(KeyFeedback.KIND_MAGIC));
        assertEquals(KeyFeedback.Sound.CLICK, KeyFeedback.soundForKind(KeyFeedback.KIND_EMOJI));
        assertEquals(KeyFeedback.Sound.CLICK, KeyFeedback.soundForKind(KeyFeedback.KIND_ACTION));
        assertEquals(KeyFeedback.Sound.CLICK, KeyFeedback.soundForKind(99));
    }
}
