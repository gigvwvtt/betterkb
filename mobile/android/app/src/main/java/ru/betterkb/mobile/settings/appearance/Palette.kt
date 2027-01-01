package ru.betterkb.mobile.settings.appearance

import androidx.compose.runtime.Immutable
import ru.betterkb.mobile.theme.ThemeRoles
import kotlin.math.abs

/** Immutable snapshot of keyboard theme colors. */
@Immutable
data class ThemeSpec(
    val key: String = "",
    val name: String = "Fresh",
    val dark: Boolean = false,
    val bg1: Int = 0xFFF8FAFC.toInt(),
    val bg2: Int = 0xFFF8FAFC.toInt(),
    val keyBg: Int = 0xFFE3EFEF.toInt(),
    val keyFg: Int = 0xFF1F2937.toInt(),
    val buttonBg: Int = 0xFFD7E9E8.toInt(),
    val actionBg: Int = 0xFF0F766E.toInt(),
    val actionFg: Int = 0xFFFFFFFF.toInt(),
    val spaceBg: Int = 0xFFD7E9E8.toInt(),
    val suggestionFg: Int = 0xFF4B5563.toInt(),
    val swipe: Int = 0xFF14B8A6.toInt(),
    val companionIsDark: Boolean = false
)

/** Shell palette derived from the active keyboard theme with readable contrast. */
@Immutable
data class SettingsPalette(
    val dark: Boolean,
    val bg: Int,
    val card: Int,
    val cardSoft: Int,
    val input: Int,
    val ink: Int,
    val muted: Int,
    val faint: Int,
    val line: Int,
    val lineStrong: Int,
    val accent: Int,
    val onAccent: Int,
    val accentText: Int,
    val accentSoft: Int,
    val teal: Int,
    val tealSoft: Int,
    val warn: Int,
    val warnSoft: Int,
    val amber: Int,
    val amberSoft: Int,
    val inverseBg: Int,
    val inverseInk: Int,
    val inverseMuted: Int,
    val inverseAccent: Int,
    val switchTrackOff: Int,
    val switchThumbOn: Int,
    val switchThumbOff: Int
) {
    fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)

    companion object {
        fun from(theme: ThemeSpec): SettingsPalette {
            val dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark)
            var surface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark)
            if (!ThemeRoles.opaque(surface)) {
                surface = if (dark) 0xFF121418.toInt() else 0xFFF4EFE6.toInt()
            }
            val bg = surface
            val ink = readableColor(bg, theme.keyFg, ThemeRoles.contrastInk(bg), 7.0)
            val card = if (dark) ThemeRoles.blendColor(bg, 0xFFFFFFFF.toInt(), 0.08f)
            else ThemeRoles.blendColor(bg, 0xFFFFFFFF.toInt(), 0.70f)
            val cardSoft = if (dark) ThemeRoles.blendColor(bg, 0xFFFFFFFF.toInt(), 0.13f)
            else ThemeRoles.blendColor(bg, ink, 0.06f)
            val input = if (dark) ThemeRoles.blendColor(bg, 0xFFFFFFFF.toInt(), 0.04f)
            else ThemeRoles.blendColor(bg, 0xFFFFFFFF.toInt(), 0.55f)
            val line = if (dark) ThemeRoles.blendColor(bg, 0xFFFFFFFF.toInt(), 0.18f)
            else ThemeRoles.blendColor(bg, ink, 0.14f)
            val lineStrong = if (dark) ThemeRoles.blendColor(bg, 0xFFFFFFFF.toInt(), 0.32f)
            else ThemeRoles.blendColor(bg, ink, 0.28f)
            val muted = readableColor(card, ThemeRoles.blendColor(ink, bg, 0.35f), ink, 4.5)
            val faint = readableColor(card, ThemeRoles.blendColor(ink, bg, 0.58f), ink, 3.0)

            var accent = ThemeRoles.resolvedFill(theme.actionBg, bg,
                ThemeRoles.keycapFallback(bg, ink, dark))
            if (close(accent, bg, 18)) {
                accent = ThemeRoles.resolvedFill(theme.buttonBg, bg,
                    ThemeRoles.keycapFallback(bg, ink, dark))
            }
            if (close(accent, bg, 18)) {
                accent = ThemeRoles.resolvedFill(theme.swipe, bg,
                    if (dark) 0xFFFF8A65.toInt() else 0xFFC23A12.toInt())
            }
            if (close(accent, bg, 12)) {
                accent = if (dark) 0xFFFF8A65.toInt() else 0xFFC23A12.toInt()
            }
            val onAccent = readableColor(accent,
                if (theme.actionFg == 0) ThemeRoles.contrastInk(accent) else theme.actionFg,
                ThemeRoles.contrastInk(accent), 4.5)
            val accentText = readableColor(card, accent, ink, 4.5)
            val accentSoft = if (dark) ThemeRoles.blendColor(bg, accent, 0.22f)
            else ThemeRoles.blendColor(card, accent, 0.14f)
            val teal = readableColor(card,
                if (dark) 0xFF7FE0D2.toInt() else 0xFF0F766E.toInt(), ink, 4.5)
            val tealSoft = ThemeRoles.blendColor(card, teal, if (dark) 0.22f else 0.12f)
            val warn = readableColor(card,
                if (dark) 0xFFFF8A80.toInt() else 0xFFB3261E.toInt(), ink, 4.5)
            val warnSoft = ThemeRoles.blendColor(card, warn, if (dark) 0.24f else 0.12f)
            val amber = readableColor(card,
                if (dark) 0xFFFFD180.toInt() else 0xFF7A5410.toInt(), ink, 4.5)
            val amberSoft = ThemeRoles.blendColor(card, amber, if (dark) 0.24f else 0.14f)
            val inverseBg = if (dark) ThemeRoles.blendColor(bg, 0xFFFFFFFF.toInt(), 0.10f) else ink
            val inverseInk = readableColor(inverseBg, if (dark) ink else card,
                ThemeRoles.contrastInk(inverseBg), 7.0)
            val inverseMuted = readableColor(inverseBg,
                ThemeRoles.blendColor(inverseInk, inverseBg, 0.32f), inverseInk, 4.5)
            val inverseAccent = readableColor(inverseBg, accent, inverseInk, 4.5)
            val trackOff = if (dark) ThemeRoles.blendColor(bg, ink, 0.32f)
            else ThemeRoles.blendColor(bg, ink, 0.22f)
            return SettingsPalette(
                dark, bg, card, cardSoft, input, ink, muted, faint, line, lineStrong,
                accent, onAccent, accentText, accentSoft, teal, tealSoft, warn, warnSoft,
                amber, amberSoft, inverseBg, inverseInk, inverseMuted, inverseAccent,
                trackOff, onAccent, card
            )
        }

        private fun close(a: Int, b: Int, channelDelta: Int): Boolean {
            val dr = abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF))
            val dg = abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF))
            val db = abs((a and 0xFF) - (b and 0xFF))
            return dr <= channelDelta && dg <= channelDelta && db <= channelDelta
        }

        fun readableColor(bg: Int, preferred: Int, fallback: Int, minContrast: Double): Int {
            val solidBg = if (ThemeRoles.opaque(bg)) bg else 0xFF000000.toInt()
            val candidate = if ((preferred ushr 24) == 0) fallback
            else ThemeRoles.compositeOver(preferred, solidBg)
            if (ThemeRoles.contrast(solidBg, candidate) >= minContrast) return candidate
            var target = ThemeRoles.contrastInk(solidBg)
            if ((fallback ushr 24) != 0) {
                val solidFallback = ThemeRoles.compositeOver(fallback, solidBg)
                if (ThemeRoles.contrast(solidBg, solidFallback) >= minContrast) {
                    target = solidFallback
                }
            }
            for (i in 1..10) {
                val mixed = ThemeRoles.compositeOver(
                    ThemeRoles.blendColor(candidate, target, i / 10f), solidBg)
                if (ThemeRoles.contrast(solidBg, mixed) >= minContrast) return mixed
            }
            return target
        }
    }
}

