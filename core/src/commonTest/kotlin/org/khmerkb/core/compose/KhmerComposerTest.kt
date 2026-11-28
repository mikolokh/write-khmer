package org.khmerkb.core.compose

import org.khmerkb.core.Golden
import org.khmerkb.core.cluster.NormalizerConfig
import org.khmerkb.core.cluster.ShifterPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Simulates a host text field that applies the composer's edits. */
private class Field(val composer: KhmerComposer = KhmerComposer()) {
    var text = ""
    var rejects = 0

    fun apply(r: EditResult, nativeBackspace: Boolean = false) {
        when (r) {
            is EditResult.Apply -> {
                check(text.endsWith(r.deleted)) { "'$text' does not end with '${r.deleted}'" }
                text = text.dropLast(r.deleteBefore) + r.insert
            }
            is EditResult.Rejected -> rejects++
            EditResult.Native -> if (nativeBackspace && text.isNotEmpty()) {
                text = text.dropLast(if (text.length >= 2 && text.last().isLowSurrogate()) 2 else 1)
            }
        }
    }

    fun type(vararg keys: String): Field {
        for (k in keys) {
            if (k == " ") apply(composer.onSpace(text)) else apply(composer.onText(text, k))
        }
        return this
    }

    /** Type every code point of [s] as its own key press. */
    fun typeChars(s: String): Field = type(*s.map { it.toString() }.toTypedArray())

    fun backspace(times: Int = 1): Field {
        repeat(times) { apply(composer.onBackspace(text), nativeBackspace = true) }
        return this
    }
}

class KhmerComposerTest {

    @Test
    fun goldenStringsTypedInOrder() {
        for (g in Golden.clusters.keys) assertEquals(g, Field().typeChars(g).text, g)
    }

    @Test
    fun vowelTypedBeforeSubscriptIsReordered() {
        // ស ី ្ ត ្ រ  →  ស្ត្រី
        assertEquals(Golden.STREI, Field().type("ស", "ី", "្", "ត", "្", "រ").text)
        // សួ + ស ី ្ ត
        assertEquals(Golden.SUOSDEI, Field().type("ស", "ួ", "ស", "ី", "្", "ត").text)
        // ព ះ ្ រ ...
        assertEquals(Golden.KINGDOM,
            Field().type("ព", "ះ", "្", "រ").typeChars("រាជាណាច").type("ក", "្", "រ", "ក", "ម", "ុ", "្", "ព").typeChars("ជា").text)
    }

    @Test
    fun signTypedBeforeVowelIsReordered() {
        // ឆ ំ ា ្ ន  → ឆ្នាំ
        assertEquals("ឆ្នាំ", Field().type("ឆ", "ំ", "ា", "្", "ន").text)
    }

    @Test
    fun multiCodePointKey() {
        // NiDA has ាំ on one key
        assertEquals(Golden.YEAR_2022, Field().type("ឆ", "្", "ន", "ាំ", "២", "០", "២", "២").text)
    }

    @Test
    fun shifterOrderFollowsConfig() {
        assertEquals("ប៊្រូ", Field().type("ប", "្", "រ", "៊", "ូ").text)
        val after = KhmerComposer(ComposerConfig(NormalizerConfig(shifterPosition = ShifterPosition.AFTER_SUBSCRIPT)))
        assertEquals("ប្រ៊ូ", Field(after).type("ប", "៊", "្", "រ", "ូ").text)
    }

    @Test
    fun shiftersReplaceEachOther() {
        assertEquals("ប៉", Field().type("ប", "៊", "៉").text)
    }

    @Test
    fun orphanMarksAreRejected() {
        val f = Field().type("ា", "្", "ំ")
        assertEquals("", f.text)
        assertEquals(3, f.rejects)
        val g = Field().type("ក", " ", "ិ")
        assertEquals("ក ", g.text)
        assertEquals(1, g.rejects)
        assertIs<EditResult.Rejected>(KhmerComposer().onText("២", "ា"))
    }

    @Test
    fun dottedCircleCanCarryMarks() {
        assertEquals("◌ា", Field().type("◌", "ា").text)
    }

    @Test
    fun atMostTwoSubscripts() {
        val f = Field().type("ស", "្", "ត", "្", "រ", "្")
        assertEquals("ស្ត្រ", f.text)
        assertEquals(1, f.rejects)
    }

    @Test
    fun duplicateMarksRejected() {
        val f = Field().type("ក", "់", "់")
        assertEquals("ក់", f.text)
        assertEquals(1, f.rejects)
    }

    @Test
    fun secondVowelComposesOrReplaces() {
        assertEquals("កោ", Field().type("ក", "េ", "ា").text)
        assertEquals("កើ", Field().type("ក", "េ", "ី").text)
        assertEquals("កី", Field().type("ក", "ិ", "ី").text)
    }

    @Test
    fun zwnjBeforeVowel() {
        assertEquals("ប៊‌ិ", Field().type("ប", "៊", "‌", "ិ").text)
    }

    @Test
    fun independentVowelTakesSubscript() {
        assertEquals("ឲ្យ", Field().type("ឲ", "្", "យ").text)
    }

    // ------------------------------------------------------------ backspace

