package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KeyLabelLayoutTest {
    private static final float DENSITY = 2.75f;
    private static final float VIEW_WIDTH = 1080f;

    @Test
    public void verticalClassUsesSharedReferencesForLettersAndDigits() {
        String[] lower = {"a", "b", "g", "p", "q", "y", "x",
                "й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х",
                "ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э",
                "я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "ё"};
        for (String label : lower) {
            assertEquals(label, KeyLabelLayout.VerticalClass.LOWERCASE_LETTER,
                    KeyLabelLayout.verticalClass(label));
            assertEquals("x", KeyLabelLayout.referenceGlyph(
                    KeyLabelLayout.verticalClass(label)));
        }
        String[] upper = {"A", "G", "Й", "Ц", "У", "Б", "Щ", "Д", "Ё", "Ж"};
        for (String label : upper) {
            assertEquals(label, KeyLabelLayout.VerticalClass.UPPERCASE_LETTER,
                    KeyLabelLayout.verticalClass(label));
            assertEquals("H", KeyLabelLayout.referenceGlyph(
                    KeyLabelLayout.verticalClass(label)));
        }
        for (int d = 0; d <= 9; d++) {
            String label = String.valueOf(d);
            assertEquals(label, KeyLabelLayout.VerticalClass.DIGIT,
                    KeyLabelLayout.verticalClass(label));
            assertEquals("0", KeyLabelLayout.referenceGlyph(
                    KeyLabelLayout.verticalClass(label)));
        }
        String[] ink = {".", ",", "!", "?", "-", "…", ")", "(", "@", "₽",
                "~", "°", "RU", "EN", "betterkb", "?123", "", null};
        for (String label : ink) {
            assertEquals(String.valueOf(label), KeyLabelLayout.VerticalClass.INK_CENTERED,
                    KeyLabelLayout.verticalClass(label));
            assertNull(KeyLabelLayout.referenceGlyph(
                    KeyLabelLayout.verticalClass(label)));
        }
    }

    @Test
    public void lowercaseLettersShareOneBaselineRegardlessOfInkExtent() {
        float xTop = -20f;
        float xBottom = 0f;
        float expected = KeyLabelLayout.centeredBaselineOffset(xTop, xBottom);
        assertEquals(10f, expected, 0.0001f);
        Object[][] glyphs = {
                {"a", -20f, 0f},
                {"g", -20f, 7f},
                {"b", -31f, 0f},
                {"p", -20f, 7f},
                {"y", -20f, 8f},
                {"р", -20f, 7f},
                {"у", -20f, 7f},
                {"д", -20f, 8f},
                {"ц", -20f, 7f},
                {"щ", -20f, 8f},
                {"б", -32f, 0f},
                {"й", -31f, 0f},
                {"ё", -20f, 0f},
        };
        for (Object[] glyph : glyphs) {
            String label = (String) glyph[0];
            float inkTop = (Float) glyph[1];
            float inkBottom = (Float) glyph[2];
            float offset = KeyLabelLayout.baselineOffset(
                    label, xTop, xBottom, inkTop, inkBottom);
            assertEquals("shared lowercase baseline for " + label,
                    expected, offset, 0.0001f);
        }
    }

    @Test
    public void uppercaseAndDigitsShareClassBaselines() {
        float capTop = -28f;
        float capBottom = 0f;
        float expectedUpper = KeyLabelLayout.centeredBaselineOffset(capTop, capBottom);
        Object[][] upper = {
                {"A", -28f, 0f},
                {"G", -28f, 0f},
                {"Й", -30f, 0f},
                {"Б", -31f, 0f},
                {"Щ", -28f, 8f},
                {"Д", -28f, 8f},
                {"Ё", -30f, 0f},
        };
        for (Object[] glyph : upper) {
            String label = (String) glyph[0];
            float offset = KeyLabelLayout.baselineOffset(
                    label, capTop, capBottom, (Float) glyph[1], (Float) glyph[2]);
            assertEquals("shared uppercase baseline for " + label,
                    expectedUpper, offset, 0.0001f);
        }
        float digitTop = -22f;
        float digitBottom = 0f;
        float expectedDigit = KeyLabelLayout.centeredBaselineOffset(digitTop, digitBottom);
        for (int d = 0; d <= 9; d++) {
            float offset = KeyLabelLayout.baselineOffset(
                    String.valueOf(d), digitTop, digitBottom, -21f, 1f);
            assertEquals("shared digit baseline for " + d,
                    expectedDigit, offset, 0.0001f);
        }
    }

    @Test
    public void punctuationSymbolsAndMultiCharUseTheirOwnInkBoundingBox() {
        float refTop = -28f;
        float refBottom = 0f;
        float[][] inkGlyphs = {
                {-4f, 0f},    // period, comma
                {-24f, 0f},   // exclamation/question
                {-3f, 1f},    // hyphen
                {-6f, 2f},    // ellipsis
                {-22f, 2f},   // closing parenthesis
                {-22f, 4f},   // symbols @ ~ %
                {-12f, 12f},  // multi-char/tall fallback
        };
        String[] labels = {".", ",", "!", "?", "-", "…", ")", "(", "@", "₽",
                "~", "°", "RU", "EN", "betterkb", "?123", "", null};
        for (int i = 0; i < labels.length; i++) {
            String label = labels[i];
            float[] bounds = inkGlyphs[i % inkGlyphs.length];
            float expected = KeyLabelLayout.centeredBaselineOffset(bounds[0], bounds[1]);
            assertEquals(String.valueOf(label), expected,
                    KeyLabelLayout.baselineOffset(
                            label, refTop, refBottom, bounds[0], bounds[1]),
                    0.0001f);
        }
    }

    @Test
    public void descenderBodyStaysCenteredAndDescenderExtendsBelowBaseline() {
        float centerY = 50f;
        float xTop = -20f;
        float xBottom = 0f;
        float baseline = centerY + KeyLabelLayout.baselineOffset(
                "g", xTop, xBottom, -20f, 8f);
        assertEquals(60f, baseline, 0.0001f);
        assertEquals(centerY, baseline + (xTop + xBottom) / 2f, 0.0001f);
        float inkBottom = baseline + 8f;
        assertTrue("descender extends below baseline", inkBottom > baseline);
        assertTrue("descender stays below x-height body", inkBottom > centerY + 10f);
    }

    @Test
    public void originOffsetCentersInkBoundsForAllGlyphClasses() {
        float[][] glyphs = {
                {0f, 28f},    // wide RU letter
                {-3f, 10f},   // overhang j
                {1f, 24f},    // @
                {0f, 18f},    // ~
                {2f, 12f},    // punctuation .
                {0f, 62f},    // space label betterkb
                {0f, 32f},    // space label RU/EN
                {0f, 44f},    // action text ?123
        };
        float centerX = 120f;
        for (float[] bounds : glyphs) {
            float offset = KeyLabelLayout.centeredOriginOffset(bounds[0], bounds[1]);
            float originX = centerX + offset;
            float inkCenter = originX + (bounds[0] + bounds[1]) / 2f;
            assertEquals("origin center for bounds " + bounds[0] + "," + bounds[1],
                    centerX, inkCenter, 0.0001f);
        }
    }

    @Test
    public void hintSizeStaysBoundedAcrossModesAndKeyboardSizes() {
        String[] modes = {KeyboardTextSize.ADAPTIVE, KeyboardTextSize.SMALL,
                KeyboardTextSize.LARGE, KeyboardTextSize.XLARGE};
        for (String size : KeyboardSize.KEYS) {
            float scaleY = KeyboardGeometry.yScale(
                    VIEW_WIDTH, KeyboardSize.factor(size));
            float keyHeightPx = 112f * scaleY;
            float insetY = Math.min(5f * DENSITY, keyHeightPx * 0.18f);
            float rectHeight = keyHeightPx - 2f * insetY;
            float[] widths = {45f, 70f, 96f, 120f};
            for (String mode : modes) {
                float requested = KeyboardTextSize.hintSizePx(mode, DENSITY, rectHeight);
                for (float rectWidth : widths) {
                    float fitted = KeyLabelLayout.fitHintSizePx(
                            requested, rectWidth, rectHeight, DENSITY);
                    String label = size + " " + mode + " " + rectWidth;
                    assertTrue(label + " non-negative", fitted >= 0f);
                    assertTrue(label + " <= requested", fitted <= requested + 0.0001f);
                    if (fitted > 0f) {
                        assertTrue(label + " height bound",
                                fitted <= rectHeight
                                        * KeyLabelLayout.HINT_MAX_HEIGHT_FRACTION + 0.0001f);
                        assertTrue(label + " width bound",
                                fitted <= rectWidth
                                        * KeyLabelLayout.HINT_MAX_SIZE_WIDTH_FRACTION + 0.0001f);
                        assertTrue(label + " above min",
                                fitted >= KeyLabelLayout.HINT_MIN_SIZE_DP * DENSITY - 0.0001f);
                    }
                }
            }
        }
        assertEquals(0f, KeyLabelLayout.fitHintSizePx(
                12f, 40f, 20f, DENSITY), 0.0001f);
        assertEquals(0f, KeyLabelLayout.fitHintSizePx(
                12f, 0f, 60f, DENSITY), 0.0001f);
        assertEquals(0f, KeyLabelLayout.fitHintSizePx(
                0f, 60f, 60f, DENSITY), 0.0001f);
    }

    @Test
    public void hintFitsInsidePaddedKeyAndAvoidsMainLabelInk() {
        assertTrue(KeyLabelLayout.hintFits(0f, 0f, 100f, 70f,
                30f, 15f, 70f, 55f,
                80f, 4f, 96f, 18f,
                4f, 2f));
        assertFalse("overlap with main glyph",
                KeyLabelLayout.hintFits(0f, 0f, 100f, 70f,
                        30f, 15f, 70f, 55f,
                        60f, 4f, 96f, 30f,
                        4f, 2f));
        assertFalse("hint outside padded key",
                KeyLabelLayout.hintFits(0f, 0f, 100f, 70f,
                        30f, 15f, 70f, 55f,
                        80f, 2f, 96f, 18f,
                        4f, 2f));
        assertFalse("touching within gap counts as collision",
                KeyLabelLayout.hintFits(0f, 0f, 100f, 70f,
                        30f, 15f, 70f, 55f,
                        68f, 4f, 96f, 55f,
                        4f, 2f));
        assertEquals(40f, KeyLabelLayout.hintMaxWidthPx(100f), 0.0001f);
    }
}
