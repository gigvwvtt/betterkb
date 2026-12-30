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
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Settings, theme picker, emoji panel, clipboard/editor bars, launcher and dictionary dialogs. */
public final class UiDialogs {
    private static final String[] SETTING_KEYS = {
            "next_word_predictions", "emoji_suggestions", "clipboard_suggestions",
            "auto_yo", "typo_guard", "record_gestures", "autoCapsBox", "swipeLeft",
            "holdSwipeDelete", "auto_learn", "swipe_typing", "offline"
    };
    private static final String[] SETTING_TITLES = {
            "Предсказание следующего слова",
            "Подсказки эмодзи по словам",
            "История буфера обмена (долгое нажатие на «Вставить»)",
            "Автоматическая «ё» в свайпе и подсказках",
            "Не запоминать вероятные опечатки",
            "Записывать жесты свайпа для настройки",
            "Автозаглавные в начале фразы",
            "Свайп влево по пробелу удаляет слово",
            "Свайп-удержание для удаления",
            "Автообучение новым словам",
            "Свайп-набор слов",
            "Офлайн-режим"
    };

    private UiDialogs() {}

    private static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    private static int bgColor(Engine.Theme t) {
        return t.dark ? (t.bg1 | 0xFF000000) : 0xFFF7F5FA;
    }

