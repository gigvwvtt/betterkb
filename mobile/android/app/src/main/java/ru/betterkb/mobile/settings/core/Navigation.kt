package ru.betterkb.mobile.settings.core

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Navigation screens in the settings flow. */
enum class SettingsScreen(val key: String, val requiresDebug: Boolean = false) {
    HOME("home"),
    APPEARANCE("appearance"),
    PREVIEW("preview"),
    TEXT("text"),
    PRECISION("precision"),
    SOUND("sound"),
    LANGUAGE("language"),
    GESTURES("gestures"),
    DICTIONARY("dictionary"),
    QUICK("quick"),
    HELP("help"),
    ABOUT("about"),
    LICENSES("licenses"),
    LICENSE_TEXT("license_text"),
    DEVELOPER("developer", requiresDebug = true);

    companion object {
        fun fromKey(key: String?): SettingsScreen? =
            entries.firstOrNull { it.key == key }
    }
}

/** Build-time debug gate shared by navigation, search and the developer screen. */
object DebugGate {
    fun developerAvailable(debug: Boolean): Boolean = debug

    fun canOpen(screen: SettingsScreen, debug: Boolean): Boolean =
        !screen.requiresDebug || debug

    fun shareAvailable(debug: Boolean): Boolean = debug

    fun searchIncludesDeveloper(debug: Boolean): Boolean = debug
}

/** Pure navigation stack operations. */
object SettingsNavigation {
    fun push(
        stack: List<SettingsScreen>,
        screen: SettingsScreen,
        debug: Boolean
    ): List<SettingsScreen> {
        if (!DebugGate.canOpen(screen, debug)) return stack
        if (stack.lastOrNull() == screen) return stack
        return stack + screen
    }

    fun pop(stack: List<SettingsScreen>): List<SettingsScreen> =
        if (stack.size > 1) stack.dropLast(1) else stack

    fun openLicense(stack: List<SettingsScreen>, asset: String): List<SettingsScreen> {
        if (asset.isEmpty()) return stack
        return stack + SettingsScreen.LICENSE_TEXT
    }
}

@Immutable
data class NavigationState(
    val stack: List<SettingsScreen> = listOf(SettingsScreen.HOME),
    val licenseAsset: String = "",
    val licenseTitleKey: String = ""
) {
    val currentScreen: SettingsScreen get() = stack.lastOrNull() ?: SettingsScreen.HOME
}

sealed interface NavigationAction {
    data class Navigate(val screen: SettingsScreen, val anchor: String? = null) : NavigationAction
    data object Back : NavigationAction
    data class OpenLicense(val asset: String, val titleKey: String) : NavigationAction
}

/** Owns only the back stack and license route; feature state stays in feature holders. */
class NavigationStateHolder(
    private val debug: Boolean,
    private val logger: SettingsLogger,
    private val effects: EffectBus
) {
    private val _state = MutableStateFlow(NavigationState())
    val state: StateFlow<NavigationState> = _state.asStateFlow()

    fun onAction(action: NavigationAction) {
        when (action) {
            is NavigationAction.Navigate -> navigate(action.screen, action.anchor)
            NavigationAction.Back -> back()
            is NavigationAction.OpenLicense -> openLicense(action.asset, action.titleKey)
        }
    }

    fun navigate(screen: SettingsScreen, anchor: String? = null) {
        if (!DebugGate.canOpen(screen, debug)) return
        _state.update { it.copy(stack = SettingsNavigation.push(it.stack, screen, debug)) }
        if (anchor != null) logger.event("search.open", "screen=${screen.key} anchor=$anchor")
        else logger.event("nav", "screen=${screen.key}")
    }

    fun back() {
        val stack = _state.value.stack
        if (stack.size <= 1) {
            effects.emit(UiEffect.Finish)
            return
        }
        val popped = SettingsNavigation.pop(stack)
        _state.update {
            it.copy(stack = popped, licenseAsset = "", licenseTitleKey = "")
        }
        logger.event("nav.back", "screen=${popped.last().key}")
    }

    fun openLicense(asset: String, titleKey: String) {
        if (asset.isEmpty()) return
        logger.event("license.open", "asset=$asset")
        _state.update {
            it.copy(
                licenseAsset = asset,
                licenseTitleKey = titleKey,
                stack = SettingsNavigation.openLicense(it.stack, asset)
            )
        }
    }
}
