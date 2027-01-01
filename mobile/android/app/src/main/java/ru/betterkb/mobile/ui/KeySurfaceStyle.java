package ru.betterkb.mobile.ui;

import ru.betterkb.mobile.theme.ThemeRoles;

/**
 * Pure-Java key surface policy shared by {@link KeyPainter}. Decides whether a
 * key draws a normal cap, shadow, outline, pressed highlight, and which label
 * palette applies. Transparent keys override boxed and native caps.
 */
public final class KeySurfaceStyle {
    public static final String PREFS_KEY = "transparent_keys";

    public static final int DRAW_CAP = 1;
    public static final int DRAW_SHADOW = 1 << 1;
    public static final int DRAW_OUTLINE = 1 << 2;
    public static final int PRESSED_HIGHLIGHT = 1 << 3;
    public static final int ON_SURFACE_LABEL = 1 << 4;
    public static final int PRESSED_LABEL = 1 << 5;

    private KeySurfaceStyle() {}

    public static int resolve(int kind, boolean pressed, boolean noSpaceShape,
                              ThemeRoles.Metrics metrics, boolean transparent) {
        if (transparent) {
            return pressed ? PRESSED_HIGHLIGHT | PRESSED_LABEL : ON_SURFACE_LABEL;
        }
        boolean drawCap;
        if (kind == 5) {
            drawCap = !noSpaceShape || pressed;
        } else if (kind == 1) {
            drawCap = metrics.letterKeycaps || pressed;
        } else {
            drawCap = metrics.buttonKeycaps || pressed;
        }
        if (!drawCap) return ON_SURFACE_LABEL;
        int flags = DRAW_CAP;
        if (metrics.shadowHeightDp > 0f) flags |= DRAW_SHADOW;
        if (metrics.outline) flags |= DRAW_OUTLINE;
        if (pressed) flags |= PRESSED_LABEL;
        return flags;
    }

    public static boolean has(int flags, int flag) {
        return (flags & flag) != 0;
    }
}
