package ru.betterkb.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Settings, theme picker, emoji panel, clipboard/editor bars, launcher and dictionary dialogs. */
public final class UiDialogs {
    private UiDialogs() {}

    private static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    private static int bgColor(Engine.Theme t) {
        return t.bg1 | 0xFF000000;
    }

    private static int fgColor(Engine.Theme t) {
        int bg = bgColor(t);
        int preferred = t.keyFg != 0 ? t.keyFg : (t.dark ? 0xFFEDE7F6 : 0xFF1C1B1F);
        return readable(bg, preferred);
    }

    private static int accent(Engine.Theme t) {
        return (t.actionBg | 0xFF000000);
    }

    private static int readable(int bg, int preferred) {
        double l1 = lum(bg);
        double l2 = lum(preferred);
        double hi = Math.max(l1, l2), lo = Math.min(l1, l2);
        if ((hi + 0.05) / (lo + 0.05) >= 2.4) return preferred;
        return l1 > 0.5 ? 0xFF111827 : 0xFFFFFFFF;
    }

    private static double lum(int c) {
        double r = ((c >> 16) & 0xFF) / 255.0;
        double g = ((c >> 8) & 0xFF) / 255.0;
        double b = (c & 0xFF) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static TextView button(Context c, String label, int bg, int fg) {
        TextView v = new TextView(c);
        v.setText(label);
        v.setTextColor(fg);
        v.setTextSize(13.5f);
        v.setGravity(Gravity.CENTER);
        v.setPadding((int) dp(c, 12), (int) dp(c, 8), (int) dp(c, 12), (int) dp(c, 8));
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(dp(c, 10));
        v.setBackground(d);
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    private static LinearLayout.LayoutParams wrapParams(Context c, int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) dp(c, margin);
        lp.rightMargin = (int) dp(c, margin);
        return lp;
    }

    private static void styleDialog(Dialog d, Engine.Theme t) {
        Window w = d.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }
    }

    /**
     * Shows a dialog. Dialogs opened from an IME have no activity token, so
     * attach them to the keyboard window as an attached dialog.
     */
    public static void showDialog(Dialog dialog, Context c, KeyboardView kv) {
        Window w = dialog.getWindow();
        if (w != null && kv != null && !(c instanceof Activity)) {
            android.os.IBinder token = kv.getWindowToken();
            if (token == null) {
                dialog.dismiss();
                return;
            }
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.token = token;
            lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
            // A focusable dialog steals focus from the client editor and the IME
            // window hides; attached dialogs are then hidden with their parent
            // on some OEM window managers. Keep focus on the client unless the
            // dialog itself needs text input.
            if (!containsEditText(w.getDecorView())) {
                lp.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            }
            w.setAttributes(lp);
        }
        try {
            dialog.show();
        } catch (RuntimeException ignored) {
        }
    }

