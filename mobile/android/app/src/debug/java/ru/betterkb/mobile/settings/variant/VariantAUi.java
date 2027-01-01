package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.AppCompatImageView;

import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

/** Small native view kit for the debug-only variant A settings surface. */
final class VariantAUi {
    static final int PAPER = 0xFFF2EDE2;
    static final int PAPER2 = 0xFFFAF6EC;
    static final int PAPER3 = 0xFFFFFDF7;
    static final int INK = 0xFF171712;
    static final int INK2 = 0xFF3D3A31;
    static final int MUTED = 0xFF6D685B;
    static final int LINE = 0x21171712;
    static final int LINE_STRONG = 0x47171712;

    static final int TEAL = 0xFF0E7A6A;
    static final int TEAL_SOFT = 0xFFDCEDE7;
    static final int TEAL_DEEP = 0xFF0B5F53;
    static final int ORANGE = 0xFFD94C20;
    static final int ORANGE_DEEP = 0xFFB63B15;
    static final int ORANGE_SOFT = 0xFFFBE2D6;
    static final int BLUE = 0xFF2C56C9;
    static final int BLUE_SOFT = 0xFFE3E8FA;
    static final int PINK = 0xFFAF3A66;
    static final int PINK_SOFT = 0xFFF6DFE8;
    static final int OLIVE = 0xFF657818;
    static final int OLIVE_SOFT = 0xFFE9EDD5;
    static final int BROWN = 0xFF8A5523;
    static final int BROWN_SOFT = 0xFFF1E2D2;
    static final int DANGER = 0xFFCF2E24;
    static final int DANGER_DEEP = 0xFFA51F18;
    static final int DANGER_SOFT = 0xFFFBE0DC;
    static final int OK = 0xFF1B7A52;
    static final int OK_SOFT = 0xFFDAEEE4;
    static final int CREAM = 0xFFFFF8EC;
    static final int SHADOW_INK = 0xFF8F8776;
    static final int SHADOW_PAPER = 0x55000000;
    static final int SEGMENT_BG = 0xFFE4DDCF;
    static final int WARN_RED = 0xFFD52B1E;
    static final int WARN_INK = 0xFF151410;
    static final int WARN_YELLOW = 0xFFFFCE3A;
    static final int WARN_YELLOW_TEXT = 0xFFFFE066;

    static final int WEIGHT_REGULAR = 0;
    static final int WEIGHT_MEDIUM = 1;
    static final int WEIGHT_BOLD = 2;

    private static Typeface regular;
    private static Typeface medium;
    private static Typeface bold;

    private VariantAUi() {
    }

    static float dpF(Context c, float value) {
        return value * c.getResources().getDisplayMetrics().density;
    }

    static int dp(Context c, float value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    static Typeface typeface(Context c, int weight) {
        Typeface cached = weight == WEIGHT_BOLD ? bold
                : weight == WEIGHT_MEDIUM ? medium : regular;
        if (cached != null) return cached;
        String asset = weight == WEIGHT_BOLD ? "data/fonts/Manrope-Bold.ttf"
                : weight == WEIGHT_MEDIUM ? "data/fonts/Manrope-SemiBold.ttf"
                : "data/fonts/Manrope-Medium.ttf";
        Typeface loaded = null;
        try {
            loaded = Typeface.createFromAsset(c.getAssets(), asset);
        } catch (RuntimeException ex) {
            loaded = null;
        }
        if (loaded == null) {
            int style = weight == WEIGHT_BOLD ? Typeface.BOLD : Typeface.NORMAL;
            loaded = Typeface.create("sans-serif", style);
        }
        if (weight == WEIGHT_BOLD) bold = loaded;
        else if (weight == WEIGHT_MEDIUM) medium = loaded;
        else regular = loaded;
        return loaded;
    }

    static Typeface mono() {
        return Typeface.MONOSPACE;
    }

    static TextView text(Context c, CharSequence value, float sizeSp, int color, int weight) {
        TextView tv = new TextView(c);
        tv.setText(value);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setTextColor(color);
        tv.setTypeface(typeface(c, weight));
        tv.setIncludeFontPadding(false);
        tv.setLineSpacing(0f, 1.12f);
        return tv;
    }

    static TextView eyebrow(Context c, CharSequence value, int color) {
        TextView tv = text(c, value, 10f, color, WEIGHT_BOLD);
        tv.setTypeface(mono(), Typeface.BOLD);
        tv.setLetterSpacing(0.11f);
        tv.setIncludeFontPadding(false);
        return tv;
    }

    static TextView badge(Context c, CharSequence value, int bg, int fg, float sizeSp) {
        TextView tv = text(c, value, sizeSp, fg, WEIGHT_BOLD);
        tv.setTypeface(mono(), Typeface.BOLD);
        tv.setLetterSpacing(0.04f);
        tv.setPadding(dp(c, 6), dp(c, 3), dp(c, 6), dp(c, 3));
        tv.setBackground(rounded(c, bg, 7f));
        tv.setGravity(Gravity.CENTER);
        return tv;
    }

    static GradientDrawable rounded(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dpF(c, radiusDp));
        return g;
    }

