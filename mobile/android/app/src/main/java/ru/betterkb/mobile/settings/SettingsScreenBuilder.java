package ru.betterkb.mobile.settings;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import androidx.preference.CheckBoxPreference;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;
import androidx.preference.SeekBarPreference;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.CustomizationActivity;
import ru.betterkb.mobile.LicenseActivity;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.DataProfile;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.ui.KeyHints;
import ru.betterkb.mobile.ui.KeySurfaceStyle;
import ru.betterkb.mobile.ui.KeyboardSize;
import ru.betterkb.mobile.ui.KeyboardTextSize;
import ru.betterkb.mobile.ui.UiDialogs;

import java.util.List;
import java.util.function.Consumer;

/** Builds the Material settings category tree from preferences and engine state. */
public final class SettingsScreenBuilder {
    public interface Host {
        void notifyService();
        void reload();
        void toast(String message);
        void applyCurrentFilter();
        void updateQuickActionsSummary();
    }

    private final Context context;
    private final Engine engine;
    private final SharedPreferences prefs;
    private final Host host;
    private PreferenceScreen screen;

    public SettingsScreenBuilder(Context context, Engine engine, SharedPreferences prefs, Host host) {
        this.context = context;
        this.engine = engine;
        this.prefs = prefs;
        this.host = host;
    }

    private static void logSettingChange(String key, Object value) {
        if (!DebugLog.isEnabled()) return;
        DebugMetrics.increment("state.setting.change");
        DebugMetrics.increment("state.setting." + key);
        DebugLog.i("betterkb.state", "ev=setting.change key=" + key + " value=" + String.valueOf(value));
    }

    public void build(PreferenceScreen screen) {
        this.screen = screen;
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
        buildGestures(screen);
        buildTyping(screen);
        buildTuning(screen);
        buildDictionary(screen);
        buildSound(screen);
        buildQuickActions(screen);
        buildAbout(screen);
        if (BuildConfig.DEBUG) buildDebug(screen);
    }

