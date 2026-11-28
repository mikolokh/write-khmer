package org.khmerkb.core.suggest

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WordHistoryTest {

    @Test
    fun mostTypedFirst() {
        val h = WordHistory()
        repeat(3) { h.learn("សួស្តី") }
        h.learn("សួរ")
        repeat(2) { h.learn("សុខ") }
        assertEquals(listOf("សួស្តី", "សួរ"), h.suggest("សួ"))
        assertEquals(listOf("សួស្តី", "សុខ", "សួរ"), h.suggest("ស"))
    }

    @Test
    fun emptyPrefixGivesTopWordsOfTheLanguage() {
        val h = WordHistory()
        repeat(2) { h.learn("hello") }
        h.learn("ខ្មែរ")
        assertEquals(listOf("ខ្មែរ"), h.suggest("", khmer = true))
        assertEquals(listOf("hello"), h.suggest("", khmer = false))
    }

    @Test
    fun exactWordIsNotSuggestedBack() {
        val h = WordHistory()
        h.learn("hello")
        assertEquals(emptyList(), h.suggest("hello"))
        assertEquals(listOf("hello"), h.suggest("Hel"))
    }

    @Test
    fun tieBrokenByRecency() {
        val h = WordHistory()
        h.learn("abc"); h.learn("abd")
        assertEquals(listOf("abd", "abc"), h.suggest("ab"))
    }

    @Test
    fun currentWordStopsAtSeparators() {
        assertEquals("ខ្មែ", WordHistory.currentWord("សួស្តី​ខ្មែ"))
        assertEquals("wor", WordHistory.currentWord("hello wor"))
        assertEquals("", WordHistory.currentWord("សួស្តី​"))
        assertEquals("", WordHistory.currentWord("ok។"))
    }

    @Test
    fun junkIsNotLearned() {
        assertFalse(WordHistory.isLearnable("ក"))
        assertFalse(WordHistory.isLearnable("ក្"))
        assertFalse(WordHistory.isLearnable("ាក"))
        assertFalse(WordHistory.isLearnable("ab1"))
        assertTrue(WordHistory.isLearnable("ក្រ"))
    }

    @Test
    fun saveAndLoad() {
        val h = WordHistory()
        repeat(2) { h.learn("ខ្មែរ") }
        h.learn("hello")
        assertTrue(h.dirty)
        val again = WordHistory().apply { load(h.serialize() + "bad line\n\tx\n") }
        assertEquals(2, again.count("ខ្មែរ"))
        assertEquals(2, again.size)
        assertFalse(again.dirty)
    }

    @Test
    fun entriesListMostUsedFirstAndForgetRemovesPairs() {
        val h = WordHistory()
        h.learn("សួរ"); repeat(3) { h.learn("ខ្មែរ") }; h.learn("hello")
        h.learnPair("ភាសា", "ខ្មែរ"); h.learnPair("ខ្មែរ", "សួរ")
        assertEquals(listOf("ខ្មែរ" to 3, "hello" to 1, "សួរ" to 1), h.entries())
        h.forget("ខ្មែរ")
        assertEquals(listOf("hello", "សួរ"), h.entries().map { it.first })
        assertEquals(emptyList(), h.next("ភាសា"))
        assertEquals(emptyList(), h.next("ខ្មែរ"))
        assertEquals(0, h.pairSize)
        // survives a save/load round trip
        assertEquals(h.entries(), WordHistory().apply { load(h.serialize()) }.entries())
    }

    @Test
    fun clearForgetsWordsAndPairs() {
        val h = WordHistory()
        h.learn("ខ្មែរ"); h.learnPair("thank", "you")
        h.clear()
        assertEquals(0, h.size)
        assertEquals(0, h.pairSize)
        assertEquals(emptyList(), h.next("thank"))
        assertEquals("", h.serialize())
        assertFalse(h.dirty)
    }

    @Test
    fun keepsSizeBounded() {
        val h = WordHistory(maxWords = 10)
        repeat(5) { h.learn("keep") }
        for (i in 0 until 30) h.learn("w" + ('a' + i % 26) + ('a' + i / 26))
        assertTrue(h.size <= 10)
        assertEquals(5, h.count("keep"))
    }
}