    @Test
    fun backspaceDeletesWholeCluster() {
        assertEquals("", Field().typeChars(Golden.STREI).backspace().text)
        assertEquals("សួ", Field().typeChars(Golden.SUOSDEI).backspace().text)
        assertEquals("ក្ស", Field().typeChars(Golden.KSATRA).backspace().text)
        assertEquals("ឆ្នាំ២០២", Field().typeChars(Golden.YEAR_2022).backspace().text)
        val k = Field().typeChars(Golden.KINGDOM)
        val expected = listOf("ព្រះរាជាណាចក្រកម្ពុ", "ព្រះរាជាណាចក្រក", "ព្រះរាជាណាចក្រ", "ព្រះរាជាណាច",
            "ព្រះរាជាណា", "ព្រះរាជា", "ព្រះរា", "ព្រះ", "")
        for (e in expected) assertEquals(e, k.backspace().text)
    }

    @Test
    fun backspaceByCodePoint() {
        val f = Field(KhmerComposer(ComposerConfig(backspaceMode = BackspaceMode.CODE_POINT))).typeChars(Golden.STREI)
        val expected = listOf("ស្ត្រ", "ស្ត្", "ស្ត", "ស្", "ស", "")
        for (e in expected) assertEquals(e, f.backspace().text)
    }

    @Test
    fun backspaceRemovesOnlyDanglingCoeng() {
        assertEquals("ក", Field().type("ក", "្").backspace().text)
        assertEquals("កា", Field().type("ក", "ា", "្").backspace().text)
    }

    @Test
    fun backspaceAfterWordBreakRemovesOnlyTheBreak() {
        val f = Field().typeChars("សួស្តី")
        f.apply(f.composer.onKhmerSpace(f.text))
        assertEquals("សួស្តី​", f.text)
        assertEquals("សួស្តី", f.backspace().text) // only the invisible break
        assertEquals("សួ", f.backspace().text)     // then the text as usual
        // a lone break at the start of the field
        assertEquals(EditResult.Apply("​", ""), KhmerComposer().onBackspace("​"))
    }

    @Test
    fun deleteWord() {
        val c = KhmerComposer()
        fun del(before: String) = (c.onDeleteWord(before) as EditResult.Apply).let { before.dropLast(it.deleteBefore) }
        assertEquals("hello ", del("hello wor"))
        assertEquals("hello ", del("hello world "))
        assertEquals("hello", del("hello?!"))
        assertEquals("សួស្តី​", del("សួស្តី​ខ្ញុំ"))
        assertEquals("", del("សួស្តី​"))           // word + its break
        assertEquals("ok", del("ok😀😀"))
        assertEquals("line one", del("line one\n"))  // only the line break, never the paragraph
        assertEquals("", del("   "))
        assertIs<EditResult.Native>(c.onDeleteWord(""))
    }

    @Test
    fun backspaceSkipsZwspWhenEnabled() {
        val f = Field(KhmerComposer(ComposerConfig(backspaceSkipsZwsp = true))).typeChars("សួស្តី")
        f.apply(f.composer.onZwsp(f.text))
        assertEquals("សួស្តី​", f.text)
        assertEquals("សួ", f.backspace().text)
    }

    @Test
    fun khmerSpaceFirstTapZwspSecondTapSpace() {
        val f = Field().typeChars("សួស្តី")
        f.apply(f.composer.onKhmerSpace(f.text))
        assertEquals("សួស្តី​", f.text)
        f.apply(f.composer.onKhmerSpace(f.text))
        assertEquals("សួស្តី ", f.text)
        f.apply(f.composer.onKhmerSpace(f.text))
        assertEquals("សួស្តី  ", f.text)
        assertEquals(EditResult.Apply("", " "), KhmerComposer().onKhmerSpace(""))
    }

    @Test
    fun backspaceOnLatinAndEmojiIsNative() {
        assertIs<EditResult.Native>(KhmerComposer().onBackspace("abc"))
        assertIs<EditResult.Native>(KhmerComposer().onBackspace("ក😀"))
        assertIs<EditResult.Native>(KhmerComposer().onBackspace(""))
    }

    @Test
    fun backspaceUndoesAutoCorrection() {
        val f = Field().typeChars("សួស្ដី ")
        // suggestion layer replaced "សួស្ដី " (្ដ) with "សួស្តី " (្ត)
        f.text = "សួស្តី "
        f.composer.recordAutoCorrection(original = "សួស្ដី ", replacement = "សួស្តី ")
        assertEquals("សួស្ដី ", f.backspace().text)
        // only once
        assertEquals("សួស្ដី", f.backspace().text)
    }

    @Test
    fun typingClearsAutoCorrectionUndo() {
        val c = KhmerComposer()
        c.recordAutoCorrection("ក", "គ")
        c.onText("គ", "ា")
        assertEquals(EditResult.Apply("គា", ""), c.onBackspace("គា"))
    }

    @Test
    fun editsAreMinimal() {
        // adding a vowel to an existing cluster only inserts the vowel
        assertEquals(EditResult.Apply("", "ា"), KhmerComposer().onText("ក", "ា"))
        // filling a pending coeng under a vowel rewrites only the tail
        assertEquals(EditResult.Apply("ា", "តា"), KhmerComposer().onText("ក្ា", "ត"))
    }

    @Test
    fun longContextIsHandled() {
        val before = "ក".repeat(500)
        assertEquals(EditResult.Apply("", "ា"), KhmerComposer().onText(before, "ា"))
    }
}
