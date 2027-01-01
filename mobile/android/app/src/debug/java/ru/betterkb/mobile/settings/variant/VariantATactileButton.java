package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.Gravity;

import com.google.android.material.button.MaterialButton;

import ru.betterkb.mobile.theme.ThemeRoles;

/** Material button styled for variant A with native ripple and state handling. */
final class VariantATactileButton extends MaterialButton {
    VariantATactileButton(Context context) {
        super(context);
        setAllCaps(false);
        setIncludeFontPadding(false);
        setGravity(Gravity.CENTER);
        setClickable(true);
        setFocusable(true);
        setMinHeight(VariantAUi.dp(context, 48));
        setMinimumHeight(VariantAUi.dp(context, 48));
        setMinWidth(0);
        setMinimumWidth(0);
        setTypeface(VariantAUi.typeface(context, VariantAUi.WEIGHT_BOLD));
        setTextSize(13.5f);
    }

    void applyStyle(int bg, int fg, int shadow, boolean withShadow,
                    int strokeColor, float strokeDp, float radiusDp) {
        Context c = getContext();
        setBackgroundTintList(ColorStateList.valueOf(bg));
        setTextColor(fg);
        setRippleColor(ColorStateList.valueOf(ThemeRoles.withAlpha(
                ThemeRoles.contrastInk(bg), 0x40)));
        setStrokeWidth(strokeColor == 0 || strokeDp <= 0f ? 0 : VariantAUi.dp(c, strokeDp));
        setStrokeColor(ColorStateList.valueOf(strokeColor == 0
                ? Color.TRANSPARENT : strokeColor));
        setCornerRadius(VariantAUi.dp(c, radiusDp));
        setElevation(withShadow ? VariantAUi.dpF(c, 2f) : 0f);
        setPadding(VariantAUi.dp(c, 16), VariantAUi.dp(c, 10),
                VariantAUi.dp(c, 16), VariantAUi.dp(c, 10));
        setTextSize(13.5f);
        setTypeface(VariantAUi.typeface(c, VariantAUi.WEIGHT_BOLD));
        setGravity(Gravity.CENTER);
    }

    void applySmallStyle(int bg, int fg, int shadow, boolean withShadow,
                         int strokeColor, float strokeDp, float radiusDp) {
        applyStyle(bg, fg, shadow, withShadow, strokeColor, strokeDp, radiusDp);
        Context c = getContext();
        setTextSize(12.5f);
        setPadding(VariantAUi.dp(c, 12), VariantAUi.dp(c, 8),
                VariantAUi.dp(c, 12), VariantAUi.dp(c, 8));
    }

}
