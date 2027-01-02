package ru.betterkb.mobile.ui;

/**
 * Pure state for the candidate strip show/hide transition.
 *
 * The IME window height changes immediately on show and collapses after the
 * bounded fade-out completes. This keeps the strip fade independent of the
 * platform window resize, which cannot be animated per frame here.
 */
public final class StripTransition {
    public static final long DURATION_MS = 140L;
    public static final float SLIDE_DP = 4f;

    private boolean targetVisible;
    private boolean layoutVisible;
    private long startedAtMs;
    private boolean active;

    public boolean setTarget(boolean visible, long nowMs) {
        if (visible == targetVisible && (active || visible == layoutVisible)) return false;
        boolean wasLayoutVisible = layoutVisible;
        targetVisible = visible;
        startedAtMs = nowMs;
        active = true;
        if (visible) layoutVisible = true;
        return !wasLayoutVisible && layoutVisible;
    }

    public boolean update(long nowMs) {
        if (!active) return false;
        if (nowMs - startedAtMs < DURATION_MS) return false;
        active = false;
        if (!targetVisible) {
            layoutVisible = false;
            return true;
        }
        return false;
    }

    public boolean targetVisible() {
        return targetVisible;
    }

    public boolean layoutVisible() {
        return layoutVisible;
    }

    public boolean animating(long nowMs) {
        return active && nowMs - startedAtMs < DURATION_MS;
    }

    public long remainingMs(long nowMs) {
        if (!active) return 0L;
        long elapsed = Math.max(0L, nowMs - startedAtMs);
        return Math.max(0L, DURATION_MS - elapsed);
    }

    public float alpha(long nowMs) {
        if (!layoutVisible) return 0f;
        if (!active) return targetVisible ? 1f : 0f;
        float t = (nowMs - startedAtMs) / (float) DURATION_MS;
        if (t < 0f) t = 0f;
        if (t > 1f) t = 1f;
        return targetVisible ? t : 1f - t;
    }

    public float slideOffsetPx(long nowMs, float density) {
        return (1f - alpha(nowMs)) * -SLIDE_DP * density;
    }

    public void reset() {
        targetVisible = false;
        layoutVisible = false;
        startedAtMs = 0L;
        active = false;
    }
}
