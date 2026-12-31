package ru.betterkb.mobile;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.WindowInsets;
import android.preference.CheckBoxPreference;
import android.preference.EditTextPreference;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceCategory;
import android.preference.PreferenceGroup;
import android.preference.PreferenceScreen;
import android.provider.Settings;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import java.util.List;

/** Native Android PreferenceActivity settings, grouped as a scrollable list. */
public class SettingsActivity extends PreferenceActivity {
    private static final String PREFS = "betterkb_ui";
    private Engine engine;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        engine = EngineHolder.get(this);

        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(this);
        setPreferenceScreen(screen);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (getWindow() != null) getWindow().setDecorFitsSystemWindows(false);
            View list = getListView();
            TypedValue tv = new TypedValue();
            int actionBarPx = 0;
            if (getTheme().resolveAttribute(android.R.attr.actionBarSize, tv, true)) {
                actionBarPx = TypedValue.complexToDimensionPixelSize(tv.data,
                        getResources().getDisplayMetrics());
            }
            final int topExtra = actionBarPx;
            list.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(0, bars.top + topExtra, 0, bars.bottom);
                return insets;
            });
            list.requestApplyInsets();
        }

        buildKeyboard(screen);

        PreferenceCategory testCat = category(screen, "Проверка ввода");
        Preference testRow = new Preference(this);
        testRow.setLayoutResource(R.layout.pref_test_input);
        testRow.setSelectable(false);
        testCat.addPreference(testRow);

        buildLanguage(screen);
        buildLook(screen);
        buildThemes(screen);
        buildGestures(screen);
        buildTyping(screen);
        buildDictionary(screen);
        buildSound(screen);
    }

    private void buildKeyboard(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "Клавиатура");
        Preference enable = new Preference(this);
        enable.setTitle("Включить клавиатуру");
        enable.setSummary("Открыть системные настройки ввода");
        enable.setOnPreferenceClickListener(p -> {
            try {
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
            } catch (Exception ignored) {
                showPicker();
            }
            return true;
        });
        cat.addPreference(enable);
        Preference pick = new Preference(this);
        pick.setTitle("Выбрать клавиатуру");
        pick.setSummary("Показать список доступных клавиатур");
        pick.setOnPreferenceClickListener(p -> {
            showPicker();
            return true;
        });
        cat.addPreference(pick);
    }

    private void showPicker() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.showInputMethodPicker();
    }

    private void buildLanguage(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "Языки");
        final ListPreference lang = new ListPreference(this);
        lang.setTitle("Язык");
        lang.setEntries(new String[]{"Русский", "English"});
        lang.setEntryValues(new String[]{"ru", "en"});
        lang.setPersistent(false);
        lang.setValue(engine.lang());
        lang.setSummary("%s");
        lang.setOnPreferenceChangeListener((p, v) -> {
            String code = String.valueOf(v);
            engine.setLanguage(code);
            prefs.edit().putString("language", code).apply();
            engine.flushState();
            ((ListPreference) p).setValue(code);
            notifyService();
            return true;
        });
        cat.addPreference(lang);
        CheckBoxPreference phonetic = checkbox(cat, "Фонетическая русская раскладка", engine.phonetic());
        phonetic.setOnPreferenceChangeListener((p, v) -> {
            boolean on = Boolean.TRUE.equals(v);
            engine.setPhonetic(on);
            engine.flushState();
            notifyService();
            return true;
        });
    }

    private void buildLook(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "Вид");
        final ListPreference size = new ListPreference(this);
        size.setTitle("Размер клавиатуры");
        size.setEntries(KeyboardSize.KEYS);
        size.setEntryValues(KeyboardSize.KEYS);
        size.setPersistent(false);
        size.setValue(KeyboardSize.normalize(prefs.getString("keyboard_size", "M")));
        size.setSummary("%s");
        size.setOnPreferenceChangeListener((p, v) -> {
            String key = String.valueOf(v);
            prefs.edit().putString("keyboard_size", key).apply();
            ((ListPreference) p).setValue(key);
            notifyService();
            return true;
        });
        cat.addPreference(size);

        final ListPreference label = new ListPreference(this);
        label.setTitle("Надпись на пробеле");
        label.setEntries(new String[]{"Раскладка", "Приложение", "Выкл"});
        label.setEntryValues(new String[]{"layout", "app", "off"});
        label.setPersistent(false);
        String curLabel = prefs.getString("space_label", "layout");
        label.setValue("app".equals(curLabel) || "off".equals(curLabel) ? curLabel : "layout");
        label.setSummary("%s");
        label.setOnPreferenceChangeListener((p, v) -> {
            String mode = String.valueOf(v);
            prefs.edit().putString("space_label", mode).apply();
            ((ListPreference) p).setValue(mode);
            notifyService();
            return true;
        });
        cat.addPreference(label);

        CheckBoxPreference boxed = checkbox(cat, "Рамки клавиш", prefs.getBoolean("boxed_keys", false));
        boxed.setOnPreferenceChangeListener((p, v) -> {
            prefs.edit().putBoolean("boxed_keys", Boolean.TRUE.equals(v)).apply();
            notifyService();
            return true;
        });

        final ListPreference font = new ListPreference(this);
        font.setTitle("Шрифт клавиатуры");
        String[] fontNames = {"Gilroy Medium", "Gilroy Bold", "Roboto Medium", "Roboto Regular",
                "Fira Sans", "Montserrat", "Oswald", "Titillium Web", "Zilla Slab"};
        String[] fontValues = {"Gilroy-Medium.ttf", "Gilroy-Bold.otf", "Roboto-Medium.ttf",
                "Roboto-Regular.ttf", "FiraSans-Regular.ttf", "Montserrat-Regular.ttf",
                "Oswald-Regular.ttf", "TitilliumWeb-Regular.ttf", "ZillaSlab-Medium.ttf"};
        font.setEntries(fontNames);
        font.setEntryValues(fontValues);
        font.setPersistent(false);
        String curFont = prefs.getString("keyboard_font", "Gilroy-Medium.ttf");
        font.setValue(curFont);
        font.setSummary("%s");
        font.setOnPreferenceChangeListener((p, v) -> {
            String file = String.valueOf(v);
            prefs.edit().putString("keyboard_font", file).apply();
            ((ListPreference) p).setValue(file);
            notifyService();
            return true;
        });
        cat.addPreference(font);
    }

    private void buildThemes(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "Темы");
        List<Engine.Theme> list = engine.themes();
        String[] names = new String[list.size()];
        String[] values = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            names[i] = list.get(i).name;
            values[i] = list.get(i).key;
        }
        final ListPreference themes = new ListPreference(this);
        themes.setTitle("Тема клавиатуры");
        themes.setEntries(names);
        themes.setEntryValues(values);
        themes.setPersistent(false);
        themes.setValue(engine.theme().key);
        themes.setSummary("%s");
        themes.setOnPreferenceChangeListener((p, v) -> {
            String key = String.valueOf(v);
            if (engine.setTheme(key)) {
                prefs.edit().putString("theme", key).apply();
                engine.flushState();
                ((ListPreference) p).setValue(key);
                notifyService();
            }
            return true;
        });
        cat.addPreference(themes);
    }

    private void buildGestures(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "Жесты");
        addEngineToggle(cat, "swipe_typing", "Свайп-набор слов");
        addEngineToggle(cat, "swipeLeft", "Свайп влево удаляет слово");
        addEngineToggle(cat, "swipeRightToAddSpace", "Свайп вправо добавляет пробел/точку");
        addEngineToggle(cat, "holdSwipeDelete", "Свайп-удержание для удаления");
        addEngineToggle(cat, "record_gestures", "Записывать жесты свайпа");
    }

    private void buildTyping(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "Набор");
        addEngineToggle(cat, "autoCapsBox", "Заглавные в начале фразы");
        addEngineToggle(cat, "next_word_predictions", "Предсказание следующего слова");
        addEngineToggle(cat, "emoji_suggestions", "Подсказки эмодзи по словам");
        addEngineToggle(cat, "clipboard_suggestions", "Подсказки из буфера обмена");
        addEngineToggle(cat, "auto_yo", "Автоматическая ё в свайпе и подсказках");
        addEngineToggle(cat, "typo_guard", "Не запоминать вероятные опечатки");
        addEngineToggle(cat, "auto_learn", "Автообучение новым словам");
        addEngineToggle(cat, "auto_correct", "Автокоррекция");
        addEngineToggle(cat, "autocorrect_after_punctuation", "Автокоррекция после знака");
        addEngineToggle(cat, "doubleSpaceTapAddsPunctuation", "Двойной пробел — точка");
        addEngineToggle(cat, "smart_space", "Автопробел после знака");
        addEngineToggle(cat, "backspace_undo_autocorrection", "Backspace отменяет автокоррекцию");
    }

    private void buildDictionary(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "Словарь");
        Preference info = new Preference(this);
        info.setTitle("Слова пользователя");
        info.setSummary("Слов: " + engine.userWords().size()
                + " · заблокировано: " + engine.blockedWords().size());
        cat.addPreference(info);

        EditTextPreference add = new EditTextPreference(this);
        add.setTitle("Добавить слово");
        add.setDialogTitle("Добавить слово");
        add.setPositiveButtonText("Добавить");
        add.setNegativeButtonText("Отмена");
        add.setPersistent(false);
        add.setOnPreferenceChangeListener((p, v) -> {
            String w = String.valueOf(v).trim();
            if (!w.isEmpty()) {
                engine.addWord(w);
                engine.flushState();
                notifyService();
                toast("Добавлено: " + w);
            }
            reload();
            return false;
        });
        cat.addPreference(add);

        EditTextPreference remove = new EditTextPreference(this);
        remove.setTitle("Удалить слово");
        remove.setDialogTitle("Удалить слово");
        remove.setPositiveButtonText("Удалить");
        remove.setNegativeButtonText("Отмена");
        remove.setPersistent(false);
        remove.setOnPreferenceChangeListener((p, v) -> {
            String w = String.valueOf(v).trim();
            if (!w.isEmpty()) {
                engine.removeWord(w);
                engine.flushState();
                notifyService();
                toast("Удалено: " + w);
            }
            reload();
            return false;
        });
        cat.addPreference(remove);

        EditTextPreference block = new EditTextPreference(this);
        block.setTitle("Заблокировать слово");
        block.setDialogTitle("Заблокировать слово");
        block.setPositiveButtonText("Заблокировать");
        block.setNegativeButtonText("Отмена");
        block.setPersistent(false);
        block.setOnPreferenceChangeListener((p, v) -> {
            String w = String.valueOf(v).trim();
            if (!w.isEmpty()) {
                engine.blockWord(w);
                engine.flushState();
                notifyService();
                toast("Заблокировано: " + w);
            }
            reload();
            return false;
        });
        cat.addPreference(block);

        EditTextPreference unblock = new EditTextPreference(this);
        unblock.setTitle("Разблокировать слово");
        unblock.setDialogTitle("Разблокировать слово");
        unblock.setPositiveButtonText("Разблокировать");
        unblock.setNegativeButtonText("Отмена");
        unblock.setPersistent(false);
        unblock.setOnPreferenceChangeListener((p, v) -> {
            String w = String.valueOf(v).trim();
            if (!w.isEmpty()) {
                engine.unblockWord(w);
                engine.flushState();
                notifyService();
                toast("Разблокировано: " + w);
            }
            reload();
            return false;
        });
        cat.addPreference(unblock);
    }

    private void buildSound(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "Звук");
        CheckBoxPreference sound = checkbox(cat, "Звук клавиш", prefs.getBoolean("sound", true));
        sound.setOnPreferenceChangeListener((p, v) -> {
            prefs.edit().putBoolean("sound", Boolean.TRUE.equals(v)).apply();
            notifyService();
            return true;
        });
        CheckBoxPreference vibrate = checkbox(cat, "Вибрация клавиш", prefs.getBoolean("vibrate", true));
        vibrate.setOnPreferenceChangeListener((p, v) -> {
            prefs.edit().putBoolean("vibrate", Boolean.TRUE.equals(v)).apply();
            notifyService();
            return true;
        });
    }

    private void addEngineToggle(PreferenceGroup parent, String key, String title) {
        boolean value = Boolean.TRUE.equals(engine.settings().get(key));
        CheckBoxPreference cb = checkbox(parent, title, value);
        cb.setOnPreferenceChangeListener((p, v) -> {
            boolean on = Boolean.TRUE.equals(v);
            engine.setSetting(key, on);
            engine.flushState();
            notifyService();
            return true;
        });
    }

    private PreferenceCategory category(PreferenceGroup parent, String title) {
        PreferenceCategory cat = new PreferenceCategory(this);
        cat.setTitle(title);
        parent.addPreference(cat);
        return cat;
    }

    private CheckBoxPreference checkbox(PreferenceGroup parent, String title, boolean checked) {
        CheckBoxPreference cb = new CheckBoxPreference(this);
        cb.setTitle(title);
        cb.setPersistent(false);
        cb.setChecked(checked);
        parent.addPreference(cb);
        return cb;
    }

    private void notifyService() {
        BetterKbService.notifySettingsChanged();
    }

    private void reload() {
        recreate();
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (engine != null) engine.flushState();
        notifyService();
    }

    @Override
    protected void onDestroy() {
        engine = null;
        super.onDestroy();
    }
}
