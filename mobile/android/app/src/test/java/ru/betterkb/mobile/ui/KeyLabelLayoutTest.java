package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KeyLabelLayoutTest {
    private static final float DENSITY = 2.75f;
    private static final float VIEW_WIDTH = 1080f;

    @Test
    public void baselineOffsetCentersInkBoundsForAllGlyphClasses() {
        float[][] glyphs = {
                {-30f, 0f},   // uppercase / cap height: A, RU А
                {-22f, 0f},   // lowercase x-height: a, RU а
                {-22f, 8f},   // descender: g, p, q, y, RU р, у, д, ц, щ
                {-34f, 0f},   // tall ascender: б, й
                {-30f, 8f},   // tall + descender: д, щ
                {-4f, 0f},    // period/dot punctuation
                {-26f, 6f},   // symbol @ ~ %
                {-14f, 14f},  // tall symbol / digit fallback
        };
        float centerY = 50f;
        for (float[] bounds : glyphs) {
            float offset = KeyLabelLayout.centeredBaselineOffset(bounds[0], bounds[1]);
            float baseline = centerY + offset;
            float inkCenter = baseline + (bounds[0] + bounds[1]) / 2f;
            assertEquals("ink center for bounds " + bounds[0] + "," + bounds[1],
                    centerY, inkCenter, 0.0001f);
        }
        float capBaseline = 50f + KeyLabelLayout.centeredBaselineOffset(-30f, 0f);
        float descenderBaseline = 50f + KeyLabelLayout.centeredBaselineOffset(-22f, 8f);
        assertTrue("descender baseline shifts up relative to cap",
                descenderBaseline < capBaseline);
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
