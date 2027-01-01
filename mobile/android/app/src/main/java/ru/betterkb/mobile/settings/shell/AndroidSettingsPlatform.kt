package ru.betterkb.mobile.settings.shell

import android.app.Application
import ru.betterkb.mobile.BuildConfig
import ru.betterkb.mobile.settings.appearance.NightModeProvider
import ru.betterkb.mobile.settings.core.AndroidKeyboardNotifier
import ru.betterkb.mobile.settings.core.AndroidPrefsStore
import ru.betterkb.mobile.settings.core.AndroidStringProvider
import ru.betterkb.mobile.settings.core.AppDispatchers
import ru.betterkb.mobile.settings.core.AppEngineSession
import ru.betterkb.mobile.settings.core.DebugSettingsLogger
import ru.betterkb.mobile.settings.core.DefaultAppDispatchers
import ru.betterkb.mobile.settings.core.EngineSession
import ru.betterkb.mobile.settings.core.KeyboardNotifier
import ru.betterkb.mobile.settings.core.PrefsStore
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.StringProvider
import ru.betterkb.mobile.settings.developer.AndroidLogShareGateway
import ru.betterkb.mobile.settings.developer.AndroidProfileGateway
import ru.betterkb.mobile.settings.developer.LogShareGateway
import ru.betterkb.mobile.settings.developer.ProfileGateway
import ru.betterkb.mobile.settings.home.AndroidImeStatusProvider
import ru.betterkb.mobile.settings.home.ImeStatusProvider
import ru.betterkb.mobile.settings.home.ResourceSearchCatalog
import ru.betterkb.mobile.settings.home.SearchCatalog
import ru.betterkb.mobile.settings.info.AssetLicenseAssetSource
import ru.betterkb.mobile.settings.info.EngineInfoFactsSource
import ru.betterkb.mobile.settings.info.InfoFactsSource
import ru.betterkb.mobile.settings.info.LicenseAssetSource
import ru.betterkb.mobile.settings.sound.AndroidAudioFeedbackPlayer
import ru.betterkb.mobile.settings.sound.AudioFeedbackPlayer
import ru.betterkb.mobile.theme.ThemeResolver
import java.util.Locale

/** Android adapter bundle; contains no feature state or side effects beyond construction. */
class AndroidSettingsPlatform(
    private val app: Application,
    override val debug: Boolean = BuildConfig.DEBUG
) : SettingsPlatform {
    override val dispatchers: AppDispatchers = DefaultAppDispatchers()
    override val logger: SettingsLogger = DebugSettingsLogger(debug)
    override val strings: StringProvider = AndroidStringProvider(app)
    override val prefs: PrefsStore = AndroidPrefsStore.open(app, logger)
    override val engineSession: EngineSession = AppEngineSession(app)
    override val notifier: KeyboardNotifier = AndroidKeyboardNotifier()
    override val imeProvider: ImeStatusProvider = AndroidImeStatusProvider(app, logger)
    override val audioPlayer: AudioFeedbackPlayer = AndroidAudioFeedbackPlayer(app, logger)
    override val profileGateway: ProfileGateway =
        AndroidProfileGateway(app, engineSession, logger)
    override val logShareGateway: LogShareGateway =
        AndroidLogShareGateway(app, engineSession, logger)
    override val licenseSource: LicenseAssetSource = AssetLicenseAssetSource(app, logger)
    override val infoFacts: InfoFactsSource = EngineInfoFactsSource(
        BuildConfig.VERSION_NAME,
        { engineSession.engine()?.lang()?.lowercase(Locale.ROOT) ?: "ru" },
        { engineSession.engine()?.themes()?.size ?: 0 }
    )
    override val searchCatalog: SearchCatalog = ResourceSearchCatalog(strings, debug)
    override val nightMode: NightModeProvider = NightModeProvider {
        ThemeResolver.isNightMode(app.resources.configuration.uiMode)
    }
}
