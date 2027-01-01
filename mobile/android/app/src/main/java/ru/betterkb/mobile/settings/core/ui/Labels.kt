package ru.betterkb.mobile.settings.core.ui

import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.TuningSettings
import ru.betterkb.mobile.settings.appearance.ThemeSpec
import ru.betterkb.mobile.theme.ThemeResolver
import java.util.Locale

/** Shared resource mappings for settings toggles, presets, theme captions and quick actions. */
object SettingsLabels {
    fun toggleTitleRes(key: String): Int = when (key) {
        "auto_correct" -> R.string.variant_final_toggle_auto_correct
        "autocorrect_after_punctuation" -> R.string.variant_final_toggle_autocorrect_after_punctuation
        "typo_guard" -> R.string.variant_final_toggle_typo_guard
        "backspace_undo_autocorrection" -> R.string.variant_final_toggle_backspace_undo_autocorrection
        "smart_space" -> R.string.variant_final_toggle_smart_space
        "doubleSpaceTapAddsPunctuation" -> R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation
        "multipleSpaceTapAddsPunctuation" -> R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation
        "autoCapsBox" -> R.string.variant_final_toggle_autoCapsBox
        "next_word_predictions" -> R.string.variant_final_toggle_next_word_predictions
        "context_model" -> R.string.variant_final_toggle_context_model
        "emoji_suggestions" -> R.string.variant_final_toggle_emoji_suggestions
        "auto_learn" -> R.string.variant_final_toggle_auto_learn
        "auto_yo" -> R.string.variant_final_toggle_auto_yo
        "incognito" -> R.string.variant_final_toggle_incognito
        "swipe_typing" -> R.string.variant_final_gesture_swipe_typing
        "swipeLeft" -> R.string.variant_final_gesture_swipe_left
        "swipeRightToAddSpace" -> R.string.variant_final_gesture_swipe_right
        "holdSwipeDelete" -> R.string.variant_final_gesture_hold_delete
        "slide_modifiers" -> R.string.variant_final_gesture_slide_modifiers
        "record_gestures" -> R.string.variant_final_dev_record_gestures
        "flag_haptic_ticks" -> R.string.variant_final_haptic_ticks
        "phonetic" -> R.string.variant_final_phonetic
        else -> R.string.variant_final_tuning_switches
    }

    fun toggleSubRes(key: String): Int = when (key) {
        "auto_correct" -> R.string.variant_final_toggle_auto_correct_sub
        "autocorrect_after_punctuation" -> R.string.variant_final_toggle_autocorrect_after_punctuation_sub
        "typo_guard" -> R.string.variant_final_toggle_typo_guard_sub
        "backspace_undo_autocorrection" -> R.string.variant_final_toggle_backspace_undo_autocorrection_sub
        "smart_space" -> R.string.variant_final_toggle_smart_space_sub
        "doubleSpaceTapAddsPunctuation" -> R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation_sub
        "multipleSpaceTapAddsPunctuation" -> R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation_sub
        "autoCapsBox" -> R.string.variant_final_toggle_autoCapsBox_sub
        "next_word_predictions" -> R.string.variant_final_toggle_next_word_predictions_sub
        "context_model" -> R.string.variant_final_toggle_context_model_sub
        "emoji_suggestions" -> R.string.variant_final_toggle_emoji_suggestions_sub
        "auto_learn" -> R.string.variant_final_toggle_auto_learn_sub
        "auto_yo" -> R.string.variant_final_toggle_auto_yo_sub
        "incognito" -> R.string.variant_final_toggle_incognito_sub
        "swipe_typing" -> R.string.variant_final_gesture_swipe_typing_sub
        "swipeLeft" -> R.string.variant_final_gesture_swipe_left_sub
        "swipeRightToAddSpace" -> R.string.variant_final_gesture_swipe_right_sub
        "holdSwipeDelete" -> R.string.variant_final_gesture_hold_delete_sub
        "slide_modifiers" -> R.string.variant_final_gesture_slide_modifiers_sub
        "record_gestures" -> R.string.variant_final_dev_record_gestures_sub
        "flag_haptic_ticks" -> R.string.variant_final_haptic_ticks_sub
        "phonetic" -> R.string.variant_final_phonetic_sub
        else -> R.string.variant_final_tuning_switches
    }

    fun presetNameRes(id: String?): Int = when (id) {
        TuningSettings.PRESET_STRICT -> R.string.variant_final_preset_strict
        TuningSettings.PRESET_RELAXED -> R.string.variant_final_preset_relaxed
        else -> R.string.variant_final_preset_balanced
    }

    fun presetDescRes(id: String): Int = when (id) {
        TuningSettings.PRESET_STRICT -> R.string.variant_final_preset_strict_desc
        TuningSettings.PRESET_RELAXED -> R.string.variant_final_preset_relaxed_desc
        else -> R.string.variant_final_preset_balanced_desc
    }

