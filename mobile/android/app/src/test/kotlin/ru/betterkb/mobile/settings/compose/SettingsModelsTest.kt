package ru.betterkb.mobile.settings.compose

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.betterkb.mobile.settings.LicenseCatalog
import ru.betterkb.mobile.settings.TuningSettings
import ru.betterkb.mobile.theme.ThemeRoles

class SettingsModelsTest {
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
    fun quickActionsModelKeepsOrderAndHandlesDragTransitions() {
        val saved = listOf("themes", "clipboard", "nope", "themes")
        val active = QuickActionsModel.active(saved)
        assertEquals(listOf("themes", "clipboard"), active)
        assertEquals(listOf("editor", "launcher", "settings"),
            QuickActionsModel.hidden(active))
        assertEquals(listOf("themes"), QuickActionsModel.hide(active, "clipboard"))
        val hidden = QuickActionsModel.hide(listOf("clipboard", "editor"), "clipboard")
        assertEquals(listOf("editor"), hidden)
        assertEquals(listOf("editor", "clipboard"),
            QuickActionsModel.restore(hidden, "clipboard"))
        assertEquals(listOf("editor", "clipboard"),
            QuickActionsModel.restore(listOf("editor", "clipboard"), "clipboard"))
        assertEquals(listOf("b", "a", "c"),
            QuickActionsModel.move(listOf("a", "b", "c"), 1, 0))
        assertEquals(listOf("a", "b", "c"),
            QuickActionsModel.move(listOf("a", "b", "c"), 0, 99))
        assertEquals(1, QuickActionsModel.destinationForGap(0, 2, 5))
        assertEquals(4, QuickActionsModel.destinationForGap(0, 5, 5))
        assertEquals(0, QuickActionsModel.destinationForGap(3, 0, 5))
        assertEquals(4, QuickActionsModel.destinationForGap(4, 99, 5))
        assertEquals(0, QuickActionsModel.destinationForGap(0, 0, 0))

        val hiddenOnDrop = QuickActionsModel.resolveDrop(
            active, "clipboard", 1, 0, overDrop = true)
        assertTrue(hiddenOnDrop.hid)
        assertEquals(listOf("themes"), hiddenOnDrop.active)
        val moved = QuickActionsModel.resolveDrop(active, "clipboard", 1, 0, overDrop = false)
        assertTrue(moved.moved)
        assertEquals(listOf("clipboard", "themes"), moved.active)
        val noop = QuickActionsModel.resolveDrop(active, "themes", 0, 0, overDrop = false)
        assertFalse(noop.moved)
        assertFalse(noop.hid)
    }

    @Test
    fun navigationStackRespectsDebugGate() {
        val home = listOf(SettingsScreen.HOME)
        assertEquals(listOf(SettingsScreen.HOME, SettingsScreen.TEXT),
            SettingsNavigation.push(home, SettingsScreen.TEXT, debug = false))
        assertEquals(home, SettingsNavigation.push(home, SettingsScreen.DEVELOPER, debug = false))
        assertEquals(listOf(SettingsScreen.HOME, SettingsScreen.DEVELOPER),
            SettingsNavigation.push(home, SettingsScreen.DEVELOPER, debug = true))
        val pushedTwice = SettingsNavigation.push(home, SettingsScreen.SOUND, debug = false)
        assertEquals(pushedTwice, SettingsNavigation.push(
            pushedTwice, SettingsScreen.SOUND, debug = false))
        assertEquals(home, SettingsNavigation.pop(pushedTwice))
        assertEquals(home, SettingsNavigation.pop(home))
        assertEquals(listOf(SettingsScreen.HOME, SettingsScreen.LICENSE_TEXT),
            SettingsNavigation.openLicense(home, "licenses/public/Apache-2.0.txt"))
        assertEquals(home, SettingsNavigation.openLicense(home, ""))
    }

