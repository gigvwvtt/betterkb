package ru.betterkb.mobile.settings;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import ru.betterkb.mobile.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Ordering/enabling dialog and labels for the keyboard quick actions. */
public final class QuickActionsDialog {
    private QuickActionsDialog() {}

    public static String summary(Context context, List<String> actions) {
        if (actions == null || actions.isEmpty()) {
            return context.getString(R.string.quick_actions_empty);
        }
        StringBuilder out = new StringBuilder();
        for (String action : actions) {
            if (out.length() > 0) out.append(", ");
            out.append(context.getString(quickActionLabelRes(action)));
        }
        return out.toString();
    }

    static int quickActionLabelRes(String action) {
        switch (action) {
            case "clipboard": return R.string.action_clipboard;
            case "editor": return R.string.action_editor;
            case "launcher": return R.string.action_launcher;
            case "themes": return R.string.action_themes;
            case "settings":
            default: return R.string.action_settings;
        }
    }

    static void show(Context context, Runnable onChanged) {
        List<String> saved = QuickActionsPrefs.load(context);
        final Set<String> enabled = new LinkedHashSet<>(saved);
        final List<String> order = new ArrayList<>(saved);
        for (String action : QuickActionsPrefs.ACTIONS) {
            if (!order.contains(action)) order.add(action);
        }
        final LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(context, 8), dp(context, 4), dp(context, 8), dp(context, 4));
        final Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            list.removeAllViews();
            for (int i = 0; i < order.size(); i++) {
                final String action = order.get(i);
                final int index = i;
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(context, 4), 0, dp(context, 4));

                CheckBox check = new CheckBox(context);
                check.setChecked(enabled.contains(action));
                check.setOnCheckedChangeListener((button, isChecked) -> {
                    if (isChecked) enabled.add(action);
                    else enabled.remove(action);
                    save(context, order, enabled, onChanged);
                });
                row.addView(check);

                TextView label = new TextView(context);
                label.setText(quickActionLabelRes(action));
                label.setTextSize(16f);
                label.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(label);

                Button up = arrowButton(context, "↑",
                        context.getString(R.string.quick_actions_move_up));
                up.setEnabled(index > 0);
                up.setAlpha(index > 0 ? 1f : 0.35f);
                up.setOnClickListener(v -> {
                    int at = order.indexOf(action);
                    if (at > 0) {
                        Collections.swap(order, at, at - 1);
                        save(context, order, enabled, onChanged);
                        refresh[0].run();
                    }
                });
                row.addView(up);

                Button down = arrowButton(context, "↓",
                        context.getString(R.string.quick_actions_move_down));
                down.setEnabled(index < order.size() - 1);
                down.setAlpha(index < order.size() - 1 ? 1f : 0.35f);
                down.setOnClickListener(v -> {
                    int at = order.indexOf(action);
                    if (at >= 0 && at < order.size() - 1) {
                        Collections.swap(order, at, at + 1);
                        save(context, order, enabled, onChanged);
                        refresh[0].run();
                    }
                });
                row.addView(down);

                list.addView(row);
            }
        };
        refresh[0].run();
        ScrollView scroll = new ScrollView(context);
        scroll.addView(list);
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.quick_actions_title)
                .setView(scroll)
                .setPositiveButton(R.string.quick_actions_done, null)
                .show();
    }

    private static void save(Context context, List<String> order, Set<String> enabled,
                             Runnable onChanged) {
        List<String> saved = new ArrayList<>();
        for (String action : order) {
            if (enabled.contains(action)) saved.add(action);
        }
        QuickActionsPrefs.save(context, saved);
        if (onChanged != null) onChanged.run();
    }

    private static Button arrowButton(Context context, String symbol, String description) {
        Button button = new Button(context);
        button.setText(symbol);
        button.setContentDescription(description);
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setTextSize(18f);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4));
        button.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return button;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
