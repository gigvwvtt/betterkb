package ru.betterkb.mobile.settings.sound

import android.content.Context
import ru.betterkb.mobile.R

object SoundFormats {
    fun soundStatus(context: Context, result: SoundFeedbackResult): Pair<String, String> {
        val sound = when {
            !result.soundEnabled -> context.getString(R.string.variant_final_sound_test_sound_off)
            result.volume <= 0 -> context.getString(R.string.variant_final_sound_test_sound_on, 0)
            result.soundStarted && result.soundMuted ->
                context.getString(R.string.variant_final_sound_test_sound_muted, result.volume)
            result.soundStarted ->
                context.getString(R.string.variant_final_sound_test_sound_on, result.volume)
            else -> context.getString(R.string.variant_final_sound_test_sound_failed)
        }
        val vibrate = when {
            !result.vibrateEnabled -> context.getString(R.string.variant_final_sound_test_vib_off)
            result.vibrated ->
                context.getString(R.string.variant_final_sound_test_vib_on, result.vibrateMs)
            else -> context.getString(R.string.variant_final_sound_test_vib_failed)
        }
        return sound to vibrate
    }

    fun soundResultLine(context: Context, result: SoundFeedbackResult): String {
        if (result.allOff) return context.getString(R.string.variant_final_sound_test_off)
        val (sound, vibrate) = soundStatus(context, result)
        return context.getString(R.string.variant_final_sound_test_result, sound, vibrate)
    }

    fun soundToast(context: Context, result: SoundFeedbackResult): String {
        if (result.allOff) return context.getString(R.string.variant_final_sound_test_off)
        val (sound, vibrate) = soundStatus(context, result)
        return context.getString(R.string.variant_final_sound_test_toast, sound, vibrate)
    }

    fun soundTileSummary(
        context: Context,
        soundOn: Boolean,
        vibrateOn: Boolean,
        volume: Int,
        hapticOn: Boolean,
        hapticDuration: Int
    ): String {
        if (!soundOn && !vibrateOn) return context.getString(R.string.variant_final_home_sound_off)
        val vib = if (!vibrateOn) context.getString(R.string.variant_final_home_sound_no_vib)
        else if (hapticOn) context.getString(R.string.variant_final_home_sound_haptic, hapticDuration)
        else context.getString(R.string.variant_final_home_sound_vib_on)
        if (!soundOn) return context.getString(R.string.variant_final_home_sound_no_sound, vib)
        return context.getString(R.string.variant_final_home_sound_full, volume, vib)
    }
}
