package ru.betterkb.mobile.settings.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import ru.betterkb.mobile.engine.Engine;

public class ThemePaletteCacheTest {
    private static Engine.Theme theme(boolean dark, int bg1) {
        Engine.Theme t = new Engine.Theme();
        t.key = dark ? "graphite" : "fresh";
        t.dark = dark;
        t.bg1 = bg1;
        t.bg2 = bg1;
        return t;
    }

    @Test
    public void sameThemeFieldsReusePaletteInstance() {
        ThemePaletteCache cache = new ThemePaletteCache();
        Engine.Theme first = theme(false, 0xFFF8FAFC);
        SettingsPalette p1 = cache.getOrCompute(first);
        assertFalse(cache.wasLastHit());
        SettingsPalette p2 = cache.getOrCompute(first);
        assertTrue(cache.wasLastHit());
        assertSame(p1, p2);
    }

    @Test
    public void changedThemeFieldsMissAndRecompute() {
        ThemePaletteCache cache = new ThemePaletteCache();
        Engine.Theme first = theme(false, 0xFFF8FAFC);
        SettingsPalette p1 = cache.getOrCompute(first);
        Engine.Theme second = theme(false, 0xFFF8FAFC);
        second.dark = true;
        SettingsPalette p2 = cache.getOrCompute(second);
        assertFalse(cache.wasLastHit());
        assertNotEquals(p1, p2);
        String sig1 = ThemePaletteCache.signature(first);
        String sig2 = ThemePaletteCache.signature(second);
        assertNotEquals(sig1, sig2);
        assertEquals(sig1, ThemePaletteCache.signature(first));
    }

    @Test
    public void clearForcesMissAndNullThemeUsesDefaults() {
        ThemePaletteCache cache = new ThemePaletteCache();
        SettingsPalette p1 = cache.getOrCompute(null);
        assertEquals(ThemePaletteCache.signature(new Engine.Theme()),
                ThemePaletteCache.signature(null));
        assertFalse(cache.wasLastHit());
        cache.clear();
        SettingsPalette p2 = cache.getOrCompute(null);
        assertFalse(cache.wasLastHit());
        assertNotEquals(p1, p2);
    }
}
