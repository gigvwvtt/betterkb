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
        assertEquals(ThemeRoles.Family.SOLID, ThemeRoles.family("solid", ""));
        assertEquals(ThemeRoles.Family.SOLID, ThemeRoles.family("palette", ""));
        assertEquals(ThemeRoles.Family.SOLID, ThemeRoles.family(" SOLID ", ""));
    }

    @Test
    public void defaultMetricsFollowDesignDimensions() {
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
    public void boxedSettingAddsKeycapOutlineForSolidAndGradient() {
        for (ThemeRoles.Family family : new ThemeRoles.Family[]{
                ThemeRoles.Family.SOLID, ThemeRoles.Family.GRADIENT}) {
            ThemeRoles.Metrics off = ThemeRoles.metrics(family, false);
            ThemeRoles.Metrics on = ThemeRoles.metrics(family, true);
            assertFalse(family + " native outline stays off", off.outline);
            assertTrue(family + " boxed outline turns on", on.outline);
            assertTrue(on.letterKeycaps);
            assertTrue(on.buttonKeycaps);
            assertEquals(off.gradient, on.gradient);
        }
        assertTrue(ThemeRoles.metrics(ThemeRoles.Family.OUTLINE, false).outline);
        assertTrue(ThemeRoles.metrics(ThemeRoles.Family.OUTLINE, true).outline);
        assertTrue(ThemeRoles.metrics(ThemeRoles.Family.ZE_CLASSIC, false).outline);
        assertTrue(ThemeRoles.metrics(ThemeRoles.Family.ZE_CLASSIC, true).outline);
        assertTrue(ThemeRoles.metrics("solid", "", true).outline);
        assertFalse(ThemeRoles.metrics("solid", "", false).outline);
        for (ThemeRoles.Family family : ThemeRoles.Family.values()) {
            assertTrue(family + " boxed always outlines", ThemeRoles.metrics(family, true).outline);
        }
    }

    @Test
    public void boxedOutlineStaysVisibleOnSolidKeycapFills() {
        int darkSurface = 0xFF101418;
        int darkKeyBg = ThemeRoles.keycapFallback(darkSurface, 0xFFE6EDF7, true);
        int darkOutline = ThemeRoles.outlineColor(0xFFE6EDF7, 0, darkKeyBg, true);
        assertTrue(ThemeRoles.contrast(darkKeyBg,
                ThemeRoles.compositeOver(darkOutline, darkKeyBg)) >= 1.5);

        int lightSurface = 0xFFF8FAFC;
        int lightKeyBg = ThemeRoles.keycapFallback(lightSurface, 0xFF1F2937, false);
        int lightOutline = ThemeRoles.outlineColor(0xFF1F2937, 0, lightKeyBg, false);
        assertTrue(ThemeRoles.contrast(lightKeyBg,
                ThemeRoles.compositeOver(lightOutline, lightKeyBg)) >= 1.5);
    }

    @Test
    public void solidFamilyDrawsLetterAndButtonCapsOnFlatBackground() {
        ThemeRoles.Metrics solid = ThemeRoles.metrics(ThemeRoles.Family.SOLID, false);
        assertTrue(solid.letterKeycaps);
        assertTrue(solid.buttonKeycaps);
        assertFalse(solid.gradient);
        assertFalse(solid.outline);
        assertEquals(6f, solid.radiusDp, 0.001f);
        assertEquals(3f, solid.insetXDp, 0.001f);
        assertEquals(5f, solid.insetYDp, 0.001f);
        assertEquals(1f, solid.shadowHeightDp, 0.001f);
        ThemeRoles.Metrics viaStyle = ThemeRoles.metrics("solid", "", false);
        assertTrue(viaStyle.letterKeycaps);
        assertTrue(viaStyle.buttonKeycaps);
        assertFalse(viaStyle.gradient);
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
        assertEquals(0xCCE6EDF7, hint);
        int hintFromSuggestion = ThemeRoles.hintColor(0xFFE6EDF7, 0xFF60A5FA);
        assertEquals(0xCC60A5FA, hintFromSuggestion);
        assertEquals(0xFF000000, ThemeRoles.readable(0xFFFFFFFF, 0x00000000));
        assertEquals(0xFFFFFFFF, ThemeRoles.readable(0xFF141E30, 0x00000000));
    }

    @Test
    public void hoverPanelUsesPaletteTokensWithContrastingSelection() {
        int panel = ThemeRoles.hoverPanelBg(0xFF44475A, 0xFF44475A, 0xFF282A36, true);
        assertEquals(0xFF44475A, panel);
        int fg = ThemeRoles.hoverPanelFg(0xFFF8F8F2, 0xFFF8F8F2, panel, true);
        assertEquals(0xFFF8F8F2, fg);
        int selectedBg = ThemeRoles.hoverSelectedBg(panel, 0xFF44475A, 0xFFF8F8F2,
                0xFFBD93F9, 0xFF282A36, true);
        assertEquals(0xFFBD93F9, selectedBg);
        int selectedFg = ThemeRoles.hoverSelectedFg(selectedBg, 0xFF44475A, 0xFFF8F8F2,
                0xFF282A36, true);
        assertEquals(0xFF282A36, selectedFg);
        assertTrue(ThemeRoles.contrast(selectedBg, selectedFg) >= 2.4);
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

    @Test
    public void wcagContrastUsesLinearizedSrgbLuminance() {
        assertEquals(4.99, ThemeRoles.contrast(0xFF586E75, 0xFFFDF6E3), 0.05);
        assertEquals(4.34, ThemeRoles.contrast(0xFF1E66F5, 0xFFEFF1F5), 0.05);
        assertEquals(3.47, ThemeRoles.contrast(0xFF907AA9, 0xFFFAF4ED), 0.05);
        assertEquals(3.33, ThemeRoles.contrast(0xFFB57614, 0xFFFBF1C7), 0.05);
        assertEquals(21.0, ThemeRoles.contrast(0xFFFFFFFF, 0xFF000000), 0.1);
    }

    @Test
    public void solarizedLightTextSurvivesReadable() {
        int keyFg = ThemeRoles.readable(0xFFFDF6E3, 0xFF586E75);
        assertEquals(0xFF586E75, keyFg);
        int keyFgOnKey = ThemeRoles.readable(0xFFEEE8D5, 0xFF586E75);
        assertEquals(0xFF586E75, keyFgOnKey);
        assertNotEquals(0xFF111827, keyFg);
    }

    @Test
    public void lightThemeAccentsSurviveCandidateColor() {
        int latteSelected = ThemeRoles.candidateColor(0xFF1E66F5, 0xFF4C4F69, 0xFFEFF1F5, false);
        int latteSuggestion = ThemeRoles.candidateColor(0xFF6C6F85, 0xFF4C4F69, 0xFFEFF1F5, false);
        assertEquals(0xFF1E66F5, latteSelected);
        assertEquals(0xFF6C6F85, latteSuggestion);
        assertNotEquals(latteSelected, latteSuggestion);

        int dawnSelected = ThemeRoles.candidateColor(0xFF907AA9, 0xFF575279, 0xFFFAF4ED, false);
        int dawnSuggestion = ThemeRoles.candidateColor(0xFF797593, 0xFF575279, 0xFFFAF4ED, false);
        assertEquals(0xFF907AA9, dawnSelected);
        assertEquals(0xFF797593, dawnSuggestion);

        int gruvboxSelected = ThemeRoles.candidateColor(0xFFB57614, 0xFF3C3836, 0xFFFBF1C7, false);
        int gruvboxSuggestion = ThemeRoles.candidateColor(0xFF665C54, 0xFF3C3836, 0xFFFBF1C7, false);
        assertEquals(0xFFB57614, gruvboxSelected);
        assertEquals(0xFF665C54, gruvboxSuggestion);

        assertNotEquals(0xFF111827, latteSelected);
        assertNotEquals(0xFF111827, dawnSelected);
        assertNotEquals(0xFF111827, gruvboxSelected);
    }

    @Test
    public void draculaCommentHintRemainsPaletteColor() {
        int suggestion = ThemeRoles.candidateColor(0xFF6272A4, 0xFFF8F8F2, 0xFF282A36, true);
        assertEquals(0xFF6272A4, suggestion);
        int hint = ThemeRoles.hintColor(0xFFF8F8F2, 0xFF6272A4);
        assertEquals(0xCC6272A4, hint);
    }

    @Test
    public void actionForegroundsRemainPaletteColorsOnActionKeys() {
        assertEquals(0xFFFFFFFF, ThemeRoles.readable(0xFF0F766E, 0xFFFFFFFF));
        assertEquals(0xFF111827, ThemeRoles.readable(0xFF60A5FA, 0xFF111827));
        assertEquals(0xFFFFFFFF, ThemeRoles.readable(0xFF1E66F5, 0xFFFFFFFF));
        assertEquals(0xFF303446, ThemeRoles.readable(0xFF8CAAEE, 0xFF303446));
        assertEquals(0xFF24273A, ThemeRoles.readable(0xFF8AADF4, 0xFF24273A));
        assertEquals(0xFF1E1E2E, ThemeRoles.readable(0xFF89B4FA, 0xFF1E1E2E));
        assertEquals(0xFF2E3440, ThemeRoles.readable(0xFF88C0D0, 0xFF2E3440));
        assertEquals(0xFF282A36, ThemeRoles.readable(0xFFBD93F9, 0xFF282A36));
        assertEquals(0xFF282828, ThemeRoles.readable(0xFFFABD2F, 0xFF282828));
        assertEquals(0xFF282828, ThemeRoles.readable(0xFFB57614, 0xFF282828));
        assertEquals(0xFF002B36, ThemeRoles.readable(0xFF268BD2, 0xFF002B36));
        assertEquals(0xFF191724, ThemeRoles.readable(0xFFC4A7E7, 0xFF191724));
        assertEquals(0xFF232136, ThemeRoles.readable(0xFFC4A7E7, 0xFF232136));
        assertEquals(0xFFFFFFFF, ThemeRoles.readable(0xFF907AA9, 0xFFFFFFFF));
        assertEquals(0xFF000000, ThemeRoles.readable(0xFF22D3EE, 0xFF000000));
    }
}
