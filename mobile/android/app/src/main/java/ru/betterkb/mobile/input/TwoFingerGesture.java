package ru.betterkb.mobile.input;

/** Pure classification of Fleksy two-finger gestures from centroid movement and duration. */
public final class TwoFingerGesture {
    public enum Action { NONE, TAP, SHIFT, CAPS_LOCK, HIDE, LEFT, RIGHT }

    public static final long TAP_MAX_MILLIS = 300L;
    public static final long CAPS_HOLD_MILLIS = 450L;
    public static final long FLICK_MAX_MILLIS = 600L;
    public static final float FLICK_RATIO = 1.2f;

    private TwoFingerGesture() {
    }

    public static Action classify(float dx, float dy, long durationMs,
                                  float tapSlop, float flickDistance) {
        if (durationMs < 0L) return Action.NONE;
        float adx = Math.abs(dx);
        float ady = Math.abs(dy);
        if (ady > flickDistance && ady > adx * FLICK_RATIO) {
            if (dy < 0f) {
                return durationMs >= CAPS_HOLD_MILLIS ? Action.CAPS_LOCK : Action.SHIFT;
            }
            return durationMs <= FLICK_MAX_MILLIS ? Action.HIDE : Action.NONE;
        }
        if (adx > flickDistance && adx > ady * FLICK_RATIO) {
            return dx > 0f ? Action.RIGHT : Action.LEFT;
        }
        if (durationMs <= TAP_MAX_MILLIS && Math.hypot(dx, dy) <= tapSlop) {
            return Action.TAP;
        }
        return Action.NONE;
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
