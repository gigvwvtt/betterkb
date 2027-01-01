package ru.betterkb.mobile.settings.dictionary;

import android.content.Context;
import android.view.MotionEvent;
import android.widget.FrameLayout;

/** Horizontal swipe container that drives dictionary tab transitions. */
final class DictSwipeLayout extends FrameLayout {
    interface Listener {
        void onDragStart();

        void onDrag(float dx);

        void onDragEnd(float dx);

        void onDragCancel();
    }

    private final Listener listener;
    private final float touchSlop;
    private float downX;
    private float downY;
    private boolean tracking;
    private int pointerId = -1;
    private boolean dragging;

    DictSwipeLayout(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        this.touchSlop = 8f * context.getResources().getDisplayMetrics().density;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
            tracking = true;
            pointerId = e.getPointerId(0);
            return false;
        }
        if (action == MotionEvent.ACTION_MOVE && tracking) {
            int idx = e.findPointerIndex(pointerId);
            if (idx < 0) return false;
            float dx = e.getX(idx) - downX;
            float dy = e.getY(idx) - downY;
            if (Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                tracking = false;
                dragging = true;
                listener.onDragStart();
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                listener.onDrag(dx);
                return true;
            }
            if (Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx) * 1.2f) tracking = false;
            return false;
        }
        if (action == MotionEvent.ACTION_CANCEL) tracking = false;
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!dragging) return false;
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_MOVE) {
            int idx = e.findPointerIndex(pointerId);
            if (idx >= 0) listener.onDrag(e.getX(idx) - downX);
            return true;
        }
        if (action == MotionEvent.ACTION_UP) {
            int idx = e.findPointerIndex(pointerId);
            float dx = idx >= 0 ? e.getX(idx) - downX : e.getX() - downX;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            dragging = false;
            listener.onDragEnd(dx);
            return true;
        }
        if (action == MotionEvent.ACTION_CANCEL) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            dragging = false;
            listener.onDragCancel();
            return true;
        }
        return true;
    }
}
