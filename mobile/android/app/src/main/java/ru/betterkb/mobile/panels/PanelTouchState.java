package ru.betterkb.mobile.panels;

/** Shared drag/down bookkeeping for emoji ribbon, emoji grid and clipboard touches. */
final class PanelTouchState {
    int kind = 0;
    int index = -1;
    float dragDx = 0f;
    float dragDy = 0f;
    float downX = 0f;
    float downY = 0f;
    float startScroll = 0f;
    boolean moved = false;

    void reset() {
        kind = 0;
        index = -1;
        dragDx = 0f;
        dragDy = 0f;
        downX = 0f;
        downY = 0f;
        startScroll = 0f;
        moved = false;
    }

    void begin(float x, float y, float scroll) {
        reset();
        downX = x;
        downY = y;
        startScroll = scroll;
    }

    void updateDrag(float x, float y, float slop) {
        dragDx = x - downX;
        dragDy = y - downY;
        if (Math.hypot(dragDx, dragDy) > slop) moved = true;
    }
}
