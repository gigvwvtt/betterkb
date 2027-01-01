package ru.betterkb.mobile.settings.variant;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;

/**
 * Pure shell palette derived from the active keyboard theme. Every surface and
 * text role keeps readable contrast on the selected light/dark theme.
 */
public final class VariantFinalPalette {
    public final boolean dark;
    public final int bg;
    public final int card;
    public final int cardSoft;
    public final int input;
    public final int ink;
    public final int muted;
    public final int faint;
    public final int line;
    public final int lineStrong;
    public final int accent;
    public final int onAccent;
    public final int accentText;
    public final int accentSoft;
    public final int teal;
    public final int tealSoft;
    public final int warn;
    public final int warnSoft;
    public final int amber;
    public final int amberSoft;
    public final int inverseBg;
    public final int inverseInk;
    public final int inverseMuted;
    public final int inverseAccent;
    public final int switchTrackOff;
    public final int switchThumbOn;
    public final int switchThumbOff;

    private VariantFinalPalette(boolean dark, int bg, int card, int cardSoft, int input, int ink,
            int muted, int faint, int line, int lineStrong, int accent, int onAccent,
            int accentText, int accentSoft, int teal, int tealSoft, int warn, int warnSoft,
            int amber, int amberSoft, int inverseBg, int inverseInk, int inverseMuted,
            int inverseAccent, int switchTrackOff, int switchThumbOn, int switchThumbOff) {
        this.dark = dark;
        this.bg = bg;
        this.card = card;
        this.cardSoft = cardSoft;
        this.input = input;
        this.ink = ink;
        this.muted = muted;
        this.faint = faint;
        this.line = line;
        this.lineStrong = lineStrong;
        this.accent = accent;
        this.onAccent = onAccent;
        this.accentText = accentText;
        this.accentSoft = accentSoft;
        this.teal = teal;
        this.tealSoft = tealSoft;
        this.warn = warn;
        this.warnSoft = warnSoft;
        this.amber = amber;
        this.amberSoft = amberSoft;
        this.inverseBg = inverseBg;
        this.inverseInk = inverseInk;
        this.inverseMuted = inverseMuted;
        this.inverseAccent = inverseAccent;
        this.switchTrackOff = switchTrackOff;
        this.switchThumbOn = switchThumbOn;
        this.switchThumbOff = switchThumbOff;
    }

