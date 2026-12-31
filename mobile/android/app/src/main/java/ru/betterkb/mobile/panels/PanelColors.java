package ru.betterkb.mobile.panels;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;

/** Panel color helpers built on the shared theme roles. */
final class PanelColors {
    private PanelColors() {}

    static int accentBg(Engine.Theme theme, int surface, boolean darkSurface) {
        return ThemeRoles.accentColor(theme.actionBg, surface, theme.keyFg, darkSurface);
    }

    static int buttonBg(Engine.Theme theme, int surface, boolean darkSurface) {
        return ThemeRoles.buttonColor(theme.buttonBg, surface, theme.keyFg, darkSurface);
    }

    static int keyBg(Engine.Theme theme, int surface, boolean darkSurface) {
        return ThemeRoles.keycapColor(theme.keyBg, surface, theme.keyFg, darkSurface);
    }
}
