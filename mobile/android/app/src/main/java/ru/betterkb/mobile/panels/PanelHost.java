package ru.betterkb.mobile.panels;

import android.content.Context;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.ui.KeyboardCanvas;

/** Host services the in-place panels use to draw, route input and change state. */
public interface PanelHost {
    Context context();
    Engine engine();
    KeyboardCanvas canvas();
    PanelMode panelMode();
    float stripHeight();
    float bottomRowTop();
    int touchSlop();
    void requestLayout();
    void invalidate();
    void feedback();
    void hapticGestureTick();
    void hapticCursorTick();
    boolean touchExplorationEnabled();
    void announce(String text);
    void afterChange();
    void rememberClip(String value);
    void showFeedback(String text);
    void setPanelMode(PanelMode mode);
    boolean setTheme(String keyOrName);
}
