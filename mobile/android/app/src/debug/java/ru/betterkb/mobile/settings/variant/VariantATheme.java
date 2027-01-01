package ru.betterkb.mobile.settings.variant;

import ru.betterkb.mobile.theme.ThemeRoles;

/**
 * Pure-Java palette derivation for variant A. Keeps the warm paper character
 * on light themes while deriving dark, AMOLED and graphite surfaces, text,
 * dividers and accents from the active engine theme with readable contrast.
 */
final class VariantATheme {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int LIGHT_PAPER = 0xFFF2EDE2;
    private static final int LIGHT_INK = 0xFF171712;
    private static final int LIGHT_CREAM = 0xFFFFF8EC;

    static final class Palette {
        final boolean dark;
        final int paper;
        final int paper2;
        final int paper3;
        final int ink;
        final int ink2;
        final int muted;
        final int line;
        final int lineStrong;
        final int strong;
        final int cream;
        final int shadowInk;
        final int shadowSoft;
        final int shadowStrong;
        final int segmentBg;
        final int trackOff;
        final int teal;
        final int tealSoft;
        final int tealDeep;
        final int orange;
        final int orangeSoft;
        final int orangeDeep;
        final int blue;
        final int blueSoft;
        final int blueDeep;
        final int pink;
        final int pinkSoft;
        final int pinkDeep;
        final int olive;
        final int oliveSoft;
        final int oliveDeep;
        final int brown;
        final int brownSoft;
        final int brownDeep;
        final int danger;
        final int dangerSoft;
        final int dangerDeep;
        final int ok;
        final int okSoft;
        final int okDeep;

        Palette(boolean dark, int paper, int paper2, int paper3, int ink, int ink2,
                int muted, int line, int lineStrong, int strong, int cream, int shadowInk,
                int shadowSoft, int shadowStrong, int segmentBg, int trackOff,
                int teal, int tealSoft, int tealDeep,
                int orange, int orangeSoft, int orangeDeep,
                int blue, int blueSoft, int blueDeep,
                int pink, int pinkSoft, int pinkDeep,
                int olive, int oliveSoft, int oliveDeep,
                int brown, int brownSoft, int brownDeep,
                int danger, int dangerSoft, int dangerDeep,
                int ok, int okSoft, int okDeep) {
            this.dark = dark;
            this.paper = paper;
            this.paper2 = paper2;
            this.paper3 = paper3;
            this.ink = ink;
            this.ink2 = ink2;
            this.muted = muted;
            this.line = line;
            this.lineStrong = lineStrong;
            this.strong = strong;
            this.cream = cream;
            this.shadowInk = shadowInk;
            this.shadowSoft = shadowSoft;
            this.shadowStrong = shadowStrong;
            this.segmentBg = segmentBg;
            this.trackOff = trackOff;
            this.teal = teal;
            this.tealSoft = tealSoft;
            this.tealDeep = tealDeep;
            this.orange = orange;
            this.orangeSoft = orangeSoft;
            this.orangeDeep = orangeDeep;
            this.blue = blue;
            this.blueSoft = blueSoft;
            this.blueDeep = blueDeep;
            this.pink = pink;
            this.pinkSoft = pinkSoft;
            this.pinkDeep = pinkDeep;
            this.olive = olive;
            this.oliveSoft = oliveSoft;
            this.oliveDeep = oliveDeep;
            this.brown = brown;
            this.brownSoft = brownSoft;
            this.brownDeep = brownDeep;
            this.danger = danger;
            this.dangerSoft = dangerSoft;
            this.dangerDeep = dangerDeep;
            this.ok = ok;
            this.okSoft = okSoft;
            this.okDeep = okDeep;
        }
    }

    private VariantATheme() {}

