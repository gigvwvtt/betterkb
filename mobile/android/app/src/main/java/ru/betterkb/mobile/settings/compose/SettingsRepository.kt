package ru.betterkb.mobile.settings.compose

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import ru.betterkb.mobile.BetterKbService
import ru.betterkb.mobile.engine.DataProfile
import ru.betterkb.mobile.engine.Engine
import ru.betterkb.mobile.engine.EngineHolder
import ru.betterkb.mobile.logging.DebugLog
import ru.betterkb.mobile.logging.DebugLogShare
import ru.betterkb.mobile.logging.DebugMetrics
import ru.betterkb.mobile.theme.ThemeResolver
import ru.betterkb.mobile.theme.ThemeRoles
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

data class ImeChecks(val detectedEnabled: Boolean, val selected: Boolean)

/** Android boundary for the settings shell: prefs, engine, IME state and sound. */
class SettingsRepository(private val app: Application) {
    val prefs = SettingsPreferences(AndroidPrefsStore(app.getSharedPreferences(
        SettingsPreferences.PREFS, Context.MODE_PRIVATE)))

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeBeep: AudioTrack? = null
    private var activeTone: ToneGenerator? = null

    fun trace(event: String, fields: String = "") {
        if (!DebugLog.isEnabled()) return
        DebugMetrics.increment("settings.$event")
        val line = if (fields.isEmpty()) "ev=settings.$event" else "ev=settings.$event $fields"
        DebugLog.i(TAG, line)
    }

    fun engine(): Engine? {
        val ready = EngineHolder.peek()
        return if (ready != null && ready.isOpen()) ready else null
    }

    fun prewarm() = EngineHolder.prewarm(app)

    fun whenEngineReady(onReady: (Engine?) -> Unit) {
        EngineHolder.prewarm(app)
        EngineHolder.whenReady(app) { engine ->
            if (engine != null && engine.isOpen()) onReady(engine) else onReady(null)
        }
    }

    fun notifyService() = BetterKbService.notifySettingsChanged()

    fun notifyProfileChanged() = BetterKbService.notifyProfileChanged()

    fun activeResolution(): DataProfile.Resolution = EngineHolder.activeResolution(app)

    fun switchProfile(requested: String): DataProfile.Resolution =
        EngineHolder.switchProfile(app, requested)

    fun themeSpec(theme: Engine.Theme?): ThemeSpec {
        val t = theme ?: Engine.Theme()
        return ThemeSpec(
            key = t.key ?: "",
            name = t.name ?: "Fresh",
            dark = t.dark,
            bg1 = t.bg1,
            bg2 = t.bg2,
            keyBg = t.keyBg,
            keyFg = t.keyFg,
            buttonBg = t.buttonBg,
            actionBg = t.actionBg,
            actionFg = t.actionFg,
            spaceBg = t.spaceBg,
            suggestionFg = t.suggestionFg,
            swipe = t.swipe,
            companionIsDark = t.companionIsDark
        )
    }

    fun snapshotThemes(engine: Engine): List<ThemeChoiceUi> {
        val active = themeSpec(engine.theme())
        val choices = ArrayList<ThemeChoiceUi>()
        val raw = engine.themes()
        val hasSystem = raw.any { ThemeResolver.isSystem(it.key) }
        if (!hasSystem) {
            choices.add(ThemeChoiceUi(ThemeResolver.SYSTEM_KEY, true, active))
        }
        for (theme in raw) {
            val spec = themeSpec(theme)
            val system = ThemeResolver.isSystem(theme.key)
            choices.add(ThemeChoiceUi(theme.key, system, if (system) active else spec))
        }
        if (choices.isEmpty()) {
            choices.add(ThemeChoiceUi(active.key, false, active))
        }
        return choices
    }

    fun isNightMode(): Boolean = ThemeResolver.isNightMode(
        app.resources.configuration.uiMode)

    fun imeChecks(): ImeChecks {
        val pkg = app.packageName
        val serviceClass = BetterKbService::class.java.name
        var detected = false
        try {
            val imm = app.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            val installed: List<InputMethodInfo>? = imm?.enabledInputMethodList
            if (installed != null) {
                for (info in installed) {
                    if (isOurImeInfo(info, pkg, serviceClass)) {
                        detected = true
                        break
                    }
                }
            }
        } catch (ex: Exception) {
            trace("ime.enabled_list_failed", "reason=exception")
        }
        if (!detected) {
            try {
                val enabled = Settings.Secure.getString(app.contentResolver,
                    Settings.Secure.ENABLED_INPUT_METHODS)
                if (enabled != null) {
                    for (id in enabled.split(':')) {
                        if (ReadinessModel.matchesIme(pkg, serviceClass, id)) {
                            detected = true
                            break
                        }
                    }
                }
            } catch (ex: Exception) {
                trace("ime.enabled_secure_failed", "reason=exception")
            }
        }
        val selected = try {
            val current = Settings.Secure.getString(app.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD)
            ReadinessModel.matchesIme(pkg, serviceClass, current)
        } catch (ex: Exception) {
            trace("ime.current_failed", "reason=exception")
            false
        }
        return ImeChecks(detected, selected)
    }

