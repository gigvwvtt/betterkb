package ru.betterkb.mobile.settings.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

import ru.betterkb.mobile.settings.theme.SettingsPalette;

/** Buttons, switches, dividers and sliders for the settings shell. */
final class ControlFactory {
    private final Context context;
    private final SettingsPalette p;
    private final SettingsUiKit ui;
    private final DrawableFactory drawables;

    ControlFactory(Context context, SettingsPalette p, SettingsUiKit ui,
            DrawableFactory drawables) {
        this.context = context;
        this.p = p;
        this.ui = ui;
        this.drawables = drawables;
    }

    MaterialButton button(CharSequence text, int style) {
        int bg;
        int fg;
        int stroke = 0;
        switch (style) {
            case SettingsUiKit.BUTTON_TONAL:
                bg = p.accentSoft;
                fg = p.accentText;
                break;
            case SettingsUiKit.BUTTON_OUTLINED:
                bg = p.card;
                fg = p.ink;
                stroke = p.lineStrong;
                break;
            case SettingsUiKit.BUTTON_TEXT:
                bg = Color.TRANSPARENT;
                fg = p.accentText;
                break;
            case SettingsUiKit.BUTTON_DANGER:
                bg = p.warn;
                fg = SettingsPalette.readableColor(p.warn, p.card,
                        p.dark ? 0xFF1A0808 : 0xFFFFFFFF, 4.5);
                break;
            case SettingsUiKit.BUTTON_DANGER_TEXT:
                bg = Color.TRANSPARENT;
                fg = p.warn;
                break;
            case SettingsUiKit.BUTTON_PRIMARY:
            default:
                bg = p.accent;
                fg = p.onAccent;
                break;
        }
        MaterialButton button = new MaterialButton(context);
        button.setText(text);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        button.setTypeface(ui.semibold());
        button.setTextColor(fg);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        button.setBackgroundTintList(ColorStateList.valueOf(bg));
        button.setCornerRadius(ui.dp(style == SettingsUiKit.BUTTON_TEXT
                || style == SettingsUiKit.BUTTON_DANGER_TEXT ? 14f : 18f));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setMinimumHeight(ui.dp(48f));
        button.setMinimumWidth(0);
        button.setPadding(ui.dp(style == SettingsUiKit.BUTTON_TEXT
                        || style == SettingsUiKit.BUTTON_DANGER_TEXT ? 10f : 16f),
                ui.dp(10f), ui.dp(style == SettingsUiKit.BUTTON_TEXT
                        || style == SettingsUiKit.BUTTON_DANGER_TEXT ? 10f : 16f),
                ui.dp(10f));
        button.setRippleColor(ColorStateList.valueOf(p.withAlpha(
                style == SettingsUiKit.BUTTON_PRIMARY || style == SettingsUiKit.BUTTON_DANGER
                        ? fg : p.accent, 0x33)));
        button.setElevation(0f);
        if (stroke != 0) {
            button.setStrokeColor(ColorStateList.valueOf(stroke));
            button.setStrokeWidth(ui.dp(1f));
        } else {
            button.setStrokeWidth(0);
        }
        return button;
    }

    MaterialButton iconButton(int iconRes, String contentDescription, int style,
            View.OnClickListener listener) {
        MaterialButton button = button("", style);
        button.setIconResource(iconRes);
        int fg = style == SettingsUiKit.BUTTON_PRIMARY ? p.onAccent : p.ink;
        button.setIconTint(ColorStateList.valueOf(fg));
        button.setIconSize(ui.dp(22f));
        button.setIconPadding(0);
        button.setPadding(ui.dp(12f), ui.dp(12f), ui.dp(12f), ui.dp(12f));
        button.setMinimumWidth(ui.dp(48f));
        button.setMinimumHeight(ui.dp(48f));
        button.setContentDescription(contentDescription);
        button.setOnClickListener(listener);
        return button;
    }

    MaterialSwitch switchView() {
        MaterialSwitch sw = new MaterialSwitch(context);
        ColorStateList track = drawables.checkedStates(p.accent, p.switchTrackOff);
        ColorStateList thumb = drawables.checkedStates(p.switchThumbOn, p.switchThumbOff);
        sw.setTrackTintList(track);
        sw.setThumbTintList(thumb);
        sw.setMinimumWidth(ui.dp(52f));
        sw.setMinimumHeight(ui.dp(48f));
        return sw;
    }

    LinearLayout switchRow(CharSequence title, CharSequence sub, boolean checked,
            SettingsUiKit.ToggleListener listener) {
        LinearLayout row = ui.row();
        row.setMinimumHeight(ui.dp(64f));
        row.setPadding(ui.dp(16f), ui.dp(10f), ui.dp(12f), ui.dp(10f));
        row.setBackground(ui.rowRipple());
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout texts = ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(ui.heading(title, 15.5f, p.ink));
        if (sub != null && sub.length() > 0) {
            TextView subView = ui.body(sub, 12.5f, p.muted);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = ui.dp(2f);
            texts.addView(subView, subLp);
        }
        row.addView(texts);
        MaterialSwitch sw = switchView();
        sw.setChecked(checked);
        sw.setContentDescription(title);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.leftMargin = ui.dp(10f);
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

    View divider() {
        View divider = new View(context);
        divider.setBackgroundColor(p.line);
        return divider;
    }

    void addDivider(LinearLayout parent, float leftMarginDp) {
        View divider = divider();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(1f));
        lp.leftMargin = ui.dp(leftMarginDp);
        parent.addView(divider, lp);
    }

    Slider slider(float from, float to, float step, float value) {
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
        slider.setThumbRadius(ui.dp(10f));
        slider.setTrackHeight(ui.dp(6f));
        slider.setHaloRadius(ui.dp(20f));
        slider.setMinimumHeight(ui.dp(48f));
        slider.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return slider;
    }
}
