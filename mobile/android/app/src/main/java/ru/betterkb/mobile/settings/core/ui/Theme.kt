package ru.betterkb.mobile.settings.core.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.settings.appearance.SettingsPalette
import ru.betterkb.mobile.settings.appearance.ThemeSpec
import ru.betterkb.mobile.ui.KeyboardFonts

val LocalPalette = staticCompositionLocalOf { SettingsPalette.from(ThemeSpec()) }
val LocalAppFont = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

@Composable
fun rememberAssetFontFamily(file: String): FontFamily {
    val context = LocalContext.current
    return remember(file) {
        try {
            val normal = Font(
                path = "data/fonts/$file",
                assetManager = context.assets,
                weight = FontWeight.Normal
            )
            val boldFile = KeyboardFonts.boldFileFor(file) ?: file
            val bold = Font(
                path = "data/fonts/$boldFile",
                assetManager = context.assets,
                weight = FontWeight.Bold
            )
            FontFamily(normal, bold)
        } catch (t: Throwable) {
            FontFamily.Default
        }
    }
}

@Composable
fun SettingsTheme(palette: SettingsPalette, content: @Composable () -> Unit) {
    val font = rememberAssetFontFamily("Manrope-Medium.ttf")
    val scheme = remember(palette) {
        if (palette.dark) {
            darkColorScheme(
                primary = Color(palette.accent),
                onPrimary = Color(palette.onAccent),
                primaryContainer = Color(palette.accentSoft),
                onPrimaryContainer = Color(palette.ink),
                secondary = Color(palette.teal),
                onSecondary = Color(palette.bg),
                tertiary = Color(palette.amber),
                onTertiary = Color(palette.bg),
                background = Color(palette.bg),
                onBackground = Color(palette.ink),
                surface = Color(palette.card),
                onSurface = Color(palette.ink),
                surfaceVariant = Color(palette.cardSoft),
                onSurfaceVariant = Color(palette.muted),
                outline = Color(palette.lineStrong),
                outlineVariant = Color(palette.line),
                error = Color(palette.warn),
                onError = Color(palette.card)
            )
        } else {
            lightColorScheme(
                primary = Color(palette.accent),
                onPrimary = Color(palette.onAccent),
                primaryContainer = Color(palette.accentSoft),
                onPrimaryContainer = Color(palette.ink),
                secondary = Color(palette.teal),
                onSecondary = Color(palette.bg),
                tertiary = Color(palette.amber),
                onTertiary = Color(palette.bg),
                background = Color(palette.bg),
                onBackground = Color(palette.ink),
                surface = Color(palette.card),
                onSurface = Color(palette.ink),
                surfaceVariant = Color(palette.cardSoft),
                onSurfaceVariant = Color(palette.muted),
                outline = Color(palette.lineStrong),
                outlineVariant = Color(palette.line),
                error = Color(palette.warn),
                onError = Color(palette.card)
            )
        }
    }
    val textStyle = remember(palette.ink, font) {
        TextStyle(fontFamily = font, color = Color(palette.ink), fontSize = 14.sp)
    }
    CompositionLocalProvider(LocalPalette provides palette, LocalAppFont provides font) {
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(LocalTextStyle provides textStyle) {
                content()
            }
        }
    }
}
