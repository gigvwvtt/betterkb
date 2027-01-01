package ru.betterkb.mobile.composepoc

import android.app.Activity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import ru.betterkb.mobile.engine.Engine
import ru.betterkb.mobile.theme.ThemeRoles

@Immutable
internal data class PocThemeColors(
    val surface: Int,
    val keyBg: Int,
    val keyFg: Int,
    val buttonBg: Int,
    val buttonFg: Int,
    val actionBg: Int,
    val actionFg: Int,
    val spaceBg: Int,
    val spaceFg: Int,
    val suggestionFg: Int,
    val selectedFg: Int,
    val inkFg: Int,
    val outline: Int,
    val dark: Boolean,
)

internal object PocThemeMapper {
    fun colors(theme: Engine.Theme): PocThemeColors {
        val dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark)
        val surface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark)
        val inkFg = ThemeRoles.readable(surface, theme.keyFg, ThemeRoles.contrastInk(surface))
        val secondary = ThemeRoles.readable(surface, theme.suggestionFg, inkFg)
        val keyBg = ThemeRoles.resolvedFill(theme.keyBg, surface,
            ThemeRoles.keycapFallback(surface, theme.keyFg, dark))
        val keyFg = ThemeRoles.readable(keyBg, theme.keyFg, inkFg)
        val buttonBg = ThemeRoles.resolvedFill(theme.buttonBg, surface,
            ThemeRoles.buttonFallback(surface, theme.keyFg, dark))
        val buttonFg = ThemeRoles.readable(buttonBg, theme.buttonFg, inkFg)
        val spaceBg = ThemeRoles.resolvedFill(theme.spaceBg, surface,
            ThemeRoles.spaceFallback(surface, theme.keyFg, dark))
        val spaceFg = ThemeRoles.readable(spaceBg, theme.spaceFg, inkFg)
        val actionBg = ThemeRoles.resolvedFill(theme.actionBg, surface,
            ThemeRoles.keycapFallback(surface, theme.keyFg, dark))
        val actionFg = ThemeRoles.readable(actionBg, theme.actionFg, inkFg)
        val selectedFg = ThemeRoles.readable(surface, theme.selectedFg, actionBg)
        val outline = ThemeRoles.outlineColor(theme.keyFg, theme.hoverFg, surface, dark)
        return PocThemeColors(
            surface = surface,
            keyBg = keyBg,
            keyFg = keyFg,
            buttonBg = buttonBg,
            buttonFg = buttonFg,
            actionBg = actionBg,
            actionFg = actionFg,
            spaceBg = spaceBg,
            spaceFg = spaceFg,
            suggestionFg = secondary,
            selectedFg = selectedFg,
            inkFg = inkFg,
            outline = outline,
            dark = dark,
        )
    }

    fun defaultColors(): PocThemeColors = colors(Engine.Theme())
}

@Composable
internal fun ComposePocTheme(colors: PocThemeColors, content: @Composable () -> Unit) {
    val scheme = themeScheme(colors)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity
            val window = activity?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !colors.dark
                controller.isAppearanceLightNavigationBars = !colors.dark
            }
        }
    }
    MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
}

private fun themeScheme(c: PocThemeColors): ColorScheme {
    val surface = Color(c.surface)
    val onSurface = Color(c.inkFg)
    val primary = Color(c.actionBg)
    val onPrimary = Color(c.actionFg)
    val keyContainer = Color(c.keyBg)
    val onKeyContainer = Color(c.keyFg)
    val buttonContainer = Color(c.buttonBg)
    val onButtonContainer = Color(c.buttonFg)
    val variant = Color(c.buttonBg)
    val onVariant = Color(c.suggestionFg)
    val outline = Color(c.outline)
    return if (c.dark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = keyContainer,
            onPrimaryContainer = onKeyContainer,
            secondary = Color(c.selectedFg),
            onSecondary = onPrimary,
            secondaryContainer = buttonContainer,
            onSecondaryContainer = onButtonContainer,
            tertiary = Color(c.selectedFg),
            onTertiary = onPrimary,
            background = surface,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = variant,
            onSurfaceVariant = onVariant,
            surfaceContainerLowest = surface,
            surfaceContainerLow = surface,
            surfaceContainer = variant,
            surfaceContainerHigh = keyContainer,
            surfaceContainerHighest = keyContainer,
            outline = outline,
            outlineVariant = outline,
            surfaceTint = primary,
            inverseSurface = onSurface,
            inverseOnSurface = surface,
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = keyContainer,
            onPrimaryContainer = onKeyContainer,
            secondary = Color(c.selectedFg),
            onSecondary = onPrimary,
            secondaryContainer = buttonContainer,
            onSecondaryContainer = onButtonContainer,
            tertiary = Color(c.selectedFg),
            onTertiary = onPrimary,
            background = surface,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = variant,
            onSurfaceVariant = onVariant,
            surfaceContainerLowest = surface,
            surfaceContainerLow = surface,
            surfaceContainer = variant,
            surfaceContainerHigh = keyContainer,
            surfaceContainerHighest = keyContainer,
            outline = outline,
            outlineVariant = outline,
            surfaceTint = primary,
            inverseSurface = onSurface,
            inverseOnSurface = surface,
        )
    }
}
