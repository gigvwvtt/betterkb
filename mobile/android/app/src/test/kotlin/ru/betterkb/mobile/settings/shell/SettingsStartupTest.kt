package ru.betterkb.mobile.settings.shell

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import ru.betterkb.mobile.settings.appearance.NightModeProvider
import ru.betterkb.mobile.settings.core.AppDispatchers
import ru.betterkb.mobile.settings.core.EngineSession
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.core.StringProvider
import ru.betterkb.mobile.settings.developer.LogShareGateway
import ru.betterkb.mobile.settings.developer.ProfileGateway
import ru.betterkb.mobile.settings.developer.ProfileResolution
import ru.betterkb.mobile.settings.home.ImeChecks
import ru.betterkb.mobile.settings.home.ImeStatusProvider
import ru.betterkb.mobile.settings.home.SearchCatalog
import ru.betterkb.mobile.settings.info.InfoFactsSource
import ru.betterkb.mobile.settings.info.LicenseAssetSource
import ru.betterkb.mobile.settings.sound.AudioFeedbackPlayer
import ru.betterkb.mobile.settings.sound.SoundFeedbackResult
import ru.betterkb.mobile.settings.core.SettingsResult
import ru.betterkb.mobile.settings.testing.FakeKeyboardNotifier
import ru.betterkb.mobile.settings.testing.InMemoryPrefsStore
import ru.betterkb.mobile.settings.testing.RecordingLogger
import ru.betterkb.mobile.settings.testing.RecordingStrings

class SettingsStartupTest {
    @Test
    fun explicitFactoryBuildsViewModelAndShellStartsWithFakePlatform() {
        val container = SettingsContainer(FakePlatform())
        val factory = SettingsShellViewModelFactory { container }
        val viewModel = factory.create(SettingsShellViewModel::class.java)
        assertSame(container, viewModel.container)
        assertEquals(SettingsScreen.HOME, container.navigation.state.value.currentScreen)

        viewModel.navigate(SettingsScreen.DICTIONARY)
        assertEquals(SettingsScreen.DICTIONARY, container.navigation.state.value.currentScreen)
        viewModel.openLicense("licenses/test.txt", "titleKey")
        assertEquals(SettingsScreen.LICENSE_TEXT, container.navigation.state.value.currentScreen)
        assertEquals("licenses/test.txt", container.info.state.value.licenseAsset)
        assertEquals("license body", container.info.state.value.licenseText)
        viewModel.back()
        assertEquals(SettingsScreen.DICTIONARY, container.navigation.state.value.currentScreen)
        viewModel.back()
        assertEquals(SettingsScreen.HOME, container.navigation.state.value.currentScreen)
        viewModel.back()
        assertEquals(SettingsScreen.HOME, container.navigation.state.value.currentScreen)
        viewModel.retryEngine()
    }

    @Test
    fun factoryRejectsUnknownViewModelClass() {
        val factory = SettingsShellViewModelFactory { SettingsContainer(FakePlatform()) }
        assertThrows(IllegalArgumentException::class.java) {
            factory.create(ViewModel::class.java)
        }
    }

    private class FakePlatform : SettingsPlatform {
        override val debug = true
        override val dispatchers = object : AppDispatchers {
            override val main = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
        }
        override val logger = RecordingLogger()
        override val strings: StringProvider = RecordingStrings()
        override val prefs = InMemoryPrefsStore()
        override val engineSession = object : EngineSession {
            override fun engine() = null
            override fun prewarm() = Unit
            override fun whenReady(onReady: (ru.betterkb.mobile.engine.Engine?) -> Unit) = Unit
        }
        override val notifier = FakeKeyboardNotifier()
        override val imeProvider = object : ImeStatusProvider {
            override fun checks() = ImeChecks(false, false)
            override fun observe(onChange: () -> Unit): AutoCloseable? = null
        }
        override val audioPlayer = object : AudioFeedbackPlayer {
            override fun runTest(
                soundOn: Boolean,
                vibrateOn: Boolean,
                volume: Int,
                hapticTicks: Boolean,
                hapticDuration: Int
            ) = SoundFeedbackResult(allOff = true)
            override fun release() = Unit
        }
        override val profileGateway = object : ProfileGateway {
            override fun activeResolution() = ProfileResolution(
                "public", "public", "default", false, "ok", "")
            override fun persistedRequested() = "public"
            override fun switchProfile(requested: String) =
                SettingsResult.Ok(ProfileResolution(
                    requested, requested, "pref", false, "ok", ""))
            override fun userWordCount() = 0
        }
        override val logShareGateway = object : LogShareGateway {
            override fun isAvailable() = false
            override fun engineAvailable() = false
            override fun prepare(redact: Boolean, encrypt: Boolean, passphrase: CharArray?) =
                SettingsResult.Err("unavailable")
        }
        override val licenseSource = object : LicenseAssetSource {
            override fun read(asset: String) = SettingsResult.Ok("license body")
        }
        override val infoFacts = object : InfoFactsSource {
            override fun versionName() = "test"
            override fun engineLang() = "ru"
            override fun themeCount() = 0
        }
        override val searchCatalog = object : SearchCatalog {
            override fun entries() = emptyList<ru.betterkb.mobile.settings.core.SearchModel.Entry>()
        }
        override val nightMode = NightModeProvider { false }
    }
}
