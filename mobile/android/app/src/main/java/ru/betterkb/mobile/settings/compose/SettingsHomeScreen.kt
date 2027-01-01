package ru.betterkb.mobile.settings.compose

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.betterkb.mobile.R
import ru.betterkb.mobile.theme.ThemeResolver
import ru.betterkb.mobile.theme.ThemeRoles
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val config = LocalConfiguration.current
    val entries = remember(config, state.debug) { buildSearchEntries(context, state.debug) }
    val query = state.home.searchQuery
    val results = remember(entries, query) { SearchModel.filter(entries, query) }
    val normalScroll = rememberScrollState()
    val resultsScroll = rememberScrollState()
    val testFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val engineFailed = state.engineStatus == EngineStatus.FAILED
    val readiness = state.home.readiness(engineFailed)
    val collapsed = state.home.collapsed && ReadinessModel.shouldCollapseChecklist(readiness)

    LaunchedEffect(state.home.testText, readiness.keyboardEnabled, readiness.keyboardSelected,
        readiness.engineFailed, state.home.collapsed) {
        if (ReadinessModel.shouldCollapseChecklist(readiness) && !state.home.collapsed) {
            delay(1300)
            onIntent(SettingsIntent.HomeCollapseTick)
        }
    }

    Column(Modifier.fillMaxSize().background(Color(p.bg))) {
        SettingsTopBar(stringResource(R.string.variant_final_home_title), showBack = false)
        TextFieldInput(
            value = query,
            onValueChange = { onIntent(SettingsIntent.SearchChanged(it)) },
            placeholder = stringResource(R.string.variant_final_search_hint),
            leadingIconRes = R.drawable.variant_final_ic_search,
            imeAction = ImeAction.Search,
            onImeAction = {
                val first = results.firstOrNull()
                if (first != null) {
                    focusManager.clearFocus()
                    onIntent(SettingsIntent.Navigate(first.screen, first.anchor))
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 2.dp)
        )
        Spacer(Modifier.height(8.dp))
        if (query.isBlank()) {
            Column(
                Modifier.fillMaxSize().weight(1f)
                    .verticalScroll(normalScroll)
                    .padding(horizontal = 16.dp)
                    .padding(top = 2.dp, bottom = 28.dp)
            ) {
                val warning = ReadinessModel.warning(readiness)
                AnimatedVisibility(
                    visible = warning == ReadinessModel.Warning.KEYBOARD_DISABLED ||
                        warning == ReadinessModel.Warning.KEYBOARD_NOT_SELECTED,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    val warnText = if (warning == ReadinessModel.Warning.KEYBOARD_DISABLED) {
                        stringResource(R.string.variant_final_warn_keyboard_disabled)
                    } else {
                        stringResource(R.string.variant_final_warn_keyboard_not_selected)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(p.warnSoft))
                            .border(1.dp, Color(p.line), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppText("!", color = Color(p.warn), size = 13.sp,
                            weight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                        Spacer(Modifier.width(6.dp))
                        AppText(warnText, color = Color(p.warn), size = 12.5.sp,
                            modifier = Modifier.weight(1f))
                    }
                }
                AnimatedVisibility(
                    visible = !collapsed,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    ChecklistCard(
                        hasText = state.home.hasText,
                        enabled = state.home.enabled,
                        selected = state.home.imeSelected,
                        allDone = readiness.allStepsDone,
                        testText = state.home.testText,
                        testFocus = testFocus,
                        onIntent = onIntent,
                        onFocusTest = {
                            scope.launch { normalScroll.animateScrollTo(0) }
                            testFocus.requestFocus()
                        },
                        onTestChanged = { onIntent(SettingsIntent.HomeTestChanged(it)) }
                    )
                }
                Spacer(Modifier.height(4.dp))
                PrimaryTiles(state = state, onIntent = onIntent)
                SecondaryMenu(state = state, onIntent = onIntent)
            }
        } else {
            Column(
                Modifier.fillMaxSize().weight(1f).verticalScroll(resultsScroll)
                    .padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 28.dp)
            ) {
                AppText(
                    stringResource(R.string.variant_final_search_found, results.size),
                    size = 14.sp, weight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                if (results.isEmpty()) {
                    AppCard(background = Color(p.cardSoft), radius = 18.dp) {
                        Column(Modifier.padding(16.dp)) {
                            AppText(
                                stringResource(R.string.variant_final_search_empty_title),
                                size = 16.sp, weight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            AppText(
                                stringResource(R.string.variant_final_search_empty_body),
                                size = 13.sp, color = Color(p.muted)
                            )
                        }
                    }
                } else {
                    AppCard {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            val shown = results.take(24)
                            shown.forEachIndexed { index, entry ->
                                if (index > 0) {
                                    Box(
                                        Modifier.fillMaxWidth().padding(start = 16.dp)
                                            .height(1.dp).background(Color(p.line))
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                                        .clickable {
                                            focusManager.clearFocus()
                                            onIntent(SettingsIntent.Navigate(entry.screen, entry.anchor))
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        HighlightedText(
                                            entry.title, query,
                                            Color(p.ink), Color(p.accentText),
                                            14.5.sp, FontWeight.SemiBold
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        AppText(entry.subtitle, size = 12.sp,
                                            color = Color(p.muted), maxLines = 1,
                                            overflow = TextOverflow.Ellipsis)
                                    }
                                    AppImage(
                                        R.drawable.variant_final_ic_chevron, null,
                                        Modifier.size(20.dp), Color(p.muted)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightedText(
    text: String,
    query: String,
    base: Color,
    accent: Color,
    size: TextUnit,
    weight: FontWeight
) {
    val annotated = remember(text, query, base, accent) {
        buildAnnotatedString {
            val range = SearchModel.range(text, query)
            if (range == null) {
                append(text)
            } else {
                append(text.substring(0, range[0]))
                withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) {
                    append(text.substring(range[0], range[1]))
                }
                append(text.substring(range[1]))
            }
        }
    }
    androidx.compose.material3.Text(
        text = annotated,
        color = base,
        fontSize = size,
        fontWeight = weight,
        fontFamily = LocalAppFont.current,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun ChecklistCard(
    hasText: Boolean,
    enabled: Boolean,
    selected: Boolean,
    allDone: Boolean,
    testText: String,
    testFocus: FocusRequester,
    onIntent: (SettingsIntent) -> Unit,
    onFocusTest: () -> Unit,
    onTestChanged: (String) -> Unit
) {
    val p = LocalPalette.current
    AppCard(background = Color(p.card), radius = 22.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    stringResource(R.string.variant_final_home_checklist_title),
                    size = 18.sp, weight = FontWeight.Bold, modifier = Modifier.weight(1f)
                )
                if (allDone) {
                    MutedPill(
                        stringResource(R.string.variant_final_home_step_done),
                        Color(p.tealSoft), Color(p.teal)
                    )
                }
            }
            StepRow(
                1,
                stringResource(R.string.variant_final_step_enable),
                stringResource(R.string.variant_final_step_enable_sub),
                enabled,
                onClick = { onIntent(SettingsIntent.OpenImeSettings) }
            )
            StepRow(
                2,
                stringResource(R.string.variant_final_step_pick),
                stringResource(R.string.variant_final_step_pick_sub),
                selected,
                onClick = { onIntent(SettingsIntent.ShowImePicker) }
            )
            StepRow(
                3,
                stringResource(R.string.variant_final_step_check),
                if (hasText) stringResource(R.string.variant_final_home_step_check_done)
                else stringResource(R.string.variant_final_step_check_sub),
                hasText,
                onClick = onFocusTest
            )
            Spacer(Modifier.height(6.dp))
            TextFieldInput(
                value = testText,
                onValueChange = onTestChanged,
                placeholder = stringResource(R.string.variant_final_home_test_hint),
                imeAction = ImeAction.Done,
                onImeAction = { },
                textSize = 16.sp,
                focusRequester = testFocus
            )
        }
    }
}

@Composable
private fun StepRow(
    number: Int,
    title: String,
    subtitle: String,
    done: Boolean,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape)
                .background(if (done) Color(p.accent) else Color(p.cardSoft))
                .border(1.dp, if (done) Color(p.accent) else Color(p.line), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AppText(
                if (done) "✓" else number.toString(),
                color = if (done) Color(p.onAccent) else Color(p.muted),
                size = 13.sp, weight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            AppText(title, size = 14.5.sp, weight = FontWeight.SemiBold)
            AppText(subtitle, size = 12.sp, color = Color(p.muted), lineHeight = 16.sp)
        }
        AppImage(
            R.drawable.variant_final_ic_chevron, null,
            Modifier.size(18.dp), Color(p.muted)
        )
    }
}

@Composable
private fun PrimaryTiles(state: SettingsUiState, onIntent: (SettingsIntent) -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val theme = state.engineTheme
    val dark = p.dark

    val lookSeed = p.teal
    val lookFill = ThemeRoles.blendColor(p.card, lookSeed, if (dark) 0.20f else 0.13f)
    val lookBorder = ThemeRoles.blendColor(lookFill, lookSeed, if (dark) 0.42f else 0.30f)
    val lookInk = SettingsPalette.readableColor(lookFill, p.ink, p.ink, 7.0)
    val lookMuted = SettingsPalette.readableColor(lookFill, p.muted, p.ink, 4.5)
    val lookAccent = SettingsPalette.readableColor(lookFill, lookSeed, p.ink, 4.5)

    val typingSeed = if (dark) 0xFFE0A080.toInt() else 0xFFB56245.toInt()
    val typingFill = ThemeRoles.blendColor(p.card, typingSeed, if (dark) 0.20f else 0.13f)
    val typingBorder = ThemeRoles.blendColor(typingFill, typingSeed, if (dark) 0.42f else 0.30f)
    val typingInk = SettingsPalette.readableColor(typingFill, p.ink, p.ink, 7.0)
    val typingMuted = SettingsPalette.readableColor(typingFill, p.muted, p.ink, 4.5)
    val typingAccent = SettingsPalette.readableColor(typingFill, typingSeed, p.ink, 4.5)

    val soundSeed = if (dark) 0xFF9BB6FF.toInt() else 0xFF4F73C7.toInt()
    val soundFill = ThemeRoles.blendColor(p.card, soundSeed, if (dark) 0.20f else 0.13f)
    val soundBorder = ThemeRoles.blendColor(soundFill, soundSeed, if (dark) 0.42f else 0.30f)
    val soundInk = SettingsPalette.readableColor(soundFill, p.ink, p.ink, 7.0)
    val soundMuted = SettingsPalette.readableColor(soundFill, p.muted, p.ink, 4.5)
    val soundAccent = SettingsPalette.readableColor(soundFill, soundSeed, p.ink, 4.5)

    val stored = state.storedTheme
    val themeName = if (ThemeResolver.isSystem(stored))
        context.getString(R.string.variant_final_theme_system)
    else displayThemeName(context, state.engineTheme)
    val sizeShort = context.getString(SettingsFormat.sizeShortRes(state.appearance.size))
    val transparentSuffix = if (state.appearance.transparent)
        context.getString(R.string.variant_final_home_look_transparent) else ""
    val lookSummary = context.getString(R.string.variant_final_home_look_summary,
        themeName, sizeShort, transparentSuffix)
    val themeSurface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark)

    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
            .shadow(2.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(Color(lookFill))
            .border(1.2.dp, Color(lookBorder), RoundedCornerShape(22.dp))
            .clickable { onIntent(SettingsIntent.Navigate(SettingsScreen.APPEARANCE)) }
            .padding(start = 14.dp, top = 14.dp, end = 12.dp, bottom = 17.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                AppText(
                    stringResource(R.string.variant_final_home_tile_look_tag),
                    color = Color(lookAccent), size = 9.5.sp, weight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                )
                Spacer(Modifier.height(6.dp))
                AppText(
                    stringResource(R.string.variant_final_home_tile_look_title),
                    color = Color(lookInk), size = 19.sp, weight = FontWeight.Bold, maxLines = 2
                )
                Spacer(Modifier.height(5.dp))
                AppText(
                    lookSummary, color = Color(lookMuted), size = 12.sp,
                    lineHeight = 15.sp, maxLines = 3
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText(
                        stringResource(R.string.variant_final_home_tile_look_go),
                        color = Color(lookInk), size = 11.5.sp, weight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(5.dp))
                    AppText("→", color = Color(lookInk), size = 12.5.sp, weight = FontWeight.Bold)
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

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 196.dp)
                .shadow(2.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(Color(typingFill))
                .border(1.dp, Color(typingBorder), RoundedCornerShape(20.dp))
                .clickable { onIntent(SettingsIntent.Navigate(SettingsScreen.TEXT)) }
                .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 15.dp)
        ) {
            Column(Modifier.fillMaxHeight()) {
                AppText(
                    stringResource(R.string.variant_final_home_tile_typing_tag),
                    color = Color(typingAccent), size = 9.5.sp, weight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                )
                Spacer(Modifier.height(8.dp))
                AppText(
                    stringResource(R.string.variant_final_home_tile_typing_title),
                    color = Color(typingInk), size = 17.sp, weight = FontWeight.Bold, maxLines = 2
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Color(p.card))
                        .border(1.dp, Color(typingBorder), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                ) {
                    AppText(
                        stringResource(R.string.variant_final_home_tile_typing_sample),
                        color = Color(typingMuted), size = 11.5.sp, lineHeight = 13.sp,
                        maxLines = 3
                    )
                }
                Spacer(Modifier.height(8.dp))
                AppText(
                    typingSummary(context, state.tuning.combinedPreset()),
                    color = Color(typingMuted), size = 11.5.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText(
                        stringResource(R.string.variant_final_home_tile_typing_go),
                        color = Color(typingInk), size = 11.5.sp, weight = FontWeight.Bold,
                        lineHeight = 12.sp, maxLines = 2, modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(5.dp))
                    AppText("→", color = Color(typingInk), size = 12.5.sp, weight = FontWeight.Bold)
                }
            }
        }
        Box(
            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 196.dp)
                .shadow(2.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(Color(soundFill))
                .border(1.dp, Color(soundBorder), RoundedCornerShape(20.dp))
                .clickable { onIntent(SettingsIntent.Navigate(SettingsScreen.SOUND)) }
                .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 15.dp)
        ) {
            Column(Modifier.fillMaxHeight()) {
                AppText(
                    stringResource(R.string.variant_final_home_tile_sound_tag),
                    color = Color(soundAccent), size = 9.5.sp, weight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                )
                Spacer(Modifier.height(8.dp))
                AppText(
                    stringResource(R.string.variant_final_home_tile_sound_title),
                    color = Color(soundInk), size = 17.sp, weight = FontWeight.Bold, maxLines = 2
                )
                Spacer(Modifier.height(10.dp))
                val bars = listOf(0.5f, 0.72f, 0.95f, 0.62f, 0.82f, 1f, 0.56f, 0.78f, 0.9f,
                    0.66f, 0.8f, 0.52f)
                val level = if (state.sound.soundEnabled)
                    max(18, state.sound.volume) / 100f else 0.22f
                Row(
                    modifier = Modifier.height(34.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    bars.forEach { base ->
                        val barHeight = max(8, (base * level * 32f).roundToInt())
                        Box(
                            Modifier.width(4.dp).height(barHeight.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (state.sound.soundEnabled) Color(soundAccent)
                                    else Color(soundAccent).copy(alpha = 0.33f)
                                )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                AppText(
                    SettingsFormat.soundTileSummary(
                        context,
                        state.sound.soundEnabled,
                        state.sound.vibrateEnabled,
                        state.sound.volume,
                        state.sound.hapticTicks,
                        state.sound.hapticDuration
                    ),
                    color = Color(soundMuted), size = 11.sp, maxLines = 2, lineHeight = 13.sp
                )
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText(
                        stringResource(R.string.variant_final_home_tile_sound_go),
                        color = Color(soundInk), size = 11.5.sp, weight = FontWeight.Bold,
                        lineHeight = 12.sp, maxLines = 2, modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(5.dp))
                    AppText("→", color = Color(soundInk), size = 12.5.sp, weight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun typingSummary(context: Context, preset: String?): String {
    if (preset == null) return context.getString(R.string.variant_final_pill_preset_custom)
    return context.getString(SettingsLabels.presetNameRes(preset))
}

private fun displayThemeName(context: Context, theme: ThemeSpec): String {
    val key = theme.key
    val res = SettingsLabels.themeNameRes(key)
    return if (res != null) context.getString(res) else theme.name
}

@Composable
private fun SecondaryMenu(state: SettingsUiState, onIntent: (SettingsIntent) -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppText(
            stringResource(R.string.variant_final_home_section_what),
            color = Color(p.muted), size = 11.5.sp, weight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        AppText(
            stringResource(R.string.variant_final_home_section_count),
            color = Color(p.muted), size = 11.5.sp
        )
    }
    val langSeed = if (p.dark) 0xFFDDA0B7.toInt() else 0xFFC96B8E.toInt()
    val dictSeed = if (p.dark) 0xFFC2D28A.toInt() else 0xFF7F9048.toInt()
    val gestureSeed = if (p.dark) 0xFFD9B183.toInt() else 0xFFA97845.toInt()
    val quickSeed = if (p.dark) 0xFF9BB6FF.toInt() else 0xFF4F73C7.toInt()
    val ru = state.language.lang != "en"
    val first = context.getString(if (ru) R.string.variant_final_home_lang_ru
        else R.string.variant_final_home_lang_en)
    val second = context.getString(if (ru) R.string.variant_final_home_lang_en
        else R.string.variant_final_home_lang_ru)
    val phon = context.getString(if (state.language.phonetic) R.string.variant_final_home_phonetic_on
        else R.string.variant_final_home_phonetic_off)
    val langSummary = context.getString(R.string.variant_final_home_lang_summary, first, second, phon)
    val dictSummary = context.getString(R.string.variant_final_home_dict_summary,
        state.dictionary.counts.getOrElse(0) { 0 }, state.dictionary.counts.getOrElse(1) { 0 })
    val gestureSummary = context.getString(R.string.variant_final_home_gestures_summary,
        context.getString(if (state.tuning.flag("swipe_typing")) R.string.variant_final_pill_on
            else R.string.variant_final_pill_off))
    val quickSummary = SettingsFormat.quickSummary(context, state.quick.active.size)

    AppCard(radius = 20.dp) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
            MenuRow(
                R.drawable.variant_final_ic_globe, langSeed,
                stringResource(R.string.variant_final_home_lang_title), langSummary
            ) { onIntent(SettingsIntent.Navigate(SettingsScreen.LANGUAGE)) }
            HLine(Modifier.padding(start = 62.dp))
            MenuRow(
                R.drawable.variant_final_ic_book, dictSeed,
                stringResource(R.string.variant_final_home_dict_title), dictSummary
            ) { onIntent(SettingsIntent.Navigate(SettingsScreen.DICTIONARY)) }
            HLine(Modifier.padding(start = 62.dp))
            MenuRow(
                R.drawable.variant_final_ic_bolt, gestureSeed,
                stringResource(R.string.variant_final_home_gestures_title), gestureSummary
            ) { onIntent(SettingsIntent.Navigate(SettingsScreen.GESTURES)) }
            HLine(Modifier.padding(start = 62.dp))
            MenuRow(
                R.drawable.variant_final_ic_bolt, quickSeed,
                stringResource(R.string.variant_final_home_quick_title), quickSummary
            ) { onIntent(SettingsIntent.Navigate(SettingsScreen.QUICK)) }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FooterLink(stringResource(R.string.variant_final_home_help)) {
            onIntent(SettingsIntent.Navigate(SettingsScreen.HELP))
        }
        AppText("·", color = Color(p.muted), size = 13.sp,
            modifier = Modifier.padding(horizontal = 3.dp))
        FooterLink(stringResource(R.string.variant_final_home_about)) {
            onIntent(SettingsIntent.Navigate(SettingsScreen.ABOUT))
        }
    }

    if (state.debug && DebugGate.developerAvailable(state.debug)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(p.cardSoft))
                .border(1.dp, Color(p.lineStrong), RoundedCornerShape(18.dp))
                .clickable { onIntent(SettingsIntent.Navigate(SettingsScreen.DEVELOPER)) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppImage(R.drawable.variant_final_ic_terminal, null,
                Modifier.size(20.dp), Color(p.muted))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                AppText(stringResource(R.string.variant_final_home_dev),
                    size = 14.sp, weight = FontWeight.SemiBold)
                AppText(stringResource(R.string.variant_final_home_dev_sub),
                    size = 11.5.sp, color = Color(p.muted))
            }
            MutedPill(
                stringResource(R.string.variant_final_home_dev_badge),
                Color(p.amberSoft), Color(p.amber)
            )
            Spacer(Modifier.width(4.dp))
            AppImage(R.drawable.variant_final_ic_chevron, null,
                Modifier.size(18.dp), Color(p.muted))
        }
    }
}

@Composable
private fun MenuRow(
    iconRes: Int,
    seed: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircleIconTile(iconRes, seed)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            AppText(title, size = 15.sp, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            AppText(subtitle, size = 11.5.sp, color = Color(p.muted), lineHeight = 14.sp)
        }
        AppImage(R.drawable.variant_final_ic_chevron, null,
            Modifier.size(18.dp), Color(p.muted))
    }
}

@Composable
private fun FooterLink(text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(text, color = Color(p.muted), size = 13.sp, weight = FontWeight.Medium)
    }
}

fun buildSearchEntries(context: Context, debug: Boolean): List<SearchModel.Entry> {
    val out = ArrayList<SearchModel.Entry>()
    fun screen(titleRes: Int, subRes: Int, target: SettingsScreen, aliasRes: Int) {
        out.add(SearchModel.Entry.create(
            context.getString(titleRes), context.getString(subRes),
            context.getString(aliasRes), target
        ))
    }
    fun setting(titleRes: Int, sectionRes: Int, aliasRes: Int, target: SettingsScreen,
                anchor: String? = null) {
        out.add(SearchModel.Entry.create(
            context.getString(titleRes), context.getString(sectionRes),
            context.getString(aliasRes), target, anchor
        ))
    }
    fun setting(title: String, section: String, alias: String, target: SettingsScreen,
                anchor: String? = null) {
        out.add(SearchModel.Entry.create(title, section, alias, target, anchor))
    }

    screen(R.string.variant_final_text_title, R.string.variant_final_task_typing_sub,
        SettingsScreen.TEXT, R.string.variant_final_search_alias_typing)
    screen(R.string.variant_final_precision_title, R.string.variant_final_precision_entry_sub,
        SettingsScreen.PRECISION, R.string.variant_final_search_alias_typing)
    screen(R.string.variant_final_appearance_title, R.string.variant_final_task_appearance_sub,
        SettingsScreen.APPEARANCE, R.string.variant_final_search_alias_appearance)
    screen(R.string.variant_final_sound_title, R.string.variant_final_task_sound_sub,
        SettingsScreen.SOUND, R.string.variant_final_search_alias_sound)
    screen(R.string.variant_final_language_title, R.string.variant_final_task_language_sub,
        SettingsScreen.LANGUAGE, R.string.variant_final_search_alias_language)
    screen(R.string.variant_final_gestures_title, R.string.variant_final_task_gestures_sub,
        SettingsScreen.GESTURES, R.string.variant_final_search_alias_gestures)
    screen(R.string.variant_final_dictionary_title, R.string.variant_final_task_dictionary_sub,
        SettingsScreen.DICTIONARY, R.string.variant_final_search_alias_dictionary)
    screen(R.string.variant_final_quick_title, R.string.variant_final_task_quick_sub,
        SettingsScreen.QUICK, R.string.variant_final_search_alias_quick)
    screen(R.string.variant_final_help_title, R.string.variant_final_task_help_sub,
        SettingsScreen.HELP, R.string.variant_final_search_alias_help)
    screen(R.string.variant_final_about_title, R.string.variant_final_task_about_sub,
        SettingsScreen.ABOUT, R.string.variant_final_search_alias_about)
    screen(R.string.variant_final_licenses_title, R.string.variant_final_task_about_sub,
        SettingsScreen.LICENSES, R.string.variant_final_search_alias_about)
    if (DebugGate.searchIncludesDeveloper(debug)) {
        screen(R.string.variant_final_dev_title, R.string.variant_final_dev_sub,
            SettingsScreen.DEVELOPER, R.string.variant_final_search_alias_developer)
    }

    val typingSection = context.getString(R.string.variant_final_text_title)
    val typingAlias = context.getString(R.string.variant_final_search_alias_typing)
    setting(R.string.variant_final_preset_strict, typingSection, typingAlias,
        SettingsScreen.TEXT, "presets")
    val typingToggles = listOf(
        R.string.variant_final_toggle_auto_correct to "auto_correct",
        R.string.variant_final_toggle_autocorrect_after_punctuation to "autocorrect_after_punctuation",
        R.string.variant_final_toggle_typo_guard to "typo_guard",
        R.string.variant_final_toggle_backspace_undo_autocorrection to "backspace_undo_autocorrection",
        R.string.variant_final_toggle_smart_space to "smart_space",
        R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation to "doubleSpaceTapAddsPunctuation",
        R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation to "multipleSpaceTapAddsPunctuation",
        R.string.variant_final_toggle_auto_learn to "auto_learn",
        R.string.variant_final_toggle_next_word_predictions to "next_word_predictions",
        R.string.variant_final_toggle_emoji_suggestions to "emoji_suggestions",
        R.string.variant_final_toggle_autoCapsBox to "autoCapsBox",
        R.string.variant_final_toggle_context_model to "context_model",
        R.string.variant_final_toggle_auto_yo to "auto_yo",
        R.string.variant_final_toggle_incognito to "incognito"
    )
    for ((titleRes, key) in typingToggles) {
        setting(context.getString(titleRes), typingSection, typingAlias,
            SettingsScreen.TEXT, "toggle:$key")
    }
    setting(R.string.variant_final_precision_entry, typingSection, typingAlias,
        SettingsScreen.PRECISION, "screen:precision")
    setting(R.string.variant_final_tuner_title, typingSection, typingAlias,
        SettingsScreen.PRECISION, "screen:tuner")

    val lookSection = context.getString(R.string.variant_final_appearance_title)
    val lookAlias = context.getString(R.string.variant_final_search_alias_appearance)
    val lookSettings = listOf(
        R.string.variant_final_theme_section to "control:theme",
        R.string.variant_final_size_title to "control:size",
        R.string.variant_final_text_size_title to "control:text_size",
        R.string.variant_final_font_title to "control:font",
        R.string.variant_final_keys_transparent to "toggle:transparent_keys",
        R.string.variant_final_keys_boxed to "toggle:boxed_keys",
        R.string.variant_final_keys_hints to "toggle:key_hints",
        R.string.variant_final_space_label to "control:space_label",
        R.string.variant_final_keys_icon_style to "control:icon_style"
    )
    for ((titleRes, anchor) in lookSettings) {
        setting(context.getString(titleRes), lookSection, lookAlias,
            SettingsScreen.APPEARANCE, anchor)
    }

    val soundSection = context.getString(R.string.variant_final_sound_title)
    val soundAlias = context.getString(R.string.variant_final_search_alias_sound)
    val soundSettings = listOf(
        R.string.variant_final_sound_enabled to "toggle:sound",
        R.string.variant_final_sound_volume to "slider:volume",
        R.string.variant_final_vibrate_enabled to "toggle:vibrate",
        R.string.variant_final_haptic_ticks to "toggle:haptic_ticks",
        R.string.variant_final_sound_test_title to "sound:test"
    )
    for ((titleRes, anchor) in soundSettings) {
        setting(context.getString(titleRes), soundSection, soundAlias,
            SettingsScreen.SOUND, anchor)
    }

    val langSection = context.getString(R.string.variant_final_language_title)
    val langAlias = context.getString(R.string.variant_final_search_alias_language)
    setting(R.string.variant_final_lang_ru, langSection, langAlias,
        SettingsScreen.LANGUAGE, "lang:list")
    setting(R.string.variant_final_lang_en, langSection, langAlias,
        SettingsScreen.LANGUAGE, "lang:list")
    setting(R.string.variant_final_phonetic, langSection, langAlias,
        SettingsScreen.LANGUAGE, "toggle:phonetic")
    setting(R.string.variant_final_one_handed, langSection, langAlias,
        SettingsScreen.LANGUAGE, "control:one_handed")

    val gesturesSection = context.getString(R.string.variant_final_gestures_title)
    val gesturesAlias = context.getString(R.string.variant_final_search_alias_gestures)
    val gestureSettings = listOf(
        R.string.variant_final_gesture_swipe_typing to "swipe_typing",
        R.string.variant_final_gesture_swipe_left to "swipeLeft",
        R.string.variant_final_gesture_swipe_right to "swipeRightToAddSpace",
        R.string.variant_final_gesture_hold_delete to "holdSwipeDelete",
        R.string.variant_final_gesture_slide_modifiers to "slide_modifiers"
    )
    for ((titleRes, key) in gestureSettings) {
        setting(context.getString(titleRes), gesturesSection, gesturesAlias,
            SettingsScreen.GESTURES, "toggle:$key")
    }

    val dictSection = context.getString(R.string.variant_final_dictionary_title)
    val dictAlias = context.getString(R.string.variant_final_search_alias_dictionary)
    setting(R.string.variant_final_dict_search_hint, dictSection, dictAlias,
        SettingsScreen.DICTIONARY, null)
    setting(R.string.variant_final_dict_open_full, dictSection, dictAlias,
        SettingsScreen.DICTIONARY, null)
    if (DebugGate.searchIncludesDeveloper(debug)) {
        val devSection = context.getString(R.string.variant_final_dev_title)
        val devAlias = context.getString(R.string.variant_final_search_alias_developer)
        setting(R.string.variant_final_dev_share_title, devSection, devAlias,
            SettingsScreen.DEVELOPER, "share_logs")
        setting(R.string.variant_final_dev_profile_section, devSection, devAlias,
            SettingsScreen.DEVELOPER, "profile")
    }
    setting(R.string.variant_final_dev_record_gestures,
        context.getString(R.string.variant_final_precision_title), typingAlias,
        SettingsScreen.PRECISION, "toggle:record_gestures")
    return out
}
