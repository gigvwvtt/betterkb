package ru.betterkb.mobile;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Native dark settings screen with category tabs and an inline keyboard test field. */
public class SettingsActivity extends Activity {
    private static final String PREFS = "betterkb_ui";
    private Engine engine;
    private SharedPreferences prefs;
    private LinearLayout content;
    private LinearLayout tabs;
    private EditText testInput;
    private String currentCategory = "lang";
    private int colorBg, colorFg, colorCard, colorAccent;
    private float density;

    private static final String[][] CATEGORIES = {
            {"Языки", "lang"}, {"Вид", "look"}, {"Темы", "themes"}, {"Жесты", "gestures"},
            {"Набор", "typing"}, {"Словарь", "dict"}, {"Звук", "sound"}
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        engine = new Engine(EngineData.ensure(this), prefs.getString("language", "ru"));
        String savedTheme = prefs.getString("theme", "");
        if (!savedTheme.isEmpty()) engine.setTheme(savedTheme);
        String savedLang = prefs.getString("language", "");
        if (!savedLang.isEmpty()) engine.setLanguage(savedLang);
        engine.refresh();

        Engine.Theme t = engine.theme();
        colorBg = t.dark ? Color.BLACK : 0xFFF7F5FA;
        colorFg = t.dark ? 0xFFEDE7F6 : 0xFF1C1B1F;
        colorCard = t.dark ? 0xFF1C1C1E : 0xFFEAE7F0;
        colorAccent = t.actionBg | 0xFF000000;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(10));
        root.setBackgroundColor(colorBg);
        setContentView(root);
        EdgeToEdge.apply(this, root);

