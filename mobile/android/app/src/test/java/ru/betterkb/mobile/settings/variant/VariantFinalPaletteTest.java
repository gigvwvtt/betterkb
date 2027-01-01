package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import ru.betterkb.mobile.theme.ThemeRoles;

public class VariantFinalPaletteTest {
    @Test
    public void lightPaletteKeepsReadableRoles() {
        VariantFinalPalette p = VariantFinalPalette.from(false, 0xFFF8FAFC, 0xFFF8FAFC, 0xFF1F2937,
                0xFF4B5563, 0xFF0F766E, 0xFFFFFFFF, 0xFFD7E9E8, 0xFF14B8A6);
        assertTrue(!p.dark);
        assertTrue(ThemeRoles.contrast(p.bg, p.ink) >= 7.0);
        assertTrue(ThemeRoles.contrast(p.card, p.muted) >= 4.5);
        assertTrue(ThemeRoles.contrast(p.card, p.faint) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.accent, p.onAccent) >= 4.5);
        assertTrue(ThemeRoles.contrast(p.card, p.accentText) >= 4.5);
        assertTrue(ThemeRoles.contrast(p.inverseBg, p.inverseInk) >= 7.0);
    }

    @Test
    public void darkPaletteKeepsReadableRoles() {
        VariantFinalPalette p = VariantFinalPalette.from(true, 0xFF000000, 0xFF000000, 0xFFF5F7FA,
                0xFFA8B0BD, 0xFF22D3EE, 0xFF000000, 0xFF22222A, 0xFFA78BFA);
        assertTrue(p.dark);
        assertTrue(ThemeRoles.contrast(p.bg, p.ink) >= 7.0);
        assertTrue(ThemeRoles.contrast(p.card, p.muted) >= 4.5);
        assertTrue(ThemeRoles.contrast(p.card, p.faint) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.accent, p.onAccent) >= 4.5);
        assertTrue(ThemeRoles.contrast(p.card, p.accentText) >= 4.5);
        assertTrue(ThemeRoles.contrast(p.inverseBg, p.inverseInk) >= 7.0);
    }

    @Test
    public void lowContrastAccentFallsBackToReadableOnAccent() {
        VariantFinalPalette p = VariantFinalPalette.from(false, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF111111,
                0xFF555555, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFEEEEEE, 0xFFDDDDDD);
        assertTrue(ThemeRoles.contrast(p.accent, p.onAccent) >= 4.5);
        assertTrue(ThemeRoles.contrast(p.card, p.ink) >= 7.0);
        assertEquals(false, p.dark);
    }
}
