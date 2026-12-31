package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KeyboardGeometryTest {
    private static final float VIEW_W = 1080f;
    private static final float LANDSCAPE_W = 2400f;
    private static final float STRIP = 30f * 2.75f;
    private static final float[] LAYOUT_WIDTHS = {500f, 1000f, 1120f, 1200f};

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

    @Test
    public void everyLayoutWidthFillsPortraitAndLandscapeViews() {
        for (float viewWidth : new float[]{VIEW_W, LANDSCAPE_W}) {
            for (float layoutWidth : LAYOUT_WIDTHS) {
                for (String size : KeyboardSize.KEYS) {
                    float factor = KeyboardSize.factor(size);
                    float scaleX = KeyboardGeometry.xScale(viewWidth, layoutWidth);
                    float scaleY = KeyboardGeometry.yScale(viewWidth, factor);
                    assertEquals("view " + viewWidth + " layout " + layoutWidth,
                            viewWidth, scaleX * layoutWidth, 0.001f);
                    float bottom = STRIP + 476f * scaleY;
                    float height = KeyboardGeometry.keyboardHeight(
                            STRIP, 480f, viewWidth, factor, 0f);
                    assertTrue("bottom row fits for " + size + " at " + viewWidth,
                            bottom <= height + 0.001f);
                    assertEquals("layout width must not change height",
                            STRIP + 476f * (viewWidth / 1000f) * factor,
                            height, 0.001f);
                }
            }
        }
    }

    @Test
    public void numberPadStretchesFullWidthAtAnyViewWidth() {
        float layoutWidth = 500f;
        for (float viewWidth : new float[]{VIEW_W, LANDSCAPE_W}) {
            float scaleX = KeyboardGeometry.xScale(viewWidth, layoutWidth);
            float left = 2f * scaleX;
            float right = 498f * scaleX;
            assertTrue(left >= 0f);
            assertTrue(right <= viewWidth);
            assertTrue("number pad starts near the left edge", left <= viewWidth * 0.01f);
            assertTrue("number pad reaches near the right edge",
                    viewWidth - right <= viewWidth * 0.01f);
            assertTrue("number pad spans the full view", (right - left) / viewWidth > 0.99f);
            float center = 250f * scaleX;
            assertEquals(250f, KeyboardGeometry.toLayoutX(center, viewWidth, layoutWidth), 0.001f);
        }
    }

    @Test
    public void oneHandedDockKeepsKeysInsideDockedWidth() {
        float content = KeyboardGeometry.contentWidth(VIEW_W, true);
        assertEquals(VIEW_W * KeyboardGeometry.ONE_HANDED_WIDTH_FRACTION, content, 0.001f);
        assertEquals(VIEW_W, KeyboardGeometry.contentWidth(VIEW_W, false), 0.001f);
        assertEquals(0f, KeyboardGeometry.contentLeft(VIEW_W, false, true), 0.001f);
        assertEquals(0f, KeyboardGeometry.contentLeft(VIEW_W, true, false), 0.001f);
        assertEquals(VIEW_W - content, KeyboardGeometry.contentLeft(VIEW_W, true, true), 0.001f);
        for (float layoutWidth : LAYOUT_WIDTHS) {
            float scaleX = KeyboardGeometry.xScale(content, layoutWidth);
            assertEquals(content, scaleX * layoutWidth, 0.001f);
            for (boolean rightDock : new boolean[]{false, true}) {
                float offset = KeyboardGeometry.contentLeft(VIEW_W, true, rightDock);
                float leftPx = offset + 0f * scaleX;
                float rightPx = offset + layoutWidth * scaleX;
                assertTrue(leftPx >= 0f);
                assertTrue(rightPx <= VIEW_W + 0.001f);
                assertEquals(0f, KeyboardGeometry.toLayoutX(leftPx - offset, content, layoutWidth), 0.001f);
                assertEquals(layoutWidth,
                        KeyboardGeometry.toLayoutX(rightPx - offset, content, layoutWidth), 0.001f);
            }
        }
    }

    @Test
    public void keyRectInverseMatchesForRepresentativeLayouts() {
        float content = KeyboardGeometry.contentWidth(VIEW_W, true);
        float offset = KeyboardGeometry.contentLeft(VIEW_W, true, true);
        float factor = KeyboardSize.factor("XL");
        float[][] layouts = {
                {1000f, 500f, 420f, 498f, 112f},
                {1200f, 600f, 420f, 598f, 112f},
                {500f, 250f, 300f, 96f, 112f},
        };
        for (float[] l : layouts) {
            float layoutWidth = l[0];
            float keyX = l[1];
            float keyY = l[2];
            float keyW = l[3];
            float keyH = l[4];
            float scaleX = KeyboardGeometry.xScale(content, layoutWidth);
            float scaleY = KeyboardGeometry.yScale(content, factor);
            float cx = offset + keyX * scaleX;
            float cy = STRIP + keyY * scaleY;
            assertEquals(keyX, KeyboardGeometry.toLayoutX(cx - offset, content, layoutWidth), 0.001f);
            assertEquals(keyY, KeyboardGeometry.toLayoutY(cy, STRIP, content, factor), 0.001f);
            float left = offset + (keyX - keyW / 2f) * scaleX;
            float right = offset + (keyX + keyW / 2f) * scaleX;
            assertTrue(left >= offset - 0.001f);
            assertTrue(right <= offset + content + 0.001f);
        }
    }
}
