package ru.betterkb.mobile.settings.compose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsPreferencesTest {
    private class MemoryStore(initial: Map<String, Any> = emptyMap()) : PrefsStore {
        val values = initial.toMutableMap()

        override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
            values[key] as? Boolean ?: defaultValue

        override fun putBoolean(key: String, value: Boolean) {
            values[key] = value
        }

        override fun getInt(key: String, defaultValue: Int): Int =
            values[key] as? Int ?: defaultValue

        override fun putInt(key: String, value: Int) {
            values[key] = value
        }

        override fun getString(key: String, defaultValue: String?): String? =
            values[key] as? String ?: defaultValue

        override fun putString(key: String, value: String) {
            values[key] = value
        }

        override fun putStringCommit(key: String, value: String) {
            values[key] = value
        }

        override fun contains(key: String): Boolean = values.containsKey(key)
    }

    @Test
    fun defaultsMatchKeyboardPrefs() {
        val prefs = SettingsPreferences(MemoryStore())
        assertTrue(prefs.soundEnabled())
        assertEquals(60, prefs.soundVolume())
        assertEquals(60, prefs.soundVolumeDisplay())
        assertTrue(prefs.vibrateEnabled())
        assertEquals(25, prefs.hapticDuration())
        assertEquals("M", prefs.keyboardSize())
        assertEquals("adaptive", prefs.keyTextSize())
        assertEquals("Manrope-Medium.ttf", prefs.keyboardFont())
        assertFalse(prefs.transparentKeys())
        assertFalse(prefs.boxedKeys())
        assertTrue(prefs.keyHints())
        assertEquals("layout", prefs.spaceLabel())
        assertEquals("outline", prefs.iconStyle())
        assertEquals("off", prefs.oneHandedSide())
        assertEquals("ru", prefs.language())
        assertEquals("", prefs.storedTheme())
        assertNull(prefs.quickActionsRaw())
    }

    @Test
    fun writesClampAndNormalizeValues() {
        val store = MemoryStore()
        val prefs = SettingsPreferences(store)
        prefs.setSoundVolume(137)
        assertEquals(100, prefs.soundVolume())
        prefs.setSoundVolume(-4)
        assertEquals(0, prefs.soundVolume())
        prefs.setSoundVolume(63)
        assertEquals(63, prefs.soundVolume())
        assertEquals(65, prefs.soundVolumeDisplay())

        prefs.setHapticDuration(500)
        assertEquals(80, prefs.hapticDuration())
        prefs.setHapticDuration(0)
        assertEquals(1, prefs.hapticDuration())

        prefs.setKeyboardSize("Small")
        assertEquals("S", prefs.keyboardSize())
        prefs.setKeyTextSize("weird")
        assertEquals("adaptive", prefs.keyTextSize())
        prefs.setKeyboardFont("no-such-font")
        assertEquals("Manrope-Medium.ttf", prefs.keyboardFont())
        prefs.setSpaceLabel("bogus")
        assertEquals("layout", prefs.spaceLabel())
        prefs.setOneHandedSide("diagonal")
        assertEquals("off", prefs.oneHandedSide())
        prefs.setIconStyle("weird")
        assertEquals("outline", prefs.iconStyle())
        prefs.setLanguage("EN")
        assertEquals("en", prefs.language())
    }

    @Test
    fun themeAndPaletteCacheRoundTrip() {
        val store = MemoryStore()
        val prefs = SettingsPreferences(store)
        prefs.setStoredTheme(" Системная ")
        assertEquals("system", prefs.storedTheme())
        prefs.setStoredTheme("catppuccin_mocha")
        assertEquals("catppuccin_mocha", prefs.storedTheme())

        val theme = ThemeSpec(
            key = "amoled", name = "AMOLED", dark = true,
            bg1 = 0xFF000000.toInt(), bg2 = 0xFF000000.toInt(),
            keyFg = 0xFFFFFFFF.toInt(), actionBg = 0xFF22D3EE.toInt(),
            actionFg = 0xFF000000.toInt()
        )
        prefs.cachePalette(theme)
        val cached = prefs.paletteCache()
        assertEquals(true, cached?.dark)
        assertEquals(0xFF000000.toInt(), cached?.bg1)
        assertEquals(0xFF22D3EE.toInt(), cached?.actionBg)
    }

    @Test
    fun quickActionsKeepEmptyStringDistinctFromMissingPref() {
        val prefs = SettingsPreferences(MemoryStore())
        assertNull(prefs.quickActionsRaw())
        prefs.setQuickActionsRaw("")
        assertEquals("", prefs.quickActionsRaw())
        prefs.setQuickActionsRaw("settings,clipboard")
        assertEquals("settings,clipboard", prefs.quickActionsRaw())
    }
}
