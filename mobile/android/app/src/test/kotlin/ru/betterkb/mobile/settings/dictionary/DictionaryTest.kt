package ru.betterkb.mobile.settings.dictionary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DictionaryTest {
    @Test
    fun classifiesFiltersAndSwipes() {
        val user = listOf("привет", "Девочка")
        val blocked = listOf("какао")
        val learned = listOf("ёлка")
        assertEquals(DictionaryModel.AddResult.EMPTY,
            DictionaryModel.classify("   ", user, blocked, learned))
        assertEquals(DictionaryModel.AddResult.EXISTS_USER,
            DictionaryModel.classify("  ПРИВЕТ ", user, blocked, learned))
        assertEquals(DictionaryModel.AddResult.EXISTS_BLOCKED,
            DictionaryModel.classify("Какао", user, blocked, learned))
        assertEquals(DictionaryModel.AddResult.EXISTS_LEARNED,
            DictionaryModel.classify("ЁЛКА", user, blocked, learned))
        assertEquals(DictionaryModel.AddResult.NEW_WORD,
            DictionaryModel.classify("новое", user, blocked, learned))
        assertEquals(1, DictionaryModel.tabForResult(DictionaryModel.AddResult.EXISTS_BLOCKED))
        assertEquals(2, DictionaryModel.tabForResult(DictionaryModel.AddResult.EXISTS_LEARNED))

        val source = listOf("Привет", "девочка", "поле")
        val lower = ArrayList<String>()
        DictionaryModel.fillLower(source, lower)
        val out = ArrayList<String>()
        DictionaryModel.filterInto(source, lower, "ПР", out)
        assertEquals(listOf("Привет"), out)
        DictionaryModel.filterInto(source, lower, "", out)
        assertEquals(source, out)
        DictionaryModel.filterInto(source, lower, "нет", out)
        assertTrue(out.isEmpty())
        assertTrue(DictionaryModel.filter(null, "x").isEmpty())
        assertFalse(DictionaryModel.containsIgnoreCase(null, "x"))
        assertFalse(DictionaryModel.containsIgnoreCase(source, "  "))

        assertEquals(1, DictionaryModel.swipeTarget(0, -200f, 100f))
        assertEquals(0, DictionaryModel.swipeTarget(1, 200f, 100f))
        assertNull(DictionaryModel.swipeTarget(0, 200f, 100f))
        assertNull(DictionaryModel.swipeTarget(2, -200f, 100f))
        assertNull(DictionaryModel.swipeTarget(1, 30f, 100f))
    }

    @Test
    fun filterCacheReusesLowercaseProjectionAndInvalidates() {
        val cache = DictionaryFilterCache()
        val source = listOf("Привет", "девочка", "Поле")
        assertEquals(listOf("Привет"), cache.filter(source, 0, "пр"))
        assertEquals(listOf("девочка", "Поле"), cache.filter(source, 0, ""))
        cache.invalidate()
        assertEquals(listOf("Поле"), cache.filter(source, 0, "пол"))
        val other = listOf("другое")
        assertEquals(other, cache.filter(other, 1, ""))
    }

    @Test
    fun reducerTracksTabQueryConfirmState() {
        var state = DictionaryUiState()
        state = DictionaryReducer.withQuery(state, "word")
        assertEquals("word", state.query)
        state = DictionaryReducer.withView(
            state, 2, "word", listOf("word"), 1, listOf(0, 0, 1))
        assertEquals(2, state.tab)
        assertEquals(listOf("word"), state.items)
        state = DictionaryReducer.requestForgetAll(state)
        assertTrue(state.showForgetConfirm)
        state = DictionaryReducer.dismissForgetAll(state)
        assertFalse(state.showForgetConfirm)
        state = DictionaryReducer.withView(state, 99, "", emptyList(), 0, listOf(0, 0, 0))
        assertEquals(2, state.tab)
    }
}
