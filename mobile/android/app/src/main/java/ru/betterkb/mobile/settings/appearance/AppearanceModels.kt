package ru.betterkb.mobile.settings.appearance

import androidx.compose.runtime.Immutable

@Immutable
data class ThemeChoiceUi(
    val key: String,
    val system: Boolean,
    val theme: ThemeSpec
)

@Immutable
data class AppearanceUiState(
    val theme: ThemeSpec = ThemeSpec(),
    val palette: SettingsPalette = SettingsPalette.from(ThemeSpec()),
    val storedTheme: String = "",
    val themes: List<ThemeChoiceUi> = emptyList(),
    val rawThemeCount: Int = 0,
    val previewSeed: String = "",
    val size: String = "M",
    val textSize: String = "adaptive",
    val font: String = "Manrope-Medium.ttf",
    val transparent: Boolean = false,
    val boxed: Boolean = false,
    val keyHints: Boolean = true,
    val spaceLabel: String = "layout",
    val iconStyle: String = "outline"
)

sealed interface AppearanceAction {
    data class SelectTheme(val key: String, val system: Boolean) : AppearanceAction
    data class PreviewStepTheme(val delta: Int) : AppearanceAction
    data class SetKeyboardSize(val key: String) : AppearanceAction
    data class SetKeyTextSize(val key: String) : AppearanceAction
    data class SetKeyboardFont(val file: String) : AppearanceAction
    data class SetTransparentKeys(val value: Boolean) : AppearanceAction
    data class SetBoxedKeys(val value: Boolean) : AppearanceAction
    data class SetKeyHints(val value: Boolean) : AppearanceAction
    data class SetSpaceLabel(val value: String) : AppearanceAction
    data class SetIconStyle(val value: String) : AppearanceAction
    data object Refresh : AppearanceAction
}
