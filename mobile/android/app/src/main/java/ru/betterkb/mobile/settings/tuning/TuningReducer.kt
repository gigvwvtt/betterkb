package ru.betterkb.mobile.settings.tuning

/** Pure state transitions for tuning/typing/precision UI state. */
object TuningReducer {
    fun toggleGroup(state: TuningUiState, subgroup: String): TuningUiState {
        val open = state.openGroups
        val next = if (subgroup in open) open - subgroup else open + subgroup
        return state.copy(openGroups = next)
    }

    fun openEditor(state: TuningUiState, key: String): TuningUiState =
        state.copy(paramEditor = ParamEditorUi(key))

    fun closeEditor(state: TuningUiState): TuningUiState =
        state.copy(paramEditor = null)

    fun requestReset(state: TuningUiState): TuningUiState =
        state.copy(showResetConfirm = true)

    fun dismissReset(state: TuningUiState): TuningUiState =
        state.copy(showResetConfirm = false)

    fun closeTransient(state: TuningUiState): TuningUiState =
        state.copy(paramEditor = null, showResetConfirm = false)

    fun withSnapshot(
        state: TuningUiState,
        flags: Map<String, Boolean>,
        incognito: Boolean,
        catalog: List<ru.betterkb.mobile.settings.TuningParam>,
        values: Map<String, Double>,
        calibrationPreset: String,
        tuner: ru.betterkb.mobile.settings.TunerStatus
    ): TuningUiState = state.copy(
        flags = flags,
        incognito = incognito,
        catalog = catalog,
        values = values,
        calibrationPreset = calibrationPreset,
        tuner = tuner
    )
}
