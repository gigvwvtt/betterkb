package ru.betterkb.mobile.theme;

import ru.betterkb.mobile.engine.Engine;

import java.util.List;

/** Pure next-theme selection shared by inline quick-action theme cycling and tests. */
public final class ThemeCycle {
    private ThemeCycle() {
    }

    public static int indexOfKey(List<Engine.Theme> themes, String key) {
        if (themes == null || key == null) return -1;
        for (int i = 0; i < themes.size(); i++) {
            Engine.Theme theme = themes.get(i);
            if (theme != null && theme.key != null && theme.key.equalsIgnoreCase(key)) return i;
        }
        return -1;
    }

    /**
     * Returns the next valid theme after {@code currentKey}. A missing or null
     * current key starts at the first theme; the last theme wraps to the first.
     */
    public static Engine.Theme next(List<Engine.Theme> themes, String currentKey) {
        if (themes == null || themes.isEmpty()) return null;
        int size = themes.size();
        int start = indexOfKey(themes, currentKey);
        for (int step = 1; step <= size; step++) {
            int index = (start + step + size * 2) % size;
            Engine.Theme theme = themes.get(index);
            if (theme != null && theme.key != null && !theme.key.isEmpty()) return theme;
        }
        return null;
    }
}
