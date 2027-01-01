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

import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.AppCompatImageView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;

/** Small native view kit for the debug-only variant A settings surface. */
final class VariantAUi {
    static boolean DARK = false;
    static int PAPER = 0xFFF2EDE2;
    static int PAPER2 = 0xFFFAF6EC;
    static int PAPER3 = 0xFFFFFDF7;
    static int INK = 0xFF171712;
    static int INK2 = 0xFF3D3A31;
    static int MUTED = 0xFF6D685B;
    static int LINE = 0x21171712;
    static int LINE_STRONG = 0x47171712;
    static int STRONG = 0xFF171712;
    static int CREAM = 0xFFFFF8EC;

    static int TEAL = 0xFF118575;
    static int TEAL_SOFT = 0xFFDCEDE7;
    static int TEAL_DEEP = 0xFF0B5F53;
    static int ORANGE = 0xFFD25422;
    static int ORANGE_DEEP = 0xFFB63B15;
    static int ORANGE_SOFT = 0xFFFBE2D6;
    static int BLUE = 0xFF3A63D6;
    static int BLUE_SOFT = 0xFFE3E8FA;
    static int BLUE_DEEP = 0xFF2346A5;
    static int PINK = 0xFFC14577;
    static int PINK_SOFT = 0xFFF6DFE8;
    static int PINK_DEEP = 0xFF7A2148;
    static int OLIVE = 0xFF728727;
    static int OLIVE_SOFT = 0xFFE9EDD5;
    static int OLIVE_DEEP = 0xFF4F5E18;
    static int BROWN = 0xFF98602B;
    static int BROWN_SOFT = 0xFFF1E2D2;
    static int BROWN_DEEP = 0xFF6A3E16;
    static int DANGER = 0xFFD2352B;
    static int DANGER_DEEP = 0xFFA51F18;
    static int DANGER_SOFT = 0xFFFBE0DC;
    static int OK = 0xFF1F8559;
    static int OK_DEEP = 0xFF145F3F;
    static int OK_SOFT = 0xFFDAEEE4;
    static int SHADOW_INK = 0xFF8F8776;
    static int SHADOW_SOFT = 0x22000000;
    static int SHADOW_STRONG = 0x55000000;
    static int SHADOW_PAPER = 0x55000000;
    static int SEGMENT_BG = 0xFFE4DDCF;
    static int TRACK_OFF = 0xFFE0D8C8;
    static final int INK_FIXED_DARK = 0xFF171712;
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

    static void applyTheme(Context c, Engine.Theme theme) {
        if (theme == null) theme = new Engine.Theme();
        VariantATheme.Palette p = VariantATheme.from(theme.bg1, theme.bg2, theme.dark,
                theme.companionIsDark, theme.keyFg, theme.suggestionFg, theme.actionBg,
                theme.actionFg, theme.keyBg, theme.buttonBg, theme.spaceBg, theme.hoverFg);
        DARK = p.dark;
        PAPER = p.paper;
        PAPER2 = p.paper2;
        PAPER3 = p.paper3;
        INK = p.ink;
        INK2 = p.ink2;
        MUTED = p.muted;
        LINE = p.line;
        LINE_STRONG = p.lineStrong;
        STRONG = p.strong;
        CREAM = p.cream;
        SHADOW_INK = p.shadowInk;
        SHADOW_SOFT = p.shadowSoft;
        SHADOW_STRONG = p.shadowStrong;
        SHADOW_PAPER = p.shadowStrong;
        SEGMENT_BG = p.segmentBg;
        TRACK_OFF = p.trackOff;
        TEAL = p.teal;
        TEAL_SOFT = p.tealSoft;
        TEAL_DEEP = p.tealDeep;
        ORANGE = p.orange;
        ORANGE_SOFT = p.orangeSoft;
        ORANGE_DEEP = p.orangeDeep;
        BLUE = p.blue;
        BLUE_SOFT = p.blueSoft;
        BLUE_DEEP = p.blueDeep;
        PINK = p.pink;
        PINK_SOFT = p.pinkSoft;
        PINK_DEEP = p.pinkDeep;
        OLIVE = p.olive;
        OLIVE_SOFT = p.oliveSoft;
        OLIVE_DEEP = p.oliveDeep;
        BROWN = p.brown;
        BROWN_SOFT = p.brownSoft;
        BROWN_DEEP = p.brownDeep;
        DANGER = p.danger;
        DANGER_SOFT = p.dangerSoft;
        DANGER_DEEP = p.dangerDeep;
        OK = p.ok;
        OK_SOFT = p.okSoft;
        OK_DEEP = p.okDeep;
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
        tv.setTextColor(ThemeRoles.readable(bg, fg, ThemeRoles.contrastInk(bg)));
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

    static int sanitizeRipple(int color) {
        if (!DARK || color == 0) return color;
        int alpha = (color >>> 24) & 0xFF;
        double lum = (0.2126 * Color.red(color) + 0.7152 * Color.green(color)
                + 0.0722 * Color.blue(color)) / 255.0;
        if (lum < 0.45) return withAlpha(0xFFFFFFFF, Math.max(alpha, 0x1A));
        return color;
    }

    static Drawable ripple(Context c, int fill, int strokeColor, float strokeDp,
                           float radiusDp, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(sanitizeRipple(rippleColor)),
                roundedStroke(c, fill, strokeColor, strokeDp, radiusDp), null);
    }

