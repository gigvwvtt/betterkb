package ru.betterkb.mobile.composepoc

import java.util.Locale

internal object PocKeys {
    const val THEME = "theme"
    const val SOUND = "sound"
    const val VIBRATE = "vibrate"
    const val BOXED_KEYS = "boxed_keys"
    const val TRANSPARENT_KEYS = "transparent_keys"
    const val KEY_HINTS = "key_hints"
    const val SOUND_VOLUME = "sound_volume"
    const val KEYBOARD_SIZE = "keyboard_size"
}

internal enum class PocRowKind {
    ENGINE,
    PREF,
    INCOGNITO,
    PHONETIC,
    SLIDER_SOUND,
    SLIDER_SIZE,
    RESET,
}

internal data class PocRow(
    val key: String,
    val title: String,
    val summary: String,
    val kind: PocRowKind,
)

internal data class PocCategory(
    val id: String,
    val title: String,
    val rows: List<PocRow>,
)

internal object PocFilter {
    fun filter(categories: List<PocCategory>, query: String): List<PocCategory> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return categories
        return categories.mapNotNull { category ->
            val categoryMatches = category.title.lowercase(Locale.ROOT).contains(q)
            val rows = if (categoryMatches) {
                category.rows
            } else {
                category.rows.filter { matches(it, q) }
            }
            if (rows.isEmpty()) null else category.copy(rows = rows)
        }
    }

    private fun matches(row: PocRow, q: String): Boolean {
        return row.title.lowercase(Locale.ROOT).contains(q) ||
            row.summary.lowercase(Locale.ROOT).contains(q) ||
            row.key.lowercase(Locale.ROOT).contains(q)
    }
}
