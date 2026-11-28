package org.khmerkb.core.suggest

import org.khmerkb.core.builtin.BuiltIn
import org.khmerkb.core.cluster.ClusterNormalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NextWordTest {
    private val zw = "​"

    @Test
    fun previousWordNeedsASeparator() {
        assertEquals("សូម", WordHistory.previousWord("សូម$zw"))
        assertEquals("សូម", WordHistory.previousWord("សូម${zw}អរ")) // while typing the next word
        assertEquals("thank", WordHistory.previousWord("thank "))
        assertEquals("thank", WordHistory.previousWord("Hi. thank yo"))
        assertEquals("thank", WordHistory.previousWord("thank yo"))
        assertNull(WordHistory.previousWord("thank.")) // punctuation starts a new context
        assertNull(WordHistory.previousWord("ok. "))
        assertNull(WordHistory.previousWord("សូម")) // still typing the first word
        assertNull(WordHistory.previousWord(""))
    }

    @Test
    fun learnedPairsComeFirst() {
        val h = WordHistory()
        repeat(3) { h.learnPair("សូម", "ស្វាគមន៍") }
        h.learnPair("សូម", "ជួយ")
        val s = Suggester(h, WordList.parse(""), WordList.parse(""), NextWords.parse("សូម\tអរគុណ ជួយ"), NextWords.parse(""))
        assertEquals(listOf("ស្វាគមន៍", "ជួយ", "អរគុណ"), s.suggest("", khmer = true, previous = "សូម"))
        // typing the next word narrows the followers
        assertEquals(listOf("អរគុណ"), s.suggest("អ", khmer = true, previous = "សូម"))
    }

    @Test
    fun justTypedWordIsNotSuggestedAgain() {
        // the word just finished is the most-typed one, with no learned follower yet
        val h = WordHistory().apply { repeat(5) { learn("សួស្តី") }; learn("ញ៉ាំបាយ"); learn("បាយ") }
        val dict = WordList.parse("និង\nជា\nនៅ\n")
        val s = Suggester(h, dict, WordList.parse(""), NextWords.parse(""), NextWords.parse(""))
        val after = s.suggest("", khmer = true, previous = "សួស្តី")
        assertTrue("សួស្តី" !in after, "$after")
        assertEquals(3, after.size) // still a full bar
        assertEquals(listOf("បាយ", "ញ៉ាំបាយ", "និង"), after) // equal use → most recent first, then dictionary
        // without a previous word (start of text) it is still the top suggestion
        assertEquals("សួស្តី", s.suggest("", khmer = true).first())
        // once the next word is started, a matching repeat is allowed
        assertEquals("សួស្តី", s.suggest("សួ", khmer = true, previous = "សួស្តី").first())
        // English, any case
        val e = Suggester(WordHistory().apply { repeat(3) { learn("hello") }; learn("world") }, WordList.parse(""), WordList.parse(""), NextWords.parse(""), NextWords.parse(""))
        assertEquals(listOf("world"), e.suggest("", khmer = false, previous = "Hello"))
    }

    @Test
    fun englishPairsIgnoreCase() {
        val h = WordHistory().apply { learnPair("Thank", "you") }
        assertEquals(listOf("you"), h.next("thank"))
        val s = Suggester(h, WordList.parse(""), WordList.parse(""), NextWords.parse(""), NextWords.parse("good\tmorning night"))
        assertEquals(listOf("morning", "night"), s.suggest("", khmer = false, previous = "Good"))
        assertEquals(listOf("Morning"), s.suggest("M", khmer = false, previous = "good"))
    }

    @Test
    fun noFollowersFromTheOtherLanguage() {
        val s = Suggester(WordHistory(), WordList.parse(""), WordList.parse(""), NextWords.parse("សូម\tអរគុណ"), NextWords.parse(""))
        assertEquals(emptyList(), s.suggest("", khmer = false, previous = "សូម"))
    }

    @Test
    fun pairsAreSavedAndBounded() {
        val h = WordHistory(maxPairs = 10)
        repeat(4) { h.learnPair("good", "morning") }
        for (i in 0 until 30) h.learnPair("w" + ('a' + i % 26) + ('a' + i / 26), "xyz")
        assertTrue(h.pairSize <= 10)
        val again = WordHistory().apply { load(h.serialize()) }
        assertEquals(listOf("morning"), again.next("good"))
        assertEquals(h.pairSize, again.pairSize)
        h.forget("morning")
        assertEquals(emptyList(), h.next("good"))
    }

    @Test
    fun builtInPairFilesAreClean() {
        val n = ClusterNormalizer()
        for (f in listOf(NextWords.KHMER_FILE, NextWords.ENGLISH_FILE)) {
            val words = BuiltIn.rawFile(f)!!.lineSequence()
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .flatMap { it.split('\t', ' ') }.filter { it.isNotBlank() }.toList()
            assertEquals(emptyList(), words.filter { !WordHistory.isLearnable(it) || n.normalize(it) != it }, f)
        }
        assertEquals(listOf("អរគុណ", "ជួយ", "ទោស", "អញ្ជើញ"), NextWords.khmer.after("សូម"))
        assertEquals(listOf("you"), NextWords.english.after("Thank"))
    }
}
