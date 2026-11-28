package org.khmerkb.core.suggest

import org.khmerkb.core.unicode.Khmer

/**
 * Words the user has typed, ranked by how often (then how recently) they were used, plus which word followed
 * which (for next-word suggestions). Stored on the device only, as plain text lines:
 * "word<TAB>count<TAB>lastUse" and "2<TAB>previous<TAB>next<TAB>count<TAB>lastUse".
 */
class WordHistory(private val maxWords: Int = 3000, private val maxPairs: Int = 10000) {

    private class Entry(var count: Int, var last: Long)

    private val words = HashMap<String, Entry>()
    /** previous word (lower-cased for Latin) → following word → use. */
    private val pairs = HashMap<String, HashMap<String, Entry>>()
    private var pairCount = 0
    private var clock = 0L

    val pairSize: Int get() = pairCount

    fun learnPair(previous: String, next: String) {
        if (!isLearnable(previous) || !isLearnable(next)) return
        val followers = pairs.getOrPut(pairKey(previous)) { HashMap() }
        val e = followers.getOrPut(next) { pairCount++; Entry(0, 0) }
        e.count++
        e.last = ++clock
        dirty = true
        if (pairCount > maxPairs) prunePairs()
    }

    /** Words the user typed after [previous], most frequent first, optionally starting with [prefix]. */
    fun next(previous: String, prefix: String = "", limit: Int = 3): List<String> {
        val followers = pairs[pairKey(previous)] ?: return emptyList()
        return followers.entries.asSequence()
            .filter { prefix.isEmpty() || it.key.startsWith(prefix, ignoreCase = true) && !it.key.equals(prefix, ignoreCase = true) }
            .sortedWith(compareByDescending<Map.Entry<String, Entry>> { it.value.count }.thenByDescending { it.value.last })
            .take(limit)
            .map { it.key }
            .toList()
    }

    private fun prunePairs() {
        val all = pairs.flatMap { (p, m) -> m.map { (n, e) -> Triple(p, n, e) } }
            .sortedWith(compareBy<Triple<String, String, Entry>> { it.third.count }.thenBy { it.third.last })
        for ((p, n, _) in all.take(pairCount - maxPairs * 9 / 10)) {
            val m = pairs[p] ?: continue
            if (m.remove(n) != null) pairCount--
            if (m.isEmpty()) pairs.remove(p)
        }
    }

    /** True when there are changes that have not been saved yet. */
    var dirty = false
        private set

    val size: Int get() = words.size

    fun count(word: String): Int = words[word]?.count ?: 0

    fun learn(word: String) {
        if (!isLearnable(word)) return
        val e = words.getOrPut(word) { Entry(0, 0) }
        e.count++
        e.last = ++clock
        dirty = true
        if (words.size > maxWords) prune()
    }

    /** All learned words with their use counts, most used (then most recent) first. */
    fun entries(): List<Pair<String, Int>> =
        words.entries
            .sortedWith(compareByDescending<Map.Entry<String, Entry>> { it.value.count }.thenByDescending { it.value.last })
            .map { it.key to it.value.count }

    /** Forgets every learned word and word pair. */
    fun clear() {
        words.clear()
        pairs.clear()
        pairCount = 0
        clock = 0
        dirty = false
    }

    fun forget(word: String) {
        if (words.remove(word) != null) dirty = true
        pairs.remove(pairKey(word))?.let { pairCount -= it.size; dirty = true }
        for (m in pairs.values) if (m.remove(word) != null) { pairCount--; dirty = true }
        pairs.values.removeAll { it.isEmpty() }
    }

    /**
     * Most-used words starting with [prefix] (case-insensitive). With an empty prefix, the most-used words
     * overall, limited to Khmer or non-Khmer words when [khmer] is given.
     */
    fun suggest(prefix: String, limit: Int = 3, khmer: Boolean? = null): List<String> =
        words.entries.asSequence()
            .filter { (w, _) ->
                if (prefix.isEmpty()) khmer == null || isKhmerWord(w) == khmer
                else w.length > prefix.length && w.startsWith(prefix, ignoreCase = true) ||
                    w.equals(prefix, ignoreCase = true) && w != prefix
            }
            .sortedWith(compareByDescending<Map.Entry<String, Entry>> { it.value.count }.thenByDescending { it.value.last })
            .take(limit)
            .map { it.key }
            .toList()

