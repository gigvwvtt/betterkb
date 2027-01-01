package ru.betterkb.mobile.settings.home

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import ru.betterkb.mobile.settings.appearance.AppearanceStateHolder
import ru.betterkb.mobile.settings.appearance.ThemeSpec
import ru.betterkb.mobile.settings.dictionary.DictionaryStateHolder
import ru.betterkb.mobile.settings.language.LanguageStateHolder
import ru.betterkb.mobile.settings.quick.QuickStateHolder
import ru.betterkb.mobile.settings.sound.SoundStateHolder
import ru.betterkb.mobile.settings.tuning.TuningStateHolder

/** Stable summary slice consumed by the three home cards and secondary menu. */
@Immutable
data class HomeSummary(
    val debug: Boolean = false,
    val engineTheme: ThemeSpec = ThemeSpec(),
    val storedTheme: String = "",
    val appearanceSize: String = "M",
    val transparentKeys: Boolean = false,
    val typingPreset: String? = null,
    val soundEnabled: Boolean = true,
    val soundVolume: Int = 60,
    val vibrateEnabled: Boolean = true,
    val hapticTicks: Boolean = false,
    val hapticDuration: Int = 25,
    val languageCode: String = "ru",
    val phonetic: Boolean = false,
    val dictUserCount: Int = 0,
    val dictBlockedCount: Int = 0,
    val swipeTyping: Boolean = false,
    val quickActiveCount: Int = 0
)

/** Combines only the summary fields so test typing never recomposes home cards. */
class HomeSummaryProvider(
    private val scope: CoroutineScope,
    appearance: AppearanceStateHolder,
    tuning: TuningStateHolder,
    sound: SoundStateHolder,
    language: LanguageStateHolder,
    dictionary: DictionaryStateHolder,
    quick: QuickStateHolder,
    private val debug: Boolean
) {
    private val initial = build(
        appearance.state.value.theme,
        appearance.state.value.storedTheme,
        appearance.state.value.size,
        appearance.state.value.transparent,
        tuning.state.value,
        sound.state.value,
        language.state.value,
        dictionary.state.value
    ).copy(quickActiveCount = quick.state.value.active.size)

    val summary: StateFlow<HomeSummary> = combine(
        appearance.state,
        tuning.state,
        sound.state,
        language.state,
        dictionary.state
    ) { a, t, s, l, d ->
        build(
            a.theme, a.storedTheme, a.size, a.transparent,
            t, s, l, d
        )
    }.distinctUntilChanged().let { base ->
        combine(base, quick.state) { value, q ->
            value.copy(quickActiveCount = q.active.size)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, initial)
    }

    private fun build(
        theme: ThemeSpec,
        storedTheme: String,
        size: String,
        transparent: Boolean,
        tuning: ru.betterkb.mobile.settings.tuning.TuningUiState,
        sound: ru.betterkb.mobile.settings.sound.SoundUiState,
        language: ru.betterkb.mobile.settings.language.LanguageUiState,
        dictionary: ru.betterkb.mobile.settings.dictionary.DictionaryUiState
    ): HomeSummary = HomeSummary(
        debug = debug,
        engineTheme = theme,
        storedTheme = storedTheme,
        appearanceSize = size,
        transparentKeys = transparent,
        typingPreset = tuning.combinedPreset(),
        soundEnabled = sound.soundEnabled,
        soundVolume = sound.volume,
        vibrateEnabled = sound.vibrateEnabled,
        hapticTicks = sound.hapticTicks,
        hapticDuration = sound.hapticDuration,
        languageCode = language.lang,
        phonetic = language.phonetic,
        dictUserCount = dictionary.counts.getOrElse(0) { 0 },
        dictBlockedCount = dictionary.counts.getOrElse(1) { 0 },
        swipeTyping = tuning.flag("swipe_typing")
    )
}
