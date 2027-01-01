package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import ru.betterkb.mobile.theme.ThemeRoles;

public class VariantAThemeTest {
    private static VariantATheme.Palette theme(int bg, boolean dark) {
        return VariantATheme.from(bg, bg, dark, dark,
                dark ? 0xFFE5EDF8 : 0xFF1F2937, 0xFF8A8F98,
                0xFF4188F5, dark ? 0xFF111827 : 0xFFFFFFFF,
                0xFF202B3D, 0xFF2C3A50, 0xFF2C3A50, 0xFFE5EDF8);
    }

    @Test
    public void lightThemeKeepsWarmPaperAndReadableText() {
        VariantATheme.Palette p = theme(0xFFF8FAFC, false);
        assertFalse(p.dark);
        assertTrue(ThemeRoles.contrast(p.paper, p.ink) >= 4.5);
        assertTrue(ThemeRoles.contrast(p.paper, p.ink2) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.paper, p.muted) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.paper2, p.paper3) >= 1.0);
        assertTrue(p.paper != p.paper2);
        assertTrue(p.paper2 != p.paper3);
        assertTrue(ThemeRoles.contrast(p.strong, p.cream) >= 4.5);
    }

    @Test
    public void darkAndAmoledThemesFollowSurfaceAndKeepContrast() {
        VariantATheme.Palette graphite = theme(0xFF111827, true);
        VariantATheme.Palette amoled = theme(0xFF000000, true);
        assertTrue(graphite.dark);
        assertTrue(amoled.dark);
        assertEquals(0xFF000000, amoled.paper);
        assertTrue(ThemeRoles.luminance(amoled.paper2) > ThemeRoles.luminance(amoled.paper));
        assertTrue(ThemeRoles.luminance(amoled.paper3) > ThemeRoles.luminance(amoled.paper2));
        assertTrue(ThemeRoles.luminance(graphite.paper) < 0.1);
        assertTrue(ThemeRoles.contrast(amoled.paper, amoled.ink) >= 4.5);
        assertTrue(ThemeRoles.contrast(graphite.paper, graphite.ink) >= 4.5);
        assertTrue(ThemeRoles.contrast(amoled.strong, amoled.cream) >= 4.5);
        assertTrue(ThemeRoles.contrast(graphite.strong, graphite.cream) >= 4.5);
    }

    @Test
    public void accentsAndSoftTonesRemainReadableOnDarkSurfaces() {
        VariantATheme.Palette p = theme(0xFF000000, true);
        assertTrue(ThemeRoles.contrast(p.paper, p.teal) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.paper, p.orange) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.paper, p.blue) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.paper, p.pink) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.paper, p.olive) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.paper, p.brown) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.paper, p.danger) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.paper, p.ok) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.tealSoft, p.tealDeep) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.dangerSoft, p.dangerDeep) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.okSoft, p.okDeep) >= 3.0);
        assertTrue(ThemeRoles.contrast(p.pinkSoft, p.pinkDeep) >= 3.0);
    }

    @Test
    public void invalidSurfaceFallsBackInsteadOfCrashing() {
        VariantATheme.Palette p = VariantATheme.from(0, 0, true, false,
                0, 0, 0, 0, 0, 0, 0, 0);
        assertTrue(p.dark);
        assertTrue(ThemeRoles.contrast(p.paper, p.ink) >= 4.5);
        assertTrue(ThemeRoles.contrast(p.strong, p.cream) >= 4.5);
    }
}
