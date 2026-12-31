package ru.betterkb.mobile.panels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class EmojiQueryTest {
    @Test
    public void appendsLowercaseLettersAndDigitsOnly() {
        EmojiQuery query = new EmojiQuery();
        assertTrue(query.appendChar('A'));
        assertTrue(query.appendChar('7'));
        assertFalse(query.appendChar(' '));
        assertFalse(query.appendChar('-'));
        assertEquals("a7", query.text());
    }

    @Test
    public void backspaceRemovesLastCharacter() {
        EmojiQuery query = new EmojiQuery();
        assertFalse(query.backspace());
        assertTrue(query.appendChar('\u041f'));
        assertTrue(query.appendChar('q'));
        assertTrue(query.backspace());
        assertEquals("\u043f", query.text());
        assertTrue(query.backspace());
        assertTrue(query.isEmpty());
        assertFalse(query.backspace());
    }

    @Test
    public void lengthLimitAppliesToCharactersAndSpaces() {
        EmojiQuery query = new EmojiQuery();
        for (int i = 0; i < EmojiQuery.MAX_LENGTH; i++) {
            assertTrue(query.appendChar('a'));
        }
        assertEquals(EmojiQuery.MAX_LENGTH, query.text().length());
        assertFalse(query.appendChar('b'));
        assertFalse(query.appendSpace());
    }

    @Test
    public void spaceAvoidsDuplicates() {
        EmojiQuery query = new EmojiQuery();
        assertTrue(query.appendSpace());
        assertFalse(query.appendSpace());
        assertTrue(query.appendChar('a'));
        assertTrue(query.appendSpace());
        assertEquals(" a ", query.text());
    }

    @Test
    public void resetClearsTextAndNormalizesLanguage() {
        EmojiQuery query = new EmojiQuery();
        query.setLanguage(7);
        assertEquals(EmojiQuery.LANG_RU, query.language());
        query.setLanguage(EmojiQuery.LANG_EN);
        assertTrue(query.appendChar('x'));
        query.reset(EmojiQuery.LANG_EN);
        assertEquals("", query.text());
        assertEquals(EmojiQuery.LANG_EN, query.language());
    }
}
