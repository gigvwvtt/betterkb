package ru.betterkb.mobile;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Map;

/** Fleksy-style settings surface: category grid plus compact category pages. */
public final class SettingsUi {
    private SettingsUi() {}

    private static final String[][] CATEGORIES = {
            {"Языки", "lang"},
            {"Вид", "look"},
            {"Темы", "themes"},
            {"Жесты", "gestures"},
            {"Набор", "typing"},
            {"Словарь", "dict"},
            {"Звук", "sound"}
    };

    private static final String[][] TYPING = {
            {"next_word_predictions", "Предсказание следующего слова"},
            {"emoji_suggestions", "Подсказки эмодзи по словам"},
            {"clipboard_suggestions", "Подсказки из буфера обмена"},
            {"auto_yo", "Автоматическая ё в свайпе и подсказках"},
            {"typo_guard", "Не запоминать вероятные опечатки"},
            {"autoCapsBox", "Заглавные в начале фразы"},
            {"auto_learn", "Автообучение новым словам"},
            {"offline", "Офлайн-режим"}
    };

    private static final String[][] GESTURES = {
            {"swipe_typing", "Свайп-набор слов"},
            {"swipeLeft", "Свайп влево по пробелу удаляет слово"},
            {"holdSwipeDelete", "Свайп-удержание для удаления"},
            {"record_gestures", "Записывать жесты свайпа"}
    };

    private static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    private static int bg(Engine.Theme t) {
        return t.dark ? Color.BLACK : 0xFFF7F5FA;
    }

    private static int fg(Engine.Theme t) {
        return t.dark ? 0xFFEDE7F6 : 0xFF1C1B1F;
    }

    private static int accent(Engine.Theme t) {
        return t.actionBg | 0xFF000000;
    }

    private static int readable(int bg, int preferred) {
        double l1 = lum(bg);
        double l2 = lum(preferred);
        if ((Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05) >= 2.4) return preferred;
        return l1 > 0.5 ? 0xFF111827 : 0xFFFFFFFF;
    }

