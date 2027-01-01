package ru.betterkb.mobile.settings.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.betterkb.mobile.settings.testing.InMemoryPrefsStore

class SoundTest {
    @Test
    fun prefsStoreUsesKeyboardDefaultsAndClamps() {
        val prefs = PrefsSoundSettingsStore(InMemoryPrefsStore())
        assertTrue(prefs.soundEnabled())
        assertEquals(60, prefs.soundVolume())
        assertEquals(60, prefs.soundVolumeDisplay())
        assertTrue(prefs.vibrateEnabled())
        assertEquals(25, prefs.hapticDuration())

        prefs.setSoundVolume(137)
        assertEquals(100, prefs.soundVolume())
        prefs.setSoundVolume(-4)
        assertEquals(0, prefs.soundVolume())
        prefs.setSoundVolume(63)
        assertEquals(63, prefs.soundVolume())
        assertEquals(65, prefs.soundVolumeDisplay())

        prefs.setHapticDuration(500)
        assertEquals(80, prefs.hapticDuration())
        prefs.setHapticDuration(0)
        assertEquals(1, prefs.hapticDuration())
        prefs.setSoundEnabled(false)
        assertEquals(false, prefs.soundEnabled())
        prefs.setVibrateEnabled(false)
        assertEquals(false, prefs.vibrateEnabled())
    }

    @Test
    fun reducerUpdatesAllFeedbackState() {
        var state = SoundUiState()
        state = SoundReducer.withEnabled(state, false)
        state = SoundReducer.withVolume(state, 42)
        state = SoundReducer.withVibrate(state, false)
        state = SoundReducer.withHapticTicks(state, true)
        state = SoundReducer.withHapticDuration(state, 55)
        state = SoundReducer.withTestResult(state, SoundFeedbackResult(
            soundEnabled = false, volume = 42, vibrateEnabled = false))
        assertEquals(false, state.soundEnabled)
        assertEquals(42, state.volume)
        assertEquals(false, state.vibrateEnabled)
        assertEquals(true, state.hapticTicks)
        assertEquals(55, state.hapticDuration)
        assertEquals(42, state.testResult?.volume)

        state = SoundReducer.withSnapshot(state, true, 80, true, false, 30)
        assertEquals(80, state.volume)
        assertEquals(30, state.hapticDuration)
        assertEquals(42, state.testResult?.volume)
    }
}
