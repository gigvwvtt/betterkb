package ru.betterkb.mobile.settings.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.info.InfoAction

/** Thin shell coordinator: navigation, engine lifecycle and container ownership only. */
class SettingsShellViewModel(val container: SettingsContainer) : ViewModel() {
    fun navigate(screen: SettingsScreen, anchor: String? = null) {
        container.navigation.navigate(screen, anchor)
        if (screen == SettingsScreen.DICTIONARY) container.dictionary.refresh()
        if (screen == SettingsScreen.DEVELOPER) container.developer.refreshProfile()
    }

    fun back() {
        if (container.developer.state.value.profileSwitching) return
        closeTransientFeatures()
        container.navigation.back()
    }

    fun retryEngine() {
        container.engineCoordinator.retry()
    }

    fun openLicense(asset: String, titleKey: String) {
        container.info.onAction(InfoAction.LoadLicense(asset, titleKey))
        container.navigation.openLicense(asset, titleKey)
    }

    private fun closeTransientFeatures() {
        container.tuning.closeTransient()
        container.dictionary.closeTransient()
    }

    override fun onCleared() {
        container.release()
        super.onCleared()
    }
}

/** Explicit factory: no reflective AndroidViewModel constructor lookup. */
class SettingsShellViewModelFactory(
    private val containerProvider: () -> SettingsContainer
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass != SettingsShellViewModel::class.java) {
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
        @Suppress("UNCHECKED_CAST")
        return SettingsShellViewModel(containerProvider()) as T
    }

    override fun <T : ViewModel> create(
        modelClass: Class<T>,
        extras: CreationExtras
    ): T = create(modelClass)
}
