package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KeyboardGeometryTest {
    private static final float VIEW_W = 1080f;
    private static final float STRIP = 30f * 2.75f;

    @Test
    public void verticalScaleAndHeightIgnoreLayoutWidth() {
        float[] layoutWidths = {1000f, 1120f, 1200f};
        for (String size : KeyboardSize.KEYS) {
            float factor = KeyboardSize.factor(size);
            float expectedY = VIEW_W / 1000f * factor;
            float expectedH = STRIP + (480f - 4f) * expectedY;
            for (float layoutWidth : layoutWidths) {
                assertEquals(size + " yScale for width " + layoutWidth,
                        expectedY, KeyboardGeometry.yScale(VIEW_W, factor), 0.0001f);
                assertEquals(size + " height for width " + layoutWidth,
                        expectedH,
                        KeyboardGeometry.keyboardHeight(STRIP, 480f, VIEW_W, factor, 0f),
                        0.0001f);
            }
        }
    }

    @Test
    public void horizontalScaleStillFitsLayoutWidthToView() {
        float ruWidth = 1200f;
        float enWidth = 1000f;
        assertEquals(VIEW_W, KeyboardGeometry.xScale(VIEW_W, ruWidth) * ruWidth, 0.0001f);
        assertEquals(VIEW_W, KeyboardGeometry.xScale(VIEW_W, enWidth) * enWidth, 0.0001f);
        assertTrue(KeyboardGeometry.xScale(VIEW_W, ruWidth)
                < KeyboardGeometry.xScale(VIEW_W, enWidth));
    }

    @Test
    public void sizePresetsIncreaseHeightMonotonically() {
        float prev = 0f;
        for (String size : KeyboardSize.KEYS) {
            float h = KeyboardGeometry.keyboardHeight(
                    STRIP, 480f, VIEW_W, KeyboardSize.factor(size), 0f);
            assertTrue(size + " must be taller than previous preset", h > prev);
            prev = h;
        }
        float m = KeyboardGeometry.keyboardHeight(STRIP, 480f, VIEW_W, KeyboardSize.factor("M"), 0f);
        float xl = KeyboardGeometry.keyboardHeight(STRIP, 480f, VIEW_W, KeyboardSize.factor("XL"), 0f);
        assertEquals(1.353f, (xl - STRIP) / (m - STRIP), 0.01f);
    }

    @Test
    public void hitTestingInvertsDrawingTransformForRuAtXl() {
        float layoutW = 1200f;
        float factor = KeyboardSize.factor("XL");
        float xScale = KeyboardGeometry.xScale(VIEW_W, layoutW);
        float yScale = KeyboardGeometry.yScale(VIEW_W, factor);

        float keyX = 600f;
        float keyY = 420f;
        float keyW = 598f;
        float keyH = 112f;
        float px = keyX * xScale;
        float py = STRIP + keyY * yScale;

        assertEquals(keyX, KeyboardGeometry.toLayoutX(px, VIEW_W, layoutW), 0.0001f);
        assertEquals(keyY, KeyboardGeometry.toLayoutY(py, STRIP, VIEW_W, factor), 0.0001f);

        float left = (keyX - keyW / 2f) * xScale;
        float right = (keyX + keyW / 2f) * xScale;
        float top = STRIP + (keyY - keyH / 2f) * yScale;
        float bottom = STRIP + (keyY + keyH / 2f) * yScale;
        assertTrue(KeyboardGeometry.toLayoutX(left, VIEW_W, layoutW) <= keyX - keyW / 2f + 0.0001f);
        assertTrue(KeyboardGeometry.toLayoutX(right, VIEW_W, layoutW) >= keyX + keyW / 2f - 0.0001f);
        assertTrue(KeyboardGeometry.toLayoutY(top, STRIP, VIEW_W, factor) <= keyY - keyH / 2f + 0.0001f);
        assertTrue(KeyboardGeometry.toLayoutY(bottom, STRIP, VIEW_W, factor) >= keyY + keyH / 2f - 0.0001f);

        float height = KeyboardGeometry.keyboardHeight(STRIP, 480f, VIEW_W, factor, 0f);
        assertTrue("bottom row fits inside measured height", bottom <= height + 0.0001f);
    }
}
