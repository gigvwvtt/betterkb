package ru.betterkb.mobile.ui;

import static ru.betterkb.mobile.ui.DialogChrome.*;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Theme picker dialog with searchable preview grid. */
final class ThemePickerDialog {
    private ThemePickerDialog() {}

    public static void showThemes(Context c, KeyboardView kv) {
        Engine e = kv.engine();
        if (e == null || !e.isOpen()) return;
        List<Engine.Theme> list = e.themes();
        if (list.isEmpty()) {
            toast(c, c.getString(R.string.themes_not_loaded));
            return;
        }
        final Engine.Theme active = e.theme();
        final String current = active.key;
        final int bg = bgColor(active), fg = fgColor(active);
        final List<Engine.Theme> all = new ArrayList<>(list);
        Collections.sort(all, Comparator.comparing(th -> th.name == null ? "" : th.name.toLowerCase()));
        final List<Engine.Theme> filtered = new ArrayList<>(all);

        Dialog dialog = new Dialog(c);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) dp(c, 10);
        root.setPadding(pad, pad, pad, pad);
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(bg);
        bgd.setCornerRadius(dp(c, 16));
        root.setBackground(bgd);

        TextView title = new TextView(c);
        title.setText(c.getString(R.string.themes_title, all.size()));
        title.setTextColor(fg);
        title.setTextSize(16f);
        title.setPadding((int) dp(c, 4), (int) dp(c, 2), (int) dp(c, 4), (int) dp(c, 6));
        root.addView(title);

        EditText search = new EditText(c);
        search.setHint(R.string.theme_search_hint);
        search.setTextColor(fg);
        search.setHintTextColor((fg & 0x00FFFFFF) | 0x80000000);
        search.setSingleLine(true);
        root.addView(search);

        GridView grid = new GridView(c);
        grid.setNumColumns(3);
        grid.setHorizontalSpacing((int) dp(c, 4));
        grid.setVerticalSpacing((int) dp(c, 6));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(c, 330));
        grid.setLayoutParams(glp);
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return filtered.size(); }
            @Override public Object getItem(int position) { return filtered.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                Engine.Theme th = filtered.get(position);
                boolean darkPreview = ThemeRoles.isDarkSurface(
                        th.bg1, th.dark, th.companionIsDark);
                int previewSurface = ThemeRoles.surfaceColor(th.bg1, th.bg2, darkPreview);
                int stop2 = ThemeRoles.gradientStop(th.bg2, previewSurface, previewSurface);
                int stop3 = ThemeRoles.gradientStop(th.bg3, stop2, stop2);
                LinearLayout box = new LinearLayout(c);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setPadding((int) dp(c, 2), (int) dp(c, 2), (int) dp(c, 2), (int) dp(c, 2));
                FrameLayout preview = new FrameLayout(c);
                GradientDrawable grad = new GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{previewSurface, stop2, stop3});
                grad.setCornerRadius(dp(c, 8));
                preview.setBackground(grad);
                int keyFill = ThemeRoles.keycapColor(
                        th.keyBg, previewSurface, th.keyFg, darkPreview);
                int keyFallback = darkPreview ? 0xFFFFFFFF : 0xFF111827;
                int keyText = ThemeRoles.readable(keyFill,
                        (th.keyFg >>> 24) != 0 ? th.keyFg : keyFallback);
                TextView mockKey = new TextView(c);
                mockKey.setText("A");
                mockKey.setTextSize(14f);
                mockKey.setGravity(Gravity.CENTER);
                mockKey.setTextColor(keyText);
                GradientDrawable keyBg = new GradientDrawable();
                keyBg.setColor(keyFill);
                keyBg.setCornerRadius(dp(c, 5));
                mockKey.setBackground(keyBg);
                FrameLayout.LayoutParams klp = new FrameLayout.LayoutParams((int) dp(c, 26), (int) dp(c, 26));
                klp.gravity = Gravity.CENTER;
                preview.addView(mockKey, klp);
                box.addView(preview, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(c, 42)));
                TextView name = new TextView(c);
                name.setText((th.key.equals(current) ? "★ " : "") + th.name);
                name.setTextColor(fg);
                name.setTextSize(11f);
                name.setGravity(Gravity.CENTER);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);
                name.setPadding(0, (int) dp(c, 3), 0, 0);
                box.addView(name);
                return box;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, position, id) -> {
            if (position < 0 || position >= filtered.size()) return;
            Engine.Theme th = filtered.get(position);
            dialog.dismiss();
            if (kv.setTheme(th.key)) {
                toast(c, c.getString(R.string.theme_applied, th.name));
            }
        });
        root.addView(grid);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                String q = s == null ? "" : s.toString().trim().toLowerCase();
                filtered.clear();
                for (Engine.Theme th : all) {
                    if (q.isEmpty()
                            || (th.name != null && th.name.toLowerCase().contains(q))
                            || (th.key != null && th.key.toLowerCase().contains(q))) {
                        filtered.add(th);
                    }
                }
                adapter.notifyDataSetChanged();
            }
        });
        dialog.setContentView(root);
        styleDialog(dialog, active);
        showDialog(dialog, c, kv);
    }
}
