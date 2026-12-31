package ru.betterkb.mobile.input;

/** Pure vertical-flick classification shared by keys and the candidate row. */
public final class FlickGesture {
    public static final long MAX_MILLIS = 400L;

    private FlickGesture() {
    }

    public static boolean withinDuration(long durationMs) {
        return durationMs >= 0L && durationMs <= MAX_MILLIS;
    }

    public static boolean vertical(float dx, float dy, float minDistance, float ratio) {
        float ay = Math.abs(dy);
        return ay > minDistance && ay > Math.abs(dx) * ratio;
    }

    public static int delta(float dy) {
        return dy > 0f ? 1 : -1;
    }

    public static float threshold(float touchSlop, float density, float keyHeightPx,
                                  float minDp, float maxKeyFraction) {
        float base = Math.max(touchSlop, minDp * density);
        if (keyHeightPx > 0f && maxKeyFraction > 0f) {
            float cap = Math.max(touchSlop, keyHeightPx * maxKeyFraction);
            if (cap < base) base = cap;
        }
        return Math.max(1f, base);
    }
}
