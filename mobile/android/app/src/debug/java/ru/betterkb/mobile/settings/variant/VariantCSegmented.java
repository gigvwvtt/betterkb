package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

/** Compact segmented pill control used for modes, language and layout choices. */
public final class VariantCSegmented extends LinearLayout {
    private final String[] values;
    private final TextView[] pills;
    private final Consumer<String> listener;
    private String selected;

    public VariantCSegmented(Context context, String[] labels, String[] values,
            String current, Consumer<String> listener) {
        super(context);
        this.values = values.clone();
        this.listener = listener;
        this.selected = normalize(current);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackground(VariantCPalette.round(context, VariantCPalette.SOFT_BG, 15f));
        int pad = VariantCPalette.dp(context, 3f);
        setPadding(pad, pad, pad, pad);
        setMinimumHeight(VariantCPalette.dp(context, 48f));
        pills = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final String value = values[i];
            TextView pill = new TextView(context);
            pill.setText(labels[i]);
            pill.setTextSize(12f);
            pill.setTypeface(VariantCPalette.typeface(context, 1));
            pill.setGravity(Gravity.CENTER);
            pill.setSingleLine(true);
            pill.setEllipsize(android.text.TextUtils.TruncateAt.END);
            pill.setMinHeight(VariantCPalette.dp(context, 40f));
            pill.setPadding(VariantCPalette.dp(context, 4f), 0,
                    VariantCPalette.dp(context, 4f), 0);
            pill.setClickable(true);
            pill.setFocusable(true);
            pill.setContentDescription(labels[i]);
            pill.setOnClickListener(v -> select(value, true));
            LayoutParams lp = new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            pill.setLayoutParams(lp);
            addView(pill);
            pills[i] = pill;
        }
        applyStyles();
    }

    private String normalize(String value) {
        if (value == null) return null;
        for (String v : values) {
            if (v.equals(value)) return value;
        }
        return null;
    }

    public String value() {
        return selected;
    }

    public void setValue(String value) {
        selected = normalize(value);
        applyStyles();
    }

    private void select(String value, boolean notify) {
        if (value == null || value.equals(selected)) return;
        selected = value;
        applyStyles();
        if (notify && listener != null) listener.accept(value);
    }

    private void applyStyles() {
        Context context = getContext();
        for (int i = 0; i < pills.length; i++) {
            boolean on = values[i].equals(selected);
            TextView pill = pills[i];
            pill.setSelected(on);
            if (on) {
                pill.setBackground(VariantCPalette.round(context, VariantCPalette.INK, 12f));
                pill.setTextColor(VariantCPalette.CREAM);
                pill.setTypeface(VariantCPalette.typeface(context, 1), Typeface.BOLD);
            } else {
                pill.setBackground(null);
                pill.setTextColor(VariantCPalette.MUTED);
                pill.setTypeface(VariantCPalette.typeface(context, 0), Typeface.NORMAL);
            }
        }
    }
}
