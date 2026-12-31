package ru.betterkb.mobile.ui;

import java.util.List;

import ru.betterkb.mobile.engine.Engine;

/**
 * Pure layout-unit key hit testing for the keyboard canvas.
 *
 * Layout cells have intentional gaps between rows and keys (letter rows are
 * 112 units tall on a 120-unit pitch, so an 8-unit gap sits between rows).
 * Touches landing in those gaps fall back to the nearest key by normalized
 * distance instead of disappearing as dead zones.
 */
public final class KeyHit {
    public static final float EDGE_TOLERANCE = 2f;
    public static final float MAX_FALLBACK_DISTANCE = 1f;

    private KeyHit() {}

    /**
     * Returns the index in {@code keys} for layout coordinates {@code (lx, ly)},
     * or -1 when no key is close enough. When {@code allowTopRows} is false,
     * keys above the bottom row (y &lt; 400) are ignored, matching panel modes
     * that hide the letter rows.
     */
    public static int find(List<Engine.Key> keys, float lx, float ly, boolean allowTopRows) {
        int nearest = -1;
        float nearestDistance = Float.MAX_VALUE;
        for (int i = 0; i < keys.size(); i++) {
            Engine.Key key = keys.get(i);
            if (key == null || key.w <= 0f || key.h <= 0f) continue;
            if (!allowTopRows && key.y < 400f) continue;
            float dx = Math.abs(lx - key.x);
            float dy = Math.abs(ly - key.y);
            if (dx <= key.w / 2f + EDGE_TOLERANCE && dy <= key.h / 2f + EDGE_TOLERANCE) {
                return i;
            }
            float nx = dx / key.w;
            float ny = dy / key.h;
            float distance = nx * nx + ny * ny;
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = i;
            }
        }
        return nearestDistance <= MAX_FALLBACK_DISTANCE ? nearest : -1;
    }

    /** Allocation-free key lookup over a prebuilt key array. */
    public static int find(Engine.Key[] keys, float lx, float ly, boolean allowTopRows) {
        int nearest = -1;
        float nearestDistance = Float.MAX_VALUE;
        for (int i = 0; i < keys.length; i++) {
            Engine.Key key = keys[i];
            if (key == null || key.w <= 0f || key.h <= 0f) continue;
            if (!allowTopRows && key.y < 400f) continue;
            float dx = Math.abs(lx - key.x);
            float dy = Math.abs(ly - key.y);
            if (dx <= key.w / 2f + EDGE_TOLERANCE && dy <= key.h / 2f + EDGE_TOLERANCE) {
                return i;
            }
            float nx = dx / key.w;
            float ny = dy / key.h;
            float distance = nx * nx + ny * ny;
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = i;
            }
        }
        return nearestDistance <= MAX_FALLBACK_DISTANCE ? nearest : -1;
    }
}