    @Test
    fun dictionaryModelClassifiesFiltersAndSwipes() {
        val user = listOf("привет", "Девочка")
        val blocked = listOf("какао")
        val learned = listOf("ёлка")
        assertEquals(DictionaryModel.AddResult.EMPTY,
            DictionaryModel.classify("   ", user, blocked, learned))
        assertEquals(DictionaryModel.AddResult.EXISTS_USER,
            DictionaryModel.classify("  ПРИВЕТ ", user, blocked, learned))
        assertEquals(DictionaryModel.AddResult.EXISTS_BLOCKED,
            DictionaryModel.classify("Какао", user, blocked, learned))
        assertEquals(DictionaryModel.AddResult.EXISTS_LEARNED,
            DictionaryModel.classify("ЁЛКА", user, blocked, learned))
        assertEquals(DictionaryModel.AddResult.NEW_WORD,
            DictionaryModel.classify("новое", user, blocked, learned))
        assertEquals(1, DictionaryModel.tabForResult(DictionaryModel.AddResult.EXISTS_BLOCKED))
        assertEquals(2, DictionaryModel.tabForResult(DictionaryModel.AddResult.EXISTS_LEARNED))

        val source = listOf("Привет", "девочка", "поле")
        val lower = ArrayList<String>()
        DictionaryModel.fillLower(source, lower)
        val out = ArrayList<String>()
        DictionaryModel.filterInto(source, lower, "ПР", out)
        assertEquals(listOf("Привет"), out)
        DictionaryModel.filterInto(source, lower, "", out)
        assertEquals(source, out)
        DictionaryModel.filterInto(source, lower, "нет", out)
        assertTrue(out.isEmpty())
        assertTrue(DictionaryModel.filter(null, "x").isEmpty())
        assertFalse(DictionaryModel.containsIgnoreCase(null, "x"))
        assertFalse(DictionaryModel.containsIgnoreCase(source, "  "))

        assertEquals(1, DictionaryModel.swipeTarget(0, -200f, 100f))
        assertEquals(0, DictionaryModel.swipeTarget(1, 200f, 100f))
        assertNull(DictionaryModel.swipeTarget(0, 200f, 100f))
        assertNull(DictionaryModel.swipeTarget(2, -200f, 100f))
        assertNull(DictionaryModel.swipeTarget(1, 30f, 100f))
    }

    @Test
    fun readinessRequiresRealChecksAndEngineHealth() {
        val partial = ReadinessModel.evaluate(false, false, true, false)
        assertFalse(partial.allStepsDone)
        assertFalse(ReadinessModel.shouldCollapseChecklist(partial))
        assertEquals(ReadinessModel.Warning.KEYBOARD_DISABLED, ReadinessModel.warning(partial))
        assertEquals(1, partial.completedSteps)

        val done = ReadinessModel.evaluate(true, true, true, false)
        assertTrue(ReadinessModel.shouldCollapseChecklist(done))
        assertEquals(ReadinessModel.Warning.NONE, ReadinessModel.warning(done))

        val failed = ReadinessModel.evaluate(true, true, true, true)
        assertFalse(ReadinessModel.shouldCollapseChecklist(failed))
        assertEquals(ReadinessModel.Warning.ENGINE_FAILED, ReadinessModel.warning(failed))
        assertEquals(ReadinessModel.Warning.ENGINE_FAILED, ReadinessModel.warning(null))

        assertTrue(ReadinessModel.effectiveEnabled(false, true))
        assertFalse(ReadinessModel.effectiveEnabled(false, false))
        val pkg = "ru.betterkb.mobile"
        val service = "ru.betterkb.mobile.BetterKbService"
        assertTrue(ReadinessModel.matchesIme(pkg, service, "ru.betterkb.mobile/.BetterKbService"))
        assertTrue(ReadinessModel.matchesIme(pkg, service,
            "ru.betterkb.mobile/ru.betterkb.mobile.BetterKbService"))
        assertFalse(ReadinessModel.matchesIme(pkg, service, "bad"))
        assertFalse(ReadinessModel.matchesIme(pkg, service, null))
    }

