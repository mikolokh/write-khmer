package org.khmerkb.core.suggest

import org.khmerkb.core.builtin.BuiltIn
import org.khmerkb.core.cluster.ClusterNormalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EmojiMapTest {

    @Test
    fun exactWordOrJustFinishedWord() {
        val m = EmojiMap.parse("love\t❤️ 🥰\nស្រលាញ់\t❤️\n")
        assertEquals(listOf("❤️", "🥰"), m.suggest("Love", previous = null, limit = 3))
        assertEquals(listOf("❤️"), m.suggest("", previous = "ស្រលាញ់", limit = 3))
        assertEquals(emptyList(), m.suggest("lov", previous = null, limit = 3)) // only whole words
        // typing a new word: the previous word's emoji are no longer offered
        assertEquals(emptyList(), m.suggest("ខ", previous = "ស្រលាញ់", limit = 3))
    }

    @Test
    fun wordsKeepPriority() {
        assertEquals(listOf("a1", "a2", "❤️"), EmojiMap.merge(listOf("a1", "a2", "a3"), listOf("❤️", "🥰")))
        assertEquals(listOf("a1", "❤️", "🥰"), EmojiMap.merge(listOf("a1"), listOf("❤️", "🥰", "😍")))
        assertEquals(listOf("❤️", "🥰"), EmojiMap.merge(emptyList(), listOf("❤️", "🥰")))
        assertEquals(listOf("a1", "a2"), EmojiMap.merge(listOf("a1", "a2"), emptyList()))
    }

    @Test
    fun badLinesAreSkipped() {
        val m = EmojiMap.parse("# c\nhappy\tsmile 😊\nnoTab 😊\n\t😊\n")
        assertEquals(listOf("😊"), m.forWord("happy")) // "smile" is text, not an emoji
        assertEquals(1, m.size)
        assertFalse(EmojiMap.isEmoji("abc"))
        assertTrue(EmojiMap.isEmoji("🇰🇭"))
        assertTrue(EmojiMap.isEmoji("☕"))
    }

    @Test
    fun builtInFileIsClean() {
        val n = ClusterNormalizer()
        val lines = BuiltIn.rawFile(EmojiMap.FILE)!!.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.toList()
        val bad = lines.filter { line ->
            val parts = line.split('\t')
            parts.size != 2 || !WordHistory.isLearnable(parts[0]) || n.normalize(parts[0]) != parts[0] ||
                (!WordHistory.isKhmerWord(parts[0]) && parts[0] != parts[0].lowercase()) ||
                parts[1].split(' ').any { !EmojiMap.isEmoji(it) }
        }
        assertEquals(emptyList(), bad)
        assertEquals(listOf("❤️", "🥰", "😍"), EmojiMap.builtIn.forWord("ស្រលាញ់"))
        assertEquals("🇰🇭", EmojiMap.builtIn.forWord("Cambodia").first())
    }
}