    public static VariantFinalPalette from(Engine.Theme theme) {
        if (theme == null) theme = new Engine.Theme();
        return from(ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark),
                theme.bg1, theme.bg2, theme.keyFg, theme.suggestionFg, theme.actionBg,
                theme.actionFg, theme.buttonBg, theme.swipe);
    }

    public static VariantFinalPalette from(boolean dark, int bg1, int bg2, int keyFg,
            int suggestionFg, int actionBg, int actionFg, int buttonBg, int swipe) {
        int surface = ThemeRoles.surfaceColor(bg1, bg2, dark);
        if (!ThemeRoles.opaque(surface)) surface = dark ? 0xFF121418 : 0xFFF4EFE6;
        int bg = surface;
        int ink = readableColor(bg, keyFg, ThemeRoles.contrastInk(bg), 7.0);
        int card = dark ? ThemeRoles.blendColor(bg, 0xFFFFFFFF, 0.08f)
                : ThemeRoles.blendColor(bg, 0xFFFFFFFF, 0.70f);
        int cardSoft = dark ? ThemeRoles.blendColor(bg, 0xFFFFFFFF, 0.13f)
                : ThemeRoles.blendColor(bg, ink, 0.06f);
        int input = dark ? ThemeRoles.blendColor(bg, 0xFFFFFFFF, 0.04f)
                : ThemeRoles.blendColor(bg, 0xFFFFFFFF, 0.55f);
        int line = dark ? ThemeRoles.blendColor(bg, 0xFFFFFFFF, 0.18f)
                : ThemeRoles.blendColor(bg, ink, 0.14f);
        int lineStrong = dark ? ThemeRoles.blendColor(bg, 0xFFFFFFFF, 0.32f)
                : ThemeRoles.blendColor(bg, ink, 0.28f);
        int muted = readableColor(card, ThemeRoles.blendColor(ink, bg, 0.35f), ink, 4.5);
        int faint = readableColor(card, ThemeRoles.blendColor(ink, bg, 0.58f), ink, 3.0);

        int accent = ThemeRoles.resolvedFill(actionBg, bg,
                ThemeRoles.keycapFallback(bg, ink, dark));
        if (close(accent, bg, 18)) {
            accent = ThemeRoles.resolvedFill(buttonBg, bg,
                    ThemeRoles.keycapFallback(bg, ink, dark));
        }
        if (close(accent, bg, 18)) {
            accent = ThemeRoles.resolvedFill(swipe, bg, dark ? 0xFFFF8A65 : 0xFFC23A12);
        }
        if (close(accent, bg, 12)) accent = dark ? 0xFFFF8A65 : 0xFFC23A12;
        int onAccent = readableColor(accent, actionFg == 0 ? ThemeRoles.contrastInk(accent)
                : actionFg, ThemeRoles.contrastInk(accent), 4.5);
        int accentText = readableColor(card, accent, ink, 4.5);
        int accentSoft = dark ? ThemeRoles.blendColor(bg, accent, 0.22f)
                : ThemeRoles.blendColor(card, accent, 0.14f);
        int teal = readableColor(card, dark ? 0xFF7FE0D2 : 0xFF0F766E, ink, 4.5);
        int tealSoft = ThemeRoles.blendColor(card, teal, dark ? 0.22f : 0.12f);
        int warn = readableColor(card, dark ? 0xFFFF8A80 : 0xFFB3261E, ink, 4.5);
        int warnSoft = ThemeRoles.blendColor(card, warn, dark ? 0.24f : 0.12f);
        int amber = readableColor(card, dark ? 0xFFFFD180 : 0xFF7A5410, ink, 4.5);
        int amberSoft = ThemeRoles.blendColor(card, amber, dark ? 0.24f : 0.14f);
        int inverseBg = dark ? ThemeRoles.blendColor(bg, 0xFFFFFFFF, 0.10f) : ink;
        int inverseInk = readableColor(inverseBg, dark ? ink : card,
                ThemeRoles.contrastInk(inverseBg), 7.0);
        int inverseMuted = readableColor(inverseBg,
                ThemeRoles.blendColor(inverseInk, inverseBg, 0.32f), inverseInk, 4.5);
        int inverseAccent = readableColor(inverseBg, accent, inverseInk, 4.5);
        int trackOff = dark ? ThemeRoles.blendColor(bg, ink, 0.32f)
                : ThemeRoles.blendColor(bg, ink, 0.22f);
        int thumbOn = onAccent;
        int thumbOff = card;
        return new VariantFinalPalette(dark, bg, card, cardSoft, input, ink, muted, faint, line,
                lineStrong, accent, onAccent, accentText, accentSoft, teal, tealSoft, warn,
                warnSoft, amber, amberSoft, inverseBg, inverseInk, inverseMuted, inverseAccent,
                trackOff, thumbOn, thumbOff);
    }

    private static boolean close(int a, int b, int channelDelta) {
        int dr = Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF));
        int dg = Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF));
        int db = Math.abs((a & 0xFF) - (b & 0xFF));
        return dr <= channelDelta && dg <= channelDelta && db <= channelDelta;
    }

    public static int readableColor(int bg, int preferred, int fallback, double minContrast) {
        int solidBg = ThemeRoles.opaque(bg) ? bg : 0xFF000000;
        int candidate = (preferred >>> 24) == 0 ? fallback
                : ThemeRoles.compositeOver(preferred, solidBg);
        if (ThemeRoles.contrast(solidBg, candidate) >= minContrast) return candidate;
        int target = ThemeRoles.contrastInk(solidBg);
        if ((fallback >>> 24) != 0) {
            int solidFallback = ThemeRoles.compositeOver(fallback, solidBg);
            if (ThemeRoles.contrast(solidBg, solidFallback) >= minContrast) {
                target = solidFallback;
            }
        }
        for (int i = 1; i <= 10; i++) {
            int mixed = ThemeRoles.compositeOver(
                    ThemeRoles.blendColor(candidate, target, i / 10f), solidBg);
            if (ThemeRoles.contrast(solidBg, mixed) >= minContrast) return mixed;
        }
        return target;
    }

    public int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }
}