        TextView title = new TextView(this);
        title.setText("betterkb");
        title.setTextColor(colorFg);
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        testInput = new EditText(this);
        testInput.setHint("Проверь ввод здесь…");
        testInput.setHintTextColor(0xFF8E8E93);
        testInput.setTextColor(colorFg);
        testInput.setTextSize(16f);
        testInput.setMinLines(2);
        testInput.setMaxLines(4);
        testInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        testInput.setBackground(rounded(colorCard, dp(12), 0));
        testInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.topMargin = dp(8);
        root.addView(testInput, inputLp);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(tabs);
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabsLp.topMargin = dp(8);
        root.addView(hs, tabsLp);

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(8), 0, dp(8));
        scroll.addView(content);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scroll, scrollLp);

        TextView done = button("Готово", colorAccent, readable(colorAccent, Color.WHITE));
        done.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams doneLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        doneLp.topMargin = dp(6);
        root.addView(done, doneLp);

        rebuildTabs();
        rebuildContent();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (engine != null) engine.flushState();
        BetterKbService.notifySettingsChanged();
    }

    @Override
    protected void onDestroy() {
        if (engine != null) {
            engine.close();
            engine = null;
        }
        super.onDestroy();
    }

    private void rebuildTabs() {
        tabs.removeAllViews();
        for (String[] cat : CATEGORIES) {
            boolean active = cat[1].equals(currentCategory);
            TextView b = button(cat[0], active ? colorAccent : colorCard,
                    active ? readable(colorAccent, Color.WHITE) : readable(colorCard, colorFg));
            b.setTextSize(13f);
            b.setPadding(dp(12), dp(8), dp(12), dp(8));
            b.setOnClickListener(v -> {
                currentCategory = cat[1];
                rebuildTabs();
                rebuildContent();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(6);
            tabs.addView(b, lp);
        }
    }

    private void rebuildContent() {
        content.removeAllViews();
        switch (currentCategory) {
            case "lang": buildLanguage(); break;
            case "look": buildLook(); break;
            case "themes": buildThemes(); break;
            case "gestures": buildToggles(GESTURES); break;
            case "typing": buildToggles(TYPING); break;
            case "dict": buildDictionary(); break;
            case "sound": buildSound(); break;
            default: break;
        }
    }

    private void buildLanguage() {
        content.addView(section("Язык"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] codes = {"ru", "en"};
        String[] names = {"Русский", "English"};
        for (int i = 0; i < codes.length; i++) {
            final String code = codes[i];
            boolean active = code.equals(engine.lang());
            TextView b = button(names[i], active ? colorAccent : colorCard,
                    active ? readable(colorAccent, Color.WHITE) : readable(colorCard, colorFg));
            b.setOnClickListener(v -> {
                engine.setLanguage(code);
                engine.flushState();
                prefs.edit().putString("language", code).apply();
                BetterKbService.notifySettingsChanged();
                rebuildContent();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), dp(4), dp(3), dp(4));
            row.addView(b, lp);
        }
        content.addView(row);

        CheckBox phonetic = checkbox("Фонетическая русская раскладка", engine.phonetic());
        phonetic.setOnCheckedChangeListener((v, checked) -> {
            engine.setPhonetic(checked);
            engine.flushState();
            BetterKbService.notifySettingsChanged();
        });
        content.addView(phonetic);
    }

    private void buildLook() {
        content.addView(section("Размер клавиатуры"));
        String currentSize = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        for (int rowIndex = 0; rowIndex < 2; rowIndex++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 4; col++) {
                final String key = KeyboardSize.KEYS[rowIndex * 4 + col];
                boolean active = key.equals(currentSize);
                TextView b = button(key, active ? colorAccent : colorCard,
                        active ? readable(colorAccent, Color.WHITE) : readable(colorCard, colorFg));
                b.setOnClickListener(v -> {
                    prefs.edit().putString("keyboard_size", key).apply();
                    BetterKbService.notifySettingsChanged();
                    rebuildContent();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(3), dp(4), dp(3), dp(4));
                row.addView(b, lp);
            }
            content.addView(row);
        }

        content.addView(section("Надпись на пробеле"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] modes = {"layout", "app", "off"};
        String[] names = {"Раскладка", "Приложение", "Выкл"};
        String currentLabel = prefs.getString("space_label", "layout");
        for (int i = 0; i < modes.length; i++) {
            final String mode = modes[i];
            boolean active = mode.equals(currentLabel);
            TextView b = button(names[i], active ? colorAccent : colorCard,
                    active ? readable(colorAccent, Color.WHITE) : readable(colorCard, colorFg));
            b.setOnClickListener(v -> {
                prefs.edit().putString("space_label", mode).apply();
                BetterKbService.notifySettingsChanged();
                rebuildContent();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), dp(4), dp(3), dp(4));
            row.addView(b, lp);
        }
        content.addView(row);
    }

    private void buildThemes() {
        content.addView(section("Темы Fleksy (" + engine.themes().size() + ")"));
        String current = engine.theme().key;
        List<Engine.Theme> list = new ArrayList<>(engine.themes());
        for (Engine.Theme th : list) {
            boolean active = th.key.equals(current);
            TextView b = button((active ? "★ " : "   ") + th.name + (th.dark ? "  🌙" : "  ☀"),
                    active ? colorAccent : colorCard,
                    active ? readable(colorAccent, Color.WHITE) : readable(colorCard, colorFg));
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setTextSize(13f);
            b.setOnClickListener(v -> {
                if (engine.setTheme(th.key)) {
                    engine.flushState();
                    prefs.edit().putString("theme", th.key).apply();
                    BetterKbService.notifySettingsChanged();
                    refreshPalette();
                    rebuildContent();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(4);
            content.addView(b, lp);
        }
    }

    private void buildToggles(String[][] items) {
        for (String[] item : items) {
            final String key = item[0];
            Boolean cur = engine.settings().get(key);
            CheckBox cb = checkbox(item[1], cur != null && cur);
            cb.setOnCheckedChangeListener((v, checked) -> {
                engine.setSetting(key, checked);
                engine.flushState();
                BetterKbService.notifySettingsChanged();
            });
            content.addView(cb);
        }
    }

    private void buildDictionary() {
        content.addView(section("Словарь пользователя"));
        TextView info = new TextView(this);
        info.setTextColor(colorFg);
        info.setTextSize(13f);
        info.setText("Слов: " + engine.userWords().size() + " · заблокировано: " + engine.blockedWords().size());
        content.addView(info);

        EditText word = new EditText(this);
        word.setHint("Слово");
        word.setHintTextColor(0xFF8E8E93);
        word.setTextColor(colorFg);
        word.setSingleLine(true);
        word.setBackground(rounded(colorCard, dp(10), 0));
        word.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams wordLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wordLp.topMargin = dp(6);
        content.addView(word, wordLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[][] actions = {{"Добавить", "add"}, {"Удалить", "remove"}, {"Блок", "block"}, {"Разблок", "unblock"}};
        for (String[] act : actions) {
            TextView b = button(act[0], colorCard, readable(colorCard, colorFg));
            b.setTextSize(12f);
            b.setOnClickListener(v -> {
                String w = word.getText().toString().trim();
                if (w.isEmpty()) return;
                switch (act[1]) {
                    case "add": engine.addWord(w); break;
                    case "remove": engine.removeWord(w); break;
                    case "block": engine.blockWord(w); break;
                    default: engine.unblockWord(w); break;
                }
                engine.flushState();
                word.setText("");
                BetterKbService.notifySettingsChanged();
                rebuildContent();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(2), dp(6), dp(2), dp(2));
            row.addView(b, lp);
        }
        content.addView(row);
    }

    private void buildSound() {
        CheckBox sound = checkbox("Звук клавиш", prefs.getBoolean("sound", true));
        sound.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putBoolean("sound", checked).apply();
            BetterKbService.notifySettingsChanged();
        });
        content.addView(sound);
        CheckBox vib = checkbox("Вибрация клавиш", prefs.getBoolean("vibrate", true));
        vib.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putBoolean("vibrate", checked).apply();
            BetterKbService.notifySettingsChanged();
        });
        content.addView(vib);
    }

    private void refreshPalette() {
        Engine.Theme t = engine.theme();
        colorBg = t.dark ? Color.BLACK : 0xFFF7F5FA;
        colorFg = t.dark ? 0xFFEDE7F6 : 0xFF1C1B1F;
        colorCard = t.dark ? 0xFF1C1C1E : 0xFFEAE7F0;
        colorAccent = t.actionBg | 0xFF000000;
        View root = ((ViewGroup) getWindow().getDecorView().findViewById(android.R.id.content)).getChildAt(0);
        if (root != null) root.setBackgroundColor(colorBg);
        rebuildTabs();
    }

    private TextView section(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(colorFg);
        tv.setTextSize(15f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, dp(10), 0, dp(4));
        return tv;
    }

    private TextView button(String label, int bg, int fgColor) {
        TextView v = new TextView(this);
        v.setText(label);
        v.setTextColor(fgColor);
        v.setTextSize(13.5f);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(12), dp(10), dp(12), dp(10));
        v.setBackground(rounded(bg, dp(12), 0));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    private CheckBox checkbox(String text, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(text);
        cb.setTextColor(colorFg);
        cb.setTextSize(14f);
        cb.setChecked(checked);
        return cb;
    }

    private GradientDrawable rounded(int color, float radius, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        if (strokeColor != 0) d.setStroke(Math.max(1, dp(1)), strokeColor);
        return d;
    }

    private int readable(int bg, int preferred) {
        double l1 = lum(bg), l2 = lum(preferred);
        if ((Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05) >= 2.4) return preferred;
        return l1 > 0.5 ? 0xFF111827 : 0xFFFFFFFF;
    }

    private static double lum(int c) {
        double r = ((c >> 16) & 0xFF) / 255.0;
        double g = ((c >> 8) & 0xFF) / 255.0;
        double b = (c & 0xFF) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private int dp(float v) {
        return Math.round(v * density);
    }
}
