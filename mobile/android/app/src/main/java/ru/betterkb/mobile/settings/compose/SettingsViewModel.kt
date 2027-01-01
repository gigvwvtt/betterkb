package ru.betterkb.mobile.settings.compose

import android.app.Application
import android.database.ContentObserver
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.betterkb.mobile.BuildConfig
import ru.betterkb.mobile.R
import ru.betterkb.mobile.engine.DataProfile
import ru.betterkb.mobile.engine.Engine
import ru.betterkb.mobile.logging.DebugLog
import ru.betterkb.mobile.logging.DebugLogSharePolicy
import ru.betterkb.mobile.settings.QuickActionsPrefs
import ru.betterkb.mobile.settings.TunerStatus
import ru.betterkb.mobile.settings.TuningParam
import ru.betterkb.mobile.settings.TuningSettings
import ru.betterkb.mobile.theme.ThemeResolver
import ru.betterkb.mobile.ui.IconStyle
import ru.betterkb.mobile.ui.KeyboardSize
import ru.betterkb.mobile.ui.KeyboardTextSize
import java.util.Locale
import kotlin.math.max

/** Single state holder for the Compose settings surface (UDF/MVVM). */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app: Application = application
    private val repo = SettingsRepository(application)
    private val prefs = repo.prefs

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private val _effects = MutableSharedFlow<SettingsEffect>(extraBufferCapacity = 16)
    val effects: SharedFlow<SettingsEffect> = _effects.asSharedFlow()

    private var imeObserver: ContentObserver? = null
    private var dictFilterJob: Job? = null
    private val dictLower = ArrayList<String>()
    private var dictLowerTab = -1
    private var dictLowerSize = -1
    private var dictLowerDirty = true
    private var cleared = false

    init {
        observeIme()
        bindEngine(initial = true)
    }

    private fun initialState(): SettingsUiState {
        val base = SettingsUiState(
            debug = BuildConfig.DEBUG,
            versionName = BuildConfig.VERSION_NAME
        )
        val resolution = profileFrom(repo.activeResolution())
        val savedRaw = prefs.quickActionsRaw()
        val active = QuickActionsModel.active(QuickActionsPrefs.parse(savedRaw))
        val snapshot = base.copy(
            appearance = appearanceFromPrefs(),
            sound = soundFromPrefs(null, hapticTicks = false),
            language = LanguageUiState(oneHandedSide = prefs.oneHandedSide()),
            tuning = base.tuning.copy(
                flags = emptyMap(),
                openGroups = setOf("lengths", "reliefs")
            ),
            developer = DeveloperUiState(profile = resolution),
            quick = QuickUiState(active = active, hidden = QuickActionsModel.hidden(active)),
            storedTheme = prefs.storedTheme(),
            engineTheme = prefs.paletteCache() ?: ThemeSpec()
        )
        val palette = SettingsPalette.from(snapshot.engineTheme)
        return snapshot.copy(palette = palette)
    }

    private fun observeIme() {
        imeObserver = repo.registerImeObserver {
            onIntent(SettingsIntent.RefreshSystemState)
        }
    }

    private fun appearanceFromPrefs(): AppearanceUiState = AppearanceUiState(
        size = prefs.keyboardSize(),
        textSize = prefs.keyTextSize(),
        font = prefs.keyboardFont(),
        transparent = prefs.transparentKeys(),
        boxed = prefs.boxedKeys(),
        keyHints = prefs.keyHints(),
        spaceLabel = prefs.spaceLabel(),
        iconStyle = prefs.iconStyle()
    )

    private fun soundFromPrefs(current: SoundUiState?, hapticTicks: Boolean): SoundUiState =
        SoundUiState(
            soundEnabled = prefs.soundEnabled(),
            volume = prefs.soundVolumeDisplay(),
            vibrateEnabled = prefs.vibrateEnabled(),
            hapticTicks = hapticTicks,
            hapticDuration = prefs.hapticDuration(),
            testResult = current?.testResult
        )

    private fun profileFrom(res: DataProfile.Resolution?): ProfileUi {
        if (res == null) return ProfileUi()
        return ProfileUi(
            active = res.active ?: DataProfile.PUBLIC,
            requested = res.requested ?: DataProfile.PUBLIC,
            source = res.source ?: "",
            fallback = res.fallback,
            reason = res.reason ?: "",
            detail = res.detail ?: ""
        )
    }

    private fun bindEngine(initial: Boolean) {
        val ready = repo.engine()
        if (ready != null) {
            onEngineReady(ready, initial)
            return
        }
        _state.update { it.copy(engineStatus = EngineStatus.LOADING) }
        repo.whenEngineReady { engine ->
            if (cleared) return@whenEngineReady
            if (engine != null) {
                onEngineReady(engine, initial)
            } else {
                onEngineFailed()
            }
        }
    }

    private fun onEngineReady(engine: Engine, initial: Boolean) {
        syncStoredTheme(engine)
        repo.trace("engine.ready", "initial=$initial")
        val next = snapshotState(engine, _state.value.copy(
            engineStatus = EngineStatus.READY,
            profileSwitching = false
        ))
        _state.value = next
    }

    private fun onEngineFailed() {
        repo.trace("engine.failed", "reason=init")
        _state.update {
            it.copy(
                engineStatus = EngineStatus.FAILED,
                profileSwitching = false,
                stack = listOf(SettingsScreen.HOME),
                confirm = null,
                tuning = it.tuning.copy(paramEditor = null),
                developer = it.developer.copy(lastSwitch = null)
            )
        }
    }

    private fun snapshotState(
        engine: Engine?,
        base: SettingsUiState,
        reloadDictionary: Boolean = true
    ): SettingsUiState {
        val ime = repo.imeChecks()
        val flags = engine?.settings()?.toMap() ?: base.tuning.flags
        val catalog = engine?.tuningCatalog()?.toList() ?: base.tuning.catalog
        val values = engine?.tuningValues()?.toMap() ?: base.tuning.values
        val tuner = engine?.tunerStatus() ?: TunerStatus.defaults()
        val calibration = engine?.tuningPreset() ?: base.tuning.calibrationPreset
        val activeTheme = if (engine != null) repo.themeSpec(engine.theme()) else base.engineTheme
        val stored = prefs.storedTheme()
        val themes = if (engine != null) repo.snapshotThemes(engine) else base.themes
        if (engine != null) prefs.cachePalette(activeTheme)
        val palette = SettingsPalette.from(activeTheme)
        val activeRawThemes = engine?.themes()?.size ?: base.themeCount
        val lang = engine?.lang()?.lowercase(Locale.ROOT) ?: prefs.language()
        var next = base.copy(
            palette = palette,
            engineTheme = activeTheme,
            storedTheme = stored,
            themes = themes,
            engineText = engine?.text() ?: base.engineText,
            engineLang = lang,
            layoutKey = engine?.layoutKey() ?: base.layoutKey,
            phonetic = engine?.phonetic() ?: base.phonetic,
            themeCount = activeRawThemes,
            versionName = BuildConfig.VERSION_NAME,
            home = base.home.copy(
                imeDetectedEnabled = ime.detectedEnabled,
                imeSelected = ime.selected
            ),
            tuning = base.tuning.copy(
                flags = flags,
                incognito = engine?.incognito() ?: false,
                catalog = catalog,
                values = values,
                calibrationPreset = calibration,
                tuner = tuner
            ),
            appearance = appearanceFromPrefs(),
            sound = soundFromPrefs(base.sound, flags["flag_haptic_ticks"] == true),
            language = LanguageUiState(
                lang = lang,
                layoutKey = engine?.layoutKey() ?: base.layoutKey,
                phonetic = engine?.phonetic() ?: false,
                oneHandedSide = prefs.oneHandedSide()
            ),
            developer = base.developer.copy(profile = profileFrom(repo.activeResolution())),
            quick = quickFromPrefs(base.quick)
        )
        if (engine != null && reloadDictionary) {
            next = next.copy(dictionary = buildDictionary(engine, next.dictionary))
        }
        val failed = next.engineStatus == EngineStatus.FAILED
        if (!ReadinessModel.shouldCollapseChecklist(next.home.readiness(failed)) &&
            next.home.collapsed) {
            next = next.copy(home = next.home.copy(collapsed = false))
        }
        return next
    }

    private fun quickFromPrefs(base: QuickUiState): QuickUiState {
        val savedRaw = prefs.quickActionsRaw()
        val active = QuickActionsModel.active(QuickActionsPrefs.parse(savedRaw))
        return base.copy(active = active, hidden = QuickActionsModel.hidden(active))
    }

    private fun syncEngine(engine: Engine) {
        _state.value = snapshotState(engine, _state.value)
    }

    private fun syncStoredTheme(engine: Engine) {
        val stored = prefs.storedTheme()
        if (stored.isEmpty()) {
            val current = engine.theme()?.key ?: ""
            if (current.isNotEmpty()) prefs.setStoredTheme(current, commit = true)
            return
        }
        var resolved = ThemeStateModel.resolveRequested(stored, repo.isNightMode())
        if (resolved.isEmpty()) return
        if (!ThemeResolver.isSystem(stored)) {
            val known = engine.themes()
            var exists = false
            for (theme in known) {
                val key = theme.key ?: ""
                val name = theme.name ?: ""
                if (key.equals(stored, ignoreCase = true) ||
                    name.equals(stored, ignoreCase = true)) {
                    resolved = key
                    exists = true
                    break
                }
            }
            if (known.isNotEmpty() && !exists) {
                val current = engine.theme()?.key ?: ""
                repo.trace("theme.stored_unknown", "stored=$stored fallback=$current")
                if (current.isNotEmpty()) prefs.setStoredTheme(current, commit = true)
                return
            }
            if (exists && resolved != stored) prefs.setStoredTheme(resolved, commit = true)
        }
        val current = engine.theme()?.key ?: ""
        if (resolved.equals(current, ignoreCase = true)) return
        if (!engine.setTheme(resolved)) {
            repo.trace("theme.sync_failed", "stored=$stored resolved=$resolved current=$current")
            return
        }
        val actual = engine.theme()?.key ?: ""
        if (!resolved.equals(actual, ignoreCase = true)) {
            repo.trace("theme.sync_mismatch",
                "stored=$stored resolved=$resolved actual=$actual")
        }
        engine.flushState()
    }

    // ---------------------------------------------------------------------
    // Intents
    // ---------------------------------------------------------------------

    fun onIntent(intent: SettingsIntent) {
        when (intent) {
            SettingsIntent.Back -> onBack()
            is SettingsIntent.Navigate -> navigate(intent.screen, intent.anchor)
            is SettingsIntent.OpenLicense -> {
                repo.trace("license.open", "asset=${intent.asset}")
                _state.update {
                    it.copy(
                        licenseAsset = intent.asset,
                        licenseTitleKey = intent.titleKey,
                        stack = it.stack + SettingsScreen.LICENSE_TEXT
                    )
                }
            }
            SettingsIntent.EngineRetry -> retryEngine()
            SettingsIntent.RefreshSystemState -> refreshSystemState()

            is SettingsIntent.SearchChanged ->
                _state.update { it.copy(home = it.home.copy(searchQuery = intent.query)) }
            is SettingsIntent.HomeTestChanged -> onHomeTestChanged(intent.text)
            SettingsIntent.HomeCollapseTick -> onHomeCollapseTick()
            SettingsIntent.OpenImeSettings -> {
                repo.trace("ime.enable", "")
                _effects.tryEmit(SettingsEffect.OpenImeSettings)
            }
            SettingsIntent.ShowImePicker -> {
                repo.trace("ime.picker", "")
                _effects.tryEmit(SettingsEffect.ShowImePicker)
            }

            is SettingsIntent.ToggleSetting -> toggleSetting(intent.key, intent.value)
            is SettingsIntent.ApplyPreset -> applyPreset(intent.id)
            SettingsIntent.RequestResetTuning ->
                _state.update { it.copy(confirm = ConfirmUi(ConfirmKind.RESET_TUNING)) }
            is SettingsIntent.SetTuningValue -> setTuningValue(intent.key, intent.value)
            is SettingsIntent.OpenParamEditor ->
                _state.update { it.copy(tuning = it.tuning.copy(paramEditor = ParamEditorUi(intent.key))) }
            SettingsIntent.CloseParamEditor ->
                _state.update { it.copy(tuning = it.tuning.copy(paramEditor = null)) }
            is SettingsIntent.TunerEnabled -> setTunerEnabled(intent.enabled)
            SettingsIntent.TunerApply -> applyTuner()
            SettingsIntent.TunerReset -> resetTuner()
            is SettingsIntent.ToggleParamGroup -> toggleParamGroup(intent.subgroup)

            is SettingsIntent.SelectTheme -> selectTheme(intent.key, intent.system)
            is SettingsIntent.PreviewStepTheme -> stepPreviewTheme(intent.delta)
            is SettingsIntent.SetKeyboardSize -> setKeyboardSize(intent.key)
            is SettingsIntent.SetKeyTextSize -> setKeyTextSize(intent.key)
            is SettingsIntent.SetKeyboardFont -> setKeyboardFont(intent.file)
            is SettingsIntent.SetTransparentKeys -> setTransparentKeys(intent.value)
            is SettingsIntent.SetBoxedKeys -> setBoxedKeys(intent.value)
            is SettingsIntent.SetKeyHints -> setKeyHints(intent.value)
            is SettingsIntent.SetSpaceLabel -> setSpaceLabel(intent.value)
            is SettingsIntent.SetIconStyle -> setIconStyle(intent.value)

            is SettingsIntent.SetSoundEnabled -> setSoundEnabled(intent.value)
            is SettingsIntent.SetSoundVolume -> setSoundVolume(intent.value)
            is SettingsIntent.SetVibrateEnabled -> setVibrateEnabled(intent.value)
            is SettingsIntent.SetHapticDuration -> setHapticDuration(intent.ms)
            SettingsIntent.RunSoundTest -> runSoundTest()

            is SettingsIntent.SelectLanguage -> selectLanguage(intent.code)
            is SettingsIntent.SetPhonetic -> setPhonetic(intent.value)
            is SettingsIntent.SetOneHandedSide -> setOneHandedSide(intent.value)

            is SettingsIntent.DictionaryQueryChanged -> dictionaryQueryChanged(intent.query)
            SettingsIntent.DictionarySubmit -> dictionarySubmit()
            is SettingsIntent.DictionarySelectTab -> dictionarySelectTab(intent.index)
            is SettingsIntent.DictionaryBlock -> dictionaryBlock(intent.word)
            is SettingsIntent.DictionaryUnblock -> dictionaryUnblock(intent.word)
            is SettingsIntent.DictionaryForget -> dictionaryForget(intent.word)
            SettingsIntent.RequestForgetAllLearned ->
                _state.update { it.copy(confirm = ConfirmUi(ConfirmKind.FORGET_ALL_LEARNED)) }
            SettingsIntent.OpenDictionaryTransfer -> {
                repo.trace("dictionary.open_full", "")
                _effects.tryEmit(SettingsEffect.OpenDictionaryTransfer)
            }

            is SettingsIntent.QuickHide -> quickHide(intent.action)
            is SettingsIntent.QuickRestore -> quickRestore(intent.action)
            is SettingsIntent.QuickDragStart -> quickDragStart(intent.action)
            is SettingsIntent.QuickDragUpdate -> quickDragUpdate(
                intent.offsetY, intent.targetIndex, intent.overDrop)
            is SettingsIntent.QuickDragEnd -> quickDragEnd(intent.commit)
            is SettingsIntent.QuickPreviewOpen -> quickPreviewOpen(intent.action)
            SettingsIntent.QuickPreviewClose ->
                _state.update { it.copy(quick = it.quick.copy(previewAction = null)) }

            is SettingsIntent.ProfileSelected -> switchProfile(intent.profile)
            SettingsIntent.ShareOpen -> shareOpen()
            SettingsIntent.ShareDismiss -> shareDismiss()
            is SettingsIntent.ShareRedactChanged -> shareToggle(intent.value, changeRedact = true)
            is SettingsIntent.ShareEncryptChanged -> shareToggle(intent.value, changeRedact = false)
            SettingsIntent.ShareWarningConfirm -> shareWarningConfirm()
            SettingsIntent.ShareWarningCancel -> shareWarningCancel()
            is SettingsIntent.ShareSend -> shareSend(intent.password)

            SettingsIntent.ConfirmAccept -> confirmAccept()
            SettingsIntent.ConfirmDismiss -> _state.update { it.copy(confirm = null) }
        }
    }

    private fun onBack() {
        if (_state.value.profileSwitching) return
        val stack = _state.value.stack
        if (stack.size <= 1) {
            _effects.tryEmit(SettingsEffect.Finish)
            return
        }
        val popped = stack.dropLast(1)
        _state.update {
            it.copy(
                stack = popped,
                confirm = null,
                tuning = it.tuning.copy(paramEditor = null),
                quick = it.quick.copy(drag = null)
            )
        }
        repo.trace("nav.back", "screen=${popped.last().key}")
    }

    private fun navigate(screen: SettingsScreen, anchor: String?) {
        if (!DebugGate.canOpen(screen, _state.value.debug)) return
        _state.update { state ->
            val stack = if (state.currentScreen == screen) state.stack
            else state.stack + screen
            var next = state.copy(
                stack = stack,
                engineText = repo.engine()?.text() ?: state.engineText
            )
            if (screen == SettingsScreen.DEVELOPER) {
                next = next.copy(developer = next.developer.copy(
                    profile = profileFrom(repo.activeResolution())))
            }
            if (screen == SettingsScreen.DICTIONARY) {
                val engine = repo.engine()
                if (engine != null) {
                    next = next.copy(dictionary = buildDictionary(engine, next.dictionary))
                }
            }
            next
        }
        val fields = if (anchor != null) "screen=${screen.key} anchor=$anchor"
        else "screen=${screen.key}"
        repo.trace(if (anchor != null) "search.open" else "nav", fields)
    }

    private fun retryEngine() {
        val ready = repo.engine()
        if (ready != null) {
            onEngineReady(ready, false)
            return
        }
        repo.trace("engine.retry", "")
        _state.update { it.copy(engineStatus = EngineStatus.LOADING) }
        repo.whenEngineReady { engine ->
            if (cleared) return@whenEngineReady
            if (engine != null) onEngineReady(engine, false) else onEngineFailed()
        }
    }

    private fun refreshSystemState() {
        if (cleared || _state.value.engineStatus == EngineStatus.LOADING) return
        val ime = repo.imeChecks()
        var changed = false
        _state.update { state ->
            val enabled = ReadinessModel.effectiveEnabled(ime.detectedEnabled, ime.selected)
            changed = state.home.enabled != enabled || state.home.imeSelected != ime.selected
            var next = state.copy(home = state.home.copy(
                imeDetectedEnabled = ime.detectedEnabled,
                imeSelected = ime.selected
            ))
            val failed = next.engineStatus == EngineStatus.FAILED
            if (!ReadinessModel.shouldCollapseChecklist(next.home.readiness(failed)) &&
                next.home.collapsed) {
                next = next.copy(home = next.home.copy(collapsed = false))
            }
            next
        }
        if (changed) {
            repo.trace("ime.readiness",
                "enabled=${ReadinessModel.effectiveEnabled(ime.detectedEnabled, ime.selected)}" +
                    " selected=${ime.selected}")
        }
        val engine = repo.engine()
        if (engine != null && _state.value.currentScreen == SettingsScreen.DICTIONARY) {
            val counts = dictionaryCounts(engine)
            if (counts != _state.value.dictionary.counts) {
                _state.update { it.copy(dictionary = buildDictionary(engine, it.dictionary)) }
            }
        }
        if (engine != null && _state.value.currentScreen == SettingsScreen.DEVELOPER) {
            _state.update { it.copy(developer = it.developer.copy(
                profile = profileFrom(repo.activeResolution()))) }
        }
    }

    private fun onHomeTestChanged(text: String) {
        _state.update { state ->
            val hasText = text.isNotBlank()
            state.copy(home = state.home.copy(
                testText = text,
                collapsed = false,
                pleaseCollapse = hasText
            ))
        }
        if (text.isBlank()) {
            _state.update { it.copy(home = it.home.copy(collapsed = false)) }
        }
    }

    private fun onHomeCollapseTick() {
        val current = _state.value
        val failed = current.engineStatus == EngineStatus.FAILED
        if (!ReadinessModel.shouldCollapseChecklist(current.home.readiness(failed))) return
        if (current.home.collapsed) return
        _state.update { it.copy(home = it.home.copy(collapsed = true)) }
        repo.trace("home.checklist.collapse", "delay_ms=1300")
    }

    // ---------------------------------------------------------------------
    // Tuning
    // ---------------------------------------------------------------------

    private fun toggleSetting(key: String, value: Boolean) {
        val engine = repo.engine() ?: return
        val ok = if (key == "incognito") engine.setIncognito(value) else engine.setSetting(key, value)
        if (!ok) {
            repo.trace("toggle.failed", "key=$key")
            toast(R.string.variant_final_toggle_failed, app.getString(SettingsLabels.toggleTitleRes(key)))
            return
        }
        engine.flushState()
        repo.trace("setting.change", "key=$key value=$value")
        repo.notifyService()
        if (key == "incognito") {
            toast(if (value) R.string.variant_final_incognito_on else R.string.variant_final_incognito_off)
        }
        syncEngine(engine)
    }

    private fun applyPreset(id: String) {
        val engine = repo.engine() ?: return
        val result = engine.applyTuningPreset(id)
        engine.flushState()
        logTuningApply(id, result)
        repo.notifyService()
        when {
            result.unknown -> toast(R.string.variant_final_preset_unknown, id)
            result.failed.isNotEmpty() -> toast(R.string.variant_final_preset_apply_failed,
                result.failed.joinToString(", "))
            else -> toast(R.string.variant_final_preset_applied, app.getString(SettingsLabels.presetNameRes(id)))
        }
        syncEngine(engine)
    }

    private fun logTuningApply(presetId: String?, result: TuningSettings.ApplyResult) {
        val fields = "ok=${result.ok()} unknown=${result.unknown}" +
            " applied=${result.applied.size} failed=${result.failed.size}" +
            if (presetId != null) " id=$presetId" else ""
        repo.trace(if (presetId != null) "tuning.preset" else "tuning.reset", fields)
    }

    private fun setTuningValue(key: String, value: Double) {
        val engine = repo.engine() ?: return
        if (!engine.setTuningValue(key, value)) {
            repo.trace("tuning.set.failed", "key=$key value=${TuningModel.formatLogValue(value)}")
            toast(R.string.variant_final_param_sheet_failed, key)
            return
        }
        engine.flushState()
        repo.trace("tuning.set", "key=$key value=${TuningModel.formatLogValue(value)}")
        repo.notifyService()
        syncEngine(engine)
    }

    private fun toggleParamGroup(subgroup: String) {
        _state.update { state ->
            val open = state.tuning.openGroups
            val nowOpen = subgroup !in open
            val next = if (nowOpen) open + subgroup else open - subgroup
            state.copy(tuning = state.tuning.copy(openGroups = next))
        }
        repo.trace("precision.group",
            "group=$subgroup open=${subgroup in _state.value.tuning.openGroups}")
    }

    private fun setTunerEnabled(enabled: Boolean) {
        val engine = repo.engine() ?: return
        if (!engine.setTunerEnabled(enabled)) return
        engine.flushState()
        repo.trace("tuner.enable", "on=$enabled")
        repo.notifyService()
        syncEngine(engine)
    }

    private fun applyTuner() {
        val engine = repo.engine() ?: return
        val status = engine.tunerStatus() ?: TunerStatus.defaults()
        if (!status.enabled) {
            toast(R.string.variant_final_tuner_apply_disabled)
            return
        }
        val have = max(status.windowSignals, status.sampleSize())
        if (have < 24) {
            toast(R.string.variant_final_tuner_apply_need, have)
            return
        }
        val ok = engine.applyTuner()
        engine.flushState()
        repo.trace("tuner.apply", "ok=$ok")
        val after = engine.tunerStatus()
        val delta = after?.lastDeltaMilli ?: 0L
        if (ok && delta != 0L) {
            toast(R.string.variant_final_tuner_applied,
                String.format(Locale.ROOT, "%+.3f", delta / 1000.0))
        } else {
            toast(R.string.variant_final_tuner_no_change)
        }
        repo.notifyService()
        syncEngine(engine)
    }

    private fun resetTuner() {
        val engine = repo.engine() ?: return
        val ok = engine.resetTuner()
        engine.flushState()
        repo.trace("tuner.reset", "ok=$ok")
        toast(R.string.variant_final_tuner_reset_done)
        repo.notifyService()
        syncEngine(engine)
    }

    // ---------------------------------------------------------------------
    // Appearance
    // ---------------------------------------------------------------------

    private fun selectTheme(themeKey: String, system: Boolean) {
        val engine = repo.engine() ?: return
        val requestedStored = if (system) ThemeResolver.SYSTEM_KEY else themeKey
        var resolved = ThemeStateModel.resolveRequested(requestedStored, repo.isNightMode())
        if (resolved.isEmpty()) return
        var ok = engine.setTheme(resolved)
        if (!ok) {
            for (theme in engine.themes()) {
                val key = theme.key ?: ""
                val name = theme.name ?: ""
                if (key.equals(resolved, ignoreCase = true) ||
                    name.equals(resolved, ignoreCase = true)) {
                    resolved = key
                    ok = engine.setTheme(resolved)
                    break
                }
            }
        }
        if (!ok) {
            repo.trace("theme.change_failed", "requested=$requestedStored resolved=$resolved")
            toast(R.string.variant_final_theme_change_failed)
            return
        }
        val actual = engine.theme()?.key ?: ""
        if (actual.isEmpty() || !actual.equals(resolved, ignoreCase = true)) {
            repo.trace("theme.verify_failed",
                "requested=$requestedStored resolved=$resolved actual=$actual")
            toast(R.string.variant_final_theme_change_failed)
            return
        }
        val stored = ThemeStateModel.storedAfterSelection(requestedStored, actual)
        prefs.setStoredTheme(stored, commit = true)
        engine.flushState()
        repo.trace("theme.change", "stored=$stored resolved=$actual")
        repo.notifyService()
        syncEngine(engine)
    }

    private fun stepPreviewTheme(delta: Int) {
        val current = _state.value
        val themes = current.themes
        if (themes.isEmpty()) return
        val stored = current.storedTheme
        var idx = 0
        for (i in themes.indices) {
            if (ThemeStateModel.matches(stored, themes[i].key, themes[i].system)) {
                idx = i
                break
            }
        }
        val target = themes[((idx + delta) % themes.size + themes.size) % themes.size]
        selectTheme(target.key, target.system)
    }

    private fun setKeyboardSize(key: String) {
        prefs.setKeyboardSize(key)
        repo.notifyService()
        repo.trace("keyboard.size", "value=${prefs.keyboardSize()}")
        _state.update { it.copy(appearance = it.appearance.copy(size = prefs.keyboardSize())) }
    }

    private fun setKeyTextSize(key: String) {
        prefs.setKeyTextSize(key)
        repo.notifyService()
        repo.trace("key.text_size", "value=${prefs.keyTextSize()}")
        _state.update { it.copy(appearance = it.appearance.copy(textSize = prefs.keyTextSize())) }
    }

    private fun setKeyboardFont(file: String) {
        prefs.setKeyboardFont(file)
        repo.notifyService()
        repo.trace("key.font", "file=${prefs.keyboardFont()}")
        _state.update { it.copy(appearance = it.appearance.copy(font = prefs.keyboardFont())) }
    }

    private fun setTransparentKeys(value: Boolean) {
        prefs.setTransparentKeys(value)
        repo.notifyService()
        repo.trace("key.transparent", "on=$value")
        _state.update { it.copy(appearance = it.appearance.copy(transparent = value)) }
    }

    private fun setBoxedKeys(value: Boolean) {
        prefs.setBoxedKeys(value)
        repo.notifyService()
        repo.trace("key.boxed", "on=$value")
        _state.update { it.copy(appearance = it.appearance.copy(boxed = value)) }
    }

    private fun setKeyHints(value: Boolean) {
        prefs.setKeyHints(value)
        repo.notifyService()
        repo.trace("key.hints", "on=$value")
        _state.update { it.copy(appearance = it.appearance.copy(keyHints = value)) }
    }

    private fun setSpaceLabel(value: String) {
        prefs.setSpaceLabel(value)
        repo.notifyService()
        repo.trace("appearance.space_label", "value=${prefs.spaceLabel()}")
        _state.update { it.copy(appearance = it.appearance.copy(spaceLabel = prefs.spaceLabel())) }
    }

    private fun setIconStyle(value: String) {
        prefs.setIconStyle(value)
        repo.notifyService()
        repo.trace("key.icon_style", "value=${prefs.iconStyle()}")
        _state.update { it.copy(appearance = it.appearance.copy(iconStyle = prefs.iconStyle())) }
    }

    // ---------------------------------------------------------------------
    // Sound / language
    // ---------------------------------------------------------------------

    private fun setSoundEnabled(value: Boolean) {
        prefs.setSoundEnabled(value)
        repo.trace("setting.change", "key=sound value=$value")
        repo.notifyService()
        _state.update { it.copy(sound = it.sound.copy(soundEnabled = value)) }
    }

    private fun setSoundVolume(value: Int) {
        val v = SettingsPreferences.clampVolume(value)
        prefs.setSoundVolume(v)
        repo.notifyService()
        _state.update { it.copy(sound = it.sound.copy(volume = prefs.soundVolumeDisplay())) }
    }

    private fun setVibrateEnabled(value: Boolean) {
        prefs.setVibrateEnabled(value)
        repo.trace("setting.change", "key=vibrate value=$value")
        repo.notifyService()
        _state.update { it.copy(sound = it.sound.copy(vibrateEnabled = value)) }
    }

    private fun setHapticDuration(ms: Int) {
        prefs.setHapticDuration(ms)
        repo.notifyService()
        repo.trace("haptic.duration", "value=${prefs.hapticDuration()}")
        _state.update { it.copy(sound = it.sound.copy(hapticDuration = prefs.hapticDuration())) }
    }

    private fun runSoundTest() {
        val current = _state.value.sound
        val result = repo.runFeedbackTest(
            soundOn = current.soundEnabled,
            vibrateOn = current.vibrateEnabled,
            volume = current.volume,
            hapticTicks = current.hapticTicks,
            hapticDuration = current.hapticDuration
        )
        _state.update { it.copy(sound = it.sound.copy(testResult = result)) }
        _effects.tryEmit(SettingsEffect.Toast(SettingsFormat.soundToast(app, result)))
    }

    private fun selectLanguage(code: String) {
        val engine = repo.engine() ?: return
        val previous = engine.lang()
        if (!engine.setLanguage(code)) {
            toast(R.string.variant_final_lang_change_failed, code)
            return
        }
        prefs.setLanguage(code)
        engine.flushState()
        repo.trace("setting.change", "key=language value=$code")
        repo.notifyService()
        toast(R.string.variant_final_lang_changed, SettingsFormat.languageTitle(app, code))
        if (previous != null && previous != code) {
            repo.trace("language.change", "from=$previous to=$code")
        }
        syncEngine(engine)
    }

    private fun setPhonetic(value: Boolean) {
        val engine = repo.engine() ?: return
        if (!engine.setPhonetic(value)) return
        engine.flushState()
        repo.trace("setting.change", "key=phonetic value=$value")
        repo.notifyService()
        syncEngine(engine)
    }

    private fun setOneHandedSide(value: String) {
        prefs.setOneHandedSide(value)
        repo.notifyService()
        repo.trace("one_handed", "value=${prefs.oneHandedSide()}")
        _state.update { it.copy(language = it.language.copy(
            oneHandedSide = prefs.oneHandedSide())) }
    }

    // ---------------------------------------------------------------------
    // Dictionary
    // ---------------------------------------------------------------------

    private fun dictionaryCounts(engine: Engine): List<Int> = listOf(
        engine.userWords()?.size ?: 0,
        engine.blockedWords()?.size ?: 0,
        engine.learnedWords()?.size ?: 0
    )

    private fun dictionarySource(engine: Engine, tab: Int): List<String> {
        val words = when (tab) {
            1 -> engine.blockedWords()
            2 -> engine.learnedWords()
            else -> engine.userWords()
        }
        return words ?: emptyList()
    }

    private fun buildDictionary(engine: Engine, dict: DictionaryUiState): DictionaryUiState {
        val tab = dict.tab.coerceIn(0, 2)
        val source = dictionarySource(engine, tab)
        val query = DictionaryModel.normalize(dict.query)
        if (dictLowerDirty || dictLowerTab != tab || dictLowerSize != source.size) {
            DictionaryModel.fillLower(source, dictLower)
            dictLowerTab = tab
            dictLowerSize = source.size
            dictLowerDirty = false
        }
        val items = ArrayList<String>()
        DictionaryModel.filterInto(source, if (query.isEmpty()) null else dictLower, query, items)
        return dict.copy(
            tab = tab,
            items = items,
            total = source.size,
            counts = dictionaryCounts(engine)
        )
    }

    private fun dictionaryQueryChanged(query: String) {
        dictFilterJob?.cancel()
        _state.update { it.copy(dictionary = it.dictionary.copy(query = query)) }
        val engine = repo.engine() ?: return
        val tab = _state.value.dictionary.tab
        dictFilterJob = viewModelScope.launch {
            delay(120)
            val ready = repo.engine() ?: return@launch
            val current = _state.value.dictionary
            _state.update {
                it.copy(dictionary = buildDictionary(ready,
                    current.copy(tab = tab, query = query)))
            }
        }
    }

    private fun dictionarySelectTab(index: Int) {
        val target = index.coerceIn(0, 2)
        val engine = repo.engine() ?: return
        val prev = _state.value.dictionary.tab
        dictFilterJob?.cancel()
        _state.update { state ->
            state.copy(dictionary = buildDictionary(engine,
                state.dictionary.copy(tab = target)))
        }
        if (prev != target) {
            repo.trace("dictionary.tab", "from=$prev to=$target")
        }
    }

    private fun dictionarySubmit() {
        val engine = repo.engine() ?: return
        val dict = _state.value.dictionary
        val word = DictionaryModel.normalize(dict.query)
        if (word.isEmpty()) {
            toast(R.string.variant_final_dict_empty_input)
            return
        }
        val result = DictionaryModel.classify(word, engine.userWords() ?: emptyList(),
            engine.blockedWords() ?: emptyList(), engine.learnedWords() ?: emptyList())
        if (result == DictionaryModel.AddResult.NEW_WORD) {
            if (!engine.addWord(word)) {
                toast(R.string.variant_final_dict_add_failed, word)
                return
            }
            engine.flushState()
            dictLowerDirty = true
            repo.trace("dictionary.add", "ok=true")
            repo.notifyService()
            _state.update { state ->
                state.copy(dictionary = buildDictionary(engine,
                    state.dictionary.copy(query = "", tab = 0)))
            }
            toast(R.string.variant_final_dict_added, word)
            return
        }
        val targetTab = DictionaryModel.tabForResult(result)
        _state.update { state ->
            state.copy(dictionary = buildDictionary(engine,
                state.dictionary.copy(query = word, tab = targetTab)))
        }
        when (result) {
            DictionaryModel.AddResult.EXISTS_USER ->
                toast(R.string.variant_final_dict_exists_user, word)
            DictionaryModel.AddResult.EXISTS_BLOCKED ->
                toast(R.string.variant_final_dict_exists_blocked, word)
            DictionaryModel.AddResult.EXISTS_LEARNED ->
                toast(R.string.variant_final_dict_exists_learned, word)
            else -> {}
        }
    }

    private fun dictionaryBlock(word: String) {
        val engine = repo.engine() ?: return
        if (!engine.blockWord(word)) {
            toast(R.string.variant_final_dict_add_failed, word)
            return
        }
        if (DictionaryModel.containsIgnoreCase(engine.userWords(), word)) engine.removeWord(word)
        engine.removeLearnedWord(word)
        engine.flushState()
        dictLowerDirty = true
        repo.trace("dictionary.block", "ok=true")
        repo.notifyService()
        toast(R.string.variant_final_dict_blocked, word)
        syncEngine(engine)
    }

    private fun dictionaryUnblock(word: String) {
        val engine = repo.engine() ?: return
        if (!engine.unblockWord(word)) {
            toast(R.string.variant_final_dict_add_failed, word)
            return
        }
        engine.flushState()
        dictLowerDirty = true
        repo.trace("dictionary.unblock", "ok=true")
        repo.notifyService()
        toast(R.string.variant_final_dict_unblocked, word)
        syncEngine(engine)
    }

    private fun dictionaryForget(word: String) {
        val engine = repo.engine() ?: return
        val tab = _state.value.dictionary.tab
        val ok = if (tab == 2) engine.removeLearnedWord(word) else engine.removeWord(word)
        if (!ok) {
            toast(R.string.variant_final_dict_add_failed, word)
            return
        }
        engine.flushState()
        dictLowerDirty = true
        repo.trace("dictionary.forget", "ok=true")
        repo.notifyService()
        toast(R.string.variant_final_dict_forgotten, word)
        syncEngine(engine)
    }

    private fun forgetAllLearned() {
        val engine = repo.engine() ?: return
        if (engine.clearLearnedWords()) {
            engine.flushState()
            dictLowerDirty = true
            repo.trace("dictionary.forget_all", "ok=true")
            repo.notifyService()
            toast(R.string.variant_final_dict_forget_all_done)
            syncEngine(engine)
        }
    }

    // ---------------------------------------------------------------------
    // Quick actions
    // ---------------------------------------------------------------------

    private fun persistQuick(active: List<String>) {
        prefs.setQuickActionsRaw(QuickActionsPrefs.serialize(active))
        val hidden = QuickActionsModel.hidden(active)
        _state.update { state ->
            state.copy(quick = state.quick.copy(active = active, hidden = hidden))
        }
        repo.notifyService()
        repo.trace("quick_actions.change", "enabled=${active.size}")
    }

    private fun quickHide(action: String) {
        val active = _state.value.quick.active
        val pos = active.indexOf(action)
        if (pos < 0) return
        val next = QuickActionsModel.hide(active, action)
        persistQuick(next)
        repo.trace("quick.hide", "action=$action from=$pos")
    }

    private fun quickRestore(action: String) {
        val next = QuickActionsModel.restore(_state.value.quick.active, action)
        persistQuick(next)
        repo.trace("quick.restore", "action=$action")
    }

    private fun quickDragStart(action: String) {
        val active = _state.value.quick.active
        val index = active.indexOf(action)
        if (index < 0) return
        _state.update { state ->
            state.copy(quick = state.quick.copy(
                drag = QuickDragUi(action, index, 0f, index, false)
            ))
        }
        repo.trace("quick.drag.start", "action=$action index=$index")
    }

    private fun quickDragUpdate(offsetY: Float, targetIndex: Int, overDrop: Boolean) {
        val drag = _state.value.quick.drag ?: return
        val size = _state.value.quick.active.size
        val target = targetIndex.coerceIn(0, max(0, size - 1))
        _state.update { state ->
            state.copy(quick = state.quick.copy(
                drag = drag.copy(
                    offsetY = offsetY,
                    targetIndex = target,
                    overDrop = overDrop && size > 0
                )
            ))
        }
    }

    private fun quickDragEnd(commit: Boolean) {
        val quick = _state.value.quick
        val drag = quick.drag ?: return
        _state.update { it.copy(quick = it.quick.copy(drag = null)) }
        if (!commit) return
        if (drag.overDrop) {
            val pos = quick.active.indexOf(drag.action)
            if (pos < 0) return
            val next = QuickActionsModel.hide(quick.active, drag.action)
            persistQuick(next)
            repo.trace("quick.drag_hide",
                "action=${drag.action} from=$pos mode=drop_zone")
            return
        }
        val target = drag.targetIndex
        if (target >= 0 && target != drag.fromIndex && target < quick.active.size) {
            val next = QuickActionsModel.move(quick.active, drag.fromIndex, target)
            persistQuick(next)
            repo.trace("quick.drag_reorder",
                "action=${drag.action} from=${drag.fromIndex} to=$target")
        }
    }

    private fun quickPreviewOpen(action: String) {
        val engine = repo.engine() ?: return
        var total = 0
        val preview = ArrayList<String>()
        if (action == "clipboard") {
            val entries = engine.clipboardEntries() ?: emptyList()
            total = entries.size
            for (i in 0 until minOf(3, entries.size)) {
                var text = entries[i].text?.replace('\n', ' ')?.trim() ?: ""
                if (text.length > 48) text = text.substring(0, 47) + "…"
                if (text.isEmpty()) text = "…"
                preview.add(text)
            }
        }
        _state.update { state ->
            state.copy(quick = state.quick.copy(
                previewAction = action,
                previewClipboard = preview,
                previewClipboardTotal = total
            ))
        }
        repo.trace("quick.preview.open", "action=$action")
    }

    // ---------------------------------------------------------------------
    // Developer / share
    // ---------------------------------------------------------------------

    private fun switchProfile(requested: String) {
        if (!_state.value.debug || _state.value.profileSwitching) return
        val current = repo.activeResolution()
        val persisted = DataProfile.persistedRequested(app)
        if (requested == current.active && requested == persisted) {
            toast(R.string.variant_final_dev_profile_same)
            return
        }
        _state.update {
            it.copy(
                profileSwitching = true,
                developer = it.developer.copy(lastSwitch = null),
                confirm = null,
                tuning = it.tuning.copy(paramEditor = null)
            )
        }
        val target: DataProfile.Resolution = try {
            repo.switchProfile(requested)
        } catch (ex: Throwable) {
            _state.update { it.copy(profileSwitching = false) }
            repo.trace("profile.switch_failed", "requested=$requested reason=exception")
            toast(R.string.variant_final_profile_switch_failed,
                SettingsFormat.profileLabel(app, requested))
            return
        }
        repo.notifyProfileChanged()
        repo.trace("profile.switch",
            "requested=$requested active=${target.active} fallback=${target.fallback}")
        repo.whenEngineReady { engine ->
            if (cleared) return@whenEngineReady
            if (engine != null) {
                syncStoredTheme(engine)
                val summary = ProfileSwitchUi(
                    active = target.active ?: DataProfile.PUBLIC,
                    requested = target.requested ?: requested,
                    source = target.source ?: "",
                    fallback = target.fallback,
                    reason = target.reason ?: "",
                    detail = target.detail ?: "",
                    userWords = engine.userWords()?.size ?: 0
                )
                val next = snapshotState(engine, _state.value.copy(
                    engineStatus = EngineStatus.READY,
                    profileSwitching = false,
                    developer = _state.value.developer.copy(
                        lastSwitch = summary,
                        profile = profileFrom(target)
                    )
                ))
                _state.value = next
                repo.trace("profile.ready",
                    "requested=$requested active=${target.active}" +
                        " fallback=${target.fallback} words=${summary.userWords}")
            } else {
                _state.update {
                    it.copy(
                        engineStatus = EngineStatus.FAILED,
                        profileSwitching = false,
                        stack = listOf(SettingsScreen.HOME),
                        developer = it.developer.copy(lastSwitch = null),
                        confirm = null,
                        tuning = it.tuning.copy(paramEditor = null)
                    )
                }
                repo.trace("profile.failed",
                    "requested=$requested active=${target.active} reason=engine_load")
                toast(R.string.variant_final_profile_switch_failed,
                    SettingsFormat.profileLabel(app, requested))
            }
        }
    }

    private fun shareOpen() {
        if (!_state.value.debug || !ru.betterkb.mobile.logging.DebugLogShare.isAvailable()) return
        if (repo.engine() == null) return
        _state.update { it.copy(share = ShareUiState(visible = true)) }
        repo.trace("share.open", "")
    }

    private fun shareDismiss() {
        _state.update { it.copy(share = ShareUiState(visible = false)) }
    }

    private fun shareToggle(value: Boolean, changeRedact: Boolean) {
        val share = _state.value.share
        val proposedRedact = if (changeRedact) value else share.redact
        val proposedEncrypt = if (changeRedact) share.encrypt else value
        val current = DebugLogSharePolicy.State(share.redact, share.encrypt)
        val transition = DebugLogSharePolicy.requestChange(current, proposedRedact, proposedEncrypt)
        if (!transition.needsConfirmation) {
            _state.update {
                it.copy(share = it.share.copy(
                    redact = transition.state.redact,
                    encrypt = transition.state.encrypt,
                    warning = null,
                    pendingRedact = null,
                    pendingEncrypt = null
                ))
            }
            return
        }
        logShareWarning(transition.warning, "show")
        _state.update {
            it.copy(share = it.share.copy(
                warning = transition.warning,
                pendingRedact = transition.proposed.redact,
                pendingEncrypt = transition.proposed.encrypt
            ))
        }
    }

    private fun shareWarningConfirm() {
        val share = _state.value.share
        val warning = share.warning
        val pending = if (share.pendingRedact != null && share.pendingEncrypt != null) {
            DebugLogSharePolicy.State(share.pendingRedact, share.pendingEncrypt)
        } else null
        if (pending != null) {
            val confirmed = DebugLogSharePolicy.confirm(pending)
            _state.update {
                it.copy(share = it.share.copy(
                    redact = confirmed.redact,
                    encrypt = confirmed.encrypt,
                    warning = null,
                    pendingRedact = null,
                    pendingEncrypt = null
                ))
            }
        } else {
            _state.update {
                it.copy(share = it.share.copy(
                    warning = null, pendingRedact = null, pendingEncrypt = null))
            }
        }
        if (warning != null) logShareWarning(warning, "confirm")
    }

    private fun shareWarningCancel() {
        val warning = _state.value.share.warning
        _state.update {
            it.copy(share = it.share.copy(
                warning = null, pendingRedact = null, pendingEncrypt = null))
        }
        if (warning != null) logShareWarning(warning, "cancel")
    }

    private fun logShareWarning(warning: DebugLogSharePolicy.Warning, result: String) {
        val kind = when (warning) {
            DebugLogSharePolicy.Warning.UNENCRYPTED -> "unencrypted"
            DebugLogSharePolicy.Warning.UNREDACTED -> "unredacted"
            DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED -> "both"
            else -> return
        }
        repo.trace("share.warning", "kind=$kind result=$result")
    }

    private fun shareSend(password: String) {
        val share = _state.value.share
        if (share.sending) return
        val doRedact = share.redact
        val doEncrypt = share.encrypt
        if (doEncrypt && password.isBlank()) {
            toast(R.string.variant_final_share_missing_pass)
            return
        }
        val chars = if (doEncrypt) password.toCharArray() else null
        _state.update { it.copy(share = it.share.copy(visible = false, sending = true)) }
        toast(R.string.variant_final_share_preparing)
        repo.trace("share.send", "redact=$doRedact encrypt=$doEncrypt")
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repo.prepareShare(doRedact, doEncrypt, chars)
            }
            _state.update { it.copy(share = it.share.copy(sending = false)) }
            if (result != null && result.ok) {
                _effects.emit(SettingsEffect.LaunchShare(result))
            } else {
                val reason = result?.error ?: "prepare_failed"
                repo.trace("share.error", "reason=$reason")
                toast(R.string.variant_final_share_failed, reason)
            }
        }
    }

    private fun confirmAccept() {
        val kind = _state.value.confirm?.kind ?: return
        _state.update { it.copy(confirm = null) }
        when (kind) {
            ConfirmKind.RESET_TUNING -> {
                val engine = repo.engine() ?: return
                val result = engine.resetTuning()
                engine.flushState()
                logTuningApply(null, result)
                repo.notifyService()
                if (result.failed.isNotEmpty()) {
                    toast(R.string.variant_final_reset_failed,
                        result.failed.joinToString(", "))
                } else {
                    toast(R.string.variant_final_reset_done)
                }
                syncEngine(engine)
            }
            ConfirmKind.FORGET_ALL_LEARNED -> forgetAllLearned()
        }
    }

    private fun toast(res: Int, vararg args: Any) {
        val text = if (args.isEmpty()) app.getString(res)
        else app.getString(res, *args)
        _effects.tryEmit(SettingsEffect.Toast(text))
    }

    override fun onCleared() {
        cleared = true
        dictFilterJob?.cancel()
        repo.unregisterImeObserver(imeObserver)
        imeObserver = null
        repo.release()
        super.onCleared()
    }
}
