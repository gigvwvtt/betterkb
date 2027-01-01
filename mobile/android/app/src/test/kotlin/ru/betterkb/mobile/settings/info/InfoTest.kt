package ru.betterkb.mobile.settings.info

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.betterkb.mobile.settings.core.AppEventBus
import ru.betterkb.mobile.settings.core.SettingsResult
import ru.betterkb.mobile.settings.testing.RecordingLogger

class InfoTest {
    @Test
    fun licenseMappingsCoverCatalogAssets() {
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

    @Test
    fun reducerTracksHelpAndLicenseState() {
        var state = InfoUiState()
        state = InfoReducer.toggleHelp(state, 2)
        assertTrue(2 in state.expandedHelp)
        state = InfoReducer.toggleHelp(state, 2)
        assertFalse(2 in state.expandedHelp)
        state = InfoReducer.withAbout(state, "1.2.3", "en", 15)
        assertEquals("1.2.3", state.versionName)
        assertEquals("en", state.engineLang)
        assertEquals(15, state.themeCount)
        state = InfoReducer.withLicense(state, "a.txt", "title", "body", missing = false)
        assertEquals("body", state.licenseText)
        assertFalse(state.licenseMissing)
    }

    @Test
    fun engineInfoFactsInvokesProvidersWithoutRecursion() {
        val facts = EngineInfoFactsSource(
            version = "1.2.3",
            langProvider = { "en" },
            themeCountProvider = { 15 }
        )
        assertEquals("1.2.3", facts.versionName())
        assertEquals("en", facts.engineLang())
        assertEquals(15, facts.themeCount())
    }

    @Test
    fun stateHolderLoadsLicenseWithFakeSources() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val assets = object : LicenseAssetSource {
            override fun read(asset: String): SettingsResult<String> =
                if (asset == "ok.txt") SettingsResult.Ok("license body")
                else SettingsResult.Err("read_failed")
        }
        val facts = object : InfoFactsSource {
            override fun versionName(): String = "9.9"
            override fun engineLang(): String = "ru"
            override fun themeCount(): Int = 12
        }
        val holder = InfoStateHolder(scope, assets, facts, RecordingLogger(), AppEventBus())
        assertEquals("9.9", holder.state.value.versionName)
        assertEquals(12, holder.state.value.themeCount)
        holder.onAction(InfoAction.ToggleHelp(1))
        assertTrue(1 in holder.state.value.expandedHelp)
        holder.onAction(InfoAction.LoadLicense("ok.txt", "titleKey"))
        assertEquals("license body", holder.state.value.licenseText)
        assertFalse(holder.state.value.licenseMissing)
        holder.onAction(InfoAction.LoadLicense("bad.txt", "titleKey"))
        assertTrue(holder.state.value.licenseMissing)
        assertEquals("bad.txt", holder.state.value.licenseAsset)
        scope.cancel()
    }
}
