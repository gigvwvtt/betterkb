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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import ru.betterkb.mobile.settings.core.ui.SettingsTopBar
import ru.betterkb.mobile.theme.ThemeRoles

@Composable
fun AppearanceScreen(
    state: AppearanceUiState,
    onAction: (AppearanceAction) -> Unit,
    onBack: () -> Unit,
    onOpenPreview: () -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var previewText by rememberSaveable { mutableStateOf(state.previewSeed) }
    val emptyPreview = stringResource(R.string.variant_final_preview_chat_empty)
    val theme = state.theme
    val surface = remember(theme, p.dark) {
        ThemeRoles.surfaceColor(theme.bg1, theme.bg2, p.dark)
    }

    Column(Modifier.fillMaxSize().background(Color(p.bg))) {
        SettingsTopBar(
            title = stringResource(R.string.variant_final_appearance_title),
            showBack = true,
            onBack = onBack
        )
        AppearancePreviewHeader(
            state = state,
            theme = theme,
            surface = surface,
            previewText = previewText,
            emptyPreview = emptyPreview,
            onTextChanged = { previewText = it },
            onOpenPreview = onOpenPreview,
            context = context
        )
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 28.dp)
        ) {
            AppearanceSettings(state, onAction)
        }
    }
}

@Composable
private fun AppearancePreviewHeader(
    state: AppearanceUiState,
    theme: ThemeSpec,
    surface: Int,
    previewText: String,
    emptyPreview: String,
    onTextChanged: (String) -> Unit,
    onOpenPreview: () -> Unit,
    context: android.content.Context
) {
    val p = LocalPalette.current
    Column(Modifier.padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppText(
                stringResource(R.string.variant_final_appearance_title),
                color = Color(p.muted), size = 10.5.sp, weight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp, modifier = Modifier.weight(1f)
            )
            SettingsButton(
                text = stringResource(R.string.variant_final_open_preview),
                style = AppButtonStyle.TONAL,
                iconRes = R.drawable.variant_final_ic_fullscreen,
                minHeight = 36.dp,
                onClick = onOpenPreview
            )
        }
        Spacer(Modifier.height(6.dp))
        AppCard(background = Color(p.card), radius = 20.dp) {
            Column(Modifier.padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 12.dp)) {
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp))
                        .background(Color(p.cardSoft))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    AppText(
                        stringResource(R.string.variant_final_preview_chat_incoming),
                        size = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Box(
                        Modifier.widthIn(max = 220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(p.accent))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        AppText(
                            previewText.ifEmpty { emptyPreview },
                            color = Color(p.onAccent), size = 14.5.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(Color(surface))
                        .border(1.dp, Color(p.line), RoundedCornerShape(18.dp))
                ) {
                    LiveKeyboardPreview(
                        theme = theme,
                        appearance = state,
                        onTextChanged = onTextChanged
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val swatches = remember(theme, surface) {
                listOf(theme.bg1, theme.keyBg, theme.actionBg).map { raw ->
                    if ((raw ushr 24) == 0) surface else raw
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                swatches.forEach { color ->
                    Box(
                        Modifier.size(12.dp).clip(CircleShape)
                            .background(Color(color))
                            .border(1.dp, Color(p.lineStrong), CircleShape)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                AppText(
                    AppearanceFormat.selectedThemeTitle(context, state.storedTheme, theme),
                    size = 14.5.sp, weight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                AppText(
                    stringResource(SettingsLabels.themeCaptionRes(state.storedTheme, theme)),
                    size = 12.sp, color = Color(p.muted),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
