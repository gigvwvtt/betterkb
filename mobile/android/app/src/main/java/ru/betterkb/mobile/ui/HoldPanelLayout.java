package ru.betterkb.mobile.ui;

import ru.betterkb.mobile.engine.Engine;

/**
 * Pure geometry for the long-press accent/punctuation panel. The grid is
 * centered over the pressed key, clamped to the content area, and flipped
 * below the key when there is not enough room above.
 */
public final class HoldPanelLayout {
    private static final int MAX_COLS = 4;
    private static final float CELL_WIDTH_DP = 40f;
    private static final float CELL_HEIGHT_DP = 44f;
    private static final float MIN_CELL_WIDTH_DP = 28f;
    private static final float MIN_CELL_HEIGHT_DP = 24f;
    private static final float EDGE_MARGIN_DP = 4f;
    private static final float VERTICAL_MARGIN_DP = 2f;
    private static final float KEY_GAP_DP = 4f;

    public int cols = 1;
    public float left;
    public float top;
    public float right;
    public float bottom;

    public void compute(Engine.Key key, int optionCount, float density,
                        float contentWidth, float viewHeight, float stripHeight,
                        float xScale, float yScale) {
        if (key == null || optionCount <= 0) {
            cols = 1;
            left = top = right = bottom = 0f;
            return;
        }
        cols = Math.min(MAX_COLS, optionCount);
        int rows = (optionCount + cols - 1) / cols;
        float cellW = CELL_WIDTH_DP * density;
        float cellH = CELL_HEIGHT_DP * density;
        float maxCellH = (viewHeight - 8f * density) / rows;
        if (maxCellH > MIN_CELL_HEIGHT_DP * density && cellH > maxCellH) cellH = maxCellH;
        float maxCellW = (contentWidth - 8f * density) / cols;
        if (maxCellW > MIN_CELL_WIDTH_DP * density && cellW > maxCellW) cellW = maxCellW;
        float popW = cols * cellW;
        float popH = rows * cellH;
        float cx = key.x * xScale;
        float kh = key.h * yScale;
        float keyTop = stripHeight + key.y * yScale - kh / 2f;
        float keyBottom = stripHeight + key.y * yScale + kh / 2f;
        float computedTop = keyTop - popH - KEY_GAP_DP * density;
        if (computedTop < VERTICAL_MARGIN_DP * density) {
            computedTop = keyBottom + KEY_GAP_DP * density;
        }
        if (computedTop + popH > viewHeight - VERTICAL_MARGIN_DP * density) {
            computedTop = Math.max(VERTICAL_MARGIN_DP * density,
                    viewHeight - popH - VERTICAL_MARGIN_DP * density);
        }
        float computedLeft = Math.max(EDGE_MARGIN_DP * density,
                Math.min(contentWidth - popW - EDGE_MARGIN_DP * density,
                        cx - popW / 2f));
        if (computedLeft < EDGE_MARGIN_DP * density) computedLeft = EDGE_MARGIN_DP * density;
        left = computedLeft;
        top = computedTop;
        right = computedLeft + popW;
        bottom = computedTop + popH;
    }

    public int hit(float x, float y, int optionCount) {
        int n = optionCount;
        if (n <= 0) return -1;
        int gridCols = Math.max(1, Math.min(cols, n));
        int rows = (n + gridCols - 1) / gridCols;
        float width = right - left;
        float height = bottom - top;
        if (width <= 0f || height <= 0f) return -1;
        float cellW = width / gridCols;
        float cellH = height / rows;
        if (x < left || y < top) return -1;
        int col = (int) ((x - left) / cellW);
        int row = (int) ((y - top) / cellH);
        if (col < 0 || col >= gridCols || row < 0 || row >= rows) return -1;
        int index = row * gridCols + col;
        return index < n ? index : -1;
    }
}
