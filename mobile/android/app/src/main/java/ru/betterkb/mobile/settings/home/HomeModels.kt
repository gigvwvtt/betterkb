package ru.betterkb.mobile.settings.home

import androidx.compose.runtime.Immutable
import ru.betterkb.mobile.settings.core.SearchModel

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

@Immutable
data class HomeUiState(
    val searchQuery: String = "",
    val searchResults: List<SearchModel.Entry> = emptyList(),
    val testText: String = "",
    val collapsed: Boolean = false,
    val imeDetectedEnabled: Boolean = false,
    val imeSelected: Boolean = false
) {
    val hasText: Boolean get() = testText.isNotBlank()
    val enabled: Boolean get() = ReadinessModel.effectiveEnabled(imeDetectedEnabled, imeSelected)

    fun readiness(engineFailed: Boolean): ReadinessModel.State =
        ReadinessModel.evaluate(enabled, imeSelected, hasText, engineFailed)
}

sealed interface HomeAction {
    data class SearchChanged(val query: String) : HomeAction
    data class TestChanged(val text: String) : HomeAction
    data object CollapseTick : HomeAction
    data object RefreshIme : HomeAction
    data object OpenImeSettings : HomeAction
    data object ShowImePicker : HomeAction
}
