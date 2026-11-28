package org.khmerkb.core.unicode

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class KhmerTest {
    private val unassigned = setOf(0x17DE, 0x17DF) + (0x17EA..0x17EF) + (0x17FA..0x17FF)

    @Test
    fun everyAssignedCodePointIsCategorised() {
        for (cp in (0x1780..0x17FF) + (0x19E0..0x19FF)) {
            val cat = Khmer.category(cp.toChar())
            if (cp in unassigned) assertEquals(KhmerCategory.NOT_KHMER, cat, "U+${cp.toString(16)}")
            else assertNotEquals(KhmerCategory.NOT_KHMER, cat, "U+${cp.toString(16)}")
        }
    }

    @Test
    fun categoriesOfKeyCharacters() {
        assertEquals(KhmerCategory.CONSONANT, Khmer.category('ក'))
        assertEquals(KhmerCategory.CONSONANT, Khmer.category('អ'))
        assertEquals(KhmerCategory.INDEPENDENT_VOWEL, Khmer.category('ឥ'))
        assertEquals(KhmerCategory.DEPENDENT_VOWEL, Khmer.category('ា'))
        assertEquals(KhmerCategory.SHIFTER, Khmer.category('៉'))
        assertEquals(KhmerCategory.SHIFTER, Khmer.category('៊'))
        assertEquals(KhmerCategory.ROBAT, Khmer.category('៌'))
        for (s in "ំះៈ់៍៎៏័៑៝") assertEquals(KhmerCategory.SIGN, Khmer.category(s), s.toString())
        for (p in "។៕៖ៗ៘៙៚") assertEquals(KhmerCategory.PUNCTUATION, Khmer.category(p), p.toString())
        assertEquals(KhmerCategory.CURRENCY, Khmer.category('៛'))
        for (d in "០១២៣៤៥៦៧៨៩") assertEquals(KhmerCategory.DIGIT, Khmer.category(d))
    }

    @Test
    fun keyLabelsUseDottedCircleForMarks() {
        assertEquals("◌ា", Khmer.keyLabel("ា"))
        assertEquals("◌្", Khmer.keyLabel("្"))
        assertEquals("ក", Khmer.keyLabel("ក"))
    }
}
