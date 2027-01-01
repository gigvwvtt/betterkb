package ru.betterkb.mobile.settings.sound

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.HapticSettings
import ru.betterkb.mobile.settings.core.AppEvent
import ru.betterkb.mobile.settings.core.AppEventBus
import ru.betterkb.mobile.settings.core.EffectBus
import ru.betterkb.mobile.settings.core.KeyboardNotifier
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.StringProvider
import ru.betterkb.mobile.settings.core.UiEffect
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import kotlin.math.roundToInt

/** Owns sound, vibration and test playback settings. */
class SoundStateHolder(
    private val scope: CoroutineScope,
    private val store: SoundSettingsStore,
    private val flagGateway: SoundFlagGateway,
    private val player: AudioFeedbackPlayer,
    private val notifier: KeyboardNotifier,
    private val logger: SettingsLogger,
    private val strings: StringProvider,
    private val effects: EffectBus,
    appEvents: AppEventBus
) {
    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<SoundUiState> = _state.asStateFlow()

    init {
        scope.launch {
            appEvents.events.collect { event ->
                if (event == AppEvent.EngineReady || event == AppEvent.ProfileChanged) refresh()
            }
        }
    }

    private fun initialState(): SoundUiState = SoundUiState(
        soundEnabled = store.soundEnabled(),
        volume = store.soundVolumeDisplay(),
        vibrateEnabled = store.vibrateEnabled(),
        hapticTicks = false,
        hapticDuration = store.hapticDuration(),
        testResult = null
    )

    fun onAction(action: SoundAction) {
        when (action) {
            is SoundAction.SetSoundEnabled -> setSoundEnabled(action.value)
            is SoundAction.SetSoundVolume -> setSoundVolume(action.value)
            is SoundAction.SetVibrateEnabled -> setVibrateEnabled(action.value)
            is SoundAction.SetHapticTicks -> setHapticTicks(action.value)
            is SoundAction.SetHapticDuration -> setHapticDuration(action.ms)
            SoundAction.RunSoundTest -> runSoundTest()
        }
    }

    fun refresh() {
        _state.value = SoundReducer.withSnapshot(
            _state.value,
            soundEnabled = store.soundEnabled(),
            volume = store.soundVolumeDisplay(),
            vibrateEnabled = store.vibrateEnabled(),
            hapticTicks = flagGateway.hapticTicks(),
            hapticDuration = store.hapticDuration()
        )
    }

    fun release() {
        player.release()
    }

    private fun setSoundEnabled(value: Boolean) {
        store.setSoundEnabled(value)
        logger.event("setting.change", "key=sound value=$value")
        notifier.settingsChanged()
        _state.value = SoundReducer.withEnabled(_state.value, value)
    }

    private fun setSoundVolume(value: Int) {
        val clamped = value.coerceIn(0, 100)
        store.setSoundVolume(clamped)
        notifier.settingsChanged()
        _state.value = SoundReducer.withVolume(_state.value, store.soundVolumeDisplay())
    }

    private fun setVibrateEnabled(value: Boolean) {
        store.setVibrateEnabled(value)
        logger.event("setting.change", "key=vibrate value=$value")
        notifier.settingsChanged()
        _state.value = SoundReducer.withVibrate(_state.value, value)
    }

    private fun setHapticTicks(value: Boolean) {
        if (!flagGateway.setHapticTicks(value)) {
            logger.event("toggle.failed", "key=flag_haptic_ticks")
            toast(R.string.variant_final_toggle_failed,
                strings.get(SettingsLabels.toggleTitleRes("flag_haptic_ticks")))
            return
        }
        flagGateway.flushState()
        logger.event("setting.change", "key=flag_haptic_ticks value=$value")
        notifier.settingsChanged()
        _state.value = SoundReducer.withHapticTicks(_state.value, value)
    }

    private fun setHapticDuration(ms: Int) {
        store.setHapticDuration(ms)
        notifier.settingsChanged()
        logger.event("haptic.duration", "value=${store.hapticDuration()}")
        _state.value = SoundReducer.withHapticDuration(_state.value, store.hapticDuration())
    }

    private fun runSoundTest() {
        val current = _state.value
        val result = player.runTest(
            soundOn = current.soundEnabled,
            vibrateOn = current.vibrateEnabled,
            volume = current.volume,
            hapticTicks = current.hapticTicks,
            hapticDuration = current.hapticDuration
        )
        _state.value = SoundReducer.withTestResult(_state.value, result)
        effects.emit(UiEffect.Toast(soundToast(result)))
    }

    private fun soundStatus(result: SoundFeedbackResult): Pair<String, String> {
        val sound = when {
            !result.soundEnabled -> strings.get(R.string.variant_final_sound_test_sound_off)
            result.volume <= 0 -> strings.get(R.string.variant_final_sound_test_sound_on, 0)
            result.soundStarted && result.soundMuted ->
                strings.get(R.string.variant_final_sound_test_sound_muted, result.volume)
            result.soundStarted ->
                strings.get(R.string.variant_final_sound_test_sound_on, result.volume)
            else -> strings.get(R.string.variant_final_sound_test_sound_failed)
        }
        val vibrate = when {
            !result.vibrateEnabled -> strings.get(R.string.variant_final_sound_test_vib_off)
            result.vibrated ->
                strings.get(R.string.variant_final_sound_test_vib_on, result.vibrateMs)
            else -> strings.get(R.string.variant_final_sound_test_vib_failed)
        }
        return sound to vibrate
    }

    private fun soundToast(result: SoundFeedbackResult): String {
        if (result.allOff) return strings.get(R.string.variant_final_sound_test_off)
        val (sound, vibrate) = soundStatus(result)
        return strings.get(R.string.variant_final_sound_test_toast, sound, vibrate)
    }

    private fun toast(res: Int, vararg args: Any) {
        effects.emit(UiEffect.Toast(strings.get(res, *args)))
    }
}
