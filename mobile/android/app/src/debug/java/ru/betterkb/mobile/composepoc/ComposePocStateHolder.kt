package ru.betterkb.mobile.composepoc

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ru.betterkb.mobile.BetterKbService
import ru.betterkb.mobile.R
import ru.betterkb.mobile.engine.Engine
import ru.betterkb.mobile.engine.EngineHolder
import ru.betterkb.mobile.logging.DebugLog
import ru.betterkb.mobile.logging.DebugMetrics
import ru.betterkb.mobile.settings.TuningSettings
import ru.betterkb.mobile.theme.ThemeResolver
import ru.betterkb.mobile.ui.KeyHints
import ru.betterkb.mobile.ui.KeyboardSize

internal data class PocThemeOption(
    val key: String,
    val name: String,
    val colors: PocThemeColors,
)

internal data class PocPreviewKey(
    val label: String,
    val hint: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val kind: Int,
)

internal data class PocUiState(
    val loading: Boolean = true,
    val error: Boolean = false,
    val categories: List<PocCategory> = emptyList(),
    val requestedTheme: String = "fresh",
    val themeKey: String = "fresh",
    val themeName: String = "Fresh",
    val themeColors: PocThemeColors = PocThemeMapper.defaultColors(),
    val themeOptions: List<PocThemeOption> = emptyList(),
    val settings: Map<String, Boolean> = emptyMap(),
    val prefsFlags: Map<String, Boolean> = emptyMap(),
    val incognito: Boolean = false,
    val phonetic: Boolean = false,
    val language: String = "ru",
    val preset: String? = null,
    val soundVolume: Int = 60,
    val keyboardSizeIndex: Int = 3,
    val previewKeys: List<PocPreviewKey> = emptyList(),
    val layoutWidth: Float = 1000f,
    val layoutHeight: Float = 480f,
    val candidates: List<String> = emptyList(),
)

