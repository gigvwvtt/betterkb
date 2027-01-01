package ru.betterkb.mobile.settings.compose

import android.content.Context
import ru.betterkb.mobile.R
import ru.betterkb.mobile.logging.DebugLogSharePolicy
import ru.betterkb.mobile.settings.HapticSettings
import ru.betterkb.mobile.settings.QuickActionsPrefs
import ru.betterkb.mobile.settings.TuningSettings
import ru.betterkb.mobile.theme.ThemeResolver
import java.util.Locale

/** Resource mappings shared by the Compose UI and ViewModel toasts. */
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

    fun licenseSectionTitleRes(id: String): Int = when (id) {
        "public" -> R.string.variant_final_licenses_section_public
        "q6" -> R.string.variant_final_licenses_section_q6
        "morphology" -> R.string.variant_final_licenses_section_morphology
        "themes" -> R.string.variant_final_licenses_section_themes
        "fonts" -> R.string.variant_final_licenses_section_fonts
        "icons" -> R.string.variant_final_licenses_section_icons
        else -> R.string.variant_final_licenses_title
    }

    fun licenseTitleRes(asset: String): Int = when (asset) {
        "licenses/public-pack/NOTICE.txt" -> R.string.variant_final_license_public_pack_notice_title
        "licenses/public-pack/manifest.json" -> R.string.variant_final_license_public_pack_manifest_title
        "licenses/public/Apache-2.0.txt" -> R.string.variant_final_license_apache_2_title
        "licenses/public/AOSP-LatinIME-NOTICE.txt" -> R.string.variant_final_license_aosp_latinime_notice_title
        "licenses/public/Unicode-3.0.txt" -> R.string.variant_final_license_unicode_3_title
        "licenses/public/MIT-emojilib.txt" -> R.string.variant_final_license_emojilib_mit_title
        "licenses/public/MIT-betterkb.txt" -> R.string.variant_final_license_betterkb_mit_title
        "licenses/Tatoeba-CC-BY-2.0-FR.txt" -> R.string.variant_final_license_tatoeba_cc_by_title
        "licenses/q6/manifest.json" -> R.string.variant_final_license_q6_manifest_title
        "licenses/q6/attribution-ru.txt" -> R.string.variant_final_license_q6_attribution_ru_title
        "licenses/q6/attribution-en.txt" -> R.string.variant_final_license_q6_attribution_en_title
        "licenses/open_morphology/manifest.json" -> R.string.variant_final_license_morph_manifest_title
        "licenses/open_morphology/README.md" -> R.string.variant_final_license_morph_readme_title
        "licenses/open_morphology/licenses/Apache-2.0.txt" -> R.string.variant_final_license_morph_apache_title
        "licenses/open_morphology/licenses/AOSP-NOTICE.txt" -> R.string.variant_final_license_morph_aosp_notice_title
        "licenses/open_morphology/licenses/Hunspell-ru_RU-README.txt" -> R.string.variant_final_license_hunspell_readme_title
        "licenses/open_morphology/licenses/SCOWL-Copyright.txt" -> R.string.variant_final_license_scowl_copyright_title
        "licenses/themes/MIT-Catppuccin.txt" -> R.string.variant_final_license_theme_catppuccin_title
        "licenses/themes/MIT-Dracula.txt" -> R.string.variant_final_license_theme_dracula_title
        "licenses/themes/MIT-Gruvbox.txt" -> R.string.variant_final_license_theme_gruvbox_title
        "licenses/themes/MIT-Nord.txt" -> R.string.variant_final_license_theme_nord_title
        "licenses/themes/MIT-RosePine.txt" -> R.string.variant_final_license_theme_rose_pine_title
        "licenses/themes/MIT-Solarized.txt" -> R.string.variant_final_license_theme_solarized_title
        "licenses/fonts/Apache-2.0-Roboto.txt" -> R.string.variant_final_license_font_roboto_title
        "licenses/fonts/OFL-FiraSans.txt" -> R.string.variant_final_license_font_fira_sans_title
        "licenses/fonts/OFL-Manrope.txt" -> R.string.variant_final_license_font_manrope_title
        "licenses/fonts/OFL-Montserrat.txt" -> R.string.variant_final_license_font_montserrat_title
        "licenses/fonts/OFL-Oswald.txt" -> R.string.variant_final_license_font_oswald_title
        "licenses/fonts/OFL-TitilliumWeb.txt" -> R.string.variant_final_license_font_titillium_web_title
        "licenses/fonts/OFL-ZillaSlab.txt" -> R.string.variant_final_license_font_zilla_slab_title
        "licenses/icons/Apache-2.0-MaterialIcons.txt" -> R.string.variant_final_license_icons_material_title
        else -> R.string.variant_final_licenses_title
    }

    fun licenseDetailRes(asset: String): Int = when (asset) {
        "licenses/public-pack/NOTICE.txt" -> R.string.variant_final_license_public_pack_notice_detail
        "licenses/public-pack/manifest.json" -> R.string.variant_final_license_public_pack_manifest_detail
        "licenses/public/Apache-2.0.txt" -> R.string.variant_final_license_apache_2_detail
        "licenses/public/AOSP-LatinIME-NOTICE.txt" -> R.string.variant_final_license_aosp_latinime_notice_detail
        "licenses/public/Unicode-3.0.txt" -> R.string.variant_final_license_unicode_3_detail
        "licenses/public/MIT-emojilib.txt" -> R.string.variant_final_license_emojilib_mit_detail
        "licenses/public/MIT-betterkb.txt" -> R.string.variant_final_license_betterkb_mit_detail
        "licenses/Tatoeba-CC-BY-2.0-FR.txt" -> R.string.variant_final_license_tatoeba_cc_by_detail
        "licenses/q6/manifest.json" -> R.string.variant_final_license_q6_manifest_detail
        "licenses/q6/attribution-ru.txt" -> R.string.variant_final_license_q6_attribution_ru_detail
        "licenses/q6/attribution-en.txt" -> R.string.variant_final_license_q6_attribution_en_detail
        "licenses/open_morphology/manifest.json" -> R.string.variant_final_license_morph_manifest_detail
        "licenses/open_morphology/README.md" -> R.string.variant_final_license_morph_readme_detail
        "licenses/open_morphology/licenses/Apache-2.0.txt" -> R.string.variant_final_license_morph_apache_detail
        "licenses/open_morphology/licenses/AOSP-NOTICE.txt" -> R.string.variant_final_license_morph_aosp_notice_detail
        "licenses/open_morphology/licenses/Hunspell-ru_RU-README.txt" -> R.string.variant_final_license_hunspell_readme_detail
        "licenses/open_morphology/licenses/SCOWL-Copyright.txt" -> R.string.variant_final_license_scowl_copyright_detail
        "licenses/themes/MIT-Catppuccin.txt" -> R.string.variant_final_license_theme_catppuccin_detail
        "licenses/themes/MIT-Dracula.txt" -> R.string.variant_final_license_theme_dracula_detail
        "licenses/themes/MIT-Gruvbox.txt" -> R.string.variant_final_license_theme_gruvbox_detail
        "licenses/themes/MIT-Nord.txt" -> R.string.variant_final_license_theme_nord_detail
        "licenses/themes/MIT-RosePine.txt" -> R.string.variant_final_license_theme_rose_pine_detail
        "licenses/themes/MIT-Solarized.txt" -> R.string.variant_final_license_theme_solarized_detail
        "licenses/fonts/Apache-2.0-Roboto.txt" -> R.string.variant_final_license_font_roboto_detail
        "licenses/fonts/OFL-FiraSans.txt" -> R.string.variant_final_license_font_fira_sans_detail
        "licenses/fonts/OFL-Manrope.txt" -> R.string.variant_final_license_font_manrope_detail
        "licenses/fonts/OFL-Montserrat.txt" -> R.string.variant_final_license_font_montserrat_detail
        "licenses/fonts/OFL-Oswald.txt" -> R.string.variant_final_license_font_oswald_detail
        "licenses/fonts/OFL-TitilliumWeb.txt" -> R.string.variant_final_license_font_titillium_web_detail
        "licenses/fonts/OFL-ZillaSlab.txt" -> R.string.variant_final_license_font_zilla_slab_detail
        "licenses/icons/Apache-2.0-MaterialIcons.txt" -> R.string.variant_final_license_icons_material_detail
        else -> R.string.variant_final_licenses_missing
    }
}

