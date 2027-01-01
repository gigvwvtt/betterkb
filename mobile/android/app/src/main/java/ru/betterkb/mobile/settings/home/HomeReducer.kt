package ru.betterkb.mobile.settings.home

import ru.betterkb.mobile.settings.core.SearchModel

/** Pure home state transitions shared with tests. */
object HomeReducer {
    fun withQuery(
        state: HomeUiState,
        query: String,
        entries: List<SearchModel.Entry>
    ): HomeUiState {
        val results = if (query.isBlank()) emptyList() else SearchModel.filter(entries, query)
        return state.copy(searchQuery = query, searchResults = results)
    }

    fun withTestText(state: HomeUiState, text: String): HomeUiState =
        state.copy(testText = text, collapsed = false)

    fun withIme(
        state: HomeUiState,
        detectedEnabled: Boolean,
        selected: Boolean
    ): HomeUiState = state.copy(
        imeDetectedEnabled = detectedEnabled,
        imeSelected = selected
    )

    fun collapsed(state: HomeUiState, collapse: Boolean): HomeUiState =
        state.copy(collapsed = collapse)

    fun reconcilableCollapse(state: HomeUiState, engineFailed: Boolean): Boolean =
        ReadinessModel.shouldCollapseChecklist(state.readiness(engineFailed))
}