    private void buildAbout(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "category_about",
                context.getString(R.string.category_about));
        Preference licenses = new Preference(context);
        licenses.setKey("open_licenses");
        licenses.setTitle(R.string.licenses_title);
        licenses.setSummary(R.string.licenses_summary);
        licenses.setPersistent(false);
        licenses.setLayoutResource(R.layout.pref_nav);
        licenses.setOnPreferenceClickListener(p -> {
            context.startActivity(new Intent(context, LicenseActivity.class));
            return true;
        });
        cat.addPreference(licenses);
    }

    private String profileSummary(DataProfile.Resolution res) {
        if (res.fallback) {
            String reason = res.detail.isEmpty() ? res.reason : res.reason + " " + res.detail;
            return context.getString(R.string.debug_profile_status_fallback,
                    res.active, res.requested, reason);
        }
        return context.getString(R.string.debug_profile_status, res.active, res.source);
    }

    private void buildDebug(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "category_debug",
                context.getString(R.string.category_debug));
        DataProfile.Resolution current = EngineHolder.activeResolution(context);
        String requested = DataProfile.persistedRequested(context);
        ListPreference profile = listPreference(cat, "data_profile_debug",
                context.getString(R.string.debug_profile_title),
                new String[]{context.getString(R.string.debug_profile_public),
                        context.getString(R.string.debug_profile_private)},
                new String[]{DataProfile.PUBLIC, DataProfile.PRIVATE}, requested);
        profile.setSummary(profileSummary(current));
        profile.setOnPreferenceChangeListener((p, v) -> {
            String selected = DataProfile.normalize(String.valueOf(v));
            if (selected == null) return false;
            DataProfile.Resolution target = EngineHolder.switchProfile(context, selected);
            logSettingChange("data_profile", selected);
            BetterKbService.notifyProfileChanged();
            host.toast(profileSummary(target));
            host.reload();
            return false;
        });

        Preference share = new Preference(context);
        share.setKey("share_debug_logs");
        share.setTitle(R.string.debug_share_title);
        share.setSummary(R.string.debug_share_summary);
        share.setPersistent(false);
        share.setOnPreferenceClickListener(p -> {
            DebugLogShareDialog.show(context, engine);
            return true;
        });
        cat.addPreference(share);
    }

    private void buildKeyboard(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "category_keyboard",
                context.getString(R.string.category_keyboard));
        Preference enable = new Preference(context);
        enable.setKey("enable_keyboard");
        enable.setTitle(R.string.enable_keyboard_title);
        enable.setSummary(R.string.enable_keyboard_summary);
        enable.setPersistent(false);
        enable.setOnPreferenceClickListener(p -> {
            try {
                context.startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
            } catch (Exception ex) {
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("exception.settings_intent");
                    DebugLog.w("betterkb.settings", "ev=exception.settings_intent", ex);
                }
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
        InputMethodManager imm = (InputMethodManager) context
                .getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showInputMethodPicker();
    }

    private void buildLanguage(PreferenceScreen screen) {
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
            logSettingChange("language", code);
            host.notifyService();
            return true;
        });
        CheckBoxPreference phonetic = checkbox(cat, "phonetic",
                context.getString(R.string.phonetic_title), engine.phonetic());
        phonetic.setOnPreferenceChangeListener((p, v) -> {
            boolean on = Boolean.TRUE.equals(v);
            engine.setPhonetic(on);
            engine.flushState();
            logSettingChange("phonetic", on);
            host.notifyService();
            return true;
        });
    }

    private void buildLook(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "category_look",
                context.getString(R.string.category_look));
        Preference customization = new Preference(context);
        customization.setKey("open_customization");
        customization.setTitle(R.string.customization_title);
        customization.setSummary(R.string.customization_summary);
        customization.setPersistent(false);
        customization.setLayoutResource(R.layout.pref_nav);
        customization.setOnPreferenceClickListener(p -> {
            context.startActivity(new Intent(context, CustomizationActivity.class));
            return true;
        });
        cat.addPreference(customization);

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
            logSettingChange("one_handed_side", side);
            host.notifyService();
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
            logSettingChange("space_label", mode);
            host.notifyService();
            return true;
        });

        CheckBoxPreference boxed = checkbox(cat, "boxed_keys",
                context.getString(R.string.boxed_keys_title),
                prefs.getBoolean("boxed_keys", false));
        boxed.setOnPreferenceChangeListener((p, v) -> {
            prefs.edit().putBoolean("boxed_keys", Boolean.TRUE.equals(v)).apply();
            logSettingChange("boxed_keys", Boolean.TRUE.equals(v));
            host.notifyService();
            return true;
        });

        CheckBoxPreference transparent = checkbox(cat, KeySurfaceStyle.PREFS_KEY,
                context.getString(R.string.transparent_keys_title),
                prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false));
        transparent.setSummary(R.string.transparent_keys_summary);
        transparent.setOnPreferenceChangeListener((p, v) -> {
            boolean on = Boolean.TRUE.equals(v);
            prefs.edit().putBoolean(KeySurfaceStyle.PREFS_KEY, on).apply();
            logSettingChange(KeySurfaceStyle.PREFS_KEY, on);
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("state.transparent_keys.change");
                DebugLog.i("betterkb.state", "ev=transparent_keys.change transparent_keys=" + on);
            }
            host.notifyService();
            return true;
        });

        CheckBoxPreference keyHints = checkbox(cat, KeyHints.PREFS_KEY,
                context.getString(R.string.key_hints_title),
                KeyHints.normalize(prefs.getBoolean(KeyHints.PREFS_KEY, KeyHints.DEFAULT)));
        keyHints.setSummary(R.string.key_hints_summary);
        keyHints.setOnPreferenceChangeListener((p, v) -> {
            boolean on = KeyHints.normalize(Boolean.TRUE.equals(v));
            prefs.edit().putBoolean(KeyHints.PREFS_KEY, on).apply();
            logSettingChange(KeyHints.PREFS_KEY, on);
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("state.key_hints.change");
                DebugLog.i("betterkb.state", "ev=key_hints.change key_hints=" + on);
            }
            host.notifyService();
            return true;
        });

        String curTextSize = KeyboardTextSize.normalize(
                prefs.getString(KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT));
        final ListPreference textSize = listPreference(cat, KeyboardTextSize.PREFS_KEY,
                context.getString(R.string.key_text_size_title),
                new String[]{context.getString(R.string.key_text_size_adaptive),
                        context.getString(R.string.key_text_size_small),
                        context.getString(R.string.key_text_size_large),
                        context.getString(R.string.key_text_size_xlarge)},
                KeyboardTextSize.KEYS, curTextSize);
        textSize.setOnPreferenceChangeListener((p, v) -> {
            String mode = KeyboardTextSize.normalize(String.valueOf(v));
            prefs.edit().putString(KeyboardTextSize.PREFS_KEY, mode).apply();
            ((ListPreference) p).setValue(mode);
            logSettingChange(KeyboardTextSize.PREFS_KEY, mode);
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("state.key_text_size.change");
                DebugLog.i("betterkb.state", "ev=key_text_size.change key_text_size=" + mode);
            }
            host.notifyService();
            return true;
        });
    }

    private void buildGestures(PreferenceScreen screen) {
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
    }

    private void buildTyping(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "category_typing",
                context.getString(R.string.category_typing));
        addEngineToggle(cat, "autoCapsBox",
                context.getString(R.string.auto_caps_box_title));
        addEngineToggle(cat, "next_word_predictions",
                context.getString(R.string.next_word_predictions_title));
        addEngineToggle(cat, "context_model",
                context.getString(R.string.context_model_title));
        addEngineToggle(cat, "emoji_suggestions",
                context.getString(R.string.emoji_suggestions_title));
        addEngineToggle(cat, "clipboard_suggestions",
                context.getString(R.string.clipboard_suggestions_title));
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
        CheckBoxPreference incognito = checkbox(cat, "incognito",
                context.getString(R.string.incognito_title), engine.incognito());
        incognito.setSummary(R.string.incognito_summary);
        incognito.setOnPreferenceChangeListener((p, v) -> {
            boolean on = Boolean.TRUE.equals(v);
            engine.setIncognito(on);
            engine.flushState();
            logSettingChange("incognito", on);
            host.notifyService();
            host.toast(context.getString(on
                    ? R.string.feedback_incognito_on
                    : R.string.feedback_incognito_off));
            return true;
        });
    }

    private void buildDictionary(PreferenceScreen screen) {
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
            UiDialogs.showDictionary(context, null);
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
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("dictionary.action");
                    DebugLog.i("betterkb.state", "ev=dictionary.action key=" + key);
                }
                host.notifyService();
                host.toast(done + ": " + w);
            }
            host.reload();
            return false;
        });
        parent.addPreference(pref);
    }

    private void buildQuickActions(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "category_quick_actions",
                context.getString(R.string.category_quick_actions));
        Preference config = new Preference(context);
        config.setKey("quick_actions_config");
        config.setTitle(R.string.quick_actions_title);
        config.setSummary(QuickActionsDialog.summary(context, QuickActionsPrefs.load(context)));
        config.setPersistent(false);
        config.setOnPreferenceClickListener(p -> {
            QuickActionsDialog.show(context, () -> {
                host.updateQuickActionsSummary();
                host.notifyService();
            });
            return true;
        });
        cat.addPreference(config);
    }

    private void buildSound(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "category_sound",
                context.getString(R.string.category_sound));
        CheckBoxPreference sound = checkbox(cat, "sound",
                context.getString(R.string.sound_title),
                prefs.getBoolean("sound", true));
        sound.setOnPreferenceChangeListener((p, v) -> {
            prefs.edit().putBoolean("sound", Boolean.TRUE.equals(v)).apply();
            logSettingChange("sound", Boolean.TRUE.equals(v));
            host.notifyService();
            return true;
        });
        CheckBoxPreference vibrate = checkbox(cat, "vibrate",
                context.getString(R.string.vibrate_title),
                prefs.getBoolean("vibrate", true));
        vibrate.setOnPreferenceChangeListener((p, v) -> {
            prefs.edit().putBoolean("vibrate", Boolean.TRUE.equals(v)).apply();
            logSettingChange("vibrate", Boolean.TRUE.equals(v));
            host.notifyService();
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
            int clamped = Math.max(0, Math.min(100, value));
            prefs.edit().putInt("sound_volume", clamped).apply();
            logSettingChange("sound_volume", clamped);
            host.notifyService();
            return true;
        });
        cat.addPreference(volume);
        boolean hapticOn = Boolean.TRUE.equals(engine.settings().get("flag_haptic_ticks"));
        CheckBoxPreference hapticTicks = checkbox(cat, "haptic_ticks",
                context.getString(R.string.haptic_ticks_title), hapticOn);
        hapticTicks.setSummary(R.string.haptic_ticks_summary);
        hapticTicks.setOnPreferenceChangeListener((p, v) -> {
            boolean on = Boolean.TRUE.equals(v);
            engine.setSetting("flag_haptic_ticks", on);
            engine.flushState();
            logSettingChange("haptic_ticks", on);
            host.notifyService();
            syncHapticDurationPreference();
            return true;
        });
        if (hapticOn) {
            addHapticDurationPreference(cat);
        }
    }

    private void addHapticDurationPreference(PreferenceCategory cat) {
        if (cat.findPreference(HapticSettings.DURATION_KEY) != null) return;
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
            logSettingChange("haptic_duration", value);
            host.notifyService();
            return true;
        });
        cat.addPreference(duration);
    }

    private void syncHapticDurationPreference() {
        if (screen == null) return;
        Preference sound = screen.findPreference("category_sound");
        if (!(sound instanceof PreferenceCategory)) return;
        PreferenceCategory cat = (PreferenceCategory) sound;
        boolean on = Boolean.TRUE.equals(engine.settings().get("flag_haptic_ticks"));
        Preference existing = cat.findPreference(HapticSettings.DURATION_KEY);
        if (on && existing == null) {
            addHapticDurationPreference(cat);
            host.applyCurrentFilter();
        } else if (!on && existing != null) {
            cat.removePreference(existing);
        }
    }

    private void buildTuning(PreferenceScreen screen) {
        PreferenceCategory cat = category(screen, "category_tuning",
                context.getString(R.string.category_tuning));
        String currentPreset = TuningSettings.detectPreset(engine.settings());
        ListPreference preset = listPreference(cat, "tuning_preset",
                context.getString(R.string.tuning_preset_title),
                new String[]{context.getString(R.string.tuning_preset_strict),
                        context.getString(R.string.tuning_preset_balanced),
                        context.getString(R.string.tuning_preset_relaxed)},
                new String[]{TuningSettings.PRESET_STRICT,
                        TuningSettings.PRESET_BALANCED,
                        TuningSettings.PRESET_RELAXED},
                currentPreset == null ? "" : currentPreset);
        preset.setSummary(presetSummary(currentPreset));
        preset.setOnPreferenceChangeListener((p, v) -> {
            String id = String.valueOf(v);
            TuningSettings.ApplyResult result = TuningSettings.applyPreset(id, engine::setSetting);
            engine.flushState();
            logTuningApply(id, result);
            host.notifyService();
            if (result.unknown) {
                host.toast(context.getString(R.string.tuning_preset_unknown, id));
            } else if (!result.failed.isEmpty()) {
                host.toast(context.getString(R.string.tuning_apply_failed,
                        String.join(", ", result.failed)));
            } else {
                host.toast(context.getString(R.string.tuning_preset_applied, presetName(id)));
            }
            host.reload();
            return false;
        });

        Preference reset = new Preference(context);
        reset.setKey("tuning_reset");
        reset.setTitle(R.string.tuning_reset_title);
        reset.setSummary(R.string.tuning_reset_summary);
        reset.setPersistent(false);
        reset.setOnPreferenceClickListener(p -> {
            new MaterialAlertDialogBuilder(context)
                    .setTitle(R.string.tuning_reset_confirm_title)
                    .setMessage(R.string.tuning_reset_confirm_message)
                    .setPositiveButton(R.string.tuning_reset_confirm_ok,
                            (dialog, which) -> resetTuning())
                    .setNegativeButton(R.string.action_cancel, null)
                    .show();
            return true;
        });
        cat.addPreference(reset);
    }

    private void resetTuning() {
        TuningSettings.ApplyResult result = TuningSettings.reset(engine::setSetting);
        engine.flushState();
        logTuningApply(null, result);
        host.notifyService();
        if (!result.failed.isEmpty()) {
            host.toast(context.getString(R.string.tuning_apply_failed,
                    String.join(", ", result.failed)));
        } else {
            host.toast(context.getString(R.string.tuning_reset_done));
        }
        host.reload();
    }

    private void logTuningApply(String presetId, TuningSettings.ApplyResult result) {
        if (!DebugLog.isEnabled()) return;
        if (presetId != null) {
            DebugMetrics.increment(TuningSettings.METRIC_PRESET);
            if (!result.unknown) {
                DebugMetrics.increment(TuningSettings.METRIC_PRESET_PREFIX + presetId);
            }
            DebugLog.i("betterkb.state", TuningSettings.presetEventLine(presetId, result));
        } else {
            DebugMetrics.increment(TuningSettings.METRIC_RESET);
            DebugLog.i("betterkb.state", TuningSettings.resetEventLine(result));
        }
        if (!result.failed.isEmpty()) DebugMetrics.increment(TuningSettings.METRIC_FAILED);
    }

    private String presetSummary(String presetId) {
        if (presetId == null) return context.getString(R.string.tuning_preset_custom);
        return context.getString(R.string.tuning_preset_current,
                presetName(presetId), presetDescription(presetId));
    }

    private String presetName(String presetId) {
        return context.getString(presetLabelRes(presetId));
    }

    private String presetDescription(String presetId) {
        return context.getString(presetDescriptionRes(presetId));
    }

    private static int presetLabelRes(String presetId) {
        if (TuningSettings.PRESET_STRICT.equals(presetId)) return R.string.tuning_preset_strict;
        if (TuningSettings.PRESET_RELAXED.equals(presetId)) return R.string.tuning_preset_relaxed;
        return R.string.tuning_preset_balanced;
    }

    private static int presetDescriptionRes(String presetId) {
        if (TuningSettings.PRESET_STRICT.equals(presetId)) {
            return R.string.tuning_preset_strict_description;
        }
        if (TuningSettings.PRESET_RELAXED.equals(presetId)) {
            return R.string.tuning_preset_relaxed_description;
        }
        return R.string.tuning_preset_balanced_description;
    }

    private CheckBoxPreference addEngineToggle(PreferenceGroup parent, String key,
            String title) {
        boolean value = Boolean.TRUE.equals(engine.settings().get(key));
        CheckBoxPreference cb = checkbox(parent, key, title, value);
        applyTuningSummary(cb, key);
        cb.setOnPreferenceChangeListener((p, v) -> {
            boolean on = Boolean.TRUE.equals(v);
            boolean ok = engine.setSetting(key, on);
            engine.flushState();
            if (!ok) {
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("state.setting.failed");
                    DebugLog.w("betterkb.state", "ev=setting.change.failed key=" + key
                            + " value=" + on);
                }
                return false;
            }
            logSettingChange(key, on);
            if (DebugLog.isEnabled() && TuningSettings.isTuningKey(key)) {
                DebugMetrics.increment(TuningSettings.METRIC_CHANGE);
            }
            host.notifyService();
            return true;
        });
        return cb;
    }

    private void applyTuningSummary(CheckBoxPreference cb, String key) {
        int summaryRes = tuningSummaryRes(key);
        if (summaryRes == 0) return;
        String summary = context.getString(summaryRes);
        Boolean def = TuningSettings.defaultValue(key);
        if (def == null) {
            cb.setSummary(summaryRes);
            return;
        }
        String defLabel = context.getString(def
                ? R.string.tuning_default_on : R.string.tuning_default_off);
        String sep = summary.endsWith(".") || summary.endsWith("!")
                || summary.endsWith("?") ? " " : ". ";
        cb.setSummary(summary + sep
                + context.getString(R.string.tuning_default_label, defLabel));
    }

    private static int tuningSummaryRes(String key) {
        if (key == null) return 0;
        switch (key) {
            case "swipe_typing": return R.string.swipe_typing_summary;
            case "swipeLeft": return R.string.swipe_left_summary;
            case "swipeRightToAddSpace": return R.string.swipe_right_summary;
            case "holdSwipeDelete": return R.string.hold_swipe_delete_summary;
            case "record_gestures": return R.string.record_gestures_summary;
            case "slide_modifiers": return R.string.slide_modifiers_summary;
            case "autoCapsBox": return R.string.auto_caps_box_summary;
            case "next_word_predictions": return R.string.next_word_predictions_summary;
            case "context_model": return R.string.context_model_summary;
            case "emoji_suggestions": return R.string.emoji_suggestions_summary;
            case "clipboard_suggestions": return R.string.clipboard_suggestions_summary;
            case "auto_yo": return R.string.auto_yo_summary;
            case "typo_guard": return R.string.typo_guard_summary;
            case "auto_learn": return R.string.auto_learn_summary;
            case "auto_correct": return R.string.auto_correct_summary;
            case "autocorrect_after_punctuation":
                return R.string.autocorrect_after_punctuation_summary;
            case "doubleSpaceTapAddsPunctuation": return R.string.double_space_summary;
            case "multipleSpaceTapAddsPunctuation": return R.string.multiple_space_summary;
            case "smart_space": return R.string.smart_space_summary;
            case "backspace_undo_autocorrection": return R.string.backspace_undo_summary;
            default: return 0;
        }
    }

    private ListPreference listPreference(PreferenceGroup parent, String key, String title,
            String[] entries, String[] values, String current) {
        final ListPreference pref = new ListPreference(context);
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
        PreferenceCategory cat = new PreferenceCategory(context);
        cat.setKey(key);
        cat.setTitle(title);
        cat.setPersistent(false);
        parent.addPreference(cat);
        return cat;
    }

    private CheckBoxPreference checkbox(PreferenceGroup parent, String key, String title,
            boolean checked) {
        CheckBoxPreference cb = new CheckBoxPreference(context);
        cb.setKey(key);
        cb.setTitle(title);
        cb.setPersistent(false);
        cb.setChecked(checked);
        parent.addPreference(cb);
        return cb;
    }
}
