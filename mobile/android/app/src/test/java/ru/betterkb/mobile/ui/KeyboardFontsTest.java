package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KeyboardFontsTest {
    @Test
    public void defaultAndSelectableFontsUseOpenCyrillicFamilies() {
        assertEquals("Manrope-Medium.ttf", KeyboardFonts.defaultFile());
        assertEquals("Manrope Medium", KeyboardFonts.displayName(KeyboardFonts.defaultFile()));
        KeyboardFonts.Entry[] selectable = KeyboardFonts.selectable();
        assertEquals(10, selectable.length);
        for (KeyboardFonts.Entry entry : selectable) {
            assertTrue(entry.selectable);
            assertTrue(entry.file.endsWith(".ttf"));
            assertFalse(entry.name.isEmpty());
        }
        assertNotNull(KeyboardFonts.findSelectable("Roboto-Medium.ttf"));
        assertNotNull(KeyboardFonts.findSelectable("Manrope-Bold"));
        assertEquals("Manrope-Bold.ttf", KeyboardFonts.boldFileFor("Manrope-Medium.ttf"));
        assertEquals("Manrope-Bold.ttf", KeyboardFonts.boldFileFor("Manrope-Bold.ttf"));
        assertEquals("Roboto-Bold.ttf", KeyboardFonts.boldFileFor("Roboto-Light.ttf"));
        assertEquals("Roboto-Bold.ttf", KeyboardFonts.boldFileFor("Roboto-Bold.ttf"));
        assertEquals(null, KeyboardFonts.boldFileFor("FiraSans-Regular.ttf"));
        assertEquals(null, KeyboardFonts.boldFileFor("Oswald-Regular.ttf"));
        assertEquals(null, KeyboardFonts.boldFileFor("Montserrat-Regular.ttf"));
    }

    @Test
    public void removedLegacyAndUnknownFontPreferencesFallBackSafely() {
        assertEquals("Manrope-Medium.ttf", KeyboardFonts.normalize("Gilroy-Medium.ttf"));
        assertEquals("Manrope-Medium.ttf", KeyboardFonts.normalize("HelveticaNeue.ttf"));
        assertEquals("Manrope-Medium.ttf", KeyboardFonts.normalize("flicon.ttf"));
        assertEquals("Manrope-Medium.ttf", KeyboardFonts.normalize("does-not-exist.ttf"));
        assertEquals("Manrope-Medium.ttf", KeyboardFonts.normalize(null));
        assertEquals("Manrope-Medium.ttf", KeyboardFonts.normalize(""));
        assertEquals("Roboto-Medium.ttf", KeyboardFonts.normalize("Roboto-Medium.ttf"));
        assertEquals("Roboto-Medium.ttf", KeyboardFonts.normalize("Roboto-Medium"));
        assertEquals("Manrope-Medium.ttf", KeyboardFonts.normalize("ZillaSlab-Medium.ttf"));
    }

    @Test
    public void iconStyleNormalizesToOutlineOrDefault() {
        assertEquals(IconStyle.OUTLINE, IconStyle.normalize(null));
        assertEquals(IconStyle.OUTLINE, IconStyle.normalize("unknown"));
        assertEquals(IconStyle.OUTLINE, IconStyle.normalize(IconStyle.OUTLINE));
        assertEquals(IconStyle.FILLED, IconStyle.normalize(" FILLED "));
        assertFalse(IconStyle.isFilled("outline"));
        assertTrue(IconStyle.isFilled(IconStyle.FILLED));
        assertEquals(14, KeyboardIcons.values().length);
        for (KeyboardIcons icon : KeyboardIcons.values()) {
            assertEquals(icon, icon);
            assertNotNull(icon);
        }
    }
}
