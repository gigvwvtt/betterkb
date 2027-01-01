package ru.betterkb.mobile.settings.compose

import ru.betterkb.mobile.theme.ThemeRoles
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Navigation screens in the settings flow. */
enum class SettingsScreen(val key: String, val requiresDebug: Boolean = false) {
    HOME("home"),
    APPEARANCE("appearance"),
    PREVIEW("preview"),
    TEXT("text"),
    PRECISION("precision"),
    SOUND("sound"),
    LANGUAGE("language"),
    GESTURES("gestures"),
    DICTIONARY("dictionary"),
    QUICK("quick"),
    HELP("help"),
    ABOUT("about"),
    LICENSES("licenses"),
    LICENSE_TEXT("license_text"),
    DEVELOPER("developer", requiresDebug = true);

    companion object {
        fun fromKey(key: String?): SettingsScreen? =
            entries.firstOrNull { it.key == key }
    }
}

/** Build-time debug gate shared by navigation, search and the developer screen. */
object DebugGate {
    fun developerAvailable(debug: Boolean): Boolean = debug

    fun canOpen(screen: SettingsScreen, debug: Boolean): Boolean =
        !screen.requiresDebug || debug

    fun shareAvailable(debug: Boolean): Boolean = debug

    fun searchIncludesDeveloper(debug: Boolean): Boolean = debug
}

/** Immutable snapshot of the keyboard theme colors used by the Compose shell. */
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
            if (!ThemeRoles.opaque(surface)) surface = if (dark) 0xFF121418.toInt() else 0xFFF4EFE6.toInt()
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
            val teal = readableColor(card, if (dark) 0xFF7FE0D2.toInt() else 0xFF0F766E.toInt(),
                ink, 4.5)
            val tealSoft = ThemeRoles.blendColor(card, teal, if (dark) 0.22f else 0.12f)
            val warn = readableColor(card, if (dark) 0xFFFF8A80.toInt() else 0xFFB3261E.toInt(),
                ink, 4.5)
            val warnSoft = ThemeRoles.blendColor(card, warn, if (dark) 0.24f else 0.12f)
            val amber = readableColor(card, if (dark) 0xFFFFD180.toInt() else 0xFF7A5410.toInt(),
                ink, 4.5)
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

/** Pure active/hidden and drag-reorder helpers for quick actions. */
object QuickActionsModel {
    val ACTIONS: List<String> = listOf("clipboard", "editor", "launcher", "themes", "settings")

    fun active(saved: List<String>?, all: List<String> = ACTIONS): List<String> {
        val out = ArrayList<String>()
        if (saved != null) {
            for (action in saved) {
                if (action in all && action !in out) out.add(action)
            }
        }
        return out
    }

    fun hidden(active: List<String>?, all: List<String> = ACTIONS): List<String> =
        all.filter { it !in (active ?: emptyList()) }

    fun hide(active: List<String>?, action: String): List<String> =
        (active ?: emptyList()).filter { it != action }

    fun restore(active: List<String>?, action: String, all: List<String> = ACTIONS): List<String> {
        val out = (active ?: emptyList()).toMutableList()
        if (action in all && action !in out) out.add(action)
        return out
    }

    fun move(active: List<String>?, from: Int, to: Int): List<String> {
        val out = (active ?: emptyList()).toMutableList()
        if (from < 0 || from >= out.size || to < 0 || to >= out.size) return out
        val item = out.removeAt(from)
        out.add(to, item)
        return out
    }

    /** Converts a gap index in the original row list to a final move target. */
    fun destinationForGap(from: Int, gap: Int, size: Int): Int {
        if (size <= 0) return 0
        var dest = gap
        if (from >= 0 && dest > from) dest--
        return max(0, min(size - 1, dest))
    }

    data class DropResult(
        val active: List<String>,
        val action: String,
        val fromIndex: Int,
        val targetIndex: Int,
        val moved: Boolean,
        val hid: Boolean
    )

    fun resolveDrop(
        active: List<String>?,
        action: String?,
        fromIndex: Int,
        targetIndex: Int,
        overDrop: Boolean
    ): DropResult {
        val current = active ?: emptyList()
        if (action == null) return DropResult(current, "", fromIndex, targetIndex, false, false)
        if (overDrop) {
            val pos = current.indexOf(action)
            if (pos < 0) return DropResult(current, action, fromIndex, targetIndex, false, false)
            return DropResult(hide(current, action), action, pos, targetIndex, false, true)
        }
        if (targetIndex < 0 || targetIndex >= current.size || targetIndex == fromIndex) {
            return DropResult(current, action, fromIndex, targetIndex, false, false)
        }
        return DropResult(move(current, fromIndex, targetIndex), action, fromIndex,
            targetIndex, true, false)
    }
}

