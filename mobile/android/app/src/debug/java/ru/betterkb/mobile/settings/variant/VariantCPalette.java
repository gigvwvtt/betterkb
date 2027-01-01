package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;

/** Warm paper, ink and coral visual system for variant C. */
public final class VariantCPalette {
    public static final int PAPER = 0xFFF7F1E6;
    public static final int CARD = 0xFFFFFCF6;
    public static final int INK = 0xFF1F1B16;
    public static final int MUTED = 0xFF746A5D;
    public static final int LINE = 0xFFE6DBC9;
    public static final int CORAL = 0xFFE0532F;
    public static final int CORAL_DARK = 0xFFC64422;
    public static final int CORAL_SOFT = 0xFFFBE0D5;
    public static final int MINT = 0xFFDDEFE6;
    public static final int TEAL = 0xFF0F766E;
    public static final int PEACH = 0xFFFBE1D4;
    public static final int LAVENDER = 0xFFE5E2F4;
    public static final int CREAM = 0xFFFFF6E7;
    public static final int INK_CARD = 0xFF221E19;
    public static final int INK_ROW = 0xFF2F2A23;
    public static final int SUCCESS = 0xFF3E8E75;
    public static final int DANGER = 0xFFB3261E;
    public static final int BLUE = 0xFF4C6FA8;
    public static final int SOFT_BG = 0xFFF1E8DA;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int INK_SOFT = 0xFFBDB2A3;

    private static Typeface bold;
    private static Typeface semi;
    private static Typeface medium;

    private VariantCPalette() {}

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static Typeface typeface(Context context, int style) {
        if (style == 2) {
            if (bold == null) bold = load(context, "data/fonts/Manrope-Bold.ttf",
                    Typeface.create("sans-serif", Typeface.BOLD));
            return bold;
        }
        if (style == 1) {
            if (semi == null) semi = load(context, "data/fonts/Manrope-SemiBold.ttf",
                    Typeface.create("sans-serif", Typeface.BOLD));
            return semi;
        }
        if (medium == null) medium = load(context, "data/fonts/Manrope-Medium.ttf",
                Typeface.create("sans-serif", Typeface.NORMAL));
        return medium;
    }

    private static Typeface load(Context context, String asset, Typeface fallback) {
        try {
            return Typeface.createFromAsset(context.getAssets(), asset);
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    public static GradientDrawable round(Context context, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(context, radiusDp));
        return d;
    }

    public static GradientDrawable roundStroke(Context context, int color,
            int strokeColor, float strokeDp, float radiusDp) {
        GradientDrawable d = round(context, color, radiusDp);
        d.setStroke(dp(context, strokeDp), strokeColor);
        return d;
    }

    public static GradientDrawable circle(Context context, int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    public static Drawable ripple(Context context, Drawable content, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    public static ColorStateList color(int color) {
        return ColorStateList.valueOf(color);
    }
}
