package org.khmerkb.core.compose

import org.khmerkb.core.cluster.ClusterNormalizer
import org.khmerkb.core.cluster.ClusterSegmenter
import org.khmerkb.core.cluster.KhmerCluster
import org.khmerkb.core.cluster.NormalizerConfig
import org.khmerkb.core.suggest.WordHistory
import org.khmerkb.core.unicode.Khmer
import org.khmerkb.core.unicode.KhmerCategory

@kotlinx.serialization.Serializable
enum class BackspaceMode {
    @kotlinx.serialization.SerialName("cluster") CLUSTER,
    @kotlinx.serialization.SerialName("codePoint") CODE_POINT,
}

data class ComposerConfig(
    val normalizer: NormalizerConfig = NormalizerConfig(),
    val backspaceMode: BackspaceMode = BackspaceMode.CLUSTER,
    val maxSubscripts: Int = 2,
    /** If true, marks with no base are inserted as-is instead of being rejected. */
    val allowOrphanMarks: Boolean = false,
    /**
     * false (default): backspace right after a word break (ZWSP) removes only the break.
     * true: it also deletes what is before the break, so the key never seems to "do nothing".
     */
    val backspaceSkipsZwsp: Boolean = false,
)

enum class RejectReason { NO_BASE, DUPLICATE_MARK, TOO_MANY_SUBSCRIPTS }

/**
 * What the platform should do to the host text field. Lengths are UTF-16 code units, matching Android's
 * `InputConnection.deleteSurroundingText`. On iOS `deleteBackward()` works on grapheme clusters, so the
 * iOS layer deletes until `documentContextBeforeInput` no longer ends with [deleted] (see ios/Shared).
 */
sealed interface EditResult {
    data class Apply(val deleted: String, val insert: String) : EditResult {
        val deleteBefore: Int get() = deleted.length
    }

    /** The key would create an invalid sequence; nothing changes (platform may play an error haptic). */
    data class Rejected(val reason: RejectReason) : EditResult

    /** Not Khmer: let the platform perform its default action (e.g. delete an emoji grapheme). */
    data object Native : EditResult
}

/**
 * Stateless (per keystroke) Khmer composition. The host text before the cursor is the source of truth;
 * every call returns a minimal edit that keeps the current cluster in canonical order.
 *
 * The only state kept is the last auto-correction so that the next backspace can undo it.
 */
class KhmerComposer(val config: ComposerConfig = ComposerConfig()) {
    private val normalizer = ClusterNormalizer(config.normalizer)
    private var lastAutoCorrection: AutoCorrection? = null

    private data class AutoCorrection(val original: String, val replacement: String)

    /** Call when the host field changes or the cursor jumps. */
    fun reset() { lastAutoCorrection = null }

    /** Record that the suggestion layer replaced [original] with [replacement] just before the cursor. */
    fun recordAutoCorrection(original: String, replacement: String) {
        lastAutoCorrection = AutoCorrection(original, replacement)
    }

    // ---------------------------------------------------------------- typing

