package ru.betterkb.mobile.settings.language

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.AppEvent
import ru.betterkb.mobile.settings.core.AppEventBus
import ru.betterkb.mobile.settings.core.EffectBus
import ru.betterkb.mobile.settings.core.KeyboardNotifier
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.StringProvider
import ru.betterkb.mobile.settings.core.UiEffect
import java.util.Locale

/** Owns language, layout, phonetic and one-handed settings. */
class LanguageStateHolder(
    private val scope: CoroutineScope,
    private val store: LanguageStore,
    private val gateway: LanguageGateway,
    private val notifier: KeyboardNotifier,
    private val logger: SettingsLogger,
    private val strings: StringProvider,
    private val effects: EffectBus,
    appEvents: AppEventBus
) {
    private val _state = MutableStateFlow(LanguageUiState(
        lang = store.language(),
        oneHandedSide = store.oneHandedSide()
    ))
    val state: StateFlow<LanguageUiState> = _state.asStateFlow()

    init {
        scope.launch {
            appEvents.events.collect { event ->
                if (event == AppEvent.EngineReady || event == AppEvent.ProfileChanged) refresh()
            }
        }
    }

    fun onAction(action: LanguageAction) {
        when (action) {
            is LanguageAction.SelectLanguage -> selectLanguage(action.code)
            is LanguageAction.SetPhonetic -> setPhonetic(action.value)
            is LanguageAction.SetOneHandedSide -> setOneHandedSide(action.value)
        }
    }

    fun refresh() {
        val lang = gateway.language()?.lowercase(Locale.ROOT) ?: store.language()
        _state.value = _state.value.copy(
            lang = lang,
            layoutKey = gateway.layoutKey() ?: _state.value.layoutKey,
            phonetic = gateway.phonetic(),
            oneHandedSide = store.oneHandedSide()
        )
    }

    private fun selectLanguage(code: String) {
        val previous = gateway.language()
        if (!gateway.setLanguage(code)) {
            toast(R.string.variant_final_lang_change_failed, code)
            return
        }
        store.setLanguage(code)
        gateway.flushState()
        logger.event("setting.change", "key=language value=$code")
        notifier.settingsChanged()
        toast(R.string.variant_final_lang_changed, languageTitle(code))
        if (previous != null && previous != code) {
            logger.event("language.change", "from=$previous to=$code")
        }
        refresh()
    }

    private fun setPhonetic(value: Boolean) {
        if (!gateway.setPhonetic(value)) return
        gateway.flushState()
        logger.event("setting.change", "key=phonetic value=$value")
        notifier.settingsChanged()
        refresh()
    }

    private fun setOneHandedSide(value: String) {
        store.setOneHandedSide(value)
        notifier.settingsChanged()
        logger.event("one_handed", "value=${store.oneHandedSide()}")
        _state.value = LanguageReducer.withOneHanded(_state.value, store.oneHandedSide())
    }

    private fun languageTitle(code: String): String = when (code.lowercase(Locale.ROOT)) {
        "ru" -> strings.get(R.string.variant_final_lang_ru)
        "en" -> strings.get(R.string.variant_final_lang_en)
        else -> code.uppercase(Locale.ROOT)
    }

    private fun toast(res: Int, vararg args: Any) {
        effects.emit(UiEffect.Toast(strings.get(res, *args)))
    }
}
