package ru.betterkb.mobile.settings.dictionary

/** Caches lowercase dictionary projections across filtered queries. */
class DictionaryFilterCache {
    private val lower = ArrayList<String>()
    private var cachedTab = -1
    private var cachedSize = -1
    private var dirty = true

    fun invalidate() {
        dirty = true
    }

    fun filter(source: List<String>, tab: Int, query: String): List<String> {
        if (dirty || cachedTab != tab || cachedSize != source.size) {
            DictionaryModel.fillLower(source, lower)
            cachedTab = tab
            cachedSize = source.size
            dirty = false
        }
        val out = ArrayList<String>()
        DictionaryModel.filterInto(source, if (query.isEmpty()) null else lower, query, out)
        return out
    }
}

/** Pure state transitions for dictionary tab/query/confirm state. */
object DictionaryReducer {
    fun withQuery(state: DictionaryUiState, query: String): DictionaryUiState =
        state.copy(query = query)

    fun withView(
        state: DictionaryUiState,
        tab: Int,
        query: String,
        items: List<String>,
        total: Int,
        counts: List<Int>
    ): DictionaryUiState = state.copy(
        tab = tab.coerceIn(0, 2),
        query = query,
        items = items,
        total = total,
        counts = counts
    )

    fun requestForgetAll(state: DictionaryUiState): DictionaryUiState =
        state.copy(showForgetConfirm = true)

    fun dismissForgetAll(state: DictionaryUiState): DictionaryUiState =
        state.copy(showForgetConfirm = false)
}
