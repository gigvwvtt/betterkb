package ru.betterkb.mobile.input;

/** Pure classification of Fleksy two-finger gestures from per-finger movement and timing. */
public final class TwoFingerGesture {
    public enum Action { NONE, TAP, SHIFT, CAPS_LOCK, HIDE, LEFT, RIGHT }

    public static final long TAP_MAX_MILLIS = 300L;
    public static final long CAPS_HOLD_MILLIS = 450L;
    public static final long FLICK_MAX_MILLIS = 600L;
    public static final float FLICK_RATIO = 1.2f;

    /**
     * A deliberate two-finger gesture lands and lifts both fingers nearly
     * together. Fast single-finger typing that briefly overlaps a second thumb
     * typically has a larger land or release skew.
     */
    public static final long MAX_LAND_SKEW_MILLIS = 80L;
    public static final long MAX_RELEASE_SKEW_MILLIS = 80L;

    /**
     * Minimum time both fingers stay down together for a two-finger tap.
     * This rejects short contacts where the next typing thumb lands before the
     * previous key is released.
     */
    public static final long MIN_TAP_HOLD_MILLIS = 60L;

    private TwoFingerGesture() {
    }

    public static Action classify(float dx, float dy, long durationMs,
                                  float tapSlop, float flickDistance) {
        float radius = (float) Math.hypot(dx, dy);
        return classifyDetailed(dx, dy, dx, dy, radius, radius,
                durationMs, 0L, 0L, durationMs, false, tapSlop, flickDistance);
    }

    public static Action classifyDetailed(float dx0, float dy0, float dx1, float dy1,
                                          float maxMove0, float maxMove1,
                                          long durationMs, long landSkewMs,
                                          long releaseSkewMs, long simultaneousHoldMs,
                                          boolean extraPointers,
                                          float tapSlop, float flickDistance) {
        if (durationMs < 0L || extraPointers) return Action.NONE;
        if (landSkewMs > MAX_LAND_SKEW_MILLIS
                || releaseSkewMs > MAX_RELEASE_SKEW_MILLIS) {
            return Action.NONE;
        }
        float cdx = (dx0 + dx1) * 0.5f;
        float cdy = (dy0 + dy1) * 0.5f;
        float adx = Math.abs(cdx);
        float ady = Math.abs(cdy);
        if (fingersMoveTogether(dx0, dy0, dx1, dy1, cdx, cdy)) {
            if (ady > flickDistance && ady > adx * FLICK_RATIO) {
                if (cdy < 0f) {
                    return durationMs >= CAPS_HOLD_MILLIS ? Action.CAPS_LOCK : Action.SHIFT;
                }
                return durationMs <= FLICK_MAX_MILLIS ? Action.HIDE : Action.NONE;
            }
            if (adx > flickDistance && adx > ady * FLICK_RATIO) {
                return cdx > 0f ? Action.RIGHT : Action.LEFT;
            }
        }
        if (durationMs <= TAP_MAX_MILLIS
                && simultaneousHoldMs >= MIN_TAP_HOLD_MILLIS
                && Math.hypot(cdx, cdy) <= tapSlop
                && maxMove0 <= tapSlop
                && maxMove1 <= tapSlop) {
            return Action.TAP;
        }
        return Action.NONE;
    }

    private static boolean fingersMoveTogether(float dx0, float dy0,
                                               float dx1, float dy1,
                                               float cdx, float cdy) {
        float length = (float) Math.hypot(cdx, cdy);
        if (length <= 0f) return false;
        float p0 = (dx0 * cdx + dy0 * cdy) / length;
        float p1 = (dx1 * cdx + dy1 * cdy) / length;
        float minProjection = length * 0.5f;
        return p0 >= minProjection && p1 >= minProjection;
    }

    public static String symbolsTarget(String currentMode) {
        return "symbols".equals(currentMode) ? "letters" : "symbols";
    }

    public static float tapSlop(int touchSlop, float density) {
        return Math.max(touchSlop, 12f * density);
    }

    public static float flickDistance(int touchSlop, float density) {
        return Math.max(touchSlop * 2f, 24f * density);
    }
}
