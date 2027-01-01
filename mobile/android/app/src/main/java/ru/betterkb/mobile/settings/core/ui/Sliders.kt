package ru.betterkb.mobile.settings.core.ui

import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun AppSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val p = LocalPalette.current
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = SliderDefaults.colors(
            thumbColor = Color(p.accent),
            activeTrackColor = Color(p.accent),
            inactiveTrackColor = Color(p.line),
            activeTickColor = Color(p.onAccent),
            inactiveTickColor = Color(p.faint),
            disabledThumbColor = Color(p.faint),
            disabledActiveTrackColor = Color(p.line),
            disabledInactiveTrackColor = Color(p.cardSoft)
        )
    )
}

/** Slider that keeps drag updates local and commits once on release. */
@Composable
fun CommitSlider(
    value: Float,
    onCommit: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    AppSlider(
        value = local,
        onValueChange = { local = it },
        valueRange = valueRange,
        modifier = modifier,
        steps = steps,
        enabled = enabled,
        onValueChangeFinished = { onCommit(local) }
    )
}
