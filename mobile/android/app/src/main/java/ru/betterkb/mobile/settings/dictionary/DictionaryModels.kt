package ru.betterkb.mobile.settings.dictionary

import androidx.compose.runtime.Immutable
import java.util.Locale

/** Pure search/filter/add classification for the dictionary feature. */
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

    /** Resolves the tab after a horizontal swipe; null cancels. */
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

@Immutable
data class DictionaryUiState(
    val tab: Int = 0,
    val query: String = "",
    val items: List<String> = emptyList(),
    val total: Int = 0,
    val counts: List<Int> = listOf(0, 0, 0),
    val showForgetConfirm: Boolean = false
)

sealed interface DictionaryAction {
    data class QueryChanged(val query: String) : DictionaryAction
    data object Submit : DictionaryAction
    data class SelectTab(val index: Int) : DictionaryAction
    data class Block(val word: String) : DictionaryAction
    data class Unblock(val word: String) : DictionaryAction
    data class Forget(val word: String) : DictionaryAction
    data object RequestForgetAll : DictionaryAction
    data object DismissForgetAll : DictionaryAction
    data object ConfirmForgetAll : DictionaryAction
    data object OpenTransfer : DictionaryAction
}
