package ru.betterkb.mobile.settings.home

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.appearance.AppearanceFormat
import ru.betterkb.mobile.settings.appearance.SettingsPalette
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.MiniKeyboard
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import ru.betterkb.mobile.settings.sound.SoundFormats
import ru.betterkb.mobile.theme.ThemeResolver
import ru.betterkb.mobile.theme.ThemeRoles
import kotlin.math.max
import kotlin.math.roundToInt

data class TilePalette(
    val fill: Int,
    val border: Int,
    val ink: Int,
    val muted: Int,
    val accent: Int
)

private fun tilePalette(
    card: Int,
    seed: Int,
    dark: Boolean,
    ink: Int,
    muted: Int
): TilePalette {
    val fill = ThemeRoles.blendColor(card, seed, if (dark) 0.20f else 0.13f)
    val border = ThemeRoles.blendColor(fill, seed, if (dark) 0.42f else 0.30f)
    return TilePalette(
        fill = fill,
        border = border,
        ink = SettingsPalette.readableColor(fill, ink, ink, 7.0),
        muted = SettingsPalette.readableColor(fill, muted, ink, 4.5),
        accent = SettingsPalette.readableColor(fill, seed, ink, 4.5)
    )
}

@Composable
fun PrimaryTiles(
    summary: HomeSummary,
    onNavigate: (SettingsScreen, String?) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val theme = summary.engineTheme
    val dark = p.dark
    val look = remember(p.card, p.teal, dark, p.ink, p.muted) {
        tilePalette(p.card, p.teal, dark, p.ink, p.muted)
    }
    val typingSeed = if (dark) 0xFFE0A080.toInt() else 0xFFB56245.toInt()
    val typing = remember(p.card, dark, p.ink, p.muted) {
        tilePalette(p.card, typingSeed, dark, p.ink, p.muted)
    }
    val soundSeed = if (dark) 0xFF9BB6FF.toInt() else 0xFF4F73C7.toInt()
    val sound = remember(p.card, dark, p.ink, p.muted) {
        tilePalette(p.card, soundSeed, dark, p.ink, p.muted)
    }
    val themeSurface = remember(theme, dark) {
        ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark)
    }
    val themeName = if (ThemeResolver.isSystem(summary.storedTheme))
        stringResource(R.string.variant_final_theme_system)
    else AppearanceFormat.themeDisplayName(context, theme)
    val sizeShort = stringResource(AppearanceFormat.sizeShortRes(summary.appearanceSize))
    val transparentSuffix = if (summary.transparentKeys)
        stringResource(R.string.variant_final_home_look_transparent) else ""
    val lookSummary = stringResource(R.string.variant_final_home_look_summary,
        themeName, sizeShort, transparentSuffix)

    LookTile(
        palette = look,
        summary = lookSummary,
        themeSurface = themeSurface,
        theme = theme,
        onClick = { onNavigate(SettingsScreen.APPEARANCE, null) }
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        TypingTile(
            palette = typing,
            context = context,
            preset = summary.typingPreset,
            card = p.card,
            modifier = Modifier.weight(1f),
            onClick = { onNavigate(SettingsScreen.TEXT, null) }
        )
        SoundTile(
            palette = sound,
            summary = summary,
            context = context,
            card = p.card,
            modifier = Modifier.weight(1f),
            onClick = { onNavigate(SettingsScreen.SOUND, null) }
        )
    }
}

@Composable
private fun LookTile(
    palette: TilePalette,
    summary: String,
    themeSurface: Int,
    theme: ru.betterkb.mobile.settings.appearance.ThemeSpec,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(palette.fill))
            .border(1.2.dp, Color(palette.border), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(start = 14.dp, top = 14.dp, end = 12.dp, bottom = 17.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                AppText(
                    stringResource(R.string.variant_final_home_tile_look_tag),
                    color = Color(palette.accent), size = 9.5.sp, weight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                )
                Spacer(Modifier.height(6.dp))
                AppText(
                    stringResource(R.string.variant_final_home_tile_look_title),
                    color = Color(palette.ink), size = 19.sp, weight = FontWeight.Bold, maxLines = 2
                )
                Spacer(Modifier.height(5.dp))
                AppText(
                    summary, color = Color(palette.muted), size = 12.sp,
                    lineHeight = 15.sp, maxLines = 3
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText(
                        stringResource(R.string.variant_final_home_tile_look_go),
                        color = Color(palette.ink), size = 11.5.sp, weight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(5.dp))
                    AppText("→", color = Color(palette.ink), size = 12.5.sp, weight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier.size(106.dp, 78.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(themeSurface))
                    .border(1.dp, Color(p.line), RoundedCornerShape(14.dp))
                    .padding(6.dp)
            ) {
                MiniKeyboard(theme, Modifier.fillMaxSize())
            }
        }
    }
}

