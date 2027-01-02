package ru.betterkb.mobile.settings.home;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.core.Screen;

/** Cached settings search index built once per controller and filtered by SearchMatcher. */
public final class SettingsSearchIndex {
    public interface StringProvider {
        String get(int res);
    }

    private final StringProvider strings;
    private final boolean debugEnabled;
    private List<SearchEntry> entries;

    public SettingsSearchIndex(StringProvider strings, boolean debugEnabled) {
        this.strings = strings;
        this.debugEnabled = debugEnabled;
    }

    public List<SearchEntry> all() {
        if (entries == null) entries = Collections.unmodifiableList(buildEntries());
        return entries;
    }

    public List<SearchEntry> search(String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return Collections.emptyList();
        List<SearchEntry> out = new ArrayList<>();
        for (SearchEntry entry : all()) {
            if (SearchMatcher.matches(entry.haystack, q)) out.add(entry);
        }
        return out;
    }

    private void addSearchScreen(List<SearchEntry> out, int titleRes, int subRes, Screen screen,
            int aliasRes) {
        String title = strings.get(titleRes);
        String sub = strings.get(subRes);
        out.add(new SearchEntry(title, sub, title + " " + sub + " " + strings.get(aliasRes),
                screen, null));
    }

    private void addSearchSetting(List<SearchEntry> out, String title, String section,
            String keywords, Screen screen, String anchor) {
        out.add(new SearchEntry(title, section, title + " " + section + " " + keywords,
                screen, anchor));
    }

