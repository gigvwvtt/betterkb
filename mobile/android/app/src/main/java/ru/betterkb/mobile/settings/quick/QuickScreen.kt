package ru.betterkb.mobile.settings.quick

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.appearance.ThemeChoiceUi
import ru.betterkb.mobile.settings.appearance.ThemeSpec
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SettingsTopBar
import kotlin.math.floor
import kotlin.math.roundToInt

@Composable
fun QuickScreen(
    quick: QuickUiState,
    currentTheme: ThemeSpec,
    themes: List<ThemeChoiceUi>,
    onAction: (QuickAction) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    val density = LocalDensity.current
    val active = quick.active
    val drag = remember { QuickDragState() }
    val dragAction = drag.action
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    var listPos by remember { mutableStateOf(Offset.Zero) }
    var listWidthPx by remember { mutableIntStateOf(0) }
    val rowHeightPx = with(density) { 72.dp.toPx() }
    val rowPitchPx = with(density) { 80.dp.toPx() }

    val onPreviewOpen = remember(onAction) {
        { action: String -> onAction(QuickAction.PreviewOpen(action)) }
    }
    val onPreviewClose = remember(onAction) { { onAction(QuickAction.PreviewClose) } }
    val onHide = remember(onAction) { { action: String -> onAction(QuickAction.Hide(action)) } }
    val onRestore = remember(onAction) {
        { action: String -> onAction(QuickAction.Restore(action)) }
    }
    val onDragStarted = remember(onAction) {
        { action: String -> onAction(QuickAction.DragStarted(action)) }
    }
    val onDrop = remember(onAction) {
        { action: String, from: Int, target: Int, over: Boolean, commit: Boolean ->
            onAction(QuickAction.Drop(action, from, target, over, commit))
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color(p.bg))
            .onGloballyPositioned { rootPos = it.positionInRoot() }
    ) {
        Column(Modifier.fillMaxSize()) {
            SettingsTopBar(
                title = stringResource(R.string.variant_final_quick_title),
                showBack = true,
                onBack = onBack
            )
            Column(
                Modifier.fillMaxSize().weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp).padding(bottom = 28.dp)
            ) {
                AppText(
                    stringResource(R.string.variant_final_quick_note),
                    size = 12.5.sp, color = Color(p.muted), lineHeight = 15.sp
                )
                QuickPlacementPreview(active, Modifier.padding(top = 10.dp))
                AppText(
                    stringResource(R.string.variant_final_quick_count, active.size,
                        QuickActionsModel.ACTIONS.size),
                    size = 14.5.sp, weight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                )
                Column(
                    Modifier.fillMaxWidth().onGloballyPositioned {
                        listPos = it.positionInRoot()
                        listWidthPx = it.size.width
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (active.isEmpty()) {
                            AppText(
                                stringResource(R.string.variant_final_quick_active_empty),
                                size = 12.5.sp, color = Color(p.muted)
                            )
                        }
                        active.forEach { action ->
                            val dragging = dragAction == action
                            QuickActiveRow(
                                action = action,
                                interactive = true,
                                modifier = Modifier.fillMaxWidth().height(72.dp)
                                    .alpha(if (dragging) 0.18f else 1f),
                                onPreview = { onPreviewOpen(action) },
                                onHide = { onHide(action) },
                                onDragStart = {
                                    val index = active.indexOf(action)
                                    if (index >= 0) {
                                        onDragStarted(action)
                                        drag.start(action, index)
                                    }
                                },
                                onDragMove = { total ->
                                    val size = active.size
                                    val from = drag.fromIndex
                                    if (from >= 0 && size > 0) {
                                        val center =
                                            from * rowPitchPx + rowHeightPx / 2f + total
                                        val gap = floor(center / rowPitchPx).toInt()
                                            .coerceIn(0, size)
                                        val target = QuickActionsModel.destinationForGap(
                                            from, gap, size)
                                        val overDrop = center >
                                            size * rowPitchPx - rowHeightPx * 0.2f
                                        drag.update(total, target, overDrop)
                                    }
                                },
                                onDragEnd = { commit ->
                                    val actionName = drag.action
                                    val from = drag.fromIndex
                                    val target = drag.targetIndex
                                    val over = drag.overDrop
                                    drag.reset()
                                    if (actionName != null) {
                                        onDrop(actionName, from, target, over, commit)
                                    }
                                }
                            )
                        }
                    }
                    QuickDropZone(drag)
                }
                HLine(Modifier.padding(top = 10.dp, bottom = 10.dp))
                SectionTitle(stringResource(R.string.variant_final_quick_hidden_section))
                QuickHiddenList(
                    quick = quick,
                    onPreview = onPreviewOpen,
                    onRestore = onRestore
                )
            }
        }
        if (dragAction != null) {
            val leftPx = (listPos.x - rootPos.x).roundToInt()
            val topBasePx = (listPos.y - rootPos.y + drag.fromIndex * rowPitchPx).roundToInt()
            val widthDp = with(density) {
                if (listWidthPx > 0) listWidthPx.toDp() else 320.dp
            }
            QuickActiveRow(
                action = dragAction,
                interactive = false,
                modifier = Modifier
                    .offset {
                        IntOffset(leftPx, topBasePx + drag.offsetY.roundToInt())
                    }
                    .width(widthDp)
                    .height(72.dp)
                    .zIndex(10f),
                onPreview = {},
                onHide = {},
                onDragStart = {},
                onDragMove = {},
                onDragEnd = {},
                overlay = true
            )
        }
    }

    val preview = quick.previewAction
    if (preview != null) {
        QuickPreviewSheet(
            quick = quick,
            action = preview,
            themes = themes,
            currentTheme = currentTheme,
            onDismiss = onPreviewClose
        )
    }
}
