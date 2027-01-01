package ru.betterkb.mobile.settings.appearance

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.AppEvent
import ru.betterkb.mobile.settings.core.AppEventBus
import ru.betterkb.mobile.settings.core.EffectBus
import ru.betterkb.mobile.settings.core.KeyboardNotifier
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.StringProvider
import ru.betterkb.mobile.settings.core.UiEffect

/** Owns theme, palette and appearance controls for the Appearance/Preview surfaces. */
class AppearanceStateHolder(
    private val scope: CoroutineScope,
    private val store: AppearanceStore,
    private val gateway: ThemeGateway,
    private val selection: ThemeSelectionUseCase,
    private val notifier: KeyboardNotifier,
    private val logger: SettingsLogger,
    private val strings: StringProvider,
    private val effects: EffectBus,
    appEvents: AppEventBus
) {
    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<AppearanceUiState> = _state.asStateFlow()

    val palette: StateFlow<SettingsPalette> = state
        .map { it.palette }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, _state.value.palette)

    init {
        scope.launch {
            appEvents.events.collect { event ->
                if (event == AppEvent.EngineReady || event == AppEvent.ProfileChanged) refresh()
            }
        }
    }

    private fun initialState(): AppearanceUiState {
        val cached = store.paletteCache() ?: ThemeSpec()
        return AppearanceUiState(
            theme = cached,
            palette = SettingsPalette.from(cached),
            storedTheme = store.storedTheme(),
            previewSeed = "",
            size = store.keyboardSize(),
            textSize = store.keyTextSize(),
            font = store.keyboardFont(),
            transparent = store.transparentKeys(),
            boxed = store.boxedKeys(),
            keyHints = store.keyHints(),
            spaceLabel = store.spaceLabel(),
            iconStyle = store.iconStyle()
        )
    }

    fun onAction(action: AppearanceAction) {
        when (action) {
            is AppearanceAction.SelectTheme -> selectTheme(action.key, action.system)
            is AppearanceAction.PreviewStepTheme -> stepPreviewTheme(action.delta)
            AppearanceAction.Refresh -> refresh()
            is AppearanceAction.SetKeyboardSize -> setKeyboardSize(action.key)
            is AppearanceAction.SetKeyTextSize -> setKeyTextSize(action.key)
            is AppearanceAction.SetKeyboardFont -> setKeyboardFont(action.file)
            is AppearanceAction.SetTransparentKeys -> setTransparentKeys(action.value)
            is AppearanceAction.SetBoxedKeys -> setBoxedKeys(action.value)
            is AppearanceAction.SetKeyHints -> setKeyHints(action.value)
            is AppearanceAction.SetSpaceLabel -> setSpaceLabel(action.value)
            is AppearanceAction.SetIconStyle -> setIconStyle(action.value)
        }
    }

    fun refresh() {
        selection.syncStoredTheme()
        val snapshot = gateway.snapshot() ?: return
        store.cachePalette(snapshot.active)
        val palette = SettingsPalette.from(snapshot.active)
        _state.value = _state.value.copy(
            theme = snapshot.active,
            palette = palette,
            storedTheme = store.storedTheme(),
            themes = snapshot.choices,
            rawThemeCount = snapshot.rawCount,
            previewSeed = snapshot.previewText,
            size = store.keyboardSize(),
            textSize = store.keyTextSize(),
            font = store.keyboardFont(),
            transparent = store.transparentKeys(),
            boxed = store.boxedKeys(),
            keyHints = store.keyHints(),
            spaceLabel = store.spaceLabel(),
            iconStyle = store.iconStyle()
        )
    }

    private fun selectTheme(key: String, system: Boolean) {
        when (val result = selection.select(key, system)) {
            is ru.betterkb.mobile.settings.core.SettingsResult.Ok -> {
                notifier.settingsChanged()
                refresh()
            }
            is ru.betterkb.mobile.settings.core.SettingsResult.Err -> {
                effects.emit(UiEffect.Toast(strings.get(R.string.variant_final_theme_change_failed)))
            }
        }
    }

    private fun stepPreviewTheme(delta: Int) {
        val current = _state.value
        val themes = current.themes
        if (themes.isEmpty()) return
        var index = 0
        for (i in themes.indices) {
            if (ThemeStateModel.matches(current.storedTheme, themes[i].key, themes[i].system)) {
                index = i
                break
            }
        }
        val target = themes[((index + delta) % themes.size + themes.size) % themes.size]
        selectTheme(target.key, target.system)
    }

    private fun setKeyboardSize(key: String) {
        store.setKeyboardSize(key)
        notifier.settingsChanged()
        logger.event("keyboard.size", "value=${store.keyboardSize()}")
        _state.value = _state.value.copy(size = store.keyboardSize())
    }

    private fun setKeyTextSize(key: String) {
        store.setKeyTextSize(key)
        notifier.settingsChanged()
        logger.event("key.text_size", "value=${store.keyTextSize()}")
        _state.value = _state.value.copy(textSize = store.keyTextSize())
    }

    private fun setKeyboardFont(file: String) {
        store.setKeyboardFont(file)
        notifier.settingsChanged()
        logger.event("key.font", "file=${store.keyboardFont()}")
        _state.value = _state.value.copy(font = store.keyboardFont())
    }

    private fun setTransparentKeys(value: Boolean) {
        store.setTransparentKeys(value)
        notifier.settingsChanged()
        logger.event("key.transparent", "on=$value")
        _state.value = _state.value.copy(transparent = value)
    }

    private fun setBoxedKeys(value: Boolean) {
        store.setBoxedKeys(value)
        notifier.settingsChanged()
        logger.event("key.boxed", "on=$value")
        _state.value = _state.value.copy(boxed = value)
    }

    private fun setKeyHints(value: Boolean) {
        store.setKeyHints(value)
        notifier.settingsChanged()
        logger.event("key.hints", "on=$value")
        _state.value = _state.value.copy(keyHints = value)
    }

    private fun setSpaceLabel(value: String) {
        store.setSpaceLabel(value)
        notifier.settingsChanged()
        logger.event("appearance.space_label", "value=${store.spaceLabel()}")
        _state.value = _state.value.copy(spaceLabel = store.spaceLabel())
    }

    private fun setIconStyle(value: String) {
        store.setIconStyle(value)
        notifier.settingsChanged()
        logger.event("key.icon_style", "value=${store.iconStyle()}")
        _state.value = _state.value.copy(iconStyle = store.iconStyle())
    }
}
