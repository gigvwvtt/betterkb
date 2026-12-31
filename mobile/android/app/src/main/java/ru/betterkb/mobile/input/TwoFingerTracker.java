package ru.betterkb.mobile.input;

/** Tracks both fingers of a two-finger gesture, their movement and timing. */
public final class TwoFingerTracker {
    private boolean active = false;
    private boolean evaluated = false;
    private boolean detailed = false;

    private float startX;
    private float startY;
    private float lastX;
    private float lastY;
    private long startTime;
    private float lastDx;
    private float lastDy;
    private long lastDuration;

    private boolean hasPrimary = false;
    private int primaryId = -1;
    private float primaryX;
    private float primaryY;
    private long primaryTime;

    private int pointerId0;
    private int pointerId1;
    private float start0X;
    private float start0Y;
    private float start1X;
    private float start1Y;
    private float last0X;
    private float last0Y;
    private float last1X;
    private float last1Y;
    private float maxMove0;
    private float maxMove1;
    private long down0;
    private long down1;
    private long up0;
    private long up1;
    private long secondDownTime;
    private boolean extraPointers;

    public boolean isActive() {
        return active;
    }

    public boolean isEvaluated() {
        return evaluated;
    }

    public void markEvaluated() {
        evaluated = true;
    }

    /** Legacy centroid-only entry point. */
    public void start(float x, float y, long time) {
        active = true;
        evaluated = false;
        detailed = false;
        startX = x;
        startY = y;
        lastX = x;
        lastY = y;
        startTime = time;
    }

    /** Legacy centroid-only movement update. */
    public void update(float x, float y) {
        lastX = x;
        lastY = y;
    }

    /** Remember the first finger on ACTION_DOWN until a second finger lands. */
    public void primaryDown(int id, float x, float y, long time) {
        hasPrimary = true;
        primaryId = id;
        primaryX = x;
        primaryY = y;
        primaryTime = time;
    }

    /** Begin tracking both fingers on ACTION_POINTER_DOWN. */
    public void startTwoFinger(int secondId, float secondX, float secondY, long secondTime) {
        if (!hasPrimary) {
            start(secondX, secondY, secondTime);
            return;
        }
        active = true;
        evaluated = false;
        detailed = true;
        extraPointers = false;

        pointerId0 = primaryId;
        pointerId1 = secondId;
        start0X = primaryX;
        start0Y = primaryY;
        start1X = secondX;
        start1Y = secondY;
        last0X = start0X;
        last0Y = start0Y;
        last1X = start1X;
        last1Y = start1Y;
        maxMove0 = 0f;
        maxMove1 = 0f;
        down0 = primaryTime;
        down1 = secondTime;
        up0 = -1L;
        up1 = -1L;
        secondDownTime = secondTime;
    }

    public void updatePointer(int id, float x, float y) {
        if (!detailed) return;
        if (id == pointerId0 && up0 < 0L) {
            updateFinger0(x, y);
        } else if (id == pointerId1 && up1 < 0L) {
            updateFinger1(x, y);
        }
    }

    private void updateFinger0(float x, float y) {
        last0X = x;
        last0Y = y;
        maxMove0 = Math.max(maxMove0, (float) Math.hypot(x - start0X, y - start0Y));
    }

    private void updateFinger1(float x, float y) {
        last1X = x;
        last1Y = y;
        maxMove1 = Math.max(maxMove1, (float) Math.hypot(x - start1X, y - start1Y));
    }

    public void pointerUp(int id, float x, float y, long time) {
        if (!detailed) return;
        if (id == pointerId0 && up0 < 0L) {
            updateFinger0(x, y);
            up0 = time;
        } else if (id == pointerId1 && up1 < 0L) {
            updateFinger1(x, y);
            up1 = time;
        }
    }

    public void markExtraPointer() {
        extraPointers = true;
    }

    public boolean isTapLike(float slop) {
        return detailed && !extraPointers && maxMove0 <= slop && maxMove1 <= slop;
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
        if (detailed) {
            long time0 = up0 >= 0L ? up0 : eventTime;
            long time1 = up1 >= 0L ? up1 : eventTime;
            float dx0 = last0X - start0X;
            float dy0 = last0Y - start0Y;
            float dx1 = last1X - start1X;
            float dy1 = last1Y - start1Y;
            lastDx = (dx0 + dx1) * 0.5f;
            lastDy = (dy0 + dy1) * 0.5f;
            long endTime = Math.max(time0, time1);
            lastDuration = Math.max(0L, endTime - secondDownTime);
            long landSkew = Math.abs(down1 - down0);
            long releaseSkew = Math.abs(time1 - time0);
            long simultaneousHold = Math.min(time0, time1) - Math.max(down0, down1);
            return TwoFingerGesture.classifyDetailed(
                    dx0, dy0, dx1, dy1, maxMove0, maxMove1,
                    lastDuration, landSkew, releaseSkew, simultaneousHold,
                    extraPointers, tapSlop, flickDistance);
        }
        lastDx = lastX - startX;
        lastDy = lastY - startY;
        lastDuration = Math.max(0L, eventTime - startTime);
        return TwoFingerGesture.classify(lastDx, lastDy, lastDuration, tapSlop, flickDistance);
    }

    public void reset() {
        active = false;
        evaluated = false;
        detailed = false;
        hasPrimary = false;
        primaryId = -1;
        extraPointers = false;
        up0 = -1L;
        up1 = -1L;
    }
}
