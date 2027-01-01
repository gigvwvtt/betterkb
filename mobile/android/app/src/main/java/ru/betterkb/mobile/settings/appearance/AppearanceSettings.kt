package ru.betterkb.mobile.settings.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppSlider
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.CommitSlider
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.MiniKeyboard
import ru.betterkb.mobile.settings.core.ui.MutedPill
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SegmentedControl
import ru.betterkb.mobile.settings.core.ui.SettingsButton
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import ru.betterkb.mobile.ui.KeyboardSize
import ru.betterkb.mobile.ui.KeyboardTextSize
import kotlin.math.roundToInt

@Composable
fun AppearanceSettings(
    state: AppearanceUiState,
    onAction: (AppearanceAction) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    ThemePicker(state, onAction)
    KeyboardSizeCard(state, onAction)
    SectionTitle(stringResource(R.string.variant_final_text_size_title))
    val textSizeLabels = listOf(
        stringResource(R.string.variant_final_text_size_adaptive),
        stringResource(R.string.variant_final_text_size_small),
        stringResource(R.string.variant_final_text_size_large),
        stringResource(R.string.variant_final_text_size_xlarge)
    )
    val textSizeIndex = KeyboardTextSize.KEYS.indexOf(
        KeyboardTextSize.normalize(state.textSize)).coerceAtLeast(0)
    SegmentedControl(
        options = textSizeLabels,
        selectedIndex = textSizeIndex,
        onSelect = { index ->
            onAction(AppearanceAction.SetKeyTextSize(KeyboardTextSize.KEYS[index]))
        }
    )
    AppearanceKeyOptions(state, onAction)
}

@Composable
private fun ThemePicker(state: AppearanceUiState, onAction: (AppearanceAction) -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    SectionTitle(stringResource(R.string.variant_final_theme_section))
    val stored = state.storedTheme
    val themes = state.themes
    val listState = rememberLazyListState()
    val selectedIndex = remember(stored, themes) {
        themes.indexOfFirst { ThemeStateModel.matches(stored, it.key, it.system) }
            .coerceAtLeast(0)
    }
    LaunchedEffect(Unit) {
        if (selectedIndex > 1) listState.scrollToItem(selectedIndex - 1)
    }
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(themes, key = { it.key }) { choice ->
            val selected = ThemeStateModel.matches(stored, choice.key, choice.system)
            AppCard(
                modifier = Modifier.width(176.dp),
                background = if (selected) Color(p.accentSoft) else Color(p.card),
                borderColor = if (selected) Color(p.accent) else Color(p.line),
                borderWidth = if (selected) 2.dp else 1.dp,
                radius = 20.dp,
                onClick = { onAction(AppearanceAction.SelectTheme(choice.key, choice.system)) }
            ) {
                Column(Modifier.padding(10.dp)) {
                    MiniKeyboard(choice.theme, Modifier.fillMaxWidth().height(82.dp))
                    Spacer(Modifier.height(8.dp))
                    val name = if (choice.system)
                        stringResource(R.string.variant_final_theme_system)
                    else AppearanceFormat.themeDisplayName(context, choice.theme)
                    AppText(name, size = 14.sp, weight = FontWeight.SemiBold, maxLines = 2)
                    Spacer(Modifier.height(3.dp))
                    AppText(
                        stringResource(SettingsLabels.themeCaptionRes(choice.key, choice.theme)),
                        size = 11.5.sp, color = Color(p.muted), maxLines = 3,
                        overflow = TextOverflow.Ellipsis, lineHeight = 14.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    if (selected) {
                        Row(
                            Modifier.fillMaxWidth().height(40.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppImage(
                                R.drawable.variant_final_ic_check, null,
                                Modifier.size(16.dp), Color(p.accentText)
                            )
                            Spacer(Modifier.width(4.dp))
                            AppText(
                                stringResource(R.string.variant_final_theme_selected),
                                color = Color(p.accentText), size = 12.sp,
                                weight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        SettingsButton(
                            text = stringResource(R.string.variant_final_theme_apply),
                            style = AppButtonStyle.TONAL,
                            minHeight = 40.dp,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                onAction(AppearanceAction.SelectTheme(choice.key, choice.system))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyboardSizeCard(state: AppearanceUiState, onAction: (AppearanceAction) -> Unit) {
    val p = LocalPalette.current
    SectionTitle(stringResource(R.string.variant_final_size_title))
    AppCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    stringResource(R.string.variant_final_size_title),
                    size = 15.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                )
                MutedPill(state.size, Color(p.accentSoft), Color(p.accentText))
            }
            val sizeIndex = KeyboardSize.index(state.size)
            CommitSlider(
                value = sizeIndex.toFloat(),
                onCommit = { value ->
                    val idx = value.roundToInt().coerceIn(0, KeyboardSize.KEYS.size - 1)
                    val key = KeyboardSize.KEYS[idx]
                    onAction(AppearanceAction.SetKeyboardSize(key))
                },
                valueRange = 0f..(KeyboardSize.KEYS.size - 1).toFloat(),
                steps = KeyboardSize.KEYS.size - 2,
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth()) {
                KeyboardSize.KEYS.forEachIndexed { index, key ->
                    AppText(
                        key,
                        modifier = Modifier.weight(1f),
                        color = if (index == sizeIndex) Color(p.accentText) else Color(p.muted),
                        size = 9.sp,
                        weight = if (index == sizeIndex) FontWeight.Bold else FontWeight.Medium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            AppText(
                stringResource(AppearanceFormat.sizeCaptionRes(sizeIndex)),
                size = 12.5.sp, color = Color(p.muted)
            )
        }
    }
}
