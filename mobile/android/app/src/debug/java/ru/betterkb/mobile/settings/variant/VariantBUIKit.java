package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

import java.util.HashMap;

/** Visual tokens and small view builders for the Muse+ (variant B) settings shell. */
public final class VariantBUIKit {
    public static final int PAPER = 0xFFF4EFE6;
    public static final int PAPER_DEEP = 0xFFEDE5D9;
    public static final int CARD = 0xFFFFFCF6;
    public static final int CARD_SOFT = 0xFFF8F2E8;
    public static final int INK = 0xFF1C1917;
    public static final int INK_SOFT = 0xFF292522;
    public static final int INK_LINE = 0xFF403A34;
    public static final int INK_MUTED = 0xFFB9AFA2;
    public static final int TEXT_MUTED = 0xFF6D635A;
    public static final int TEXT_FAINT = 0xFF978D82;
    public static final int LINE = 0xFFE3D9CB;
    public static final int LINE_STRONG = 0xFFD2C6B5;
    public static final int CORAL = 0xFFF2552C;
    public static final int CORAL_DARK = 0xFFD9431C;
    public static final int CORAL_SOFT = 0xFFFFE4DA;
    public static final int TEAL = 0xFF0F766E;
    public static final int TEAL_SOFT = 0xFFDDEEE9;
    public static final int AMBER = 0xFFF2B84B;
    public static final int AMBER_SOFT = 0xFFFFF0D4;
    public static final int WARN = 0xFFB3261E;
    public static final int WARN_SOFT = 0xFFFDECEA;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int BLUE_SOFT = 0xFFE3E8FB;
    public static final int LILAC_SOFT = 0xFFEAE4FA;
    public static final int GREEN_SOFT = 0xFFE1EFE2;
    public static final int SAND_SOFT = 0xFFF3E7D3;

    private static final HashMap<String, Typeface> TYPEFACES = new HashMap<>();

    private VariantBUIKit() {
    }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static Typeface bold(Context context) {
        return assetTypeface(context, "data/fonts/Manrope-Bold.ttf", Typeface.DEFAULT_BOLD);
    }

    public static Typeface semibold(Context context) {
        return assetTypeface(context, "data/fonts/Manrope-SemiBold.ttf", Typeface.DEFAULT_BOLD);
    }

    public static Typeface medium(Context context) {
        return assetTypeface(context, "data/fonts/Manrope-Medium.ttf", Typeface.DEFAULT);
    }

    public static Typeface assetTypeface(Context context, String assetPath, Typeface fallback) {
        Typeface cached = TYPEFACES.get(assetPath);
        if (cached != null) return cached;
        try {
            Typeface loaded = Typeface.createFromAsset(context.getAssets(), assetPath);
            TYPEFACES.put(assetPath, loaded);
            return loaded;
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    public static TextView text(Context context, CharSequence value, float sizeSp,
            int color, Typeface typeface) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        view.setTypeface(typeface);
        view.setIncludeFontPadding(false);
        view.setLineSpacing(0f, 1.12f);
        return view;
    }

    public static TextView body(Context context, CharSequence value, float sizeSp, int color) {
        return text(context, value, sizeSp, color, medium(context));
    }

    public static TextView heading(Context context, CharSequence value, float sizeSp, int color) {
        TextView view = text(context, value, sizeSp, color, bold(context));
        view.setLineSpacing(0f, 1.02f);
        return view;
    }

    public static TextView label(Context context, CharSequence value, float sizeSp, int color) {
        TextView view = text(context, value, sizeSp, color, bold(context));
        view.setLetterSpacing(0.08f);
        view.setAllCaps(false);
        return view;
    }

    public static TextView pill(Context context, CharSequence value, int bg, int fg) {
        TextView view = text(context, value, 12f, fg, bold(context));
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        view.setPadding(dp(context, 11), dp(context, 5), dp(context, 11), dp(context, 5));
        view.setBackground(rounded(bg, 999f, context));
        return view;
    }

    public static GradientDrawable rounded(int color, float radiusDp, Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(context, radiusDp));
        return drawable;
    }

    public static GradientDrawable roundedStroke(int color, int strokeColor, float strokeDp,
            float radiusDp, Context context) {
        GradientDrawable drawable = rounded(color, radiusDp, context);
        if (strokeDp > 0f) drawable.setStroke(dp(context, strokeDp), strokeColor);
        return drawable;
    }