    @Test
    fun searchMatchesAndHighlights() {
        assertTrue(SearchModel.matches("Звук и вибрация", "  ЗВУК "))
        assertFalse(SearchModel.matches("Звук и вибрация", "тема"))
        assertFalse(SearchModel.matches(null, "звук"))
        assertFalse(SearchModel.matches("Звук", "  "))
        assertArrayEquals(intArrayOf(7, 11), SearchModel.range("Звук и Вибрация", "вибр"))
        assertNull(SearchModel.range("Привет", ""))
        val entries = listOf(
            SearchModel.Entry("Theme", "Appearance", "theme color", SettingsScreen.APPEARANCE),
            SearchModel.Entry("Sound", "Audio", "sound vibration", SettingsScreen.SOUND)
        )
        assertEquals(listOf(entries[0]), SearchModel.filter(entries, "COLOR"))
        assertTrue(SearchModel.filter(entries, " ").isEmpty())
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
    fun tuningModelSnapsAndFormats() {
        assertEquals(0.457, TuningModel.snapToStep(0.4567, 0.20, 0.70, 0.001), 1e-9)
        assertEquals(0.20, TuningModel.snapToStep(0.10, 0.20, 0.70, 0.001), 1e-9)
        assertEquals(0.70, TuningModel.snapToStep(0.99, 0.20, 0.70, 0.001), 1e-9)
        assertFalse(TuningModel.differs(0.4201, 0.42, 0.001))
        assertTrue(TuningModel.differs(0.421, 0.42, 0.001))
        assertEquals(50, TuningModel.seekMax(0.0, 5.0, 0.1))
        assertEquals(20, TuningModel.progressFor(2.0, 0.0, 5.0, 0.1))
        assertEquals(2.0, TuningModel.valueForProgress(20, 0.0, 5.0, 0.1), 1e-9)
        assertEquals("4", TuningModel.formatNumber(4.0, true))
        assertEquals("0.500", TuningModel.formatNumber(0.5, false))
        assertEquals("5", TuningModel.formatLogValue(5.0))
    }

    @Test
    fun debugGateHidesDeveloperAndShare() {
        assertFalse(DebugGate.developerAvailable(false))
        assertTrue(DebugGate.developerAvailable(true))
        assertFalse(DebugGate.canOpen(SettingsScreen.DEVELOPER, false))
        assertTrue(DebugGate.canOpen(SettingsScreen.DEVELOPER, true))
        assertTrue(DebugGate.canOpen(SettingsScreen.HOME, false))
        assertFalse(DebugGate.shareAvailable(false))
        assertFalse(DebugGate.searchIncludesDeveloper(false))
        assertEquals(SettingsScreen.SOUND, SettingsScreen.fromKey("sound"))
        assertNull(SettingsScreen.fromKey("nope"))
        assertTrue(SettingsScreen.DEVELOPER.requiresDebug)
    }

    @Test
    fun tuningContentCoversCatalogAndLicenseAssetsHaveLocalizedKeys() {
        assertEquals(TuningSettings.KEYS.toSet(), SettingsContent.tuningToggleKeys)
        assertFalse(SettingsContent.tuningToggleKeys.contains("incognito"))
        assertFalse(SettingsContent.tuningToggleKeys.contains("clipboard_suggestions"))
        for (section in LicenseCatalog.sections()) {
            assertTrue(LicenseContent.sectionKey(section.id).isNotEmpty())
            for (doc in section.documents) {
                assertTrue("missing title key " + doc.assetPath,
                    LicenseContent.titleKeys.containsKey(doc.assetPath))
                assertTrue("missing detail key " + doc.assetPath,
                    LicenseContent.detailKeys.containsKey(doc.assetPath))
            }
        }
    }
}
