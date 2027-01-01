package ru.betterkb.mobile.composepoc

import android.content.Context
import ru.betterkb.mobile.R

internal object PocCatalog {
    fun build(context: Context): List<PocCategory> {
        fun row(
            key: String,
            titleRes: Int,
            summaryRes: Int = 0,
            kind: PocRowKind = PocRowKind.ENGINE,
        ): PocRow {
            return PocRow(
                key = key,
                title = context.getString(titleRes),
                summary = if (summaryRes == 0) "" else context.getString(summaryRes),
                kind = kind,
            )
        }

        val gestures = PocCategory(
            id = "gestures",
            title = context.getString(R.string.category_gestures),
            rows = listOf(
                row("swipe_typing", R.string.swipe_typing_title, R.string.swipe_typing_summary),
                row("swipeLeft", R.string.swipe_left_title, R.string.swipe_left_summary),
                row("swipeRightToAddSpace", R.string.swipe_right_title, R.string.swipe_right_summary),
                row("holdSwipeDelete", R.string.hold_swipe_delete_title, R.string.hold_swipe_delete_summary),
                row("record_gestures", R.string.record_gestures_title, R.string.record_gestures_summary),
                row("slide_modifiers", R.string.slide_modifiers_title, R.string.slide_modifiers_summary),
            ),
        )
        val typing = PocCategory(
            id = "typing",
            title = context.getString(R.string.category_typing),
            rows = listOf(
                row("auto_correct", R.string.auto_correct_title, R.string.auto_correct_summary),
                row("autocorrect_after_punctuation",
                    R.string.autocorrect_after_punctuation_title,
                    R.string.autocorrect_after_punctuation_summary),
                row("typo_guard", R.string.typo_guard_title, R.string.typo_guard_summary),
                row("backspace_undo_autocorrection",
                    R.string.backspace_undo_title,
                    R.string.backspace_undo_summary),
                row("smart_space", R.string.smart_space_title, R.string.smart_space_summary),
                row("auto_learn", R.string.auto_learn_title, R.string.auto_learn_summary),
                row("next_word_predictions",
                    R.string.next_word_predictions_title,
                    R.string.next_word_predictions_summary),
                row("context_model", R.string.context_model_title, R.string.context_model_summary),
                row("emoji_suggestions",
                    R.string.emoji_suggestions_title,
                    R.string.emoji_suggestions_summary),
                row("autoCapsBox", R.string.auto_caps_box_title, R.string.auto_caps_box_summary),
                row("incognito", R.string.incognito_title, R.string.incognito_summary,
                    PocRowKind.INCOGNITO),
            ),
        )
        val language = PocCategory(
            id = "language",
            title = context.getString(R.string.category_language),
            rows = listOf(
                row("phonetic", R.string.phonetic_title, kind = PocRowKind.PHONETIC),
            ),
        )
        val appearance = PocCategory(
            id = "appearance",
            title = context.getString(R.string.category_look),
            rows = listOf(
                row(PocKeys.TRANSPARENT_KEYS, R.string.transparent_keys_title,
                    R.string.transparent_keys_summary, PocRowKind.PREF),
                row(PocKeys.KEY_HINTS, R.string.key_hints_title,
                    R.string.key_hints_summary, PocRowKind.PREF),
                row(PocKeys.BOXED_KEYS, R.string.boxed_keys_title,
                    R.string.compose_poc_boxed_keys_summary, PocRowKind.PREF),
                row(PocKeys.KEYBOARD_SIZE, R.string.keyboard_size_title,
                    R.string.compose_poc_keyboard_size_summary, PocRowKind.SLIDER_SIZE),
            ),
        )
        val sound = PocCategory(
            id = "sound",
            title = context.getString(R.string.category_sound),
            rows = listOf(
                row(PocKeys.SOUND, R.string.sound_title, kind = PocRowKind.PREF),
                row(PocKeys.VIBRATE, R.string.vibrate_title, kind = PocRowKind.PREF),
                row("flag_haptic_ticks", R.string.haptic_ticks_title, R.string.haptic_ticks_summary),
                row(PocKeys.SOUND_VOLUME, R.string.sound_volume_title,
                    R.string.sound_volume_summary, PocRowKind.SLIDER_SOUND),
            ),
        )
        val tuning = PocCategory(
            id = "tuning",
            title = context.getString(R.string.category_tuning),
            rows = listOf(
                row("tuning_reset", R.string.tuning_reset_title,
                    R.string.tuning_reset_summary, PocRowKind.RESET),
            ),
        )
        return listOf(gestures, typing, language, appearance, sound, tuning)
    }
}