    public static GradientDrawable dashed(int fill, int strokeColor, float strokeDp,
            float dashDp, float gapDp, float radiusDp, Context context) {
        GradientDrawable drawable = rounded(fill, radiusDp, context);
        drawable.setStroke(dp(context, strokeDp), strokeColor, dp(context, dashDp), dp(context, gapDp));
        return drawable;
    }

    public static GradientDrawable circle(int color, int strokeColor, float strokeDp, Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        if (strokeDp > 0f) drawable.setStroke(dp(context, strokeDp), strokeColor);
        return drawable;
    }

    public static Drawable rippleWrap(Drawable content, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    public static MaterialCardView card(Context context, int bg, int stroke, float radiusDp) {
        MaterialCardView card = new MaterialCardView(context);
        card.setCardBackgroundColor(bg);
        card.setRadius(dp(context, radiusDp));
        card.setCardElevation(0f);
        card.setStrokeWidth(stroke == 0 ? 0 : dp(context, 1f));
        if (stroke != 0) card.setStrokeColor(stroke);
        card.setUseCompatPadding(false);
        return card;
    }

    public static MaterialCardView clickableCard(Context context, int bg, int stroke,
            float radiusDp, View.OnClickListener listener) {
        MaterialCardView card = card(context, bg, stroke, radiusDp);
        card.setClickable(true);
        card.setFocusable(true);
        card.setRippleColor(ColorStateList.valueOf(withAlpha(INK, 0x1F)));
        card.setOnClickListener(listener);
        return card;
    }

    public static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public static LinearLayout row(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    public static View spacer(Context context, float heightDp) {
        View view = new View(context);
        view.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, heightDp)));
        return view;
    }

    public static MaterialButton button(Context context, CharSequence text, int bg, int fg, int stroke) {
        MaterialButton button = new MaterialButton(context);
        button.setText(text);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        button.setTypeface(bold(context));
        button.setTextColor(fg);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        button.setBackgroundTintList(ColorStateList.valueOf(bg));
        button.setCornerRadius(dp(context, 19f));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setMinimumHeight(dp(context, 48f));
        button.setMinimumHeight(dp(context, 48f));
        button.setMinimumWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(context, 16f), dp(context, 11f), dp(context, 16f), dp(context, 11f));
        button.setRippleColor(ColorStateList.valueOf(withAlpha(fg == WHITE ? INK : fg, 0x33)));
        button.setElevation(0f);
        if (stroke != 0) {
            button.setStrokeColor(ColorStateList.valueOf(stroke));
            button.setStrokeWidth(dp(context, 1f));
        } else {
            button.setStrokeWidth(0);
        }
        return button;
    }

    public static ImageView icon(Context context, int res, int tint, int sizeDp) {
        ImageView image = new ImageView(context);
        image.setImageResource(res);
        image.setImageTintList(ColorStateList.valueOf(tint));
        image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        image.setLayoutParams(new FrameLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp), Gravity.CENTER));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    public static FrameLayout roundIconButton(Context context, int iconRes, int bg, int stroke,
            int tint, String contentDescription, View.OnClickListener listener) {
        FrameLayout frame = new FrameLayout(context);
        frame.setLayoutParams(new LinearLayout.LayoutParams(dp(context, 48f), dp(context, 48f)));
        Drawable circle = circle(bg, stroke, 1f, context);
        frame.setBackground(rippleWrap(circle, withAlpha(INK, 0x22)));
        frame.setContentDescription(contentDescription);
        frame.setClickable(true);
        frame.setFocusable(true);
        frame.addView(icon(context, iconRes, tint, 23));
        frame.setOnClickListener(listener);
        return frame;
    }

    public static MaterialSwitch switchView(Context context) {
        MaterialSwitch sw = new MaterialSwitch(context);
        ColorStateList track = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{CORAL, 0xFFD8CFC0});
        ColorStateList thumb = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{WHITE, WHITE});
        sw.setTrackTintList(track);
        sw.setThumbTintList(thumb);
        sw.setMinimumWidth(dp(context, 52f));
        sw.setMinimumHeight(dp(context, 48f));
        sw.setClickable(true);
        sw.setFocusable(true);
        return sw;
    }

    public static void styleSlider(Slider slider, Context context) {
        slider.setThumbTintList(ColorStateList.valueOf(CORAL));
        slider.setTrackActiveTintList(ColorStateList.valueOf(CORAL));
        slider.setTrackInactiveTintList(ColorStateList.valueOf(LINE));
        slider.setHaloTintList(ColorStateList.valueOf(withAlpha(CORAL, 0x33)));
        slider.setTickActiveTintList(ColorStateList.valueOf(CORAL));
        slider.setTickInactiveTintList(ColorStateList.valueOf(LINE));
        slider.setTickVisible(false);
        slider.setThumbRadius(dp(context, 11f));
        slider.setTrackHeight(dp(context, 6f));
        slider.setHaloRadius(dp(context, 22f));
        slider.setMinimumHeight(dp(context, 48f));
        slider.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public interface ToggleListener {
        boolean onToggle(boolean checked);
    }

    public static MaterialCardView toggleRow(Context context, CharSequence title, CharSequence sub,
            boolean checked, ToggleListener listener) {
        MaterialCardView card = card(context, CARD, LINE, 18f);
        LinearLayout row = row(context);
        row.setPadding(dp(context, 16f), dp(context, 12f), dp(context, 12f), dp(context, 12f));
        LinearLayout texts = column(context);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView titleView = heading(context, title, 15.5f, INK);
        texts.addView(titleView);
        if (sub != null && sub.length() > 0) {
            TextView subView = body(context, sub, 12.5f, TEXT_MUTED);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(context, 3f);
            texts.addView(subView, subLp);
        }
        row.addView(texts);
        MaterialSwitch sw = switchView(context);
        sw.setChecked(checked);
        sw.setContentDescription(title);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.leftMargin = dp(context, 8f);
        row.addView(sw, swLp);
        card.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final boolean[] updating = {false};
        sw.setOnCheckedChangeListener((button, isChecked) -> {
            if (updating[0]) return;
            if (listener != null && !listener.onToggle(isChecked)) {
                updating[0] = true;
                sw.setChecked(!isChecked);
                updating[0] = false;
            }
        });
        card.setOnClickListener(v -> sw.toggle());
        card.setContentDescription(title + (checked ? ", включено" : ", выключено"));
        return card;
    }

    public static final class Segmented extends LinearLayout {
        public interface OnPick {
            void onPick(int index);
        }

        private final TextView[] options;
        private final OnPick pick;
        private int selected;

        public Segmented(Context context, String[] labels, int selected, OnPick pick) {
            super(context);
            this.pick = pick;
            this.selected = Math.max(0, Math.min(labels.length - 1, selected));
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setBackground(rounded(0xFFECE4D7, 999f, context));
            setPadding(dp(context, 4f), dp(context, 4f), dp(context, 4f), dp(context, 4f));
            setMinimumHeight(dp(context, 50f));
            options = new TextView[labels.length];
            for (int i = 0; i < labels.length; i++) {
                final int index = i;
                TextView option = text(context, labels[i], 13f, TEXT_MUTED, bold(context));
                option.setGravity(Gravity.CENTER);
                option.setSingleLine(true);
                option.setEllipsize(android.text.TextUtils.TruncateAt.END);
                option.setMinimumHeight(dp(context, 42f));
                option.setClickable(true);
                option.setFocusable(true);
                option.setContentDescription(labels[i]);
                LayoutParams lp = new LayoutParams(0, dp(context, 42f), 1f);
                if (i > 0) lp.leftMargin = dp(context, 2f);
                if (i < labels.length - 1) lp.rightMargin = dp(context, 2f);
                option.setLayoutParams(lp);
                option.setOnClickListener(v -> {
                    if (selected == index) return;
                    setSelectedIndex(index);
                    if (this.pick != null) this.pick.onPick(index);
                });
                options[i] = option;
                addView(option);
            }
            render();
        }

        public void setSelectedIndex(int index) {
            if (index < 0 || index >= options.length) return;
            selected = index;
            render();
        }

        public int getSelectedIndex() {
            return selected;
        }

        private void render() {
            for (int i = 0; i < options.length; i++) {
                TextView option = options[i];
                boolean active = i == selected;
                option.setBackground(rounded(active ? INK : 0x00000000, 999f, getContext()));
                option.setTextColor(active ? CARD : TEXT_MUTED);
                option.setSelected(active);
            }
        }
    }
}
