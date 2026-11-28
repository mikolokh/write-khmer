package org.khmerkb.core.suggest

import org.khmerkb.core.builtin.BuiltIn

/** Built-in "word → emoji" suggestions (Khmer and English), one "word<TAB>emoji emoji …" line each. */
class EmojiMap private constructor(private val map: Map<String, List<String>>) {

    val size: Int get() = map.size

    /** Emoji for exactly [word] (case-insensitive for Latin). */
    fun forWord(word: String): List<String> = if (word.isEmpty()) emptyList() else map[WordHistory.pairKey(word)].orEmpty()

    /**
     * Emoji for the word being typed, or — when no word is started — for the word just finished.
     * [previous] is [WordHistory.previousWord].
     */
    fun suggest(current: String, previous: String?, limit: Int): List<String> =
        (if (current.isNotEmpty()) forWord(current) else previous?.let(::forWord).orEmpty()).take(limit)

    companion object {
        const val FILE = "dict/emoji.txt"

        /**
         * Fills [limit] strip slots: word suggestions keep priority (at most `limit - 1` when there is an emoji),
         * emoji take the remaining slots.
         */
        fun merge(words: List<String>, emoji: List<String>, limit: Int = 3): List<String> {
            if (emoji.isEmpty()) return words.take(limit)
            val w = words.take(limit - 1)
            return w + emoji.take(limit - w.size)
        }

        /** The first occurrence of a word wins; blank lines, `#` comments and bad lines are skipped. */
        fun parse(text: String): EmojiMap {
            val map = LinkedHashMap<String, List<String>>()
            for (raw in text.lineSequence()) {
                if (raw.isBlank() || raw.trimStart().startsWith("#")) continue
                val tab = raw.indexOf('\t')
                if (tab < 0) continue
                val word = raw.substring(0, tab).trim()
                if (!WordHistory.isLearnable(word)) continue
                val emoji = raw.substring(tab + 1).split(' ').map { it.trim() }.filter { isEmoji(it) }.distinct()
                if (emoji.isNotEmpty()) map.getOrPut(WordHistory.pairKey(word)) { emoji }
            }
            return EmojiMap(map)
        }

        /** Loose check: non-empty and contains no letters or digits (so a typo in the file can't insert text). */
        fun isEmoji(s: String): Boolean = s.isNotEmpty() && s.none { it.isLetterOrDigit() } && s.any { it.isSurrogate() || it.code >= 0x2000 }

        val builtIn: EmojiMap by lazy { parse(BuiltIn.rawFile(FILE).orEmpty()) }
    }
}
