package ru.betterkb.mobile.theme;

import java.util.Locale;

/**
 * Pure-Java theme role computation for the keyboard renderer. Keeps style
 * detection, keycap metrics, and color fallbacks independent of Android
 * graphics so they can be tested with plain JUnit.
 */
public final class ThemeRoles {
    public enum Family {
        GRADIENT,
        IMAGE,
        FLAT,
        MATERIAL,
        OUTLINE,
        ZE_CLASSIC,
        BOXED,
        PLAYFUL
    }

    public static final class Metrics {
        public final float radiusDp;
        public final float insetXDp;
        public final float insetYDp;
        public final float shadowHeightDp;
        public final float hoverRadiusDp;
        public final boolean letterKeycaps;
        public final boolean buttonKeycaps;
        public final boolean gradient;
        public final boolean outline;

        Metrics(float radiusDp, float insetXDp, float insetYDp, float shadowHeightDp,
                float hoverRadiusDp, boolean letterKeycaps, boolean buttonKeycaps,
                boolean gradient, boolean outline) {
            this.radiusDp = radiusDp;
            this.insetXDp = insetXDp;
            this.insetYDp = insetYDp;
            this.shadowHeightDp = shadowHeightDp;
            this.hoverRadiusDp = hoverRadiusDp;
            this.letterKeycaps = letterKeycaps;
            this.buttonKeycaps = buttonKeycaps;
            this.gradient = gradient;
            this.outline = outline;
        }
    }

    private ThemeRoles() {}

    public static Family family(String style, String extra) {
        String s = style == null ? "" : style.trim().toLowerCase(Locale.ROOT);
        String e = extra == null ? "" : extra.trim().toLowerCase(Locale.ROOT);
        if (s.contains("ze classic") || s.contains("ze_classic") || s.contains("zeclassic")) {
            return Family.ZE_CLASSIC;
        }
        if (s.contains("material")) return Family.MATERIAL;
        if (s.contains("outline")) return Family.OUTLINE;
        if (s.contains("flat")) return Family.FLAT;
        if (s.contains("boxed")) return Family.BOXED;
        if (s.contains("create")) return Family.BOXED;
        if (s.contains("image")) return Family.IMAGE;
        if (s.contains("gradient")) return Family.GRADIENT;
        if (s.isEmpty()) {
            if (e.contains("timelapse") || e.contains("rainbow")
                    || e.contains("swipechange") || e.contains("twinkles")) {
                return Family.PLAYFUL;
            }
            return Family.GRADIENT;
        }
        return Family.PLAYFUL;
    }

    public static Metrics metrics(String style, String extra, boolean boxedSetting) {
        return metrics(family(style, extra), boxedSetting);
    }

    public static Metrics metrics(Family family, boolean boxedSetting) {
        float radius = 6f;
        float insetX = 2.5f;
        float insetY = 5f;
        float shadow = 1f;
        boolean letterCaps = false;
        boolean buttonCaps = true;
        boolean gradient = true;
        boolean outline = false;
        switch (family) {
            case FLAT:
                radius = 4f;
                insetX = 2.5f;
                insetY = 3f;
                shadow = 0f;
                buttonCaps = false;
                gradient = false;
                break;
            case MATERIAL:
                radius = 6f;
                insetX = 3f;
                insetY = 5f;
                shadow = 1f;
                letterCaps = true;
                buttonCaps = true;
                break;
            case OUTLINE:
                radius = 6f;
                insetX = 2.5f;
                insetY = 5f;
                shadow = 0f;
                letterCaps = true;
                buttonCaps = true;
                outline = true;
                break;
            case ZE_CLASSIC:
                radius = 6f;
                insetX = 3f;
                insetY = 5f;
                shadow = 1f;
                letterCaps = true;
                buttonCaps = true;
                outline = true;
                break;
            case BOXED:
                radius = 6f;
                insetX = 3f;
                insetY = 5f;
                shadow = 1f;
                letterCaps = true;
                buttonCaps = true;
                break;
            case IMAGE:
            case GRADIENT:
            case PLAYFUL:
            default:
                break;
        }
        if (boxedSetting) {
            letterCaps = true;
            buttonCaps = true;
            radius = Math.max(radius, 6f);
            shadow = Math.max(shadow, 1f);
            insetX = Math.max(insetX, 3f);
            insetY = Math.max(insetY, 5f);
        }
        return new Metrics(radius, insetX, insetY, shadow, 3f,
                letterCaps, buttonCaps, gradient, outline);
    }

    public static boolean isDarkSurface(int bg1, boolean dark, boolean companionIsDark) {
        int alpha = (bg1 >>> 24) & 0xFF;
        if (alpha == 0) return dark || companionIsDark;
        return luminance(bg1) < 0.5;
    }

