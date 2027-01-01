package ru.betterkb.mobile.settings.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.theme.ThemeRoles
import kotlin.math.floor
import kotlin.math.roundToInt

@Composable
fun QuickScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val density = LocalDensity.current
    val quick = state.quick
    val active = quick.active
    val drag = quick.drag
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    var listPos by remember { mutableStateOf(Offset.Zero) }
    var listWidthPx by remember { mutableIntStateOf(0) }
    val rowHeightPx = with(density) { 72.dp.toPx() }
    val rowPitchPx = with(density) { 80.dp.toPx() }

    Box(
        Modifier.fillMaxSize().background(Color(p.bg))
            .onGloballyPositioned { rootPos = it.positionInRoot() }
    ) {
        Column(Modifier.fillMaxSize()) {
            SettingsTopBar(
                title = stringResource(R.string.variant_final_quick_title),
                showBack = true,
                onBack = { onIntent(SettingsIntent.Back) }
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
                        active.forEachIndexed { index, action ->
                            val dragging = drag?.action == action
                            QuickActiveRow(
                                action = action,
                                interactive = true,
                                modifier = Modifier.fillMaxWidth().height(72.dp)
                                    .alpha(if (dragging) 0.18f else 1f),
                                onPreview = {
                                    onIntent(SettingsIntent.QuickPreviewOpen(action))
                                },
                                onHide = { onIntent(SettingsIntent.QuickHide(action)) },
                                onDragStart = {
                                    onIntent(SettingsIntent.QuickDragStart(action))
                                },
                                onDragMove = { total ->
                                    val size = active.size
                                    val from = active.indexOf(action)
                                    if (from >= 0 && size > 0) {
                                        val center = from * rowPitchPx + rowHeightPx / 2f + total
                                        val gap = floor(center / rowPitchPx).toInt()
                                            .coerceIn(0, size)
                                        val target = QuickActionsModel.destinationForGap(
                                            from, gap, size)
                                        val overDrop = center >
                                            size * rowPitchPx - rowHeightPx * 0.2f
                                        onIntent(SettingsIntent.QuickDragUpdate(
                                            total, target, overDrop))
                                    }
                                },
                                onDragEnd = { commit ->
                                    onIntent(SettingsIntent.QuickDragEnd(commit))
                                },
                                rowPitchPx = rowPitchPx,
                                rowHeightPx = rowHeightPx
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = drag != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        AppCard(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            background = if (drag?.overDrop == true) Color(p.accentSoft)
                            else Color(p.card),
                            borderColor = Color(p.accent),
                            borderWidth = if (drag?.overDrop == true) 3.dp else 2.dp,
                            radius = 18.dp
                        ) {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 50.dp)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppImage(R.drawable.variant_final_ic_down, null,
                                    Modifier.size(20.dp), Color(p.accent))
                                Spacer(Modifier.width(10.dp))
                                AppText(
                                    stringResource(R.string.variant_final_quick_drop_hide),
                                    size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                HLine(Modifier.padding(top = 10.dp, bottom = 10.dp))
                SectionTitle(stringResource(R.string.variant_final_quick_hidden_section))
                QuickHiddenList(quick, onIntent)
            }
        }
        if (drag != null) {
            val fromIndex = active.indexOf(drag.action).coerceAtLeast(0)
            val widthDp = with(density) {
                if (listWidthPx > 0) listWidthPx.toDp() else 320.dp
            }
            val leftDp = with(density) { (listPos.x - rootPos.x).toDp() }
            val topDp = with(density) {
                (listPos.y - rootPos.y + fromIndex * rowPitchPx + drag.offsetY).toDp()
            }
            QuickActiveRow(
                action = drag.action,
                interactive = false,
                modifier = Modifier
                    .offset(x = leftDp, y = topDp)
                    .width(widthDp)
                    .height(72.dp)
                    .zIndex(10f),
                onPreview = {},
                onHide = {},
                onDragStart = {},
                onDragMove = {},
                onDragEnd = {},
                rowPitchPx = rowPitchPx,
                rowHeightPx = rowHeightPx,
                overlay = true
            )
        }
    }

    val preview = quick.previewAction
    if (preview != null) {
        QuickPreviewSheet(state, preview) {
            onIntent(SettingsIntent.QuickPreviewClose)
        }
    }
}

@Composable
private fun QuickActiveRow(
    action: String,
    interactive: Boolean,
    modifier: Modifier = Modifier,
    onPreview: () -> Unit,
    onHide: () -> Unit,
    onDragStart: () -> Unit,
    onDragMove: (Float) -> Unit,
    onDragEnd: (Boolean) -> Unit,
    rowPitchPx: Float,
    rowHeightPx: Float,
    overlay: Boolean = false
) {
    val p = LocalPalette.current
    val label = stringResource(SettingsLabels.quickLabelRes(action))
    val sub = stringResource(SettingsLabels.quickSubRes(action))
    AppCard(
        modifier = modifier,
        background = Color(p.card),
        borderColor = Color(if (overlay) p.accent else p.line),
        borderWidth = if (overlay) 1.5.dp else 1.dp,
        radius = 18.dp,
        onClick = if (interactive) onPreview else null
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 4.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (interactive) {
                Box(
                    modifier = Modifier.size(44.dp, 48.dp)
                        .pointerInput(action, rowPitchPx, rowHeightPx) {
                            var total = 0f
                            detectDragGestures(
                                onDragStart = {
                                    total = 0f
                                    onDragStart.invoke()
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    total += dragAmount.y
                                    onDragMove(total)
                                },
                                onDragEnd = { onDragEnd(true) },
                                onDragCancel = { onDragEnd(false) }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AppImage(
                        R.drawable.variant_final_ic_drag,
                        stringResource(R.string.variant_final_quick_drag_cd, label),
                        Modifier.size(24.dp), Color(p.muted)
                    )
                }
            } else {
                Box(
                    Modifier.size(44.dp, 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppImage(R.drawable.variant_final_ic_drag, null,
                        Modifier.size(24.dp), Color(p.muted))
                }
            }
            Column(Modifier.weight(1f)) {
                AppText(label, size = 15.sp, weight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                AppText(sub, size = 12.sp, color = Color(p.muted), maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            if (interactive) {
                SettingsButton(
                    text = stringResource(R.string.variant_final_quick_hide),
                    style = AppButtonStyle.TEXT,
                    minHeight = 40.dp,
                    onClick = onHide
                )
            } else {
                AppText(
                    stringResource(R.string.variant_final_quick_hide),
                    color = Color(p.muted), size = 13.sp, weight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickPlacementPreview(active: List<String>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    AppCard(modifier = modifier, background = Color(p.cardSoft), radius = 18.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                AppText(
                    stringResource(R.string.variant_final_quick_placement_title),
                    color = Color(p.accentText), size = 11.5.sp, weight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(3.dp))
                AppText(
                    stringResource(R.string.variant_final_quick_placement_sub),
                    size = 11.5.sp, color = Color(p.ink), lineHeight = 13.sp, maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.width(104.dp).height(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(p.card))
                    .border(1.dp, Color(p.line), RoundedCornerShape(12.dp))
                    .padding(6.dp)
            ) {
                Column {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        QuickActionsModel.ACTIONS.forEach { action ->
                            val isActive = action in active
                            Box(
                                Modifier.weight(1f).height(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isActive) Color(p.accentSoft) else Color(p.card))
                                    .border(1.dp,
                                        if (isActive) Color(p.accent) else Color(p.line),
                                        RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                AppImage(
                                    SettingsLabels.quickIconRes(action),
                                    stringResource(SettingsLabels.quickLabelRes(action)),
                                    Modifier.size(11.dp),
                                    if (isActive) Color(p.accentText) else Color(p.faint)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        repeat(8) {
                            Box(
                                Modifier.weight(1f).height(9.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(p.cardSoft))
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        repeat(7) { index ->
                            Box(
                                Modifier.weight(if (index == 3) 2.4f else 1f).height(11.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(p.cardSoft))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickHiddenList(quick: QuickUiState, onIntent: (SettingsIntent) -> Unit) {
    val p = LocalPalette.current
    if (quick.hidden.isEmpty()) {
        AppText(
            stringResource(R.string.variant_final_quick_hidden_empty),
            size = 12.5.sp, color = Color(p.muted)
        )
        return
    }
    AppCard(background = Color(p.cardSoft), radius = 18.dp) {
        Column(Modifier.padding(vertical = 4.dp)) {
            quick.hidden.forEachIndexed { index, action ->
                if (index > 0) HLine(Modifier.padding(start = 16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
                        .clickable { onIntent(SettingsIntent.QuickPreviewOpen(action)) }
                        .padding(start = 16.dp, top = 8.dp, end = 10.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        AppText(
                            stringResource(SettingsLabels.quickLabelRes(action)),
                            size = 14.5.sp, weight = FontWeight.SemiBold, maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        AppText(
                            stringResource(SettingsLabels.quickSubRes(action)),
                            size = 12.sp, color = Color(p.muted), maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SettingsButton(
                        text = stringResource(R.string.variant_final_quick_restore),
                        style = AppButtonStyle.TONAL,
                        minHeight = 44.dp,
                        onClick = { onIntent(SettingsIntent.QuickRestore(action)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickPreviewSheet(
    state: SettingsUiState,
    action: String,
    onDismiss: () -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val quick = state.quick
    BottomSheet(onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
                    .background(Color(p.accentSoft)),
                contentAlignment = Alignment.Center
            ) {
                AppImage(SettingsLabels.quickIconRes(action), null,
                    Modifier.size(24.dp), Color(p.accentText))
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
                    "clipboard" -> {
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
                                    AppText(text, size = 12.sp, color = Color(p.ink),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    "editor" -> {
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
                    "launcher" -> {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val labels = listOf("Aa", "B", "C", "D")
                            val seeds = listOf(p.teal, p.amber, p.accent, p.warn)
                            labels.forEachIndexed { index, label ->
                                val fill = ThemeRoles.blendColor(p.card, seeds[index],
                                    if (p.dark) 0.24f else 0.14f)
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
                    "themes" -> {
                        val current = state.engineTheme
                        val second = state.themes.firstOrNull {
                            it.key != current.key && it.key != "system"
                        }?.theme
                        Row(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                MiniKeyboard(current, Modifier.fillMaxWidth().height(76.dp))
                                AppText(
                                    SettingsFormat.themeDisplayName(context, current),
                                    size = 11.sp, color = Color(p.muted), maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            if (second != null) {
                                Column(Modifier.weight(1f)) {
                                    MiniKeyboard(second, Modifier.fillMaxWidth().height(76.dp))
                                    AppText(
                                        SettingsFormat.themeDisplayName(context, second),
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
                    else -> {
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
                                Modifier.fillMaxWidth().heightIn(min = 42.dp)
                                    .padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val fill = ThemeRoles.blendColor(p.card, p.teal,
                                    if (p.dark) 0.20f else 0.12f)
                                Box(
                                    Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                                        .background(Color(fill)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppImage(iconRes, null, Modifier.size(18.dp),
                                        Color(SettingsPalette.readableColor(
                                            fill, p.teal, p.ink, 4.5)))
                                }
                                Spacer(Modifier.width(10.dp))
                                AppText(
                                    stringResource(titleRes),
                                    size = 13.sp, color = Color(p.ink),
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
