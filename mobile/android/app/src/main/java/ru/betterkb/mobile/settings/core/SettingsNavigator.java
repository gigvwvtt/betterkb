package ru.betterkb.mobile.settings.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pure back-stack, transition direction, anchor and scroll memory for settings. */
public final class SettingsNavigator {
    private final List<Screen> stack = new ArrayList<>();
    private final Map<String, Integer> savedScroll = new HashMap<>();
    private String pendingAnchor;
    private int direction;

    public void clear() {
        stack.clear();
        savedScroll.clear();
        pendingAnchor = null;
        direction = 0;
    }

    public void resetToHome() {
        stack.clear();
        stack.add(Screen.HOME);
        savedScroll.clear();
        pendingAnchor = null;
        direction = 0;
    }

    public void setInitialStack(List<Screen> screens) {
        stack.clear();
        if (screens != null) {
            for (Screen screen : screens) {
                if (screen != null) stack.add(screen);
            }
        }
        if (stack.isEmpty()) stack.add(Screen.HOME);
    }

    /** Restores saved route names; unknown names and release-gated routes are skipped. */
    public void restore(List<String> names, boolean debugEnabled) {
        stack.clear();
        if (names != null) {
            for (String name : names) {
                if (name == null) continue;
                try {
                    Screen restored = Screen.valueOf(name);
                    if (restored == Screen.DEVELOPER && !debugEnabled) continue;
                    stack.add(restored);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        if (stack.isEmpty()) stack.add(Screen.HOME);
        pendingAnchor = null;
        direction = 0;
    }

    public List<String> stackNames() {
        List<String> names = new ArrayList<>(stack.size());
        for (Screen screen : stack) names.add(screen.name());
        return names;
    }

    public List<Screen> screens() {
        return Collections.unmodifiableList(new ArrayList<>(stack));
    }

    public boolean isEmpty() {
        return stack.isEmpty();
    }

    public int size() {
        return stack.size();
    }

    public Screen current() {
        return stack.isEmpty() ? Screen.HOME : stack.get(stack.size() - 1);
    }

    public boolean isCurrent(Screen screen) {
        return screen != null && current() == screen;
    }

    public void push(Screen screen) {
        if (screen == null) return;
        stack.add(screen);
        direction = 1;
    }

    public boolean canGoBack() {
        return stack.size() > 1;
    }

    public Screen pop() {
        if (stack.size() <= 1) return current();
        Screen removed = stack.remove(stack.size() - 1);
        pendingAnchor = null;
        direction = -1;
        return removed;
    }

    public String pendingAnchor() {
        return pendingAnchor;
    }

    public void setPendingAnchor(String anchor) {
        pendingAnchor = anchor;
    }

    public String takePendingAnchor() {
        String value = pendingAnchor;
        pendingAnchor = null;
        return value;
    }

    public int direction() {
        return direction;
    }

    public void clearDirection() {
        direction = 0;
    }

    public void saveScroll(Screen screen, int y) {
        if (screen != null) savedScroll.put(screen.name(), y);
    }

    public Integer scrollFor(Screen screen) {
        return screen == null ? null : savedScroll.get(screen.name());
    }

    public void clearScroll() {
        savedScroll.clear();
    }
}
