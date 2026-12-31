package ru.betterkb.mobile.ui;

/** Pure thresholds for the left-edge swipe-to-delete-word gesture. */
public final class SideDeleteGesture {
    private SideDeleteGesture() {}

    public static float sideDx(float density, float contentWidth) {
        return Math.max(48f * density, contentWidth * 0.09f);
    }

    public static float sideDy(float density, int touchSlop) {
        return Math.max(32f * density, touchSlop * 2f);
    }

    public static boolean isLeftSwipe(float dx, float dy, float density,
                                      float contentWidth, int touchSlop) {
        return dx < -sideDx(density, contentWidth)
                && Math.abs(dy) < sideDy(density, touchSlop);
    }
}