    private List<SearchEntry> buildEntries() {
        List<SearchEntry> out = new ArrayList<>();
        addSearchScreen(out, R.string.variant_final_text_title,
                R.string.variant_final_task_typing_sub, Screen.TEXT,
                R.string.variant_final_search_alias_typing);
        addSearchScreen(out, R.string.variant_final_precision_title,
                R.string.variant_final_precision_entry_sub, Screen.PRECISION,
                R.string.variant_final_search_alias_typing);
        addSearchScreen(out, R.string.variant_final_appearance_title,
                R.string.variant_final_task_appearance_sub, Screen.APPEARANCE,
                R.string.variant_final_search_alias_appearance);
        addSearchScreen(out, R.string.variant_final_sound_title,
                R.string.variant_final_task_sound_sub, Screen.SOUND,
                R.string.variant_final_search_alias_sound);
        addSearchScreen(out, R.string.variant_final_language_title,
                R.string.variant_final_task_language_sub, Screen.LANGUAGE,
                R.string.variant_final_search_alias_language);
        addSearchScreen(out, R.string.variant_final_gestures_title,
                R.string.variant_final_task_gestures_sub, Screen.GESTURES,
                R.string.variant_final_search_alias_gestures);
        addSearchScreen(out, R.string.variant_final_dictionary_title,
                R.string.variant_final_task_dictionary_sub, Screen.DICTIONARY,
                R.string.variant_final_search_alias_dictionary);
        addSearchScreen(out, R.string.variant_final_private_pack_title,
                R.string.variant_final_private_pack_sub, Screen.PRIVATE_PACK,
                R.string.variant_final_search_alias_dictionary);
        addSearchScreen(out, R.string.variant_final_quick_title,
                R.string.variant_final_task_quick_sub, Screen.QUICK,
                R.string.variant_final_search_alias_quick);
        addSearchScreen(out, R.string.variant_final_help_title,
                R.string.variant_final_task_help_sub, Screen.HELP,
                R.string.variant_final_search_alias_help);
        addSearchScreen(out, R.string.variant_final_about_title,
                R.string.variant_final_task_about_sub, Screen.ABOUT,
                R.string.variant_final_search_alias_about);
        addSearchScreen(out, R.string.variant_final_licenses_title,
                R.string.variant_final_task_about_sub, Screen.LICENSES,
                R.string.variant_final_search_alias_about);
        if (debugEnabled) {
            addSearchScreen(out, R.string.variant_final_dev_title,
                    R.string.variant_final_dev_sub, Screen.DEVELOPER,
                    R.string.variant_final_search_alias_developer);
        }

        String typingSection = strings.get(R.string.variant_final_text_title);
        String typingAlias = strings.get(R.string.variant_final_search_alias_typing);
        addSearchSetting(out, strings.get(R.string.variant_final_preset_strict), typingSection,
                typingAlias, Screen.TEXT, "presets");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_auto_correct),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:auto_correct");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_autocorrect_after_punctuation),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:autocorrect_after_punctuation");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_typo_guard),
                typingSection, typingAlias, Screen.TEXT, "toggle:typo_guard");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_backspace_undo_autocorrection),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:backspace_undo_autocorrection");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_smart_space), typingSection,
                typingAlias, Screen.TEXT, "toggle:smart_space");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:doubleSpaceTapAddsPunctuation");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:multipleSpaceTapAddsPunctuation");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_auto_learn), typingSection,
                typingAlias, Screen.TEXT, "toggle:auto_learn");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_next_word_predictions),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:next_word_predictions");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_emoji_suggestions),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:emoji_suggestions");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_autoCapsBox), typingSection,
                typingAlias, Screen.TEXT, "toggle:autoCapsBox");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_context_model), typingSection,
                typingAlias, Screen.TEXT, "toggle:context_model");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_auto_yo), typingSection,
                typingAlias, Screen.TEXT, "toggle:auto_yo");
        addSearchSetting(out, strings.get(R.string.variant_final_toggle_incognito), typingSection,
                typingAlias, Screen.TEXT, "toggle:incognito");
        addSearchSetting(out, strings.get(R.string.variant_final_precision_entry), typingSection,
                typingAlias, Screen.PRECISION,
                "screen:precision");
        addSearchSetting(out, strings.get(R.string.variant_final_tuner_title), typingSection,
                typingAlias, Screen.PRECISION, "screen:tuner");

        String lookSection = strings.get(R.string.variant_final_appearance_title);
        String lookAlias = strings.get(R.string.variant_final_search_alias_appearance);
        addSearchSetting(out, strings.get(R.string.variant_final_theme_section), lookSection,
                lookAlias, Screen.APPEARANCE, "control:theme");
        addSearchSetting(out, strings.get(R.string.variant_final_size_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:size");
        addSearchSetting(out, strings.get(R.string.variant_final_text_size_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:text_size");
        addSearchSetting(out, strings.get(R.string.variant_final_font_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:font");
        addSearchSetting(out, strings.get(R.string.variant_final_keys_transparent), lookSection,
                lookAlias, Screen.APPEARANCE, "toggle:transparent_keys");
        addSearchSetting(out, strings.get(R.string.variant_final_keys_boxed), lookSection,
                lookAlias, Screen.APPEARANCE, "toggle:boxed_keys");
        addSearchSetting(out, strings.get(R.string.variant_final_keys_hints), lookSection,
                lookAlias, Screen.APPEARANCE, "toggle:key_hints");
        addSearchSetting(out, strings.get(R.string.variant_final_space_label), lookSection,
                lookAlias, Screen.APPEARANCE, "control:space_label");
        addSearchSetting(out, strings.get(R.string.variant_final_keys_icon_style), lookSection,
                lookAlias, Screen.APPEARANCE, "control:icon_style");
        addSearchSetting(out, strings.get(R.string.variant_final_strip_duration_title), lookSection,
                lookAlias, Screen.APPEARANCE, "slider:strip_duration");
        addSearchSetting(out, strings.get(R.string.variant_final_strip_slide_title), lookSection,
                lookAlias, Screen.APPEARANCE, "slider:strip_slide");
        addSearchSetting(out, strings.get(R.string.variant_final_strip_ease_title), lookSection,
                lookAlias, Screen.APPEARANCE, "slider:strip_ease");

        String soundSection = strings.get(R.string.variant_final_sound_title);
        String soundAlias = strings.get(R.string.variant_final_search_alias_sound);
        addSearchSetting(out, strings.get(R.string.variant_final_sound_enabled), soundSection,
                soundAlias, Screen.SOUND, "toggle:sound");
        addSearchSetting(out, strings.get(R.string.variant_final_sound_volume), soundSection,
                soundAlias, Screen.SOUND, "slider:volume");
        addSearchSetting(out, strings.get(R.string.variant_final_vibrate_enabled), soundSection,
                soundAlias, Screen.SOUND, "toggle:vibrate");
        addSearchSetting(out, strings.get(R.string.variant_final_haptic_ticks), soundSection,
                soundAlias, Screen.SOUND, "toggle:haptic_ticks");
        addSearchSetting(out, strings.get(R.string.variant_final_sound_test_title), soundSection,
                soundAlias, Screen.SOUND, "sound:test");

        String langSection = strings.get(R.string.variant_final_language_title);
        String langAlias = strings.get(R.string.variant_final_search_alias_language);
        addSearchSetting(out, strings.get(R.string.variant_final_lang_ru), langSection,
                langAlias, Screen.LANGUAGE, "lang:list");
        addSearchSetting(out, strings.get(R.string.variant_final_lang_en), langSection,
                langAlias, Screen.LANGUAGE, "lang:list");
        addSearchSetting(out, strings.get(R.string.variant_final_phonetic), langSection,
                langAlias, Screen.LANGUAGE, "toggle:phonetic");
        addSearchSetting(out, strings.get(R.string.variant_final_one_handed), langSection,
                langAlias, Screen.LANGUAGE, "control:one_handed");

        String gesturesSection = strings.get(R.string.variant_final_gestures_title);
        String gesturesAlias = strings.get(R.string.variant_final_search_alias_gestures);
        addSearchSetting(out, strings.get(R.string.variant_final_gesture_swipe_typing),
                gesturesSection, gesturesAlias, Screen.GESTURES,
                "toggle:swipe_typing");
        addSearchSetting(out, strings.get(R.string.variant_final_gesture_swipe_left),
                gesturesSection, gesturesAlias, Screen.GESTURES,
                "toggle:swipeLeft");
        addSearchSetting(out, strings.get(R.string.variant_final_gesture_swipe_right),
                gesturesSection, gesturesAlias, Screen.GESTURES,
                "toggle:swipeRightToAddSpace");
        addSearchSetting(out, strings.get(R.string.variant_final_gesture_hold_delete),
                gesturesSection, gesturesAlias, Screen.GESTURES,
                "toggle:holdSwipeDelete");
        addSearchSetting(out, strings.get(R.string.variant_final_gesture_slide_modifiers),
                gesturesSection, gesturesAlias, Screen.GESTURES,
                "toggle:slide_modifiers");

        String dictSection = strings.get(R.string.variant_final_dictionary_title);
        String dictAlias = strings.get(R.string.variant_final_search_alias_dictionary);
        addSearchSetting(out, strings.get(R.string.variant_final_dict_search_hint), dictSection,
                dictAlias, Screen.DICTIONARY, null);
        addSearchSetting(out, strings.get(R.string.variant_final_dict_open_full), dictSection,
                dictAlias, Screen.DICTIONARY, null);
        if (debugEnabled) {
            addSearchSetting(out, strings.get(R.string.variant_final_dev_share_title),
                    strings.get(R.string.variant_final_dev_title),
                    strings.get(R.string.variant_final_search_alias_developer),
                    Screen.DEVELOPER, "share_logs");
            addSearchSetting(out, strings.get(R.string.variant_final_dev_profile_section),
                    strings.get(R.string.variant_final_dev_title),
                    strings.get(R.string.variant_final_search_alias_developer),
                    Screen.DEVELOPER, "profile");
        }
        addSearchSetting(out, strings.get(R.string.variant_final_dev_record_gestures),
                strings.get(R.string.variant_final_precision_title),
                strings.get(R.string.variant_final_search_alias_typing),
                Screen.PRECISION, "toggle:record_gestures");
        return out;
    }

}
