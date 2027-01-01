package ru.betterkb.mobile.settings.tuning

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.TunerStatus
import ru.betterkb.mobile.settings.TuningSettings
import ru.betterkb.mobile.settings.core.AppEvent
import ru.betterkb.mobile.settings.core.AppEventBus
import ru.betterkb.mobile.settings.core.EffectBus
import ru.betterkb.mobile.settings.core.KeyboardNotifier
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.StringProvider
import ru.betterkb.mobile.settings.core.UiEffect
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import java.util.Locale
import kotlin.math.max

/** Owns typing presets, switches, precision params and tuner state. */
class TuningStateHolder(
    private val scope: CoroutineScope,
    private val gateway: TuningGateway,
    private val notifier: KeyboardNotifier,
    private val logger: SettingsLogger,
    private val strings: StringProvider,
    private val effects: EffectBus,
    appEvents: AppEventBus
) {
    private val _state = MutableStateFlow(TuningUiState())
    val state: StateFlow<TuningUiState> = _state.asStateFlow()

    init {
        scope.launch {
            appEvents.events.collect { event ->
                when (event) {
                    AppEvent.EngineReady, AppEvent.ProfileChanged -> refresh()
                    AppEvent.EngineFailed ->
                        _state.value = TuningReducer.closeTransient(_state.value)
                }
            }
        }
    }

    fun onAction(action: TuningAction) {
        when (action) {
            is TuningAction.ToggleSetting -> toggleSetting(action.key, action.value)
            is TuningAction.ApplyPreset -> applyPreset(action.id)
            TuningAction.RequestReset ->
                _state.value = TuningReducer.requestReset(_state.value)
            TuningAction.DismissReset ->
                _state.value = TuningReducer.dismissReset(_state.value)
            TuningAction.ConfirmReset -> confirmReset()
            is TuningAction.SetValue -> setValue(action.key, action.value)
            is TuningAction.OpenParamEditor ->
                _state.value = TuningReducer.openEditor(_state.value, action.key)
            TuningAction.CloseParamEditor ->
                _state.value = TuningReducer.closeEditor(_state.value)
            is TuningAction.TunerEnabled -> setTunerEnabled(action.enabled)
            TuningAction.TunerApply -> applyTuner()
            TuningAction.TunerReset -> resetTuner()
            is TuningAction.ToggleParamGroup -> toggleGroup(action.subgroup)
        }
    }

    fun refresh() {
        val snapshot = gateway.snapshot() ?: return
        _state.value = TuningReducer.withSnapshot(
            _state.value,
            flags = snapshot.flags,
            incognito = snapshot.incognito,
            catalog = snapshot.catalog,
            values = snapshot.values,
            calibrationPreset = snapshot.calibrationPreset,
            tuner = snapshot.tuner
        )
    }

    fun closeTransient() {
        _state.value = TuningReducer.closeTransient(_state.value)
    }

    private fun toggleSetting(key: String, value: Boolean) {
        val ok = if (key == "incognito") gateway.setIncognito(value)
        else gateway.setFlag(key, value)
        if (!ok) {
            logger.event("toggle.failed", "key=$key")
            toast(R.string.variant_final_toggle_failed,
                strings.get(SettingsLabels.toggleTitleRes(key)))
            return
        }
        gateway.flushState()
        logger.event("setting.change", "key=$key value=$value")
        notifier.settingsChanged()
        if (key == "incognito") {
            toast(if (value) R.string.variant_final_incognito_on
            else R.string.variant_final_incognito_off)
        }
        refresh()
    }

    private fun applyPreset(id: String) {
        val result = gateway.applyPreset(id) ?: return
        gateway.flushState()
        logTuningApply(id, result)
        notifier.settingsChanged()
        when {
            result.unknown -> toast(R.string.variant_final_preset_unknown, id)
            result.failed.isNotEmpty() -> toast(R.string.variant_final_preset_apply_failed,
                result.failed.joinToString(", "))
            else -> toast(R.string.variant_final_preset_applied,
                strings.get(SettingsLabels.presetNameRes(id)))
        }
        refresh()
    }

    private fun confirmReset() {
        _state.value = TuningReducer.dismissReset(_state.value)
        val result = gateway.resetTuning() ?: return
        gateway.flushState()
        logTuningApply(null, result)
        notifier.settingsChanged()
        if (result.failed.isNotEmpty()) {
            toast(R.string.variant_final_reset_failed, result.failed.joinToString(", "))
        } else {
            toast(R.string.variant_final_reset_done)
        }
        refresh()
    }

    private fun logTuningApply(presetId: String?, result: TuningSettings.ApplyResult) {
        val fields = "ok=${result.ok()} unknown=${result.unknown}" +
            " applied=${result.applied.size} failed=${result.failed.size}" +
            if (presetId != null) " id=$presetId" else ""
        logger.event(if (presetId != null) "tuning.preset" else "tuning.reset", fields)
    }

    private fun setValue(key: String, value: Double) {
        if (!gateway.setValue(key, value)) {
            logger.event("tuning.set.failed",
                "key=$key value=${TuningModel.formatLogValue(value)}")
            toast(R.string.variant_final_param_sheet_failed, key)
            return
        }
        gateway.flushState()
        logger.event("tuning.set", "key=$key value=${TuningModel.formatLogValue(value)}")
        notifier.settingsChanged()
        refresh()
    }

    private fun toggleGroup(subgroup: String) {
        _state.value = TuningReducer.toggleGroup(_state.value, subgroup)
        logger.event("precision.group",
            "group=$subgroup open=${subgroup in _state.value.openGroups}")
    }

    private fun setTunerEnabled(enabled: Boolean) {
        if (!gateway.setTunerEnabled(enabled)) return
        gateway.flushState()
        logger.event("tuner.enable", "on=$enabled")
        notifier.settingsChanged()
        refresh()
    }

    private fun applyTuner() {
        val status = gateway.tunerStatus() ?: TunerStatus.defaults()
        if (!status.enabled) {
            toast(R.string.variant_final_tuner_apply_disabled)
            return
        }
        val have = max(status.windowSignals, status.sampleSize())
        if (have < 24) {
            toast(R.string.variant_final_tuner_apply_need, have)
            return
        }
        val ok = gateway.applyTuner()
        gateway.flushState()
        logger.event("tuner.apply", "ok=$ok")
        val after = gateway.tunerStatus()
        val delta = after?.lastDeltaMilli ?: 0L
        if (ok && delta != 0L) {
            toast(R.string.variant_final_tuner_applied,
                String.format(Locale.ROOT, "%+.3f", delta / 1000.0))
        } else {
            toast(R.string.variant_final_tuner_no_change)
        }
        notifier.settingsChanged()
        refresh()
    }

    private fun resetTuner() {
        val ok = gateway.resetTuner()
        gateway.flushState()
        logger.event("tuner.reset", "ok=$ok")
        toast(R.string.variant_final_tuner_reset_done)
        notifier.settingsChanged()
        refresh()
    }

    private fun toast(res: Int, vararg args: Any) {
        val text = strings.get(res, *args)
        effects.emit(UiEffect.Toast(text))
    }
}
