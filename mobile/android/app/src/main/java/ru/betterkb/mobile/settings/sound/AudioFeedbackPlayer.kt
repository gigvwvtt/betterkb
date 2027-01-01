package ru.betterkb.mobile.settings.sound

import android.app.Application
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import ru.betterkb.mobile.settings.core.SettingsLogger

interface AudioFeedbackPlayer {
    fun runTest(
        soundOn: Boolean,
        vibrateOn: Boolean,
        volume: Int,
        hapticTicks: Boolean,
        hapticDuration: Int
    ): SoundFeedbackResult

    fun release()
}

class AndroidAudioFeedbackPlayer(
    private val app: Application,
    private val logger: SettingsLogger
) : AudioFeedbackPlayer {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeBeep: AudioTrack? = null
    private var activeTone: ToneGenerator? = null

    override fun release() = releaseTestTone()

    override fun runTest(
        soundOn: Boolean,
        vibrateOn: Boolean,
        volume: Int,
        hapticTicks: Boolean,
        hapticDuration: Int
    ): SoundFeedbackResult {
        if (!soundOn && !vibrateOn) {
            logger.event("sound.test",
                "result=off sound_on=false vibrate_on=false reason=toggles_off")
            return SoundFeedbackResult(
                allOff = true, soundEnabled = false, vibrateEnabled = false, volume = volume)
        }
        var soundStarted = false
        var soundMuted = false
        var soundFailed = false
        var streamVolume = -1
        if (soundOn) {
            val audio = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audio != null) streamVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (volume > 0) {
                val started = playPcmBeep(volume) || playToneFallback(volume)
                if (started) {
                    soundStarted = true
                    soundMuted = streamVolume == 0
                } else {
                    soundFailed = true
                }
            }
        }
        var vibrated = false
        var vibrateMs = 0
        if (vibrateOn) {
            vibrateMs = if (hapticTicks) maxOf(15, hapticDuration)
            else maxOf(35, hapticDuration)
            vibrated = vibrateNow(vibrateMs)
        }
        logger.event("sound.test",
            "sound_on=$soundOn vibrate_on=$vibrateOn ms=$hapticDuration volume=$volume" +
                " stream_volume=$streamVolume sound_started=$soundStarted" +
                " sound_failed=$soundFailed sound_muted=$soundMuted vibrated=$vibrated" +
                " vibrate_ms=$vibrateMs")
        return SoundFeedbackResult(
            allOff = false,
            soundEnabled = soundOn,
            soundStarted = soundStarted,
            soundMuted = soundMuted,
            soundFailed = soundFailed,
            volume = volume,
            vibrateEnabled = vibrateOn,
            vibrated = vibrated,
            vibrateMs = vibrateMs
        )
    }

    private fun releaseTestTone() {
        activeBeep?.let { track ->
            activeBeep = null
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            } catch (ignored: Throwable) {
            }
            try {
                track.release()
            } catch (ignored: Throwable) {
            }
        }
        activeTone?.let { tone ->
            activeTone = null
            try {
                tone.release()
            } catch (ignored: Throwable) {
            }
        }
    }

    private fun playPcmBeep(volume: Int): Boolean {
        releaseTestTone()
        val sampleRate = 44100
        val durationMs = 140
        val count = sampleRate * durationMs / 1000
        val pcm = ShortArray(count)
        val amplitude = 0.58
        val fadeIn = 180
        val fadeOut = 1200
        for (i in 0 until count) {
            val envelope = minOf(1.0, minOf(i / fadeIn.toDouble(),
                (count - 1 - i) / fadeOut.toDouble())).coerceAtLeast(0.0)
            val wave = Math.sin(2.0 * Math.PI * 880.0 * i / sampleRate)
            pcm[i] = (wave * amplitude * envelope * Short.MAX_VALUE).toInt().toShort()
        }
        var track: AudioTrack? = null
        return try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                logger.event("sound.test.audio_track", "reason=not_initialized")
                track.release()
                false
            } else {
                val written = track.write(pcm, 0, pcm.size)
                if (written <= 0) {
                    logger.event("sound.test.audio_track", "reason=write_failed written=$written")
                    track.release()
                    false
                } else {
                    track.setVolume((volume / 100f).coerceIn(0.08f, 1f))
                    track.play()
                    val active = track
                    activeBeep = active
                    mainHandler.postDelayed({
                        if (activeBeep === active) {
                            activeBeep = null
                            try {
                                active.stop()
                            } catch (ignored: Throwable) {
                            }
                            try {
                                active.release()
                            } catch (ignored: Throwable) {
                            }
                        }
                    }, durationMs + 180L)
                    logger.event("sound.test.audio_track", "ok=true volume=$volume")
                    true
                }
            }
        } catch (ex: Throwable) {
            logger.event("sound.test.audio_track", "reason=exception")
            try {
                track?.release()
            } catch (ignored: Throwable) {
            }
            false
        }
    }

    private fun playToneFallback(volume: Int): Boolean {
        var tone: ToneGenerator? = null
        return try {
            tone = ToneGenerator(AudioManager.STREAM_MUSIC, volume.coerceIn(20, 100))
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 140)
            val active = tone
            activeTone = active
            mainHandler.postDelayed({
                if (activeTone === active) {
                    activeTone = null
                    try {
                        active.release()
                    } catch (ignored: Throwable) {
                    }
                }
            }, 320L)
            logger.event("sound.test.tone", "ok=true volume=$volume")
            true
        } catch (ex: Throwable) {
            logger.event("sound.test.tone", "reason=exception")
            try {
                tone?.release()
            } catch (ignored: Throwable) {
            }
            false
        }
    }

    private fun vibrateNow(ms: Int): Boolean {
        return try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                    ?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(
                    ms.coerceAtLeast(1).toLong(), VibrationEffect.DEFAULT_AMPLITUDE))
                true
            } else {
                logger.event("sound.test.vibrate", "reason=no_vibrator")
                false
            }
        } catch (ex: Exception) {
            logger.event("sound.test.vibrate", "reason=exception")
            false
        }
    }
}
