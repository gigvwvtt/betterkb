package ru.betterkb.mobile.panels;

/** Pure geometry and label fit rules for the hold-and-slide quick action cards. */
public final class QuickActionsLayout {
    public static final float CARD_MARGIN_DP = 6f;
    public static final float CARD_GAP_DP = 4f;
    public static final float CARD_HEIGHT_DP = 56f;
    public static final float ICON_SIZE_DP = 22f;
    public static final float LABEL_SIZE_DP = 9.5f;
    public static final float LABEL_LINE_DP = 11.5f;
    public static final float CONTENT_GAP_DP = 2f;
    public static final float MIN_VERTICAL_PADDING_DP = 4f;
    public static final float LABEL_PADDING_DP = 4f;

    private QuickActionsLayout() {}

    public static float cardWidth(float contentWidth, float density, int count) {
        if (count <= 0) return 0f;
        float margin = CARD_MARGIN_DP * density;
        float gap = CARD_GAP_DP * density;
        float total = contentWidth - margin * 2f;
        return Math.max(0f, (total - gap * (count - 1)) / count);
    }

    public static float cardLeft(int index, float contentWidth, float density, int count) {
        float margin = CARD_MARGIN_DP * density;
        float gap = CARD_GAP_DP * density;
        return margin + index * (cardWidth(contentWidth, density, count) + gap);
    }

    private static float contentHeight(float density) {
        return (ICON_SIZE_DP + CONTENT_GAP_DP + LABEL_LINE_DP) * density;
    }

    private static float verticalPadding(float height, float density) {
        return Math.max(MIN_VERTICAL_PADDING_DP * density,
                (height - contentHeight(density)) / 2f);
    }

    public static float iconCenterY(float top, float height, float density) {
        return top + verticalPadding(height, density) + ICON_SIZE_DP * density / 2f;
    }

    public static float labelCenterY(float top, float height, float density) {
        float padding = verticalPadding(height, density);
        return top + padding
                + (ICON_SIZE_DP + CONTENT_GAP_DP + LABEL_LINE_DP / 2f) * density;
    }

    public static float iconSizePx(float density) {
        return ICON_SIZE_DP * density;
    }

    public static float labelSizePx(float density) {
        return LABEL_SIZE_DP * density;
    }

    public static float labelLinePx(float density) {
        return LABEL_LINE_DP * density;
    }

    public static float labelMaxWidth(float cardWidthPx, float density) {
        return Math.max(0f, cardWidthPx - 2f * LABEL_PADDING_DP * density);
    }
}
