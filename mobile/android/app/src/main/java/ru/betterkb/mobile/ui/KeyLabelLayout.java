package ru.betterkb.mobile.ui;

/**
 * Pure-Java geometry for optical key label centering and safe secondary hint
 * placement. Android code measures glyph bounds with Paint and feeds them here.
 */
public final class KeyLabelLayout {
    public static final float HINT_MAX_HEIGHT_FRACTION = 0.34f;
    public static final float HINT_MAX_SIZE_WIDTH_FRACTION = 0.34f;
    public static final float HINT_MAX_BOX_WIDTH_FRACTION = 0.40f;
    public static final float HINT_MIN_SIZE_DP = 6f;
    public static final float HINT_PADDING_DP = 4f;
    public static final float HINT_GAP_DP = 2f;

    private KeyLabelLayout() {}

    /** Baseline shift that centers glyph ink bounds vertically at the rect center. */
    public static float centeredBaselineOffset(float glyphTop, float glyphBottom) {
        return -(glyphTop + glyphBottom) / 2f;
    }

    /** Text origin shift that centers glyph ink bounds horizontally at the rect center. */
    public static float centeredOriginOffset(float glyphLeft, float glyphRight) {
        return -(glyphLeft + glyphRight) / 2f;
    }

    /** Bounds hint text relative to the key rect and skips tiny keys entirely. */
    public static float fitHintSizePx(float requestedPx, float keyWidthPx,
                                      float keyHeightPx, float density) {
        if (requestedPx <= 0f || keyWidthPx <= 0f || keyHeightPx <= 0f || density <= 0f) {
            return 0f;
        }
        float max = Math.min(requestedPx, Math.min(
                keyHeightPx * HINT_MAX_HEIGHT_FRACTION,
                keyWidthPx * HINT_MAX_SIZE_WIDTH_FRACTION));
        return max < HINT_MIN_SIZE_DP * density ? 0f : max;
    }

    public static float hintMaxWidthPx(float keyWidthPx) {
        if (keyWidthPx <= 0f) return 0f;
        return keyWidthPx * HINT_MAX_BOX_WIDTH_FRACTION;
    }

    public static boolean insideRect(float left, float top, float right, float bottom,
                                     float rectLeft, float rectTop, float rectRight,
                                     float rectBottom) {
        return left >= rectLeft && top >= rectTop
                && right <= rectRight && bottom <= rectBottom;
    }

    public static boolean overlaps(float l1, float t1, float r1, float b1,
                                   float l2, float t2, float r2, float b2, float gap) {
        float g = Math.max(0f, gap);
        return l1 < r2 + g && r1 > l2 - g && t1 < b2 + g && b1 > t2 - g;
    }

    /** True when the hint ink box stays inside the padded key and clear of the main label ink. */
    public static boolean hintFits(float keyLeft, float keyTop, float keyRight,
                                   float keyBottom, float mainLeft, float mainTop,
                                   float mainRight, float mainBottom, float hintLeft,
                                   float hintTop, float hintRight, float hintBottom,
                                   float padding, float gap) {
        if (!insideRect(hintLeft, hintTop, hintRight, hintBottom,
                keyLeft + padding, keyTop + padding,
                keyRight - padding, keyBottom - padding)) {
            return false;
        }
        return !overlaps(mainLeft, mainTop, mainRight, mainBottom,
                hintLeft, hintTop, hintRight, hintBottom, gap);
    }
}