    private static int fgColor(Engine.Theme t) {
        return t.dark ? 0xFFEDE7F6 : 0xFF1C1B1F;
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
        }
    }

    /**
     * Shows a dialog. Dialogs opened from an IME have no activity token, so
     * attach them to the keyboard window as an attached dialog.
     */
    private static void showDialog(Dialog dialog, Context c, KeyboardView kv) {
        Window w = dialog.getWindow();
        if (w != null && kv != null && !(c instanceof Activity)) {
            android.os.IBinder token = kv.getWindowToken();
            if (token != null) {
                WindowManager.LayoutParams lp = w.getAttributes();
                lp.token = token;
                lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
                w.setAttributes(lp);
            }
        }
        dialog.show();
    }

    private static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    }

    // ---------------------------------------------------------------- settings

    public static void showSettings(Context c, KeyboardView kv) {
        Engine e = kv.engine();
        if (e == null || !e.isOpen()) return;
        Engine.Theme t = e.theme();
        int bg = bgColor(t), fg = fgColor(t), ac = accent(t);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) dp(c, 16), (int) dp(c, 12), (int) dp(c, 16), (int) dp(c, 12));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(bg);
        bgd.setCornerRadius(dp(c, 16));
        root.setBackground(bgd);

        TextView title = new TextView(c);
        title.setText("Настройки betterkb");
        title.setTextColor(fg);
        title.setTextSize(19f);
        title.setPadding(0, 0, 0, (int) dp(c, 6));
        root.addView(title);

        TextView sizeTitle = new TextView(c);
        sizeTitle.setText("Размер клавиатуры");
        sizeTitle.setTextColor(fg);
        sizeTitle.setTextSize(13.5f);
        root.addView(sizeTitle);

        for (int rowIndex = 0; rowIndex < 2; rowIndex++) {
            LinearLayout sizeRow = new LinearLayout(c);
            sizeRow.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 4; col++) {
                String sizeKey = KeyboardSize.KEYS[rowIndex * 4 + col];
                boolean active = sizeKey.equals(kv.keyboardSize());
                TextView sizeButton = button(c, sizeKey,
                        active ? ac : t.buttonBg,
                        active ? readable(ac, 0xFFFFFFFF) : readable(t.buttonBg, fg));
                sizeButton.setTextSize(12.5f);
                sizeButton.setOnClickListener(v -> {
                    kv.setKeyboardSize(sizeKey);
                    toast(c, "Размер клавиатуры: " + sizeKey);
                });
                LinearLayout.LayoutParams sizeLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                sizeLp.rightMargin = (int) dp(c, 4);
                sizeLp.topMargin = (int) dp(c, 5);
                sizeRow.addView(sizeButton, sizeLp);
            }
            root.addView(sizeRow);
        }

        TextView labelTitle = new TextView(c);
        labelTitle.setText("Надпись на пробеле");
        labelTitle.setTextColor(fg);
        labelTitle.setTextSize(13.5f);
        root.addView(labelTitle);
        LinearLayout labelRow = new LinearLayout(c);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] labelModes = {"layout", "app", "off"};
        String[] labelNames = {"Раскладка", "Приложение", "Выкл"};
        for (int i = 0; i < labelModes.length; i++) {
            boolean active = labelModes[i].equals(kv.spaceLabelMode());
            TextView labelButton = button(c, labelNames[i],
                    active ? ac : t.buttonBg,
                    active ? readable(ac, 0xFFFFFFFF) : readable(t.buttonBg, fg));
            labelButton.setTextSize(12.5f);
            final String mode = labelModes[i];
            final String labelName = labelNames[i];
            labelButton.setOnClickListener(v -> {
                kv.setSpaceLabelMode(mode);
                toast(c, "Пробел: " + labelName);
            });
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            labelLp.rightMargin = (int) dp(c, 4);
            labelLp.topMargin = (int) dp(c, 5);
            labelRow.addView(labelButton, labelLp);
        }
        root.addView(labelRow);

        Map<String, Boolean> current = new LinkedHashMap<>(e.settings());
        for (int i = 0; i < SETTING_KEYS.length; i++) {
            String key = SETTING_KEYS[i];
            CheckBox cb = new CheckBox(c);
            cb.setText(SETTING_TITLES[i]);
            cb.setTextColor(fg);
            cb.setTextSize(13.5f);
            cb.setChecked(current.containsKey(key) ? current.get(key) : false);
            cb.setOnCheckedChangeListener((v, checked) -> {
                e.setSetting(key, checked);
                kv.invalidate();
            });
            root.addView(cb);
        }
        CheckBox phonetic = new CheckBox(c);
        phonetic.setText("Фонетическая русская раскладка (Russian phonetic)");
        phonetic.setTextColor(fg);
        phonetic.setChecked(e.phonetic());
        phonetic.setOnCheckedChangeListener((v, checked) -> {
            e.setPhonetic(checked);
            kv.syncFromEngine();
        });
        root.addView(phonetic);

        CheckBox sound = new CheckBox(c);
        sound.setText("Звук клавиш");
        sound.setTextColor(fg);
        sound.setChecked(kv.soundEnabled());
        sound.setOnCheckedChangeListener((v, checked) -> kv.setFeedback(checked, kv.vibrateEnabled()));
        root.addView(sound);
        CheckBox vib = new CheckBox(c);
        vib.setText("Вибрация клавиш");
        vib.setTextColor(fg);
        vib.setChecked(kv.vibrateEnabled());
        vib.setOnCheckedChangeListener((v, checked) -> kv.setFeedback(kv.soundEnabled(), checked));
        root.addView(vib);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView themesB = button(c, "Темы", ac, readable(ac, 0xFFFFFFFF));
        themesB.setOnClickListener(v -> showThemes(c, kv));
        row.addView(themesB, wrapParams(c, 8));
        TextView dictB = button(c, "Словарь", ac, readable(ac, 0xFFFFFFFF));
        dictB.setOnClickListener(v -> showDictionary(c, kv));
        row.addView(dictB, wrapParams(c, 8));
        TextView launcherB = button(c, "Лаунчер", ac, readable(ac, 0xFFFFFFFF));
        launcherB.setOnClickListener(v -> showLauncher(c, kv));
        row.addView(launcherB, wrapParams(c, 8));
        root.addView(row);

        LinearLayout row2 = new LinearLayout(c);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        String[] extKeys = {"extension_key_numbers", "extension_key_editor", "extension_key_launcher"};
        String[] extNames = {"Цифры", "Редактор", "Лаунчер"};
        for (int i = 0; i < extKeys.length; i++) {
            final String key = extKeys[i];
            CheckBox cb = new CheckBox(c);
            cb.setText(extNames[i]);
            cb.setTextColor(fg);
            cb.setChecked(e.extensions().contains(key));
            cb.setOnCheckedChangeListener((v, checked) -> {
                e.toggleExtension(key, checked);
                kv.syncFromEngine();
            });
            row2.addView(cb);
        }
        root.addView(row2);

        ScrollView scroll = new ScrollView(c);
        scroll.addView(root);
        AlertDialog dlg = new AlertDialog.Builder(c).setView(scroll).setNegativeButton("Закрыть", null).create();
        dlg.setOnDismissListener(d -> {
            e.flushState();
            kv.syncFromEngine();
        });
        showDialog(dlg, c, kv);
    }

    // ------------------------------------------------------------------ themes

    public static void showThemes(Context c, KeyboardView kv) {
        Engine e = kv.engine();
        if (e == null || !e.isOpen()) return;
        List<Engine.Theme> list = e.themes();
        if (list.isEmpty()) {
            toast(c, "Темы не загружены");
            return;
        }
        String current = e.theme().key;
        final List<Engine.Theme> sorted = new ArrayList<>(list);
        Collections.sort(sorted, Comparator.comparing(th -> th.name == null ? "" : th.name.toLowerCase()));
        String[] names = new String[sorted.size()];
        for (int i = 0; i < sorted.size(); i++) {
            Engine.Theme th = sorted.get(i);
            names[i] = (th.key.equals(current) ? "★ " : "   ") + th.name + (th.dark ? "  🌙" : "  ☀");
        }
        AlertDialog.Builder b = new AlertDialog.Builder(c);
        b.setTitle("Темы Fleksy (" + sorted.size() + ")");
        b.setItems(names, (d, which) -> {
            Engine.Theme th = sorted.get(which);
            if (kv.setTheme(th.key)) {
                toast(c, "Тема: " + th.name);
            }
        });
        b.setNegativeButton("Закрыть", null);
        showDialog(b.create(), c, kv);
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
        String[] catNames = {"Лица", "Цветы", "Торты", "Машины", "Мячи", "Короны", "Треугольники", "Флаги"};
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
            toast(c, "Каталог эмодзи не найден");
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
        search.setHint("Поиск эмодзи…");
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
                tv.setTextColor(0xFF000000);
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
        TextView close = button(c, "Закрыть", ac, readable(ac, 0xFFFFFFFF));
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
        title.setText("Буфер обмена");
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        ScrollView sv = new ScrollView(c);
        LinearLayout list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        root.addView(sv);

        List<String> entries = new ArrayList<>(e.clipboard());
        if (entries.isEmpty()) {
            TextView empty = new TextView(c);
            empty.setText("История пуста. Скопируйте текст — он появится здесь.");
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
                toast(c, "Удалено из истории");
                dialog.dismiss();
                showClipboard(c, kv);
                return true;
            });
            list.addView(row, wrapParams(c, 4));
        }
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView pasteSys = button(c, "Вставить из системы", ac, readable(ac, 0xFFFFFFFF));
        pasteSys.setOnClickListener(v -> {
            String text = systemClipboardText(c);
            if (!text.isEmpty()) {
                kv.insertText(text);
                kv.rememberClip(text);
            }
            dialog.dismiss();
        });
        row.addView(pasteSys, wrapParams(c, 8));
        TextView clear = button(c, "Очистить", t.buttonBg, readable(t.buttonBg, fg));
        clear.setOnClickListener(v -> {
            e.clipboardClear();
            dialog.dismiss();
        });
        row.addView(clear, wrapParams(c, 8));
        TextView close = button(c, "Закрыть", t.buttonBg, readable(t.buttonBg, fg));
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
        title.setText("Редактор");
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        String[][] actions = {
                {"↶ Отменить", "undo"}, {"↷ Повторить", "redo"},
                {"✂ Вырезать", "cut"}, {"⧉ Копировать", "copy"},
                {"📋 Вставить", "paste"}, {"▣ Выделить всё", "selectall"},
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
        TextView close = button(c, "Закрыть", ac, readable(ac, 0xFFFFFFFF));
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
            default: e.cursor(action); break;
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
        title.setText("Лаунчер (до 6 приложений)");
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        List<Engine.LauncherApp> apps = new ArrayList<>(e.launcher());
        if (apps.isEmpty()) {
            TextView empty = new TextView(c);
            empty.setText("Нет закреплённых приложений. Нажмите «Добавить приложение».");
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
                    toast(c, "Не удалось открыть приложение");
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
        TextView add = button(c, "Добавить приложение", ac, readable(ac, 0xFFFFFFFF));
        add.setOnClickListener(v -> {
            dialog.dismiss();
            showAppPicker(c, kv);
        });
        actions.addView(add, wrapParams(c, 8));
        TextView close = button(c, "Закрыть", t.buttonBg, readable(t.buttonBg, fg));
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
            toast(c, "Приложения не найдены");
            return;
        }
        AlertDialog.Builder b = new AlertDialog.Builder(c);
        b.setTitle("Выберите приложение");
        b.setItems(labels.toArray(new String[0]), (d, which) -> {
            boolean ok = e.launcherAdd(components.get(which), labels.get(which), false);
            if (!ok) toast(c, "Лимит 6 приложений");
            showLauncher(c, kv);
        });
        b.setNegativeButton("Отмена", null);
        showDialog(b.create(), c, kv);
    }

    // -------------------------------------------------------------- dictionary

    public static void showDictionary(Context c, KeyboardView kv) {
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
        title.setText("Словарь пользователя");
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        TextView info = new TextView(c);
        info.setTextColor(fg & 0xCCFFFFFF);
        info.setTextSize(12.5f);
        StringBuilder sb = new StringBuilder();
        sb.append("Слова пользователя (").append(e.userWords().size()).append("): ")
                .append(joinLimited(e.userWords(), 60)).append("\n");
        sb.append("Заблокированные (").append(e.blockedWords().size()).append("): ")
                .append(joinLimited(e.blockedWords(), 40));
        info.setText(sb.toString());
        info.setPadding(0, (int) dp(c, 6), 0, (int) dp(c, 6));
        root.addView(info);

        EditText input = new EditText(c);
        input.setHint("Слово");
        input.setTextColor(fg);
        input.setHintTextColor(fg & 0x80FFFFFF);
        input.setSingleLine(true);
        root.addView(input);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[][] actions = {
                {"Добавить", "add"}, {"Удалить", "remove"},
                {"Блок", "block"}, {"Разблокировать", "unblock"}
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
                updateDictionaryInfo(info, e);
                kv.invalidate();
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
        TextView expJson = button(c, "Экспорт JSON", t.buttonBg, readable(t.buttonBg, fg));
        expJson.setOnClickListener(v -> {
            writeFile(new File(dirF, "Fleksy-dictionary.json"), e.transferExport(true));
            toast(c, "Сохранено: " + new File(dirF, "Fleksy-dictionary.json"));
        });
        row2.addView(expJson, wrapParams(c, 4));
        TextView expTxt = button(c, "Экспорт TXT", t.buttonBg, readable(t.buttonBg, fg));
        expTxt.setOnClickListener(v -> {
            writeFile(new File(dirF, "Fleksy-dictionary.txt"), e.transferExport(false));
            toast(c, "Сохранено: " + new File(dirF, "Fleksy-dictionary.txt"));
        });
        row2.addView(expTxt, wrapParams(c, 4));
        TextView imp = button(c, "Импорт", t.buttonBg, readable(t.buttonBg, fg));
        imp.setOnClickListener(v -> {
            File jf = new File(dirF, "Fleksy-dictionary.json");
            File tf = new File(dirF, "Fleksy-dictionary.txt");
            File src = jf.isFile() ? jf : (tf.isFile() ? tf : null);
            if (src == null) {
                toast(c, "Файл не найден в " + dirF);
                return;
            }
            String content = readFile(src);
            int n = e.transferImport(content);
            toast(c, "Импортировано: " + n);
            updateDictionaryInfo(info, e);
            kv.syncFromEngine();
        });
        row2.addView(imp, wrapParams(c, 4));
        root.addView(row2);

        TextView pathInfo = new TextView(c);
        pathInfo.setText("Файлы: " + dirF.getAbsolutePath());
        pathInfo.setTextColor(fg & 0x80FFFFFF);
        pathInfo.setTextSize(10.5f);
        root.addView(pathInfo);
        TextView close = button(c, "Закрыть", t.buttonBg, readable(t.buttonBg, fg));
        close.setOnClickListener(v -> dialog.dismiss());
        root.addView(close, wrapParams(c, 10));
        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }

    private static void updateDictionaryInfo(TextView info, Engine e) {
        StringBuilder sb = new StringBuilder();
        sb.append("Слова пользователя (").append(e.userWords().size()).append("): ")
                .append(joinLimited(e.userWords(), 60)).append("\n");
        sb.append("Заблокированные (").append(e.blockedWords().size()).append("): ")
                .append(joinLimited(e.blockedWords(), 40));
        info.setText(sb.toString());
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
