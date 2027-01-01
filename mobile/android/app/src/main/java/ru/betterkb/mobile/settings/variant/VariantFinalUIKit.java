package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.HashMap;

import ru.betterkb.mobile.R;

/** Native Material3 widgets styled from the active keyboard palette. */
public final class VariantFinalUIKit {
    public static final int BUTTON_PRIMARY = 0;
    public static final int BUTTON_TONAL = 1;
    public static final int BUTTON_OUTLINED = 2;
    public static final int BUTTON_TEXT = 3;
    public static final int BUTTON_DANGER = 4;
    public static final int BUTTON_DANGER_TEXT = 5;

    private static final HashMap<String, Typeface> TYPEFACES = new HashMap<>();

    public final Context context;
    public final VariantFinalPalette p;

    public VariantFinalUIKit(Context context, VariantFinalPalette palette) {
        this.context = context;
        this.p = palette;
    }

    public int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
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

    public Typeface bold() {
        return assetTypeface(context, "data/fonts/Manrope-Bold.ttf", Typeface.DEFAULT_BOLD);
    }

    public Typeface semibold() {
        return assetTypeface(context, "data/fonts/Manrope-SemiBold.ttf", Typeface.DEFAULT_BOLD);
    }

    public Typeface medium() {
        return assetTypeface(context, "data/fonts/Manrope-Medium.ttf", Typeface.DEFAULT);
    }

