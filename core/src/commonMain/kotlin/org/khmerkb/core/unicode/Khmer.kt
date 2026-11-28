package org.khmerkb.core.unicode

/** Role a code point plays inside a Khmer orthographic cluster. */
enum class KhmerCategory {
    CONSONANT,          // U+1780–17A2
    INDEPENDENT_VOWEL,  // U+17A3–17B3 (17A3/17A4 deprecated)
    INHERENT_VOWEL,     // U+17B4–17B5 (invisible, discouraged)
    DEPENDENT_VOWEL,    // U+17B6–17C5
    SHIFTER,            // U+17C9 ៉ MUUSIKATOAN, U+17CA ៊ TRIISAP
    ROBAT,              // U+17CC ៌
    COENG,              // U+17D2 ្
    SIGN,               // ំ ះ ៈ ់ ៍ ៎ ៏ ័ ៑ ៓ ៝
    PUNCTUATION,        // ។ ៕ ៖ ៗ ៘ ៙ ៚
    CURRENCY,           // ៛
    OTHER_LETTER,       // ៜ AVAKRAHASANYA
    DIGIT,              // ០–៩
    SYMBOL,             // ៰–៹ and Khmer Symbols U+19E0–19FF (lunar dates)
    NOT_KHMER,
}

object Khmer {
    const val COENG: Char = '្'
    const val DOTTED_CIRCLE: Char = '◌'
    const val ZWSP: Char = '​'
    const val ZWNJ: Char = '‌'
    const val ZWJ: Char = '‍'

    const val VOWEL_E: Char = 'េ'   // េ
    const val VOWEL_AA: Char = 'ា'  // ា
    const val VOWEL_II: Char = 'ី'  // ី
    const val VOWEL_OO: Char = 'ោ'  // ោ
    const val VOWEL_OE: Char = 'ើ'  // ើ

    fun category(c: Char): KhmerCategory = when (c.code) {
        in 0x1780..0x17A2 -> KhmerCategory.CONSONANT
        in 0x17A3..0x17B3 -> KhmerCategory.INDEPENDENT_VOWEL
        0x17B4, 0x17B5 -> KhmerCategory.INHERENT_VOWEL
        in 0x17B6..0x17C5 -> KhmerCategory.DEPENDENT_VOWEL
        0x17C9, 0x17CA -> KhmerCategory.SHIFTER
        0x17CC -> KhmerCategory.ROBAT
        0x17D2 -> KhmerCategory.COENG
        0x17C6, 0x17C7, 0x17C8, 0x17CB, in 0x17CD..0x17D1, 0x17D3, 0x17DD -> KhmerCategory.SIGN
        in 0x17D4..0x17DA -> KhmerCategory.PUNCTUATION
        0x17DB -> KhmerCategory.CURRENCY
        0x17DC -> KhmerCategory.OTHER_LETTER
        in 0x17E0..0x17E9 -> KhmerCategory.DIGIT
        in 0x17F0..0x17F9 -> KhmerCategory.SYMBOL
        in 0x19E0..0x19FF -> KhmerCategory.SYMBOL
        else -> KhmerCategory.NOT_KHMER
    }

    fun isConsonant(c: Char) = category(c) == KhmerCategory.CONSONANT

    /** Characters that can start a cluster and carry marks. ◌ is accepted so users can write about marks. */
    fun isBase(c: Char): Boolean = when (category(c)) {
        KhmerCategory.CONSONANT, KhmerCategory.INDEPENDENT_VOWEL, KhmerCategory.OTHER_LETTER -> true
        else -> c == DOTTED_CIRCLE
    }

    /** Combining marks that belong to a cluster (COENG handled separately). */
    fun isMark(c: Char): Boolean = when (category(c)) {
        KhmerCategory.DEPENDENT_VOWEL, KhmerCategory.INHERENT_VOWEL,
        KhmerCategory.SHIFTER, KhmerCategory.ROBAT, KhmerCategory.SIGN -> true
        else -> false
    }

    fun isVowel(c: Char): Boolean {
        val cat = category(c)
        return cat == KhmerCategory.DEPENDENT_VOWEL || cat == KhmerCategory.INHERENT_VOWEL
    }

    fun isJoiner(c: Char) = c == ZWNJ || c == ZWJ

    fun isKhmer(c: Char) = category(c) != KhmerCategory.NOT_KHMER

    /** Label for a key showing a combining mark: ◌ + mark (e.g. "◌ា"). */
    fun keyLabel(text: String): String =
        if (text.isNotEmpty() && (isMark(text[0]) || text[0] == COENG)) "$DOTTED_CIRCLE$text" else text

    /** Two dependent vowels typed separately that have a single precomposed code point. */
    fun composeVowels(first: Char, second: Char): Char? = when {
        first == VOWEL_E && second == VOWEL_AA || first == VOWEL_AA && second == VOWEL_E -> VOWEL_OO
        first == VOWEL_E && second == VOWEL_II || first == VOWEL_II && second == VOWEL_E -> VOWEL_OE
        else -> null
    }

    /**
     * Ordering of "other signs" inside the final slot. ំ first, then the above/other signs, then the
     * visarga-like ះ ៈ last (e.g. ាំ, ោះ, ុំ, ាំះ). Ties keep typed order.
     */
    fun signRank(c: Char): Int = when (c) {
        'ំ' -> 0
        'ះ', 'ៈ' -> 2
        else -> 1
    }
}
