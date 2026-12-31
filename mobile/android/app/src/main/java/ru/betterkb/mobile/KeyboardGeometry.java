package ru.betterkb.mobile;

/**
 * Pure coordinate transform between view pixels and layout units.
 *
 * Horizontal coordinates span the active layout's declared width (Russian is
 * 1200 units, English is 1000). Vertical row heights always use the canonical
 * 1000-unit width so keyboard height and size presets do not depend on how many
 * letters a language packs into a row.
 */
final class KeyboardGeometry {
    static final float BASE_WIDTH = 1000f;

    private KeyboardGeometry() {}

    static float xScale(float viewWidth, float layoutWidth) {
        float width = layoutWidth > 0f ? layoutWidth : BASE_WIDTH;
        return viewWidth / width;
    }

    static float yScale(float viewWidth, float sizeFactor) {
        return viewWidth / BASE_WIDTH * sizeFactor;
    }

    static float keyboardHeight(float stripHeight, float layoutHeight, float viewWidth,
                                float sizeFactor, float bottomInset) {
        return stripHeight + (layoutHeight - 4f) * yScale(viewWidth, sizeFactor) + bottomInset;
    }

    static float toLayoutX(float px, float viewWidth, float layoutWidth) {
        return px / xScale(viewWidth, layoutWidth);
    }

    static float toLayoutY(float py, float stripHeight, float viewWidth, float sizeFactor) {
        return (py - stripHeight) / yScale(viewWidth, sizeFactor);
    }
}
