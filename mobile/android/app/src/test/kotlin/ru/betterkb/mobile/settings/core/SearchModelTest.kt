package ru.betterkb.mobile.settings.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchModelTest {
    @Test
    fun matchesAndHighlightsCaseInsensitiveQueries() {
        assertTrue(SearchModel.matches("Звук и вибрация", "  ЗВУК "))
        assertFalse(SearchModel.matches("Звук и вибрация", "тема"))
        assertFalse(SearchModel.matches(null, "звук"))
        assertFalse(SearchModel.matches("Звук", "  "))
        assertArrayEquals(intArrayOf(7, 11), SearchModel.range("Звук и Вибрация", "вибр"))
        assertNull(SearchModel.range("Привет", ""))
    }

    @Test
    fun filtersEntriesByTitleSubtitleAndKeywords() {
        val entries = listOf(
            SearchModel.Entry("Theme", "Appearance", "theme color", SettingsScreen.APPEARANCE),
            SearchModel.Entry("Sound", "Audio", "sound vibration", SettingsScreen.SOUND)
        )
        assertEquals(listOf(entries[0]), SearchModel.filter(entries, "COLOR"))
        assertTrue(SearchModel.filter(entries, " ").isEmpty())
        assertEquals(SettingsScreen.SOUND, entries[1].screen)
        assertEquals("anchor", SearchModel.Entry.create(
            "T", "S", "K", SettingsScreen.SOUND, "anchor").anchor)
    }
}