/** Localized text formatting helpers shared by screens and ViewModel toasts. */
object SettingsFormat {
    fun soundStatus(ctx: Context, result: SoundFeedbackResult): Pair<String, String> {
        val sound = when {
            !result.soundEnabled -> ctx.getString(R.string.variant_final_sound_test_sound_off)
            result.volume <= 0 -> ctx.getString(R.string.variant_final_sound_test_sound_on, 0)
            result.soundStarted && result.soundMuted ->
                ctx.getString(R.string.variant_final_sound_test_sound_muted, result.volume)
            result.soundStarted -> ctx.getString(R.string.variant_final_sound_test_sound_on, result.volume)
            else -> ctx.getString(R.string.variant_final_sound_test_sound_failed)
        }
        val vibrate = when {
            !result.vibrateEnabled -> ctx.getString(R.string.variant_final_sound_test_vib_off)
            result.vibrated -> ctx.getString(R.string.variant_final_sound_test_vib_on, result.vibrateMs)
            else -> ctx.getString(R.string.variant_final_sound_test_vib_failed)
        }
        return sound to vibrate
    }

    fun soundResultLine(ctx: Context, result: SoundFeedbackResult): String {
        if (result.allOff) return ctx.getString(R.string.variant_final_sound_test_off)
        val (sound, vibrate) = soundStatus(ctx, result)
        return ctx.getString(R.string.variant_final_sound_test_result, sound, vibrate)
    }