    public static int surfaceColor(int bg1, int bg2, boolean darkSurface) {
        if (opaque(bg1)) return bg1;
        if (opaque(bg2)) return bg2;
        return darkSurface ? 0xFF101418 : 0xFFF5F5F7;
    }

    public static boolean shouldDrawGradient(boolean familyGradient, int bg1, int bg2, int bg3) {
        if (!familyGradient) return false;
        if (!opaque(bg1)) return opaque(bg2) || opaque(bg3);
        return bg2 != bg1 || bg3 != bg1;
    }

    public static int gradientStop(int preferred, int fallback, int base) {
        if (opaque(preferred)) return preferred;
        if (opaque(fallback)) return fallback;
        return base;
    }

    public static int keycapFallback(int surface, int keyFg, boolean darkSurface) {
        int fg = opaque(keyFg) ? keyFg : (darkSurface ? 0xFFFFFFFF : 0xFF111827);
        return blendColor(surface, fg, darkSurface ? 0.12f : 0.10f);
    }

    public static int buttonFallback(int surface, int keyFg, boolean darkSurface) {
        int fg = opaque(keyFg) ? keyFg : (darkSurface ? 0xFFFFFFFF : 0xFF111827);
        return blendColor(surface, fg, darkSurface ? 0.08f : 0.07f);
    }

    public static int spaceFallback(int surface, int keyFg, boolean darkSurface) {
        int fg = opaque(keyFg) ? keyFg : (darkSurface ? 0xFFFFFFFF : 0xFF111827);
        return blendColor(surface, fg, darkSurface ? 0.14f : 0.12f);
    }

    public static int resolvedFill(int preferred, int surface, int fallback) {
        if ((preferred >>> 24) == 0) return fallback;
        return compositeOver(preferred, opaque(surface) ? surface : fallback);
    }

    public static int keycapColor(int keyBg, int surface, int keyFg, boolean darkSurface) {
        return resolvedFill(keyBg, surface, keycapFallback(surface, keyFg, darkSurface));
    }

    public static int buttonColor(int buttonBg, int surface, int keyFg, boolean darkSurface) {
        return resolvedFill(buttonBg, surface, buttonFallback(surface, keyFg, darkSurface));
    }

    public static int accentColor(int actionBg, int surface, int keyFg, boolean darkSurface) {
        return resolvedFill(actionBg, surface, keycapFallback(surface, keyFg, darkSurface));
    }

    public static int hintColor(int keyFg, int suggestionFg) {
        int base = opaque(suggestionFg) ? suggestionFg : keyFg;
        if (!opaque(base)) base = 0xFFFFFFFF;
        int alpha = (base >>> 24) & 0xFF;
        int hintAlpha = Math.min(alpha, 0x99);
        return (hintAlpha << 24) | (base & 0x00FFFFFF);
    }

    public static int outlineColor(int keyFg, int hoverFg, int surface, boolean darkSurface) {
        int solid = opaque(surface) ? surface
                : (darkSurface ? 0xFF101418 : 0xFFF5F5F7);
        int base = opaque(keyFg) ? keyFg : (opaque(hoverFg) ? hoverFg
                : (darkSurface ? 0xFFFFFFFF : 0xFF111827));
        if (contrast(solid, base) < 1.8) {
            base = darkSurface ? 0xFFFFFFFF : 0xFF111827;
        }
        return withAlpha(base, 0x99);
    }

    public static int keyShadowColor(boolean darkSurface) {
        return darkSurface ? 0x66000000 : 0x40000000;
    }

    public static int hoverPanelBg(int hoverBg, int buttonBg, int bg1, boolean darkSurface) {
        int surface = surfaceColor(bg1, 0, darkSurface);
        if ((hoverBg >>> 24) != 0) return compositeOver(hoverBg, surface);
        if ((buttonBg >>> 24) != 0) return compositeOver(buttonBg, surface);
        return darkSurface ? blendColor(surface, 0xFFFFFFFF, 0.16f)
                : blendColor(surface, 0xFF111827, 0.12f);
    }

    public static int hoverPanelFg(int hoverFg, int keyFg, int panelBg, boolean darkSurface) {
        int preferred = opaque(hoverFg) ? hoverFg : keyFg;
        if (!opaque(preferred)) preferred = darkSurface ? 0xFFFFFFFF : 0xFF111827;
        return readable(panelBg, preferred);
    }

    public static int hoverSelectedBg(int panelBg, int hoverBg, int hoverFg,
                               int actionBg, int bg1, boolean darkSurface) {
        int surface = surfaceColor(bg1, 0, darkSurface);
        if (opaque(hoverFg) && contrast(hoverFg, panelBg) >= 2.4) {
            return hoverFg;
        }
        if ((actionBg >>> 24) != 0) {
            int action = compositeOver(actionBg, surface);
            if (action != panelBg && contrast(action, panelBg) >= 1.8) return action;
        }
        int tint = opaque(hoverFg) ? hoverFg : (darkSurface ? 0xFFFFFFFF : 0xFF111827);
        return blendColor(panelBg, tint, 0.22f);
    }

