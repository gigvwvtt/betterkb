package ru.betterkb.mobile.settings.shell

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import ru.betterkb.mobile.BuildConfig
import ru.betterkb.mobile.settings.appearance.AppearanceStateHolder
import ru.betterkb.mobile.settings.appearance.AppearanceStore
import ru.betterkb.mobile.settings.appearance.EngineThemeGateway
import ru.betterkb.mobile.settings.appearance.PrefsAppearanceStore
import ru.betterkb.mobile.settings.appearance.ThemeSelectionUseCase
import ru.betterkb.mobile.settings.core.AndroidKeyboardNotifier
import ru.betterkb.mobile.settings.core.AndroidPrefsStore
import ru.betterkb.mobile.settings.core.AndroidStringProvider
import ru.betterkb.mobile.settings.core.AppDispatchers
import ru.betterkb.mobile.settings.core.AppEngineSession
import ru.betterkb.mobile.settings.core.AppEventBus
import ru.betterkb.mobile.settings.core.DebugSettingsLogger
import ru.betterkb.mobile.settings.core.DefaultAppDispatchers
import ru.betterkb.mobile.settings.core.EffectBus
import ru.betterkb.mobile.settings.core.EngineCoordinator
import ru.betterkb.mobile.settings.core.NavigationStateHolder
import ru.betterkb.mobile.settings.core.PrefsStore
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.StringProvider
import ru.betterkb.mobile.settings.developer.AndroidLogShareGateway
import ru.betterkb.mobile.settings.developer.AndroidProfileGateway
import ru.betterkb.mobile.settings.developer.DeveloperStateHolder
import ru.betterkb.mobile.settings.dictionary.DictionaryStateHolder
import ru.betterkb.mobile.settings.dictionary.EngineDictionaryGateway
import ru.betterkb.mobile.settings.home.AndroidImeStatusProvider
import ru.betterkb.mobile.settings.home.HomeStateHolder
import ru.betterkb.mobile.settings.home.HomeSummaryProvider
import ru.betterkb.mobile.settings.home.ResourceSearchCatalog
import ru.betterkb.mobile.settings.info.AssetLicenseAssetSource
import ru.betterkb.mobile.settings.info.EngineInfoFactsSource
import ru.betterkb.mobile.settings.info.InfoStateHolder
import ru.betterkb.mobile.settings.language.EngineLanguageGateway
import ru.betterkb.mobile.settings.language.LanguageStateHolder
import ru.betterkb.mobile.settings.language.PrefsLanguageStore
import ru.betterkb.mobile.settings.quick.EngineQuickPreviewGateway
import ru.betterkb.mobile.settings.quick.PrefsQuickActionsStore
import ru.betterkb.mobile.settings.quick.QuickActionsPersistence
import ru.betterkb.mobile.settings.quick.QuickStateHolder
import ru.betterkb.mobile.settings.sound.AndroidAudioFeedbackPlayer
import ru.betterkb.mobile.settings.sound.EngineSoundFlagGateway
import ru.betterkb.mobile.settings.sound.PrefsSoundSettingsStore
import ru.betterkb.mobile.settings.sound.SoundStateHolder
import ru.betterkb.mobile.settings.tuning.EngineTuningGateway
import ru.betterkb.mobile.settings.tuning.TuningStateHolder
import java.util.Locale

/** Composition root: wires focused stores/gateways into feature state holders. */
class SettingsContainer(
    private val app: Application,
    val debug: Boolean = BuildConfig.DEBUG
) {
    val dispatchers: AppDispatchers = DefaultAppDispatchers()
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.main)
    val logger: SettingsLogger = DebugSettingsLogger(debug)
    val effects = EffectBus()
    val strings: StringProvider = AndroidStringProvider(app)
    private val appEvents = AppEventBus()
    private val prefs: PrefsStore = AndroidPrefsStore.open(app)
    private val session = AppEngineSession(app)
    private val notifier = AndroidKeyboardNotifier()
    val engineCoordinator = EngineCoordinator(session, appEvents, logger)
    val navigation = NavigationStateHolder(debug, logger, effects)

    private val appearanceStore: AppearanceStore = PrefsAppearanceStore(prefs)
    private val appearanceGateway = EngineThemeGateway(session, app)
    private val appearanceSelection = ThemeSelectionUseCase(
        appearanceStore, appearanceGateway, logger)
    val appearance = AppearanceStateHolder(
        scope, appearanceStore, appearanceGateway, appearanceSelection,
        notifier, logger, strings, effects, appEvents
    )

    val tuning = TuningStateHolder(
        scope, EngineTuningGateway(session), notifier, logger, strings, effects, appEvents)

    private val soundPlayer = AndroidAudioFeedbackPlayer(app, logger)
    val sound = SoundStateHolder(
        scope,
        PrefsSoundSettingsStore(prefs),
        EngineSoundFlagGateway(session),
        soundPlayer,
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
        AndroidProfileGateway(app, session),
        AndroidLogShareGateway(app, session, logger),
        engineCoordinator,
        notifier,
        dispatchers,
        debug,
        logger,
        strings,
        effects,
        appEvents
    )

    private val infoFacts = EngineInfoFactsSource(
        BuildConfig.VERSION_NAME,
        { session.engine()?.lang()?.lowercase(Locale.ROOT) ?: "ru" },
        { session.engine()?.themes()?.size ?: 0 }
    )
    val info = InfoStateHolder(
        scope, AssetLicenseAssetSource(app, logger), infoFacts, logger, appEvents)

    private val imeProvider = AndroidImeStatusProvider(app, logger)
    val home = HomeStateHolder(
        scope,
        imeProvider,
        ResourceSearchCatalog(strings, debug),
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
}
