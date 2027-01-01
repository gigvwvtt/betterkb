package ru.betterkb.mobile.settings.home

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.betterkb.mobile.settings.core.EffectBus
import ru.betterkb.mobile.settings.core.EngineStatus
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.UiEffect

/** Owns home onboarding readiness, IME observation, test input and search results. */
class HomeStateHolder(
    private val scope: CoroutineScope,
    private val imeProvider: ImeStatusProvider,
    private val searchCatalog: SearchCatalog,
    private val engineStatus: StateFlow<EngineStatus>,
    private val logger: SettingsLogger,
    private val effects: EffectBus
) {
    private val entries by lazy { searchCatalog.entries() }
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private var collapseJob: Job? = null
    private var observer: AutoCloseable? = null

    init {
        observer = try {
            imeProvider.observe { refreshIme() }
        } catch (ignored: Exception) {
            logger.event("ime.observer_failed", "reason=exception")
            null
        }
        refreshIme()
        scope.launch {
            engineStatus.collect { reconcileCollapse() }
        }
    }

    fun onAction(action: HomeAction) {
        when (action) {
            is HomeAction.SearchChanged -> {
                _state.value = HomeReducer.withQuery(_state.value, action.query, entries)
            }
            is HomeAction.TestChanged -> onTestChanged(action.text)
            HomeAction.CollapseTick -> collapseNow()
            HomeAction.RefreshIme -> refreshIme()
            HomeAction.OpenImeSettings -> {
                logger.event("ime.enable")
                effects.emit(UiEffect.OpenImeSettings)
            }
            HomeAction.ShowImePicker -> {
                logger.event("ime.picker")
                effects.emit(UiEffect.ShowImePicker)
            }
        }
    }

    fun close() {
        collapseJob?.cancel()
        observer?.close()
        observer = null
    }

    private fun refreshIme() {
        val checks = try {
            imeProvider.checks()
        } catch (ignored: Exception) {
            logger.event("ime.checks_failed", "reason=exception")
            return
        }
        val before = _state.value
        val enabled = ReadinessModel.effectiveEnabled(
            checks.detectedEnabled, checks.selected)
        val changed = before.enabled != enabled || before.imeSelected != checks.selected
        _state.value = HomeReducer.withIme(_state.value, checks.detectedEnabled, checks.selected)
        if (changed) {
            logger.event("ime.readiness", "enabled=$enabled selected=${checks.selected}")
        }
        reconcileCollapse()
    }

    private fun onTestChanged(text: String) {
        _state.value = HomeReducer.withTestText(_state.value, text)
        reconcileCollapse()
    }

    private fun reconcileCollapse() {
        collapseJob?.cancel()
        val failed = engineStatus.value == EngineStatus.FAILED
        val ready = ReadinessModel.shouldCollapseChecklist(_state.value.readiness(failed))
        if (!ready) {
            if (_state.value.collapsed) {
                _state.value = HomeReducer.collapsed(_state.value, false)
            }
            return
        }
        if (_state.value.collapsed) return
        collapseJob = scope.launch {
            delay(1300)
            collapseNow()
        }
    }

    private fun collapseNow() {
        val failed = engineStatus.value == EngineStatus.FAILED
        if (!ReadinessModel.shouldCollapseChecklist(_state.value.readiness(failed))) return
        if (_state.value.collapsed) return
        _state.value = HomeReducer.collapsed(_state.value, true)
        logger.event("home.checklist.collapse", "delay_ms=1300")
    }
}
