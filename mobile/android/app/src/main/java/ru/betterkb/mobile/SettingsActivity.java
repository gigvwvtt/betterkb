package ru.betterkb.mobile;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.preference.CheckBoxPreference;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;
import androidx.preference.SeekBarPreference;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Material settings screen, grouped as a searchable scrollable list. */
public class SettingsActivity extends AppCompatActivity {
    private static final String PREFS = "betterkb_ui";
    private static final String STATE_SEARCH = "search_query";
    private Engine engine;
    private SettingsFragment fragment;
    private EditText search;
    private TextView loading;
    private boolean fragmentAttached = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        loading = findViewById(R.id.settings_loading);
        applyEdgeToEdge(findViewById(R.id.settings_root));

        search = findViewById(R.id.settings_search);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (fragment != null) fragment.applyFilter(s == null ? "" : s.toString());
            }
        });
        if (savedInstanceState != null) {
            search.setText(savedInstanceState.getString(STATE_SEARCH, ""));
        }
        prefsEngineAsync();
    }

    private void prefsEngineAsync() {
        Engine ready = EngineHolder.peek();
        if (ready != null && ready.isOpen()) {
            attachEngine(ready);
            return;
        }
        if (loading != null) loading.setVisibility(View.VISIBLE);
        findViewById(R.id.settings_fragment).setVisibility(View.GONE);
        EngineHolder.whenReady(this, e -> {
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) attachEngine(e);
        });
    }

    private void attachEngine(Engine ready) {
        engine = ready;
        if (loading != null) loading.setVisibility(View.GONE);
        View container = findViewById(R.id.settings_fragment);
        container.setVisibility(View.VISIBLE);
        if (fragmentAttached) return;
        fragmentAttached = true;
        Fragment existing = getSupportFragmentManager().findFragmentById(R.id.settings_fragment);
        if (existing instanceof SettingsFragment) {
            fragment = (SettingsFragment) existing;
        } else {
            fragment = new SettingsFragment();
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.settings_fragment, fragment)
                    .commitNowAllowingStateLoss();
        }
        if (search != null) fragment.applyFilter(search.getText().toString());
    }

    private void applyEdgeToEdge(View root) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        Window window = getWindow();
        window.setDecorFitsSystemWindows(false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        window.setNavigationBarContrastEnforced(false);
        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsets.Type.ime());
            v.setPadding(left + bars.left, top + bars.top, right + bars.right,
                    bottom + Math.max(bars.bottom, ime.bottom));
            return insets;
        });
        root.requestApplyInsets();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (search != null) {
            outState.putString(STATE_SEARCH, search.getText().toString());
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (engine != null) engine.flushState();
        BetterKbService.notifySettingsChanged();
    }

    @Override
    protected void onDestroy() {
        engine = null;
        fragment = null;
        super.onDestroy();
    }

    public static class SettingsFragment extends PreferenceFragmentCompat {
        private static final String PREFS = "betterkb_ui";
        private Engine engine;
        private SharedPreferences prefs;
        private String pendingFilter = "";

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            Context context = requireContext();
            prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            SettingsActivity activity = getActivity() instanceof SettingsActivity
                    ? (SettingsActivity) getActivity() : null;
            engine = activity != null && activity.engine != null
                    ? activity.engine : EngineHolder.get(context);
            getPreferenceManager().setSharedPreferencesName(PREFS);

            PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
            setPreferenceScreen(screen);

            buildKeyboard(screen);

            PreferenceCategory testCat = category(screen, "category_test", "Проверка ввода");
            Preference testRow = new Preference(context);
            testRow.setKey("test_input");
            testRow.setLayoutResource(R.layout.pref_test_input);
            testRow.setSelectable(false);
            testRow.setPersistent(false);
            testCat.addPreference(testRow);

            buildLanguage(screen);
            buildLook(screen);
            buildThemes(screen);
            buildGestures(screen);
            buildTyping(screen);
            buildDictionary(screen);
            buildSound(screen);

            applyFilter(pendingFilter);
        }

        private void buildKeyboard(PreferenceScreen screen) {
            PreferenceCategory cat = category(screen, "category_keyboard", "Клавиатура");
            Preference enable = new Preference(requireContext());
            enable.setKey("enable_keyboard");
            enable.setTitle("Включить клавиатуру");
            enable.setSummary("Открыть системные настройки ввода");
            enable.setPersistent(false);
            enable.setOnPreferenceClickListener(p -> {
                try {
                    startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
                } catch (Exception ignored) {
                    showPicker();
                }
                return true;
            });
            cat.addPreference(enable);
            Preference pick = new Preference(requireContext());
            pick.setKey("pick_keyboard");
            pick.setTitle("Выбрать клавиатуру");
            pick.setSummary("Показать список доступных клавиатур");
            pick.setPersistent(false);
            pick.setOnPreferenceClickListener(p -> {
                showPicker();
                return true;
            });
            cat.addPreference(pick);
        }

        private void showPicker() {
            InputMethodManager imm = (InputMethodManager) requireContext()
                    .getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        }

        private void buildLanguage(PreferenceScreen screen) {
            PreferenceCategory cat = category(screen, "category_language", "Языки");
            final ListPreference lang = listPreference(cat, "language", "Язык",
                    new String[]{"Русский", "English"},
                    new String[]{"ru", "en"}, engine.lang());
            lang.setOnPreferenceChangeListener((p, v) -> {
                String code = String.valueOf(v);
                engine.setLanguage(code);
                prefs.edit().putString("language", code).apply();
                engine.flushState();
                ((ListPreference) p).setValue(code);
                notifyService();
                return true;
            });
            CheckBoxPreference phonetic = checkbox(cat, "phonetic",
                    "Фонетическая русская раскладка", engine.phonetic());
            phonetic.setOnPreferenceChangeListener((p, v) -> {
                boolean on = Boolean.TRUE.equals(v);
                engine.setPhonetic(on);
                engine.flushState();
                notifyService();
                return true;
            });
        }

        private void buildLook(PreferenceScreen screen) {
            PreferenceCategory cat = category(screen, "category_look", "Вид");
            final ListPreference size = listPreference(cat, "keyboard_size",
                    "Размер клавиатуры", KeyboardSize.KEYS, KeyboardSize.KEYS,
                    KeyboardSize.normalize(prefs.getString("keyboard_size", "M")));
            size.setOnPreferenceChangeListener((p, v) -> {
                String key = String.valueOf(v);
                prefs.edit().putString("keyboard_size", key).apply();
                ((ListPreference) p).setValue(key);
                notifyService();
                return true;
            });

            String curLabel = prefs.getString("space_label", "layout");
            final ListPreference label = listPreference(cat, "space_label",
                    "Надпись на пробеле",
                    new String[]{"Раскладка", "Приложение", "Выкл"},
                    new String[]{"layout", "app", "off"},
                    "app".equals(curLabel) || "off".equals(curLabel) ? curLabel : "layout");
            label.setOnPreferenceChangeListener((p, v) -> {
                String mode = String.valueOf(v);
                prefs.edit().putString("space_label", mode).apply();
                ((ListPreference) p).setValue(mode);
                notifyService();
                return true;
            });

            CheckBoxPreference boxed = checkbox(cat, "boxed_keys", "Рамки клавиш",
                    prefs.getBoolean("boxed_keys", false));
            boxed.setOnPreferenceChangeListener((p, v) -> {
                prefs.edit().putBoolean("boxed_keys", Boolean.TRUE.equals(v)).apply();
                notifyService();
                return true;
            });

            String[] fontNames = {"Gilroy Medium", "Gilroy Bold", "Roboto Medium", "Roboto Regular",
                    "Fira Sans", "Montserrat", "Oswald", "Titillium Web", "Zilla Slab"};
            String[] fontValues = {"Gilroy-Medium.ttf", "Gilroy-Bold.otf", "Roboto-Medium.ttf",
                    "Roboto-Regular.ttf", "FiraSans-Regular.ttf", "Montserrat-Regular.ttf",
                    "Oswald-Regular.ttf", "TitilliumWeb-Regular.ttf", "ZillaSlab-Medium.ttf"};
            final ListPreference font = listPreference(cat, "keyboard_font",
                    "Шрифт клавиатуры", fontNames, fontValues,
                    prefs.getString("keyboard_font", "Gilroy-Medium.ttf"));
            font.setOnPreferenceChangeListener((p, v) -> {
                String file = String.valueOf(v);
                prefs.edit().putString("keyboard_font", file).apply();
                ((ListPreference) p).setValue(file);
                notifyService();
                return true;
            });
        }

        private void buildThemes(PreferenceScreen screen) {
            PreferenceCategory cat = category(screen, "category_themes", "Темы");
            List<Engine.Theme> list = engine.themes();
            String[] names = new String[list.size()];
            String[] values = new String[list.size()];
            for (int i = 0; i < list.size(); i++) {
                names[i] = list.get(i).name;
                values[i] = list.get(i).key;
            }
            final ListPreference themes = listPreference(cat, "theme", "Тема клавиатуры",
                    names, values, engine.theme().key);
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
        }

        private void buildGestures(PreferenceScreen screen) {
            PreferenceCategory cat = category(screen, "category_gestures", "Жесты");
            addEngineToggle(cat, "swipe_typing", "Свайп-набор слов");
            addEngineToggle(cat, "swipeLeft", "Свайп влево удаляет слово");
            addEngineToggle(cat, "swipeRightToAddSpace", "Свайп вправо добавляет пробел/точку");
            addEngineToggle(cat, "holdSwipeDelete", "Свайп-удержание для удаления");
            addEngineToggle(cat, "record_gestures", "Записывать жесты свайпа");
        }

        private void buildTyping(PreferenceScreen screen) {
            PreferenceCategory cat = category(screen, "category_typing", "Набор");
            addEngineToggle(cat, "autoCapsBox", "Заглавные в начале фразы");
            addEngineToggle(cat, "next_word_predictions", "Предсказание следующего слова");
            addEngineToggle(cat, "emoji_suggestions", "Подсказки эмодзи по словам");
            addEngineToggle(cat, "clipboard_suggestions", "Подсказки из буфера обмена");
            addEngineToggle(cat, "auto_yo", "Автоматическая ё в свайпе и подсказках");
            addEngineToggle(cat, "typo_guard", "Не запоминать вероятные опечатки");
            addEngineToggle(cat, "auto_learn", "Автообучение новым словам");
            addEngineToggle(cat, "auto_correct", "Автокоррекция");
            addEngineToggle(cat, "autocorrect_after_punctuation",
                    "Автокоррекция после знака");
            addEngineToggle(cat, "doubleSpaceTapAddsPunctuation", "Двойной пробел — точка");
            addEngineToggle(cat, "multipleSpaceTapAddsPunctuation", "Двойной пробел продолжает добавлять знаки");
            addEngineToggle(cat, "smart_space", "Автопробел после знака");
            addEngineToggle(cat, "backspace_undo_autocorrection",
                    "Backspace отменяет автокоррекцию");
        }

        private void buildDictionary(PreferenceScreen screen) {
            PreferenceCategory cat = category(screen, "category_dictionary", "Словарь");
            Preference info = new Preference(requireContext());
            info.setKey("dictionary_info");
            info.setTitle("Слова пользователя");
            info.setSummary("Слов: " + engine.userWords().size()
                    + " · заблокировано: " + engine.blockedWords().size());
            info.setPersistent(false);
            cat.addPreference(info);

            Preference dictionary = new Preference(requireContext());
            dictionary.setKey("open_dictionary");
            dictionary.setTitle("Словарь и экспорт/импорт");
            dictionary.setSummary("Слова пользователя, блокировка, экспорт JSON/TXT");
            dictionary.setPersistent(false);
            dictionary.setOnPreferenceClickListener(p -> {
                UiDialogs.showDictionary(requireContext(), null);
                return true;
            });
            cat.addPreference(dictionary);

            addDictionaryAction(cat, "dictionary_add", "Добавить слово", "Добавить",
                    "Добавлено", word -> engine.addWord(word));
            addDictionaryAction(cat, "dictionary_remove", "Удалить слово", "Удалить",
                    "Удалено", word -> engine.removeWord(word));
            addDictionaryAction(cat, "dictionary_block", "Заблокировать слово",
                    "Заблокировать", "Заблокировано", word -> engine.blockWord(word));
            addDictionaryAction(cat, "dictionary_unblock", "Разблокировать слово",
                    "Разблокировать", "Разблокировано", word -> engine.unblockWord(word));
        }

        private void addDictionaryAction(PreferenceGroup parent, String key, String title,
                String positiveButton, String donePrefix, Consumer<String> action) {
            EditTextPreference pref = new EditTextPreference(requireContext());
            pref.setKey(key);
            pref.setTitle(title);
            pref.setDialogTitle(title);
            pref.setPositiveButtonText(positiveButton);
            pref.setNegativeButtonText("Отмена");
            pref.setPersistent(false);
            pref.setOnPreferenceChangeListener((p, v) -> {
                String w = String.valueOf(v).trim();
                if (!w.isEmpty()) {
                    action.accept(w);
                    engine.flushState();
                    notifyService();
                    toast(donePrefix + ": " + w);
                }
                reload();
                return false;
            });
            parent.addPreference(pref);
        }

        private void buildSound(PreferenceScreen screen) {
            PreferenceCategory cat = category(screen, "category_sound", "Звук");
            CheckBoxPreference sound = checkbox(cat, "sound", "Звук клавиш",
                    prefs.getBoolean("sound", true));
            sound.setOnPreferenceChangeListener((p, v) -> {
                prefs.edit().putBoolean("sound", Boolean.TRUE.equals(v)).apply();
                notifyService();
                return true;
            });
            CheckBoxPreference vibrate = checkbox(cat, "vibrate", "Вибрация клавиш",
                    prefs.getBoolean("vibrate", true));
            vibrate.setOnPreferenceChangeListener((p, v) -> {
                prefs.edit().putBoolean("vibrate", Boolean.TRUE.equals(v)).apply();
                notifyService();
                return true;
            });
            SeekBarPreference volume = new SeekBarPreference(requireContext());
            volume.setKey("sound_volume");
            volume.setTitle("Громкость звука клавиш");
            volume.setSummary("0–100%");
            volume.setPersistent(false);
            volume.setMin(0);
            volume.setMax(100);
            volume.setSeekBarIncrement(10);
            volume.setShowValue(true);
            volume.setValue(prefs.getInt("sound_volume", 60));
            volume.setOnPreferenceChangeListener((p, v) -> {
                int value = v instanceof Integer ? (Integer) v : 60;
                prefs.edit().putInt("sound_volume", Math.max(0, Math.min(100, value))).apply();
                notifyService();
                return true;
            });
            cat.addPreference(volume);
        }

        private void addEngineToggle(PreferenceGroup parent, String key, String title) {
            boolean value = Boolean.TRUE.equals(engine.settings().get(key));
            CheckBoxPreference cb = checkbox(parent, key, title, value);
            cb.setOnPreferenceChangeListener((p, v) -> {
                boolean on = Boolean.TRUE.equals(v);
                engine.setSetting(key, on);
                engine.flushState();
                notifyService();
                return true;
            });
        }

        private ListPreference listPreference(PreferenceGroup parent, String key, String title,
                String[] entries, String[] values, String current) {
            final ListPreference pref = new ListPreference(requireContext());
            pref.setKey(key);
            pref.setTitle(title);
            pref.setEntries(entries);
            pref.setEntryValues(values);
            pref.setPersistent(false);
            pref.setValue(current);
            pref.setSummary("%s");
            parent.addPreference(pref);
            return pref;
        }

        private PreferenceCategory category(PreferenceGroup parent, String key, String title) {
            PreferenceCategory cat = new PreferenceCategory(requireContext());
            cat.setKey(key);
            cat.setTitle(title);
            cat.setPersistent(false);
            parent.addPreference(cat);
            return cat;
        }

        private CheckBoxPreference checkbox(PreferenceGroup parent, String key, String title,
                boolean checked) {
            CheckBoxPreference cb = new CheckBoxPreference(requireContext());
            cb.setKey(key);
            cb.setTitle(title);
            cb.setPersistent(false);
            cb.setChecked(checked);
            parent.addPreference(cb);
            return cb;
        }

        void applyFilter(String query) {
            pendingFilter = query == null ? "" : query;
            PreferenceScreen screen = getPreferenceScreen();
            if (screen == null) return;
            String q = pendingFilter.trim().toLowerCase(Locale.ROOT);
            for (int i = 0; i < screen.getPreferenceCount(); i++) {
                Preference pref = screen.getPreference(i);
                if (pref instanceof PreferenceCategory) {
                    PreferenceCategory cat = (PreferenceCategory) pref;
                    boolean categoryMatches = !q.isEmpty() && contains(cat.getTitle(), q);
                    boolean any = false;
                    for (int j = 0; j < cat.getPreferenceCount(); j++) {
                        Preference child = cat.getPreference(j);
                        boolean visible = q.isEmpty() || categoryMatches || matches(child, q);
                        child.setVisible(visible);
                        if (visible) any = true;
                    }
                    cat.setVisible(any);
                } else {
                    pref.setVisible(q.isEmpty() || matches(pref, q));
                }
            }
        }

        private boolean matches(Preference pref, String q) {
            return contains(pref.getTitle(), q)
                    || contains(pref.getSummary(), q)
                    || contains(pref.getKey(), q);
        }

        private boolean contains(CharSequence text, String q) {
            return text != null && text.toString().toLowerCase(Locale.ROOT).contains(q);
        }

        private void notifyService() {
            BetterKbService.notifySettingsChanged();
        }

        private void reload() {
            requireActivity().recreate();
        }

        private void toast(String msg) {
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
        }
    }
}