    public static int hoverSelectedFg(int selectedBg, int hoverBg, int hoverFg,
                               int actionFg, boolean darkSurface) {
        int preferred = (hoverBg >>> 24) != 0 ? compositeOver(hoverBg, selectedBg)
                : (opaque(hoverFg) ? hoverFg : actionFg);
        if (!opaque(preferred)) preferred = darkSurface ? 0xFFFFFFFF : 0xFF111827;
        return readable(selectedBg, preferred);
    }

    public static int hoverPopupBg(int hoverBg, int buttonBg, int bg1, boolean darkSurface) {
        return hoverPanelBg(hoverBg, buttonBg, bg1, darkSurface);
    }

    public static int hoverPopupFg(int hoverFg, int keyFg, int popupBg, boolean darkSurface) {
        return hoverPanelFg(hoverFg, keyFg, popupBg, darkSurface);
    }

    public static int pressedBg(int base, int hoverBg, int actionBg, int surface) {
        int baseSolid = (base >>> 24) != 0 ? compositeOver(base, surface) : surface;
        int target = 0;
        if ((hoverBg >>> 24) != 0) target = compositeOver(hoverBg, surface);
        else if ((actionBg >>> 24) != 0) target = compositeOver(actionBg, surface);
        if (target == 0) {
            target = luminance(baseSolid) > 0.5 ? 0xFF111827 : 0xFFFFFFFF;
        }
        if (target == baseSolid) {
            target = luminance(baseSolid) > 0.5
                    ? blendColor(baseSolid, 0xFF111827, 0.18f)
                    : blendColor(baseSolid, 0xFFFFFFFF, 0.18f);
        }
        return blendColor(baseSolid, target, 0.62f);
    }

    public static int candidateColor(int preferred, int keyFg, int stripBg, boolean darkSurface) {
        int p = opaque(preferred) ? preferred : keyFg;
        if (!opaque(p)) p = darkSurface ? 0xFFFFFFFF : 0xFF111827;
        return readable(stripBg, p);
    }

    public static int readable(int bg, int preferred) {
        int solidBg = (bg >>> 24) == 0 ? 0xFF000000 : bg;
        double lb = luminance(solidBg);
        if ((preferred >>> 24) == 0) {
            return lb > 0.5 ? 0xFF111827 : 0xFFFFFFFF;
        }
        int solidPreferred = compositeOver(preferred, solidBg);
        double lp = luminance(solidPreferred);
        double ratio = (Math.max(lb, lp) + 0.05) / (Math.min(lb, lp) + 0.05);
        if (ratio >= 2.4) return solidPreferred;
        return lb > 0.5 ? 0xFF111827 : 0xFFFFFFFF;
    }

    public static int withAlpha(int color, int alpha) {
        return ((alpha & 0xFF) << 24) | (color & 0x00FFFFFF);
    }

    public static boolean opaque(int color) {
        return (color >>> 24) == 0xFF;
    }

    public static int compositeOver(int fg, int bg) {
        int fa = (fg >>> 24) & 0xFF;
        if (fa == 0) return bg;
        if (fa == 0xFF) return fg;
        int ba = (bg >>> 24) & 0xFF;
        if (ba == 0) return fg;
        float a = fa / 255f;
        int r = Math.round(((fg >> 16) & 0xFF) * a + ((bg >> 16) & 0xFF) * (1f - a));
        int g = Math.round(((fg >> 8) & 0xFF) * a + ((bg >> 8) & 0xFF) * (1f - a));
        int b = Math.round((fg & 0xFF) * a + (bg & 0xFF) * (1f - a));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int blendColor(int a, int b, float t) {
        float inv = 1f - t;
        int aa = (a >>> 24) & 0xFF;
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int oa = Math.round(aa * inv + ba * t);
        int or = Math.round(ar * (aa / 255f) * inv + br * (ba / 255f) * t);
        int og = Math.round(ag * (aa / 255f) * inv + bg * (ba / 255f) * t);
        int ob = Math.round(ab * (aa / 255f) * inv + bb * (ba / 255f) * t);
        if (oa <= 0) return 0;
        or = Math.min(255, Math.round(or * 255f / oa));
        og = Math.min(255, Math.round(og * 255f / oa));
        ob = Math.min(255, Math.round(ob * 255f / oa));
        return (oa << 24) | (or << 16) | (og << 8) | ob;
    }

    public static double luminance(int color) {
        double r = ((color >> 16) & 0xFF) / 255.0;
        double g = ((color >> 8) & 0xFF) / 255.0;
        double b = (color & 0xFF) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }
}