    public TextView text(CharSequence value, float sizeSp, int color, Typeface typeface) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        view.setTypeface(typeface);
        view.setIncludeFontPadding(false);
        view.setLineSpacing(0f, 1.12f);
        return view;
    }

    public TextView body(CharSequence value, float sizeSp, int color) {
        return text(value, sizeSp, color, medium());
    }

    public TextView heading(CharSequence value, float sizeSp, int color) {
        TextView view = text(value, sizeSp, color, bold());
        view.setLineSpacing(0f, 1.04f);
        return view;
    }

    public TextView label(CharSequence value, float sizeSp, int color) {
        TextView view = text(value, sizeSp, color, semibold());
        view.setLetterSpacing(0.03f);
        return view;
    }

    public TextView pill(CharSequence value, int bg, int fg) {
        TextView view = text(value, 12f, fg, semibold());
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setPadding(dp(10f), dp(5f), dp(10f), dp(5f));
        view.setBackground(rounded(bg, 999f));
        return view;
    }

    public GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    public GradientDrawable roundedStroke(int color, int strokeColor, float strokeDp, float radiusDp) {
        GradientDrawable drawable = rounded(color, radiusDp);
        if (strokeDp > 0f) drawable.setStroke(dp(strokeDp), strokeColor);
        return drawable;
    }

    public GradientDrawable dashed(int fill, int strokeColor, float radiusDp) {
        GradientDrawable drawable = rounded(fill, radiusDp);
        drawable.setStroke(dp(1f), strokeColor, dp(5f), dp(4f));
        return drawable;
    }

    public GradientDrawable circle(int color, int strokeColor, float strokeDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        if (strokeDp > 0f) drawable.setStroke(dp(strokeDp), strokeColor);
        return drawable;
    }

    public Drawable ripple(Drawable content, int color) {
        return new RippleDrawable(ColorStateList.valueOf(color), content, null);
    }

    public Drawable rowRipple() {
        return ripple(new ColorDrawable(Color.TRANSPARENT), p.withAlpha(p.ink, 0x16));
    }

    public LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public LinearLayout row() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    public View spacer(float heightDp) {
        View view = new View(context);
        view.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)));
        return view;
    }

    public MaterialCardView card() {
        return card(p.card, p.line, 20f);
    }

    public MaterialCardView card(int bg, int stroke, float radiusDp) {
        MaterialCardView card = new MaterialCardView(context);
        card.setCardBackgroundColor(bg);
        card.setRadius(dp(radiusDp));
        card.setCardElevation(0f);
        card.setStrokeWidth(stroke == 0 ? 0 : dp(1f));
        if (stroke != 0) card.setStrokeColor(stroke);
        card.setUseCompatPadding(false);
        return card;
    }

    public MaterialCardView clickableCard(int bg, int stroke, float radiusDp,
            View.OnClickListener listener) {
        MaterialCardView card = card(bg, stroke, radiusDp);
        card.setClickable(true);
        card.setFocusable(true);
        card.setRippleColor(ColorStateList.valueOf(p.withAlpha(p.ink, 0x1C)));
        card.setOnClickListener(listener);
        return card;
    }

    public MaterialCardView clickableCard(View.OnClickListener listener) {
        return clickableCard(p.card, p.line, 20f, listener);
    }

    public MaterialButton button(CharSequence text, int style) {
        int bg;
        int fg;
        int stroke = 0;
        switch (style) {
            case BUTTON_TONAL:
                bg = p.accentSoft;
                fg = p.accentText;
                break;
            case BUTTON_OUTLINED:
                bg = p.card;
                fg = p.ink;
                stroke = p.lineStrong;
                break;
            case BUTTON_TEXT:
                bg = Color.TRANSPARENT;
                fg = p.accentText;
                break;
            case BUTTON_DANGER:
                bg = p.warn;
                fg = VariantFinalPalette.readableColor(p.warn, p.card,
                        p.dark ? 0xFF1A0808 : 0xFFFFFFFF, 4.5);
                break;
            case BUTTON_DANGER_TEXT:
                bg = Color.TRANSPARENT;
                fg = p.warn;
                break;
            case BUTTON_PRIMARY:
            default:
                bg = p.accent;
                fg = p.onAccent;
                break;
        }
        MaterialButton button = new MaterialButton(context);
        button.setText(text);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        button.setTypeface(semibold());
        button.setTextColor(fg);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        button.setBackgroundTintList(ColorStateList.valueOf(bg));
        button.setCornerRadius(dp(style == BUTTON_TEXT || style == BUTTON_DANGER_TEXT ? 14f : 18f));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setMinimumHeight(dp(48f));
        button.setMinimumWidth(0);
        button.setPadding(dp(style == BUTTON_TEXT || style == BUTTON_DANGER_TEXT ? 10f : 16f),
                dp(10f), dp(style == BUTTON_TEXT || style == BUTTON_DANGER_TEXT ? 10f : 16f),
                dp(10f));
        button.setRippleColor(ColorStateList.valueOf(p.withAlpha(
                style == BUTTON_PRIMARY || style == BUTTON_DANGER ? fg : p.accent, 0x33)));
        button.setElevation(0f);
        if (stroke != 0) {
            button.setStrokeColor(ColorStateList.valueOf(stroke));
            button.setStrokeWidth(dp(1f));
        } else {
            button.setStrokeWidth(0);
        }
        return button;
    }

    public MaterialButton iconButton(int iconRes, String contentDescription, int style,
            View.OnClickListener listener) {
        MaterialButton button = button("", style);
        button.setIconResource(iconRes);
        int fg = style == BUTTON_PRIMARY ? p.onAccent : p.ink;
        button.setIconTint(ColorStateList.valueOf(fg));
        button.setIconSize(dp(22f));
        button.setIconPadding(0);
        button.setPadding(dp(12f), dp(12f), dp(12f), dp(12f));
        button.setMinimumWidth(dp(48f));
        button.setMinimumHeight(dp(48f));
        button.setContentDescription(contentDescription);
        button.setOnClickListener(listener);
        return button;
    }

    public MaterialSwitch switchView() {
        MaterialSwitch sw = new MaterialSwitch(context);
        ColorStateList track = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{p.accent, p.switchTrackOff});
        ColorStateList thumb = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{p.switchThumbOn, p.switchThumbOff});
        sw.setTrackTintList(track);
        sw.setThumbTintList(thumb);
        sw.setMinimumWidth(dp(52f));
        sw.setMinimumHeight(dp(48f));
        return sw;
    }

    public interface ToggleListener {
        boolean onToggle(boolean checked);
    }

    public LinearLayout switchRow(CharSequence title, CharSequence sub, boolean checked,
            ToggleListener listener) {
        LinearLayout row = row();
        row.setMinimumHeight(dp(64f));
        row.setPadding(dp(16f), dp(10f), dp(12f), dp(10f));
        row.setBackground(rowRipple());
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout texts = column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(heading(title, 15.5f, p.ink));
        if (sub != null && sub.length() > 0) {
            TextView subView = body(sub, 12.5f, p.muted);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(2f);
            texts.addView(subView, subLp);
        }
        row.addView(texts);
        MaterialSwitch sw = switchView();
        sw.setChecked(checked);
        sw.setContentDescription(title);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.leftMargin = dp(10f);
        row.addView(sw, swLp);
        final boolean[] applying = {false};
        sw.setOnCheckedChangeListener((button, isChecked) -> {
            if (applying[0]) return;
            if (listener != null && !listener.onToggle(isChecked)) {
                applying[0] = true;
                sw.setChecked(!isChecked);
                applying[0] = false;
            }
        });
        row.setOnClickListener(v -> sw.toggle());
        return row;
    }

    public View divider() {
        View divider = new View(context);
        divider.setBackgroundColor(p.line);
        return divider;
    }

    public void addDivider(LinearLayout parent, float leftMarginDp) {
        View divider = divider();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
        lp.leftMargin = dp(leftMarginDp);
        parent.addView(divider, lp);
    }

    public TextInputLayout input(String hint, int inputType, int imeOptions, boolean clearEnd) {
        TextInputLayout layout = new TextInputLayout(context);
        layout.setHint(hint);
        layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        layout.setBoxBackgroundColor(p.input);
        layout.setBoxStrokeColorStateList(new ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{p.accent, p.line}));
        layout.setBoxStrokeWidth(dp(1f));
        layout.setBoxStrokeWidthFocused(dp(2f));
        layout.setBoxCornerRadii(dp(14f), dp(14f), dp(14f), dp(14f));
        layout.setHintTextColor(ColorStateList.valueOf(p.muted));
        layout.setErrorTextColor(ColorStateList.valueOf(p.warn));
        layout.setEndIconTintList(ColorStateList.valueOf(p.muted));
        layout.setEndIconMode(clearEnd ? TextInputLayout.END_ICON_CLEAR_TEXT
                : TextInputLayout.END_ICON_NONE);
        TextInputEditText edit = new TextInputEditText(context);
        edit.setInputType(inputType);
        edit.setImeOptions(imeOptions);
        edit.setTextColor(p.ink);
        edit.setHintTextColor(p.faint);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        edit.setTypeface(medium());
        if ((inputType & android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0) {
            edit.setSingleLine(true);
        }
        edit.setBackground(null);
        edit.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        edit.setMinHeight(dp(56f));
        edit.setPadding(dp(14f), dp(11f), dp(clearEnd ? 46f : 14f), dp(11f));
        layout.setMinimumHeight(dp(56f));
        layout.addView(edit, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return layout;
    }

    /** Applies horizontal padding for start/end icons so text never touches the outline. */
    public void applyInputPadding(TextInputLayout layout, boolean startIcon, boolean endIcon) {
        if (layout == null) return;
        EditText edit = layout.getEditText();
        if (edit == null) return;
        edit.setPadding(dp(startIcon ? 46f : 14f), dp(11f),
                dp(endIcon ? 46f : 14f), dp(11f));
    }

    /** Keeps BottomSheetDialog system bars in the active dark/light palette. */
    public static void styleBottomSheetWindow(BottomSheetDialog dialog, VariantFinalPalette p) {
        if (dialog == null || p == null) return;
        Window window = dialog.getWindow();
        if (window == null) return;
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(p.card);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setNavigationBarContrastEnforced(false);
            window.setStatusBarContrastEnforced(false);
        }
        int flags = window.getDecorView().getSystemUiVisibility();
        int lightNav = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        int lightStatus = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (p.dark) flags &= ~(lightNav | lightStatus);
        else flags |= lightNav | lightStatus;
        window.getDecorView().setSystemUiVisibility(flags);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.view.WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                int mask = android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                        | android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
                controller.setSystemBarsAppearance(p.dark ? 0 : mask, mask);
            }
        }
    }

    public MaterialToolbar toolbar(CharSequence title, CharSequence subtitle, boolean navBack,
            View.OnClickListener navListener) {
        MaterialToolbar toolbar = new MaterialToolbar(context);
        toolbar.setBackgroundColor(p.bg);
        toolbar.setTitle(title);
        toolbar.setTitleTextColor(p.ink);
        toolbar.setTitleTextAppearance(context, R.style.variant_final_toolbar_title);
        if (subtitle != null && !subtitle.toString().isEmpty()) {
            toolbar.setSubtitle(subtitle);
            toolbar.setSubtitleTextColor(p.muted);
            toolbar.setSubtitleTextAppearance(context, R.style.variant_final_toolbar_subtitle);
        }
        toolbar.setNavigationIconTint(p.ink);
        toolbar.setElevation(0f);
        toolbar.setMinimumHeight(dp(64f));
        if (navBack) {
            toolbar.setNavigationIcon(R.drawable.variant_final_ic_back);
            toolbar.setNavigationContentDescription(R.string.variant_final_back);
            toolbar.setNavigationOnClickListener(navListener);
        }
        return toolbar;
    }

    public void addToolbarAction(MaterialToolbar toolbar, int iconRes, String contentDescription,
            Runnable action) {
        Drawable drawable = ContextCompat.getDrawable(context, iconRes);
        if (drawable != null) {
            drawable = drawable.mutate();
            drawable.setTint(p.ink);
        }
        MenuItem item = toolbar.getMenu().add(0, View.generateViewId(), 0, contentDescription);
        item.setIcon(drawable);
        item.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        final int id = item.getItemId();
        toolbar.setOnMenuItemClickListener(menuItem -> {
            if (menuItem.getItemId() == id) {
                action.run();
                return true;
            }
            return false;
        });
    }

    public Slider slider(float from, float to, float step, float value) {
        Slider slider = new Slider(context);
        slider.setValueFrom(from);
        slider.setValueTo(to);
        slider.setStepSize(step);
        slider.setValue(value);
        slider.setThumbTintList(ColorStateList.valueOf(p.accent));
        slider.setTrackActiveTintList(ColorStateList.valueOf(p.accent));
        slider.setTrackInactiveTintList(ColorStateList.valueOf(p.line));
        slider.setHaloTintList(ColorStateList.valueOf(p.withAlpha(p.accent, 0x33)));
        slider.setTickActiveTintList(ColorStateList.valueOf(p.accent));
        slider.setTickInactiveTintList(ColorStateList.valueOf(p.line));
        slider.setTickVisible(false);
        slider.setThumbRadius(dp(10f));
        slider.setTrackHeight(dp(6f));
        slider.setHaloRadius(dp(20f));
        slider.setMinimumHeight(dp(48f));
        slider.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return slider;
    }

    public interface OnPick {
        void onPick(int index);
    }

    public Segment segment(String[] labels, int selected, OnPick pick) {
        return new Segment(context, labels, selected, pick, this);
    }

    /** Native MaterialButtonToggleGroup with palette-driven checked colors. */
    public static final class Segment extends MaterialButtonToggleGroup {
        public interface Pick {
            void onPick(int index);
        }

        private final VariantFinalUIKit ui;
        private final MaterialButton[] buttons;
        private final int[] ids;
        private final OnPick pick;
        private boolean suppress;
        private int selected;

        Segment(Context context, String[] labels, int selected, OnPick pick, VariantFinalUIKit ui) {
            super(context);
            this.ui = ui;
            this.pick = pick;
            this.selected = Math.max(0, Math.min(labels.length - 1, selected));
            setSingleSelection(true);
            setSelectionRequired(true);
            setBackgroundColor(Color.TRANSPARENT);
            buttons = new MaterialButton[labels.length];
            ids = new int[labels.length];
            VariantFinalPalette p = ui.p;
            ColorStateList bg = new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{p.accent, p.card});
            ColorStateList fg = new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{p.onAccent, p.ink});
            ColorStateList stroke = new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{p.accent, p.line});
            for (int i = 0; i < labels.length; i++) {
                final int index = i;
                MaterialButton button = new MaterialButton(context);
                button.setId(View.generateViewId());
                ids[i] = button.getId();
                button.setText(labels[i]);
                button.setAllCaps(false);
                button.setCheckable(true);
                button.setSingleLine(false);
                button.setMaxLines(2);
                button.setGravity(Gravity.CENTER);
                button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                button.setTypeface(ui.semibold());
                button.setTextColor(fg);
                button.setBackgroundTintList(bg);
                button.setStrokeColor(stroke);
                button.setStrokeWidth(ui.dp(1f));
                button.setCornerRadius(ui.dp(14f));
                button.setInsetTop(0);
                button.setInsetBottom(0);
                button.setMinimumHeight(0);
                button.setMinimumWidth(0);
                button.setPadding(ui.dp(4f), ui.dp(6f), ui.dp(4f), ui.dp(6f));
                button.setRippleColor(ColorStateList.valueOf(ui.p.withAlpha(p.accent, 0x33)));
                button.setElevation(0f);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ui.dp(46f), 1f);
                if (i > 0) lp.leftMargin = ui.dp(4f);
                button.setLayoutParams(lp);
                buttons[i] = button;
                addView(button, lp);
            }
            suppress = true;
            check(ids[this.selected]);
            suppress = false;
            addOnButtonCheckedListener((group, checkedId, isChecked) -> {
                if (suppress || !isChecked) return;
                int idx = indexOf(checkedId);
                if (idx < 0) return;
                Segment.this.selected = idx;
                if (this.pick != null) this.pick.onPick(idx);
            });
        }

        public void setSelectedIndex(int index) {
            if (index < 0 || index >= ids.length) return;
            selected = index;
            suppress = true;
            check(ids[index]);
            suppress = false;
        }

        public int getSelectedIndex() {
            return selected;
        }

        private int indexOf(int id) {
            for (int i = 0; i < ids.length; i++) {
                if (ids[i] == id) return i;
            }
            return -1;
        }
    }
}