/** Pure navigation stack operations shared with the ViewModel. */
object SettingsNavigation {
    fun push(
        stack: List<SettingsScreen>,
        screen: SettingsScreen,
        debug: Boolean
    ): List<SettingsScreen> {
        if (!DebugGate.canOpen(screen, debug)) return stack
        if (stack.lastOrNull() == screen) return stack
        return stack + screen
    }

    fun pop(stack: List<SettingsScreen>): List<SettingsScreen> =
        if (stack.size > 1) stack.dropLast(1) else stack

    fun openLicense(
        stack: List<SettingsScreen>,
        asset: String
    ): List<SettingsScreen> {
        if (asset.isEmpty()) return stack
        return stack + SettingsScreen.LICENSE_TEXT
    }
}

/** Pure search/filter/add classification for the dictionary screen. */
object DictionaryModel {
    enum class AddResult { EMPTY, EXISTS_USER, EXISTS_BLOCKED, EXISTS_LEARNED, NEW_WORD }

    fun normalize(raw: String?): String = raw?.trim() ?: ""

    fun containsIgnoreCase(words: List<String>?, word: String?): Boolean {
        if (words == null || word == null) return false
        val wanted = word.trim()
        if (wanted.isEmpty()) return false
        return words.any { it.equals(wanted, ignoreCase = true) }
    }

    fun classify(
        raw: String?,
        user: List<String>,
        blocked: List<String>,
        learned: List<String>
    ): AddResult {
        val word = normalize(raw)
        if (word.isEmpty()) return AddResult.EMPTY
        if (containsIgnoreCase(user, word)) return AddResult.EXISTS_USER
        if (containsIgnoreCase(blocked, word)) return AddResult.EXISTS_BLOCKED
        if (containsIgnoreCase(learned, word)) return AddResult.EXISTS_LEARNED
        return AddResult.NEW_WORD
    }

    fun filter(source: List<String>?, query: String?): List<String> {
        val out = ArrayList<String>()
        filterInto(source, null, query, out)
        return out
    }

    fun fillLower(source: List<String>?, out: MutableList<String>) {
        out.clear()
        if (source == null) return
        for (item in source) out.add(item.lowercase(Locale.ROOT))
    }

    fun filterInto(
        source: List<String>?,
        lowerSource: List<String>?,
        query: String?,
        out: MutableList<String>
    ) {
        out.clear()
        if (source.isNullOrEmpty()) return
        val needle = normalize(query).lowercase(Locale.ROOT)
        if (needle.isEmpty()) {
            out.addAll(source)
            return
        }
        val useLower = lowerSource != null && lowerSource.size == source.size
        for (i in source.indices) {
            val item = source[i]
            val haystack = if (useLower) lowerSource!![i] else item.lowercase(Locale.ROOT)
            if (haystack.contains(needle)) out.add(item)
        }
    }

    fun tabForResult(result: AddResult): Int = when (result) {
        AddResult.EXISTS_BLOCKED -> 1
        AddResult.EXISTS_LEARNED -> 2
        else -> 0
    }

    /** Resolves the tab after a horizontal swipe; returns null when the swipe cancels. */
    fun swipeTarget(startTab: Int, dxPx: Float, thresholdPx: Float): Int? {
        val direction = when {
            dxPx < -thresholdPx -> 1
            dxPx > thresholdPx -> -1
            else -> return null
        }
        val target = startTab + direction
        return if (target in 0..2) target else null
    }
}

/** Pure readiness rules for the home onboarding card and warning line. */
object ReadinessModel {
    enum class Warning { NONE, ENGINE_FAILED, KEYBOARD_DISABLED, KEYBOARD_NOT_SELECTED }

    data class State(
        val keyboardEnabled: Boolean,
        val keyboardSelected: Boolean,
        val testTyped: Boolean,
        val engineFailed: Boolean
    ) {
        val allStepsDone: Boolean get() = keyboardEnabled && keyboardSelected && testTyped
        val completedSteps: Int
            get() = (if (keyboardEnabled) 1 else 0) +
                (if (keyboardSelected) 1 else 0) +
                (if (testTyped) 1 else 0)
    }

    fun effectiveEnabled(detectedEnabled: Boolean, selected: Boolean): Boolean =
        detectedEnabled || selected

