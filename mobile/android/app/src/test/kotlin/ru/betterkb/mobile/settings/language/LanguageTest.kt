package ru.betterkb.mobile.settings.language

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.betterkb.mobile.settings.testing.InMemoryPrefsStore

class LanguageTest {
    @Test
    fun prefsStoreNormalizesLanguageAndOneHanded() {
        val prefs = PrefsLanguageStore(InMemoryPrefsStore())
        assertEquals("ru", prefs.language())
        assertEquals("off", prefs.oneHandedSide())
        prefs.setLanguage("EN")
        assertEquals("en", prefs.language())
        prefs.setLanguage("")
        assertEquals("ru", prefs.language())
        prefs.setOneHandedSide("left")
        assertEquals("left", prefs.oneHandedSide())
        prefs.setOneHandedSide("diagonal")
        assertEquals("off", prefs.oneHandedSide())
    }

    @Test
    fun reducerKeepsLanguageListAndControls() {
        var state = LanguageUiState()
        assertEquals(listOf("ru", "en"), state.languages)
        state = LanguageReducer.withLang(state, "de")
        assertEquals(listOf("ru", "en", "de"), state.languages)
        state = LanguageReducer.withPhonetic(state, true)
        state = LanguageReducer.withOneHanded(state, "right")
        assertEquals(true, state.phonetic)
        assertEquals("right", state.oneHandedSide)
    }
}
