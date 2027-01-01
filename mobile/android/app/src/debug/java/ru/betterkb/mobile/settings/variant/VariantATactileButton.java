package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.MotionEvent;
import android.view.Gravity;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatButton;

/** Tactile text button with the hard lower edge used by the "Bukvar" look. */
final class VariantATactileButton extends AppCompatButton {
    private boolean tactile;
    private boolean pressedDown;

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
        setStateListAnimator(null);
    }

    void applyStyle(int bg, int fg, int shadow, boolean withShadow,
                    int strokeColor, float strokeDp, float radiusDp) {
        Context c = getContext();
        tactile = withShadow;
        Drawable face = VariantAUi.shadowFace(c, bg, shadow, withShadow, radiusDp,
                strokeColor, strokeDp);
        int ripple = (fg == VariantAUi.CREAM || fg == 0xFFFFFFFF)
                ? 0x40FFF8EC : 0x2E171712;
        setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), face, null));
        setTextColor(fg);
        setPadding(VariantAUi.dp(c, 16), VariantAUi.dp(c, 10),
                VariantAUi.dp(c, 16), withShadow ? VariantAUi.dp(c, 13) : VariantAUi.dp(c, 10));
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
                VariantAUi.dp(c, 12), withShadow ? VariantAUi.dp(c, 11) : VariantAUi.dp(c, 8));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (tactile && isEnabled()) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                pressedDown = true;
                animate().translationY(VariantAUi.dp(getContext(), 2)).setDuration(60).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                if (pressedDown) {
                    pressedDown = false;
                    animate().translationY(0f).setDuration(80).start();
                }
            }
        }
        return super.onTouchEvent(event);
    }
}
