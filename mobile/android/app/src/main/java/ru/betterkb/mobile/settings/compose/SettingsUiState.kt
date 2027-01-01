package ru.betterkb.mobile.settings.compose

import ru.betterkb.mobile.logging.DebugLogShare
import ru.betterkb.mobile.logging.DebugLogSharePolicy
import ru.betterkb.mobile.settings.TunerStatus
import ru.betterkb.mobile.settings.TuningParam

enum class EngineStatus { LOADING, READY, FAILED }

data class ThemeChoiceUi(
    val key: String,
    val system: Boolean,
    val theme: ThemeSpec
)

data class HomeUiState(
    val searchQuery: String = "",
    val testText: String = "",
    val pleaseCollapse: Boolean = false,
    val collapsed: Boolean = false,
    val imeDetectedEnabled: Boolean = false,
    val imeSelected: Boolean = false
) {
    val hasText: Boolean get() = testText.isNotBlank()
    val enabled: Boolean get() = ReadinessModel.effectiveEnabled(imeDetectedEnabled, imeSelected)

    fun readiness(engineFailed: Boolean): ReadinessModel.State =
        ReadinessModel.evaluate(enabled, imeSelected, hasText, engineFailed)
}

data class ParamEditorUi(val key: String)

data class TuningUiState(
    val flags: Map<String, Boolean> = emptyMap(),
    val incognito: Boolean = false,
    val catalog: List<TuningParam> = emptyList(),
    val values: Map<String, Double> = emptyMap(),
    val calibrationPreset: String = "",
    val tuner: TunerStatus = TunerStatus.defaults(),
    val openGroups: Set<String> = setOf("lengths", "reliefs"),
    val paramEditor: ParamEditorUi? = null
) {
    fun flag(key: String): Boolean = flags[key] == true

    fun boolPreset(): String? = ru.betterkb.mobile.settings.TuningSettings.detectPreset(flags)

    fun combinedPreset(): String? {
        val bool = boolPreset() ?: return null
        return if (bool == calibrationPreset) bool else null
    }

    fun param(key: String): TuningParam? = catalog.firstOrNull { it.key == key }

    fun value(param: TuningParam): Double =
        values[param.key]?.takeIf { !it.isNaN() } ?: param.defaultValue

    fun value(key: String): Double? {
        val param = param(key) ?: return null
        return value(param)
    }
}

data class AppearanceUiState(
    val size: String = "M",
    val textSize: String = "adaptive",
    val font: String = "Manrope-Medium.ttf",
    val transparent: Boolean = false,
    val boxed: Boolean = false,
    val keyHints: Boolean = true,
    val spaceLabel: String = "layout",
    val iconStyle: String = "outline"
)

data class SoundFeedbackResult(
    val allOff: Boolean = false,
    val soundEnabled: Boolean = false,
    val soundStarted: Boolean = false,
    val soundMuted: Boolean = false,
    val soundFailed: Boolean = false,
    val volume: Int = 0,
    val vibrateEnabled: Boolean = false,
    val vibrated: Boolean = false,
    val vibrateMs: Int = 0
)

data class SoundUiState(
    val soundEnabled: Boolean = true,
    val volume: Int = 60,
    val vibrateEnabled: Boolean = true,
    val hapticTicks: Boolean = false,
    val hapticDuration: Int = 25,
    val testResult: SoundFeedbackResult? = null
)

data class LanguageUiState(
    val lang: String = "ru",
    val layoutKey: String = "",
    val phonetic: Boolean = false,
    val oneHandedSide: String = "off"
) {
    val languages: List<String>
        get() = if (lang == "ru" || lang == "en") listOf("ru", "en") else listOf("ru", "en", lang)
}

data class DictionaryUiState(
    val tab: Int = 0,
    val query: String = "",
    val items: List<String> = emptyList(),
    val total: Int = 0,
    val counts: List<Int> = listOf(0, 0, 0)
)

data class QuickDragUi(
    val action: String,
    val fromIndex: Int,
    val offsetY: Float = 0f,
    val targetIndex: Int = fromIndex,
    val overDrop: Boolean = false
)

data class QuickUiState(
    val active: List<String> = QuickActionsModel.ACTIONS,
    val hidden: List<String> = emptyList(),
    val drag: QuickDragUi? = null,
    val previewAction: String? = null,
    val previewClipboard: List<String> = emptyList(),
    val previewClipboardTotal: Int = 0
)

data class ProfileUi(
    val active: String = "public",
    val requested: String = "public",
    val source: String = "",
    val fallback: Boolean = false,
    val reason: String = "",
    val detail: String = ""
)

data class ProfileSwitchUi(
    val active: String,
    val requested: String,
    val source: String,
    val fallback: Boolean,
    val reason: String,
    val detail: String,
    val userWords: Int
)

data class DeveloperUiState(
    val profile: ProfileUi = ProfileUi(),
    val lastSwitch: ProfileSwitchUi? = null
)

data class ConfirmUi(val kind: ConfirmKind)

enum class ConfirmKind { RESET_TUNING, FORGET_ALL_LEARNED }

data class ShareUiState(
    val visible: Boolean = false,
    val redact: Boolean = true,
    val encrypt: Boolean = true,
    val warning: DebugLogSharePolicy.Warning? = null,
    val pendingRedact: Boolean? = null,
    val pendingEncrypt: Boolean? = null,
    val sending: Boolean = false
)

