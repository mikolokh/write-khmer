package org.khmerkb.core.cluster

import org.khmerkb.core.unicode.Khmer
import org.khmerkb.core.unicode.KhmerCategory

/**
 * A parsed Khmer cluster split into its canonical slots:
 *
 * ```
 * base | slot1: shifters ៉ ៊ + robat ៌ | subscripts: COENG+cons (null = pending COENG) | vowels | signs
 * ```
 * Entries in [slot1], [vowels] and [signs] are strings so that a ZWNJ/ZWJ typed in front of a mark stays
 * glued to that mark when the cluster is reordered.
 */
class KhmerCluster(var base: Char?) {
    val slot1: MutableList<String> = ArrayList(2)
    val subscripts: MutableList<Char?> = ArrayList(2)
    val vowels: MutableList<String> = ArrayList(1)
    val signs: MutableList<String> = ArrayList(2)

    val hasPendingCoeng: Boolean get() = subscripts.any { it == null }
    val filledSubscripts: Int get() = subscripts.count { it != null }

    /** Fill the pending COENG with [consonant]. Returns false if none was pending. */
    fun fillPending(consonant: Char): Boolean {
        val idx = subscripts.indexOf(null)
        if (idx < 0) return false
        subscripts[idx] = consonant
        return true
    }

    companion object {
        fun parse(cluster: CharSequence): KhmerCluster {
            var i = 0
            val out = if (cluster.isNotEmpty() && Khmer.isBase(cluster[0])) {
                i = 1; KhmerCluster(cluster[0])
            } else KhmerCluster(null)

            var joiner: Char? = null
            while (i < cluster.length) {
                val c = cluster[i]
                if (c == Khmer.COENG) {
                    if (i + 1 < cluster.length && Khmer.isConsonant(cluster[i + 1])) {
                        out.subscripts += cluster[i + 1]; i += 2
                    } else {
                        out.subscripts += null; i += 1
                    }
                    continue
                }
                if (Khmer.isJoiner(c)) { joiner = c; i++; continue }
                val entry = if (joiner != null) "$joiner$c" else c.toString()
                joiner = null
                when (Khmer.category(c)) {
                    KhmerCategory.SHIFTER, KhmerCategory.ROBAT -> out.slot1 += entry
                    KhmerCategory.DEPENDENT_VOWEL, KhmerCategory.INHERENT_VOWEL -> out.vowels += entry
                    else -> out.signs += entry // SIGN, or anything unexpected: never drop data
                }
                i++
            }
            if (joiner != null) out.signs += joiner.toString()
            return out
        }
    }
}
