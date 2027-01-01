package ru.betterkb.mobile.settings.quick

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SettingsButton
import ru.betterkb.mobile.settings.core.ui.SettingsLabels

@Composable
fun QuickActiveRow(
    action: String,
    interactive: Boolean,
    modifier: Modifier = Modifier,
    onPreview: () -> Unit,
    onHide: () -> Unit,
    onDragStart: () -> Unit,
    onDragMove: (Float) -> Unit,
    onDragEnd: (Boolean) -> Unit,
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
            modifier = Modifier.fillMaxSize()
                .padding(start = 4.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (interactive) {
                QuickDragHandle(
                    action = action,
                    label = label,
                    onDragStart = onDragStart,
                    onDragMove = onDragMove,
                    onDragEnd = onDragEnd
                )
            } else {
                Box(Modifier.size(44.dp, 48.dp), contentAlignment = Alignment.Center) {
                    AppImage(
                        R.drawable.variant_final_ic_drag, null,
                        Modifier.size(24.dp), Color(p.muted)
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                AppText(
                    label, size = 15.sp, weight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AppText(
                    sub, size = 12.sp, color = Color(p.muted), maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
private fun QuickDragHandle(
    action: String,
    label: String,
    onDragStart: () -> Unit,
    onDragMove: (Float) -> Unit,
    onDragEnd: (Boolean) -> Unit
) {
    val p = LocalPalette.current
    val latestStart by rememberUpdatedState(onDragStart)
    val latestMove by rememberUpdatedState(onDragMove)
    val latestEnd by rememberUpdatedState(onDragEnd)
    Box(
        modifier = Modifier.size(44.dp, 48.dp)
            .pointerInput(action) {
                var total = 0f
                detectDragGestures(
                    onDragStart = {
                        total = 0f
                        latestStart()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        total += dragAmount.y
                        latestMove(total)
                    },
                    onDragEnd = { latestEnd(true) },
                    onDragCancel = { latestEnd(false) }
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
}

@Composable
fun QuickDropZone(drag: QuickDragState, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = drag.action != null,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        val overDrop = drag.overDrop
        AppCard(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            background = if (overDrop) Color(LocalPalette.current.accentSoft)
            else Color(LocalPalette.current.card),
            borderColor = Color(LocalPalette.current.accent),
            borderWidth = if (overDrop) 3.dp else 2.dp,
            radius = 18.dp
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 50.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppImage(
                    R.drawable.variant_final_ic_down, null,
                    Modifier.size(20.dp), Color(LocalPalette.current.accent)
                )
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

@Composable
fun QuickHiddenList(
    quick: QuickUiState,
    onPreview: (String) -> Unit,
    onRestore: (String) -> Unit
) {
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
                        .clickable { onPreview(action) }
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
                        onClick = { onRestore(action) }
                    )
                }
            }
        }
    }
}