internal class ComposePocStateHolder(
    context: Context,
    private val startNs: Long,
) {
    private val appContext = context.applicationContext ?: context
    private val prefs = appContext.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
    private val catalog = PocCatalog.build(appContext)
    private val _state = MutableStateFlow(PocUiState(categories = catalog))
    val state: StateFlow<PocUiState> = _state.asStateFlow()
    private var engine: Engine? = null
    private var started = false
    private var firstFrameRecorded = false
    private var contentFrameRecorded = false
    private var nightMode = ThemeResolver.isNightMode(
        appContext.resources.configuration.uiMode,
    )

    fun startEngine() {
        if (started) return
        started = true
        EngineHolder.whenReady(appContext) { ready -> attachEngine(ready) }
    }

    private fun attachEngine(ready: Engine?) {
        if (ready == null || !ready.isOpen()) {
            _state.update { it.copy(loading = false, error = true) }
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("compose.poc.engine_error")
                DebugLog.w(TAG, "ev=compose.poc.engine_error")
            }
            return
        }
        engine = ready
        val readyMs = elapsedMs()
        if (DebugLog.isEnabled()) {
            DebugMetrics.observe("compose.poc.engine_ready_ms", readyMs)
            DebugLog.i(TAG, "ev=compose.poc.engine_ready ms=$readyMs")
        }
        refreshSnapshot(applyRequestedTheme = true)
    }

    fun syncNightMode(night: Boolean) {
        if (nightMode == night) return
        nightMode = night
        val e = engine ?: return
        val requested = prefs.getString(PocKeys.THEME, "").orEmpty().ifEmpty { "fresh" }
        if (ThemeResolver.isSystem(requested)) {
            val target = ThemeResolver.resolveSystemKey(night)
            if (e.theme().key != target) {
                val ok = e.setTheme(target)
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("compose.poc.theme.system")
                    DebugLog.i(TAG, "ev=compose.poc.theme.system resolved=$target ok=$ok")
                }
            }
        }
        refreshSnapshot(applyRequestedTheme = false)
    }

    fun setTheme(key: String): String? {
        val e = engine ?: return null
        val old = e.theme().key
        val resolved = ThemeResolver.resolveRequestedKey(key, nightMode)
        val ok = e.setTheme(resolved)
        if (!ok) {
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("compose.poc.theme.failed")
                DebugLog.w(TAG, "ev=compose.poc.theme key=$key ok=false")
            }
            return appContext.getString(R.string.compose_poc_setting_failed, key)
        }
        val stored = if (ThemeResolver.isSystem(key)) ThemeResolver.SYSTEM_KEY else e.theme().key
        prefs.edit().putString(PocKeys.THEME, stored).apply()
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("compose.poc.theme.change")
            DebugLog.i(TAG, "ev=compose.poc.theme key=$stored resolved=${e.theme().key} from=$old")
        }
        BetterKbService.notifySettingsChanged()
        refreshSnapshot(applyRequestedTheme = false)
        return appContext.getString(
            R.string.compose_poc_theme_applied,
            e.theme().name.orEmpty().ifBlank { e.theme().key },
        )
    }

    fun setSwitch(row: PocRow, on: Boolean): String? {
        val e = engine ?: return null
        when (row.kind) {
            PocRowKind.ENGINE -> {
                val ok = e.setSetting(row.key, on)
                if (!ok) return settingFailed(row)
                e.flushState()
                logSetting(row.key, on)
                BetterKbService.notifySettingsChanged()
                applySwitchState(row, on)
            }
            PocRowKind.PREF -> {
                prefs.edit().putBoolean(row.key, on).apply()
                logSetting(row.key, on)
                BetterKbService.notifySettingsChanged()
                applySwitchState(row, on)
            }
            PocRowKind.INCOGNITO -> {
                val ok = e.setIncognito(on)
                if (!ok) return settingFailed(row)
                e.flushState()
                logSetting(row.key, on)
                BetterKbService.notifySettingsChanged()
                applySwitchState(row, on)
                return appContext.getString(
                    if (on) R.string.feedback_incognito_on else R.string.feedback_incognito_off,
                )
            }
            PocRowKind.PHONETIC -> {
                val ok = e.setPhonetic(on)
                if (!ok) return settingFailed(row)
                e.flushState()
                logSetting(row.key, on)
                BetterKbService.notifySettingsChanged()
                applySwitchState(row, on)
            }
            else -> return null
        }
        return null
    }

    fun setLanguage(code: String) {
        val e = engine ?: return
        if (code == e.lang()) return
        val ok = e.setLanguage(code)
        if (!ok) {
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("compose.poc.language.failed")
                DebugLog.w(TAG, "ev=compose.poc.language code=$code ok=false")
            }
            return
        }
        prefs.edit().putString("language", code).apply()
        e.flushState()
        logSetting("language", code == "ru")
        BetterKbService.notifySettingsChanged()
        refreshSnapshot(applyRequestedTheme = false)
    }

    fun applyPreset(id: String): String? {
        val e = engine ?: return null
        val result = e.applyTuningPreset(id)
        e.flushState()
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("compose.poc.preset.apply")
            if (result.unknown) DebugMetrics.increment("compose.poc.preset.unknown")
            if (result.failed.isNotEmpty()) DebugMetrics.increment("compose.poc.preset.failed")
            DebugLog.i(TAG,
                "ev=compose.poc.preset id=$id unknown=${result.unknown} failed=${result.failed.size}")
        }
        BetterKbService.notifySettingsChanged()
        refreshSnapshot(applyRequestedTheme = false)
        return when {
            result.unknown -> appContext.getString(R.string.tuning_preset_unknown, id)
            result.failed.isNotEmpty() -> appContext.getString(
                R.string.tuning_apply_failed,
                result.failed.joinToString(", "),
            )
            else -> appContext.getString(R.string.tuning_preset_applied, presetName(id))
        }
    }

    fun resetTuning(): String? {
        val e = engine ?: return null
        val result = e.resetTuning()
        e.flushState()
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("compose.poc.tuning.reset")
            if (result.failed.isNotEmpty()) {
                DebugMetrics.increment("compose.poc.tuning.reset.failed")
            }
            DebugLog.i(TAG, "ev=compose.poc.tuning.reset failed=${result.failed.size}")
        }
        BetterKbService.notifySettingsChanged()
        refreshSnapshot(applyRequestedTheme = false)
        return if (result.failed.isNotEmpty()) {
            appContext.getString(R.string.tuning_apply_failed, result.failed.joinToString(", "))
        } else {
            appContext.getString(R.string.tuning_reset_done)
        }
    }

    fun updateSoundVolume(value: Int) {
        _state.update { it.copy(soundVolume = value.coerceIn(0, 100)) }
    }

    fun commitSoundVolume() {
        val value = _state.value.soundVolume
        prefs.edit().putInt(PocKeys.SOUND_VOLUME, value).apply()
        if (DebugLog.isEnabled()) {
            DebugMetrics.observe("compose.poc.sound_volume", value.toLong())
            DebugLog.i(TAG, "ev=compose.poc.slider key=sound_volume value=$value")
        }
        BetterKbService.notifySettingsChanged()
    }

    fun updateKeyboardSizeIndex(index: Int) {
        val clamped = index.coerceIn(0, KeyboardSize.KEYS.size - 1)
        _state.update { it.copy(keyboardSizeIndex = clamped) }
    }

    fun commitKeyboardSize() {
        val index = _state.value.keyboardSizeIndex.coerceIn(0, KeyboardSize.KEYS.size - 1)
        val value = KeyboardSize.KEYS[index]
        prefs.edit().putString(PocKeys.KEYBOARD_SIZE, value).apply()
        if (DebugLog.isEnabled()) {
            DebugMetrics.observe("compose.poc.keyboard_size_index", index.toLong())
            DebugLog.i(TAG, "ev=compose.poc.slider key=keyboard_size value=$value")
        }
        BetterKbService.notifySettingsChanged()
    }

    fun recordFirstFrame() {
        if (firstFrameRecorded) return
        firstFrameRecorded = true
        val ms = elapsedMs()
        if (DebugLog.isEnabled()) {
            DebugMetrics.observe("compose.poc.first_frame_ms", ms)
            DebugLog.i(TAG, "ev=compose.poc.first_frame ms=$ms")
        }
    }

    fun recordContentFrame() {
        if (contentFrameRecorded) return
        contentFrameRecorded = true
        val ms = elapsedMs()
        if (DebugLog.isEnabled()) {
            DebugMetrics.observe("compose.poc.content_frame_ms", ms)
            DebugLog.i(TAG, "ev=compose.poc.content_frame ms=$ms")
        }
    }

    fun logSearch(queryLength: Int, matches: Int) {
        if (!DebugLog.isEnabled()) return
        DebugMetrics.observe("compose.poc.search.query_len", queryLength.toLong())
        DebugMetrics.observe("compose.poc.search.matches", matches.toLong())
        DebugLog.i(TAG, "ev=compose.poc.search len=$queryLength matches=$matches")
    }

    fun logSheet(open: Boolean) {
        if (!DebugLog.isEnabled()) return
        if (open) {
            DebugMetrics.increment("compose.poc.sheet.open")
        } else {
            DebugMetrics.increment("compose.poc.sheet.close")
        }
        DebugLog.i(TAG, "ev=compose.poc.sheet open=$open")
    }

    fun onPause() {
        val e = engine ?: return
        e.flushState()
        BetterKbService.notifySettingsChanged()
    }

    fun close() {
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("compose.poc.close")
            DebugLog.i(TAG, "ev=compose.poc.stop")
        }
    }

    private fun refreshSnapshot(applyRequestedTheme: Boolean) {
        val e = engine ?: return
        val rawTheme = prefs.getString(PocKeys.THEME, "").orEmpty()
        val requested = rawTheme.ifEmpty { "fresh" }
        if (rawTheme.isEmpty()) prefs.edit().putString(PocKeys.THEME, "fresh").apply()
        if (applyRequestedTheme) {
            val resolved = ThemeResolver.resolveRequestedKey(requested, nightMode)
            if (e.theme().key != resolved) {
                if (!e.setTheme(resolved)) e.setTheme("fresh")
            }
        }
        val settings = linkedMapOf<String, Boolean>().apply { putAll(e.settings()) }
        val active = e.theme()
        val layout = e.layout()
        val boolPreset = TuningSettings.detectPreset(settings)
        val calibrationPreset = e.tuningPreset()
        val preset = if (boolPreset != null && boolPreset == calibrationPreset) boolPreset else null
        val flags = mapOf(
            PocKeys.SOUND to prefs.getBoolean(PocKeys.SOUND, true),
            PocKeys.VIBRATE to prefs.getBoolean(PocKeys.VIBRATE, true),
            PocKeys.TRANSPARENT_KEYS to prefs.getBoolean(PocKeys.TRANSPARENT_KEYS, false),
            PocKeys.KEY_HINTS to KeyHints.normalize(
                prefs.getBoolean(PocKeys.KEY_HINTS, KeyHints.DEFAULT),
            ),
            PocKeys.BOXED_KEYS to prefs.getBoolean(PocKeys.BOXED_KEYS, false),
        )
        val previewKeys = layout.keys.map { key ->
            PocPreviewKey(
                label = key.label.orEmpty(),
                hint = key.hint.orEmpty(),
                x = key.x,
                y = key.y,
                w = key.w,
                h = key.h,
                kind = key.kind,
            )
        }
        _state.value = PocUiState(
            loading = false,
            error = false,
            categories = catalog,
            requestedTheme = requested,
            themeKey = active.key,
            themeName = active.name.orEmpty().ifBlank { active.key },
            themeColors = PocThemeMapper.colors(active),
            themeOptions = buildThemeOptions(e.themes().toList(), active),
            settings = settings,
            prefsFlags = flags,
            incognito = e.incognito(),
            phonetic = e.phonetic(),
            language = e.lang(),
            preset = preset,
            soundVolume = prefs.getInt(PocKeys.SOUND_VOLUME, 60).coerceIn(0, 100),
            keyboardSizeIndex = KeyboardSize.index(prefs.getString(PocKeys.KEYBOARD_SIZE, "M")),
            previewKeys = previewKeys,
            layoutWidth = layout.width,
            layoutHeight = layout.height,
            candidates = e.candidates().take(3),
        )
    }

    private fun buildThemeOptions(
        themes: List<Engine.Theme>,
        active: Engine.Theme,
    ): List<PocThemeOption> {
        val options = ArrayList<PocThemeOption>()
        val systemResolved = ThemeResolver.resolveSystemKey(nightMode)
        val systemTheme = themes.firstOrNull { it.key == systemResolved }
            ?: themes.firstOrNull { it.key == "fresh" }
            ?: active
        options.add(
            PocThemeOption(
                key = "system",
                name = appContext.getString(R.string.theme_system_name),
                colors = PocThemeMapper.colors(systemTheme),
            ),
        )
        for (theme in themes) {
            if (theme.key.isEmpty() || theme.key == "system") continue
            options.add(
                PocThemeOption(
                    key = theme.key,
                    name = theme.name.orEmpty().ifBlank { theme.key },
                    colors = PocThemeMapper.colors(theme),
                ),
            )
        }
        if (options.size == 1) {
            options.add(
                PocThemeOption(
                    key = active.key.orEmpty().ifBlank { "fresh" },
                    name = active.name.orEmpty().ifBlank { active.key.orEmpty().ifBlank { "Fresh" } },
                    colors = PocThemeMapper.colors(active),
                ),
            )
        }
        return options
    }

    private fun applySwitchState(row: PocRow, on: Boolean) {
        val calibrationPreset = engine?.tuningPreset()
        _state.update { current ->
            val settings = if (row.kind == PocRowKind.ENGINE) {
                current.settings + (row.key to on)
            } else {
                current.settings
            }
            val flags = if (row.kind == PocRowKind.PREF) {
                current.prefsFlags + (row.key to on)
            } else {
                current.prefsFlags
            }
            val boolPreset = TuningSettings.detectPreset(settings)
            val preset = if (boolPreset != null && boolPreset == calibrationPreset) {
                boolPreset
            } else {
                null
            }
            current.copy(
                settings = settings,
                prefsFlags = flags,
                incognito = if (row.kind == PocRowKind.INCOGNITO) on else current.incognito,
                phonetic = if (row.kind == PocRowKind.PHONETIC) on else current.phonetic,
                preset = preset,
            )
        }
    }

    private fun settingFailed(row: PocRow): String {
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("compose.poc.setting.failed")
            DebugLog.w(TAG, "ev=compose.poc.setting key=${row.key} ok=false")
        }
        return appContext.getString(R.string.compose_poc_setting_failed, row.title)
    }

    private fun logSetting(key: String, value: Boolean) {
        if (!DebugLog.isEnabled()) return
        DebugMetrics.increment("compose.poc.setting.change")
        DebugLog.i(TAG, "ev=compose.poc.setting key=$key value=$value")
    }

    private fun presetName(id: String): String {
        val res = when (id) {
            TuningSettings.PRESET_STRICT -> R.string.tuning_preset_strict
            TuningSettings.PRESET_RELAXED -> R.string.tuning_preset_relaxed
            else -> R.string.tuning_preset_balanced
        }
        return appContext.getString(res)
    }

    private fun elapsedMs(): Long = (System.nanoTime() - startNs) / 1_000_000L

    companion object {
        const val TAG = "betterkb.compose"
    }
}
