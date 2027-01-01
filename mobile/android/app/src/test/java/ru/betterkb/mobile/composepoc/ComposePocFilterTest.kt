package ru.betterkb.mobile.composepoc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposePocFilterTest {
    private val categories = listOf(
        PocCategory(
            id = "gestures",
            title = "Жесты",
            rows = listOf(
                PocRow(
                    key = "swipe_typing",
                    title = "Свайп-набор слов",
                    summary = "Набор слов проведением по буквам",
                    kind = PocRowKind.ENGINE,
                ),
                PocRow(
                    key = "record_gestures",
                    title = "Записывать жесты свайпа",
                    summary = "Сохранять образцы свайпов для диагностики",
                    kind = PocRowKind.ENGINE,
                ),
            ),
        ),
        PocCategory(
            id = "sound",
            title = "Sound",
            rows = listOf(
                PocRow(
                    key = "sound",
                    title = "Key sounds",
                    summary = "",
                    kind = PocRowKind.PREF,
                ),
                PocRow(
                    key = "sound_volume",
                    title = "Key sound volume",
                    summary = "0–100%",
                    kind = PocRowKind.SLIDER_SOUND,
                ),
            ),
        ),
    )

    @Test
    fun blankQueryKeepsEverything() {
        assertEquals(categories, PocFilter.filter(categories, ""))
        assertEquals(categories, PocFilter.filter(categories, "   "))
    }

    @Test
    fun matchesTitleSummaryAndKeyCaseInsensitively() {
        val swipe = PocFilter.filter(categories, "НАБОР")
        assertEquals(1, swipe.size)
        assertEquals(listOf("swipe_typing"), swipe[0].rows.map { it.key })

        val bySummary = PocFilter.filter(categories, "образцы")
        assertEquals(listOf("record_gestures"), bySummary[0].rows.map { it.key })

        val byKey = PocFilter.filter(categories, "SOUND_VOLUME")
        assertEquals(listOf("sound_volume"), byKey[0].rows.map { it.key })

        val english = PocFilter.filter(categories, "key sounds")
        assertEquals(listOf("sound"), english[0].rows.map { it.key })
    }

    @Test
    fun categoryTitleMatchKeepsAllRows() {
        val matches = PocFilter.filter(categories, "sound")
        assertEquals(1, matches.size)
        assertEquals(listOf("sound", "sound_volume"), matches[0].rows.map { it.key })
    }

    @Test
    fun nonMatchingCategoriesAreDropped() {
        val matches = PocFilter.filter(categories, "autocorrect")
        assertTrue(matches.isEmpty())
    }

    @Test
    fun entriesKeepUniqueKeysAndContentTypes() {
        val entries = PocFilter.buildEntries(categories)
        assertEquals(
            listOf(
                "cat_gestures",
                "row_swipe_typing",
                "row_record_gestures",
                "cat_sound",
                "row_sound",
                "row_sound_volume",
            ),
            entries.map { it.key },
        )
        assertEquals(PocContentTypes.HEADER, entries[0].contentType)
        assertEquals(PocContentTypes.SWITCH, entries[1].contentType)
        assertEquals(PocContentTypes.SLIDER, entries.last().contentType)
        assertEquals(entries.size, entries.map { it.key }.toSet().size)
    }
}
