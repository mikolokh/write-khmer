package org.khmerkb.core.suggest

import org.khmerkb.core.builtin.BuiltIn
import org.khmerkb.core.cluster.ClusterNormalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WordListTest {

    @Test
    fun builtInListLoads() {
        val list = WordList.khmer
        assertTrue(list.size > 500, "only ${list.size} words")
        assertEquals(0, list.rank("និង"))
        assertTrue("ភ្នំពេញ" in list)
    }

    @Test
    fun builtInWordsAreNormalisedAndClean() {
        val normalizer = ClusterNormalizer()
        val lines = BuiltIn.rawFile(WordList.KHMER_FILE)!!.lineSequence()
            .map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toList()
        val notNormal = lines.filter { normalizer.normalize(it) != it }
        assertEquals(emptyList(), notNormal, "words not in normalised cluster order")
        val junk = lines.filter { it.length >= 2 && !WordHistory.isLearnable(it) }
        assertEquals(emptyList(), junk)
    }

    @Test
    fun completionIsByRank() {
        val list = WordList.parse("ការ\nការងារ\nកម្ពុជា\nកាហ្វេ\n# comment\nការ\n")
        assertEquals(4, list.size) // duplicate skipped
        assertEquals(listOf("ការ", "ការងារ", "កាហ្វេ"), list.complete("កា", 5))
        assertEquals(listOf("ការងារ"), list.complete("ការ", 5)) // never the prefix itself
        assertEquals(listOf("ការ", "ការងារ", "កម្ពុជា", "កាហ្វេ"), list.complete("ក", 5))
        assertEquals(listOf("ការ", "ការងារ"), list.complete("", 2))
        assertEquals(emptyList(), list.complete("ខ", 3))
    }

    @Test
    fun builtInEnglishListIsClean() {
        val lines = BuiltIn.rawFile(WordList.ENGLISH_FILE)!!.lineSequence()
            .map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toList()
        assertEquals(emptyList(), lines.filter { it != it.lowercase() || !it.all { c -> c in 'a'..'z' } })
        assertTrue(WordList.english.size > 500, "only ${WordList.english.size} words")
        assertEquals(0, WordList.english.rank("the"))
    }

    @Test
    fun englishCompletionMatchesCase() {
        val en = WordList.parse("the\nthank\nthanks\nthat\nhello\nhelp\n")
        val s = Suggester(WordHistory(), WordList.parse(""), en)
        assertEquals(listOf("thank", "thanks"), s.suggest("tha", khmer = false).filter { it.startsWith("than") })
        assertEquals(listOf("Hello", "Help"), s.suggest("Hel", khmer = false))
        assertEquals(listOf("HELLO", "HELP"), s.suggest("HEL", khmer = false))
        assertEquals(emptyList(), s.suggest("", khmer = false)) // no guessing before a word is started
        // own words first, no case duplicates
        val h = WordHistory().apply { repeat(3) { learn("help") } }
        assertEquals(listOf("help", "hello"), Suggester(h, WordList.parse(""), en).suggest("hel", khmer = false))
    }

    @Test
    fun ownWordsComeFirst() {
        val dict = WordList.parse("ការ\nការងារ\nកាហ្វេ\nកម្ពុជា\n")
        val h = WordHistory().apply { repeat(2) { learn("កាហ្វេ") } }
        val s = Suggester(h, dict)
        assertEquals(listOf("កាហ្វេ", "ការ", "ការងារ"), s.suggest("កា", khmer = true))
        // English: no Khmer dictionary words
        assertEquals(emptyList(), s.suggest("", khmer = false))
        assertEquals(listOf("កាហ្វេ", "ការ", "ការងារ"), s.suggest("", khmer = true))
    }
}
