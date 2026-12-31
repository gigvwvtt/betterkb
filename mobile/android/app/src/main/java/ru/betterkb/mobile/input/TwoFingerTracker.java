package ru.betterkb.mobile.input;

/** Tracks two-finger centroid movement and classifies the finished gesture. */
public final class TwoFingerTracker {
    private boolean active = false;
    private boolean evaluated = false;
    private float startX;
    private float startY;
    private float lastX;
    private float lastY;
    private long startTime;
    private float lastDx;
    private float lastDy;
    private long lastDuration;

    public boolean isActive() {
        return active;
    }

    public boolean isEvaluated() {
        return evaluated;
    }

    public void markEvaluated() {
        evaluated = true;
    }

    public void start(float x, float y, long time) {
        active = true;
        evaluated = false;
        startX = x;
        startY = y;
        lastX = x;
        lastY = y;
        startTime = time;
    }

    public void update(float x, float y) {
        lastX = x;
        lastY = y;
    }

    public float dx() {
        return lastDx;
    }

    public float dy() {
        return lastDy;
    }

    public long durationMs() {
        return lastDuration;
    }

    public TwoFingerGesture.Action finish(long eventTime, float tapSlop, float flickDistance) {
        lastDx = lastX - startX;
        lastDy = lastY - startY;
        lastDuration = Math.max(0L, eventTime - startTime);
        return TwoFingerGesture.classify(lastDx, lastDy, lastDuration, tapSlop, flickDistance);
    }

    public void reset() {
        active = false;
        evaluated = false;
    }
}