    fun soundToast(ctx: Context, result: SoundFeedbackResult): String {
        if (result.allOff) return ctx.getString(R.string.variant_final_sound_test_off)
        val (sound, vibrate) = soundStatus(ctx, result)
        return ctx.getString(R.string.variant_final_sound_test_toast, sound, vibrate)
    }

    fun profileLabel(ctx: Context, profile: String): String = when (profile) {
        "private" -> ctx.getString(R.string.variant_final_dev_profile_private_label)
        else -> ctx.getString(R.string.variant_final_dev_profile_public_label)
    }

    fun sourceLabel(ctx: Context, source: String): String = when (source) {
        "pref" -> ctx.getString(R.string.variant_final_dev_source_pref)
        "default" -> ctx.getString(R.string.variant_final_dev_source_default)
        "intent" -> ctx.getString(R.string.variant_final_dev_source_intent)
        "env" -> ctx.getString(R.string.variant_final_dev_source_env)
        "release_forced" -> ctx.getString(R.string.variant_final_dev_source_release)
        else -> source
    }

    fun profileSummary(ctx: Context, profile: ProfileUi): String {
        if (profile.fallback) {
            val reason = if (profile.detail.isEmpty()) profile.reason
            else "${profile.reason} ${profile.detail}"
            return ctx.getString(R.string.variant_final_dev_profile_fallback,
                profileLabel(ctx, profile.active), profileLabel(ctx, profile.requested), reason)
        }
        return ctx.getString(R.string.variant_final_dev_profile_status,
            profileLabel(ctx, profile.active), sourceLabel(ctx, profile.source))
    }

    fun profileSwitchSummary(ctx: Context, last: ProfileSwitchUi): String {
        var base = ctx.getString(R.string.variant_final_profile_switch_summary,
            profileLabel(ctx, last.active), last.userWords)
        if (last.fallback) {
            val reason = if (last.detail.isEmpty()) last.reason else "${last.reason} ${last.detail}"
            base += "\n" + ctx.getString(R.string.variant_final_dev_profile_fallback,
                profileLabel(ctx, last.active), profileLabel(ctx, last.requested), reason)
        }
        return base
    }