    fun matchesIme(packageName: String?, serviceClassName: String?, id: String?): Boolean {
        if (packageName == null || serviceClassName == null || id == null) return false
        val value = id.trim()
        val slash = value.indexOf('/')
        if (slash <= 0 || slash >= value.length - 1) return false
        val pkg = value.substring(0, slash)
        if (packageName != pkg) return false
        var service = value.substring(slash + 1)
        if (service.startsWith(".")) service = pkg + service
        else if (!service.contains('.')) service = "$pkg.$service"
        return serviceClassName == service
    }

    fun evaluate(
        keyboardEnabled: Boolean,
        keyboardSelected: Boolean,
        testTyped: Boolean,
        engineFailed: Boolean
    ): State = State(keyboardEnabled, keyboardSelected, testTyped, engineFailed)

    fun warning(state: State?): Warning {
        if (state == null || state.engineFailed) return Warning.ENGINE_FAILED
        if (!state.keyboardEnabled) return Warning.KEYBOARD_DISABLED
        if (!state.keyboardSelected) return Warning.KEYBOARD_NOT_SELECTED
        return Warning.NONE
    }

    fun shouldShowWarning(state: State?): Boolean = warning(state) != Warning.NONE

    fun shouldCollapseChecklist(state: State?): Boolean =
        state != null && !state.engineFailed && state.allStepsDone
}

/** Pure case-insensitive search matching and highlight ranges. */
object SearchModel {
    data class Entry(
        val title: String,
        val subtitle: String,
        val haystack: String,
        val screen: SettingsScreen,
        val anchor: String? = null
    ) {
        companion object {
            fun create(
                title: String,
                subtitle: String,
                keywords: String,
                screen: SettingsScreen,
                anchor: String? = null
            ): Entry = Entry(
                title, subtitle,
                "$title $subtitle $keywords".lowercase(Locale.ROOT), screen, anchor
            )
        }
    }

    fun matches(haystack: String?, query: String?): Boolean {
        if (haystack == null) return false
        val q = query?.trim()?.lowercase(Locale.ROOT) ?: ""
        if (q.isEmpty()) return false
        return haystack.lowercase(Locale.ROOT).contains(q)
    }

    fun range(text: String?, query: String?): IntArray? {
        if (text == null) return null
        val q = query?.trim() ?: ""
        if (q.isEmpty()) return null
        val start = text.lowercase(Locale.ROOT).indexOf(q.lowercase(Locale.ROOT))
        if (start < 0) return null
        return intArrayOf(start, min(text.length, start + q.length))
    }

    fun filter(entries: List<Entry>, query: String?): List<Entry> {
        val q = query?.trim() ?: ""
        if (q.isEmpty()) return emptyList()
        return entries.filter { matches(it.haystack, q) }
    }
}

/** Pure numeric helpers shared by the precision tuning screen. */
object TuningModel {
    fun clamp(value: Double, min: Double, max: Double): Double {
        if (value.isNaN()) return min
        return max(min, min(max, value))
    }

    fun snapToStep(value: Double, min: Double, max: Double, step: Double): Double {
        if (!(step > 0.0) || step.isNaN()) return clamp(value, min, max)
        var snapped = min + Math.rint((value - min) / step) * step
        if (snapped < min) snapped = min
        if (snapped > max) snapped = max
        return snapped
    }

    fun differs(current: Double, reference: Double, step: Double): Boolean {
        val tolerance = max(1e-9, abs(step) * 0.25)
        return abs(current - reference) > tolerance
    }

    fun seekMax(minValue: Double, maxValue: Double, step: Double): Int {
        val span = maxValue - minValue
        val safeStep = if (step > 0) step else 1.0
        return max(1, (span / safeStep).roundToInt())
    }

    fun progressFor(value: Double, minValue: Double, maxValue: Double, step: Double): Int {
        val safeStep = if (step > 0) step else 1.0
        val progress = ((value - minValue) / safeStep).roundToInt()
        return max(0, min(seekMax(minValue, maxValue, safeStep), progress))
    }

    fun valueForProgress(
        progress: Int,
        minValue: Double,
        maxValue: Double,
        step: Double
    ): Double {
        val safeStep = if (step > 0) step else 1.0
        val value = minValue + progress * safeStep
        return snapToStep(value, minValue, maxValue, safeStep)
    }

    fun formatNumber(value: Double, integer: Boolean): String {
        if (integer) return Math.round(value).toString()
        return String.format(Locale.ROOT, "%.3f", value)
    }

