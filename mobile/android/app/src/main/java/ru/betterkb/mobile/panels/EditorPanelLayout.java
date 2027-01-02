package ru.betterkb.mobile.panels;

/** Pure inline editor panel action catalog, geometry and hit testing. */
public final class EditorPanelLayout {
    public static final String[] ACTIONS = {
            "undo", "redo",
            "cut", "copy", "paste", "selectall",
            "left", "right", "wordleft", "wordright", "home", "end"
    };
    public static final int ACTION_COUNT = 12;
    public static final String[] GROUPS = {"history", "clipboard", "cursor"};
    public static final int[] GROUP_START = {0, 2, 6};
    public static final int[] GROUP_COUNT = {2, 4, 6};
    public static final int GROUP_COUNT_TOTAL = 3;
    public static final int COLUMN_UNITS = 12;

    private static final float MARGIN_DP = 6f;
    private static final float HEADER_MIN_DP = 16f;
    private static final float HEADER_MAX_DP = 28f;
    private static final float HEADER_RATIO = 0.20f;
    private static final float GAP_DP = 2.5f;
    private static final float BUTTON_GAP_DP = 3f;
    private static final float LABEL_COLUMN_MAX_DP = 52f;
    private static final float LABEL_COLUMN_FRACTION = 0.18f;

    private final float[] actionRects = new float[ACTION_COUNT * 4];
    private final float[] closeRect = new float[4];
    private final float[] rowTops = new float[GROUP_COUNT_TOTAL];
    private final float[] rowBottoms = new float[GROUP_COUNT_TOTAL];
    private float width;
    private float top;
    private float bottom;
    private float density;
    private float margin;
    private float headerTop;
    private float headerBottom;
    private float labelLeft;
    private float labelColumnWidth;
    private float buttonLeft;
    private float buttonRight;

    public void compute(float width, float top, float bottom, float density, float closeWidth) {
        this.width = width;
        this.top = top;
        this.bottom = bottom;
        this.density = density;
        margin = MARGIN_DP * density;
        float available = Math.max(0f, bottom - top);
        float headerH = Math.min(HEADER_MAX_DP * density,
                Math.max(HEADER_MIN_DP * density, available * HEADER_RATIO));
        if (headerH > available) headerH = available;
        headerTop = top;
        headerBottom = top + headerH;
        float closeH = Math.max(0f, Math.min(headerH, headerH * 0.8f));
        closeRect[0] = width - margin - Math.max(0f, closeWidth);
        closeRect[1] = headerTop + (headerH - closeH) / 2f;
        closeRect[2] = width - margin;
        closeRect[3] = closeRect[1] + closeH;

        labelColumnWidth = Math.min(LABEL_COLUMN_MAX_DP * density,
                width * LABEL_COLUMN_FRACTION);
        labelLeft = margin;
        buttonLeft = margin + labelColumnWidth;
        buttonRight = Math.max(buttonLeft, width - margin);
        float rowsTop = Math.min(bottom, headerBottom + GAP_DP * density);
        float rowGap = GAP_DP * density;
        float rowH = Math.max(0f, (bottom - rowsTop - rowGap * (GROUP_COUNT_TOTAL - 1))
                / GROUP_COUNT_TOTAL);
        float buttonGap = BUTTON_GAP_DP * density;
        for (int g = 0; g < GROUP_COUNT_TOTAL; g++) {
            rowTops[g] = rowsTop + g * (rowH + rowGap);
            rowBottoms[g] = rowTops[g] + rowH;
            int start = GROUP_START[g];
            int count = GROUP_COUNT[g];
            float usable = Math.max(0f,
                    (buttonRight - buttonLeft) - buttonGap * (count - 1));
            float unit = usable / COLUMN_UNITS;
            int span = COLUMN_UNITS / count;
            float x = buttonLeft;
            for (int i = 0; i < count; i++) {
                int index = start + i;
                float w = unit * span;
                actionRects[index * 4] = x;
                actionRects[index * 4 + 1] = rowTops[g];
                actionRects[index * 4 + 2] = x + w;
                actionRects[index * 4 + 3] = rowBottoms[g];
                x += w + buttonGap;
            }
        }
    }

    public float width() { return width; }
    public float top() { return top; }
    public float bottom() { return bottom; }
    public float density() { return density; }
    public float headerTop() { return headerTop; }
    public float headerBottom() { return headerBottom; }
    public float headerHeight() { return headerBottom - headerTop; }
    public float labelLeft() { return labelLeft; }
    public float labelColumnWidth() { return labelColumnWidth; }
    public float labelMaxWidth() { return Math.max(0f, labelColumnWidth - 4f * density); }
    public float rowTop(int group) { return rowTops[group]; }
    public float rowBottom(int group) { return rowBottoms[group]; }
    public float rowHeight(int group) { return rowBottoms[group] - rowTops[group]; }
    public float rowCenterY(int group) { return (rowTops[group] + rowBottoms[group]) / 2f; }
    public float closeLeft() { return closeRect[0]; }
    public float closeTop() { return closeRect[1]; }
    public float closeRight() { return closeRect[2]; }
    public float closeBottom() { return closeRect[3]; }
    public float closeCenterX() { return (closeRect[0] + closeRect[2]) / 2f; }
    public float closeCenterY() { return (closeRect[1] + closeRect[3]) / 2f; }
    public float actionLeft(int index) { return actionRects[index * 4]; }
    public float actionTop(int index) { return actionRects[index * 4 + 1]; }
    public float actionRight(int index) { return actionRects[index * 4 + 2]; }
    public float actionBottom(int index) { return actionRects[index * 4 + 3]; }
    public float actionCenterX(int index) {
        return (actionLeft(index) + actionRight(index)) / 2f;
    }
    public float actionCenterY(int index) {
        return (actionTop(index) + actionBottom(index)) / 2f;
    }

    public static int groupForAction(int index) {
        return index < 2 ? 0 : index < 6 ? 1 : 2;
    }

    public boolean closeContains(float x, float y) {
        return x >= closeRect[0] && x <= closeRect[2]
                && y >= closeRect[1] && y <= closeRect[3];
    }

    public int actionAt(float x, float y) {
        for (int i = 0; i < ACTION_COUNT; i++) {
            if (x >= actionLeft(i) && x <= actionRight(i)
                    && y >= actionTop(i) && y <= actionBottom(i)) {
                return i;
            }
        }
        return -1;
    }

    public float iconSize(int group) {
        return Math.max(0f, Math.min(16f * density, rowHeight(group) * 0.44f));
    }

    public float labelSize(int group) {
        return Math.max(0f, Math.min(9f * density, rowHeight(group) * 0.28f));
    }

    public float groupLabelSize(int group) {
        return Math.max(0f, Math.min(8.5f * density, rowHeight(group) * 0.34f));
    }

    public float labelLineHeight(int group) {
        return labelSize(group) * 1.2f;
    }

    private float rowGap(int group) {
        return Math.min(1.5f * density, rowHeight(group) * 0.06f);
    }

    private float contentTop(int group) {
        float content = iconSize(group) + rowGap(group) + labelLineHeight(group);
        float pad = Math.max(0f, (rowHeight(group) - content) / 2f);
        return rowTops[group] + pad;
    }

    public float iconCenterY(int group) {
        return contentTop(group) + iconSize(group) / 2f;
    }

    public float labelCenterY(int group) {
        return contentTop(group) + iconSize(group) + rowGap(group)
                + labelLineHeight(group) / 2f;
    }
}
