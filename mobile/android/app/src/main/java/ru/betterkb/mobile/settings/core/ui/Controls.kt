package ru.betterkb.mobile.settings.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.appearance.SettingsPalette

enum class AppButtonStyle { PRIMARY, TONAL, OUTLINED, TEXT, DANGER }

@Composable
fun SettingsButton(
    text: String,
    style: AppButtonStyle = AppButtonStyle.PRIMARY,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconRes: Int? = null,
    minHeight: Dp = 46.dp
) {
    val p = LocalPalette.current
    val container = when (style) {
        AppButtonStyle.PRIMARY -> Color(p.accent)
        AppButtonStyle.TONAL -> Color(p.accentSoft)
        AppButtonStyle.DANGER -> Color(p.warn)
        else -> Color.Transparent
    }
    val contentColor = when (style) {
        AppButtonStyle.PRIMARY -> Color(p.onAccent)
        AppButtonStyle.TONAL -> Color(p.accentText)
        AppButtonStyle.DANGER -> Color(p.card)
        AppButtonStyle.OUTLINED -> Color(p.ink)
        AppButtonStyle.TEXT -> Color(p.ink)
    }
    val shape = RoundedCornerShape(14.dp)
    val m = modifier.heightIn(min = minHeight)
    val contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    val content: @Composable RowScope.() -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (iconRes != null) {
                AppImage(iconRes, null, Modifier.size(16.dp), contentColor)
                Spacer(Modifier.width(6.dp))
            }
            AppText(
                text, color = contentColor, size = 13.sp, weight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
    when (style) {
        AppButtonStyle.TEXT -> TextButton(
            onClick = onClick, modifier = m, enabled = enabled,
            contentPadding = contentPadding, content = content
        )
        AppButtonStyle.OUTLINED -> OutlinedButton(
            onClick = onClick, modifier = m, enabled = enabled, shape = shape,
            border = BorderStroke(1.dp, Color(p.lineStrong)),
            contentPadding = contentPadding,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
            content = content
        )
        else -> Button(
            onClick = onClick, modifier = m, enabled = enabled, shape = shape,
            contentPadding = contentPadding,
            colors = ButtonDefaults.buttonColors(
                containerColor = container,
                contentColor = contentColor,
                disabledContainerColor = Color(p.cardSoft),
                disabledContentColor = Color(p.faint)
            ),
            content = content
        )
    }
}

@Composable
fun AppSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val p = LocalPalette.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color(p.switchThumbOn),
            checkedTrackColor = Color(p.accent),
            checkedBorderColor = Color(p.accent),
            uncheckedThumbColor = Color(p.switchThumbOff),
            uncheckedTrackColor = Color(p.switchTrackOff),
            uncheckedBorderColor = Color(p.lineStrong),
            disabledCheckedThumbColor = Color(p.onAccent),
            disabledCheckedTrackColor = Color(p.line),
            disabledUncheckedThumbColor = Color(p.faint),
            disabledUncheckedTrackColor = Color(p.cardSoft),
            disabledUncheckedBorderColor = Color(p.line)
        )
    )
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            AppText(
                title, size = 14.5.sp, weight = FontWeight.SemiBold,
                color = if (enabled) Color(p.ink) else Color(p.faint)
            )
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                AppText(subtitle, size = 12.sp, color = Color(p.muted), lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        AppSwitch(checked, onCheckedChange, enabled)
    }
}

@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    Row(
        modifier = modifier.fillMaxWidth().height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(p.cardSoft))
            .border(1.dp, Color(p.line), RoundedCornerShape(14.dp))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val shape = RoundedCornerShape(11.dp)
            var m = Modifier.weight(1f).fillMaxHeight().clip(shape)
            if (selected) {
                m = m.background(Color(p.card)).border(1.dp, Color(p.accent), shape)
            }
            Box(
                modifier = m.clickable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                AppText(
                    label,
                    modifier = Modifier.padding(horizontal = 2.dp),
                    color = if (selected) Color(p.ink) else Color(p.muted),
                    size = 11.5.sp,
                    weight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