    fun paramValue(ctx: Context, param: ru.betterkb.mobile.settings.TuningParam,
                   value: Double): String {
        val number = TuningModel.formatNumber(value, param.isInt())
        return if (param.isInt() || param.unit == "chars") {
            number + " " + ctx.getString(R.string.variant_final_param_unit_chars)
        } else number
    }

    fun paramTitle(ctx: Context, param: ru.betterkb.mobile.settings.TuningParam): String {
        if (param.subgroup == "lengths") {
            return when {
                param.key.endsWith(".short_max_len") ->
                    ctx.getString(R.string.variant_final_param_label_length_short)
                param.key.endsWith(".medium_max_len") ->
                    ctx.getString(R.string.variant_final_param_label_length_medium)
                else -> ctx.getString(R.string.variant_final_param_label_length_long)
            }
        }
        if (param.subgroup == "reliefs") {
            return when {
                param.key.endsWith("elongation_confidence_relief") ->
                    ctx.getString(R.string.variant_final_tuning_primary_relief_elongation)
                param.key.endsWith("user_confidence_relief") ->
                    ctx.getString(R.string.variant_final_tuning_primary_relief_user)
                else -> ctx.getString(R.string.variant_final_param_label_elongation_margin_relief)
            }
        }
        val res = SettingsLabels.paramGroupTitleRes(param.subgroup)
        return ctx.getString(res)
    }

    fun paramSubtitle(ctx: Context, param: ru.betterkb.mobile.settings.TuningParam): String {
        if (param.subgroup == "lengths" || param.subgroup == "reliefs") return param.key
        val lang = if ("en".equals(param.lang, ignoreCase = true))
            ctx.getString(R.string.variant_final_param_lang_en)
        else ctx.getString(R.string.variant_final_param_lang_ru)
        val bucket = when (param.bucket) {
            "short" -> ctx.getString(R.string.variant_final_param_bucket_short)
            "medium" -> ctx.getString(R.string.variant_final_param_bucket_medium)
            "long" -> ctx.getString(R.string.variant_final_param_bucket_long)
            else -> ctx.getString(R.string.variant_final_param_bucket_extra_long)
        }
        return "$lang · $bucket"
    }

    fun themeDisplayName(ctx: Context, theme: ThemeSpec): String {
        val res = SettingsLabels.themeNameRes(theme.key)
        return if (res != null) ctx.getString(res) else theme.name
    }

    fun selectedThemeTitle(ctx: Context, stored: String, theme: ThemeSpec): String =
        if (ThemeResolver.isSystem(stored)) {
            ctx.getString(R.string.variant_final_theme_system) + " → " +
                themeDisplayName(ctx, theme)
        } else {
            themeDisplayName(ctx, theme)
        }

    fun languageTitle(ctx: Context, code: String): String = when (code.lowercase(Locale.ROOT)) {
        "ru" -> ctx.getString(R.string.variant_final_lang_ru)
        "en" -> ctx.getString(R.string.variant_final_lang_en)
        else -> code.uppercase(Locale.ROOT)
    }

    fun languageSubtitle(ctx: Context, code: String): String = when (code.lowercase(Locale.ROOT)) {
        "ru" -> ctx.getString(R.string.variant_final_lang_ru_sub)
        "en" -> ctx.getString(R.string.variant_final_lang_en_sub)
        else -> ctx.getString(R.string.variant_final_lang_current_sub)
    }

    fun pluralWord(ctx: Context, count: Int): String {
        val mod10 = count % 10
        val mod100 = count % 100
        return when {
            mod10 == 1 && mod100 != 11 -> ctx.getString(R.string.variant_final_word_one)
            mod10 in 2..4 && (mod100 < 12 || mod100 > 14) ->
                ctx.getString(R.string.variant_final_word_few)
            else -> ctx.getString(R.string.variant_final_word_many)
        }
    }

