package ru.betterkb.mobile.settings.info

import androidx.compose.runtime.Immutable
import ru.betterkb.mobile.settings.core.SettingsResult

@Immutable
data class InfoUiState(
    val versionName: String = "",
    val engineLang: String = "ru",
    val themeCount: Int = 0,
    val licenseAsset: String = "",
    val licenseTitleKey: String = "",
    val licenseText: String = "",
    val licenseMissing: Boolean = false,
    val expandedHelp: Set<Int> = emptySet()
)

sealed interface InfoAction {
    data class LoadLicense(val asset: String, val titleKey: String) : InfoAction
    data class ToggleHelp(val index: Int) : InfoAction
}

interface LicenseAssetSource {
    fun read(asset: String): SettingsResult<String>
}

interface InfoFactsSource {
    fun versionName(): String
    fun engineLang(): String
    fun themeCount(): Int
}

class InfoReducer {
    companion object {
        fun withAbout(state: InfoUiState, version: String, lang: String, themeCount: Int):
            InfoUiState = state.copy(
            versionName = version,
            engineLang = lang,
            themeCount = themeCount
        )

        fun withLicense(state: InfoUiState, asset: String, titleKey: String, text: String,
                        missing: Boolean): InfoUiState = state.copy(
            licenseAsset = asset,
            licenseTitleKey = titleKey,
            licenseText = text,
            licenseMissing = missing
        )

        fun toggleHelp(state: InfoUiState, index: Int): InfoUiState = state.copy(
            expandedHelp = if (index in state.expandedHelp) {
                state.expandedHelp - index
            } else {
                state.expandedHelp + index
            }
        )
    }
}
