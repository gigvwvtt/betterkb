package ru.betterkb.mobile.settings.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.LiveKeyboardPreview
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SettingsButton
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import ru.betterkb.mobile.settings.core.ui.SettingsScaffold
import ru.betterkb.mobile.theme.ThemeResolver
import ru.betterkb.mobile.theme.ThemeRoles

@Composable
fun PreviewScreen(
    state: AppearanceUiState,
    onAction: (AppearanceAction) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val theme = state.theme
    val surface = remember(theme, p.dark) {
        ThemeRoles.surfaceColor(theme.bg1, theme.bg2, p.dark)
    }
    var previewText by rememberSaveable { mutableStateOf(state.previewSeed) }
    val emptyPreview = stringResource(R.string.variant_final_preview_chat_empty)
    val stored = state.storedTheme
    val themes = state.themes
    val idx = remember(stored, themes) {
        themes.indexOfFirst { ThemeStateModel.matches(stored, it.key, it.system) }
            .coerceAtLeast(0)
    }

    SettingsScaffold(
        title = stringResource(R.string.variant_final_preview_title),
        onBack = onBack
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 28.dp)
        ) {
            val info = if (ThemeResolver.isSystem(stored)) {
                stringResource(R.string.variant_final_theme_system) + " → " +
                    AppearanceFormat.themeDisplayName(context, theme)
            } else {
                AppearanceFormat.themeDisplayName(context, theme) + " · " +
                    stringResource(SettingsLabels.themeCaptionRes(stored, theme))
            }
            AppText(info, color = Color(p.muted), size = 12.5.sp)

            AppCard(modifier = Modifier.padding(top = 4.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Column {
                        Box(
                            Modifier.clip(RoundedCornerShape(16.dp))
                                .background(Color(p.cardSoft))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            AppText(
                                stringResource(R.string.variant_final_preview_chat_incoming),
                                size = 14.5.sp
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        AppText(
                            stringResource(R.string.variant_final_preview_chat_time),
                            color = Color(p.muted), size = 10.5.sp
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Box(
                            Modifier.widthIn(max = 230.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(p.accent))
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            AppText(
                                previewText.ifEmpty { emptyPreview },
                                color = Color(p.onAccent), size = 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Box(
                Modifier.padding(top = 12.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(surface))
                    .border(1.dp, Color(p.line), RoundedCornerShape(22.dp))
            ) {
                LiveKeyboardPreview(
                    theme = theme,
                    appearance = state,
                    onTextChanged = { previewText = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsButton(
                    text = stringResource(R.string.variant_final_preview_prev_theme),
                    style = AppButtonStyle.OUTLINED,
                    minHeight = 46.dp,
                    onClick = { onAction(AppearanceAction.PreviewStepTheme(-1)) }
                )
                AppText(
                    stringResource(R.string.variant_final_preview_counter, idx + 1, themes.size),
                    modifier = Modifier.weight(1f),
                    size = 14.sp, weight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                SettingsButton(
                    text = stringResource(R.string.variant_final_preview_next_theme),
                    style = AppButtonStyle.OUTLINED,
                    minHeight = 46.dp,
                    onClick = { onAction(AppearanceAction.PreviewStepTheme(1)) }
                )
            }
            AppText(
                stringResource(R.string.variant_final_preview_hint),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                color = Color(p.muted), size = 12.5.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
