package ru.betterkb.mobile.settings.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.theme.SettingsPalette;

/** Native Material3 widget facade styled from the active keyboard palette. */
public final class SettingsUiKit {
    public static final int BUTTON_PRIMARY = 0;
    public static final int BUTTON_TONAL = 1;
    public static final int BUTTON_OUTLINED = 2;
    public static final int BUTTON_TEXT = 3;
    public static final int BUTTON_DANGER = 4;
    public static final int BUTTON_DANGER_TEXT = 5;

    public final Context context;
    public final SettingsPalette p;
    private final DrawableFactory drawables;
    private final CardFactory cards;
    private final InputFactory inputs;
    private final ControlFactory controls;

    public interface ToggleListener {
        boolean onToggle(boolean checked);
    }

    public interface OnPick {
        void onPick(int index);
    }

    public SettingsUiKit(Context context, SettingsPalette palette) {
        this.context = context;
        this.p = palette;
        this.drawables = new DrawableFactory(context, palette);
        this.cards = new CardFactory(context, palette, this);
        this.inputs = new InputFactory(context, palette, this, drawables);
        this.controls = new ControlFactory(context, palette, this, drawables);
    }

    public int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static Typeface assetTypeface(Context context, String assetPath, Typeface fallback) {
        return TypefaceCache.assetTypeface(context, assetPath, fallback);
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
        return drawables.rounded(color, radiusDp);
    }

    public GradientDrawable roundedStroke(int color, int strokeColor, float strokeDp,
            float radiusDp) {
        return drawables.roundedStroke(color, strokeColor, strokeDp, radiusDp);
    }

    public GradientDrawable dashed(int fill, int strokeColor, float radiusDp) {
        return drawables.dashed(fill, strokeColor, radiusDp);
    }

    public GradientDrawable circle(int color, int strokeColor, float strokeDp) {
        return drawables.circle(color, strokeColor, strokeDp);
    }

    public Drawable ripple(Drawable content, int color) {
        return drawables.ripple(content, color);
    }

    public Drawable rowRipple() {
        return drawables.rowRipple();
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
        return cards.card();
    }

    public MaterialCardView card(int bg, int stroke, float radiusDp) {
        return cards.card(bg, stroke, radiusDp);
    }

    public MaterialCardView clickableCard(int bg, int stroke, float radiusDp,
            View.OnClickListener listener) {
        return cards.clickableCard(bg, stroke, radiusDp, listener);
    }

    public MaterialCardView clickableCard(View.OnClickListener listener) {
        return cards.clickableCard(listener);
    }

    public MaterialButton button(CharSequence text, int style) {
        return controls.button(text, style);
    }

    public MaterialButton iconButton(int iconRes, String contentDescription, int style,
            View.OnClickListener listener) {
        return controls.iconButton(iconRes, contentDescription, style, listener);
    }

    public MaterialSwitch switchView() {
        return controls.switchView();
    }

    public LinearLayout switchRow(CharSequence title, CharSequence sub, boolean checked,
            ToggleListener listener) {
        return controls.switchRow(title, sub, checked, listener);
    }

    public View divider() {
        return controls.divider();
    }

    public void addDivider(LinearLayout parent, float leftMarginDp) {
        controls.addDivider(parent, leftMarginDp);
    }

    public Slider slider(float from, float to, float step, float value) {
        return controls.slider(from, to, step, value);
    }

    public com.google.android.material.textfield.TextInputLayout input(String hint,
            int inputType, int imeOptions, boolean clearEnd) {
        return inputs.input(hint, inputType, imeOptions, clearEnd);
    }

    public void applyInputPadding(com.google.android.material.textfield.TextInputLayout layout,
            boolean startIcon, boolean endIcon) {
        inputs.applyInputPadding(layout, startIcon, endIcon);
    }

    public SegmentControl segment(String[] labels, int selected, OnPick pick) {
        return new SegmentControl(context, labels, selected, pick, this);
    }

    public static void styleBottomSheetWindow(BottomSheetDialog dialog, SettingsPalette p) {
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
}
