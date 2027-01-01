package ru.betterkb.mobile.settings.home

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.betterkb.mobile.settings.core.DebugGate
import ru.betterkb.mobile.settings.core.EffectBus
import ru.betterkb.mobile.settings.core.EngineStatus
import ru.betterkb.mobile.settings.core.SearchModel
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.testing.RecordingLogger
import ru.betterkb.mobile.settings.testing.RecordingStrings

class HomeTest {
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
    fun reducerUpdatesQueryTestTextAndIme() {
        val entries = listOf(
            SearchModel.Entry("Sound", "Audio", "sound vibration", SettingsScreen.SOUND),
            SearchModel.Entry("Theme", "Look", "theme color", SettingsScreen.APPEARANCE)
        )
        var state = HomeUiState()
        state = HomeReducer.withQuery(state, "color", entries)
        assertEquals("color", state.searchQuery)
        assertEquals(listOf(entries[1]), state.searchResults)
        state = HomeReducer.withQuery(state, "  ", entries)
        assertTrue(state.searchResults.isEmpty())

        state = HomeReducer.withIme(state, detectedEnabled = false, selected = true)
        assertTrue(state.enabled)
        state = HomeReducer.withTestText(state, "hello")
        assertTrue(state.hasText)
        assertFalse(state.collapsed)
        state = HomeReducer.collapsed(state, true)
        assertTrue(state.collapsed)
    }

    @Test
    fun searchCatalogHonorsDebugGateWithFakeStrings() {
        val releaseCatalog = ResourceSearchCatalog(RecordingStrings(), debug = false)
        val debugCatalog = ResourceSearchCatalog(RecordingStrings(), debug = true)
        val releaseEntries = releaseCatalog.entries()
        val debugEntries = debugCatalog.entries()
        assertTrue(releaseEntries.isNotEmpty())
        assertTrue(debugEntries.size > releaseEntries.size)
        assertFalse(DebugGate.searchIncludesDeveloper(false))
        assertTrue(releaseEntries.none { it.screen == SettingsScreen.DEVELOPER })
        assertTrue(debugEntries.any { it.screen == SettingsScreen.DEVELOPER })
        assertTrue(releaseEntries.any {
            it.screen == SettingsScreen.APPEARANCE && it.anchor == "control:theme"
        })
    }

    @Test
    fun stateHolderUsesFakeImeProviderAndSearchCatalog() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val ime = FakeImeProvider()
        val catalog = object : SearchCatalog {
            override fun entries(): List<SearchModel.Entry> = listOf(
                SearchModel.Entry("Sound", "Audio", "sound", SettingsScreen.SOUND)
            )
        }
        val logger = RecordingLogger()
        val holder = HomeStateHolder(
            scope,
            ime,
            catalog,
            MutableStateFlow(EngineStatus.READY),
            logger,
            EffectBus()
        )
        assertFalse(holder.state.value.imeSelected)
        ime.checks = ImeChecks(detectedEnabled = true, selected = true)
        holder.onAction(HomeAction.RefreshIme)
        assertTrue(holder.state.value.imeSelected)
        assertTrue(holder.state.value.enabled)
        holder.onAction(HomeAction.SearchChanged("sound"))
        assertEquals(1, holder.state.value.searchResults.size)
        holder.onAction(HomeAction.TestChanged("typed"))
        assertEquals("typed", holder.state.value.testText)
        assertFalse(holder.state.value.collapsed)
        assertTrue(logger.events.any { it.startsWith("ime.readiness") })
        holder.close()
        scope.cancel()
    }

    private class FakeImeProvider : ImeStatusProvider {
        var checks = ImeChecks(false, false)
        override fun checks(): ImeChecks = checks
        override fun observe(onChange: () -> Unit): AutoCloseable? = null
    }
}