    fun presetTagRes(id: String): List<Int> = when (id) {
        TuningSettings.PRESET_STRICT -> listOf(
            R.string.variant_final_preset_strict_tag1,
            R.string.variant_final_preset_strict_tag2,
            R.string.variant_final_preset_strict_tag3
        )
        TuningSettings.PRESET_RELAXED -> listOf(
            R.string.variant_final_preset_relaxed_tag1,
            R.string.variant_final_preset_relaxed_tag2,
            R.string.variant_final_preset_relaxed_tag3
        )
        else -> listOf(R.string.variant_final_preset_balanced_tag1)
    }

    fun themeNameRes(key: String): Int? = when {
        ThemeResolver.isSystem(key) -> R.string.variant_final_theme_system
        key == "fresh" -> R.string.variant_final_theme_fresh
        key == "graphite" -> R.string.variant_final_theme_graphite
        key == "amoled" -> R.string.variant_final_theme_amoled
        else -> null
    }

    fun themeCaptionRes(key: String, theme: ThemeSpec): Int {
        if (ThemeResolver.isSystem(key)) return R.string.variant_final_theme_cap_system
        if (key == "amoled") return R.string.variant_final_theme_cap_amoled
        if (key == "graphite") return R.string.variant_final_theme_cap_graphite
        if (key == "fresh") return R.string.variant_final_theme_cap_fresh
        val lower = key.lowercase(Locale.ROOT)
        if (lower.startsWith("catppuccin")) return R.string.variant_final_theme_cap_catppuccin
        if (lower.startsWith("nord")) return R.string.variant_final_theme_cap_nord
        if (lower.startsWith("dracula")) return R.string.variant_final_theme_cap_dracula
        if (lower.startsWith("gruvbox")) return R.string.variant_final_theme_cap_gruvbox
        if (lower.startsWith("solarized")) return R.string.variant_final_theme_cap_solarized
        if (lower.startsWith("rose_pine")) return R.string.variant_final_theme_cap_rose_pine
        return if (theme.dark) R.string.variant_final_theme_cap_dark
        else R.string.variant_final_theme_cap_light
    }

    fun quickLabelRes(action: String): Int = when (action) {
        "clipboard" -> R.string.variant_final_quick_clipboard
        "editor" -> R.string.variant_final_quick_editor
        "launcher" -> R.string.variant_final_quick_launcher
        "themes" -> R.string.variant_final_quick_themes
        else -> R.string.variant_final_quick_settings
    }

    fun quickSubRes(action: String): Int = when (action) {
        "clipboard" -> R.string.variant_final_quick_clipboard_sub
        "editor" -> R.string.variant_final_quick_editor_sub
        "launcher" -> R.string.variant_final_quick_launcher_sub
        "themes" -> R.string.variant_final_quick_themes_sub
        else -> R.string.variant_final_quick_settings_sub
    }

    fun quickIconRes(action: String): Int = when (action) {
        "clipboard" -> R.drawable.variant_final_ic_clipboard
        "editor" -> R.drawable.variant_final_ic_editor
        "launcher" -> R.drawable.variant_final_ic_launcher
        "themes" -> R.drawable.variant_final_ic_themes
        else -> R.drawable.variant_final_ic_settings
    }

    fun paramGroupTitleRes(subgroup: String?): Int = when (subgroup ?: "") {
        "lengths" -> R.string.variant_final_param_group_lengths
        "confidence_oov" -> R.string.variant_final_param_group_confidence_oov
        "confidence_known" -> R.string.variant_final_param_group_confidence_known
        "evidence_oov" -> R.string.variant_final_param_group_evidence_oov
        "evidence_known" -> R.string.variant_final_param_group_evidence_known
        "margin_oov" -> R.string.variant_final_param_group_margin_oov
        "margin_known" -> R.string.variant_final_param_group_margin_known
        "reliefs" -> R.string.variant_final_param_group_reliefs
        else -> R.string.variant_final_tuning_advanced_title
    }

    fun paramGroupDescRes(subgroup: String?): Int? = when (subgroup ?: "") {
        "lengths" -> R.string.variant_final_param_group_lengths_sub
        "confidence_oov" -> R.string.variant_final_param_group_confidence_oov_sub
        "confidence_known" -> R.string.variant_final_param_group_confidence_known_sub
        "evidence_oov" -> R.string.variant_final_param_group_evidence_oov_sub
        "evidence_known" -> R.string.variant_final_param_group_evidence_known_sub
        "margin_oov" -> R.string.variant_final_param_group_margin_oov_sub
        "margin_known" -> R.string.variant_final_param_group_margin_known_sub
        "reliefs" -> R.string.variant_final_param_group_reliefs_sub
        else -> null
    }
}
