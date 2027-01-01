package ru.betterkb.mobile.settings.core

import androidx.compose.runtime.Immutable
import java.util.Locale
import kotlin.math.min

/** Pure case-insensitive search matching and highlight ranges shared across features. */
object SearchModel {
    @Immutable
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