    static Palette from(int bg1, int bg2, boolean darkFlag, boolean companionDark,
                        int keyFg, int suggestionFg, int actionBg, int actionFg,
                        int keyBg, int buttonBg, int spaceBg, int hoverFg) {
        boolean dark = ThemeRoles.isDarkSurface(bg1, darkFlag, companionDark);
        int raw = ThemeRoles.surfaceColor(bg1, bg2, dark);
        int paper = dark ? raw : mix(raw, LIGHT_PAPER, 0.28f);
        int paper2 = dark ? mix(paper, WHITE, 0.055f) : mix(paper, WHITE, 0.62f);
        int paper3 = dark ? mix(paper, WHITE, 0.105f) : mix(paper, WHITE, 0.88f);

        int fallbackInk = ThemeRoles.contrastInk(paper);
        int ink = readable(paper, keyFg, fallbackInk, 4.5);
        int ink2 = readable(paper, mix(ink, paper, dark ? 0.18f : 0.16f), ink, 3.0);
        int muted = readable(paper, mix(ink, paper, 0.38f), ink, 3.0);
        int line = ThemeRoles.withAlpha(ink, dark ? 0x3A : 0x26);
        int lineStrong = ThemeRoles.withAlpha(ink, dark ? 0x70 : 0x56);
        int strong = dark ? mix(paper, WHITE, 0.14f) : mix(paper, LIGHT_INK, 0.92f);
        int cream = readable(strong, dark ? WHITE : LIGHT_CREAM,
                ThemeRoles.contrastInk(strong), 4.5);
        int shadowInk = dark ? 0x80000000 : mix(paper, ink, 0.28f);
        int shadowSoft = dark ? 0x66000000 : mix(paper, ink, 0.14f);
        int shadowStrong = dark ? 0x99000000 : mix(paper, ink, 0.30f);
        int segmentBg = dark ? mix(paper, WHITE, 0.10f) : mix(paper, ink, 0.12f);
        int trackOff = dark ? mix(paper, WHITE, 0.22f) : mix(paper, ink, 0.16f);

        Accent teal = accent(paper, 0xFF118575, dark);
        Accent orange = accent(paper, 0xFFD25422, dark);
        Accent blue = accent(paper, 0xFF3A63D6, dark);
        Accent pink = accent(paper, 0xFFC14577, dark);
        Accent olive = accent(paper, 0xFF728727, dark);
        Accent brown = accent(paper, 0xFF98602B, dark);
        Accent danger = accent(paper, 0xFFD2352B, dark);
        Accent ok = accent(paper, 0xFF1F8559, dark);

        return new Palette(dark, paper, paper2, paper3, ink, ink2, muted, line,
                lineStrong, strong, cream, shadowInk, shadowSoft, shadowStrong,
                segmentBg, trackOff,
                teal.color, teal.soft(paper2, ink, dark),
                teal.deep(paper2, ink, dark),
                orange.color, orange.soft(paper2, ink, dark),
                orange.deep(paper2, ink, dark),
                blue.color, blue.soft(paper2, ink, dark),
                blue.deep(paper2, ink, dark),
                pink.color, pink.soft(paper2, ink, dark),
                pink.deep(paper2, ink, dark),
                olive.color, olive.soft(paper2, ink, dark),
                olive.deep(paper2, ink, dark),
                brown.color, brown.soft(paper2, ink, dark),
                brown.deep(paper2, ink, dark),
                danger.color, danger.soft(paper2, ink, dark),
                danger.deep(paper2, ink, dark),
                ok.color, ok.soft(paper2, ink, dark),
                ok.deep(paper2, ink, dark));
    }

    private static final class Accent {
        final int color;

        Accent(int color) {
            this.color = color;
        }

        int soft(int paper2, int ink, boolean dark) {
            return mix(paper2, color, dark ? 0.22f : 0.16f);
        }

        int deep(int paper2, int ink, boolean dark) {
            int soft = soft(paper2, ink, dark);
            return readable(soft, mix(color, ink, 0.18f), color, 3.0);
        }
    }

    private static Accent accent(int paper, int base, boolean dark) {
        int candidate = ThemeRoles.readable(paper, base,
                dark ? mix(base, WHITE, 0.48f) : base);
        if (ThemeRoles.contrast(paper, candidate) < 3.0) {
            candidate = mix(base, WHITE, 0.55f);
        }
        if (ThemeRoles.contrast(paper, candidate) < 3.0) {
            candidate = ThemeRoles.contrastInk(paper);
        }
        return new Accent(candidate);
    }

    private static int readable(int bg, int preferred, int fallback, double min) {
        int color = ThemeRoles.readable(bg, preferred, fallback);
        if (ThemeRoles.contrast(bg, color) < min) {
            int extreme = ThemeRoles.contrastInk(bg);
            if (ThemeRoles.contrast(bg, extreme) >= min) color = extreme;
        }
        return color;
    }

    static int mix(int a, int b, float t) {
        if (t <= 0f) return a;
        if (t >= 1f) return b;
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
