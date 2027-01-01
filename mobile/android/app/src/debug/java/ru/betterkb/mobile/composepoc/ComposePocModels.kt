package ru.betterkb.mobile.composepoc

import androidx.compose.runtime.Immutable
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

@Immutable
internal data class PocRow(
    val key: String,
    val title: String,
    val summary: String,
    val kind: PocRowKind,
)

@Immutable
internal data class PocCategory(
    val id: String,
    val title: String,
    val rows: List<PocRow>,
)

internal object PocContentTypes {
    const val HEADER = 0
    const val THEME_CARDS = 1
    const val PRESETS = 2
    const val SWITCH = 3
    const val SLIDER = 4
    const val RESET = 5
    const val EMPTY = 6
}

@Immutable
internal sealed interface PocListEntry {
    val key: String
    val contentType: Int

    @Immutable
    data class Header(
        override val key: String,
        val title: String,
    ) : PocListEntry {
        override val contentType: Int = PocContentTypes.HEADER
    }

    @Immutable
    data class Switch(
        override val key: String,
        val row: PocRow,
    ) : PocListEntry {
        override val contentType: Int = PocContentTypes.SWITCH
    }

    @Immutable
    data class SoundSlider(
        override val key: String,
        val row: PocRow,
    ) : PocListEntry {
        override val contentType: Int = PocContentTypes.SLIDER
    }

    @Immutable
    data class SizeSlider(
        override val key: String,
        val row: PocRow,
    ) : PocListEntry {
        override val contentType: Int = PocContentTypes.SLIDER
    }

    @Immutable
    data class Reset(
        override val key: String,
        val row: PocRow,
    ) : PocListEntry {
        override val contentType: Int = PocContentTypes.RESET
    }
}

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

    fun buildEntries(categories: List<PocCategory>): List<PocListEntry> {
        val entries = ArrayList<PocListEntry>()
        for (category in categories) {
            entries.add(
                PocListEntry.Header(
                    key = "cat_${category.id}",
                    title = category.title,
                ),
            )
            for (row in category.rows) {
                val key = "row_${row.key}"
                entries.add(
                    when (row.kind) {
                        PocRowKind.SLIDER_SOUND -> PocListEntry.SoundSlider(key, row)
                        PocRowKind.SLIDER_SIZE -> PocListEntry.SizeSlider(key, row)
                        PocRowKind.RESET -> PocListEntry.Reset(key, row)
                        else -> PocListEntry.Switch(key, row)
                    },
                )
            }
        }
        return entries
    }

    private fun matches(row: PocRow, q: String): Boolean {
        return row.title.lowercase(Locale.ROOT).contains(q) ||
            row.summary.lowercase(Locale.ROOT).contains(q) ||
            row.key.lowercase(Locale.ROOT).contains(q)
    }
}
