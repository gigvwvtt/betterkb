package ru.betterkb.mobile.settings.appearance

import ru.betterkb.mobile.settings.core.PrefsStore
import ru.betterkb.mobile.ui.IconStyle
import ru.betterkb.mobile.ui.KeyHints
import ru.betterkb.mobile.ui.KeySurfaceStyle
import ru.betterkb.mobile.ui.KeyboardFonts
import ru.betterkb.mobile.ui.KeyboardSize
import ru.betterkb.mobile.ui.KeyboardTextSize

/** Appearance feature persistence boundary. Uses the same keys as the IME. */
interface AppearanceStore {
    fun storedTheme(): String
    fun setStoredTheme(value: String, commit: Boolean = true)
    fun paletteCache(): ThemeSpec?
    fun cachePalette(theme: ThemeSpec)
    fun keyboardSize(): String
    fun setKeyboardSize(value: String)
    fun keyTextSize(): String
    fun setKeyTextSize(value: String)
    fun keyboardFont(): String
    fun setKeyboardFont(value: String)
    fun transparentKeys(): Boolean
    fun setTransparentKeys(value: Boolean)
    fun boxedKeys(): Boolean
    fun setBoxedKeys(value: Boolean)
    fun keyHints(): Boolean
    fun setKeyHints(value: Boolean)
    fun spaceLabel(): String
    fun setSpaceLabel(value: String)
    fun iconStyle(): String
    fun setIconStyle(value: String)
}

class PrefsAppearanceStore(private val store: PrefsStore) : AppearanceStore {
    override fun storedTheme(): String =
        ThemeStateModel.normalizeStored(store.getString(KEY_THEME, ""))

    override fun setStoredTheme(value: String, commit: Boolean) {
        val normalized = ThemeStateModel.normalizeStored(value)
        if (commit) store.putStringCommit(KEY_THEME, normalized)
        else store.putString(KEY_THEME, normalized)
    }

    override fun paletteCache(): ThemeSpec? {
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

    override fun cachePalette(theme: ThemeSpec) {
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

    override fun keyboardSize(): String = KeyboardSize.normalize(store.getString(KEY_SIZE, "M"))
    override fun setKeyboardSize(value: String) = store.putString(KEY_SIZE, KeyboardSize.normalize(value))

    override fun keyTextSize(): String = KeyboardTextSize.normalize(
        store.getString(KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT))
    override fun setKeyTextSize(value: String) =
        store.putString(KeyboardTextSize.PREFS_KEY, KeyboardTextSize.normalize(value))

    override fun keyboardFont(): String = KeyboardFonts.normalize(
        store.getString(KeyboardFonts.PREFS_KEY, KeyboardFonts.DEFAULT_FILE))
    override fun setKeyboardFont(value: String) =
        store.putString(KeyboardFonts.PREFS_KEY, KeyboardFonts.normalize(value))

    override fun transparentKeys(): Boolean =
        store.getBoolean(KeySurfaceStyle.PREFS_KEY, false)
    override fun setTransparentKeys(value: Boolean) =
        store.putBoolean(KeySurfaceStyle.PREFS_KEY, value)

    override fun boxedKeys(): Boolean = store.getBoolean(KEY_BOXED_KEYS, false)
    override fun setBoxedKeys(value: Boolean) = store.putBoolean(KEY_BOXED_KEYS, value)

    override fun keyHints(): Boolean =
        KeyHints.normalize(store.getBoolean(KeyHints.PREFS_KEY, KeyHints.DEFAULT))
    override fun setKeyHints(value: Boolean) =
        store.putBoolean(KeyHints.PREFS_KEY, KeyHints.normalize(value))

    override fun spaceLabel(): String =
        normalizeSpaceLabel(store.getString(KEY_SPACE_LABEL, "layout"))
    override fun setSpaceLabel(value: String) =
        store.putString(KEY_SPACE_LABEL, normalizeSpaceLabel(value))

    override fun iconStyle(): String =
        IconStyle.normalize(store.getString(IconStyle.PREFS_KEY, IconStyle.OUTLINE))
    override fun setIconStyle(value: String) =
        store.putString(IconStyle.PREFS_KEY, IconStyle.normalize(value))

    companion object {
        const val KEY_THEME = "theme"
        const val KEY_SIZE = "keyboard_size"
        const val KEY_BOXED_KEYS = "boxed_keys"
        const val KEY_SPACE_LABEL = "space_label"
        const val PREFIX_PALETTE = "variant_final_palette_"

        fun normalizeSpaceLabel(value: String?): String = when (value) {
            "app", "off" -> value
            else -> "layout"
        }
    }
}
