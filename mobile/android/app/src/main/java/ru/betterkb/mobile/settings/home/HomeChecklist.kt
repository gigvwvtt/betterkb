package ru.betterkb.mobile.settings.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.MutedPill
import ru.betterkb.mobile.settings.core.ui.TextFieldInput

@Composable
fun ChecklistCard(
    hasText: Boolean,
    enabled: Boolean,
    selected: Boolean,
    allDone: Boolean,
    testText: String,
    testFocus: FocusRequester,
    onEnableClick: () -> Unit,
    onPickClick: () -> Unit,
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
                onClick = onEnableClick
            )
            StepRow(
                2,
                stringResource(R.string.variant_final_step_pick),
                stringResource(R.string.variant_final_step_pick_sub),
                selected,
                onClick = onPickClick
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
