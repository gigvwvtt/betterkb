package ru.betterkb.mobile.ui;

import ru.betterkb.mobile.engine.Engine;

/**
 * Pure tap acceptance and touch-offset rules shared by key and candidate taps.
 */
public final class TapRules {
    public static final float SLOP_DP = 16f;
    public static final float ACTION_KEY_EDGE_FRACTION = 0.08f;

    private TapRules() {}

    public static float tapSlop(int touchSlop, float density) {
        return Math.max(touchSlop, SLOP_DP * density);
    }

    public static boolean withinSlop(float dx, float dy, float slop) {
        return Math.hypot(dx, dy) <= slop;
    }

    /**
     * Decides whether a touch that started on a key should fire its tap.
     * Action keys keep a narrow vertical edge tolerance below the strip.
     */
    public static boolean acceptsTap(Engine.Key startKey, boolean sameEndKey,
                                     float dx, float dy, float slop,
                                     float y, float stripHeight, float contentWidth) {
        if (sameEndKey || withinSlop(dx, dy, slop)) return true;
        if (startKey == null) return false;
        int kind = startKey.kind;
        return (kind == 5 || kind == 6 || kind == 3 || kind == 2)
                && y >= stripHeight
                && Math.abs(dx) < contentWidth * ACTION_KEY_EDGE_FRACTION;
    }

    /** Normalizes a tap point inside a key to the clamped [-1, 1] range. */
    public static float normalizedOffset(float coord, float center, float size) {
        if (size <= 0f) return 0f;
        float value = (coord - center) / size;
        if (value < -1f) return -1f;
        if (value > 1f) return 1f;
        return value;
    }
}
