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
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.settings.HapticSettings;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.ui.KeyboardSize;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import ru.betterkb.mobile.ui.UiDialogs;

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

            PreferenceCategory testCat = category(screen, "category_test",
                    context.getString(R.string.category_test));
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
            buildQuickActions(screen);
            buildFeatureFlags(screen);

            applyFilter(pendingFilter);
        }

        private void buildKeyboard(PreferenceScreen screen) {
            Context context = requireContext();
            PreferenceCategory cat = category(screen, "category_keyboard",
                    context.getString(R.string.category_keyboard));
            Preference enable = new Preference(context);
            enable.setKey("enable_keyboard");
            enable.setTitle(R.string.enable_keyboard_title);
            enable.setSummary(R.string.enable_keyboard_summary);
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
            Preference pick = new Preference(context);
            pick.setKey("pick_keyboard");
            pick.setTitle(R.string.pick_keyboard_title);
            pick.setSummary(R.string.pick_keyboard_summary);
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
            Context context = requireContext();
            PreferenceCategory cat = category(screen, "category_language",
                    context.getString(R.string.category_language));
            final ListPreference lang = listPreference(cat, "language",
                    context.getString(R.string.language_title),
                    new String[]{context.getString(R.string.language_ru),
                            context.getString(R.string.language_en)},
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
                    context.getString(R.string.phonetic_title), engine.phonetic());
            phonetic.setOnPreferenceChangeListener((p, v) -> {
                boolean on = Boolean.TRUE.equals(v);
                engine.setPhonetic(on);
                engine.flushState();
                notifyService();
                return true;
            });
        }

        private void buildLook(PreferenceScreen screen) {
            Context context = requireContext();
            PreferenceCategory cat = category(screen, "category_look",
                    context.getString(R.string.category_look));
            final ListPreference size = listPreference(cat, "keyboard_size",
                    context.getString(R.string.keyboard_size_title),
                    KeyboardSize.KEYS, KeyboardSize.KEYS,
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
                    context.getString(R.string.space_label_title),
                    new String[]{context.getString(R.string.space_label_layout),
                            context.getString(R.string.space_label_app),
                            context.getString(R.string.space_label_off)},
                    new String[]{"layout", "app", "off"},
                    "app".equals(curLabel) || "off".equals(curLabel) ? curLabel : "layout");
            label.setOnPreferenceChangeListener((p, v) -> {
                String mode = String.valueOf(v);
                prefs.edit().putString("space_label", mode).apply();
                ((ListPreference) p).setValue(mode);
                notifyService();
                return true;
            });

            CheckBoxPreference boxed = checkbox(cat, "boxed_keys",
                    context.getString(R.string.boxed_keys_title),
                    prefs.getBoolean("boxed_keys", false));
            boxed.setOnPreferenceChangeListener((p, v) -> {
                prefs.edit().putBoolean("boxed_keys", Boolean.TRUE.equals(v)).apply();
                notifyService();
                return true;
            });

            if (engine.flag("flag_one_handed")) {
                String curSide = prefs.getString("one_handed_side", "off");
                if (!"left".equals(curSide) && !"right".equals(curSide)) curSide = "off";
                final ListPreference oneHanded = listPreference(cat, "one_handed_side",
                        context.getString(R.string.one_handed_side_title),
                        new String[]{context.getString(R.string.one_handed_full),
                                context.getString(R.string.one_handed_left),
                                context.getString(R.string.one_handed_right)},
                        new String[]{"off", "left", "right"}, curSide);
                oneHanded.setOnPreferenceChangeListener((p, v) -> {
                    String side = String.valueOf(v);
                    if (!"left".equals(side) && !"right".equals(side)) side = "off";
                    prefs.edit().putString("one_handed_side", side).apply();
                    ((ListPreference) p).setValue(side);
                    notifyService();
                    return true;
                });
            }

            String[] fontNames = {"Gilroy Medium", "Gilroy Bold", "Roboto Medium", "Roboto Regular",
                    "Fira Sans", "Montserrat", "Oswald", "Titillium Web", "Zilla Slab"};
            String[] fontValues = {"Gilroy-Medium.ttf", "Gilroy-Bold.otf", "Roboto-Medium.ttf",
                    "Roboto-Regular.ttf", "FiraSans-Regular.ttf", "Montserrat-Regular.ttf",
                    "Oswald-Regular.ttf", "TitilliumWeb-Regular.ttf", "ZillaSlab-Medium.ttf"};
            final ListPreference font = listPreference(cat, "keyboard_font",
                    context.getString(R.string.keyboard_font_title), fontNames, fontValues,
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
            Context context = requireContext();
            PreferenceCategory cat = category(screen, "category_themes",
                    context.getString(R.string.category_themes));
            List<Engine.Theme> list = engine.themes();
            String[] names = new String[list.size()];
            String[] values = new String[list.size()];
            for (int i = 0; i < list.size(); i++) {
                names[i] = list.get(i).name;
                values[i] = list.get(i).key;
            }
            final ListPreference themes = listPreference(cat, "theme",
                    context.getString(R.string.theme_title), names, values, engine.theme().key);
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
            Context context = requireContext();
            PreferenceCategory cat = category(screen, "category_gestures",
                    context.getString(R.string.category_gestures));
            addEngineToggle(cat, "swipe_typing", context.getString(R.string.swipe_typing_title));
            addEngineToggle(cat, "swipeLeft", context.getString(R.string.swipe_left_title));
            addEngineToggle(cat, "swipeRightToAddSpace",
                    context.getString(R.string.swipe_right_title));
            addEngineToggle(cat, "holdSwipeDelete",
                    context.getString(R.string.hold_swipe_delete_title));
            addEngineToggle(cat, "record_gestures",
                    context.getString(R.string.record_gestures_title));
            addEngineToggle(cat, "slide_modifiers",
                    context.getString(R.string.slide_modifiers_title));
            Preference slideModifiers = cat.findPreference("slide_modifiers");
            if (slideModifiers != null) {
                slideModifiers.setSummary(R.string.slide_modifiers_summary);
            }
        }

        private void buildTyping(PreferenceScreen screen) {
            Context context = requireContext();
            PreferenceCategory cat = category(screen, "category_typing",
                    context.getString(R.string.category_typing));
            addEngineToggle(cat, "autoCapsBox",
                    context.getString(R.string.auto_caps_box_title));
            addEngineToggle(cat, "next_word_predictions",
                    context.getString(R.string.next_word_predictions_title));
            addEngineToggle(cat, "emoji_suggestions",
                    context.getString(R.string.emoji_suggestions_title));
            addEngineToggle(cat, "auto_yo", context.getString(R.string.auto_yo_title));
            addEngineToggle(cat, "typo_guard", context.getString(R.string.typo_guard_title));
            addEngineToggle(cat, "auto_learn", context.getString(R.string.auto_learn_title));
            addEngineToggle(cat, "auto_correct", context.getString(R.string.auto_correct_title));
            addEngineToggle(cat, "autocorrect_after_punctuation",
                    context.getString(R.string.autocorrect_after_punctuation_title));
            addEngineToggle(cat, "doubleSpaceTapAddsPunctuation",
                    context.getString(R.string.double_space_title));
            addEngineToggle(cat, "multipleSpaceTapAddsPunctuation",
                    context.getString(R.string.multiple_space_title));
            addEngineToggle(cat, "smart_space", context.getString(R.string.smart_space_title));
            addEngineToggle(cat, "backspace_undo_autocorrection",
                    context.getString(R.string.backspace_undo_title));
            if (engine.flag("flag_incognito")) {
                CheckBoxPreference incognito = checkbox(cat, "incognito",
                        context.getString(R.string.incognito_title), engine.incognito());
                incognito.setSummary(R.string.incognito_summary);
                incognito.setOnPreferenceChangeListener((p, v) -> {
                    boolean on = Boolean.TRUE.equals(v);
                    engine.setIncognito(on);
                    engine.flushState();
                    notifyService();
                    toast(context.getString(on
                            ? R.string.feedback_incognito_on
                            : R.string.feedback_incognito_off));
                    return true;
                });
            }
        }

        private void buildDictionary(PreferenceScreen screen) {
            Context context = requireContext();
            PreferenceCategory cat = category(screen, "category_dictionary",
                    context.getString(R.string.category_dictionary));
            Preference info = new Preference(context);
            info.setKey("dictionary_info");
            info.setTitle(R.string.dictionary_info_title);
            info.setSummary(context.getString(R.string.dictionary_info_summary,
                    engine.userWords().size(), engine.blockedWords().size()));
            info.setPersistent(false);
            cat.addPreference(info);

            Preference dictionary = new Preference(context);
            dictionary.setKey("open_dictionary");
            dictionary.setTitle(R.string.dictionary_open_title);
            dictionary.setSummary(R.string.dictionary_open_summary);
            dictionary.setPersistent(false);
            dictionary.setOnPreferenceClickListener(p -> {
                UiDialogs.showDictionary(requireContext(), null);
                return true;
            });
            cat.addPreference(dictionary);

            addDictionaryAction(cat, "dictionary_add", R.string.dictionary_add_title,
                    R.string.dictionary_add_button, R.string.dictionary_add_done,
                    word -> engine.addWord(word));
            addDictionaryAction(cat, "dictionary_remove", R.string.dictionary_remove_title,
                    R.string.dictionary_remove_button, R.string.dictionary_remove_done,
                    word -> engine.removeWord(word));
            addDictionaryAction(cat, "dictionary_block", R.string.dictionary_block_title,
                    R.string.dictionary_block_button, R.string.dictionary_block_done,
                    word -> engine.blockWord(word));
            addDictionaryAction(cat, "dictionary_unblock", R.string.dictionary_unblock_title,
                    R.string.dictionary_unblock_button, R.string.dictionary_unblock_done,
                    word -> engine.unblockWord(word));
        }

        private void addDictionaryAction(PreferenceGroup parent, String key, int titleRes,
                int positiveRes, int doneRes, Consumer<String> action) {
            Context context = requireContext();
            EditTextPreference pref = new EditTextPreference(context);
            String title = context.getString(titleRes);
            String done = context.getString(doneRes);
            pref.setKey(key);
            pref.setTitle(title);
            pref.setDialogTitle(title);
            pref.setPositiveButtonText(context.getString(positiveRes));
            pref.setNegativeButtonText(context.getString(R.string.action_cancel));
            pref.setPersistent(false);
            pref.setOnPreferenceChangeListener((p, v) -> {
                String w = String.valueOf(v).trim();
                if (!w.isEmpty()) {
                    action.accept(w);
                    engine.flushState();
                    notifyService();
                    toast(done + ": " + w);
                }
                reload();
                return false;
            });
            parent.addPreference(pref);
        }

        private void buildQuickActions(PreferenceScreen screen) {
            Context context = requireContext();
            PreferenceCategory cat = category(screen, "category_quick_actions",
                    context.getString(R.string.category_quick_actions));
            Preference config = new Preference(context);
            config.setKey("quick_actions_config");
            config.setTitle(R.string.quick_actions_title);
            config.setSummary(quickActionsSummary(context, QuickActionsPrefs.load(context)));
            config.setPersistent(false);
            config.setOnPreferenceClickListener(p -> {
                showQuickActionsDialog();
                return true;
            });
            cat.addPreference(config);
        }

        private String quickActionsSummary(Context context, List<String> actions) {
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

        private int quickActionLabelRes(String action) {
            switch (action) {
                case "clipboard": return R.string.action_clipboard;
                case "editor": return R.string.action_editor;
                case "launcher": return R.string.action_launcher;
                case "themes": return R.string.action_themes;
                case "settings":
                default: return R.string.action_settings;
            }
        }

        private void showQuickActionsDialog() {
            Context context = requireContext();
            List<String> saved = QuickActionsPrefs.load(context);
            final Set<String> enabled = new LinkedHashSet<>(saved);
            final List<String> order = new ArrayList<>(saved);
            for (String action : QuickActionsPrefs.ACTIONS) {
                if (!order.contains(action)) order.add(action);
            }
            final LinearLayout list = new LinearLayout(context);
            list.setOrientation(LinearLayout.VERTICAL);
            list.setPadding(dp(8), dp(4), dp(8), dp(4));
            final Runnable[] refresh = new Runnable[1];
            refresh[0] = () -> {
                list.removeAllViews();
                for (int i = 0; i < order.size(); i++) {
                    final String action = order.get(i);
                    final int index = i;
                    LinearLayout row = new LinearLayout(context);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(0, dp(4), 0, dp(4));

                    CheckBox check = new CheckBox(context);
                    check.setChecked(enabled.contains(action));
                    check.setOnCheckedChangeListener((button, isChecked) -> {
                        if (isChecked) enabled.add(action);
                        else enabled.remove(action);
                        saveQuickActions(order, enabled);
                    });
                    row.addView(check);

                    TextView label = new TextView(context);
                    label.setText(quickActionLabelRes(action));
                    label.setTextSize(16f);
                    label.setLayoutParams(new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.addView(label);

                    Button up = quickActionArrowButton(context, "↑",
                            context.getString(R.string.quick_actions_move_up));
                    up.setEnabled(index > 0);
                    up.setAlpha(index > 0 ? 1f : 0.35f);
                    up.setOnClickListener(v -> {
                        int at = order.indexOf(action);
                        if (at > 0) {
                            Collections.swap(order, at, at - 1);
                            saveQuickActions(order, enabled);
                            refresh[0].run();
                        }
                    });
                    row.addView(up);

                    Button down = quickActionArrowButton(context, "↓",
                            context.getString(R.string.quick_actions_move_down));
                    down.setEnabled(index < order.size() - 1);
                    down.setAlpha(index < order.size() - 1 ? 1f : 0.35f);
                    down.setOnClickListener(v -> {
                        int at = order.indexOf(action);
                        if (at >= 0 && at < order.size() - 1) {
                            Collections.swap(order, at, at + 1);
                            saveQuickActions(order, enabled);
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

        private Button quickActionArrowButton(Context context, String symbol,
                String description) {
            Button button = new Button(context);
            button.setText(symbol);
            button.setContentDescription(description);
            button.setBackgroundColor(Color.TRANSPARENT);
            button.setTextSize(18f);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            button.setMinHeight(0);
            button.setMinimumHeight(0);
            button.setPadding(dp(10), dp(4), dp(10), dp(4));
            button.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return button;
        }

        private void saveQuickActions(List<String> order, Set<String> enabled) {
            List<String> saved = new ArrayList<>();
            for (String action : order) {
                if (enabled.contains(action)) saved.add(action);
            }
            QuickActionsPrefs.save(requireContext(), saved);
            updateQuickActionsSummary();
            notifyService();
        }

        private void updateQuickActionsSummary() {
            Preference pref = findPreference("quick_actions_config");
            Context context = getContext();
            if (pref == null || context == null) return;
            pref.setSummary(quickActionsSummary(context, QuickActionsPrefs.load(context)));
        }

        private int dp(int value) {
            return Math.round(value * getResources().getDisplayMetrics().density);
        }

        private void buildFeatureFlags(PreferenceScreen screen) {
            Context context = requireContext();
            PreferenceCategory cat = category(screen, "category_flags",
                    context.getString(R.string.category_flags));
            addFeatureFlag(cat, "flag_clipboard_pro",
                    R.string.flag_clipboard_pro_title, R.string.flag_clipboard_pro_summary);
            addFeatureFlag(cat, "flag_candidate_popover",
                    R.string.flag_candidate_popover_title, R.string.flag_candidate_popover_summary);
            addFeatureFlag(cat, "flag_one_handed",
                    R.string.flag_one_handed_title, R.string.flag_one_handed_summary);
            addFeatureFlag(cat, "flag_incognito",
                    R.string.flag_incognito_title, R.string.flag_incognito_summary);
            addFeatureFlag(cat, "flag_emoji_search_split",
                    R.string.flag_emoji_search_split_title,
                    R.string.flag_emoji_search_split_summary);
            addFeatureFlag(cat, "flag_emoji_search_row",
                    R.string.flag_emoji_search_row_title,
                    R.string.flag_emoji_search_row_summary);
            addFeatureFlag(cat, "flag_haptic_ticks",
                    R.string.flag_haptic_ticks_title, R.string.flag_haptic_ticks_summary);
        }

        private void addFeatureFlag(PreferenceGroup parent, String key, int titleRes, int summaryRes) {
            Context context = requireContext();
            boolean value = Boolean.TRUE.equals(engine.settings().get(key));
            CheckBoxPreference cb = checkbox(parent, key, context.getString(titleRes), value);
            cb.setSummary(summaryRes);
            cb.setOnPreferenceChangeListener((p, v) -> {
                boolean on = Boolean.TRUE.equals(v);
                engine.setSetting(key, on);
                engine.flushState();
                notifyService();
                if ("flag_haptic_ticks".equals(key)) syncHapticDurationPreference();
                return true;
            });
        }

        private void buildSound(PreferenceScreen screen) {
            Context context = requireContext();
            PreferenceCategory cat = category(screen, "category_sound",
                    context.getString(R.string.category_sound));
            CheckBoxPreference sound = checkbox(cat, "sound",
                    context.getString(R.string.sound_title),
                    prefs.getBoolean("sound", true));
            sound.setOnPreferenceChangeListener((p, v) -> {
                prefs.edit().putBoolean("sound", Boolean.TRUE.equals(v)).apply();
                notifyService();
                return true;
            });
            CheckBoxPreference vibrate = checkbox(cat, "vibrate",
                    context.getString(R.string.vibrate_title),
                    prefs.getBoolean("vibrate", true));
            vibrate.setOnPreferenceChangeListener((p, v) -> {
                prefs.edit().putBoolean("vibrate", Boolean.TRUE.equals(v)).apply();
                notifyService();
                return true;
            });
            SeekBarPreference volume = new SeekBarPreference(context);
            volume.setKey("sound_volume");
            volume.setTitle(R.string.sound_volume_title);
            volume.setSummary(R.string.sound_volume_summary);
            volume.setPersistent(false);
            volume.setMin(0);
            volume.setMax(100);
            volume.setSeekBarIncrement(10);
            volume.setValue(prefs.getInt("sound_volume", 60));
            volume.setOnPreferenceChangeListener((p, v) -> {
                int value = v instanceof Integer ? (Integer) v : 60;
                prefs.edit().putInt("sound_volume", Math.max(0, Math.min(100, value))).apply();
                notifyService();
                return true;
            });
            cat.addPreference(volume);
            if (Boolean.TRUE.equals(engine.settings().get("flag_haptic_ticks"))) {
                addHapticDurationPreference(cat);
            }
        }

        private void addHapticDurationPreference(PreferenceCategory cat) {
            if (cat.findPreference(HapticSettings.DURATION_KEY) != null) return;
            Context context = requireContext();
            final SeekBarPreference duration = new SeekBarPreference(context);
            duration.setKey(HapticSettings.DURATION_KEY);
            duration.setTitle(R.string.haptic_duration_title);
            duration.setPersistent(false);
            duration.setMin(HapticSettings.MIN_DURATION_MS);
            duration.setMax(HapticSettings.MAX_DURATION_MS);
            duration.setSeekBarIncrement(5);
            int initial = HapticSettings.clampDuration(prefs.getInt(
                    HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
            duration.setValue(initial);
            duration.setSummary(context.getString(R.string.haptic_duration_summary, initial));
            duration.setOnPreferenceChangeListener((p, v) -> {
                int value = v instanceof Integer ? (Integer) v : initial;
                value = HapticSettings.clampDuration(value);
                prefs.edit().putInt(HapticSettings.DURATION_KEY, value).apply();
                duration.setSummary(context.getString(R.string.haptic_duration_summary, value));
                notifyService();
                return true;
            });
            cat.addPreference(duration);
        }

        private void syncHapticDurationPreference() {
            PreferenceScreen screen = getPreferenceScreen();
            if (screen == null) return;
            Preference sound = screen.findPreference("category_sound");
            if (!(sound instanceof PreferenceCategory)) return;
            PreferenceCategory cat = (PreferenceCategory) sound;
            boolean on = Boolean.TRUE.equals(engine.settings().get("flag_haptic_ticks"));
            Preference existing = cat.findPreference(HapticSettings.DURATION_KEY);
            if (on && existing == null) {
                addHapticDurationPreference(cat);
                applyFilter(pendingFilter);
            } else if (!on && existing != null) {
                cat.removePreference(existing);
            }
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
