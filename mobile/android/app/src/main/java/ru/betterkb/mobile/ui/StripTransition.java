package ru.betterkb.mobile.ui;

import ru.betterkb.mobile.settings.StripMotionSettings;

/**
 * Pure state for the candidate strip show/hide transition.
 *
 * The IME window height changes immediately on show and collapses after the
 * bounded fade-out completes. Visibility progress is time-based and eased, so
 * a fast show/hide reversal continues from the currently drawn visibility
 * instead of popping to the opposite end. The platform window resize itself is
 * still immediate; only the in-strip content is interpolated per frame.
 */
public final class StripTransition {
    public static final long DURATION_MS = StripMotionSettings.DEFAULT_DURATION_MS;
    public static final float SLIDE_DP = StripMotionSettings.DEFAULT_SLIDE_DP;
    public static final int EASE_PERCENT = StripMotionSettings.DEFAULT_EASE_PERCENT;
    private static final float MIN_SEGMENT_FRACTION = 0.12f;

    private boolean targetVisible;
    private boolean layoutVisible;
    private boolean active;
    private long segmentStartMs;
    private long segmentDurationMs;
    private float segmentFrom;
    private float segmentTo;

    private long configuredDurationMs = DURATION_MS;
    private int configuredSlideDp = (int) SLIDE_DP;
    private int configuredEasePercent = EASE_PERCENT;

    public boolean setTarget(boolean visible, long nowMs) {
        if (visible == targetVisible && (active || visible == layoutVisible)) return false;
        boolean wasLayoutVisible = layoutVisible;
        float current = visibility(nowMs);
        targetVisible = visible;
        if (visible) layoutVisible = true;
        startSegment(current, visible ? 1f : 0f, nowMs);
        boolean layoutChanged = !wasLayoutVisible && layoutVisible;
        if (!visible && !active && layoutVisible) {
            layoutVisible = false;
            layoutChanged = wasLayoutVisible;
        }
        return layoutChanged;
    }

    /**
     * Applies live motion settings while preserving the current drawn values.
     * An in-flight transition restarts from its current visibility so slider
     * changes cannot cause a jump.
     */
    public void configure(long nowMs, int durationMs, int slideDp, int easePercent) {
        int duration = StripMotionSettings.clampDuration(durationMs);
        int slide = StripMotionSettings.clampSlide(slideDp);
        int ease = StripMotionSettings.clampEase(easePercent);
        if (duration == configuredDurationMs && slide == configuredSlideDp
                && ease == configuredEasePercent) {
            return;
        }
        float current = visibility(nowMs);
        configuredDurationMs = duration;
        configuredSlideDp = slide;
        configuredEasePercent = ease;
        if (active) startSegment(current, targetVisible ? 1f : 0f, nowMs);
    }

    private void startSegment(float from, float to, long nowMs) {
        segmentFrom = from;
        segmentTo = to;
        segmentStartMs = nowMs;
        float distance = Math.abs(to - from);
        if (distance <= 0.0001f) {
            active = false;
            segmentDurationMs = 0L;
            return;
        }
        active = true;
        float fraction = Math.max(MIN_SEGMENT_FRACTION, Math.min(1f, distance));
        segmentDurationMs = Math.max(1L, Math.round(configuredDurationMs * fraction));
    }

    private float visibility(long nowMs) {
        if (!layoutVisible) return 0f;
        if (!active) return targetVisible ? 1f : 0f;
        long elapsed = nowMs - segmentStartMs;
        float raw = StripEasing.progress(elapsed, segmentDurationMs);
        float eased = StripEasing.easeOut(raw, configuredEasePercent);
        return StripEasing.clamp01(segmentFrom + (segmentTo - segmentFrom) * eased);
    }

    public boolean update(long nowMs) {
        if (!active) return false;
        if (nowMs - segmentStartMs < segmentDurationMs) return false;
        active = false;
        segmentFrom = segmentTo;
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
        return active && nowMs - segmentStartMs < segmentDurationMs;
    }

    public long remainingMs(long nowMs) {
        if (!active) return 0L;
        long elapsed = Math.max(0L, nowMs - segmentStartMs);
        return Math.max(0L, segmentDurationMs - elapsed);
    }

    public long durationMs() {
        return configuredDurationMs;
    }

    public int slideDp() {
        return configuredSlideDp;
    }

    public int easePercent() {
        return configuredEasePercent;
    }

    public float alpha(long nowMs) {
        if (!layoutVisible) return 0f;
        return visibility(nowMs);
    }

    public float slideOffsetPx(long nowMs, float density) {
        if (!layoutVisible) return 0f;
        float hidden = 1f - visibility(nowMs);
        return hidden * -configuredSlideDp * Math.max(0f, density);
    }

    public void reset() {
        targetVisible = false;
        layoutVisible = false;
        active = false;
        segmentStartMs = 0L;
        segmentDurationMs = 0L;
        segmentFrom = 0f;
        segmentTo = 0f;
    }
}