/** Pure theme selection rules shared with the shell and unit tests. */
object ThemeStateModel {
    fun normalizeStored(stored: String?): String {
        if (stored == null) return ""
        val value = stored.trim()
        if (value.isEmpty()) return ""
        return if (ru.betterkb.mobile.theme.ThemeResolver.isSystem(value)) {
            ru.betterkb.mobile.theme.ThemeResolver.SYSTEM_KEY
        } else value
    }

    fun selectedKey(storedPref: String?, engineThemeKey: String?): String {
        val stored = normalizeStored(storedPref)
        if (stored.isNotEmpty()) return stored
        return engineThemeKey?.trim() ?: ""
    }

    fun resolveRequested(storedPref: String?, nightMode: Boolean): String {
        val stored = normalizeStored(storedPref)
        if (stored.isEmpty()) return ""
        return ru.betterkb.mobile.theme.ThemeResolver.resolveRequestedKey(stored, nightMode)
    }

    fun storedAfterSelection(requestedStored: String?, resolvedKey: String?): String {
        if (ru.betterkb.mobile.theme.ThemeResolver.isSystem(requestedStored)) {
            return ru.betterkb.mobile.theme.ThemeResolver.SYSTEM_KEY
        }
        return resolvedKey ?: ""
    }

    fun matches(storedPref: String?, themeKey: String?, isSystemEntry: Boolean): Boolean {
        val stored = normalizeStored(storedPref)
        if (stored.isEmpty() || themeKey == null) return false
        if (isSystemEntry) {
            return ru.betterkb.mobile.theme.ThemeResolver.SYSTEM_KEY == stored
        }
        return stored == themeKey
    }
}