    /** Type [text] (one key's output, may be several code points such as "ាំ"). */
    fun onText(before: String, text: String): EditResult {
        lastAutoCorrection = null
        val cut = tailStart(before)
        val head = before.substring(0, cut)
        val origTail = before.substring(cut)
        var work = origTail
        var applied = false
        var reject: RejectReason? = null

        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c.isHighSurrogate() && i + 1 < text.length) {
                work += text.substring(i, i + 2); applied = true; i += 2; continue
            }
            val r = step(work, c)
            if (r is Step.Ok) { work = r.text; applied = true } else reject = (r as Step.Reject).reason
            i++
        }
        if (!applied) return EditResult.Rejected(reject ?: RejectReason.NO_BASE)
        return diff(origTail, work).also { check(head.length + it.deleteBefore <= before.length) }
    }

    fun onSpace(before: String): EditResult = onRaw(" ")

    /**
     * Khmer spacebar. First tap after a word marks the word end with an invisible ZWSP; a second tap
     * turns that ZWSP into a normal visible space. After a space / at the start it inserts a normal space.
     */
    fun onKhmerSpace(before: String): EditResult {
        lastAutoCorrection = null
        return when {
            before.endsWith(Khmer.ZWSP) -> EditResult.Apply(Khmer.ZWSP.toString(), " ")
            before.isEmpty() || before.last().isWhitespace() -> EditResult.Apply("", " ")
            else -> EditResult.Apply("", Khmer.ZWSP.toString())
        }
    }

    /** Zero-width space for line breaking between Khmer words. Never inserts two in a row. */
    fun onZwsp(before: String): EditResult {
        lastAutoCorrection = null
        return if (before.endsWith(Khmer.ZWSP)) EditResult.Rejected(RejectReason.DUPLICATE_MARK)
        else EditResult.Apply("", Khmer.ZWSP.toString())
    }

    private fun onRaw(s: String): EditResult {
        lastAutoCorrection = null
        return EditResult.Apply("", s)
    }

    private sealed interface Step {
        data class Ok(val text: String) : Step
        data class Reject(val reason: RejectReason) : Step
    }

    private fun step(work: String, c: Char): Step {
        val cat = Khmer.category(c)
        return when {
            cat == KhmerCategory.CONSONANT -> {
                val (start, cl) = lastBasedCluster(work) ?: return Step.Ok(work + c)
                if (cl.fillPending(c)) Step.Ok(work.substring(0, start) + normalizer.render(cl))
                else Step.Ok(work + c)
            }
            c == Khmer.COENG -> {
                val (start, cl) = lastBasedCluster(work) ?: return orphan(work, c)
                when {
                    cl.hasPendingCoeng -> Step.Reject(RejectReason.DUPLICATE_MARK)
                    cl.filledSubscripts >= config.maxSubscripts -> Step.Reject(RejectReason.TOO_MANY_SUBSCRIPTS)
                    else -> {
                        cl.subscripts += null
                        Step.Ok(work.substring(0, start) + normalizer.render(cl))
                    }
                }
            }
            Khmer.isMark(c) -> addMark(work, c, cat)
            else -> Step.Ok(work + c)
        }
    }

    private fun addMark(work: String, c: Char, cat: KhmerCategory): Step {
        // ZWNJ/ZWJ typed right before a vowel/sign belongs to that mark.
        var joiner = ""
        var w = work
        if (w.isNotEmpty() && Khmer.isJoiner(w.last())) {
            joiner = w.last().toString(); w = w.dropLast(1)
        }
        val (start, cl) = lastBasedCluster(w) ?: return orphan(work, c)
        val entry = joiner + c
        when (cat) {
            KhmerCategory.SHIFTER -> {
                if (cl.slot1.any { it.last() == c }) return Step.Reject(RejectReason.DUPLICATE_MARK)
                cl.slot1.removeAll { Khmer.category(it.last()) == KhmerCategory.SHIFTER } // ៉ and ៊ exclude each other
                cl.slot1 += entry
            }
            KhmerCategory.ROBAT -> {
                if (cl.slot1.any { it.last() == c }) return Step.Reject(RejectReason.DUPLICATE_MARK)
                cl.slot1 += entry
            }
            KhmerCategory.DEPENDENT_VOWEL, KhmerCategory.INHERENT_VOWEL -> {
                val prev = cl.vowels.lastOrNull()
                if (prev == null) {
                    cl.vowels += entry
                } else {
                    if (prev.last() == c) return Step.Reject(RejectReason.DUPLICATE_MARK)
                    // A cluster has one vowel: compose split vowels (េ+ា→ោ) or replace the old one.
                    val composed = Khmer.composeVowels(prev.last(), c)
                    cl.vowels[cl.vowels.lastIndex] =
                        if (composed != null) prev.dropLast(1) + composed else entry
                }
            }
            else -> { // SIGN
                if (cl.signs.any { it.last() == c }) return Step.Reject(RejectReason.DUPLICATE_MARK)
                cl.signs += entry
            }
        }
        return Step.Ok(w.substring(0, start) + normalizer.render(cl))
    }

    private fun orphan(work: String, c: Char): Step =
        if (config.allowOrphanMarks) Step.Ok(work + c) else Step.Reject(RejectReason.NO_BASE)

    /** Last cluster of [text] if it is a Khmer cluster with a base; null otherwise. */
    private fun lastBasedCluster(text: String): Pair<Int, KhmerCluster>? {
        if (text.isEmpty()) return null
        val start = ClusterSegmenter.lastClusterStart(text)
        if (!Khmer.isBase(text[start])) return null
        return start to KhmerCluster.parse(text.substring(start))
    }

    // ---------------------------------------------------------------- deleting

    /**
     * Deletes the word before the cursor (long-press backspace), like Ctrl+Backspace:
     * spaces / word breaks right before the cursor go together with the word before them; with no word there,
     * the run of punctuation / symbols / emoji is deleted instead. Khmer words are only told apart by word
     * breaks (ZWSP), spaces and punctuation.
     */
    fun onDeleteWord(before: String): EditResult {
        lastAutoCorrection = null
        if (before.isEmpty()) return EditResult.Native
        val gap = before.takeLastWhile { it.isWhitespace() || it == Khmer.ZWSP }
        val rest = before.dropLast(gap.length)
        var chunk = rest.takeLastWhile(WordHistory::isWordChar)
        if (chunk.isEmpty()) chunk = rest.takeLastWhile { !WordHistory.isWordChar(it) && !it.isWhitespace() && it != Khmer.ZWSP }
        // a lone line break: delete just that, never a whole paragraph
        if (chunk.isEmpty() && gap.isEmpty()) return EditResult.Native
        if (gap.contains('\n')) return EditResult.Apply(gap.substring(gap.lastIndexOf('\n')), "")
        return EditResult.Apply(chunk + gap, "")
    }

    fun onBackspace(before: String): EditResult {
        lastAutoCorrection?.let { ac ->
            lastAutoCorrection = null
            if (before.endsWith(ac.replacement)) return EditResult.Apply(ac.replacement, ac.original)
        }
        if (before.isEmpty()) return EditResult.Native
        // Default: a word break (ZWSP) right before the cursor is removed on its own.
        if (!config.backspaceSkipsZwsp && before.last() == Khmer.ZWSP) return EditResult.Apply(Khmer.ZWSP.toString(), "")

        var zwsp = 0
        if (config.backspaceSkipsZwsp) while (zwsp < before.length && before[before.length - 1 - zwsp] == Khmer.ZWSP) zwsp++
        val rest = before.substring(0, before.length - zwsp)
        val zw = before.substring(rest.length)
        if (rest.isEmpty()) return if (zwsp > 0) EditResult.Apply(zw, "") else EditResult.Native

        val start = ClusterSegmenter.lastClusterStart(rest)
        val cluster = rest.substring(start)
        if (!ClusterSegmenter.isKhmerCluster(cluster)) {
            if (zwsp == 0) return EditResult.Native
            val cpStart = if (rest.length >= 2 && rest.last().isLowSurrogate()) rest.length - 2 else rest.length - 1
            return EditResult.Apply(rest.substring(cpStart) + zw, "")
        }

        // A dangling COENG (user pressed ្ and changed their mind) is removed on its own.
        if (cluster.length > 1 && Khmer.isBase(cluster[0])) {
            val cl = KhmerCluster.parse(cluster)
            if (cl.hasPendingCoeng) {
                cl.subscripts.remove(null)
                val rendered = normalizer.render(cl)
                return withZwsp(diff(cluster, rendered), zw)
            }
        }

        return when (config.backspaceMode) {
            BackspaceMode.CLUSTER -> EditResult.Apply(cluster + zw, "")
            BackspaceMode.CODE_POINT -> EditResult.Apply(cluster.last().toString() + zw, "")
        }
    }

    private fun withZwsp(e: EditResult.Apply, zw: String): EditResult.Apply =
        if (zw.isEmpty()) e else EditResult.Apply(e.deleted + zw, e.insert)

    // ---------------------------------------------------------------- helpers

    /** Only the last ~64 chars matter; never split a surrogate pair. */
    private fun tailStart(before: String): Int {
        var cut = (before.length - 64).coerceAtLeast(0)
        if (cut > 0 && before[cut].isLowSurrogate()) cut++
        return cut
    }

    private fun diff(old: String, new: String): EditResult.Apply {
        var p = 0
        val max = minOf(old.length, new.length)
        while (p < max && old[p] == new[p]) p++
        if (p > 0 && old[p - 1].isHighSurrogate()) p--
        return EditResult.Apply(old.substring(p), new.substring(p))
    }
}