    fun serialize(): String = buildString {
        for ((w, e) in words) append(w).append('\t').append(e.count).append('\t').append(e.last).append('\n')
        for ((p, m) in pairs) for ((n, e) in m) {
            append(PAIR_TAG).append('\t').append(p).append('\t').append(n).append('\t')
                .append(e.count).append('\t').append(e.last).append('\n')
        }
    }

    fun markSaved() { dirty = false }

    /** Never fails: damaged lines are skipped. */
    fun load(text: String) {
        words.clear()
        pairs.clear()
        pairCount = 0
        for (line in text.lineSequence()) {
            val parts = line.split('\t')
            if (parts.size < 2) continue
            if (parts[0] == PAIR_TAG) {
                if (parts.size < 4) continue
                val (p, n) = parts[1] to parts[2]
                val c = parts[3].toIntOrNull() ?: continue
                if (!isLearnable(p) || !isLearnable(n) || c <= 0) continue
                val last = parts.getOrNull(4)?.toLongOrNull() ?: 0L
                val m = pairs.getOrPut(pairKey(p)) { HashMap() }
                if (m.put(n, Entry(c, last)) == null) pairCount++
                if (last > clock) clock = last
                continue
            }
            val w = parts[0]
            val c = parts[1].toIntOrNull() ?: continue
            if (!isLearnable(w) || c <= 0) continue
            val last = parts.getOrNull(2)?.toLongOrNull() ?: 0L
            words[w] = Entry(c, last)
            if (last > clock) clock = last
        }
        if (words.size > maxWords) prune()
        if (pairCount > maxPairs) prunePairs()
        dirty = false
    }

    private fun prune() {
        val keep = maxWords * 9 / 10
        words.entries
            .sortedWith(compareBy<Map.Entry<String, Entry>> { it.value.count }.thenBy { it.value.last })
            .take(words.size - keep)
            .map { it.key }
            .forEach { words.remove(it) }
    }

    companion object {
        private const val MAX_LEN = 40
        private const val PAIR_TAG = "2"

        /** Latin pairs ignore case ("Thank you" = "thank you"); Khmer has no case. */
        fun pairKey(word: String): String = if (isKhmerWord(word)) word else word.lowercase()

        /**
         * The finished word before the one being typed (or before the cursor, if no word is started), when only
         * spaces / ZWSP separate them. Punctuation, line breaks or no separator at all → null (new context).
         */
        fun previousWord(before: String): String? {
            var rest = before.dropLast(currentWord(before).length)
            var separators = 0
            while (rest.isNotEmpty() && (rest.last() == ' ' || rest.last() == Khmer.ZWSP) && separators < 3) {
                rest = rest.dropLast(1)
                separators++
            }
            if (separators == 0) return null
            return currentWord(rest).takeIf(::isLearnable)
        }

        /** Characters that are part of a word: Khmer letters, vowels and signs, and letters of other scripts. */
        fun isWordChar(c: Char): Boolean =
            c in 'ក'..'៓' || c == '៝' || c == Khmer.ZWNJ || c == Khmer.ZWJ || c.isLetter()

        /** The (possibly partial) word just before the cursor. */
        fun currentWord(before: String): String = before.takeLastWhile(::isWordChar)

        fun isKhmerWord(w: String): Boolean = w.any { it in 'ក'..'៿' }

        fun isLearnable(w: String): Boolean =
            w.length in 2..MAX_LEN && w.all(::isWordChar) && !w.endsWith(Khmer.COENG) &&
                // a word must start with a letter, not a dangling vowel or sign
                (w[0] in 'ក'..'ឳ' || (w[0].isLetter() && w[0] !in '឴'..'៝'))
    }
}
