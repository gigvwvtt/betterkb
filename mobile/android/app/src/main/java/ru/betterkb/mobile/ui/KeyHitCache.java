package ru.betterkb.mobile.ui;

import ru.betterkb.mobile.engine.Engine;

/**
 * Layout-key cache and proximity-grid owner for the touch router.
 *
 * The cache rebuilds when the layout object or its declared size changes
 * (language, layout variant, keyboard mode, keyboard size). Holding the grid
 * here keeps the router free of grid storage and invalidation state.
 */
final class KeyHitCache {
    private Engine.Layout layout;
    private Engine.Key[] keys = new Engine.Key[0];
    private KeyProximityGrid grid;
    private float width = -1f;
    private float height = -1f;
    private int builds;

    void sync(Engine.Layout next) {
        if (next == null) return;
        if (next == layout && grid != null && next.width == width && next.height == height) return;
        layout = next;
        width = next.width;
        height = next.height;
        keys = next.keys.toArray(new Engine.Key[next.keys.size()]);
        grid = KeyProximityGrid.build(keys, width, height);
        builds++;
    }

    Engine.Key keyAt(int index) {
        return index >= 0 && index < keys.length ? keys[index] : null;
    }

    int find(float lx, float ly, boolean allowTopRows) {
        return grid == null ? -1 : grid.find(keys, lx, ly, allowTopRows);
    }

    int nearestLetter(float lx, float ly) {
        return grid == null ? -1 : grid.nearestLetter(keys, lx, ly);
    }

    int builds() {
        return builds;
    }

    int keyCount() {
        return keys.length;
    }
}