data class SettingsUiState(
    val debug: Boolean,
    val palette: SettingsPalette = SettingsPalette.from(ThemeSpec()),
    val engineStatus: EngineStatus = EngineStatus.LOADING,
    val profileSwitching: Boolean = false,
    val stack: List<SettingsScreen> = listOf(SettingsScreen.HOME),
    val licenseAsset: String = "",
    val licenseTitleKey: String = "",
    val engineTheme: ThemeSpec = ThemeSpec(),
    val storedTheme: String = "",
    val themes: List<ThemeChoiceUi> = emptyList(),
    val engineText: String = "",
    val engineLang: String = "ru",
    val layoutKey: String = "",
    val phonetic: Boolean = false,
    val themeCount: Int = 0,
    val versionName: String = "",
    val home: HomeUiState = HomeUiState(),
    val tuning: TuningUiState = TuningUiState(),
    val appearance: AppearanceUiState = AppearanceUiState(),
    val sound: SoundUiState = SoundUiState(),
    val language: LanguageUiState = LanguageUiState(),
    val dictionary: DictionaryUiState = DictionaryUiState(),
    val quick: QuickUiState = QuickUiState(hidden = QuickActionsModel.hidden(QuickActionsModel.ACTIONS)),
    val developer: DeveloperUiState = DeveloperUiState(),
    val confirm: ConfirmUi? = null,
    val share: ShareUiState = ShareUiState()
) {
    val currentScreen: SettingsScreen get() = stack.lastOrNull() ?: SettingsScreen.HOME
}

sealed interface SettingsIntent {
    data object Back : SettingsIntent
    data class Navigate(val screen: SettingsScreen, val anchor: String? = null) : SettingsIntent
    data class OpenLicense(val asset: String, val titleKey: String) : SettingsIntent
    data object EngineRetry : SettingsIntent
    data object RefreshSystemState : SettingsIntent

    data class SearchChanged(val query: String) : SettingsIntent
    data class HomeTestChanged(val text: String) : SettingsIntent
    data object HomeCollapseTick : SettingsIntent
    data object OpenImeSettings : SettingsIntent
    data object ShowImePicker : SettingsIntent

    data class ToggleSetting(val key: String, val value: Boolean) : SettingsIntent
    data class ApplyPreset(val id: String) : SettingsIntent
    data object RequestResetTuning : SettingsIntent
    data class SetTuningValue(val key: String, val value: Double) : SettingsIntent
    data class OpenParamEditor(val key: String) : SettingsIntent
    data object CloseParamEditor : SettingsIntent
    data class TunerEnabled(val enabled: Boolean) : SettingsIntent
    data object TunerApply : SettingsIntent
    data object TunerReset : SettingsIntent
    data class ToggleParamGroup(val subgroup: String) : SettingsIntent

    data class SelectTheme(val key: String, val system: Boolean) : SettingsIntent
    data class PreviewStepTheme(val delta: Int) : SettingsIntent
    data class SetKeyboardSize(val key: String) : SettingsIntent
    data class SetKeyTextSize(val key: String) : SettingsIntent
    data class SetKeyboardFont(val file: String) : SettingsIntent
    data class SetTransparentKeys(val value: Boolean) : SettingsIntent
    data class SetBoxedKeys(val value: Boolean) : SettingsIntent
    data class SetKeyHints(val value: Boolean) : SettingsIntent
    data class SetSpaceLabel(val value: String) : SettingsIntent
    data class SetIconStyle(val value: String) : SettingsIntent

    data class SetSoundEnabled(val value: Boolean) : SettingsIntent
    data class SetSoundVolume(val value: Int) : SettingsIntent
    data class SetVibrateEnabled(val value: Boolean) : SettingsIntent
    data class SetHapticDuration(val ms: Int) : SettingsIntent
    data object RunSoundTest : SettingsIntent

    data class SelectLanguage(val code: String) : SettingsIntent
    data class SetPhonetic(val value: Boolean) : SettingsIntent
    data class SetOneHandedSide(val value: String) : SettingsIntent

    data class DictionaryQueryChanged(val query: String) : SettingsIntent
    data object DictionarySubmit : SettingsIntent
    data class DictionarySelectTab(val index: Int) : SettingsIntent
    data class DictionaryBlock(val word: String) : SettingsIntent
    data class DictionaryUnblock(val word: String) : SettingsIntent
    data class DictionaryForget(val word: String) : SettingsIntent
    data object RequestForgetAllLearned : SettingsIntent
    data object OpenDictionaryTransfer : SettingsIntent

    data class QuickHide(val action: String) : SettingsIntent
    data class QuickRestore(val action: String) : SettingsIntent
    data class QuickDragStart(val action: String) : SettingsIntent
    data class QuickDragUpdate(
        val offsetY: Float,
        val targetIndex: Int,
        val overDrop: Boolean
    ) : SettingsIntent
    data class QuickDragEnd(val commit: Boolean) : SettingsIntent
    data class QuickPreviewOpen(val action: String) : SettingsIntent
    data object QuickPreviewClose : SettingsIntent

    data class ProfileSelected(val profile: String) : SettingsIntent
    data object ShareOpen : SettingsIntent
    data object ShareDismiss : SettingsIntent
    data class ShareRedactChanged(val value: Boolean) : SettingsIntent
    data class ShareEncryptChanged(val value: Boolean) : SettingsIntent
    data object ShareWarningConfirm : SettingsIntent
    data object ShareWarningCancel : SettingsIntent
    data class ShareSend(val password: String) : SettingsIntent

    data object ConfirmAccept : SettingsIntent
    data object ConfirmDismiss : SettingsIntent
}

sealed interface SettingsEffect {
    data object Finish : SettingsEffect
    data class Toast(val text: String) : SettingsEffect
    data class LaunchShare(val result: DebugLogShare.Result) : SettingsEffect
    data object OpenImeSettings : SettingsEffect
    data object ShowImePicker : SettingsEffect
    data object OpenDictionaryTransfer : SettingsEffect
}
