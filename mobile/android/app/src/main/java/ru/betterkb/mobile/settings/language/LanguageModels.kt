package ru.betterkb.mobile.settings.language

import androidx.compose.runtime.Immutable

@Immutable
data class LanguageUiState(
    val lang: String = "ru",
    val layoutKey: String = "",
    val phonetic: Boolean = false,
    val oneHandedSide: String = "off"
) {
    val languages: List<String>
        get() = if (lang == "ru" || lang == "en") listOf("ru", "en")
        else listOf("ru", "en", lang)
}

sealed interface LanguageAction {
    data class SelectLanguage(val code: String) : LanguageAction
    data class SetPhonetic(val value: Boolean) : LanguageAction
    data class SetOneHandedSide(val value: String) : LanguageAction
}

object LanguageReducer {
    fun withLang(state: LanguageUiState, lang: String): LanguageUiState =
        state.copy(lang = lang)

    fun withPhonetic(state: LanguageUiState, value: Boolean): LanguageUiState =
        state.copy(phonetic = value)

    fun withOneHanded(state: LanguageUiState, value: String): LanguageUiState =
        state.copy(oneHandedSide = value)
}
