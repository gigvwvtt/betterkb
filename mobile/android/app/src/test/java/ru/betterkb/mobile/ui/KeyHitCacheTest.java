package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import ru.betterkb.mobile.engine.Engine;

public class KeyHitCacheTest {
    private static Engine.Key key(String label, float x, float y, float w, float h) {
        Engine.Key key = new Engine.Key();
        key.label = label;
        key.kind = label.length() == 1 && Character.isLetter(label.charAt(0)) ? 1 : 2;
        key.x = x;
        key.y = y;
        key.w = w;
        key.h = h;
        return key;
    }

    private static Engine.Layout layout(String id, float width, float x) {
        Engine.Layout layout = new Engine.Layout();
        layout.id = id;
        layout.width = width;
        layout.height = 480f;
        layout.keys.add(key("q", x, 60f, 80f, 112f));
        layout.keys.add(key("w", x + 100f, 60f, 80f, 112f));
        layout.keys.add(key("space", x + 200f, 420f, 360f, 112f));
        return layout;
    }

    @Test
    public void cacheReusesGridUntilLayoutOrSizeChanges() {
        KeyHitCache cache = new KeyHitCache();
        Engine.Layout first = layout("en", 1000f, 40f);
        cache.sync(first);
        assertEquals(1, cache.builds());
        assertEquals(3, cache.keyCount());
        int hit = cache.find(50f, 60f, true);
        assertSame(first.keys.get(hit), cache.keyAt(hit));

        cache.sync(first);
        assertEquals(1, cache.builds());
        assertEquals(hit, cache.find(50f, 60f, true));

        first.width = 1200f;
        cache.sync(first);
        assertEquals(2, cache.builds());
        assertEquals(hit, cache.find(50f, 60f, true));

        Engine.Layout second = layout("ru", 1000f, 20f);
        cache.sync(second);
        assertEquals(3, cache.builds());
        int moved = cache.find(30f, 60f, true);
        assertEquals(0, moved);
        assertEquals(KeyHit.find(second.keys.toArray(new Engine.Key[0]), 30f, 60f, true), moved);

        cache.sync(second);
        assertEquals(3, cache.builds());
        assertEquals(KeyProximityGrid.bruteNearestLetter(second.keys.toArray(new Engine.Key[0]), 100f, 200f),
                cache.nearestLetter(100f, 200f));
    }
}
