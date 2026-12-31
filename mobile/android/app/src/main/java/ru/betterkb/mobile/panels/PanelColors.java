package ru.betterkb.mobile.panels;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeyboardCanvas;

/** Panel color helpers built on the shared theme roles. */
final class PanelColors {
    private PanelColors() {}

    static int accentBg(Engine.Theme theme, int surface, boolean darkSurface) {
        return KeyboardCanvas.solidOrFallback(theme.actionBg,
                ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
    }

    static int buttonBg(Engine.Theme theme, int surface, boolean darkSurface) {
        return KeyboardCanvas.solidOrFallback(theme.buttonBg,
                ThemeRoles.buttonFallback(surface, theme.keyFg, darkSurface), surface);
    }

    static int keyBg(Engine.Theme theme, int surface, boolean darkSurface) {
        return KeyboardCanvas.solidOrFallback(theme.keyBg,
                ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
    }
}
