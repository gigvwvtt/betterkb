package ru.betterkb.mobile.settings.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.betterkb.mobile.settings.testing.RecordingLogger

class NavigationTest {
    @Test
    fun debugGateHidesDeveloperAndShare() {
        assertFalse(DebugGate.developerAvailable(false))
        assertTrue(DebugGate.developerAvailable(true))
        assertFalse(DebugGate.canOpen(SettingsScreen.DEVELOPER, false))
        assertTrue(DebugGate.canOpen(SettingsScreen.DEVELOPER, true))
        assertTrue(DebugGate.canOpen(SettingsScreen.HOME, false))
        assertFalse(DebugGate.shareAvailable(false))
        assertFalse(DebugGate.searchIncludesDeveloper(false))
        assertEquals(SettingsScreen.SOUND, SettingsScreen.fromKey("sound"))
        assertNull(SettingsScreen.fromKey("nope"))
        assertTrue(SettingsScreen.DEVELOPER.requiresDebug)
    }

    @Test
    fun navigationStackRespectsDebugGate() {
        val home = listOf(SettingsScreen.HOME)
        assertEquals(listOf(SettingsScreen.HOME, SettingsScreen.TEXT),
            SettingsNavigation.push(home, SettingsScreen.TEXT, debug = false))
        assertEquals(home, SettingsNavigation.push(home, SettingsScreen.DEVELOPER, debug = false))
        assertEquals(listOf(SettingsScreen.HOME, SettingsScreen.DEVELOPER),
            SettingsNavigation.push(home, SettingsScreen.DEVELOPER, debug = true))
        val pushedTwice = SettingsNavigation.push(home, SettingsScreen.SOUND, debug = false)
        assertEquals(pushedTwice, SettingsNavigation.push(
            pushedTwice, SettingsScreen.SOUND, debug = false))
        assertEquals(home, SettingsNavigation.pop(pushedTwice))
        assertEquals(home, SettingsNavigation.pop(home))
        assertEquals(listOf(SettingsScreen.HOME, SettingsScreen.LICENSE_TEXT),
            SettingsNavigation.openLicense(home, "licenses/public/Apache-2.0.txt"))
        assertEquals(home, SettingsNavigation.openLicense(home, ""))
    }

    @Test
    fun navigationHolderDrivesStackAndLogsScreens() {
        val logger = RecordingLogger()
        val effects = EffectBus()
        val holder = NavigationStateHolder(debug = true, logger = logger, effects = effects)
        assertEquals(SettingsScreen.HOME, holder.state.value.currentScreen)

        holder.navigate(SettingsScreen.SOUND)
        assertEquals(SettingsScreen.SOUND, holder.state.value.currentScreen)
        holder.navigate(SettingsScreen.DEVELOPER)
        assertEquals(3, holder.state.value.stack.size)
        holder.back()
        assertEquals(SettingsScreen.SOUND, holder.state.value.currentScreen)
        holder.openLicense("licenses/a.txt", "title")
        assertEquals(SettingsScreen.LICENSE_TEXT, holder.state.value.currentScreen)
        assertEquals("licenses/a.txt", holder.state.value.licenseAsset)
        holder.back()
        holder.back()
        assertEquals(SettingsScreen.HOME, holder.state.value.currentScreen)
        assertTrue(logger.events.any { it.startsWith("nav ") && it.contains("screen=sound") })
        assertTrue(logger.events.any { it.startsWith("license.open") })
        assertTrue(logger.events.any { it.startsWith("nav.back") })
    }

    @Test
    fun debugNavigationBlockedInRelease() {
        val holder = NavigationStateHolder(
            debug = false, logger = RecordingLogger(), effects = EffectBus())
        holder.navigate(SettingsScreen.DEVELOPER)
        assertEquals(SettingsScreen.HOME, holder.state.value.currentScreen)
        holder.openLicense("", "x")
        assertEquals(SettingsScreen.HOME, holder.state.value.currentScreen)
    }
}
