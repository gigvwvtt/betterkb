package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import ru.betterkb.mobile.engine.Engine;

public class KeyProximityGridTest {
    private static Engine.Key key(String label, int kind, float x, float y, float w, float h) {
        Engine.Key key = new Engine.Key();
        key.label = label;
        key.kind = kind;
        key.x = x;
        key.y = y;
        key.w = w;
        key.h = h;
        return key;
    }

    private static Engine.Layout layout(float width, float height, Engine.Key[] keys) {
        Engine.Layout layout = new Engine.Layout();
        layout.width = width;
        layout.height = height;
        for (Engine.Key key : keys) layout.keys.add(key);
        return layout;
    }

    private static void addRow(List<Engine.Key> keys, String letters, float y, float x0, float width, float h) {
        int n = letters.length();
        float kw = width / n;
        for (int i = 0; i < n; i++) {
            keys.add(key(String.valueOf(letters.charAt(i)), 1, x0 + kw * (i + 0.5f), y, kw - 2f, h));
        }
    }

    private static Engine.Layout qwerty() {
        List<Engine.Key> keys = new ArrayList<>();
        addRow(keys, "qwertyuiop", 60f, 0f, 1000f, 112f);
        addRow(keys, "asdfghjkl", 180f, 0f, 1000f, 112f);
        keys.add(key("shift", 2, 55f, 300f, 106f, 112f));
        addRow(keys, "zxcvbnm", 300f, 110f, 780f, 112f);
        keys.add(key("delete", 6, 945f, 300f, 106f, 112f));
        keys.add(key("123", 15, 70f, 420f, 138f, 112f));
        keys.add(key(",", 13, 195f, 420f, 108f, 112f));
        keys.add(key("space", 5, 500f, 420f, 498f, 112f));
        keys.add(key(".", 14, 804.5f, 420f, 108f, 112f));
        keys.add(key("enter", 3, 930f, 420f, 138f, 112f));
        return layout(1000f, 480f, keys.toArray(new Engine.Key[0]));
    }

    private static Engine.Layout russian() {
        List<Engine.Key> keys = new ArrayList<>();
        addRow(keys, "йцукенгшщзх", 60f, 0f, 1200f, 112f);
        addRow(keys, "фывапролджэ", 180f, 0f, 1200f, 112f);
        addRow(keys, "ячсмитьбю", 300f, 96f, 1008f, 112f);
        keys.add(key("shift", 2, 48f, 300f, 94f, 112f));
        keys.add(key("delete", 6, 1152f, 300f, 94f, 112f));
        keys.add(key("123", 15, 84f, 420f, 166f, 112f));
        keys.add(key(",", 13, 298f, 420f, 130f, 112f));
        keys.add(key("space", 5, 660f, 420f, 598f, 112f));
        keys.add(key(".", 14, 1036f, 420f, 130f, 112f));
        keys.add(key("enter", 3, 1114f, 420f, 166f, 112f));
        return layout(1200f, 480f, keys.toArray(new Engine.Key[0]));
    }

    private static Engine.Layout numberPad() {
        List<Engine.Key> keys = new ArrayList<>();
        String[] labels = {"-", "1", "2", "3", "#", "(", "4", "5", "6", ")", "*", "7", "8", "9", "+", ".", "0", ",", "enter", "del"};
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 5; c++) {
                String label = labels[r * 5 + c];
                int kind = label.length() == 1 && Character.isDigit(label.charAt(0)) ? 1 : 14;
                keys.add(key(label, kind, 100f * (c + 0.5f), 60f + r * 120f, 96f, 112f));
            }
        }
        return layout(500f, 480f, keys.toArray(new Engine.Key[0]));
    }

    @Test
    public void gridMatchesBruteForceHitAndNearestLetterLookup() {
        Engine.Layout[] layouts = {qwerty(), russian(), numberPad()};
        float[] fractions = {0.17f, 0.5f, 0.83f};
        for (Engine.Layout layout : layouts) {
            Engine.Key[] keys = layout.keys.toArray(new Engine.Key[0]);
            KeyProximityGrid grid = KeyProximityGrid.build(keys, layout.width, layout.height);
            for (int cy = 0; cy < KeyProximityGrid.ROWS; cy++) {
                for (int cx = 0; cx < KeyProximityGrid.COLS; cx++) {
                    for (float fy : fractions) {
                        float ly = (cy + fy) * layout.height / KeyProximityGrid.ROWS;
                        for (float fx : fractions) {
                            float lx = (cx + fx) * layout.width / KeyProximityGrid.COLS;
                            for (boolean allowTop : new boolean[]{true, false}) {
                                assertEquals("hit at " + lx + "," + ly,
                                        KeyHit.find(keys, lx, ly, allowTop),
                                        grid.find(keys, lx, ly, allowTop));
                            }
                            assertEquals("letter at " + lx + "," + ly,
                                    KeyProximityGrid.bruteNearestLetter(keys, lx, ly),
                                    grid.nearestLetter(keys, lx, ly));
                        }
                    }
                }
            }
            for (Engine.Key key : keys) {
                assertEquals(KeyHit.find(keys, key.x, key.y, true),
                        grid.find(keys, key.x, key.y, true));
                assertEquals(KeyProximityGrid.bruteNearestLetter(keys, key.x, key.y),
                        grid.nearestLetter(keys, key.x, key.y));
            }
            float[][] outside = {{-10f, 20f}, {layout.width + 5f, 100f}, {50f, -3f}, {50f, layout.height + 4f}};
            for (float[] point : outside) {
                assertEquals(KeyHit.find(keys, point[0], point[1], true),
                        grid.find(keys, point[0], point[1], true));
                assertEquals(KeyProximityGrid.bruteNearestLetter(keys, point[0], point[1]),
                        grid.nearestLetter(keys, point[0], point[1]));
            }
        }
    }

    @Test
    public void gridKeepsAtLeastTheContainingKeyInEveryCell() {
        Engine.Layout layout = qwerty();
        Engine.Key[] keys = layout.keys.toArray(new Engine.Key[0]);
        KeyProximityGrid grid = KeyProximityGrid.build(keys, layout.width, layout.height);
        for (Engine.Key key : keys) {
            assertEquals("center of " + key.label,
                    KeyHit.find(keys, key.x, key.y, true),
                    grid.find(keys, key.x, key.y, true));
        }
    }
}
