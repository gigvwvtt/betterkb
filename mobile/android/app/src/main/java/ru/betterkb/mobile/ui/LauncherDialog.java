package ru.betterkb.mobile.ui;

import static ru.betterkb.mobile.ui.DialogChrome.*;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.KeyboardView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Launcher shortcut list and installed-app picker. */
final class LauncherDialog {
    private LauncherDialog() {}

    public static void showLauncher(Context c, KeyboardView kv) {
        Engine e = kv.engine();
        if (e == null || !e.isOpen()) return;
        Engine.Theme t = e.theme();
        int bg = bgColor(t), fg = fgColor(t), ac = accent(t);
        Dialog dialog = new Dialog(c);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) dp(c, 14), (int) dp(c, 12), (int) dp(c, 14), (int) dp(c, 12));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(bg);
        bgd.setCornerRadius(dp(c, 16));
        root.setBackground(bgd);
        TextView title = new TextView(c);
        title.setText(R.string.launcher_title);
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        List<Engine.LauncherApp> apps = new ArrayList<>(e.launcher());
        if (apps.isEmpty()) {
            TextView empty = new TextView(c);
            empty.setText(R.string.launcher_empty);
            empty.setTextColor(fg & 0xAAFFFFFF);
            empty.setPadding(0, (int) dp(c, 8), 0, (int) dp(c, 8));
            root.addView(empty);
        }
        for (Engine.LauncherApp app : apps) {
            TextView row = button(c, "▶  " + app.label, t.buttonBg, readable(t.buttonBg, fg));
            row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.setOnClickListener(v -> {
                Intent intent = new Intent();
                intent.setComponent(ComponentName.unflattenFromString(app.component));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    c.startActivity(intent);
                    dialog.dismiss();
                } catch (Exception ex) {
                    toast(c, c.getString(R.string.launcher_open_failed));
                }
            });
            row.setOnLongClickListener(v -> {
                e.launcherRemove(app.component);
                dialog.dismiss();
                showLauncher(c, kv);
                return true;
            });
            root.addView(row, wrapParams(c, 4));
        }
        LinearLayout actions = new LinearLayout(c);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        TextView add = button(c, c.getString(R.string.launcher_add), ac,
                readable(ac, 0xFFFFFFFF));
        add.setOnClickListener(v -> {
            dialog.dismiss();
            showAppPicker(c, kv);
        });
        actions.addView(add, wrapParams(c, 8));
        TextView close = button(c, c.getString(R.string.dialog_close), t.buttonBg,
                readable(t.buttonBg, fg));
        close.setOnClickListener(v -> dialog.dismiss());
        actions.addView(close, wrapParams(c, 8));
        root.addView(actions);
        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }

    private static void showAppPicker(Context c, KeyboardView kv) {
        Engine e = kv.engine();
        if (e == null) return;
        PackageManager pm = c.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
        Collections.sort(list, Comparator.comparing(ri -> String.valueOf(ri.loadLabel(pm)).toLowerCase()));
        List<String> labels = new ArrayList<>();
        List<String> components = new ArrayList<>();
        for (ResolveInfo ri : list) {
            String pkg = ri.activityInfo.packageName;
            String cls = ri.activityInfo.name;
            String comp = pkg + "/" + cls;
            boolean already = false;
            for (Engine.LauncherApp a : e.launcher()) {
                if (a.component.equals(comp)) { already = true; break; }
            }
            if (already) continue;
            labels.add(String.valueOf(ri.loadLabel(pm)));
            components.add(comp);
            if (labels.size() >= 80) break;
        }
        if (labels.isEmpty()) {
            toast(c, c.getString(R.string.launcher_no_apps));
            return;
        }
        AlertDialog.Builder b = new AlertDialog.Builder(c);
        b.setTitle(R.string.launcher_pick_title);
        b.setItems(labels.toArray(new String[0]), (d, which) -> {
            boolean ok = e.launcherAdd(components.get(which), labels.get(which), false);
            if (!ok) toast(c, c.getString(R.string.launcher_limit));
            showLauncher(c, kv);
        });
        b.setNegativeButton(R.string.action_cancel, null);
        showDialog(b.create(), c, kv);
    }
}
