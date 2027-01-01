package ru.betterkb.mobile.settings.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.HapticSettings
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SoundScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val sound = state.sound
    SettingsScaffold(
        title = stringResource(R.string.variant_final_sound_title),
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 28.dp)
        ) {
            SectionTitle(stringResource(R.string.variant_final_sound_section))
            AppCard {
                Column(Modifier.padding(vertical = 4.dp)) {
                    SwitchRow(
                        title = stringResource(R.string.variant_final_sound_enabled),
                        subtitle = stringResource(R.string.variant_final_sound_enabled_sub),
                        checked = sound.soundEnabled,
                        onCheckedChange = { onIntent(SettingsIntent.SetSoundEnabled(it)) }
                    )
                    HLine(Modifier.padding(start = 16.dp))
                    Column(
                        Modifier.fillMaxWidth().padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppText(
                                stringResource(R.string.variant_final_sound_volume),
                                size = 15.5.sp, weight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            MutedPill(
                                stringResource(R.string.variant_final_sound_volume_value, sound.volume),
                                Color(p.cardSoft), Color(p.ink)
                            )
                        }
                        AppSlider(
                            value = sound.volume.toFloat(),
                            onValueChange = { raw ->
                                val v = ((raw / 5f).roundToInt() * 5).coerceIn(0, 100)
                                if (v != sound.volume) onIntent(SettingsIntent.SetSoundVolume(v))
                            },
                            valueRange = 0f..100f,
                            enabled = sound.soundEnabled,
                            modifier = Modifier.fillMaxWidth()
                                .alpha(if (sound.soundEnabled) 1f else 0.45f)
                        )
                    }
                }
            }

            SectionTitle(stringResource(R.string.variant_final_vibration_section))
            AppCard {
                Column(Modifier.padding(vertical = 4.dp)) {
                    SwitchRow(
                        title = stringResource(R.string.variant_final_vibrate_enabled),
                        subtitle = stringResource(R.string.variant_final_vibrate_enabled_sub),
                        checked = sound.vibrateEnabled,
                        onCheckedChange = { onIntent(SettingsIntent.SetVibrateEnabled(it)) }
                    )
                    HLine(Modifier.padding(start = 16.dp))
                    SwitchRow(
                        title = stringResource(R.string.variant_final_haptic_ticks),
                        subtitle = stringResource(R.string.variant_final_haptic_ticks_sub),
                        checked = sound.hapticTicks,
                        onCheckedChange = {
                            onIntent(SettingsIntent.ToggleSetting("flag_haptic_ticks", it))
                        }
                    )
                    if (sound.hapticTicks) {
                        HLine(Modifier.padding(start = 16.dp))
                        Column(
                            Modifier.fillMaxWidth().padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppText(
                                    stringResource(R.string.variant_final_haptic_duration),
                                    size = 15.5.sp, weight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                MutedPill(
                                    stringResource(R.string.variant_final_haptic_duration_value,
                                        sound.hapticDuration),
                                    Color(p.cardSoft), Color(p.ink)
                                )
                            }
                            AppSlider(
                                value = sound.hapticDuration.toFloat(),
                                onValueChange = { raw ->
                                    val v = HapticSettings.clampDuration(raw.roundToInt())
                                    if (v != sound.hapticDuration) {
                                        onIntent(SettingsIntent.SetHapticDuration(v))
                                    }
                                },
                                valueRange = HapticSettings.MIN_DURATION_MS.toFloat()..HapticSettings.MAX_DURATION_MS.toFloat(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            SectionTitle(stringResource(R.string.variant_final_sound_test_section))
            AppCard {
                Column(Modifier.padding(16.dp)) {
                    AppText(
                        stringResource(R.string.variant_final_sound_test_title),
                        size = 16.sp, weight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(3.dp))
                    AppText(
                        stringResource(R.string.variant_final_sound_test_sub),
                        size = 12.5.sp, color = Color(p.muted)
                    )
                    Spacer(Modifier.height(10.dp))
                    val result = sound.testResult
                    val resultText = if (result == null)
                        stringResource(R.string.variant_final_sound_test_idle)
                    else SettingsFormat.soundResultLine(context, result)
                    val active = result != null && !result.allOff &&
                        (result.soundStarted || result.vibrated ||
                            (result.soundEnabled && result.volume <= 0))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(Color(p.cardSoft))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        AppText(
                            resultText,
                            size = 13.sp,
                            color = if (active) Color(p.ink) else Color(p.muted)
                        )
                    }
                    SettingsButton(
                        text = stringResource(R.string.variant_final_sound_test_button),
                        style = AppButtonStyle.PRIMARY,
                        minHeight = 48.dp,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        onClick = { onIntent(SettingsIntent.RunSoundTest) }
                    )
                }
            }
        }
    }
}

@Composable
fun LanguageScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val language = state.language
    SettingsScaffold(
        title = stringResource(R.string.variant_final_language_title),
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 28.dp)
        ) {
            SectionTitle(stringResource(R.string.variant_final_lang_section))
            AppCard {
                Column(Modifier.padding(vertical = 2.dp)) {
                    val languages = language.languages
                    languages.forEachIndexed { index, code ->
                        val selected = code.equals(language.lang, ignoreCase = true)
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp)
                                .clickable { onIntent(SettingsIntent.SelectLanguage(code)) }
                                .padding(start = 16.dp, top = 12.dp, end = 10.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                AppText(
                                    SettingsFormat.languageTitle(context, code),
                                    size = 15.5.sp, weight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(2.dp))
                                AppText(
                                    SettingsFormat.languageSubtitle(context, code),
                                    size = 12.sp, color = Color(p.muted)
                                )
                            }
                            Box(
                                Modifier.size(24.dp).clip(CircleShape)
                                    .border(2.dp, if (selected) Color(p.accent)
                                    else Color(p.lineStrong), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        Modifier.size(12.dp).clip(CircleShape)
                                            .background(Color(p.accent))
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                        }
                        if (index < languages.size - 1) {
                            HLine(Modifier.padding(start = 16.dp))
                        }
                    }
                }
            }

            AppCard(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    SwitchRow(
                        title = stringResource(R.string.variant_final_phonetic),
                        subtitle = stringResource(R.string.variant_final_phonetic_sub),
                        checked = language.phonetic,
                        onCheckedChange = { onIntent(SettingsIntent.SetPhonetic(it)) }
                    )
                }
            }

            SectionTitle(stringResource(R.string.variant_final_layout_section))
            val code = language.lang.lowercase(Locale.ROOT)
            val langLabel = when (code) {
                "en" -> stringResource(R.string.variant_final_lang_en)
                "ru" -> stringResource(R.string.variant_final_lang_ru)
                else -> code.uppercase(Locale.ROOT)
            }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 60.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(p.cardSoft))
                    .border(1.dp, Color(p.line), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                AppText(
                    stringResource(R.string.variant_final_layout_current,
                        language.layoutKey, langLabel),
                    size = 14.sp, color = Color(p.ink)
                )
            }
            AppText(
                stringResource(R.string.variant_final_layout_hint),
                color = Color(p.muted), size = 12.sp, modifier = Modifier.padding(top = 6.dp)
            )

            AppCard(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 14.dp)) {
                    AppText(
                        stringResource(R.string.variant_final_one_handed),
                        size = 15.5.sp, weight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    AppText(
                        stringResource(R.string.variant_final_one_handed_sub),
                        size = 12.5.sp, color = Color(p.muted)
                    )
                    Spacer(Modifier.height(10.dp))
                    val sideIndex = when (language.oneHandedSide) {
                        "left" -> 1
                        "right" -> 2
                        else -> 0
                    }
                    SegmentedControl(
                        options = listOf(
                            stringResource(R.string.variant_final_one_handed_full),
                            stringResource(R.string.variant_final_one_handed_left),
                            stringResource(R.string.variant_final_one_handed_right)
                        ),
                        selectedIndex = sideIndex,
                        onSelect = { index ->
                            val value = when (index) {
                                1 -> "left"
                                2 -> "right"
                                else -> "off"
                            }
                            onIntent(SettingsIntent.SetOneHandedSide(value))
                        }
                    )
                }
            }
        }
    }
}
