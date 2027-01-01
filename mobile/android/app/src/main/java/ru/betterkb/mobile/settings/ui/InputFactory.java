package ru.betterkb.mobile.settings.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import ru.betterkb.mobile.settings.theme.SettingsPalette;

/** Outlined text input factory with palette-aware states. */
final class InputFactory {
    private final Context context;
    private final SettingsPalette p;
    private final SettingsUiKit ui;
    private final DrawableFactory drawables;

    InputFactory(Context context, SettingsPalette p, SettingsUiKit ui, DrawableFactory drawables) {
        this.context = context;
        this.p = p;
        this.ui = ui;
        this.drawables = drawables;
    }

    TextInputLayout input(String hint, int inputType, int imeOptions, boolean clearEnd) {
        TextInputLayout layout = new TextInputLayout(context);
        layout.setHint(hint);
        layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        layout.setBoxBackgroundColor(p.input);
        layout.setBoxStrokeColorStateList(drawables.checkedStates(p.accent, p.line));
        layout.setBoxStrokeWidth(ui.dp(1f));
        layout.setBoxStrokeWidthFocused(ui.dp(2f));
        layout.setBoxCornerRadii(ui.dp(14f), ui.dp(14f), ui.dp(14f), ui.dp(14f));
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
        edit.setTypeface(ui.medium());
        if ((inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0) {
            edit.setSingleLine(true);
        }
        edit.setBackground(null);
        edit.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        edit.setMinHeight(ui.dp(56f));
        edit.setPadding(ui.dp(14f), ui.dp(11f), ui.dp(clearEnd ? 46f : 14f), ui.dp(11f));
        layout.setMinimumHeight(ui.dp(56f));
        layout.addView(edit, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return layout;
    }

    void applyInputPadding(TextInputLayout layout, boolean startIcon, boolean endIcon) {
        if (layout == null) return;
        EditText edit = layout.getEditText();
        if (edit == null) return;
        edit.setPadding(ui.dp(startIcon ? 46f : 14f), ui.dp(11f),
                ui.dp(endIcon ? 46f : 14f), ui.dp(11f));
    }
}
