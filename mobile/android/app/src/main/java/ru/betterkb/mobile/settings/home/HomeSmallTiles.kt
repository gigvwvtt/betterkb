package ru.betterkb.mobile.settings.home

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import ru.betterkb.mobile.settings.sound.SoundFormats
import kotlin.math.max
import kotlin.math.roundToInt

private val SOUND_BARS = listOf(
    0.5f, 0.72f, 0.95f, 0.62f, 0.82f, 1f,
    0.56f, 0.78f, 0.9f, 0.66f, 0.8f, 0.52f
)

@Composable
internal fun TypingTile(
    palette: TilePalette,
    context: Context,
    preset: String?,
    card: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier.fillMaxHeight().heightIn(min = 196.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(palette.fill))
            .border(1.dp, Color(palette.border), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 15.dp)
    ) {
        Column(Modifier.fillMaxHeight()) {
            AppText(
                stringResource(R.string.variant_final_home_tile_typing_tag),
                color = Color(palette.accent), size = 9.5.sp, weight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            )
            Spacer(Modifier.height(8.dp))
            AppText(
                stringResource(R.string.variant_final_home_tile_typing_title),
                color = Color(palette.ink), size = 17.sp, weight = FontWeight.Bold, maxLines = 2
            )
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(Color(card))
                    .border(1.dp, Color(palette.border), RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 7.dp)
            ) {
                AppText(
                    stringResource(R.string.variant_final_home_tile_typing_sample),
                    color = Color(palette.muted), size = 11.5.sp, lineHeight = 13.sp,
                    maxLines = 3
                )
            }
            Spacer(Modifier.height(8.dp))
            AppText(
                typingSummary(context, preset),
                color = Color(palette.muted), size = 11.5.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    stringResource(R.string.variant_final_home_tile_typing_go),
                    color = Color(palette.ink), size = 11.5.sp, weight = FontWeight.Bold,
                    lineHeight = 12.sp, maxLines = 2, modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(5.dp))
                AppText("→", color = Color(palette.ink), size = 12.5.sp, weight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun SoundTile(
    palette: TilePalette,
    summary: HomeSummary,
    context: Context,
    card: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier.fillMaxHeight().heightIn(min = 196.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(palette.fill))
            .border(1.dp, Color(palette.border), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 15.dp)
    ) {
        Column(Modifier.fillMaxHeight()) {
            AppText(
                stringResource(R.string.variant_final_home_tile_sound_tag),
                color = Color(palette.accent), size = 9.5.sp, weight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            )
            Spacer(Modifier.height(8.dp))
            AppText(
                stringResource(R.string.variant_final_home_tile_sound_title),
                color = Color(palette.ink), size = 17.sp, weight = FontWeight.Bold, maxLines = 2
            )
            Spacer(Modifier.height(10.dp))
            val level = if (summary.soundEnabled)
                max(18, summary.soundVolume) / 100f else 0.22f
            Row(
                modifier = Modifier.height(34.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SOUND_BARS.forEach { base ->
                    val barHeight = max(8, (base * level * 32f).roundToInt())
                    Box(
                        Modifier.width(4.dp).height(barHeight.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (summary.soundEnabled) Color(palette.accent)
                                else Color(palette.accent).copy(alpha = 0.33f)
                            )
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            AppText(
                SoundFormats.soundTileSummary(
                    context,
                    summary.soundEnabled,
                    summary.vibrateEnabled,
                    summary.soundVolume,
                    summary.hapticTicks,
                    summary.hapticDuration
                ),
                color = Color(palette.muted), size = 11.sp, maxLines = 2, lineHeight = 13.sp
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    stringResource(R.string.variant_final_home_tile_sound_go),
                    color = Color(palette.ink), size = 11.5.sp, weight = FontWeight.Bold,
                    lineHeight = 12.sp, maxLines = 2, modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(5.dp))
                AppText("→", color = Color(palette.ink), size = 12.5.sp, weight = FontWeight.Bold)
            }
        }
    }
}

private fun typingSummary(context: Context, preset: String?): String {
    if (preset == null) return context.getString(R.string.variant_final_pill_preset_custom)
    return context.getString(SettingsLabels.presetNameRes(preset))
}
