package ru.betterkb.mobile.settings.shell

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import ru.betterkb.mobile.BuildConfig
import ru.betterkb.mobile.settings.appearance.AppearanceStateHolder
import ru.betterkb.mobile.settings.appearance.EngineThemeGateway
import ru.betterkb.mobile.settings.appearance.PrefsAppearanceStore
import ru.betterkb.mobile.settings.appearance.ThemeSelectionUseCase
import ru.betterkb.mobile.settings.core.AppDispatchers
import ru.betterkb.mobile.settings.core.AppEventBus
import ru.betterkb.mobile.settings.core.EffectBus
import ru.betterkb.mobile.settings.core.EngineCoordinator
import ru.betterkb.mobile.settings.core.KeyboardNotifier
import ru.betterkb.mobile.settings.core.NavigationStateHolder
import ru.betterkb.mobile.settings.core.PrefsStore
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.StringProvider
import ru.betterkb.mobile.settings.developer.DeveloperStateHolder
import ru.betterkb.mobile.settings.dictionary.DictionaryStateHolder
import ru.betterkb.mobile.settings.dictionary.EngineDictionaryGateway
import ru.betterkb.mobile.settings.home.HomeStateHolder
import ru.betterkb.mobile.settings.home.HomeSummaryProvider
import ru.betterkb.mobile.settings.info.InfoStateHolder
import ru.betterkb.mobile.settings.language.EngineLanguageGateway
import ru.betterkb.mobile.settings.language.LanguageStateHolder
import ru.betterkb.mobile.settings.language.PrefsLanguageStore
import ru.betterkb.mobile.settings.quick.EngineQuickPreviewGateway
import ru.betterkb.mobile.settings.quick.PrefsQuickActionsStore
import ru.betterkb.mobile.settings.quick.QuickActionsPersistence
import ru.betterkb.mobile.settings.quick.QuickStateHolder
import ru.betterkb.mobile.settings.sound.EngineSoundFlagGateway
import ru.betterkb.mobile.settings.sound.PrefsSoundSettingsStore
import ru.betterkb.mobile.settings.sound.SoundStateHolder
import ru.betterkb.mobile.settings.tuning.EngineTuningGateway
import ru.betterkb.mobile.settings.tuning.TuningStateHolder

/** Composition root: wires focused stores/gateways into feature state holders. */
class SettingsContainer(platform: SettingsPlatform) {
    val debug: Boolean = platform.debug
    val dispatchers: AppDispatchers = platform.dispatchers
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.main)
    val logger: SettingsLogger = platform.logger
    val effects = EffectBus()
    val strings: StringProvider = platform.strings
    private val appEvents = AppEventBus()
    private val prefs: PrefsStore = platform.prefs
    private val session = platform.engineSession
    private val notifier: KeyboardNotifier = platform.notifier
    val engineCoordinator = EngineCoordinator(session, appEvents, logger)
    val navigation = NavigationStateHolder(debug, logger, effects)

    private val appearanceStore = PrefsAppearanceStore(prefs)
    private val appearanceGateway = EngineThemeGateway(session, platform.nightMode)
    private val appearanceSelection = ThemeSelectionUseCase(
        appearanceStore, appearanceGateway, logger)
    val appearance = AppearanceStateHolder(
        scope, appearanceStore, appearanceGateway, appearanceSelection,
        notifier, logger, strings, effects, appEvents
    )

    val tuning = TuningStateHolder(
        scope, EngineTuningGateway(session), notifier, logger, strings, effects, appEvents)

    val sound = SoundStateHolder(
        scope,
        PrefsSoundSettingsStore(prefs),
        EngineSoundFlagGateway(session),
        platform.audioPlayer,
        notifier,
        logger,
        strings,
        effects,
        appEvents
    )

    val language = LanguageStateHolder(
        scope, PrefsLanguageStore(prefs), EngineLanguageGateway(session),
        notifier, logger, strings, effects, appEvents)

    val dictionary = DictionaryStateHolder(
        scope, EngineDictionaryGateway(session), notifier, logger, strings, effects, appEvents)

    private val quickStore = PrefsQuickActionsStore(prefs)
    val quick = QuickStateHolder(
        QuickActionsPersistence(quickStore),
        EngineQuickPreviewGateway(session),
        notifier,
        logger
    )

    val developer = DeveloperStateHolder(
        scope,
        platform.profileGateway,
        platform.logShareGateway,
        engineCoordinator,
        notifier,
        dispatchers,
        debug,
        logger,
        strings,
        effects,
        appEvents
    )

    val info = InfoStateHolder(
        scope, platform.licenseSource, platform.infoFacts, logger, appEvents)

    val home = HomeStateHolder(
        scope,
        platform.imeProvider,
        platform.searchCatalog,
        engineCoordinator.status,
        logger,
        effects
    )

    private val summaryProvider = HomeSummaryProvider(
        scope, appearance, tuning, sound, language, dictionary, quick, debug)
    val homeSummary = summaryProvider.summary

    init {
        engineCoordinator.start()
    }

    fun release() {
        home.close()
        sound.release()
        scope.cancel()
    }

    companion object {
        fun create(
            application: Application,
            debug: Boolean = BuildConfig.DEBUG
        ): SettingsContainer = SettingsContainer(AndroidSettingsPlatform(application, debug))
    }
}