    private static double lum(int c) {
        double r = ((c >> 16) & 0xFF) / 255.0;
        double g = ((c >> 8) & 0xFF) / 255.0;
        double b = (c & 0xFF) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static TextView button(Context c, String label, int bg, int fgColor) {
        TextView v = new TextView(c);
        v.setText(label);
        v.setTextColor(fgColor);
        v.setTextSize(13.5f);
        v.setGravity(Gravity.CENTER);
        v.setPadding((int) dp(c, 12), (int) dp(c, 10), (int) dp(c, 12), (int) dp(c, 10));
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(dp(c, 12));
        v.setBackground(d);
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    private static TextView header(Context c, String text, int color) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(18f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, 0, 0, (int) dp(c, 8));
        return tv;
    }

    private static LinearLayout root(Context c, Engine.Theme t) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) dp(c, 18), (int) dp(c, 16), (int) dp(c, 18), (int) dp(c, 16));
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg(t));
        d.setCornerRadius(dp(c, 18));
        root.setBackground(d);
        return root;
    }

    private static void present(Context c, KeyboardView kv, Dialog dialog, LinearLayout root) {
        ScrollView scroll = new ScrollView(c);
        scroll.addView(root);
        dialog.setContentView(scroll);
        Window w = dialog.getWindow();
        if (w != null) w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dialog.setOnDismissListener(d -> {
            Engine e = kv.engine();
            if (e != null) {
                e.flushState();
                kv.syncFromEngine();
            }
        });
        UiDialogs.showDialog(dialog, c, kv);
    }

    public static void show(Context c, KeyboardView kv) {
        Engine e = kv.engine();
        if (e == null || !e.isOpen()) return;
        Engine.Theme t = e.theme();
        int fg = fg(t), ac = accent(t), surface = t.dark ? 0xFF1C1C1E : 0xFFEAE7F0;

        Dialog dialog = new Dialog(c);
        LinearLayout root = root(c, t);
        root.addView(header(c, "Fleksy-настройки", fg));

        LinearLayout row = null;
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (i % 4 == 0) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = (int) dp(c, 6);
                root.addView(row, rlp);
            }
            final String key = CATEGORIES[i][1];
            TextView tile = button(c, CATEGORIES[i][0], surface, readable(surface, fg));
            tile.setTextSize(14f);
            tile.setPadding((int) dp(c, 6), (int) dp(c, 22), (int) dp(c, 6), (int) dp(c, 22));
            tile.setOnClickListener(v -> {
                dialog.dismiss();
                if ("themes".equals(key)) {
                    UiDialogs.showThemes(c, kv);
                } else if ("dict".equals(key)) {
                    UiDialogs.showDictionary(c, kv);
                } else {
                    showCategory(c, kv, key);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins((int) dp(c, 3), 0, (int) dp(c, 3), 0);
            row.addView(tile, lp);
        }

        TextView close = button(c, "Закрыть", ac, readable(ac, 0xFFFFFFFF));
        close.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = (int) dp(c, 14);
        root.addView(close, clp);
        present(c, kv, dialog, root);
    }

    private static void showCategory(Context c, KeyboardView kv, String category) {
        Engine e = kv.engine();
        if (e == null || !e.isOpen()) return;
        Engine.Theme t = e.theme();
        int fg = fg(t), ac = accent(t), surface = t.dark ? 0xFF1C1C1E : 0xFFEAE7F0;
        Dialog dialog = new Dialog(c);
        LinearLayout root = root(c, t);
        String title = category;
        for (String[] cat : CATEGORIES) if (cat[1].equals(category)) title = cat[0];
        root.addView(header(c, title, fg));

        if ("lang".equals(category)) {
            root.addView(toggleRow(c, kv, e, new String[]{"ru", "en"}, new String[]{"Русский", "English"},
                    "ru".equals(e.lang()), ac, fg, surface));
            CheckBox phonetic = checkbox(c, "Фонетическая русская раскладка", e.phonetic(), fg);
            phonetic.setOnCheckedChangeListener((v, checked) -> {
                e.setPhonetic(checked);
                kv.syncFromEngine();
            });
            root.addView(phonetic);
        } else if ("look".equals(category)) {
            root.addView(header(c, "Размер клавиатуры", fg));
            for (int rowIndex = 0; rowIndex < 2; rowIndex++) {
                LinearLayout sizeRow = new LinearLayout(c);
                sizeRow.setOrientation(LinearLayout.HORIZONTAL);
                for (int col = 0; col < 4; col++) {
                    String sizeKey = KeyboardSize.KEYS[rowIndex * 4 + col];
                    boolean active = sizeKey.equals(kv.keyboardSize());
                    TextView b = button(c, sizeKey, active ? ac : surface,
                            active ? readable(ac, Color.WHITE) : readable(surface, fg));
                    b.setTextSize(12.5f);
                    b.setOnClickListener(v -> {
                        kv.setKeyboardSize(sizeKey);
                        dialog.dismiss();
                        showCategory(c, kv, "look");
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    lp.setMargins((int) dp(c, 3), (int) dp(c, 5), (int) dp(c, 3), 0);
                    sizeRow.addView(b, lp);
                }
                root.addView(sizeRow);
            }
            root.addView(header(c, "Надпись на пробеле", fg));
            String[] modes = {"layout", "app", "off"};
            String[] names = {"Раскладка", "Приложение", "Выкл"};
            LinearLayout labelRow = new LinearLayout(c);
            labelRow.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < modes.length; i++) {
                boolean active = modes[i].equals(kv.spaceLabelMode());
                TextView b = button(c, names[i], active ? ac : surface,
                        active ? readable(ac, Color.WHITE) : readable(surface, fg));
                b.setTextSize(12.5f);
                final String mode = modes[i];
                b.setOnClickListener(v -> {
                    kv.setSpaceLabelMode(mode);
                    dialog.dismiss();
                    showCategory(c, kv, "look");
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins((int) dp(c, 3), (int) dp(c, 5), (int) dp(c, 3), 0);
                labelRow.addView(b, lp);
            }
            root.addView(labelRow);
        } else if ("typing".equals(category) || "gestures".equals(category)) {
            String[][] items = "typing".equals(category) ? TYPING : GESTURES;
            for (String[] item : items) {
                final String key = item[0];
                CheckBox cb = checkbox(c, item[1], e.settings().containsKey(key) ? Boolean.TRUE.equals(e.settings().get(key)) : false, fg);
                cb.setOnCheckedChangeListener((v, checked) -> {
                    e.setSetting(key, checked);
                    kv.invalidate();
                });
                root.addView(cb);
            }
        } else if ("sound".equals(category)) {
            CheckBox sound = checkbox(c, "Звук клавиш", kv.soundEnabled(), fg);
            sound.setOnCheckedChangeListener((v, checked) -> kv.setFeedback(checked, kv.vibrateEnabled()));
            root.addView(sound);
            CheckBox vib = checkbox(c, "Вибрация клавиш", kv.vibrateEnabled(), fg);
            vib.setOnCheckedChangeListener((v, checked) -> kv.setFeedback(kv.soundEnabled(), checked));
            root.addView(vib);
        }

        LinearLayout actions = new LinearLayout(c);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        TextView back = button(c, "← Назад", surface, readable(surface, fg));
        back.setOnClickListener(v -> {
            dialog.dismiss();
            show(c, kv);
        });
        actions.addView(back, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = button(c, "Закрыть", ac, readable(ac, 0xFFFFFFFF));
        close.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = (int) dp(c, 6);
        actions.addView(close, clp);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = (int) dp(c, 14);
        root.addView(actions, alp);
        present(c, kv, dialog, root);
    }

    private static LinearLayout toggleRow(Context c, KeyboardView kv, Engine e, String[] codes, String[] names,
                                          boolean dummy, int ac, int fg, int surface) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < codes.length; i++) {
            final String code = codes[i];
            boolean active = code.equals(e.lang());
            TextView b = button(c, names[i], active ? ac : surface,
                    active ? readable(ac, Color.WHITE) : readable(surface, fg));
            b.setOnClickListener(v -> {
                kv.setLanguage(code);
                kv.syncFromEngine();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins((int) dp(c, 3), 0, (int) dp(c, 3), (int) dp(c, 8));
            row.addView(b, lp);
        }
        return row;
    }

    private static CheckBox checkbox(Context c, String text, boolean checked, int fg) {
        CheckBox cb = new CheckBox(c);
        cb.setText(text);
        cb.setTextColor(fg);
        cb.setTextSize(13.5f);
        cb.setChecked(checked);
        return cb;
    }
}
