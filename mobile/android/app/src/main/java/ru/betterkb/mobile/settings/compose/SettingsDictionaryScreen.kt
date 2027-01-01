package ru.betterkb.mobile.settings.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun DictionaryScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val focus = LocalFocusManager.current
    val density = LocalDensity.current
    val dict = state.dictionary
    val tab = dict.tab.coerceIn(0, 2)
    val listState = rememberLazyListState()
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var contentWidth by remember { mutableFloatStateOf(1f) }
    var tabWidth by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(tab) {
        dragOffset = 0f
        if (dict.items.isNotEmpty()) listState.scrollToItem(0)
    }

    SettingsScaffold(
        title = stringResource(R.string.variant_final_dictionary_title),
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextFieldInput(
                    value = dict.query,
                    onValueChange = { onIntent(SettingsIntent.DictionaryQueryChanged(it)) },
                    placeholder = stringResource(R.string.variant_final_dict_search_hint),
                    leadingIconRes = R.drawable.variant_final_ic_search,
                    imeAction = ImeAction.Done,
                    onImeAction = {
                        onIntent(SettingsIntent.DictionarySubmit)
                        focus.clearFocus()
                    },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                SettingsButton(
                    text = stringResource(R.string.variant_final_dict_add_button),
                    style = AppButtonStyle.PRIMARY,
                    minHeight = 48.dp,
                    onClick = {
                        onIntent(SettingsIntent.DictionarySubmit)
                        focus.clearFocus()
                    }
                )
            }
            Spacer(Modifier.height(4.dp))

            val progress = (tab - dragOffset / max(1f, contentWidth)).coerceIn(0f, 2f)
            Box(Modifier.fillMaxWidth().height(48.dp).onSizeChanged {
                tabWidth = max(1, it.width) / 3f
            }) {
                Row(Modifier.fillMaxSize()) {
                    val tabLabels = listOf(
                        stringResource(R.string.variant_final_dict_tab_user,
                            dict.counts.getOrElse(0) { 0 }),
                        stringResource(R.string.variant_final_dict_tab_blocked,
                            dict.counts.getOrElse(1) { 0 }),
                        stringResource(R.string.variant_final_dict_tab_learned,
                            dict.counts.getOrElse(2) { 0 })
                    )
                    tabLabels.forEachIndexed { index, label ->
                        val selected = index == tab
                        Box(
                            modifier = Modifier.weight(1f).fillMaxSize()
                                .clickable {
                                    dragOffset = 0f
                                    onIntent(SettingsIntent.DictionarySelectTab(index))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            AppText(
                                label,
                                color = if (selected) Color(p.ink) else Color(p.muted),
                                size = 11.5.sp,
                                weight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                val indicatorWidth = with(density) { tabWidth.toDp() }
                Box(
                    Modifier.align(Alignment.BottomStart)
                        .offset { IntOffset((progress * tabWidth).roundToInt(), 0) }
                        .width(indicatorWidth).height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(p.accent))
                )
            }

            if (tab == 2 && dict.counts.getOrElse(2) { 0 } > 0) {
                SettingsButton(
                    text = stringResource(R.string.variant_final_dict_forget_all),
                    style = AppButtonStyle.OUTLINED,
                    minHeight = 42.dp,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    onClick = { onIntent(SettingsIntent.RequestForgetAllLearned) }
                )
            }

            val header = if (DictionaryModel.normalize(dict.query).isEmpty()) {
                when (tab) {
                    1 -> stringResource(R.string.variant_final_dict_blocked_header, dict.total)
                    2 -> stringResource(R.string.variant_final_dict_learned_header, dict.total)
                    else -> stringResource(R.string.variant_final_dict_user_header, dict.total)
                }
            } else {
                stringResource(R.string.variant_final_dict_filtered_header,
                    dict.items.size, dict.total)
            }
            AppText(
                header,
                color = Color(p.muted), size = 12.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
            )

            val thresholdPx = max(with(density) { 56.dp.toPx() }, contentWidth * 0.22f)
            Box(
                Modifier.fillMaxWidth().weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(p.card))
                    .border(1.dp, Color(p.line), RoundedCornerShape(18.dp))
                    .onSizeChanged { contentWidth = max(1f, it.width.toFloat()) }
                    .pointerInput(tab, thresholdPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragOffset = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragOffset = (dragOffset + dragAmount)
                                    .coerceIn(-contentWidth, contentWidth)
                            },
                            onDragEnd = {
                                val target = DictionaryModel.swipeTarget(
                                    tab, dragOffset, thresholdPx)
                                dragOffset = 0f
                                if (target != null) {
                                    onIntent(SettingsIntent.DictionarySelectTab(target))
                                }
                            },
                            onDragCancel = { dragOffset = 0f }
                        )
                    }
            ) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        translationX = dragOffset
                        val fraction = abs(dragOffset) / max(1f, contentWidth)
                        alpha = 1f - min(0.32f, fraction * 0.38f)
                    }
                ) {
                    if (dict.items.isEmpty()) {
                        DictionaryEmpty(dict, tab, onIntent)
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            itemsIndexed(dict.items, key = { _, word -> word }) { _, word ->
                                DictionaryRow(
                                    word = word,
                                    query = DictionaryModel.normalize(dict.query),
                                    tab = tab,
                                    onBlock = { onIntent(SettingsIntent.DictionaryBlock(word)) },
                                    onUnblock = { onIntent(SettingsIntent.DictionaryUnblock(word)) },
                                    onForget = { onIntent(SettingsIntent.DictionaryForget(word)) }
                                )
                            }
                        }
                    }
                }
            }

            SettingsButton(
                text = stringResource(R.string.variant_final_dict_open_full),
                style = AppButtonStyle.OUTLINED,
                minHeight = 46.dp,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                onClick = { onIntent(SettingsIntent.OpenDictionaryTransfer) }
            )
        }
    }
}

