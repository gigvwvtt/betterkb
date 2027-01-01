package ru.betterkb.mobile.settings.sound

import ru.betterkb.mobile.settings.HapticSettings
import ru.betterkb.mobile.settings.core.EngineSession
import ru.betterkb.mobile.settings.core.PrefsStore
import kotlin.math.roundToInt

interface SoundSettingsStore {
    fun soundEnabled(): Boolean
    fun setSoundEnabled(value: Boolean)
    fun soundVolume(): Int
    fun soundVolumeDisplay(): Int
    fun setSoundVolume(value: Int)
    fun vibrateEnabled(): Boolean
    fun setVibrateEnabled(value: Boolean)
    fun hapticDuration(): Int
    fun setHapticDuration(value: Int)
}

class PrefsSoundSettingsStore(private val store: PrefsStore) : SoundSettingsStore {
    override fun soundEnabled(): Boolean = store.getBoolean(KEY_SOUND, true)
    override fun setSoundEnabled(value: Boolean) = store.putBoolean(KEY_SOUND, value)

    override fun soundVolume(): Int = clampVolume(store.getInt(KEY_SOUND_VOLUME, DEFAULT_VOLUME))
    override fun soundVolumeDisplay(): Int =
        ((soundVolume() / 5.0).roundToInt() * 5).coerceIn(0, 100)

    override fun setSoundVolume(value: Int) =
        store.putInt(KEY_SOUND_VOLUME, clampVolume(value))

    override fun vibrateEnabled(): Boolean = store.getBoolean(KEY_VIBRATE, true)
    override fun setVibrateEnabled(value: Boolean) = store.putBoolean(KEY_VIBRATE, value)

    override fun hapticDuration(): Int = HapticSettings.clampDuration(
        store.getInt(HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS))

    override fun setHapticDuration(value: Int) =
        store.putInt(HapticSettings.DURATION_KEY, HapticSettings.clampDuration(value))

    companion object {
        const val KEY_SOUND = "sound"
        const val KEY_SOUND_VOLUME = "sound_volume"
        const val KEY_VIBRATE = "vibrate"
        const val DEFAULT_VOLUME = 60

        fun clampVolume(value: Int): Int = value.coerceIn(0, 100)
    }
}

/** Engine flag `flag_haptic_ticks` lives in the keyboard settings state. */
interface SoundFlagGateway {
    fun hapticTicks(): Boolean
    fun setHapticTicks(value: Boolean): Boolean
    fun flushState()
}

class EngineSoundFlagGateway(private val session: EngineSession) : SoundFlagGateway {
    override fun hapticTicks(): Boolean =
        session.engine()?.settings()?.get("flag_haptic_ticks") == true

    override fun setHapticTicks(value: Boolean): Boolean =
        session.engine()?.setSetting("flag_haptic_ticks", value) ?: false

    override fun flushState() {
        session.engine()?.flushState()
    }
}