    private fun isOurImeInfo(info: InputMethodInfo?, pkg: String, serviceClass: String): Boolean {
        if (info == null) return false
        if (pkg != info.packageName) return false
        val service = info.serviceName
        if (serviceClass == service) return true
        if (!service.isNullOrEmpty() && ReadinessModel.matchesIme(pkg, serviceClass, "$pkg/$service")) {
            return true
        }
        return ReadinessModel.matchesIme(pkg, serviceClass, info.id)
    }

    fun registerImeObserver(callback: () -> Unit): ContentObserver? {
        val observer = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                callback.invoke()
            }
        }
        return try {
            val resolver = app.contentResolver
            resolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_INPUT_METHODS),
                false, observer)
            resolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.DEFAULT_INPUT_METHOD),
                false, observer)
            observer
        } catch (ex: Exception) {
            trace("ime.observer_failed", "reason=exception")
            null
        }
    }

    fun unregisterImeObserver(observer: ContentObserver?) {
        if (observer == null) return
        try {
            app.contentResolver.unregisterContentObserver(observer)
        } catch (ignored: Exception) {
        }
    }

    fun readLicenseAsset(asset: String): String {
        if (asset.isEmpty()) return ""
        return try {
            app.assets.open(asset).use { input ->
                BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { reader ->
                    val out = StringBuilder()
                    var line: String? = reader.readLine()
                    while (line != null) {
                        out.append(line).append('\n')
                        line = reader.readLine()
                    }
                    out.toString()
                }
            }
        } catch (ex: Exception) {
            trace("license.read_failed", "asset=$asset")
            ""
        }
    }

    fun engineMetricsSnapshot(engine: Engine?): String = try {
        engine?.metricsSnapshot() ?: ""
    } catch (ex: Throwable) {
        ""
    }

    fun prepareShare(
        redact: Boolean,
        encrypt: Boolean,
        passphrase: CharArray?
    ): DebugLogShare.Result? = try {
        DebugLogShare.prepare(app, engineMetricsSnapshot(engine()), redact, encrypt, passphrase)
    } catch (ex: Throwable) {
        trace("share.error", "reason=exception")
        null
    } finally {
        if (passphrase != null) passphrase.fill('\u0000')
    }

    fun release() {
        releaseTestTone()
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
                trace("sound.test.audio_track", "reason=not_initialized")
                track.release()
                false
            } else {
                val written = track.write(pcm, 0, pcm.size)
                if (written <= 0) {
                    trace("sound.test.audio_track", "reason=write_failed written=$written")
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
                    trace("sound.test.audio_track", "ok=true volume=$volume")
                    true
                }
            }
        } catch (ex: Throwable) {
            trace("sound.test.audio_track", "reason=exception")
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
            trace("sound.test.tone", "ok=true volume=$volume")
            true
        } catch (ex: Throwable) {
            trace("sound.test.tone", "reason=exception")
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
                trace("sound.test.vibrate", "reason=no_vibrator")
                false
            }
        } catch (ex: Exception) {
            trace("sound.test.vibrate", "reason=exception")
            false
        }
    }

    fun runFeedbackTest(
        soundOn: Boolean,
        vibrateOn: Boolean,
        volume: Int,
        hapticTicks: Boolean,
        hapticDuration: Int
    ): SoundFeedbackResult {
        if (!soundOn && !vibrateOn) {
            trace("sound.test", "result=off sound_on=false vibrate_on=false reason=toggles_off")
            return SoundFeedbackResult(allOff = true, soundEnabled = false,
                vibrateEnabled = false, volume = volume)
        }
        var soundStarted = false
        var soundMuted = false
        var soundFailed = false
        var streamVolume = -1
        if (soundOn) {
            val audio = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audio != null) streamVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (volume <= 0) {
                soundStarted = false
            } else {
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
        trace("sound.test", "sound_on=$soundOn vibrate_on=$vibrateOn ms=$hapticDuration" +
            " volume=$volume stream_volume=$streamVolume sound_started=$soundStarted" +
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

    private class AndroidPrefsStore(private val prefs: SharedPreferences) : PrefsStore {
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
            prefs.getBoolean(key, defaultValue)

        override fun putBoolean(key: String, value: Boolean) {
            prefs.edit().putBoolean(key, value).apply()
        }

        override fun getInt(key: String, defaultValue: Int): Int = prefs.getInt(key, defaultValue)

        override fun putInt(key: String, value: Int) {
            prefs.edit().putInt(key, value).apply()
        }

        override fun getString(key: String, defaultValue: String?): String? =
            prefs.getString(key, defaultValue)

        override fun putString(key: String, value: String) {
            prefs.edit().putString(key, value).apply()
        }

        override fun putStringCommit(key: String, value: String) {
            prefs.edit().putString(key, value).commit()
        }

        override fun contains(key: String): Boolean = prefs.contains(key)
    }

    companion object {
        private const val TAG = "betterkb.settings"
    }
}
