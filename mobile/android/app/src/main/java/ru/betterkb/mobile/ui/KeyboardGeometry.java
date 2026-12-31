package ru.betterkb.mobile.ui;

/**
 * Pure coordinate transform between view pixels and layout units.
 *
 * Horizontal coordinates span the active layout's declared width (Russian is
 * 1200 units, English is 1000). Vertical row heights always use the canonical
 * 1000-unit width so keyboard height and size presets do not depend on how many
 * letters a language packs into a row.
 */
public final class KeyboardGeometry {
    public static final float BASE_WIDTH = 1000f;
    public static final float ONE_HANDED_WIDTH_FRACTION = 0.78f;

    private KeyboardGeometry() {}

    /** Visible keyboard width after optional one-handed docking at 78% of the view. */
    public static float contentWidth(float viewWidth, boolean docked) {
        return docked ? viewWidth * ONE_HANDED_WIDTH_FRACTION : viewWidth;
    }

    /** Horizontal offset of the visible keyboard inside the view for right docking. */
    public static float contentLeft(float viewWidth, boolean docked, boolean dockRight) {
        if (!docked || !dockRight) return 0f;
        return viewWidth - contentWidth(viewWidth, true);
    }

    public static float xScale(float viewWidth, float layoutWidth) {
        float width = layoutWidth > 0f ? layoutWidth : BASE_WIDTH;
        return viewWidth / width;
    }

    public static float yScale(float viewWidth, float sizeFactor) {
        return viewWidth / BASE_WIDTH * sizeFactor;
    }

    public static float keyboardHeight(float stripHeight, float layoutHeight, float viewWidth,
                                float sizeFactor, float bottomInset) {
        return stripHeight + (layoutHeight - 4f) * yScale(viewWidth, sizeFactor) + bottomInset;
    }

    public static float toLayoutX(float px, float viewWidth, float layoutWidth) {
        return px / xScale(viewWidth, layoutWidth);
    }

    public static float toLayoutY(float py, float stripHeight, float viewWidth, float sizeFactor) {
        return (py - stripHeight) / yScale(viewWidth, sizeFactor);
    }
}
