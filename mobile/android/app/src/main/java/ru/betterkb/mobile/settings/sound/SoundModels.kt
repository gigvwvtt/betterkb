package ru.betterkb.mobile.settings.sound

import androidx.compose.runtime.Immutable

@Immutable
data class SoundFeedbackResult(
    val allOff: Boolean = false,
    val soundEnabled: Boolean = false,
    val soundStarted: Boolean = false,
    val soundMuted: Boolean = false,
    val soundFailed: Boolean = false,
    val volume: Int = 0,
    val vibrateEnabled: Boolean = false,
    val vibrated: Boolean = false,
    val vibrateMs: Int = 0
)

@Immutable
data class SoundUiState(
    val soundEnabled: Boolean = true,
    val volume: Int = 60,
    val vibrateEnabled: Boolean = true,
    val hapticTicks: Boolean = false,
    val hapticDuration: Int = 25,
    val testResult: SoundFeedbackResult? = null
)

sealed interface SoundAction {
    data class SetSoundEnabled(val value: Boolean) : SoundAction
    data class SetSoundVolume(val value: Int) : SoundAction
    data class SetVibrateEnabled(val value: Boolean) : SoundAction
    data class SetHapticTicks(val value: Boolean) : SoundAction
    data class SetHapticDuration(val ms: Int) : SoundAction
    data object RunSoundTest : SoundAction
}

/** Pure state transitions for sound/vibration controls. */
object SoundReducer {
    fun withEnabled(state: SoundUiState, value: Boolean): SoundUiState =
        state.copy(soundEnabled = value)

    fun withVolume(state: SoundUiState, value: Int): SoundUiState =
        state.copy(volume = value)

    fun withVibrate(state: SoundUiState, value: Boolean): SoundUiState =
        state.copy(vibrateEnabled = value)

    fun withHapticTicks(state: SoundUiState, value: Boolean): SoundUiState =
        state.copy(hapticTicks = value)

    fun withHapticDuration(state: SoundUiState, value: Int): SoundUiState =
        state.copy(hapticDuration = value)

    fun withTestResult(state: SoundUiState, result: SoundFeedbackResult): SoundUiState =
        state.copy(testResult = result)

    fun withSnapshot(
        state: SoundUiState,
        soundEnabled: Boolean,
        volume: Int,
        vibrateEnabled: Boolean,
        hapticTicks: Boolean,
        hapticDuration: Int
    ): SoundUiState = state.copy(
        soundEnabled = soundEnabled,
        volume = volume,
        vibrateEnabled = vibrateEnabled,
        hapticTicks = hapticTicks,
        hapticDuration = hapticDuration
    )
}
