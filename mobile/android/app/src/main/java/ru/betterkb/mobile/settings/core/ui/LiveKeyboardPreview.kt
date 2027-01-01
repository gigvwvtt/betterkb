package ru.betterkb.mobile.settings.core.ui

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ru.betterkb.mobile.settings.appearance.AppearanceUiState
import ru.betterkb.mobile.settings.appearance.ThemeSpec
import ru.betterkb.mobile.ui.KeyboardView
import kotlin.math.max

/** Live keyboard preview rendered through the existing Java KeyboardView. */
@Composable
fun LiveKeyboardPreview(
    theme: ThemeSpec,
    appearance: AppearanceUiState,
    modifier: Modifier = Modifier,
    onTextChanged: (String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val themeKey = theme.key
    val latestCallback = rememberUpdatedState(onTextChanged)
    val keyboard = remember(themeKey) {
        KeyboardView(context).apply {
            setListener(object : KeyboardView.Listener {
                override fun onTextChanged(text: String) {
                    latestCallback.value(text)
                }
            })
        }
    }
    DisposableEffect(keyboard) {
        keyboard.start()
        onDispose { keyboard.release() }
    }
    var widthPx by remember(keyboard) { mutableIntStateOf(0) }
    var heightPx by remember(themeKey) { mutableIntStateOf(0) }
    var lastBoxed by remember(keyboard) { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(
        keyboard, widthPx, appearance.size, appearance.textSize,
        appearance.font, appearance.transparent, appearance.boxed,
        appearance.keyHints, appearance.spaceLabel, appearance.iconStyle
    ) {
        if (widthPx <= 0) return@LaunchedEffect
        keyboard.setKeyboardSize(appearance.size)
        keyboard.setKeyTextSize(appearance.textSize)
        keyboard.setTransparentKeys(appearance.transparent)
        keyboard.setKeyHintsEnabled(appearance.keyHints)
        keyboard.setSpaceLabelMode(appearance.spaceLabel)
        keyboard.reloadAppearance()
        if (lastBoxed != appearance.boxed) {
            lastBoxed = appearance.boxed
            keyboard.reloadFromState()
        }
        keyboard.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val minH = with(density) { 88.dp.roundToPx() }
        val target = max(minH, keyboard.measuredHeight)
        if (target != heightPx) heightPx = target
    }

    val heightDp = with(density) {
        if (heightPx > 0) heightPx.toDp() else 160.dp
    }
    Box(modifier.fillMaxWidth().onSizeChanged { size ->
        if (size.width != widthPx) widthPx = size.width
    }) {
        AndroidView(
            factory = { keyboard },
            modifier = Modifier.fillMaxWidth().height(heightDp)
        )
    }
}