    fun formatLogValue(value: Double): String {
        if (abs(value - Math.rint(value)) < 1e-9) {
            return Math.rint(value).toLong().toString()
        }
        return String.format(Locale.ROOT, "%.3f", value)
    }
}

/** Copied license asset mapping to string resource names (kept pure for unit tests). */
object LicenseContent {
    fun sectionKey(id: String): String = when (id) {
        "public" -> "variant_final_licenses_section_public"
        "q6" -> "variant_final_licenses_section_q6"
        "morphology" -> "variant_final_licenses_section_morphology"
        "themes" -> "variant_final_licenses_section_themes"
        "fonts" -> "variant_final_licenses_section_fonts"
        "icons" -> "variant_final_licenses_section_icons"
        else -> ""
    }

    val titleKeys: Map<String, String> = mapOf(
        "licenses/public-pack/NOTICE.txt" to "variant_final_license_public_pack_notice_title",
        "licenses/public-pack/manifest.json" to "variant_final_license_public_pack_manifest_title",
        "licenses/public/Apache-2.0.txt" to "variant_final_license_apache_2_title",
        "licenses/public/AOSP-LatinIME-NOTICE.txt" to "variant_final_license_aosp_latinime_notice_title",
        "licenses/public/Unicode-3.0.txt" to "variant_final_license_unicode_3_title",
        "licenses/public/MIT-emojilib.txt" to "variant_final_license_emojilib_mit_title",
        "licenses/public/MIT-betterkb.txt" to "variant_final_license_betterkb_mit_title",
        "licenses/Tatoeba-CC-BY-2.0-FR.txt" to "variant_final_license_tatoeba_cc_by_title",
        "licenses/q6/manifest.json" to "variant_final_license_q6_manifest_title",
        "licenses/q6/attribution-ru.txt" to "variant_final_license_q6_attribution_ru_title",
        "licenses/q6/attribution-en.txt" to "variant_final_license_q6_attribution_en_title",
        "licenses/open_morphology/manifest.json" to "variant_final_license_morph_manifest_title",
        "licenses/open_morphology/README.md" to "variant_final_license_morph_readme_title",
        "licenses/open_morphology/licenses/Apache-2.0.txt" to "variant_final_license_morph_apache_title",
        "licenses/open_morphology/licenses/AOSP-NOTICE.txt" to "variant_final_license_morph_aosp_notice_title",
        "licenses/open_morphology/licenses/Hunspell-ru_RU-README.txt" to "variant_final_license_hunspell_readme_title",
        "licenses/open_morphology/licenses/SCOWL-Copyright.txt" to "variant_final_license_scowl_copyright_title",
        "licenses/themes/MIT-Catppuccin.txt" to "variant_final_license_theme_catppuccin_title",
        "licenses/themes/MIT-Dracula.txt" to "variant_final_license_theme_dracula_title",
        "licenses/themes/MIT-Gruvbox.txt" to "variant_final_license_theme_gruvbox_title",
        "licenses/themes/MIT-Nord.txt" to "variant_final_license_theme_nord_title",
        "licenses/themes/MIT-RosePine.txt" to "variant_final_license_theme_rose_pine_title",
        "licenses/themes/MIT-Solarized.txt" to "variant_final_license_theme_solarized_title",
        "licenses/fonts/Apache-2.0-Roboto.txt" to "variant_final_license_font_roboto_title",
        "licenses/fonts/OFL-FiraSans.txt" to "variant_final_license_font_fira_sans_title",
        "licenses/fonts/OFL-Manrope.txt" to "variant_final_license_font_manrope_title",
        "licenses/fonts/OFL-Montserrat.txt" to "variant_final_license_font_montserrat_title",
        "licenses/fonts/OFL-Oswald.txt" to "variant_final_license_font_oswald_title",
        "licenses/fonts/OFL-TitilliumWeb.txt" to "variant_final_license_font_titillium_web_title",
        "licenses/fonts/OFL-ZillaSlab.txt" to "variant_final_license_font_zilla_slab_title",
        "licenses/icons/Apache-2.0-MaterialIcons.txt" to "variant_final_license_icons_material_title"
    )

