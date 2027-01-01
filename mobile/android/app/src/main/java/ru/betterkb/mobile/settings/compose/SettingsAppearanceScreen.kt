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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import ru.betterkb.mobile.theme.ThemeRoles
import ru.betterkb.mobile.ui.IconStyle
import ru.betterkb.mobile.ui.KeyboardFonts
import ru.betterkb.mobile.ui.KeyboardSize
import ru.betterkb.mobile.ui.KeyboardTextSize
import kotlin.math.roundToInt

@Composable
fun AppearanceScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var previewText by rememberSaveable { mutableStateOf(state.engineText) }
    val emptyPreview = stringResource(R.string.variant_final_preview_chat_empty)
    val theme = state.engineTheme
    val dark = p.dark
    val surface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark)

    Column(Modifier.fillMaxSize().background(Color(p.bg))) {
        SettingsTopBar(
            title = stringResource(R.string.variant_final_appearance_title),
            showBack = true,
            onBack = { onIntent(SettingsIntent.Back) }
        )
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
                    onClick = { onIntent(SettingsIntent.Navigate(SettingsScreen.PREVIEW)) }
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
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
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
                            state = state,
                            onTextChanged = { previewText = it }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val swatches = listOf(theme.bg1, theme.keyBg, theme.actionBg)
                    swatches.forEach { raw ->
                        val color = if ((raw ushr 24) == 0) surface else raw
                        Box(
                            Modifier.size(12.dp).clip(CircleShape)
                                .background(Color(color))
                                .border(1.dp, Color(p.lineStrong), CircleShape)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    val stored = state.storedTheme
                    AppText(
                        SettingsFormat.selectedThemeTitle(context, stored, theme),
                        size = 14.5.sp, weight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    AppText(
                        stringResource(SettingsLabels.themeCaptionRes(stored, theme)),
                        size = 12.sp, color = Color(p.muted),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 28.dp)
        ) {
            AppearanceSettings(state, onIntent)
        }
    }
}

@Composable
private fun AppearanceSettings(state: SettingsUiState, onIntent: (SettingsIntent) -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val appearance = state.appearance

    SectionTitle(stringResource(R.string.variant_final_theme_section))
    val stored = state.storedTheme
    val themes = state.themes
    val listState = rememberLazyListState()
    val selectedIndex = themes.indexOfFirst {
        ThemeStateModel.matches(stored, it.key, it.system)
    }.coerceAtLeast(0)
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
                onClick = { onIntent(SettingsIntent.SelectTheme(choice.key, choice.system)) }
            ) {
                Column(Modifier.padding(10.dp)) {
                    MiniKeyboard(choice.theme, Modifier.fillMaxWidth().height(82.dp))
                    Spacer(Modifier.height(8.dp))
                    val name = if (choice.system)
                        stringResource(R.string.variant_final_theme_system)
                    else SettingsFormat.themeDisplayName(context, choice.theme)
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
                            AppImage(R.drawable.variant_final_ic_check, null,
                                Modifier.size(16.dp), Color(p.accentText))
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
                                onIntent(SettingsIntent.SelectTheme(choice.key, choice.system))
                            }
                        )
                    }
                }
            }
        }
    }

    SectionTitle(stringResource(R.string.variant_final_size_title))
    AppCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    stringResource(R.string.variant_final_size_title),
                    size = 15.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                )
                MutedPill(appearance.size, Color(p.accentSoft), Color(p.accentText))
            }
            val sizeIndex = KeyboardSize.index(appearance.size)
            AppSlider(
                value = sizeIndex.toFloat(),
                onValueChange = { value ->
                    val idx = value.roundToInt().coerceIn(0, KeyboardSize.KEYS.size - 1)
                    val key = KeyboardSize.KEYS[idx]
                    if (key != appearance.size) onIntent(SettingsIntent.SetKeyboardSize(key))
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
                stringResource(SettingsFormat.sizeCaptionRes(sizeIndex)),
                size = 12.5.sp, color = Color(p.muted)
            )
        }
    }

    SectionTitle(stringResource(R.string.variant_final_text_size_title))
    val textSizeLabels = listOf(
        stringResource(R.string.variant_final_text_size_adaptive),
        stringResource(R.string.variant_final_text_size_small),
        stringResource(R.string.variant_final_text_size_large),
        stringResource(R.string.variant_final_text_size_xlarge)
    )
    val textSizeIndex = KeyboardTextSize.KEYS.indexOf(
        KeyboardTextSize.normalize(appearance.textSize)).coerceAtLeast(0)
    SegmentedControl(
        options = textSizeLabels,
        selectedIndex = textSizeIndex,
        onSelect = { index ->
            onIntent(SettingsIntent.SetKeyTextSize(KeyboardTextSize.KEYS[index]))
        }
    )

    SectionTitle(stringResource(R.string.variant_final_font_title))
    AppCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            HorizontalScrollRow(Modifier.fillMaxWidth()) {
                KeyboardFonts.selectable().forEach { entry ->
                    val selected = entry.file == appearance.font
                    val family = rememberAssetFontFamily(entry.file)
                    AppCard(
                        modifier = Modifier.width(104.dp).padding(end = 8.dp),
                        background = Color(p.card),
                        borderColor = if (selected) Color(p.accent) else Color(p.line),
                        borderWidth = if (selected) 2.dp else 1.dp,
                        radius = 15.dp,
                        onClick = { onIntent(SettingsIntent.SetKeyboardFont(entry.file)) }
                    ) {
                        Column(Modifier.padding(start = 10.dp, top = 10.dp, end = 10.dp, bottom = 8.dp)) {
                            AppText(
                                stringResource(R.string.variant_final_font_sample),
                                color = Color(p.ink), size = 17.sp, fontFamily = family
                            )
                            Spacer(Modifier.height(2.dp))
                            AppText(
                                entry.name, color = Color(p.muted), size = 9.5.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    SectionTitle(stringResource(R.string.variant_final_keys_title))
    AppCard {
        Column(Modifier.padding(vertical = 4.dp)) {
            SwitchRow(
                stringResource(R.string.variant_final_keys_transparent),
                stringResource(R.string.variant_final_keys_transparent_sub),
                appearance.transparent,
                { onIntent(SettingsIntent.SetTransparentKeys(it)) }
            )
            HLine(Modifier.padding(start = 16.dp))
            SwitchRow(
                stringResource(R.string.variant_final_keys_boxed),
                stringResource(R.string.variant_final_keys_boxed_sub),
                appearance.boxed,
                { onIntent(SettingsIntent.SetBoxedKeys(it)) }
            )
            HLine(Modifier.padding(start = 16.dp))
            SwitchRow(
                stringResource(R.string.variant_final_keys_hints),
                stringResource(R.string.variant_final_keys_hints_sub),
                appearance.keyHints,
                { onIntent(SettingsIntent.SetKeyHints(it)) }
            )
        }
    }

    SectionTitle(stringResource(R.string.variant_final_space_label))
    AppText(
        stringResource(R.string.variant_final_space_label_sub),
        color = Color(p.muted), size = 12.sp, modifier = Modifier.padding(bottom = 6.dp)
    )
    val spaceIndex = when (appearance.spaceLabel) {
        "app" -> 1
        "off" -> 2
        else -> 0
    }
    val spaceOptions = listOf(
        stringResource(R.string.variant_final_space_label_layout),
        stringResource(R.string.variant_final_space_label_app),
        stringResource(R.string.variant_final_space_label_off)
    )
    SegmentedControl(
        options = spaceOptions,
        selectedIndex = spaceIndex,
        onSelect = { index ->
            val value = when (index) {
                1 -> "app"
                2 -> "off"
                else -> "layout"
            }
            onIntent(SettingsIntent.SetSpaceLabel(value))
        }
    )

    SectionTitle(stringResource(R.string.variant_final_keys_icon_style))
    val iconFilled = appearance.iconStyle == IconStyle.FILLED
    SegmentedControl(
        options = listOf(
            stringResource(R.string.variant_final_keys_icon_outline),
            stringResource(R.string.variant_final_keys_icon_filled)
        ),
        selectedIndex = if (iconFilled) 1 else 0,
        onSelect = { index ->
            onIntent(SettingsIntent.SetIconStyle(
                if (index == 1) IconStyle.FILLED else IconStyle.OUTLINE))
        }
    )
}

@Composable
fun PreviewScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val theme = state.engineTheme
    val dark = p.dark
    val surface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark)
    var previewText by rememberSaveable { mutableStateOf(state.engineText) }
    val emptyPreview = stringResource(R.string.variant_final_preview_chat_empty)
    val stored = state.storedTheme
    val themes = state.themes
    val idx = themes.indexOfFirst {
        ThemeStateModel.matches(stored, it.key, it.system)
    }.coerceAtLeast(0)

    SettingsScaffold(
        title = stringResource(R.string.variant_final_preview_title),
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 28.dp)
        ) {
            val info = if (ru.betterkb.mobile.theme.ThemeResolver.isSystem(stored)) {
                stringResource(R.string.variant_final_theme_system) + " → " +
                    SettingsFormat.themeDisplayName(context, theme)
            } else {
                SettingsFormat.themeDisplayName(context, theme) + " · " +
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
                LiveKeyboardPreview(state = state, onTextChanged = { previewText = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsButton(
                    text = stringResource(R.string.variant_final_preview_prev_theme),
                    style = AppButtonStyle.OUTLINED,
                    minHeight = 46.dp,
                    onClick = { onIntent(SettingsIntent.PreviewStepTheme(-1)) }
                )
                AppText(
                    stringResource(R.string.variant_final_preview_counter, idx + 1, themes.size),
                    modifier = Modifier.weight(1f),
                    size = 14.sp, weight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                SettingsButton(
                    text = stringResource(R.string.variant_final_preview_next_theme),
                    style = AppButtonStyle.OUTLINED,
                    minHeight = 46.dp,
                    onClick = { onIntent(SettingsIntent.PreviewStepTheme(1)) }
                )
            }
            AppText(
                stringResource(R.string.variant_final_preview_hint),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                color = Color(p.muted), size = 12.5.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
