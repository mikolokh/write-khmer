package org.khmerkb.core.cluster

import org.khmerkb.core.unicode.Khmer

/**
 * Splits text into Khmer orthographic clusters (syllable-level units).
 *
 * Unicode extended grapheme clusters (UAX #29) are NOT usable for Khmer: COENG + consonant is not
 * joined, so `ស្ត្រី` becomes three "characters" on both iOS and Android. This segmenter keeps
 * `base (COENG cons)* marks*` together so backspace, cursor logic and normalisation work per cluster.
 *
 * Anything that is not a Khmer cluster is returned one code point at a time (surrogate-pair aware).
 * A run of marks with no base ("orphan" marks) is returned as one cluster.
 */
object ClusterSegmenter {

    /** End index (exclusive) of the cluster starting at [start]. */
    fun clusterEnd(text: CharSequence, start: Int): Int {
        require(start in text.indices)
        val c = text[start]
        return when {
            Khmer.isBase(c) -> consumeMarks(text, start + 1)
            Khmer.isMark(c) || c == Khmer.COENG -> consumeMarks(text, start).coerceAtLeast(start + 1)
            c.isHighSurrogate() && start + 1 < text.length && text[start + 1].isLowSurrogate() -> start + 2
            else -> start + 1
        }
    }

    private fun consumeMarks(text: CharSequence, from: Int): Int {
        var i = from
        while (i < text.length) {
            val c = text[i]
            i = when {
                c == Khmer.COENG ->
                    if (i + 1 < text.length && Khmer.isConsonant(text[i + 1])) i + 2 else i + 1
                Khmer.isMark(c) -> i + 1
                Khmer.isJoiner(c) && i + 1 < text.length && Khmer.isMark(text[i + 1]) -> i + 2
                else -> return i
            }
        }
        return i
    }

    /** Start indices of every cluster in [text]. */
    fun clusterStarts(text: CharSequence): List<Int> {
        val out = ArrayList<Int>()
        var i = 0
        while (i < text.length) {
            out += i
            i = clusterEnd(text, i)
        }
        return out
    }

    fun clusters(text: CharSequence): List<String> {
        val out = ArrayList<String>()
        var i = 0
        while (i < text.length) {
            val end = clusterEnd(text, i)
            out += text.subSequence(i, end).toString()
            i = end
        }
        return out
    }

    /**
     * Start of the last cluster. Scans only a bounded tail ([window] chars) so the cost does not grow with
     * the size of the document context the host gives us.
     */
    fun lastClusterStart(text: CharSequence, window: Int = 48): Int {
        if (text.isEmpty()) return 0
        var i = (text.length - window).coerceAtLeast(0)
        if (i > 0 && text[i].isLowSurrogate()) i++
        var last = i
        while (i < text.length) {
            last = i
            i = clusterEnd(text, i)
        }
        return last
    }

    /** True if [cluster] is a Khmer cluster (based or orphan marks), i.e. something we own for editing. */
    fun isKhmerCluster(cluster: CharSequence): Boolean {
        if (cluster.isEmpty()) return false
        val c = cluster[0]
        return Khmer.isBase(c) && (Khmer.isKhmer(c) || cluster.length > 1) || Khmer.isMark(c) || c == Khmer.COENG
    }
}
