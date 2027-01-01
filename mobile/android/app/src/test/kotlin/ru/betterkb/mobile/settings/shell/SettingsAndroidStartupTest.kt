package ru.betterkb.mobile.settings.shell

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.betterkb.mobile.settings.core.SettingsScreen

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsAndroidStartupTest {
    @Test
    fun androidPlatformCreatesShellViewModelThroughFactory() {
        val app = RuntimeEnvironment.getApplication()
        val container = SettingsContainer.create(app, debug = true)
        val factory = SettingsShellViewModelFactory { container }
        val store = ViewModelStore()
        val provider = ViewModelProvider(store, factory)
        val viewModel = provider[SettingsShellViewModel::class.java]
        assertSame(viewModel, provider[SettingsShellViewModel::class.java])
        assertSame(container, viewModel.container)
        assertEquals(SettingsScreen.HOME, container.navigation.state.value.currentScreen)
        viewModel.navigate(SettingsScreen.SOUND)
        assertEquals(SettingsScreen.SOUND, container.navigation.state.value.currentScreen)
        viewModel.back()
        assertEquals(SettingsScreen.HOME, container.navigation.state.value.currentScreen)
        store.clear()
    }
}
