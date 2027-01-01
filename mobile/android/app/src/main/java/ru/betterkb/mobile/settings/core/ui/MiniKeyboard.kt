package ru.betterkb.mobile.settings.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import ru.betterkb.mobile.settings.appearance.ThemeSpec
import ru.betterkb.mobile.theme.ThemeRoles
import kotlin.math.max

private data class MiniKeyboardPalette(
    val surface: Int,
    val keyBg: Int,
    val keyFg: Int,
    val buttonBg: Int,
    val spaceBg: Int,
    val actionBg: Int,
    val gradient: Boolean
)

@Composable
fun MiniKeyboard(theme: ThemeSpec, modifier: Modifier = Modifier) {
    val colors = remember(theme) {
        val dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark)
        val surface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark)
        MiniKeyboardPalette(
            surface = surface,
            keyBg = ThemeRoles.resolvedFill(theme.keyBg, surface,
                ThemeRoles.keycapFallback(surface, theme.keyFg, dark)),
            keyFg = theme.keyFg,
            buttonBg = ThemeRoles.resolvedFill(theme.buttonBg, surface,
                ThemeRoles.buttonFallback(surface, theme.keyFg, dark)),
            spaceBg = ThemeRoles.resolvedFill(theme.spaceBg, surface,
                ThemeRoles.spaceFallback(surface, theme.keyFg, dark)),
            actionBg = ThemeRoles.resolvedFill(theme.actionBg, surface,
                ThemeRoles.keycapFallback(surface, theme.keyFg, dark)),
            gradient = theme.bg2 != theme.bg1 && theme.bg2 != 0
        )
    }
    val density = LocalDensity.current
    val dp = remember(density) { MiniKeyboardDp(density.density) }
    Canvas(modifier = modifier) {
        val radius = dp.px(16f)
        drawRoundRect(
            color = Color(colors.surface),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(radius, radius)
        )
        if (colors.gradient) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    listOf(Color(theme.bg1), Color(theme.bg2)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                ),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(radius, radius)
            )
        }
        val padX = dp.px(9f)
        val padTop = dp.px(8f)
        val padBottom = dp.px(9f)
        val gap = dp.px(2.4f)
        val rowGap = dp.px(2.6f)
        val rows = 4
        val usableH = size.height - padTop - padBottom - rowGap * (rows - 1)
        val rowH = max(dp.px(4f), usableH / rows)
        val usableW = size.width - padX * 2f
        val keyRadius = minOf(dp.px(5f), rowH * 0.28f)
        for (row in 0 until rows) {
            val top = padTop + row * (rowH + rowGap)
            when (row) {
                0 -> drawKeys(padX, top, usableW, rowH, gap, keyRadius, 10, colors.keyBg)
                1 -> drawKeys(padX + dp.px(7f), top, usableW - dp.px(14f),
                    rowH, gap, keyRadius, 9, colors.keyBg)
                2 -> drawWeighted(padX, top, usableW, rowH, gap, keyRadius,
                    floatArrayOf(1.25f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1.25f),
                    intArrayOf(colors.buttonBg, colors.keyBg, colors.keyBg,
                        colors.keyBg, colors.keyBg, colors.keyBg, colors.keyBg,
                        colors.keyBg, colors.buttonBg))
                else -> drawWeighted(padX, top, usableW, rowH, gap, keyRadius,
                    floatArrayOf(1.25f, 1f, 4.2f, 1.25f),
                    intArrayOf(colors.buttonBg, colors.buttonBg,
                        colors.spaceBg, colors.actionBg))
            }
        }
    }
}

private class MiniKeyboardDp(density: Float) {
    private val scale = density
    fun px(dp: Float): Float = dp * scale
}

private fun DrawScope.drawKeys(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    gap: Float,
    radius: Float,
    count: Int,
    color: Int
) {
    val keyW = (width - gap * (count - 1)) / count
    for (i in 0 until count) {
        val x = left + i * (keyW + gap)
        drawRoundRect(
            color = Color(color),
            topLeft = Offset(x, top),
            size = Size(keyW, height),
            cornerRadius = CornerRadius(radius, radius)
        )
    }
}

private fun DrawScope.drawWeighted(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    gap: Float,
    radius: Float,
    weights: FloatArray,
    colors: IntArray
) {
    var total = 0f
    for (w in weights) total += w
    val usable = width - gap * (weights.size - 1)
    var x = left
    for (i in weights.indices) {
        val keyW = usable * (weights[i] / total)
        drawRoundRect(
            color = Color(colors[i]),
            topLeft = Offset(x, top),
            size = Size(keyW, height),
            cornerRadius = CornerRadius(radius, radius)
        )
        x += keyW + gap
    }
}