@Composable
private fun DictionaryEmpty(
    dict: DictionaryUiState,
    tab: Int,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val query = DictionaryModel.normalize(dict.query)
    val emptyRes = when (tab) {
        1 -> R.string.variant_final_dict_empty_blocked
        2 -> R.string.variant_final_dict_empty_learned
        else -> R.string.variant_final_dict_empty_user
    }
    val text = if (query.isEmpty()) stringResource(emptyRes)
    else stringResource(R.string.variant_final_dict_empty_filtered)
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AppText(
            text, color = Color(p.muted), size = 13.sp,
            textAlign = TextAlign.Center, lineHeight = 17.sp
        )
        if (query.isNotEmpty() && tab != 1) {
            Spacer(Modifier.height(10.dp))
            SettingsButton(
                text = stringResource(
                    R.string.variant_final_dict_empty_filtered_action, query),
                style = AppButtonStyle.TONAL,
                minHeight = 42.dp,
                onClick = { onIntent(SettingsIntent.DictionarySubmit) }
            )
        }
    }
}

@Composable
private fun DictionaryRow(
    word: String,
    query: String,
    tab: Int,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
    onForget: () -> Unit
) {
    val p = LocalPalette.current
    val subRes = when (tab) {
        1 -> R.string.variant_final_dict_row_blocked
        2 -> R.string.variant_final_dict_row_learned
        else -> R.string.variant_final_dict_row_own
    }
    Column(Modifier.fillMaxWidth().height(65.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f)
                .padding(start = 12.dp, top = 6.dp, end = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                val annotated = remember(word, query, p.ink, p.accentText) {
                    buildAnnotatedString {
                        val range = SearchModel.range(word, query)
                        if (range == null) {
                            append(word)
                        } else {
                            append(word.substring(0, range[0]))
                            withStyle(SpanStyle(color = Color(p.accentText),
                                fontWeight = FontWeight.Bold)) {
                                append(word.substring(range[0], range[1]))
                            }
                            append(word.substring(range[1]))
                        }
                    }
                }
                androidx.compose.material3.Text(
                    text = annotated,
                    color = Color(p.ink),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = LocalAppFont.current,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(1.dp))
                AppText(
                    stringResource(subRes),
                    size = 11.5.sp, color = Color(p.muted),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (tab == 1) {
                DictAction(
                    stringResource(R.string.variant_final_dict_action_unblock),
                    Color(p.ink)
                ) { onUnblock() }
            } else {
                DictAction(
                    stringResource(R.string.variant_final_dict_action_block),
                    Color(p.ink)
                ) { onBlock() }
                Spacer(Modifier.width(4.dp))
                DictAction(
                    stringResource(R.string.variant_final_dict_action_forget),
                    Color(p.warn)
                ) { onForget() }
            }
        }
        HLine(Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun DictAction(label: String, color: Color, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier.widthIn(min = 52.dp).height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(p.cardSoft))
            .border(1.dp, Color(p.line), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(label, color = color, size = 11.5.sp, weight = FontWeight.SemiBold, maxLines = 1)
    }
}
