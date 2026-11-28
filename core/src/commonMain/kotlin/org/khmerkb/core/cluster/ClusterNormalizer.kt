package org.khmerkb.core.cluster

import org.khmerkb.core.unicode.Khmer

/** Where register shifters (៉ ៊) and robat (៌) go relative to subscripts. */
@kotlinx.serialization.Serializable
enum class ShifterPosition {
    /** `Base → ៉/៊/៌ → ្C → vowel → signs` (project default, as specified in the brief). */
    @kotlinx.serialization.SerialName("beforeSubscript") BEFORE_SUBSCRIPT,
    /** `Base → ្C → ៉/៊/៌ → vowel → signs` (common in existing text; available for compatibility). */
    @kotlinx.serialization.SerialName("afterSubscript") AFTER_SUBSCRIPT,
}

data class NormalizerConfig(
    val shifterPosition: ShifterPosition = ShifterPosition.BEFORE_SUBSCRIPT,
    /** េ+ា → ោ, េ+ី → ើ */
    val composeSplitVowels: Boolean = true,
    /** Remove repeated identical marks (e.g. ់់ → ់). */
    val dedupeMarks: Boolean = true,
    /** ឣ → អ, ឤ → អា, ៘ → ។ល។, drop invisible ឴ ឵. Off while typing, on for dictionary building. */
    val replaceDeprecated: Boolean = false,
)

/**
 * Puts Khmer clusters into one canonical code-point order so that text typed in any order is stored the
 * same way (and is therefore searchable). Never drops letters; orphan-mark clusters are left untouched.
 */
class ClusterNormalizer(val config: NormalizerConfig = NormalizerConfig()) {

    fun normalize(text: String): String {
        val src = if (config.replaceDeprecated) replaceDeprecated(text) else text
        val sb = StringBuilder(src.length)
        var i = 0
        while (i < src.length) {
            val end = ClusterSegmenter.clusterEnd(src, i)
            if (Khmer.isBase(src[i]) && end - i > 1) {
                sb.append(render(KhmerCluster.parse(src.subSequence(i, end))))
            } else {
                sb.appendRange(src, i, end)
            }
            i = end
        }
        return sb.toString()
    }

    /** Renders a parsed cluster in canonical order. */
    fun render(cl: KhmerCluster): String {
        val sb = StringBuilder(12)
        cl.base?.let { sb.append(it) }

        val slot1 = cl.slot1.let { if (config.dedupeMarks) it.distinct() else it }
            .sortedBy { if (it.last() == '៌') 1 else 0 } // shifter before robat; stable
        if (config.shifterPosition == ShifterPosition.BEFORE_SUBSCRIPT) slot1.forEach { sb.append(it) }

        // Filled subscripts in typed order; a pending COENG is always last (otherwise it would capture
        // the next subscript consonant and change meaning).
        for (s in cl.subscripts) if (s != null) sb.append(Khmer.COENG).append(s)
        if (cl.hasPendingCoeng) sb.append(Khmer.COENG)

        if (config.shifterPosition == ShifterPosition.AFTER_SUBSCRIPT) slot1.forEach { sb.append(it) }

        composeVowels(cl.vowels).forEach { sb.append(it) }

        val signs = if (config.dedupeMarks) cl.signs.distinct() else cl.signs
        signs.sortedBy { Khmer.signRank(it.last()) }.forEach { sb.append(it) }
        return sb.toString()
    }

    private fun composeVowels(vowels: List<String>): List<String> {
        if (vowels.size < 2 || !config.composeSplitVowels) {
            return if (config.dedupeMarks) vowels.distinct() else vowels
        }
        val out = ArrayList<String>(vowels.size)
        for (v in vowels) {
            val prev = out.lastOrNull()
            val composed = prev?.let { Khmer.composeVowels(it.last(), v.last()) }
            when {
                composed != null -> out[out.lastIndex] = prev!!.dropLast(1) + composed
                config.dedupeMarks && prev == v -> Unit
                else -> out += v
            }
        }
        return out
    }

    private fun replaceDeprecated(text: String): String {
        if (text.none { it in "ឣឤ឴឵៘" }) return text
        val sb = StringBuilder(text.length + 4)
        for (c in text) when (c) {
            'ឣ' -> sb.append('អ')
            'ឤ' -> sb.append("អា")
            '៘' -> sb.append("។ល។")
            '឴', '឵' -> Unit
            else -> sb.append(c)
        }
        return sb.toString()
    }
}