    private static boolean containsEditText(View view) {
        if (view instanceof EditText) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (containsEditText(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    }

    // ---------------------------------------------------------------- settings

    /** Long-press magic key menu: extension entry points without a permanent toolbar. */
    public static void showActions(Context c, KeyboardView kv) {
        Engine e = kv.engine();
        Engine.Theme t = (e != null && e.isOpen()) ? e.theme() : new Engine.Theme();
        int bg = bgColor(t), fg = fgColor(t), btn = t.buttonBg, ac = accent(t);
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
        title.setText(R.string.actions_title);
        title.setTextColor(fg);
        title.setTextSize(15f);
        title.setPadding((int) dp(c, 6), (int) dp(c, 2), (int) dp(c, 6), (int) dp(c, 8));
        root.addView(title);
        List<String[]> items = new ArrayList<>();
        items.add(new String[]{c.getString(R.string.action_clipboard), "clipboard"});
        items.add(new String[]{c.getString(R.string.action_editor), "editor"});
        items.add(new String[]{c.getString(R.string.action_launcher), "launcher"});
        items.add(new String[]{c.getString(R.string.action_themes), "themes"});
        if (e != null && e.isOpen() && e.flag("flag_one_handed")) {
            String current = kv.oneHandedSide();
            items.add(new String[]{("left".equals(current) ? "✓ " : "")
                    + c.getString(R.string.action_one_handed_left), "one_handed_left"});
            items.add(new String[]{("right".equals(current) ? "✓ " : "")
                    + c.getString(R.string.action_one_handed_right), "one_handed_right"});
            items.add(new String[]{("off".equals(current) ? "✓ " : "")
                    + c.getString(R.string.action_one_handed_full), "one_handed_full"});
        }
        if (e != null && e.isOpen() && e.flag("flag_incognito")) {
            items.add(new String[]{c.getString(e.incognito()
                    ? R.string.action_incognito_on : R.string.action_incognito_off), "incognito"});
        }
        items.add(new String[]{c.getString(R.string.action_settings), "settings"});
        for (String[] item : items) {
            final String action = item[1];
            boolean highlight = action.equals("settings")
                    || (action.equals("incognito") && e != null && e.incognito());
            TextView row = button(c, item[0], highlight ? ac : btn,
                    readable(highlight ? ac : btn, fg));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = (int) dp(c, 4);
            row.setOnClickListener(v -> {
                dialog.dismiss();
                if ("one_handed_left".equals(action)) kv.setOneHandedSide("left");
                else if ("one_handed_right".equals(action)) kv.setOneHandedSide("right");
                else if ("one_handed_full".equals(action)) kv.setOneHandedSide("off");
                else if ("incognito".equals(action)) kv.toggleIncognito();
                else kv.openAction(action);
            });
            root.addView(row, lp);
        }
        dialog.setContentView(root);
        showDialog(dialog, c, kv);
    }

    // ------------------------------------------------------------------ themes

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
                LinearLayout box = new LinearLayout(c);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setPadding((int) dp(c, 2), (int) dp(c, 2), (int) dp(c, 2), (int) dp(c, 2));
                FrameLayout preview = new FrameLayout(c);
                GradientDrawable grad = new GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{th.bg1, th.bg2 != 0 ? th.bg2 : th.bg1, th.bg3 != 0 ? th.bg3 : th.bg1});
                grad.setCornerRadius(dp(c, 8));
                preview.setBackground(grad);
                TextView mockKey = new TextView(c);
                mockKey.setText("A");
                mockKey.setTextSize(14f);
                mockKey.setGravity(Gravity.CENTER);
                mockKey.setTextColor(readable(th.keyBg, th.keyFg));
                GradientDrawable keyBg = new GradientDrawable();
                keyBg.setColor(th.keyBg);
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

    // ------------------------------------------------------------------- emoji

    private static String readAsset(Context c, String path) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open(path), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static void showEmoji(Context c, KeyboardView kv) {
        Engine e = kv.engine();
        if (e == null || !e.isOpen()) return;
        Engine.Theme t = e.theme();
        int bg = bgColor(t), fg = fgColor(t), ac = accent(t);
        Map<String, List<String>> categories = new LinkedHashMap<>();
        String[] catKeys = {"face", "flower", "cake", "car", "ball", "crown", "triangle", "flag"};
        String[] catNames = {
                c.getString(R.string.emoji_category_face),
                c.getString(R.string.emoji_category_flower),
                c.getString(R.string.emoji_category_cake),
                c.getString(R.string.emoji_category_car),
                c.getString(R.string.emoji_category_ball),
                c.getString(R.string.emoji_category_crown),
                c.getString(R.string.emoji_category_triangle),
                c.getString(R.string.emoji_category_flag)
        };
        try {
            JSONObject o = new JSONObject(readAsset(c, "data/emojis.json"));
            for (String key : catKeys) {
                List<String> list = new ArrayList<>();
                JSONArray arr = o.optJSONArray(key);
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) list.add(arr.optString(i));
                }
                if (!list.isEmpty()) categories.put(key, list);
            }
        } catch (Exception ignored) {
        }
        if (categories.isEmpty()) {
            toast(c, c.getString(R.string.emoji_catalog_missing));
            return;
        }
        Dialog dialog = new Dialog(c);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) dp(c, 10), (int) dp(c, 10), (int) dp(c, 10), (int) dp(c, 10));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(bg);
        bgd.setCornerRadius(dp(c, 16));
        root.setBackground(bgd);

        EditText search = new EditText(c);
        search.setHint(R.string.emoji_search_hint);
        search.setTextColor(fg);
        search.setHintTextColor(fg & 0x80FFFFFF);
        search.setSingleLine(true);
        root.addView(search);

        HorizontalScrollView hs = new HorizontalScrollView(c);
        LinearLayout tabs = new LinearLayout(c);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(tabs);
        root.addView(hs);

        final List<String> items = new ArrayList<>();
        GridView grid = new GridView(c);
        grid.setNumColumns(6);
        grid.setVerticalSpacing((int) dp(c, 4));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(c, 300));
        grid.setLayoutParams(glp);
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return items.size(); }
            @Override public Object getItem(int position) { return items.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = convertView instanceof TextView ? (TextView) convertView : new TextView(c);
                tv.setText(items.get(position));
                tv.setTextSize(26f);
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(0, (int) dp(c, 4), 0, (int) dp(c, 4));
                tv.setTextColor(fg);
                return tv;
            }
        };
        grid.setAdapter(adapter);
        root.addView(grid);

        final String[] activeKey = {categories.keySet().iterator().next()};
        Runnable refresh = () -> {
            items.clear();
            String q = search.getText().toString().trim();
            if (!q.isEmpty()) {
                items.addAll(e.emojiSearch(q, 120));
            } else {
                List<String> list = categories.get(activeKey[0]);
                if (list != null) items.addAll(list);
            }
            adapter.notifyDataSetChanged();
        };
        for (int i = 0; i < catKeys.length; i++) {
            final String key = catKeys[i];
            List<String> list = categories.get(key);
            if (list == null || list.isEmpty()) continue;
            String first = list.get(0);
            TextView tab = button(c, first + " " + catNames[i], t.buttonBg, readable(t.buttonBg, fg));
            tab.setTextSize(15f);
            tab.setOnClickListener(v -> {
                activeKey[0] = key;
                search.setText("");
                refresh.run();
            });
            tabs.addView(tab, wrapParams(c, 2));
        }
        grid.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < items.size()) {
                kv.insertText(items.get(position));
            }
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { refresh.run(); }
        });
        LinearLayout bottom = new LinearLayout(c);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        TextView close = button(c, c.getString(R.string.dialog_close), ac,
                readable(ac, 0xFFFFFFFF));
        close.setOnClickListener(v -> dialog.dismiss());
        bottom.addView(close, wrapParams(c, 4));
        root.addView(bottom);
        refresh.run();
        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }

    // ---------------------------------------------------------------- clipboard

    private static String systemClipboardText(Context c) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip()) return "";
        ClipData clip = cm.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) return "";
        CharSequence cs = clip.getItemAt(0).coerceToText(c);
        return cs == null ? "" : cs.toString();
    }

    private static void setSystemClipboard(Context c, String text) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && text != null && !text.isEmpty()) {
            cm.setPrimaryClip(ClipData.newPlainText("betterkb", text));
        }
    }

    public static void showClipboard(Context c, KeyboardView kv) {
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
        title.setText(R.string.clipboard_title);
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        boolean pro = e.flag("flag_clipboard_pro");
        if (pro) {
            TextView hint = new TextView(c);
            hint.setText(R.string.clipboard_swipe_hint);
            hint.setTextColor(fg & 0xAAFFFFFF);
            hint.setTextSize(11.5f);
            hint.setPadding(0, (int) dp(c, 2), 0, (int) dp(c, 4));
            root.addView(hint);
        }

        ScrollView sv = new ScrollView(c);
        LinearLayout list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        root.addView(sv);

        if (!pro) {
            List<String> entries = new ArrayList<>(e.clipboard());
            if (entries.isEmpty()) {
                TextView empty = new TextView(c);
                empty.setText(R.string.clipboard_empty);
                empty.setTextColor(fg & 0xAAFFFFFF);
                empty.setPadding(0, (int) dp(c, 8), 0, (int) dp(c, 8));
                list.addView(empty);
            }
            for (String entry : entries) {
                String single = entry.replace('\n', ' ');
                if (single.length() > 80) single = single.substring(0, 80) + "…";
                TextView row = button(c, single, t.buttonBg, readable(t.buttonBg, fg));
                row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                row.setOnClickListener(v -> {
                    kv.insertText(entry);
                    dialog.dismiss();
                });
                row.setOnLongClickListener(v -> {
                    e.clipboardDelete(entry);
                    toast(c, c.getString(R.string.clipboard_deleted));
                    dialog.dismiss();
                    showClipboard(c, kv);
                    return true;
                });
                list.addView(row, wrapParams(c, 4));
            }
        } else {
            List<Engine.ClipboardEntry> entries = new ArrayList<>(e.clipboardEntries());
            if (entries.isEmpty()) {
                TextView empty = new TextView(c);
                empty.setText(R.string.clipboard_empty);
                empty.setTextColor(fg & 0xAAFFFFFF);
                empty.setPadding(0, (int) dp(c, 8), 0, (int) dp(c, 8));
                list.addView(empty);
            }
            SimpleDateFormat fmt = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());
            final float swipeThreshold = dp(c, 80);
            final float tapSlop = dp(c, 10);
            for (Engine.ClipboardEntry entry : entries) {
                String single = entry.text.replace('\n', ' ');
                if (single.length() > 80) single = single.substring(0, 80) + "…";
                StringBuilder label = new StringBuilder();
                if (entry.pinned) {
                    label.append(c.getString(R.string.clipboard_pinned_marker)).append(' ');
                }
                label.append(single);
                label.append("\n").append(fmt.format(new Date(entry.time)));
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                TextView body = button(c, label.toString(), t.buttonBg, readable(t.buttonBg, fg));
                body.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                final float[] downX = {0f};
                final float[] downY = {0f};
                body.setOnTouchListener((v, ev) -> {
                    switch (ev.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            downX[0] = ev.getRawX();
                            downY[0] = ev.getRawY();
                            row.setTranslationX(0f);
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            float dx = ev.getRawX() - downX[0];
                            if (dx < 0f) row.setTranslationX(dx);
                            return true;
                        case MotionEvent.ACTION_UP:
                            float upDx = ev.getRawX() - downX[0];
                            float upDy = ev.getRawY() - downY[0];
                            if (upDx <= -swipeThreshold) {
                                e.clipboardDelete(entry.text);
                                toast(c, c.getString(R.string.clipboard_deleted));
                                dialog.dismiss();
                                showClipboard(c, kv);
                            } else if (Math.abs(upDx) < tapSlop && Math.abs(upDy) < tapSlop) {
                                kv.insertText(entry.text);
                                dialog.dismiss();
                            } else {
                                row.setTranslationX(0f);
                            }
                            return true;
                        case MotionEvent.ACTION_CANCEL:
                            row.setTranslationX(0f);
                            return true;
                    }
                    return false;
                });
                LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                row.addView(body, bodyLp);
                int pinBg = entry.pinned ? ac : t.buttonBg;
                TextView pin = button(c, c.getString(entry.pinned
                                ? R.string.clipboard_unpin : R.string.clipboard_pin),
                        pinBg, readable(pinBg, entry.pinned ? 0xFFFFFFFF : fg));
                pin.setOnClickListener(v -> {
                    e.setClipboardPinned(entry.text, !entry.pinned);
                    dialog.dismiss();
                    showClipboard(c, kv);
                });
                LinearLayout.LayoutParams pinLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pinLp.leftMargin = (int) dp(c, 4);
                row.addView(pin, pinLp);
                list.addView(row, wrapParams(c, 4));
            }
        }
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView pasteSys = button(c, c.getString(R.string.clipboard_paste_system), ac,
                readable(ac, 0xFFFFFFFF));
        pasteSys.setOnClickListener(v -> {
            String text = systemClipboardText(c);
            if (!text.isEmpty()) {
                kv.insertText(text);
                kv.rememberClip(text);
            }
            dialog.dismiss();
        });
        row.addView(pasteSys, wrapParams(c, 8));
        TextView clear = button(c, c.getString(R.string.clipboard_clear), t.buttonBg,
                readable(t.buttonBg, fg));
        clear.setOnClickListener(v -> {
            e.clipboardClear();
            dialog.dismiss();
        });
        row.addView(clear, wrapParams(c, 8));
        TextView close = button(c, c.getString(R.string.dialog_close), t.buttonBg,
                readable(t.buttonBg, fg));
        close.setOnClickListener(v -> dialog.dismiss());
        row.addView(close, wrapParams(c, 8));
        root.addView(row);
        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }

    // ------------------------------------------------------------------ editor

    public static void showEditor(Context c, KeyboardView kv) {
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
        title.setText(R.string.editor_title);
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        String[][] actions = {
                {c.getString(R.string.editor_undo), "undo"},
                {c.getString(R.string.editor_redo), "redo"},
                {c.getString(R.string.editor_cut), "cut"},
                {c.getString(R.string.editor_copy), "copy"},
                {c.getString(R.string.editor_paste), "paste"},
                {c.getString(R.string.editor_select_all), "selectall"},
                {"◀", "left"}, {"▶", "right"}, {"⏮", "wordleft"}, {"⏭", "wordright"},
                {"|◀", "home"}, {"▶|", "end"}
        };
        for (int i = 0; i < actions.length; i += 3) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + 3, actions.length); j++) {
                final String action = actions[j][1];
                TextView b = button(c, actions[j][0], t.buttonBg, readable(t.buttonBg, fg));
                b.setOnClickListener(v -> runEditorAction(c, kv, action));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.topMargin = (int) dp(c, 5);
                lp.rightMargin = (int) dp(c, 5);
                row.addView(b, lp);
            }
            grid.addView(row);
        }
        root.addView(grid);
        TextView close = button(c, c.getString(R.string.dialog_close), ac,
                readable(ac, 0xFFFFFFFF));
        close.setOnClickListener(v -> dialog.dismiss());
        root.addView(close, wrapParams(c, 10));
        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }

    private static void runEditorAction(Context c, KeyboardView kv, String action) {
        Engine e = kv.engine();
        if (e == null) return;
        switch (action) {
            case "undo": e.undo(); break;
            case "redo": e.redo(); break;
            case "copy":
                if (e.copy()) setSystemClipboard(c, e.systemClipboard());
                break;
            case "cut":
                if (e.cut()) setSystemClipboard(c, e.systemClipboard());
                if (c instanceof android.app.Activity) {
                    kv.rememberClip(e.systemClipboard());
                }
                break;
            case "paste": {
                String clip = systemClipboardText(c);
                if (!clip.isEmpty()) {
                    e.setClipboardText(clip);
                    e.paste();
                }
                break;
            }
            case "selectall": e.selectAll(); break;
            default:
                if (e.cursor(action)) kv.hapticCursorTick();
                break;
        }
        kv.syncFromEngine();
    }

    // ---------------------------------------------------------------- launcher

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

    // -------------------------------------------------------- candidate popover

    public static void showCandidatePopover(Context c, KeyboardView kv, String pressedWord) {
        if (c == null || kv == null) return;
        final Engine e = kv.engine();
        if (e == null || !e.isOpen()) return;
        final Engine.Theme t = e.theme();
        final int bg = bgColor(t), fg = fgColor(t), ac = accent(t);
        final String selected = pressedWord == null ? "" : pressedWord;
        final Dialog dialog = new Dialog(c);
        final LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) dp(c, 14), (int) dp(c, 12), (int) dp(c, 14), (int) dp(c, 12));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(bg);
        bgd.setCornerRadius(dp(c, 16));
        root.setBackground(bgd);

        TextView title = new TextView(c);
        title.setText(R.string.candidate_popover_title);
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        final TextView status = new TextView(c);
        status.setTextColor(fg & 0xCCFFFFFF);
        status.setTextSize(12.5f);
        status.setPadding(0, (int) dp(c, 6), 0, (int) dp(c, 4));
        status.setVisibility(View.GONE);
        root.addView(status);

        final ScrollView scroll = new ScrollView(c);
        final LinearLayout list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(c, 260)));

        final LinearLayout footer = new LinearLayout(c);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        final TextView undo = button(c, c.getString(R.string.candidate_popover_undo), ac,
                readable(ac, 0xFFFFFFFF));
        undo.setVisibility(View.GONE);
        footer.addView(undo, wrapParams(c, 8));
        TextView close = button(c, c.getString(R.string.dialog_close), t.buttonBg,
                readable(t.buttonBg, fg));
        close.setOnClickListener(v -> dialog.dismiss());
        footer.addView(close, wrapParams(c, 8));
        root.addView(footer);

        final String[] undoKind = {null};
        final String[] undoWord = {null};
        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            list.removeAllViews();
            List<String> words = new ArrayList<>(e.candidates());
            if (words.isEmpty()) {
                TextView empty = new TextView(c);
                empty.setText(R.string.candidate_popover_empty);
                empty.setTextColor(fg & 0xAAFFFFFF);
                empty.setTextSize(13f);
                empty.setPadding(0, (int) dp(c, 8), 0, (int) dp(c, 8));
                list.addView(empty);
            }
            for (String word : words) {
                if (word == null || word.isEmpty()) continue;
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                boolean highlighted = word.equals(selected);
                int rowBg = highlighted ? ac : t.buttonBg;
                int rowFg = readable(rowBg, highlighted ? 0xFFFFFFFF : fg);
                TextView choice = button(c, word, rowBg, rowFg);
                choice.setTextSize(15f);
                choice.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                choice.setOnClickListener(v -> {
                    if (kv.chooseCandidateText(word)) {
                        dialog.dismiss();
                    } else {
                        setPopoverStatus(status, c.getString(
                                R.string.candidate_popover_choose_failed, word));
                        rebuild[0].run();
                    }
                });
                row.addView(choice, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView remove = button(c, c.getString(R.string.candidate_popover_remove),
                        t.buttonBg, readable(t.buttonBg, fg));
                remove.setTextSize(11f);
                remove.setOnClickListener(v -> {
                    if (e.removeWord(word)) {
                        undoKind[0] = "remove";
                        undoWord[0] = word;
                        rebuild[0].run();
                        String msg = c.getString(R.string.candidate_popover_removed, word);
                        setPopoverStatus(status, msg);
                        toast(c, msg);
                    } else {
                        setPopoverStatus(status, c.getString(
                                R.string.candidate_popover_not_removable, word));
                    }
                    syncKeyboard(kv);
                });
                LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                actionLp.leftMargin = (int) dp(c, 4);
                row.addView(remove, actionLp);

                TextView block = button(c, c.getString(R.string.candidate_popover_block),
                        t.buttonBg, readable(t.buttonBg, fg));
                block.setTextSize(11f);
                block.setOnClickListener(v -> {
                    if (e.blockWord(word)) {
                        undoKind[0] = "block";
                        undoWord[0] = word;
                        rebuild[0].run();
                        String msg = c.getString(R.string.candidate_popover_blocked, word);
                        setPopoverStatus(status, msg);
                        toast(c, msg);
                    } else {
                        setPopoverStatus(status, c.getString(
                                R.string.candidate_popover_block_failed, word));
                    }
                    syncKeyboard(kv);
                });
                LinearLayout.LayoutParams blockLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                blockLp.leftMargin = (int) dp(c, 4);
                row.addView(block, blockLp);

                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rowLp.topMargin = (int) dp(c, 4);
                list.addView(row, rowLp);
            }
            boolean hasUndo = undoKind[0] != null && undoWord[0] != null;
            undo.setVisibility(hasUndo ? View.VISIBLE : View.GONE);
        };

        undo.setOnClickListener(v -> {
            String kind = undoKind[0];
            String word = undoWord[0];
            if (kind == null || word == null) return;
            boolean ok = "remove".equals(kind) ? e.addWord(word) : e.unblockWord(word);
            undoKind[0] = null;
            undoWord[0] = null;
            rebuild[0].run();
            String msg = c.getString(ok ? R.string.candidate_popover_restored
                    : R.string.candidate_popover_restore_failed, word);
            setPopoverStatus(status, msg);
            toast(c, msg);
            syncKeyboard(kv);
        });

        rebuild[0].run();
        dialog.setContentView(root);
        styleDialog(dialog, t);
        kv.attachPopover(dialog);
        showDialog(dialog, c, kv);
        if (!dialog.isShowing()) kv.attachPopover(null);
    }

    private static void setPopoverStatus(TextView status, String message) {
        status.setText(message);
        status.setVisibility(View.VISIBLE);
    }

    private static void syncKeyboard(KeyboardView kv) {
        if (kv != null && kv.isReady()) kv.syncFromEngine();
    }

    // -------------------------------------------------------------- dictionary

    public static void showDictionary(Context c, KeyboardView kv) {
        final Engine e = resolveDictionaryEngine(c, kv);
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
        title.setText(R.string.dictionary_title);
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        TextView info = new TextView(c);
        info.setTextColor(fg & 0xCCFFFFFF);
        info.setTextSize(12.5f);
        updateDictionaryInfo(c, info, e);
        info.setPadding(0, (int) dp(c, 6), 0, (int) dp(c, 6));
        root.addView(info);

        final TextView learnedInfo = new TextView(c);
        final Runnable refreshLearned = () -> {
            if (e.flag("flag_incognito")) {
                learnedInfo.setText(c.getString(R.string.learned_words_count, e.learnedWords().size()));
            }
        };
        if (e.flag("flag_incognito")) {
            learnedInfo.setTextColor(fg & 0xCCFFFFFF);
            learnedInfo.setTextSize(12.5f);
            refreshLearned.run();
            root.addView(learnedInfo);
            TextView learnedBtn = button(c, c.getString(R.string.learned_words_button),
                    t.buttonBg, readable(t.buttonBg, fg));
            learnedBtn.setOnClickListener(v -> showLearnedWords(c, kv, () -> {
                updateDictionaryInfo(c, info, e);
                refreshLearned.run();
                if (kv != null) kv.invalidate();
            }));
            root.addView(learnedBtn, wrapParams(c, 6));
        }

        EditText input = new EditText(c);
        input.setHint(R.string.dictionary_input_hint);
        input.setTextColor(fg);
        input.setHintTextColor(fg & 0x80FFFFFF);
        input.setSingleLine(true);
        root.addView(input);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[][] actions = {
                {c.getString(R.string.dictionary_button_add), "add"},
                {c.getString(R.string.dictionary_button_remove), "remove"},
                {c.getString(R.string.dictionary_button_block), "block"},
                {c.getString(R.string.dictionary_button_unblock), "unblock"}
        };
        for (String[] a : actions) {
            TextView b = button(c, a[0], ac, readable(ac, 0xFFFFFFFF));
            b.setTextSize(12f);
            b.setOnClickListener(v -> {
                String w = input.getText().toString().trim();
                if (w.isEmpty()) return;
                switch (a[1]) {
                    case "add": e.addWord(w); break;
                    case "remove": e.removeWord(w); break;
                    case "block": e.blockWord(w); break;
                    case "unblock": e.unblockWord(w); break;
                }
                input.setText("");
                updateDictionaryInfo(c, info, e);
                if (kv != null) kv.invalidate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.topMargin = (int) dp(c, 6);
            lp.rightMargin = (int) dp(c, 3);
            row.addView(b, lp);
        }
        root.addView(row);

        File dir = c.getExternalFilesDir(null);
        if (dir == null) dir = c.getFilesDir();
        final File dirF = dir;
        LinearLayout row2 = new LinearLayout(c);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        TextView expJson = button(c, c.getString(R.string.dictionary_export_json),
                t.buttonBg, readable(t.buttonBg, fg));
        expJson.setOnClickListener(v -> {
            File out = new File(dirF, "Fleksy-dictionary.json");
            writeFile(out, e.transferExport(true));
            toast(c, c.getString(R.string.dictionary_saved, out));
        });
        row2.addView(expJson, wrapParams(c, 4));
        TextView expTxt = button(c, c.getString(R.string.dictionary_export_txt),
                t.buttonBg, readable(t.buttonBg, fg));
        expTxt.setOnClickListener(v -> {
            File out = new File(dirF, "Fleksy-dictionary.txt");
            writeFile(out, e.transferExport(false));
            toast(c, c.getString(R.string.dictionary_saved, out));
        });
        row2.addView(expTxt, wrapParams(c, 4));
        TextView imp = button(c, c.getString(R.string.dictionary_import),
                t.buttonBg, readable(t.buttonBg, fg));
        imp.setOnClickListener(v -> {
            File jf = new File(dirF, "Fleksy-dictionary.json");
            File tf = new File(dirF, "Fleksy-dictionary.txt");
            File src = jf.isFile() ? jf : (tf.isFile() ? tf : null);
            if (src == null) {
                toast(c, c.getString(R.string.dictionary_file_missing, dirF));
                return;
            }
            String content = readFile(src);
            int n = e.transferImport(content);
            e.flushState();
            toast(c, c.getString(R.string.dictionary_imported, n));
            updateDictionaryInfo(c, info, e);
            if (kv != null) kv.syncFromEngine();
        });
        row2.addView(imp, wrapParams(c, 4));
        root.addView(row2);

        TextView pathInfo = new TextView(c);
        pathInfo.setText(c.getString(R.string.dictionary_files, dirF.getAbsolutePath()));
        pathInfo.setTextColor(fg & 0x80FFFFFF);
        pathInfo.setTextSize(10.5f);
        root.addView(pathInfo);
        TextView close = button(c, c.getString(R.string.dialog_close), t.buttonBg,
                readable(t.buttonBg, fg));
        close.setOnClickListener(v -> dialog.dismiss());
        root.addView(close, wrapParams(c, 10));
        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }

    public static void showLearnedWords(Context c, KeyboardView kv) {
        showLearnedWords(c, kv, null);
    }

    private static void showLearnedWords(Context c, KeyboardView kv, Runnable onChanged) {
        final Engine e = resolveDictionaryEngine(c, kv);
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
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        LinearLayout listBox = new LinearLayout(c);
        listBox.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(c);
        scroll.addView(listBox);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(c, 300));
        scroll.setLayoutParams(scrollLp);
        root.addView(scroll);

        final Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            List<String> words = new ArrayList<>(e.learnedWords());
            title.setText(c.getString(R.string.learned_words_title, words.size()));
            listBox.removeAllViews();
            if (words.isEmpty()) {
                TextView empty = new TextView(c);
                empty.setText(R.string.learned_words_empty);
                empty.setTextColor(fg & 0xCCFFFFFF);
                empty.setTextSize(13f);
                listBox.addView(empty);
            }
            for (String w : words) {
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                TextView label = new TextView(c);
                label.setText(w);
                label.setTextColor(fg);
                label.setTextSize(14f);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.topMargin = (int) dp(c, 4);
                row.addView(label, lp);
                TextView del = button(c, c.getString(R.string.learned_words_delete),
                        t.buttonBg, readable(t.buttonBg, fg));
                del.setTextSize(12f);
                del.setOnClickListener(v -> {
                    e.removeLearnedWord(w);
                    if (kv != null) kv.invalidate();
                    if (onChanged != null) onChanged.run();
                    refresh[0].run();
                });
                row.addView(del, wrapParams(c, 4));
                listBox.addView(row);
            }
        };
        refresh[0].run();

        TextView clear = button(c, c.getString(R.string.learned_words_clear_all),
                ac, readable(ac, 0xFFFFFFFF));
        clear.setOnClickListener(v -> {
            e.clearLearnedWords();
            if (kv != null) kv.invalidate();
            if (onChanged != null) onChanged.run();
            refresh[0].run();
        });
        root.addView(clear, wrapParams(c, 10));
        TextView close = button(c, c.getString(R.string.dialog_close), t.buttonBg,
                readable(t.buttonBg, fg));
        close.setOnClickListener(v -> dialog.dismiss());
        root.addView(close, wrapParams(c, 4));

        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }

    private static Engine resolveDictionaryEngine(Context c, KeyboardView kv) {
        Engine engine = kv != null ? kv.engine() : null;
        if (engine == null || !engine.isOpen()) {
            engine = c instanceof Activity ? EngineHolder.get(c) : null;
        }
        return engine;
    }

    private static void updateDictionaryInfo(Context c, TextView info, Engine e) {
        info.setText(c.getString(R.string.dictionary_info_full,
                e.userWords().size(), joinLimited(e.userWords(), 60),
                e.blockedWords().size(), joinLimited(e.blockedWords(), 40)));
    }

    private static String joinLimited(List<String> list, int limit) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size() && i < limit; i++) {
            if (i > 0) sb.append(", ");
            sb.append(list.get(i));
        }
        if (list.size() > limit) sb.append(" …");
        return sb.toString();
    }

    private static void writeFile(File f, String content) {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write((content == null ? "" : content).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private static String readFile(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) Math.min(f.length(), 4 * 1024 * 1024)];
            int off = 0;
            while (off < b.length) {
                int n = in.read(b, off, b.length - off);
                if (n < 0) break;
                off += n;
            }
            return new String(b, 0, off, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }
}
