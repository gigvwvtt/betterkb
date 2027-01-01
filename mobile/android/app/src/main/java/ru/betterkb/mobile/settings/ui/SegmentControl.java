package ru.betterkb.mobile.settings.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

import ru.betterkb.mobile.settings.theme.SettingsPalette;

/** Native MaterialButtonToggleGroup with palette-driven checked colors. */
public final class SegmentControl extends MaterialButtonToggleGroup {
    public interface Pick {
        void onPick(int index);
    }

    private final SettingsUiKit ui;
    private final MaterialButton[] buttons;
    private final int[] ids;
    private final SettingsUiKit.OnPick pick;
    private boolean suppress;
    private int selected;

    SegmentControl(Context context, String[] labels, int selected, SettingsUiKit.OnPick pick,
            SettingsUiKit ui) {
        super(context);
        this.ui = ui;
        this.pick = pick;
        this.selected = Math.max(0, Math.min(labels.length - 1, selected));
        setSingleSelection(true);
        setSelectionRequired(true);
        setBackgroundColor(Color.TRANSPARENT);
        buttons = new MaterialButton[labels.length];
        ids = new int[labels.length];
        SettingsPalette p = ui.p;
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
            SegmentControl.this.selected = idx;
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
