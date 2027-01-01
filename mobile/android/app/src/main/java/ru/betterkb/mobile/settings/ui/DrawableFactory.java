package ru.betterkb.mobile.settings.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;

import java.util.HashMap;
import java.util.Map;

import ru.betterkb.mobile.settings.theme.SettingsPalette;

/** Palette-driven backgrounds and cached immutable color state lists. */
final class DrawableFactory {
    private final Context context;
    private final SettingsPalette p;
    private final Map<Long, ColorStateList> stateLists = new HashMap<>();

    DrawableFactory(Context context, SettingsPalette p) {
        this.context = context;
        this.p = p;
    }

    private int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    ColorStateList checkedStates(int checked, int normal) {
        long key = ((long) checked << 32) ^ (normal & 0xFFFFFFFFL);
        ColorStateList cached = stateLists.get(key);
        if (cached != null) return cached;
        ColorStateList list = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{checked, normal});
        stateLists.put(key, list);
        return list;
    }

    GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    GradientDrawable roundedStroke(int color, int strokeColor, float strokeDp, float radiusDp) {
        GradientDrawable drawable = rounded(color, radiusDp);
        if (strokeDp > 0f) drawable.setStroke(dp(strokeDp), strokeColor);
        return drawable;
    }

    GradientDrawable dashed(int fill, int strokeColor, float radiusDp) {
        GradientDrawable drawable = rounded(fill, radiusDp);
        drawable.setStroke(dp(1f), strokeColor, dp(5f), dp(4f));
        return drawable;
    }

    GradientDrawable circle(int color, int strokeColor, float strokeDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        if (strokeDp > 0f) drawable.setStroke(dp(strokeDp), strokeColor);
        return drawable;
    }

    Drawable ripple(Drawable content, int color) {
        return new RippleDrawable(ColorStateList.valueOf(color), content, null);
    }

    Drawable rowRipple() {
        return ripple(new ColorDrawable(Color.TRANSPARENT), p.withAlpha(p.ink, 0x16));
    }
}
