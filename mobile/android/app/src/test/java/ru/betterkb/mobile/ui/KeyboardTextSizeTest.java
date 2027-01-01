package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KeyboardTextSizeTest {
    private static final float DENSITY = 2f;
    private static final float RECT_HEIGHT = 34f * DENSITY;

    @Test
    public void normalizeMapsAliasesAndRejectsUnknownValues() {
        assertEquals(KeyboardTextSize.ADAPTIVE, KeyboardTextSize.normalize(null));
        assertEquals(KeyboardTextSize.ADAPTIVE, KeyboardTextSize.normalize(""));
        assertEquals(KeyboardTextSize.ADAPTIVE, KeyboardTextSize.normalize("nonsense"));
        assertEquals(KeyboardTextSize.SMALL, KeyboardTextSize.normalize(" Small "));
        assertEquals(KeyboardTextSize.SMALL, KeyboardTextSize.normalize("s"));
        assertEquals(KeyboardTextSize.LARGE, KeyboardTextSize.normalize("Always large"));
        assertEquals(KeyboardTextSize.LARGE, KeyboardTextSize.normalize("big"));
        assertEquals(KeyboardTextSize.XLARGE, KeyboardTextSize.normalize("extra_large"));
        assertEquals(KeyboardTextSize.XLARGE, KeyboardTextSize.normalize("XL"));
        for (String key : KeyboardTextSize.KEYS) {
            assertEquals(key, KeyboardTextSize.normalize(key));
        }
    }

    @Test
    public void adaptiveModeMatchesOriginalKeyboardFormulas() {
        float[] heights = {12f * DENSITY, RECT_HEIGHT, 64f * DENSITY};
        for (float height : heights) {
            assertEquals(Math.min(24f * DENSITY, height * 0.50f),
                    KeyboardTextSize.letterSizePx(KeyboardTextSize.ADAPTIVE, DENSITY, height),
                    0.0001f);
            assertEquals(11f * DENSITY,
                    KeyboardTextSize.hintSizePx(KeyboardTextSize.ADAPTIVE, DENSITY, height),
                    0.0001f);
        }
        assertEquals(22f * DENSITY, KeyboardTextSize.punctuationSizePx(
                KeyboardTextSize.ADAPTIVE, DENSITY, RECT_HEIGHT), 0.0001f);
        assertEquals(13f * DENSITY, KeyboardTextSize.spaceSizePx(
                KeyboardTextSize.ADAPTIVE, DENSITY, RECT_HEIGHT), 0.0001f);
        assertEquals(16f * DENSITY, KeyboardTextSize.actionTextSizePx(
                KeyboardTextSize.ADAPTIVE, DENSITY, RECT_HEIGHT), 0.0001f);
        assertEquals(18f * DENSITY, KeyboardTextSize.defaultSizePx(
                KeyboardTextSize.ADAPTIVE, DENSITY, 100f, RECT_HEIGHT), 0.0001f);
        assertEquals(21f * DENSITY, KeyboardTextSize.defaultSizePx(
                KeyboardTextSize.ADAPTIVE, DENSITY, 40f, RECT_HEIGHT), 0.0001f);
        assertEquals(21f * DENSITY, KeyboardTextSize.accentSizePx(
                KeyboardTextSize.ADAPTIVE, DENSITY, RECT_HEIGHT), 0.0001f);
    }

    @Test
    public void fixedModesScaleEveryLabelCategory() {
        String[] modes = {KeyboardTextSize.SMALL, KeyboardTextSize.LARGE,
                KeyboardTextSize.XLARGE};
        assertOrdered("letter", modes,
                KeyboardTextSize.ADAPTIVE, RECT_HEIGHT,
                (mode, h) -> KeyboardTextSize.letterSizePx(mode, DENSITY, h));
        assertOrdered("punctuation", modes,
                KeyboardTextSize.ADAPTIVE, RECT_HEIGHT,
                (mode, h) -> KeyboardTextSize.punctuationSizePx(mode, DENSITY, h));
        assertOrdered("space", modes,
                KeyboardTextSize.ADAPTIVE, RECT_HEIGHT,
                (mode, h) -> KeyboardTextSize.spaceSizePx(mode, DENSITY, h));
        assertOrdered("action", modes,
                KeyboardTextSize.ADAPTIVE, RECT_HEIGHT,
                (mode, h) -> KeyboardTextSize.actionTextSizePx(mode, DENSITY, h));
        assertOrdered("default wide", modes,
                KeyboardTextSize.ADAPTIVE, RECT_HEIGHT,
                (mode, h) -> KeyboardTextSize.defaultSizePx(mode, DENSITY, 100f, h));
        assertOrdered("default narrow", modes,
                KeyboardTextSize.ADAPTIVE, RECT_HEIGHT,
                (mode, h) -> KeyboardTextSize.defaultSizePx(mode, DENSITY, 40f, h));
        assertOrdered("hint", modes,
                KeyboardTextSize.ADAPTIVE, RECT_HEIGHT,
                (mode, h) -> KeyboardTextSize.hintSizePx(mode, DENSITY, h));
        assertOrdered("accent", modes,
                KeyboardTextSize.ADAPTIVE, RECT_HEIGHT,
                (mode, h) -> KeyboardTextSize.accentSizePx(mode, DENSITY, h));
    }

    private interface SizeFor {
        float at(String mode, float rectHeight);
    }

    private static void assertOrdered(String label, String[] modes, String adaptive,
                                      float rectHeight, SizeFor sizeFor) {
        float adaptiveSize = sizeFor.at(adaptive, rectHeight);
        float small = sizeFor.at(modes[0], rectHeight);
        float large = sizeFor.at(modes[1], rectHeight);
        float xlarge = sizeFor.at(modes[2], rectHeight);
        assertTrue(label + " small < adaptive", small < adaptiveSize);
        assertTrue(label + " adaptive < large", adaptiveSize < large);
        assertTrue(label + " large < xlarge", large < xlarge);
    }

    @Test
    public void fixedModesStayBoundedAcrossKeyboardSizes() {
        float density = 2.75f;
        float viewWidth = 1080f;
        for (String size : KeyboardSize.KEYS) {
            float scaleY = KeyboardGeometry.yScale(viewWidth, KeyboardSize.factor(size));
            float keyHeightPx = 112f * scaleY;
            float insetY = Math.min(5f * density, keyHeightPx * 0.18f);
            float rectHeight = keyHeightPx - 2f * insetY;
            for (String mode : new String[]{KeyboardTextSize.SMALL,
                    KeyboardTextSize.LARGE, KeyboardTextSize.XLARGE}) {
                assertBounded(size + " " + mode + " letter",
                        KeyboardTextSize.letterSizePx(mode, density, rectHeight),
                        rectHeight, KeyboardTextSize.MAX_HEIGHT_FRACTION);
                assertBounded(size + " " + mode + " punctuation",
                        KeyboardTextSize.punctuationSizePx(mode, density, rectHeight),
                        rectHeight, KeyboardTextSize.MAX_HEIGHT_FRACTION);
                assertBounded(size + " " + mode + " space",
                        KeyboardTextSize.spaceSizePx(mode, density, rectHeight),
                        rectHeight, KeyboardTextSize.MAX_HEIGHT_FRACTION);
                assertBounded(size + " " + mode + " action",
                        KeyboardTextSize.actionTextSizePx(mode, density, rectHeight),
                        rectHeight, KeyboardTextSize.MAX_HEIGHT_FRACTION);
                assertBounded(size + " " + mode + " default",
                        KeyboardTextSize.defaultSizePx(mode, density, 80f, rectHeight),
                        rectHeight, KeyboardTextSize.MAX_HEIGHT_FRACTION);
                assertBounded(size + " " + mode + " hint",
                        KeyboardTextSize.hintSizePx(mode, density, rectHeight),
                        rectHeight, KeyboardTextSize.HINT_MAX_HEIGHT_FRACTION);
                assertBounded(size + " " + mode + " accent",
                        KeyboardTextSize.accentSizePx(mode, density, rectHeight),
                        rectHeight, KeyboardTextSize.MAX_HEIGHT_FRACTION);
            }
        }
    }

    private static void assertBounded(String label, float value, float rectHeight,
                                      float maxFraction) {
        assertTrue(label + " positive", value > 0f);
        assertTrue(label + " within height", value <= rectHeight * maxFraction + 0.0001f);
    }

    @Test
    public void fixedLargeDoesNotShrinkWithHeightUntilClamped() {
        float tall = 60f * DENSITY;
        float taller = 80f * DENSITY;
        assertEquals(24f * DENSITY * KeyboardTextSize.LARGE_FACTOR,
                KeyboardTextSize.letterSizePx(KeyboardTextSize.LARGE, DENSITY, tall),
                0.0001f);
        assertEquals(KeyboardTextSize.letterSizePx(KeyboardTextSize.LARGE, DENSITY, tall),
                KeyboardTextSize.letterSizePx(KeyboardTextSize.LARGE, DENSITY, taller),
                0.0001f);
        float tiny = 10f * DENSITY;
        float clamped = KeyboardTextSize.letterSizePx(
                KeyboardTextSize.LARGE, DENSITY, tiny);
        assertTrue(clamped <= tiny * KeyboardTextSize.MAX_HEIGHT_FRACTION + 0.0001f);
        assertTrue(clamped < 24f * DENSITY * KeyboardTextSize.LARGE_FACTOR);
    }

    @Test
    public void widthAndHeightClampsAreSafe() {
        assertEquals(30f, KeyboardTextSize.clampWidth(30f, 40f, 100f), 0.0001f);
        float fitted = KeyboardTextSize.clampWidth(30f, 200f, 50f);
        assertEquals(7.5f, fitted, 0.0001f);
        assertEquals(50f, 200f * fitted / 30f, 0.0001f);
        assertEquals(0f, KeyboardTextSize.clampWidth(0f, 10f, 5f), 0.0001f);
        assertEquals(12f, KeyboardTextSize.clampWidth(12f, 0f, 5f), 0.0001f);
        assertEquals(12f, KeyboardTextSize.clampWidth(12f, 4f, 0f), 0.0001f);

        assertEquals(5f, KeyboardTextSize.clampHeight(20f, 10f, 0.5f), 0.0001f);
        assertEquals(20f, KeyboardTextSize.clampHeight(20f, 100f, 0.5f), 0.0001f);
        assertEquals(0f, KeyboardTextSize.clampHeight(0f, 10f, 0.5f), 0.0001f);
        assertEquals(0f, KeyboardTextSize.clampHeight(10f, 0f, 0.5f), 0.0001f);
    }
}
