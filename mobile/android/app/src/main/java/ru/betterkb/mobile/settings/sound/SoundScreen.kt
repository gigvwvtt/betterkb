package ru.betterkb.mobile.settings.sound

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.HapticSettings
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.CommitSlider
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.MutedPill
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SettingsButton
import ru.betterkb.mobile.settings.core.ui.SettingsScaffold
import ru.betterkb.mobile.settings.core.ui.SwitchRow
import kotlin.math.roundToInt

@Composable
fun SoundScreen(
    sound: SoundUiState,
    onAction: (SoundAction) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    SettingsScaffold(
        title = stringResource(R.string.variant_final_sound_title),
        onBack = onBack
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
                        onCheckedChange = { onAction(SoundAction.SetSoundEnabled(it)) }
                    )
                    HLine(Modifier.padding(start = 16.dp))
                    Column(
                        Modifier.fillMaxWidth()
                            .padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 8.dp)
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
                        CommitSlider(
                            value = sound.volume.toFloat(),
                            onCommit = { raw ->
                                val v = ((raw / 5f).roundToInt() * 5).coerceIn(0, 100)
                                onAction(SoundAction.SetSoundVolume(v))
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
                        onCheckedChange = { onAction(SoundAction.SetVibrateEnabled(it)) }
                    )
                    HLine(Modifier.padding(start = 16.dp))
                    SwitchRow(
                        title = stringResource(R.string.variant_final_haptic_ticks),
                        subtitle = stringResource(R.string.variant_final_haptic_ticks_sub),
                        checked = sound.hapticTicks,
                        onCheckedChange = { onAction(SoundAction.SetHapticTicks(it)) }
                    )
                    if (sound.hapticTicks) {
                        HLine(Modifier.padding(start = 16.dp))
                        Column(
                            Modifier.fillMaxWidth()
                                .padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 8.dp)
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
                            CommitSlider(
                                value = sound.hapticDuration.toFloat(),
                                onCommit = { raw ->
                                    val v = HapticSettings.clampDuration(raw.roundToInt())
                                    onAction(SoundAction.SetHapticDuration(v))
                                },
                                valueRange = HapticSettings.MIN_DURATION_MS.toFloat()..
                                    HapticSettings.MAX_DURATION_MS.toFloat(),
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
                    else SoundFormats.soundResultLine(context, result)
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
                        onClick = { onAction(SoundAction.RunSoundTest) }
                    )
                }
            }
        }
    }
}
