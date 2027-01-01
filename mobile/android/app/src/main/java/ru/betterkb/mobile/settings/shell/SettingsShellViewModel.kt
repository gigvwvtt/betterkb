package ru.betterkb.mobile.settings.shell

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.info.InfoAction

/** Thin shell coordinator: navigation, engine lifecycle and container ownership only. */
class SettingsShellViewModel(application: Application) : AndroidViewModel(application) {
    val container = SettingsContainer(application)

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
