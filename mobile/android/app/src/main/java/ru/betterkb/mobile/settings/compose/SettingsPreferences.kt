package ru.betterkb.mobile.settings.compose

import ru.betterkb.mobile.settings.HapticSettings
import ru.betterkb.mobile.ui.IconStyle
import ru.betterkb.mobile.ui.KeyHints
import ru.betterkb.mobile.ui.KeySurfaceStyle
import ru.betterkb.mobile.ui.KeyboardFonts
import ru.betterkb.mobile.ui.KeyboardSize
import ru.betterkb.mobile.ui.KeyboardTextSize
import kotlin.math.roundToInt

/** Minimal SharedPreferences seam so preference mapping is testable without Android. */
interface PrefsStore {
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getInt(key: String, defaultValue: Int): Int
    fun putInt(key: String, value: Int)
    fun getString(key: String, defaultValue: String?): String?
    fun putString(key: String, value: String)
    fun putStringCommit(key: String, value: String)
    fun contains(key: String): Boolean
}

/** Typed preference mapping using the same keys and defaults as the keyboard IME. */
class SettingsPreferences(private val store: PrefsStore) {
    fun soundEnabled(): Boolean = store.getBoolean(KEY_SOUND, true)
    fun setSoundEnabled(value: Boolean) = store.putBoolean(KEY_SOUND, value)

    fun soundVolume(): Int = clampVolume(store.getInt(KEY_SOUND_VOLUME, DEFAULT_VOLUME))
    fun soundVolumeDisplay(): Int =
        ((soundVolume() / 5.0).roundToInt() * 5).coerceIn(0, 100)
    fun setSoundVolume(value: Int) = store.putInt(KEY_SOUND_VOLUME, clampVolume(value))

    fun vibrateEnabled(): Boolean = store.getBoolean(KEY_VIBRATE, true)
    fun setVibrateEnabled(value: Boolean) = store.putBoolean(KEY_VIBRATE, value)

    fun hapticDuration(): Int = HapticSettings.clampDuration(
        store.getInt(HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS))
    fun setHapticDuration(value: Int) =
        store.putInt(HapticSettings.DURATION_KEY, HapticSettings.clampDuration(value))

    fun keyboardSize(): String = KeyboardSize.normalize(store.getString(KEY_KEYBOARD_SIZE, "M"))
    fun setKeyboardSize(value: String) =
        store.putString(KEY_KEYBOARD_SIZE, KeyboardSize.normalize(value))

    fun keyTextSize(): String = KeyboardTextSize.normalize(
        store.getString(KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT))
    fun setKeyTextSize(value: String) =
        store.putString(KeyboardTextSize.PREFS_KEY, KeyboardTextSize.normalize(value))

    fun keyboardFont(): String = KeyboardFonts.normalize(
        store.getString(KeyboardFonts.PREFS_KEY, KeyboardFonts.DEFAULT_FILE))
    fun setKeyboardFont(value: String) =
        store.putString(KeyboardFonts.PREFS_KEY, KeyboardFonts.normalize(value))

    fun transparentKeys(): Boolean =
        store.getBoolean(KeySurfaceStyle.PREFS_KEY, false)
    fun setTransparentKeys(value: Boolean) =
        store.putBoolean(KeySurfaceStyle.PREFS_KEY, value)

    fun boxedKeys(): Boolean = store.getBoolean(KEY_BOXED_KEYS, false)
    fun setBoxedKeys(value: Boolean) = store.putBoolean(KEY_BOXED_KEYS, value)

    fun keyHints(): Boolean = KeyHints.normalize(
        store.getBoolean(KeyHints.PREFS_KEY, KeyHints.DEFAULT))
    fun setKeyHints(value: Boolean) = store.putBoolean(KeyHints.PREFS_KEY, KeyHints.normalize(value))

    fun spaceLabel(): String = normalizeSpaceLabel(store.getString(KEY_SPACE_LABEL, "layout"))
    fun setSpaceLabel(value: String) = store.putString(KEY_SPACE_LABEL, normalizeSpaceLabel(value))

    fun iconStyle(): String = IconStyle.normalize(store.getString(IconStyle.PREFS_KEY, IconStyle.OUTLINE))
    fun setIconStyle(value: String) = store.putString(IconStyle.PREFS_KEY, IconStyle.normalize(value))

