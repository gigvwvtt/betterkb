package ru.betterkb.mobile.settings.dictionary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.ConfirmDialog
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SettingsButton
import ru.betterkb.mobile.settings.core.ui.SettingsScaffold
import ru.betterkb.mobile.settings.core.ui.TextFieldInput
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun DictionaryScreen(
    dict: DictionaryUiState,
    onAction: (DictionaryAction) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    val focus = LocalFocusManager.current
    val density = LocalDensity.current
    val tab = dict.tab.coerceIn(0, 2)
    val listState = rememberLazyListState()
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var contentWidth by remember { mutableFloatStateOf(1f) }
    var tabWidth by remember { mutableFloatStateOf(1f) }
    val onQueryChanged = remember(onAction) {
        { value: String -> onAction(DictionaryAction.QueryChanged(value)) }
    }
    val onSubmit = remember(onAction) { { onAction(DictionaryAction.Submit) } }
    val onSelectTab = remember(onAction) {
        { index: Int -> onAction(DictionaryAction.SelectTab(index)) }
    }
    val onBlock = remember(onAction) { { word: String -> onAction(DictionaryAction.Block(word)) } }
    val onUnblock = remember(onAction) {
        { word: String -> onAction(DictionaryAction.Unblock(word)) }
    }
    val onForget = remember(onAction) {
        { word: String -> onAction(DictionaryAction.Forget(word)) }
    }
    val onOpenTransfer = remember(onAction) {
        { onAction(DictionaryAction.OpenTransfer) }
    }

    LaunchedEffect(tab) {
        dragOffset = 0f
        if (dict.items.isNotEmpty()) listState.scrollToItem(0)
    }

    SettingsScaffold(
        title = stringResource(R.string.variant_final_dictionary_title),
        onBack = onBack
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextFieldInput(
                    value = dict.query,
                    onValueChange = onQueryChanged,
                    placeholder = stringResource(R.string.variant_final_dict_search_hint),
                    leadingIconRes = R.drawable.variant_final_ic_search,
                    imeAction = ImeAction.Done,
                    onImeAction = {
                        onSubmit()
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
                        onSubmit()
                        focus.clearFocus()
                    }
                )
            }
            Spacer(Modifier.height(4.dp))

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
                                    onSelectTab(index)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            AppText(
                                label,
                                color = if (selected) Color(p.ink) else Color(p.muted),
                                size = 11.5.sp,
                                weight = if (selected) FontWeight.SemiBold
                                else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Box(
                    Modifier.align(Alignment.BottomStart)
                        .offset {
                            val progress = (tab - dragOffset / max(1f, contentWidth))
                                .coerceIn(0f, 2f)
                            IntOffset((progress * tabWidth).roundToInt(), 0)
                        }
                        .width(with(density) { tabWidth.toDp() }).height(3.dp)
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
                    onClick = { onAction(DictionaryAction.RequestForgetAll) }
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
                                if (target != null) onSelectTab(target)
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
                        DictionaryEmpty(
                            query = DictionaryModel.normalize(dict.query),
                            tab = tab,
                            onSubmit = onSubmit
                        )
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
                                    onBlock = onBlock,
                                    onUnblock = onUnblock,
                                    onForget = onForget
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
                onClick = onOpenTransfer
            )
        }
    }

    if (dict.showForgetConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.variant_final_dict_forget_all_confirm_title),
            message = stringResource(R.string.variant_final_dict_forget_all_confirm_message),
            positive = stringResource(R.string.variant_final_dict_forget_all_confirm_ok),
            onAccept = { onAction(DictionaryAction.ConfirmForgetAll) },
            onDismiss = { onAction(DictionaryAction.DismissForgetAll) }
        )
    }
}
