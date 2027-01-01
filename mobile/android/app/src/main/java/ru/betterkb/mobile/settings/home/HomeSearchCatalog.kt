package ru.betterkb.mobile.settings.home

import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.DebugGate
import ru.betterkb.mobile.settings.core.SearchModel
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.core.StringProvider

interface SearchCatalog {
    fun entries(): List<SearchModel.Entry>
}

class ResourceSearchCatalog(
    private val strings: StringProvider,
    private val debug: Boolean
) : SearchCatalog {
    override fun entries(): List<SearchModel.Entry> {
        val out = ArrayList<SearchModel.Entry>()
        fun screen(titleRes: Int, subRes: Int, target: SettingsScreen, aliasRes: Int) {
            out.add(SearchModel.Entry.create(
                strings.get(titleRes), strings.get(subRes),
                strings.get(aliasRes), target
            ))
        }
        fun setting(titleRes: Int, section: String, alias: String, target: SettingsScreen,
                    anchor: String? = null) {
            out.add(SearchModel.Entry.create(
                strings.get(titleRes), section, alias, target, anchor
            ))
        }

        screen(R.string.variant_final_text_title, R.string.variant_final_task_typing_sub,
            SettingsScreen.TEXT, R.string.variant_final_search_alias_typing)
        screen(R.string.variant_final_precision_title, R.string.variant_final_precision_entry_sub,
            SettingsScreen.PRECISION, R.string.variant_final_search_alias_typing)
        screen(R.string.variant_final_appearance_title, R.string.variant_final_task_appearance_sub,
            SettingsScreen.APPEARANCE, R.string.variant_final_search_alias_appearance)
        screen(R.string.variant_final_sound_title, R.string.variant_final_task_sound_sub,
            SettingsScreen.SOUND, R.string.variant_final_search_alias_sound)
        screen(R.string.variant_final_language_title, R.string.variant_final_task_language_sub,
            SettingsScreen.LANGUAGE, R.string.variant_final_search_alias_language)
        screen(R.string.variant_final_gestures_title, R.string.variant_final_task_gestures_sub,
            SettingsScreen.GESTURES, R.string.variant_final_search_alias_gestures)
        screen(R.string.variant_final_dictionary_title, R.string.variant_final_task_dictionary_sub,
            SettingsScreen.DICTIONARY, R.string.variant_final_search_alias_dictionary)
        screen(R.string.variant_final_quick_title, R.string.variant_final_task_quick_sub,
            SettingsScreen.QUICK, R.string.variant_final_search_alias_quick)
        screen(R.string.variant_final_help_title, R.string.variant_final_task_help_sub,
            SettingsScreen.HELP, R.string.variant_final_search_alias_help)
        screen(R.string.variant_final_about_title, R.string.variant_final_task_about_sub,
            SettingsScreen.ABOUT, R.string.variant_final_search_alias_about)
        screen(R.string.variant_final_licenses_title, R.string.variant_final_task_about_sub,
            SettingsScreen.LICENSES, R.string.variant_final_search_alias_about)
        if (DebugGate.searchIncludesDeveloper(debug)) {
            screen(R.string.variant_final_dev_title, R.string.variant_final_dev_sub,
                SettingsScreen.DEVELOPER, R.string.variant_final_search_alias_developer)
        }

        val typingSection = strings.get(R.string.variant_final_text_title)
        val typingAlias = strings.get(R.string.variant_final_search_alias_typing)
        setting(R.string.variant_final_preset_strict, typingSection, typingAlias,
            SettingsScreen.TEXT, "presets")
        val typingToggles = listOf(
            R.string.variant_final_toggle_auto_correct to "auto_correct",
            R.string.variant_final_toggle_autocorrect_after_punctuation to "autocorrect_after_punctuation",
            R.string.variant_final_toggle_typo_guard to "typo_guard",
            R.string.variant_final_toggle_backspace_undo_autocorrection to "backspace_undo_autocorrection",
            R.string.variant_final_toggle_smart_space to "smart_space",
            R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation to "doubleSpaceTapAddsPunctuation",
            R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation to "multipleSpaceTapAddsPunctuation",
            R.string.variant_final_toggle_auto_learn to "auto_learn",
            R.string.variant_final_toggle_next_word_predictions to "next_word_predictions",
            R.string.variant_final_toggle_emoji_suggestions to "emoji_suggestions",
            R.string.variant_final_toggle_autoCapsBox to "autoCapsBox",
            R.string.variant_final_toggle_context_model to "context_model",
            R.string.variant_final_toggle_auto_yo to "auto_yo",
            R.string.variant_final_toggle_incognito to "incognito"
        )
        for ((titleRes, key) in typingToggles) {
            setting(titleRes, typingSection, typingAlias, SettingsScreen.TEXT, "toggle:$key")
        }
        setting(R.string.variant_final_precision_entry, typingSection, typingAlias,
            SettingsScreen.PRECISION, "screen:precision")
        setting(R.string.variant_final_tuner_title, typingSection, typingAlias,
            SettingsScreen.PRECISION, "screen:tuner")

        val lookSection = strings.get(R.string.variant_final_appearance_title)
        val lookAlias = strings.get(R.string.variant_final_search_alias_appearance)
        val lookSettings = listOf(
            R.string.variant_final_theme_section to "control:theme",
            R.string.variant_final_size_title to "control:size",
            R.string.variant_final_text_size_title to "control:text_size",
            R.string.variant_final_font_title to "control:font",
            R.string.variant_final_keys_transparent to "toggle:transparent_keys",
            R.string.variant_final_keys_boxed to "toggle:boxed_keys",
            R.string.variant_final_keys_hints to "toggle:key_hints",
            R.string.variant_final_space_label to "control:space_label",
            R.string.variant_final_keys_icon_style to "control:icon_style"
        )
        for ((titleRes, anchor) in lookSettings) {
            setting(titleRes, lookSection, lookAlias, SettingsScreen.APPEARANCE, anchor)
        }

        val soundSection = strings.get(R.string.variant_final_sound_title)
        val soundAlias = strings.get(R.string.variant_final_search_alias_sound)
        val soundSettings = listOf(
            R.string.variant_final_sound_enabled to "toggle:sound",
            R.string.variant_final_sound_volume to "slider:volume",
            R.string.variant_final_vibrate_enabled to "toggle:vibrate",
            R.string.variant_final_haptic_ticks to "toggle:haptic_ticks",
            R.string.variant_final_sound_test_title to "sound:test"
        )
        for ((titleRes, anchor) in soundSettings) {
            setting(titleRes, soundSection, soundAlias, SettingsScreen.SOUND, anchor)
        }

        val langSection = strings.get(R.string.variant_final_language_title)
        val langAlias = strings.get(R.string.variant_final_search_alias_language)
        setting(R.string.variant_final_lang_ru, langSection, langAlias,
            SettingsScreen.LANGUAGE, "lang:list")
        setting(R.string.variant_final_lang_en, langSection, langAlias,
            SettingsScreen.LANGUAGE, "lang:list")
        setting(R.string.variant_final_phonetic, langSection, langAlias,
            SettingsScreen.LANGUAGE, "toggle:phonetic")
        setting(R.string.variant_final_one_handed, langSection, langAlias,
            SettingsScreen.LANGUAGE, "control:one_handed")

        val gesturesSection = strings.get(R.string.variant_final_gestures_title)
        val gesturesAlias = strings.get(R.string.variant_final_search_alias_gestures)
        val gestureSettings = listOf(
            R.string.variant_final_gesture_swipe_typing to "swipe_typing",
            R.string.variant_final_gesture_swipe_left to "swipeLeft",
            R.string.variant_final_gesture_swipe_right to "swipeRightToAddSpace",
            R.string.variant_final_gesture_hold_delete to "holdSwipeDelete",
            R.string.variant_final_gesture_slide_modifiers to "slide_modifiers"
        )
        for ((titleRes, key) in gestureSettings) {
            setting(titleRes, gesturesSection, gesturesAlias,
                SettingsScreen.GESTURES, "toggle:$key")
        }

        val dictSection = strings.get(R.string.variant_final_dictionary_title)
        val dictAlias = strings.get(R.string.variant_final_search_alias_dictionary)
        setting(R.string.variant_final_dict_search_hint, dictSection, dictAlias,
            SettingsScreen.DICTIONARY, null)
        setting(R.string.variant_final_dict_open_full, dictSection, dictAlias,
            SettingsScreen.DICTIONARY, null)
        if (DebugGate.searchIncludesDeveloper(debug)) {
            val devSection = strings.get(R.string.variant_final_dev_title)
            val devAlias = strings.get(R.string.variant_final_search_alias_developer)
            setting(R.string.variant_final_dev_share_title, devSection, devAlias,
                SettingsScreen.DEVELOPER, "share_logs")
            setting(R.string.variant_final_dev_profile_section, devSection, devAlias,
                SettingsScreen.DEVELOPER, "profile")
        }
        setting(R.string.variant_final_dev_record_gestures,
            strings.get(R.string.variant_final_precision_title), typingAlias,
            SettingsScreen.PRECISION, "toggle:record_gestures")
        return out
    }
}
