package ru.betterkb.mobile.settings.quick

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import ru.betterkb.mobile.settings.appearance.ThemeChoiceUi
import ru.betterkb.mobile.settings.appearance.ThemeSpec
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.BottomSheet
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.MiniKeyboard
import ru.betterkb.mobile.settings.core.ui.SettingsButton
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import ru.betterkb.mobile.settings.appearance.SettingsPalette
import ru.betterkb.mobile.theme.ThemeRoles

@Composable
fun QuickPreviewSheet(
    quick: QuickUiState,
    action: String,
    themes: List<ThemeChoiceUi>,
    currentTheme: ThemeSpec,
    onDismiss: () -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    BottomSheet(onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
                    .background(Color(p.accentSoft)),
                contentAlignment = Alignment.Center
            ) {
                AppImage(
                    SettingsLabels.quickIconRes(action), null,
                    Modifier.size(24.dp), Color(p.accentText)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                AppText(
                    stringResource(SettingsLabels.quickLabelRes(action)),
                    size = 20.sp, weight = FontWeight.Bold
                )
                AppText(
                    stringResource(SettingsLabels.quickSubRes(action)),
                    size = 13.sp, color = Color(p.muted)
                )
            }
        }
        AppText(
            stringResource(R.string.variant_final_quick_preview_note),
            color = Color(p.muted), size = 10.5.sp, weight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
        )
        AppCard(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            background = Color(p.cardSoft), radius = 18.dp
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                AppText(
                    stringResource(R.string.variant_final_quick_preview_panel_title),
                    color = Color(p.muted), size = 10.5.sp, weight = FontWeight.SemiBold
                )
                when (action) {
                    "clipboard" -> ClipboardPreview(quick, p)
                    "editor" -> EditorPreview(p)
                    "launcher" -> LauncherPreview(p)
                    "themes" -> ThemesPreview(themes, currentTheme, context)
                    else -> SettingsPreview(p)
                }
            }
        }
        SettingsButton(
            text = stringResource(R.string.variant_final_quick_preview_close),
            style = AppButtonStyle.PRIMARY,
            minHeight = 46.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = onDismiss
        )
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun ClipboardPreview(quick: QuickUiState, p: SettingsPalette) {
    AppText(
        stringResource(R.string.variant_final_quick_preview_clipboard_count,
            quick.previewClipboardTotal),
        size = 12.sp, color = Color(p.muted),
        modifier = Modifier.padding(top = 6.dp)
    )
    if (quick.previewClipboard.isEmpty()) {
        AppText(
            stringResource(R.string.variant_final_quick_preview_clipboard_empty),
            size = 12.5.sp, color = Color(p.ink),
            modifier = Modifier.padding(top = 8.dp)
        )
    } else {
        quick.previewClipboard.forEach { text ->
            Box(
                Modifier.fillMaxWidth().padding(top = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(p.card))
                    .border(1.dp, Color(p.line), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                AppText(
                    text, size = 12.sp, color = Color(p.ink),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EditorPreview(p: SettingsPalette) {
    Box(
        Modifier.fillMaxWidth().padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(p.card))
            .border(1.dp, Color(p.line), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        AppText(
            stringResource(R.string.variant_final_quick_preview_editor_sample),
            size = 13.sp, color = Color(p.ink), lineHeight = 17.sp
        )
    }
}

@Composable
private fun LauncherPreview(p: SettingsPalette) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val labels = listOf("Aa", "B", "C", "D")
        val seeds = listOf(p.teal, p.amber, p.accent, p.warn)
        labels.forEachIndexed { index, label ->
            val fill = ThemeRoles.blendColor(
                p.card, seeds[index], if (p.dark) 0.24f else 0.14f)
            Box(
                Modifier.weight(1f).height(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(fill))
                    .border(1.dp, Color(p.line), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                AppText(
                    label,
                    color = Color(SettingsPalette.readableColor(
                        fill, seeds[index], p.ink, 4.5)),
                    size = 14.sp, weight = FontWeight.Bold
                )
            }
        }
    }
    AppText(
        stringResource(R.string.variant_final_quick_preview_launcher_note),
        size = 11.5.sp, color = Color(p.muted),
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun ThemesPreview(
    themes: List<ThemeChoiceUi>,
    current: ThemeSpec,
    context: android.content.Context
) {
    val p = LocalPalette.current
    val second = themes.firstOrNull {
        it.key != current.key && it.key != "system"
    }?.theme
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            MiniKeyboard(current, Modifier.fillMaxWidth().height(76.dp))
            AppText(
                AppearanceFormat.themeDisplayName(context, current),
                size = 11.sp, color = Color(p.muted), maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (second != null) {
            Column(Modifier.weight(1f)) {
                MiniKeyboard(second, Modifier.fillMaxWidth().height(76.dp))
                AppText(
                    AppearanceFormat.themeDisplayName(context, second),
                    size = 11.sp, color = Color(p.muted), maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
    AppText(
        stringResource(R.string.variant_final_quick_preview_themes_note),
        size = 11.5.sp, color = Color(p.muted),
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun SettingsPreview(p: SettingsPalette) {
    val rows = listOf(
        Triple(R.drawable.variant_final_ic_themes,
            R.string.variant_final_home_tile_look_title, true),
        Triple(R.drawable.variant_final_ic_editor,
            R.string.variant_final_home_tile_typing_title, true),
        Triple(R.drawable.variant_final_ic_settings,
            R.string.variant_final_home_tile_sound_title, false)
    )
    rows.forEach { (iconRes, titleRes, divider) ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 42.dp).padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val fill = ThemeRoles.blendColor(p.card, p.teal, if (p.dark) 0.20f else 0.12f)
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                    .background(Color(fill)),
                contentAlignment = Alignment.Center
            ) {
                AppImage(
                    iconRes, null, Modifier.size(18.dp),
                    Color(SettingsPalette.readableColor(fill, p.teal, p.ink, 4.5))
                )
            }
            Spacer(Modifier.width(10.dp))
            AppText(
                stringResource(titleRes), size = 13.sp, color = Color(p.ink),
                modifier = Modifier.weight(1f)
            )
        }
        if (divider) HLine(Modifier.padding(top = 6.dp))
    }
    AppText(
        stringResource(R.string.variant_final_quick_preview_settings_note),
        size = 11.5.sp, color = Color(p.muted),
        modifier = Modifier.padding(top = 8.dp)
    )
}