    val detailKeys: Map<String, String> = mapOf(
        "licenses/public-pack/NOTICE.txt" to "variant_final_license_public_pack_notice_detail",
        "licenses/public-pack/manifest.json" to "variant_final_license_public_pack_manifest_detail",
        "licenses/public/Apache-2.0.txt" to "variant_final_license_apache_2_detail",
        "licenses/public/AOSP-LatinIME-NOTICE.txt" to "variant_final_license_aosp_latinime_notice_detail",
        "licenses/public/Unicode-3.0.txt" to "variant_final_license_unicode_3_detail",
        "licenses/public/MIT-emojilib.txt" to "variant_final_license_emojilib_mit_detail",
        "licenses/public/MIT-betterkb.txt" to "variant_final_license_betterkb_mit_detail",
        "licenses/Tatoeba-CC-BY-2.0-FR.txt" to "variant_final_license_tatoeba_cc_by_detail",
        "licenses/q6/manifest.json" to "variant_final_license_q6_manifest_detail",
        "licenses/q6/attribution-ru.txt" to "variant_final_license_q6_attribution_ru_detail",
        "licenses/q6/attribution-en.txt" to "variant_final_license_q6_attribution_en_detail",
        "licenses/open_morphology/manifest.json" to "variant_final_license_morph_manifest_detail",
        "licenses/open_morphology/README.md" to "variant_final_license_morph_readme_detail",
        "licenses/open_morphology/licenses/Apache-2.0.txt" to "variant_final_license_morph_apache_detail",
        "licenses/open_morphology/licenses/AOSP-NOTICE.txt" to "variant_final_license_morph_aosp_notice_detail",
        "licenses/open_morphology/licenses/Hunspell-ru_RU-README.txt" to "variant_final_license_hunspell_readme_detail",
        "licenses/open_morphology/licenses/SCOWL-Copyright.txt" to "variant_final_license_scowl_copyright_detail",
        "licenses/themes/MIT-Catppuccin.txt" to "variant_final_license_theme_catppuccin_detail",
        "licenses/themes/MIT-Dracula.txt" to "variant_final_license_theme_dracula_detail",
        "licenses/themes/MIT-Gruvbox.txt" to "variant_final_license_theme_gruvbox_detail",
        "licenses/themes/MIT-Nord.txt" to "variant_final_license_theme_nord_detail",
        "licenses/themes/MIT-RosePine.txt" to "variant_final_license_theme_rose_pine_detail",
        "licenses/themes/MIT-Solarized.txt" to "variant_final_license_theme_solarized_detail",
        "licenses/fonts/Apache-2.0-Roboto.txt" to "variant_final_license_font_roboto_detail",
        "licenses/fonts/OFL-FiraSans.txt" to "variant_final_license_font_fira_sans_detail",
        "licenses/fonts/OFL-Manrope.txt" to "variant_final_license_font_manrope_detail",
        "licenses/fonts/OFL-Montserrat.txt" to "variant_final_license_font_montserrat_detail",
        "licenses/fonts/OFL-Oswald.txt" to "variant_final_license_font_oswald_detail",
        "licenses/fonts/OFL-TitilliumWeb.txt" to "variant_final_license_font_titillium_web_detail",
        "licenses/fonts/OFL-ZillaSlab.txt" to "variant_final_license_font_zilla_slab_detail",
        "licenses/icons/Apache-2.0-MaterialIcons.txt" to "variant_final_license_icons_material_detail"
    )
}

/** Ordered tuning switches shown in the typing, gesture and precision screens. */
object SettingsContent {
    val textGroupCorrections: List<String> = listOf(
        "auto_correct", "autocorrect_after_punctuation", "typo_guard",
        "backspace_undo_autocorrection"
    )
    val textGroupSpaces: List<String> = listOf(
        "smart_space", "doubleSpaceTapAddsPunctuation",
        "multipleSpaceTapAddsPunctuation", "autoCapsBox"
    )
    val textGroupHints: List<String> = listOf(
        "next_word_predictions", "context_model", "emoji_suggestions",
        "auto_learn", "auto_yo"
    )
    val textGroupPrivacy: List<String> = listOf("incognito")
    val gestureKeys: List<String> = listOf(
        "swipe_typing", "swipeLeft", "swipeRightToAddSpace", "holdSwipeDelete",
        "slide_modifiers"
    )
    val rareKeys: List<String> = listOf("record_gestures")

    val tuningToggleKeys: Set<String> = (
        textGroupCorrections + textGroupSpaces + textGroupHints +
            gestureKeys + rareKeys
        ).toSet()

    val precisionParamGroups: List<String> = listOf(
        "lengths", "confidence_oov", "confidence_known", "evidence_oov",
        "evidence_known", "margin_oov", "margin_known", "reliefs"
    )

    val primaryParamKeys: List<String> = listOf(
        "confidence_known", "confidence_oov", "evidence_known", "margin_known",
        "elongation_confidence_relief", "user_confidence_relief"
    )
}