    fun wordsCount(ctx: Context, count: Int): String =
        ctx.getString(R.string.variant_final_words_count, count, pluralWord(ctx, count))

    fun quickSummary(ctx: Context, count: Int): String {
        if (count <= 0) return ctx.getString(R.string.variant_final_home_quick_zero)
        val mod100 = count % 100
        val mod10 = mod100 % 10
        val res = when {
            mod100 > 10 && mod100 < 20 -> R.string.variant_final_home_quick_many
            mod10 == 1 -> R.string.variant_final_home_quick_one
            mod10 in 2..4 -> R.string.variant_final_home_quick_few
            else -> R.string.variant_final_home_quick_many
        }
        return ctx.getString(res, count)
    }

    fun soundTileSummary(
        ctx: Context,
        soundOn: Boolean,
        vibrateOn: Boolean,
        volume: Int,
        hapticOn: Boolean,
        hapticDuration: Int
    ): String {
        if (!soundOn && !vibrateOn) return ctx.getString(R.string.variant_final_home_sound_off)
        val vib = if (!vibrateOn) ctx.getString(R.string.variant_final_home_sound_no_vib)
        else if (hapticOn) ctx.getString(R.string.variant_final_home_sound_haptic, hapticDuration)
        else ctx.getString(R.string.variant_final_home_sound_vib_on)
        if (!soundOn) return ctx.getString(R.string.variant_final_home_sound_no_sound, vib)
        return ctx.getString(R.string.variant_final_home_sound_full, volume, vib)
    }

    fun sizeBucket(key: String): Int = when (ru.betterkb.mobile.ui.KeyboardSize.normalize(key)) {
        "XXS", "XS", "S" -> 0
        "M", "M+" -> 1
        "L" -> 2
        else -> 3
    }

    fun sizeShortRes(key: String): Int = when (sizeBucket(key)) {
        0 -> R.string.variant_final_size_short_compact
        1 -> R.string.variant_final_size_short_normal
        2 -> R.string.variant_final_size_short_tall
        else -> R.string.variant_final_size_short_xl
    }

    fun sizeCaptionRes(index: Int): Int = when {
        index <= 2 -> R.string.variant_final_size_small
        index <= 5 -> R.string.variant_final_size_normal
        else -> R.string.variant_final_size_xlarge
    }

    fun warnShortRes(warning: DebugLogSharePolicy.Warning): List<Int> = when (warning) {
        DebugLogSharePolicy.Warning.UNREDACTED ->
            listOf(R.string.variant_final_warn_unredacted_short)
        DebugLogSharePolicy.Warning.UNENCRYPTED ->
            listOf(R.string.variant_final_warn_unencrypted_short)
        DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED -> listOf(
            R.string.variant_final_warn_unencrypted_short,
            R.string.variant_final_warn_unredacted_short,
            R.string.variant_final_warn_both_short
        )
        else -> emptyList()
    }

    fun warnBodyRes(warning: DebugLogSharePolicy.Warning): Int = when (warning) {
        DebugLogSharePolicy.Warning.UNREDACTED -> R.string.variant_final_warn_unredacted
        DebugLogSharePolicy.Warning.UNENCRYPTED -> R.string.variant_final_warn_unencrypted
        DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED -> R.string.variant_final_warn_both
        else -> R.string.variant_final_warn_both
    }

    fun warnConfirmRes(warning: DebugLogSharePolicy.Warning): Int = when (warning) {
        DebugLogSharePolicy.Warning.UNREDACTED -> R.string.variant_final_warn_confirm_unredacted
        DebugLogSharePolicy.Warning.UNENCRYPTED -> R.string.variant_final_warn_confirm_unencrypted
        DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED -> R.string.variant_final_warn_confirm_both
        else -> R.string.variant_final_warn_confirm_both
    }
}
