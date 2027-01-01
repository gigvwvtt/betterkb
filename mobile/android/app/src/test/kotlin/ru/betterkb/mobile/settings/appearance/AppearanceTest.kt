package ru.betterkb.mobile.settings.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.betterkb.mobile.settings.core.SettingsResult
import ru.betterkb.mobile.settings.testing.InMemoryPrefsStore
import ru.betterkb.mobile.settings.testing.RecordingLogger
import ru.betterkb.mobile.theme.ThemeRoles

class AppearanceTest {
    @Test
    fun paletteKeepsReadableRolesInLightAndDark() {
        val light = SettingsPalette.from(ThemeSpec(
            dark = false, bg1 = 0xFFF8FAFC.toInt(), bg2 = 0xFFF8FAFC.toInt(),
            keyFg = 0xFF1F2937.toInt(), suggestionFg = 0xFF4B5563.toInt(),
            actionBg = 0xFF0F766E.toInt(), actionFg = 0xFFFFFFFF.toInt(),
            buttonBg = 0xFFD7E9E8.toInt(), swipe = 0xFF14B8A6.toInt()
        ))
        assertFalse(light.dark)
        assertTrue(ThemeRoles.contrast(light.bg, light.ink) >= 7.0)
        assertTrue(ThemeRoles.contrast(light.card, light.muted) >= 4.5)
        assertTrue(ThemeRoles.contrast(light.accent, light.onAccent) >= 4.5)
        assertTrue(ThemeRoles.contrast(light.inverseBg, light.inverseInk) >= 7.0)

        val dark = SettingsPalette.from(ThemeSpec(
            dark = true, bg1 = 0xFF000000.toInt(), bg2 = 0xFF000000.toInt(),
            keyFg = 0xFFF5F7FA.toInt(), suggestionFg = 0xFFA8B0BD.toInt(),
            actionBg = 0xFF22D3EE.toInt(), actionFg = 0xFF000000.toInt(),
            buttonBg = 0xFF22222A.toInt(), swipe = 0xFFA78BFA.toInt()
        ))
        assertTrue(dark.dark)
        assertTrue(ThemeRoles.contrast(dark.bg, dark.ink) >= 7.0)
        assertTrue(ThemeRoles.contrast(dark.accent, dark.onAccent) >= 4.5)
        assertTrue(ThemeRoles.contrast(dark.card, dark.faint) >= 3.0)
    }

    @Test
    fun themeStateTracksSystemAndStoredSelection() {
        assertEquals("system", ThemeStateModel.normalizeStored(" Системная "))
        assertEquals("fresh", ThemeStateModel.resolveRequested("system", false))
        assertEquals("graphite", ThemeStateModel.resolveRequested("system", true))
        assertEquals("system", ThemeStateModel.storedAfterSelection("system", "graphite"))
        assertEquals("amoled", ThemeStateModel.selectedKey("amoled", "fresh"))
        assertEquals("graphite", ThemeStateModel.selectedKey("", "graphite"))
        assertTrue(ThemeStateModel.matches("system", "system", true))
        assertFalse(ThemeStateModel.matches("system", "fresh", false))
        assertFalse(ThemeStateModel.matches("", "fresh", false))
    }

    @Test
    fun prefsStoreUsesKeyboardKeysDefaultsAndClamps() {
        val prefs = PrefsAppearanceStore(InMemoryPrefsStore())
        assertEquals("", prefs.storedTheme())
        assertEquals("M", prefs.keyboardSize())
        assertEquals("adaptive", prefs.keyTextSize())
        assertEquals("Manrope-Medium.ttf", prefs.keyboardFont())
        assertFalse(prefs.transparentKeys())
        assertFalse(prefs.boxedKeys())
        assertTrue(prefs.keyHints())
        assertEquals("layout", prefs.spaceLabel())
        assertEquals("outline", prefs.iconStyle())

        prefs.setStoredTheme(" Системная ")
        assertEquals("system", prefs.storedTheme())
        prefs.setKeyboardSize("Small")
        assertEquals("S", prefs.keyboardSize())
        prefs.setKeyTextSize("weird")
        assertEquals("adaptive", prefs.keyTextSize())
        prefs.setKeyboardFont("no-such-font")
        assertEquals("Manrope-Medium.ttf", prefs.keyboardFont())
        prefs.setSpaceLabel("bogus")
        assertEquals("layout", prefs.spaceLabel())
        prefs.setIconStyle("weird")
        assertEquals("outline", prefs.iconStyle())
        assertTrue(prefs.paletteCache() == null)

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
    fun themeSelectionUseCaseSyncsAndSelectsWithFakeGateway() {
        val store = PrefsAppearanceStore(InMemoryPrefsStore())
        val gateway = FakeThemeGateway()
        val logger = RecordingLogger()
        val useCase = ThemeSelectionUseCase(store, gateway, logger)

        gateway.known = listOf(ThemeIdentity("fresh", "Fresh"), ThemeIdentity("graphite", "Graphite"))
        gateway.activeKey = "fresh"
        store.setStoredTheme("missing", commit = true)
        useCase.syncStoredTheme()
        assertEquals("fresh", store.storedTheme())
        assertTrue(logger.events.any { it.startsWith("theme.stored_unknown") })

        store.setStoredTheme("system", commit = true)
        gateway.night = true
        val result = useCase.select("system", system = true)
        assertTrue(result is SettingsResult.Ok)
        assertEquals("graphite", gateway.activeKey)
        assertEquals("system", store.storedTheme())
        assertTrue(logger.events.any { it.startsWith("theme.change") })

        gateway.failSet = true
        val failed = useCase.select("fresh", system = false)
        assertTrue(failed is SettingsResult.Err)
    }

    private class FakeThemeGateway : ThemeGateway {
        var known: List<ThemeIdentity> = listOf(ThemeIdentity("fresh", "Fresh"))
        var activeKey: String = "fresh"
        var night: Boolean = false
        var failSet: Boolean = false

        override fun snapshot(): ThemeSnapshot? = null
        override fun knownThemes(): List<ThemeIdentity> = known
        override fun isNightMode(): Boolean = night
        override fun setTheme(key: String): Boolean {
            if (failSet) return false
            activeKey = key
            return true
        }
        override fun activeThemeKey(): String = activeKey
        override fun flushState() = Unit
    }
}