    static GradientDrawable roundedStroke(Context c, int color, int strokeColor,
                                          float strokeDp, float radiusDp) {
        GradientDrawable g = rounded(c, color, radiusDp);
        if (strokeColor != 0 && strokeDp > 0f) {
            g.setStroke(dp(c, strokeDp), strokeColor);
        }
        return g;
    }

    static GradientDrawable roundedDashed(Context c, int color, int strokeColor,
                                          float strokeDp, float dashDp, float gapDp,
                                          float radiusDp) {
        GradientDrawable g = rounded(c, color, radiusDp);
        if (strokeColor != 0 && strokeDp > 0f) {
            g.setStroke(dp(c, strokeDp), strokeColor, dpF(c, dashDp), dpF(c, gapDp));
        }
        return g;
    }

    static GradientDrawable ovalFill(Context c, int color, int strokeColor, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        if (strokeColor != 0 && strokeDp > 0f) {
            g.setStroke(dp(c, strokeDp), strokeColor);
        }
        return g;
    }

    static Drawable ripple(Context c, int fill, int strokeColor, float strokeDp,
                           float radiusDp, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor),
                roundedStroke(c, fill, strokeColor, strokeDp, radiusDp), null);
    }

    static Drawable ovalRipple(Context c, int fill, int strokeColor, float strokeDp,
                               int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor),
                ovalFill(c, fill, strokeColor, strokeDp), null);
    }

    static Drawable shadowFace(Context c, int fill, int shadow, boolean withShadow,
                               float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable face = roundedStroke(c, fill, strokeColor, strokeDp, radiusDp);
        if (!withShadow) return face;
        GradientDrawable shadowDrawable = rounded(c, shadow, radiusDp);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{shadowDrawable, face});
        int shift = Math.max(1, dp(c, 3f));
        layers.setLayerInset(0, 0, shift, 0, 0);
        layers.setLayerInset(1, 0, 0, 0, shift);
        return layers;
    }

    static Drawable shadowCardBackground(Context c, int fill, int shadow, float radiusDp,
                                         float shadowDp, int strokeColor, float strokeDp) {
        GradientDrawable face = roundedStroke(c, fill, strokeColor, strokeDp, radiusDp);
        GradientDrawable shadowDrawable = rounded(c, shadow, radiusDp);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{shadowDrawable, face});
        int shift = Math.max(1, dp(c, shadowDp));
        layers.setLayerInset(0, 0, shift, 0, 0);
        layers.setLayerInset(1, 0, 0, 0, shift);
        return layers;
    }

    static Drawable topRounded(Context c, int fill, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        float r = dpF(c, radiusDp);
        g.setCornerRadii(new float[]{r, r, r, r, 0f, 0f, 0f, 0f});
        return g;
    }

    static LinearLayout vertical(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    static LinearLayout horizontal(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.HORIZONTAL);
        return box;
    }

    static LinearLayout.LayoutParams lpMatchWrap(Context c, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, Math.max(0, topDp));
        return lp;
    }

    static LinearLayout.LayoutParams lpWrapWrap(Context c, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, Math.max(0, topDp));
        return lp;
    }

    static LinearLayout.LayoutParams lpWeight(float weight) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
    }

    static LinearLayout.LayoutParams lpWeightMatch(float weight) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight);
    }

    static void setMarginsDp(View view, int left, int top, int right, int bottom) {
        Context c = view.getContext();
        ViewGroup.LayoutParams raw = view.getLayoutParams();
        LinearLayout.LayoutParams lp;
        if (raw instanceof LinearLayout.LayoutParams) {
            lp = (LinearLayout.LayoutParams) raw;
        } else if (raw == null) {
            lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        } else {
            lp = new LinearLayout.LayoutParams(raw.width, raw.height);
        }
        lp.setMargins(dp(c, left), dp(c, top), dp(c, right), dp(c, bottom));
        view.setLayoutParams(lp);
    }

    static void setPaddingDp(View view, int left, int top, int right, int bottom) {
        Context c = view.getContext();
        view.setPadding(dp(c, left), dp(c, top), dp(c, right), dp(c, bottom));
    }

    static LinearLayout sectionHeader(Context c, String title, String sideNote) {
        LinearLayout row = horizontal(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = text(c, title, 16f, INK, WEIGHT_BOLD);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(t);
        if (sideNote != null && !sideNote.isEmpty()) {
            TextView side = text(c, sideNote, 11.5f, MUTED, WEIGHT_MEDIUM);
            side.setGravity(Gravity.END);
            side.setPadding(dp(c, 10), 0, 0, 0);
            row.addView(side);
        }
        return row;
    }

    static View divider(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color);
        return v;
    }

    static View divider(Context c, int color, int heightDp) {
        View v = divider(c, color);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, Math.max(1, heightDp))));
        return v;
    }

    static AppCompatImageView icon(Context c, int res, int tint, int sizeDp) {
        AppCompatImageView iv = new AppCompatImageView(c);
        iv.setImageResource(res);
        iv.setImageTintList(ColorStateList.valueOf(tint));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return iv;
    }

    static AppCompatImageButton roundIconButton(Context c, int res, int tint, String cd,
                                                View.OnClickListener click) {
        AppCompatImageButton b = new AppCompatImageButton(c);
        b.setImageResource(res);
        b.setImageTintList(ColorStateList.valueOf(tint));
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setBackground(ovalRipple(c, PAPER2, LINE_STRONG, 1.5f, 0x26171712));
        b.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12));
        b.setContentDescription(cd);
        b.setOnClickListener(click);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        return b;
    }

    static void styleSwitch(MaterialSwitch sw, int activeColor) {
        int[][] states = new int[][]{
                {android.R.attr.state_enabled, android.R.attr.state_checked},
                {android.R.attr.state_enabled},
                {}
        };
        sw.setTrackTintList(new ColorStateList(states,
                new int[]{activeColor, 0xFFDAD2C2, 0x88DAD2C2}));
        sw.setThumbTintList(new ColorStateList(states,
                new int[]{CREAM, CREAM, 0x99FFF8EC}));
        sw.setShowText(false);
        sw.setMinWidth(0);
        sw.setMinimumWidth(0);
        sw.setPadding(0, 0, 0, 0);
    }

    static MaterialSwitch newSwitch(Context c, boolean checked, int activeColor) {
        MaterialSwitch sw = new MaterialSwitch(c);
        styleSwitch(sw, activeColor);
        sw.setChecked(checked);
        return sw;
    }

    static final class SwitchRow {
        final LinearLayout row;
        final MaterialSwitch sw;
        final TextView titleView;
        final TextView subView;
        final LinearLayout copy;
        private boolean updating;
        private OnChange listener;
        private boolean enabled = true;

        interface OnChange {
            void onChange(boolean checked);
        }

        SwitchRow(LinearLayout row, MaterialSwitch sw, TextView titleView, TextView subView,
                  LinearLayout copy, OnChange listener) {
            this.row = row;
            this.sw = sw;
            this.titleView = titleView;
            this.subView = subView;
            this.copy = copy;
            this.listener = listener;
        }

        void setListener(OnChange next) {
            listener = next;
        }

        void setChecked(boolean checked) {
            updating = true;
            sw.setChecked(checked);
            updating = false;
        }

        void setSubText(String text) {
            if (subView != null) {
                subView.setText(text);
                subView.setVisibility(text == null || text.isEmpty()
                        ? View.GONE : View.VISIBLE);
            }
        }

        void setEnabledState(boolean nextEnabled) {
            enabled = nextEnabled;
            row.setEnabled(nextEnabled);
            row.setClickable(nextEnabled);
            sw.setEnabled(nextEnabled);
            copy.setAlpha(nextEnabled ? 1f : 0.42f);
            sw.setAlpha(nextEnabled ? 1f : 0.45f);
        }

        boolean isEnabledState() {
            return enabled;
        }

        void handleSwitchChange(boolean checked) {
            if (updating) return;
            if (listener != null) listener.onChange(checked);
        }
    }

    static SwitchRow switchRow(Context c, String title, String sub, boolean checked,
                               int activeColor, SwitchRow.OnChange onChange) {
        LinearLayout row = horizontal(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setMinimumHeight(dp(c, 56));
        row.setPadding(dp(c, 4), dp(c, 8), dp(c, 4), dp(c, 8));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(ripple(c, Color.TRANSPARENT, 0, 0f, 14f, 0x0F171712));

        LinearLayout copy = vertical(c);
        copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView titleView = text(c, title, 14.5f, INK, WEIGHT_MEDIUM);
        copy.addView(titleView);
        TextView subView = null;
        if (sub != null && !sub.isEmpty()) {
            subView = text(c, sub, 11.5f, MUTED, WEIGHT_REGULAR);
            subView.setLineSpacing(0f, 1.18f);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(c, 3);
            copy.addView(subView, subLp);
        }
        LinearLayout.LayoutParams copyLp = (LinearLayout.LayoutParams) copy.getLayoutParams();
        copyLp.rightMargin = dp(c, 12);
        row.addView(copy);

        MaterialSwitch sw = newSwitch(c, checked, activeColor);
        sw.setContentDescription(title);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row.addView(sw, swLp);

        SwitchRow holder = new SwitchRow(row, sw, titleView, subView, copy, onChange);
        sw.setOnCheckedChangeListener((button, isChecked) -> holder.handleSwitchChange(isChecked));
        row.setOnClickListener(v -> {
            if (holder.isEnabledState()) sw.toggle();
        });
        return holder;
    }

    static final class Segmented extends LinearLayout {
        interface OnChange {
            void onChange(int index);
        }

        private final AppCompatButton[] buttons;
        private final int accent;
        private int selected;
        private OnChange listener;

        Segmented(Context c, String[] labels, int selectedIndex, int accentColor,
                  OnChange listener) {
            super(c);
            this.accent = accentColor;
            this.listener = listener;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
            setBackground(roundedStroke(c, SEGMENT_BG, 0x1C171712, 1f, 14f));
            buttons = new AppCompatButton[labels.length];
            for (int i = 0; i < labels.length; i++) {
                final int index = i;
                AppCompatButton b = new AppCompatButton(c);
                b.setAllCaps(false);
                b.setIncludeFontPadding(false);
                b.setGravity(Gravity.CENTER);
                b.setText(labels[i]);
                b.setContentDescription(labels[i]);
                b.setMinHeight(dp(c, 42));
                b.setMinimumHeight(dp(c, 42));
                b.setMinWidth(0);
                b.setMinimumWidth(0);
                b.setPadding(dp(c, 6), 0, dp(c, 6), 0);
                b.setStateListAnimator(null);
                b.setOnClickListener(v -> setSelectedIndex(index, true));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                addView(b, lp);
                buttons[i] = b;
            }
            this.selected = Math.max(0, Math.min(labels.length - 1, selectedIndex));
            render();
        }

        void setOnChangeListener(OnChange next) {
            listener = next;
        }

        int selectedIndex() {
            return selected;
        }

        void setSelectedIndex(int index, boolean notify) {
            if (index < 0 || index >= buttons.length || index == selected) return;
            selected = index;
            render();
            if (notify && listener != null) listener.onChange(selected);
        }

        private void render() {
            Context c = getContext();
            for (int i = 0; i < buttons.length; i++) {
                AppCompatButton b = buttons[i];
                boolean on = i == selected;
                b.setBackground(on
                        ? new RippleDrawable(ColorStateList.valueOf(0x33FFF8EC),
                                rounded(c, INK, 11f), null)
                        : new RippleDrawable(ColorStateList.valueOf(0x1F171712),
                                rounded(c, Color.TRANSPARENT, 11f), null));
                b.setTextColor(on ? CREAM : INK2);
                b.setTypeface(typeface(c, on ? WEIGHT_BOLD : WEIGHT_MEDIUM));
                b.setSelected(on);
                b.setTextSize(12.5f);
            }
        }
    }

    static VariantATactileButton inkButton(Context c, String label) {
        VariantATactileButton b = new VariantATactileButton(c);
        b.setText(label);
        b.applyStyle(INK, CREAM, SHADOW_INK, true, 0, 0f, 14f);
        return b;
    }

    static VariantATactileButton inkSmallButton(Context c, String label) {
        VariantATactileButton b = new VariantATactileButton(c);
        b.setText(label);
        b.applySmallStyle(INK, CREAM, SHADOW_INK, true, 0, 0f, 12f);
        return b;
    }

    static VariantATactileButton paperButton(Context c, String label) {
        VariantATactileButton b = new VariantATactileButton(c);
        b.setText(label);
        b.applySmallStyle(CREAM, INK, 0x73000000, true, 0, 0f, 12f);
        return b;
    }

    static VariantATactileButton paperFullButton(Context c, String label) {
        VariantATactileButton b = new VariantATactileButton(c);
        b.setText(label);
        b.applyStyle(CREAM, INK, 0x73000000, true, 0, 0f, 14f);
        return b;
    }

    static VariantATactileButton outlineButton(Context c, String label) {
        VariantATactileButton b = new VariantATactileButton(c);
        b.setText(label);
        b.applySmallStyle(PAPER3, INK, 0, false, LINE_STRONG, 1.5f, 12f);
        return b;
    }

    static VariantATactileButton dangerButton(Context c, String label) {
        VariantATactileButton b = new VariantATactileButton(c);
        b.setText(label);
        b.applyStyle(DANGER, Color.WHITE, DANGER_DEEP, true, 0, 0f, 14f);
        return b;
    }

    static VariantATactileButton ghostDarkButton(Context c, String label) {
        VariantATactileButton b = new VariantATactileButton(c);
        b.setText(label);
        b.applyStyle(0x181F1C16, 0xFFFF9C93, 0, false, 0x4DFFF8EC, 1.2f, 14f);
        return b;
    }

    static VariantATactileButton ghostLightButton(Context c, String label) {
        VariantATactileButton b = new VariantATactileButton(c);
        b.setText(label);
        b.applySmallStyle(0x12FFF8EC, CREAM, 0, false, 0x4DFFF8EC, 1.2f, 12f);
        return b;
    }

    static View horizontalLine(Context c, int marginTopDp) {
        View line = new View(c);
        line.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1));
        lp.topMargin = dp(c, marginTopDp);
        line.setLayoutParams(lp);
        return line;
    }

    static Slider slider(Context c, float from, float to, float step, float value,
                         int accent) {
        Slider s = new Slider(c);
        s.setValueFrom(from);
        if (to <= from) to = from + 1f;
        s.setValueTo(to);
        if (step > 0f) s.setStepSize(step);
        float snapped = Math.max(from, Math.min(to, value));
        if (step > 0f) {
            snapped = from + Math.round((snapped - from) / step) * step;
            snapped = Math.max(from, Math.min(to, snapped));
        }
        s.setValue(snapped);
        s.setThumbTintList(ColorStateList.valueOf(accent));
        s.setTrackActiveTintList(ColorStateList.valueOf(accent));
        s.setTrackInactiveTintList(ColorStateList.valueOf(0xFFE0D8C8));
        s.setHaloTintList(ColorStateList.valueOf(withAlpha(accent, 0x33)));
        s.setTickVisible(false);
        s.setMinimumHeight(dp(c, 48));
        s.setContentDescription("");
        return s;
    }

    static int withAlpha(int color, int alpha) {
        return ((alpha & 0xFF) << 24) | (color & 0x00FFFFFF);
    }

    static boolean isDark(int color) {
        double luminance = 0.2126 * Color.red(color) / 255.0
                + 0.7152 * Color.green(color) / 255.0
                + 0.0722 * Color.blue(color) / 255.0;
        return luminance < 0.5;
    }
}
