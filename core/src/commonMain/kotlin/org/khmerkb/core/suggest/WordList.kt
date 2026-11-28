package org.khmerkb.core.suggest

import org.khmerkb.core.builtin.BuiltIn

/**
 * Read-only ranked word list (line order = rank, most common first). Prefix lookups use a sorted copy and
 * binary search, so it stays fast when the small starter list is replaced by the full licensed dictionary.
 */
class WordList private constructor(private val sorted: Array<String>, private val rankOf: Map<String, Int>) {

    val size: Int get() = sorted.size

    operator fun contains(word: String): Boolean = word in rankOf

    fun rank(word: String): Int? = rankOf[word]

    /** Most common words starting with [prefix] (never the prefix itself). Empty prefix → the most common words. */
    fun complete(prefix: String, limit: Int): List<String> {
        if (limit <= 0) return emptyList()
        if (prefix.isEmpty()) return byRank.take(limit)
        var lo = lowerBound(prefix)
        val out = ArrayList<String>()
        while (lo < sorted.size && sorted[lo].startsWith(prefix)) {
            if (sorted[lo] != prefix) out += sorted[lo]
            lo++
        }
        return out.sortedBy { rankOf.getValue(it) }.take(limit)
    }

    private val byRank: List<String> by lazy { rankOf.entries.sortedBy { it.value }.map { it.key } }

    private fun lowerBound(key: String): Int {
        var lo = 0
        var hi = sorted.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (sorted[mid] < key) lo = mid + 1 else hi = mid
        }
        return lo
    }

    companion object {
        const val KHMER_FILE = "dict/km-words.txt"
        const val ENGLISH_FILE = "dict/en-words.txt"

        /** Blank lines, `#` comments, junk and duplicates are skipped; the first occurrence sets the rank. */
        fun parse(text: String): WordList {
            val rank = LinkedHashMap<String, Int>()
            for (raw in text.lineSequence()) {
                val w = raw.trim()
                if (w.isEmpty() || w.startsWith("#") || !WordHistory.isLearnable(w) || w in rank) continue
                rank[w] = rank.size
            }
            return WordList(rank.keys.sorted().toTypedArray(), rank)
        }

        val khmer: WordList by lazy { parse(BuiltIn.rawFile(KHMER_FILE).orEmpty()) }
        val english: WordList by lazy { parse(BuiltIn.rawFile(ENGLISH_FILE).orEmpty()) }
    }
}

/** Built-in "word → likely next words" pairs, one "word<TAB>next1 next2 …" line each. */
class NextWords private constructor(private val map: Map<String, List<String>>) {

    val size: Int get() = map.size

    fun after(previous: String): List<String> = map[WordHistory.pairKey(previous)].orEmpty()

    companion object {
        const val KHMER_FILE = "dict/km-next.txt"
        const val ENGLISH_FILE = "dict/en-next.txt"

        fun parse(text: String): NextWords {
            val map = LinkedHashMap<String, List<String>>()
            for (raw in text.lineSequence()) {
                if (raw.isBlank() || raw.trimStart().startsWith("#")) continue
                val tab = raw.indexOf('\t')
                if (tab < 0) continue
                val prev = raw.substring(0, tab).trim()
                if (!WordHistory.isLearnable(prev)) continue
                val next = raw.substring(tab + 1).split(' ').map { it.trim() }.filter(WordHistory::isLearnable).distinct()
                if (next.isNotEmpty()) map[WordHistory.pairKey(prev)] = next
            }
            return NextWords(map)
        }

        val khmer: NextWords by lazy { parse(BuiltIn.rawFile(KHMER_FILE).orEmpty()) }
        val english: NextWords by lazy { parse(BuiltIn.rawFile(ENGLISH_FILE).orEmpty()) }
    }
}

/**
 * Merges, in order: words the user typed after [previous] word, built-in next-word pairs, the user's own
 * most-typed words, and the built-in dictionaries.
 */
class Suggester(
    private val history: WordHistory,
    private val khmerDictionary: WordList = WordList.khmer,
    private val englishDictionary: WordList = WordList.english,
    private val khmerNext: NextWords = NextWords.khmer,
    private val englishNext: NextWords = NextWords.english,
) {

    fun suggest(prefix: String, limit: Int = 3, khmer: Boolean, previous: String? = null): List<String> {
        val isKhmer = if (prefix.isEmpty()) khmer else WordHistory.isKhmerWord(prefix)
        // Right after a word, never offer that same word again (it is now one of the most-typed words).
        // Once the next word is started, a matching repeat is allowed.
        fun repeatsPrevious(w: String) = prefix.isEmpty() && previous != null && w.equals(previous, ignoreCase = true)
        val followers = if (previous == null) emptyList() else {
            val builtIn = (if (WordHistory.isKhmerWord(previous)) khmerNext else englishNext).after(previous)
                .filter { prefix.isEmpty() || it.startsWith(prefix, ignoreCase = true) && !it.equals(prefix, ignoreCase = true) }
            (history.next(previous, prefix, limit) + builtIn)
                .filter { prefix.isNotEmpty() || WordHistory.isKhmerWord(it) == khmer } // language was switched
                .filterNot(::repeatsPrevious)
        }
        val own = history.suggest(prefix, limit + 1, khmer).filterNot(::repeatsPrevious)
        val have = followers.size + own.size
        val fromDictionary =
            if (have >= limit) emptyList()
            else if (isKhmer) khmerDictionary.complete(prefix, limit + have)
            // English: the list is lowercase; with nothing typed yet, don't guess (sentence start, names …).
            else if (prefix.isEmpty()) emptyList()
            else englishDictionary.complete(prefix.lowercase(), limit + have)
        val all = followers + own + fromDictionary.filterNot(::repeatsPrevious)
        return (if (isKhmer) all else all.map { matchCase(prefix, it) })
            .distinctBy { it.lowercase() }
            .filter { it != prefix }
            .take(limit)
    }

    companion object {
        /** "Hel" → "Hello", "HEL" → "HELLO", "hel" → word as stored. */
        fun matchCase(prefix: String, word: String): String = when {
            prefix.length >= 2 && prefix.all { !it.isLetter() || it.isUpperCase() } -> word.uppercase()
            prefix.firstOrNull()?.isUpperCase() == true -> word.replaceFirstChar { it.uppercaseChar() }
            else -> word
        }
    }
}
