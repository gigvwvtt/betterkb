package ru.betterkb.mobile.settings.shell

import ru.betterkb.mobile.settings.appearance.NightModeProvider
import ru.betterkb.mobile.settings.core.AppDispatchers
import ru.betterkb.mobile.settings.core.EngineSession
import ru.betterkb.mobile.settings.core.KeyboardNotifier
import ru.betterkb.mobile.settings.core.PrefsStore
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.StringProvider
import ru.betterkb.mobile.settings.developer.LogShareGateway
import ru.betterkb.mobile.settings.developer.ProfileGateway
import ru.betterkb.mobile.settings.home.ImeStatusProvider
import ru.betterkb.mobile.settings.home.SearchCatalog
import ru.betterkb.mobile.settings.info.InfoFactsSource
import ru.betterkb.mobile.settings.info.LicenseAssetSource
import ru.betterkb.mobile.settings.sound.AudioFeedbackPlayer

/** Platform boundary injected into the settings composition root. */
interface SettingsPlatform {
    val debug: Boolean
    val dispatchers: AppDispatchers
    val logger: SettingsLogger
    val strings: StringProvider
    val prefs: PrefsStore
    val engineSession: EngineSession
    val notifier: KeyboardNotifier
    val imeProvider: ImeStatusProvider
    val audioPlayer: AudioFeedbackPlayer
    val profileGateway: ProfileGateway
    val logShareGateway: LogShareGateway
    val licenseSource: LicenseAssetSource
    val infoFacts: InfoFactsSource
    val searchCatalog: SearchCatalog
    val nightMode: NightModeProvider
}