    fun oneHandedSide(): String = normalizeOneHanded(store.getString(KEY_ONE_HANDED, "off"))
    fun setOneHandedSide(value: String) =
        store.putString(KEY_ONE_HANDED, normalizeOneHanded(value))

    fun language(): String {
        val raw = store.getString(KEY_LANGUAGE, "ru")?.trim()?.lowercase()
        return if (raw.isNullOrEmpty()) "ru" else raw
    }

    fun setLanguage(value: String) = store.putString(KEY_LANGUAGE, value)

    fun storedTheme(): String = ThemeStateModel.normalizeStored(store.getString(KEY_THEME, ""))
    fun setStoredTheme(value: String, commit: Boolean = true) {
        val normalized = ThemeStateModel.normalizeStored(value)
        if (commit) store.putStringCommit(KEY_THEME, normalized) else store.putString(KEY_THEME, normalized)
    }

    fun quickActionsRaw(): String? =
        if (store.contains(KEY_QUICK_ACTIONS)) store.getString(KEY_QUICK_ACTIONS, "") else null
    fun setQuickActionsRaw(value: String) = store.putString(KEY_QUICK_ACTIONS, value)

    fun paletteCache(): ThemeSpec? {
        if (!store.getBoolean(PREFIX_PALETTE + "cached", false)) return null
        val base = ThemeSpec()
        return base.copy(
            dark = store.getBoolean(PREFIX_PALETTE + "dark", false),
            companionIsDark = store.getBoolean(PREFIX_PALETTE + "companion_dark", false),
            bg1 = store.getInt(PREFIX_PALETTE + "bg1", base.bg1),
            bg2 = store.getInt(PREFIX_PALETTE + "bg2", base.bg2),
            keyFg = store.getInt(PREFIX_PALETTE + "key_fg", base.keyFg),
            suggestionFg = store.getInt(PREFIX_PALETTE + "suggestion_fg", base.suggestionFg),
            actionBg = store.getInt(PREFIX_PALETTE + "action_bg", base.actionBg),
            actionFg = store.getInt(PREFIX_PALETTE + "action_fg", base.actionFg),
            buttonBg = store.getInt(PREFIX_PALETTE + "button_bg", base.buttonBg),
            swipe = store.getInt(PREFIX_PALETTE + "swipe", base.swipe)
        )
    }

    fun cachePalette(theme: ThemeSpec) {
        store.putBoolean(PREFIX_PALETTE + "cached", true)
        store.putBoolean(PREFIX_PALETTE + "dark", theme.dark)
        store.putBoolean(PREFIX_PALETTE + "companion_dark", theme.companionIsDark)
        store.putInt(PREFIX_PALETTE + "bg1", theme.bg1)
        store.putInt(PREFIX_PALETTE + "bg2", theme.bg2)
        store.putInt(PREFIX_PALETTE + "key_fg", theme.keyFg)
        store.putInt(PREFIX_PALETTE + "suggestion_fg", theme.suggestionFg)
        store.putInt(PREFIX_PALETTE + "action_bg", theme.actionBg)
        store.putInt(PREFIX_PALETTE + "action_fg", theme.actionFg)
        store.putInt(PREFIX_PALETTE + "button_bg", theme.buttonBg)
        store.putInt(PREFIX_PALETTE + "swipe", theme.swipe)
    }

    companion object {
        const val PREFS = "betterkb_ui"
        const val KEY_SOUND = "sound"
        const val KEY_SOUND_VOLUME = "sound_volume"
        const val KEY_VIBRATE = "vibrate"
        const val KEY_KEYBOARD_SIZE = "keyboard_size"
        const val KEY_BOXED_KEYS = "boxed_keys"
        const val KEY_SPACE_LABEL = "space_label"
        const val KEY_ONE_HANDED = "one_handed_side"
        const val KEY_LANGUAGE = "language"
        const val KEY_THEME = "theme"
        const val KEY_QUICK_ACTIONS = "quick_actions"
        const val PREFIX_PALETTE = "variant_final_palette_"
        const val DEFAULT_VOLUME = 60

        fun clampVolume(value: Int): Int = value.coerceIn(0, 100)

        fun normalizeSpaceLabel(value: String?): String = when (value) {
            "app", "off" -> value
            else -> "layout"
        }

        fun normalizeOneHanded(value: String?): String = when (value) {
            "left", "right" -> value
            else -> "off"
        }
    }
}
