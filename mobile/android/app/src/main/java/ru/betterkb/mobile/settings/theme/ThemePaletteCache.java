package ru.betterkb.mobile.settings.theme;

import java.util.Locale;

import ru.betterkb.mobile.engine.Engine;

/** One-entry memoized palette derivation keyed by every theme field the palette reads. */
public final class ThemePaletteCache {
    private String lastKey = "";
    private SettingsPalette last;
    private boolean lastHit;

    public static String signature(Engine.Theme theme) {
        if (theme == null) theme = new Engine.Theme();
        return String.format(Locale.ROOT, "%b:%b:%08x:%08x:%08x:%08x:%08x:%08x:%08x:%08x",
                theme.dark, theme.companionIsDark, theme.bg1, theme.bg2, theme.keyFg,
                theme.suggestionFg, theme.actionBg, theme.actionFg, theme.buttonBg, theme.swipe);
    }

    public SettingsPalette getOrCompute(Engine.Theme theme) {
        String key = signature(theme);
        if (last != null && key.equals(lastKey)) {
            lastHit = true;
            return last;
        }
        lastKey = key;
        last = SettingsPalette.from(theme);
        lastHit = false;
        return last;
    }

    public boolean wasLastHit() {
        return lastHit;
    }

    public void clear() {
        lastKey = "";
        last = null;
        lastHit = false;
    }
}