    static Drawable ovalRipple(Context c, int fill, int strokeColor, float strokeDp,
                               int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(sanitizeRipple(rippleColor)),
                ovalFill(c, fill, strokeColor, strokeDp), null);
    }

    static Drawable shadowFace(Context c, int fill, int shadow, boolean withShadow,
                               float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable face = roundedStroke(c, fill, strokeColor, strokeDp, radiusDp);
        if (!withShadow) return face;
        int effectiveShadow = DARK ? 0x66000000 : shadow;
        GradientDrawable shadowDrawable = rounded(c, effectiveShadow, radiusDp);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{shadowDrawable, face});
        int shift = Math.max(1, dp(c, 3f));
        layers.setLayerInset(0, 0, shift, 0, 0);
        layers.setLayerInset(1, 0, 0, 0, shift);
        return layers;
    }

    static Drawable shadowCardBackground(Context c, int fill, int shadow, float radiusDp,
                                         float shadowDp, int strokeColor, float strokeDp) {
        int effectiveShadow = DARK ? 0x66000000 : shadow;
        int effectiveStroke = strokeColor;
        if (DARK && strokeColor != 0 && strokeDp > 0f
                && Color.alpha(strokeColor) == 0xFF) {
            double lum = (0.2126 * Color.red(strokeColor)
                    + 0.7152 * Color.green(strokeColor)
                    + 0.0722 * Color.blue(strokeColor)) / 255.0;
            if (lum > 0.45 && strokeColor != INK) effectiveStroke = LINE;
        }
        GradientDrawable face = roundedStroke(c, fill, effectiveStroke, strokeDp, radiusDp);
        GradientDrawable shadowDrawable = rounded(c, effectiveShadow, radiusDp);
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
        b.setBackground(ovalRipple(c, PAPER2, LINE_STRONG, 1.5f, withAlpha(INK, 0x26)));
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
        int thumbOn = ThemeRoles.readable(activeColor, CREAM,
                ThemeRoles.contrastInk(activeColor));
        int thumbOff = ThemeRoles.readable(TRACK_OFF, PAPER3,
                ThemeRoles.contrastInk(TRACK_OFF));
        sw.setTrackTintList(new ColorStateList(states,
                new int[]{activeColor, TRACK_OFF, withAlpha(TRACK_OFF, 0x88)}));
        sw.setThumbTintList(new ColorStateList(states,
                new int[]{thumbOn, thumbOff, withAlpha(thumbOff, 0x99)}));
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
        row.setBackground(ripple(c, Color.TRANSPARENT, 0, 0f, 14f, withAlpha(INK, 0x14)));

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

        private final MaterialButton[] buttons;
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
            setBackground(roundedStroke(c, SEGMENT_BG, withAlpha(INK, 0x22), 1f, 14f));
            buttons = new MaterialButton[labels.length];
            for (int i = 0; i < labels.length; i++) {
                final int index = i;
                MaterialButton b = new MaterialButton(c);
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
                MaterialButton b = buttons[i];
                boolean on = i == selected;
                b.setBackgroundTintList(ColorStateList.valueOf(
                        on ? STRONG : Color.TRANSPARENT));
                b.setRippleColor(ColorStateList.valueOf(on
                        ? ThemeRoles.withAlpha(CREAM, 0x33)
                        : sanitizeRipple(withAlpha(INK, 0x1F))));
                b.setStrokeWidth(0);
                b.setCornerRadius(dp(c, 11f));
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
        b.applyStyle(STRONG, CREAM, SHADOW_INK, true, 0, 0f, 14f);
        return b;
    }

    static VariantATactileButton inkSmallButton(Context c, String label) {
        VariantATactileButton b = new VariantATactileButton(c);
        b.setText(label);
        b.applySmallStyle(STRONG, CREAM, SHADOW_INK, true, 0, 0f, 12f);
        return b;
    }

    static VariantATactileButton paperButton(Context c, String label) {
        VariantATactileButton b = new VariantATactileButton(c);
        b.setText(label);
        b.applySmallStyle(PAPER3, INK, SHADOW_INK, true, LINE, 1f, 12f);
        return b;
    }

    static VariantATactileButton paperFullButton(Context c, String label) {
        VariantATactileButton b = new VariantATactileButton(c);
        b.setText(label);
        b.applyStyle(0xFFFFF8EC, INK_FIXED_DARK, 0x73000000, true, 0, 0f, 14f);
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
        b.applyStyle(DANGER, ThemeRoles.readable(DANGER, Color.WHITE,
                ThemeRoles.contrastInk(DANGER)), DANGER_DEEP, true, 0, 0f, 14f);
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

    static final class InputBox {
        final TextInputLayout box;
        final TextInputEditText edit;

        InputBox(TextInputLayout box, TextInputEditText edit) {
            this.box = box;
            this.edit = edit;
        }

        void setStrokeColor(int color) {
            int focused = DARK ? TEAL : TEAL;
            box.setBoxStrokeColorStateList(new ColorStateList(
                    new int[][]{{android.R.attr.state_focused}, {}}, new int[]{focused, color}));
        }
    }

    static InputBox input(Context c, String hint, int inputType, int imeOptions,
                          int accent, int startIconRes, boolean singleLine) {
        TextInputLayout box = new TextInputLayout(c);
        box.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        box.setBoxBackgroundColor(PAPER3);
        box.setBoxCornerRadii(dpF(c, 14f), dpF(c, 14f), dpF(c, 14f), dpF(c, 14f));
        box.setBoxStrokeWidth(dp(c, 1f));
        box.setBoxStrokeWidthFocused(dp(c, 2f));
        box.setBoxStrokeColorStateList(new ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {}}, new int[]{accent, LINE_STRONG}));
        box.setHintTextColor(ColorStateList.valueOf(MUTED));
        box.setHint(hint);
        box.setPadding(0, 0, 0, 0);
        if (startIconRes != 0) {
            box.setStartIconDrawable(startIconRes);
            box.setStartIconTintList(ColorStateList.valueOf(MUTED));
            box.setStartIconVisible(true);
        }
        TextInputEditText edit = new TextInputEditText(c);
        edit.setTextSize(15f);
        edit.setTextColor(INK);
        edit.setHintTextColor(MUTED);
        edit.setBackground(null);
        edit.setInputType(inputType);
        edit.setImeOptions(imeOptions);
        edit.setSingleLine(singleLine);
        edit.setSelectAllOnFocus(false);
        edit.setPadding(dp(c, 4), dp(c, 10), dp(c, 4), dp(c, 10));
        box.addView(edit, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return new InputBox(box, edit);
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
        s.setTrackInactiveTintList(ColorStateList.valueOf(TRACK_OFF));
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
