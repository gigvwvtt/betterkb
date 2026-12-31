package ru.betterkb.mobile.ui;

import ru.betterkb.mobile.engine.Engine;

/**
 * Pure per-cell key proximity grid built from the visible layout geometry.
 *
 * The layout bounds are split into 32 x 16 cells. Each cell keeps up to 16
 * nearby key indices: keys whose normalized center distance to the cell
 * rectangle is at most one key size, plus keys within the raw letter-lookup
 * radius. Queries scan only the bucket for the containing cell; points outside
 * the layout fall back to the full scan in {@link KeyHit}.
 */
public final class KeyProximityGrid {
    public static final int COLS = 32;
    public static final int ROWS = 16;
    public static final int MAX_KEYS = 16;
    public static final float LETTER_RADIUS = 110f;
    private static final float INCLUDE_SLACK = 1.0000001f;

    private final float width;
    private final float height;
    private final int[] offsets;
    private final int[] entries;

    private KeyProximityGrid(float width, float height, int[] offsets, int[] entries) {
        this.width = width;
        this.height = height;
        this.offsets = offsets;
        this.entries = entries;
    }

    public static KeyProximityGrid build(Engine.Key[] keys, float width, float height) {
        int cellCount = COLS * ROWS;
        int[] counts = new int[cellCount];
        if (keys == null || width <= 0f || height <= 0f) {
            return new KeyProximityGrid(width, height, new int[cellCount + 1], new int[0]);
        }
        float cellW = width / COLS;
        float cellH = height / ROWS;
        for (int cy = 0; cy < ROWS; cy++) {
            float y0 = cy * cellH;
            float y1 = y0 + cellH;
            for (int cx = 0; cx < COLS; cx++) {
                float x0 = cx * cellW;
                float x1 = x0 + cellW;
                int count = 0;
                for (int i = 0; i < keys.length && count < MAX_KEYS; i++) {
                    if (includes(keys[i], x0, x1, y0, y1)) count++;
                }
                counts[cy * COLS + cx] = count;
            }
        }
        int[] offsets = new int[cellCount + 1];
        int total = 0;
        for (int i = 0; i < cellCount; i++) {
            offsets[i] = total;
            total += counts[i];
        }
        offsets[cellCount] = total;
        int[] entries = new int[total];
        for (int cy = 0; cy < ROWS; cy++) {
            float y0 = cy * cellH;
            float y1 = y0 + cellH;
            for (int cx = 0; cx < COLS; cx++) {
                float x0 = cx * cellW;
                float x1 = x0 + cellW;
                int cell = cy * COLS + cx;
                int pos = offsets[cell];
                int end = offsets[cell + 1];
                for (int i = 0; i < keys.length && pos < end; i++) {
                    if (includes(keys[i], x0, x1, y0, y1)) entries[pos++] = i;
                }
            }
        }
        return new KeyProximityGrid(width, height, offsets, entries);
    }

    private static boolean includes(Engine.Key key, float x0, float x1, float y0, float y1) {
        if (key == null || key.w <= 0f || key.h <= 0f) return false;
        float dx = key.x < x0 ? (x0 - key.x) / key.w : (key.x > x1 ? (key.x - x1) / key.w : 0f);
        float dy = key.y < y0 ? (y0 - key.y) / key.h : (key.y > y1 ? (key.y - y1) / key.h : 0f);
        if (dx * dx + dy * dy <= INCLUDE_SLACK) return true;
        float ex = key.x < x0 ? x0 - key.x : (key.x > x1 ? key.x - x1 : 0f);
        float ey = key.y < y0 ? y0 - key.y : (key.y > y1 ? key.y - y1 : 0f);
        return ex * ex + ey * ey <= LETTER_RADIUS * LETTER_RADIUS;
    }

    private static int cellIndex(float lx, float ly, float width, float height) {
        int cx = (int) (lx / width * COLS);
        int cy = (int) (ly / height * ROWS);
        if (cx < 0) cx = 0;
        if (cx >= COLS) cx = COLS - 1;
        if (cy < 0) cy = 0;
        if (cy >= ROWS) cy = ROWS - 1;
        return cy * COLS + cx;
    }

    public int find(Engine.Key[] keys, float lx, float ly, boolean allowTopRows) {
        if (keys == null) return -1;
        if (width <= 0f || height <= 0f
                || lx < 0f || ly < 0f || lx >= width || ly >= height) {
            return KeyHit.find(keys, lx, ly, allowTopRows);
        }
        int cell = cellIndex(lx, ly, width, height);
        int start = offsets[cell];
        int end = offsets[cell + 1];
        int nearest = -1;
        float nearestDistance = Float.MAX_VALUE;
        for (int pos = start; pos < end; pos++) {
            int i = entries[pos];
            if (i < 0 || i >= keys.length) continue;
            Engine.Key key = keys[i];
            if (key == null || key.w <= 0f || key.h <= 0f) continue;
            if (!allowTopRows && key.y < 400f) continue;
            float dx = Math.abs(lx - key.x);
            float dy = Math.abs(ly - key.y);
            if (dx <= key.w / 2f + KeyHit.EDGE_TOLERANCE
                    && dy <= key.h / 2f + KeyHit.EDGE_TOLERANCE) {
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
        return nearestDistance <= KeyHit.MAX_FALLBACK_DISTANCE ? nearest : -1;
    }

    public int nearestLetter(Engine.Key[] keys, float lx, float ly) {
        if (keys == null || width <= 0f || height <= 0f
                || lx < 0f || ly < 0f || lx >= width || ly >= height) {
            return bruteNearestLetter(keys, lx, ly);
        }
        int cell = cellIndex(lx, ly, width, height);
        int start = offsets[cell];
        int end = offsets[cell + 1];
        int best = -1;
        float bestD = Float.MAX_VALUE;
        for (int pos = start; pos < end; pos++) {
            int i = entries[pos];
            if (i < 0 || i >= keys.length) continue;
            Engine.Key key = keys[i];
            if (key == null || key.kind != 1) continue;
            float dx = lx - key.x;
            float dy = ly - key.y;
            float d = dx * dx + dy * dy;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return bestD <= LETTER_RADIUS * LETTER_RADIUS ? best : -1;
    }

    public static int bruteNearestLetter(Engine.Key[] keys, float lx, float ly) {
        if (keys == null) return -1;
        int best = -1;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < keys.length; i++) {
            Engine.Key key = keys[i];
            if (key == null || key.kind != 1) continue;
            float dx = lx - key.x;
            float dy = ly - key.y;
            float d = dx * dx + dy * dy;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return bestD <= LETTER_RADIUS * LETTER_RADIUS ? best : -1;
    }
}
