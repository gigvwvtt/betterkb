package ru.betterkb.mobile.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ThemeRolesTest {
    @Test
    public void familyRecognizesStyleVariants() {
        assertEquals(ThemeRoles.Family.GRADIENT, ThemeRoles.family("gradient", ""));
        assertEquals(ThemeRoles.Family.FLAT, ThemeRoles.family("flat", ""));
        assertEquals(ThemeRoles.Family.MATERIAL, ThemeRoles.family("material", ""));
        assertEquals(ThemeRoles.Family.OUTLINE, ThemeRoles.family("outline", ""));
        assertEquals(ThemeRoles.Family.ZE_CLASSIC, ThemeRoles.family("ze classic", ""));
        assertEquals(ThemeRoles.Family.BOXED, ThemeRoles.family("create", ""));
        assertEquals(ThemeRoles.Family.IMAGE, ThemeRoles.family("image", ""));
        assertEquals(ThemeRoles.Family.PLAYFUL, ThemeRoles.family("christmas", "Twinkles"));
        assertEquals(ThemeRoles.Family.PLAYFUL, ThemeRoles.family("", "Rainbow"));
        assertEquals(ThemeRoles.Family.GRADIENT, ThemeRoles.family("", ""));
    }

    @Test
    public void defaultMetricsFollowFleksyDimensions() {
        ThemeRoles.Metrics m = ThemeRoles.metrics(ThemeRoles.Family.GRADIENT, false);
        assertEquals(6f, m.radiusDp, 0.001f);
        assertEquals(2.5f, m.insetXDp, 0.001f);
        assertEquals(5f, m.insetYDp, 0.001f);
        assertEquals(1f, m.shadowHeightDp, 0.001f);
        assertEquals(3f, m.hoverRadiusDp, 0.001f);
        assertFalse(m.letterKeycaps);
        assertTrue(m.buttonKeycaps);
        assertTrue(m.gradient);
        assertFalse(m.outline);
    }

    @Test
    public void boxedSettingForcesKeycapsWithoutChangingGradientRule() {
        ThemeRoles.Metrics boxed = ThemeRoles.metrics(ThemeRoles.Family.GRADIENT, true);
        assertTrue(boxed.letterKeycaps);
        assertTrue(boxed.buttonKeycaps);
        assertEquals(6f, boxed.radiusDp, 0.001f);
        assertEquals(1f, boxed.shadowHeightDp, 0.001f);
        assertTrue(boxed.gradient);

        ThemeRoles.Metrics flat = ThemeRoles.metrics(ThemeRoles.Family.GRADIENT, true);
        assertTrue(flat.letterKeycaps);
        ThemeRoles.Metrics flatTheme = ThemeRoles.metrics(ThemeRoles.Family.FLAT, true);
        assertFalse(flatTheme.gradient);
        assertTrue(flatTheme.letterKeycaps);
    }

    @Test
    public void styleMetricsDifferForFlatMaterialOutlineAndClassic() {
        ThemeRoles.Metrics flat = ThemeRoles.metrics(ThemeRoles.Family.FLAT, false);
        assertFalse(flat.gradient);
        assertEquals(0f, flat.shadowHeightDp, 0.001f);
        assertFalse(flat.buttonKeycaps);

        ThemeRoles.Metrics material = ThemeRoles.metrics(ThemeRoles.Family.MATERIAL, false);
        assertTrue(material.letterKeycaps);
        assertEquals(6f, material.radiusDp, 0.001f);
        assertEquals(1f, material.shadowHeightDp, 0.001f);

        ThemeRoles.Metrics outline = ThemeRoles.metrics(ThemeRoles.Family.OUTLINE, false);
        assertTrue(outline.letterKeycaps);
        assertTrue(outline.outline);
        assertEquals(0f, outline.shadowHeightDp, 0.001f);

        ThemeRoles.Metrics classic = ThemeRoles.metrics(ThemeRoles.Family.ZE_CLASSIC, false);
        assertTrue(classic.letterKeycaps);
        assertTrue(classic.outline);
        assertEquals(1f, classic.shadowHeightDp, 0.001f);
    }

    @Test
    public void gradientIsSkippedForFlatOrUniformBackgrounds() {
        assertTrue(ThemeRoles.shouldDrawGradient(true, 0xFF000000, 0xFF111111, 0xFF222222));
        assertFalse(ThemeRoles.shouldDrawGradient(true, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF));
        assertFalse(ThemeRoles.shouldDrawGradient(false, 0xFF000000, 0xFF111111, 0xFF222222));
        assertEquals(0xFF222222, ThemeRoles.gradientStop(0x00000000, 0xFF222222, 0xFF000000));
        assertEquals(0xFF000000, ThemeRoles.gradientStop(0x00000000, 0x00000000, 0xFF000000));
    }

    @Test
    public void missingColorsFallBackSafely() {
        int darkSurface = ThemeRoles.surfaceColor(0x00000000, 0x00000000, true);
        int lightSurface = ThemeRoles.surfaceColor(0x00000000, 0x00000000, false);
        assertTrue(ThemeRoles.contrast(darkSurface, 0xFFFFFFFF) >= 4.0);
        assertTrue(ThemeRoles.contrast(lightSurface, 0xFF000000) >= 4.0);
        int keycap = ThemeRoles.keycapFallback(0xFFFFFFFF, 0x00000000, false);
        assertNotEquals(0xFFFFFFFF, keycap);
        assertTrue(ThemeRoles.opaque(keycap));
        int hint = ThemeRoles.hintColor(0xFFE6EDF7, 0x00000000);
        assertEquals(0x99E6EDF7, hint);
        int hintFromSuggestion = ThemeRoles.hintColor(0xFFE6EDF7, 0xFF60A5FA);
        assertEquals(0x9960A5FA, hintFromSuggestion);
        assertEquals(0xFF111827, ThemeRoles.readable(0xFFFFFFFF, 0x00000000));
        assertEquals(0xFFFFFFFF, ThemeRoles.readable(0xFF141E30, 0x00000000));
    }

    @Test
    public void hoverPanelUsesHoverTokensWithContrastingSelection() {
        int panel = ThemeRoles.hoverPanelBg(0xFF6750A4, 0xFF000000, 0xFFEBE7EF, false);
        assertEquals(0xFF6750A4, panel);
        int fg = ThemeRoles.hoverPanelFg(0xFFFFFFFF, 0xFF000000, panel, false);
        assertEquals(0xFFFFFFFF, fg);
        int selectedBg = ThemeRoles.hoverSelectedBg(panel, 0xFF6750A4, 0xFFFFFFFF,
                0xFF6750A4, 0xFFEBE7EF, false);
        assertEquals(0xFFFFFFFF, selectedBg);
        int selectedFg = ThemeRoles.hoverSelectedFg(selectedBg, 0xFF6750A4, 0xFFFFFFFF,
                0xFF6750A4, false);
        assertTrue(ThemeRoles.contrast(selectedBg, selectedFg) >= 2.4);
        assertTrue(ThemeRoles.opaque(selectedFg));
    }

    @Test
    public void transparentHoverFallsBackToButtonAndSurface() {
        int panel = ThemeRoles.hoverPanelBg(0x00000000, 0x00000000, 0xFF141E30, true);
        assertTrue(ThemeRoles.opaque(panel));
        assertNotEquals(0xFF141E30, panel);
        int fg = ThemeRoles.hoverPanelFg(0x00000000, 0xFFE6EDF7, panel, true);
        assertTrue(ThemeRoles.contrast(panel, fg) >= 2.4);
    }

    @Test
    public void pressedBackgroundAlwaysDiffersFromBase() {
        int base = 0xFF243B55;
        int pressed = ThemeRoles.pressedBg(base, 0x00000000, 0x00000000, 0xFF141E30);
        assertTrue(ThemeRoles.opaque(pressed));
        assertNotEquals(base, pressed);
        int fromHover = ThemeRoles.pressedBg(base, 0xFFF8F8F8, 0x00000000, 0xFF141E30);
        assertNotEquals(base, fromHover);
        assertTrue(ThemeRoles.contrast(fromHover, base) > 1.0);
    }

    @Test
    public void companionDarkFlagDrivesFallbackSurface() {
        assertTrue(ThemeRoles.isDarkSurface(0x00000000, false, true));
        assertFalse(ThemeRoles.isDarkSurface(0x00000000, false, false));
        assertTrue(ThemeRoles.isDarkSurface(0xFF191919, false, false));
        assertFalse(ThemeRoles.isDarkSurface(0xFFFFFFFF, true, true));
    }

    @Test
    public void candidateColorsStayReadableOnStrip() {
        int selected = ThemeRoles.candidateColor(0x00000000, 0xFFE6EDF7, 0xFF141E30, true);
        int suggestion = ThemeRoles.candidateColor(0x00000000, 0xFFE6EDF7, 0xFF141E30, true);
        assertTrue(ThemeRoles.opaque(selected));
        assertTrue(ThemeRoles.opaque(suggestion));
        assertTrue(ThemeRoles.contrast(0xFF141E30, selected) >= 2.4);
        int darkOnDark = ThemeRoles.candidateColor(0xFF000000, 0xFF000000, 0xFF141E30, true);
        assertTrue(ThemeRoles.contrast(0xFF141E30, darkOnDark) >= 2.4);
    }

    @Test
    public void familyCoversAllBundledStyleLabels() {
        assertEquals(ThemeRoles.Family.MATERIAL, ThemeRoles.family("material", ""));
        assertEquals(ThemeRoles.Family.PLAYFUL, ThemeRoles.family("pastel", ""));
        assertEquals(ThemeRoles.Family.PLAYFUL, ThemeRoles.family("colorchanging", "Timelapse"));
        assertEquals(ThemeRoles.Family.PLAYFUL, ThemeRoles.family("animated", "Swipechange"));
        assertEquals(ThemeRoles.Family.PLAYFUL, ThemeRoles.family("christmas", "Twinkles"));
        assertEquals(ThemeRoles.Family.IMAGE, ThemeRoles.family("image", ""));
        assertEquals(ThemeRoles.Family.FLAT, ThemeRoles.family("flat", ""));
    }

    @Test
    public void resolvedFillsMatchDialogAndPanelFallbacks() {
        int darkSurface = ThemeRoles.surfaceColor(0xFF000000, 0xFF000000, true);
        int lightSurface = ThemeRoles.surfaceColor(0xFFFFFFFF, 0xFFFFFFFF, false);
        int darkKey = ThemeRoles.keycapColor(0x00000000, darkSurface, 0x00000000, true);
        int lightKey = ThemeRoles.keycapColor(0x00000000, lightSurface, 0x00000000, false);
        assertTrue(ThemeRoles.opaque(darkKey));
        assertTrue(ThemeRoles.opaque(lightKey));
        assertTrue(ThemeRoles.contrast(darkSurface, ThemeRoles.readable(darkKey, 0)) >= 2.4);
        assertTrue(ThemeRoles.contrast(lightSurface, ThemeRoles.readable(lightKey, 0)) >= 2.4);

        int semiButton = ThemeRoles.buttonColor(0x66FFFFFF, darkSurface, 0xFF111827, true);
        assertNotEquals(0x66FFFFFF, semiButton);
        assertTrue(ThemeRoles.opaque(semiButton));
        assertEquals(ThemeRoles.keycapFallback(darkSurface, 0xFF111827, true),
                ThemeRoles.resolvedFill(0x00000000, darkSurface,
                        ThemeRoles.keycapFallback(darkSurface, 0xFF111827, true)));
        assertTrue(ThemeRoles.opaque(ThemeRoles.accentColor(
                0x00000000, lightSurface, 0x00000000, false)));
    }

    @Test
    public void outlineBorderStaysVisibleOnKeyBackground() {
        int darkBg = 0xFF141E30;
        int darkOutline = ThemeRoles.outlineColor(0x00000000, 0x00000000, darkBg, true);
        assertEquals(0x99, darkOutline >>> 24);
        assertTrue(ThemeRoles.contrast(darkBg,
                ThemeRoles.compositeOver(darkOutline, darkBg)) >= 1.5);
        int lowContrast = ThemeRoles.outlineColor(0xFF151F31, 0x00000000, darkBg, true);
        assertTrue(ThemeRoles.contrast(darkBg,
                ThemeRoles.compositeOver(lowContrast, darkBg)) >= 1.5);

        int lightBg = 0xFFF5F5F7;
        int lightOutline = ThemeRoles.outlineColor(0xFFFFFFFF, 0x00000000, lightBg, false);
        assertTrue(ThemeRoles.contrast(lightBg,
                ThemeRoles.compositeOver(lightOutline, lightBg)) >= 1.5);
    }
}
