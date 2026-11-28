package org.khmerkb.core.layout

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.khmerkb.core.builtin.BuiltIn
import org.khmerkb.core.unicode.Khmer
import org.khmerkb.core.unicode.KhmerCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LayoutTest {
    private val repo = BuiltIn.layouts

    @Test
    fun builtInFilesUseOnlyKnownFields() {
        // Strict decoding catches typos ("subb") that the lenient runtime parser would silently ignore.
        val strict = Json { ignoreUnknownKeys = false }
        val files = listOf("layouts/km-nida.json", "layouts/en-qwerty.json", "layouts/symbols.json")
        for (f in files) {
            val obj = Json.parseToJsonElement(BuiltIn.rawFile(f)!!).jsonObject
            val withoutSchema = JsonObject(obj.filterKeys { it != "\$schema" })
            strict.decodeFromJsonElement(KeyboardLayout.serializer(), withoutSchema)
        }
    }

    @Test
    fun builtInLayoutsAreValid() {
        assertEquals(setOf("km-nida", "en-qwerty", "symbols"), repo.ids)
        for (id in repo.ids) assertEquals(emptyList(), LayoutValidator.validate(repo.layout(id)), id)
    }

    @Test
    fun khmerLayoutReachesEveryAssignedKhmerCharacter() {
        val reachable = LayoutValidator.reachableText(repo.layout(BuiltIn.KHMER_LAYOUT)).joinToString("").toSet()
        // Not offered on purpose: the lunar-date / divination symbols (U+17F0–17F9, U+19E0–19FF) are not used
        // in modern Khmer text.
        val notOffered = (0x17F0..0x17F9).toSet()
        val missing = (0x1780..0x17FF)
            .filter { it !in notOffered }
            .map { it.toChar() }
            .filter { Khmer.category(it) != KhmerCategory.NOT_KHMER && it !in reachable }
        assertEquals(emptyList(), missing.map { "U+" + it.code.toString(16).uppercase() })
        assertTrue('«' in reachable && '»' in reachable)
    }

    @Test
    fun rowModes() {
        assertEquals(4, repo.page("km-nida", mode = RowMode.FOUR_ROW).rows.size)
        assertEquals(5, repo.page("km-nida", mode = RowMode.FIVE_ROW).rows.size)
        assertEquals("១", repo.page("km-nida", mode = RowMode.FIVE_ROW).rows[0].keys[0].main)
        assertEquals(4, repo.page("en-qwerty", mode = RowMode.FOUR_ROW).rows.size)
        // pages without a number row look the same in both modes
        assertEquals(repo.page("km-nida", "symbols", RowMode.FOUR_ROW), repo.page("km-nida", "symbols", RowMode.FIVE_ROW))
    }

    @Test
    fun englishLetterSubsDoNotRepeatOtherKeys() {
        for (mode in RowMode.entries) {
            val keys = repo.page("en-qwerty", mode = mode).rows.flatMap { it.keys }.filter { it.type == KeyType.CHAR }
            val letters = keys.filter { it.main.length == 1 && it.main[0] in 'a'..'z' }
            assertEquals(26, letters.size, "$mode")
            // everything else visible on the page: main labels, and the subs of non-letter keys
            val elsewhere = keys.map { it.main } + keys.filter { it !in letters }.mapNotNull { it.sub }
            val subs = letters.map { it.sub!! }
            assertEquals(subs.size, subs.toSet().size, "$mode: duplicate letter subs $subs")
            assertEquals(emptyList(), subs.filter { it in elsewhere }, "$mode: letter subs repeating other keys")
        }
        // without a number row, q–p still give the digits
        assertEquals("1", repo.page("en-qwerty", mode = RowMode.FOUR_ROW).rows[0].keys[0].sub)
    }

    @Test
    fun commonPairsShareAKey() {
        val keys = repo.page("km-nida", mode = RowMode.FOUR_ROW).rows.flatMap { it.keys }
        fun subOf(main: String) = keys.first { it.main == main }.sub
        assertEquals("គ", subOf("ក"))
        assertEquals("ទ", subOf("ត"))
        assertEquals("ព", subOf("ប"))
        assertEquals("ភ", subOf("ផ"))
        assertTrue(keys.any { it.main == "្" }, "dedicated coeng key")
        // Khmer has no Shift key: swipe down gives the small letter. English keeps Shift for capitals.
        assertTrue(keys.none { it.type == KeyType.SHIFT }, "no shift on Khmer")
        assertTrue(repo.page("en-qwerty", mode = RowMode.FOUR_ROW).rows.flatMap { it.keys }.any { it.type == KeyType.SHIFT })
        // the spacebar inserts the zero-width word break, so its old key became "?"
        assertTrue(keys.none { it.type == KeyType.ZWSP }, "no separate zwsp key")
        assertEquals("!", subOf("?"))
        // ។ ៕ are less common: not on the main page, but on the special-letters and symbols pages
        assertTrue(keys.none { it.main == "។" })
        for (page in listOf("special", "symbols")) {
            val q = repo.page("km-nida", page, RowMode.FOUR_ROW).rows.flatMap { it.keys }.single { it.main == "។" }
            assertEquals("៕", q.sub, page)
        }
        // "?" sits just left of the spacebar on the special-letters page too
        val specialBottom = repo.page("km-nida", "special", RowMode.FOUR_ROW).rows.last().keys
        val q = specialBottom.indexOfFirst { it.main == "?" }
        assertEquals(KeyType.SPACE, specialBottom[q + 1].type)
        assertEquals("!", specialBottom[q].sub)
        // … and on the English keyboard
        val enBottom = repo.page("en-qwerty", mode = RowMode.FOUR_ROW).rows.last().keys
        val qe = enBottom.indexOfFirst { it.main == "?" }
        assertEquals(KeyType.SPACE, enBottom[qe + 1].type)
        assertEquals("!", enBottom[qe].sub)
        // … and on the symbols page (shared by both keyboards), once only
        for (layout in listOf("km-nida", "en-qwerty")) {
            val sym = repo.page(layout, "symbols", RowMode.FOUR_ROW)
            val bottom = sym.rows.last().keys
            val qs = bottom.indexOfFirst { it.main == "?" }
            assertEquals(KeyType.SPACE, bottom[qs + 1].type, layout)
            assertEquals(1, sym.rows.flatMap { it.keys }.count { it.main == "?" }, layout)
            // spacebar centred: as much key width on its left as on its right
            val s = bottom.indexOfFirst { it.type == KeyType.SPACE }
            assertEquals(bottom.take(s).sumOf { it.width.toDouble() }, bottom.drop(s + 1).sumOf { it.width.toDouble() }, 0.001, layout)
        }
        // the spacebar is the widest key on every letters page, and at least 3 keys wide
        for ((layout, page) in listOf("km-nida" to "letters", "km-nida" to "special", "en-qwerty" to "letters", "km-nida" to "symbols")) {
            val row = repo.page(layout, page, RowMode.FOUR_ROW).rows.last().keys
            val space = row.single { it.type == KeyType.SPACE }
            assertTrue(space.width >= 3f && row.all { it === space || it.width < space.width }, "$layout/$page")
            // and centred: as much key width on its left as on its right
            val s = row.indexOf(space)
            assertEquals(row.take(s).sumOf { it.width.toDouble() }, row.drop(s + 1).sumOf { it.width.toDouble() }, 0.001, "$layout/$page centred")
        }
    }

    @Test
    fun importedSymbolPages() {
        val km = repo.layout("km-nida")
        assertEquals(
            listOf("letters", "special", "symbols", "symbols2") + EMOJI_PAGES,
            km.pages.map { it.id },
        )
    }

    @Test
    fun emojiCategories() {
        val km = repo.layout("km-nida")
        val all = mutableListOf<String>()
        for (id in EMOJI_PAGES) {
            val page = km.pages.single { it.id == id }
            val bar = page.rows.last().keys
            // every emoji page has the same category bar: letters, all 7 categories, return
            assertEquals(listOf("main") + EMOJI_PAGES, bar.filter { it.type == KeyType.PAGE }.map { it.target }, id)
            assertTrue(bar.any { it.type == KeyType.ENTER }, id)
            assertTrue(page.rows.flatMap { it.keys }.any { it.type == KeyType.BACKSPACE }, id)
            all += page.rows.dropLast(1).flatMap { it.keys }.filter { it.type == KeyType.CHAR }.map { it.main }
        }
        assertTrue(all.size >= 150, "only ${all.size} emoji")
        assertEquals(all.size, all.toSet().size, "an emoji appears twice")
        assertTrue("🇰🇭" in all && "❤️" in all && "🍚" in all)
        assertEquals("letters", repo.page("en-qwerty", LayoutRepository.MAIN, RowMode.FOUR_ROW).id)
    }

    private companion object {
        val EMOJI_PAGES = listOf("emoji", "emojiFeelings", "emojiPeople", "emojiLove", "emojiFood", "emojiNature", "emojiThings")
    }

    @Test
    fun digitStyle() {
        val kmFirst = repo.page("km-nida", "symbols", RowMode.FOUR_ROW).rows[0].keys[0]
        assertEquals("១", kmFirst.main); assertEquals("1", kmFirst.sub)
        val enFirst = repo.page("en-qwerty", "symbols", RowMode.FOUR_ROW).rows[0].keys[0]
        assertEquals("1", enFirst.main); assertEquals("១", enFirst.sub)
        val forced = repo.page("km-nida", "symbols", RowMode.FOUR_ROW, DigitStyle.ARABIC).rows[0].keys[0]
        assertEquals("1", forced.main)
    }

    @Test
    fun labels() {
        val aa = KeySpec(main = "ា", sub = "ាំ")
        assertEquals("◌ា", KeyLabels.main(aa))
        assertEquals("◌ាំ", KeyLabels.sub(aa))
        val ka = KeySpec(main = "ក", sub = "គ")
        assertEquals("ក", KeyLabels.main(ka))
        assertEquals("◌្ក", KeyLabels.main(ka, coengPending = true))
        // shift swaps main and sub on Khmer
        assertEquals("គ", KeyLabels.main(ka, shifted = true))
        assertEquals("ក", KeyLabels.sub(ka, shifted = true))
        assertEquals("គ", KeyLabels.output(ka, shifted = true, behavior = ShiftBehavior.SWAP_SUB))
        assertEquals("ក", KeyLabels.swipeOutput(ka, shifted = true, behavior = ShiftBehavior.SWAP_SUB))
        // uppercase on Latin
        val q = KeySpec(main = "q", sub = "1")
        assertEquals("Q", KeyLabels.output(q, shifted = true, behavior = ShiftBehavior.UPPERCASE))
        assertEquals("1", KeyLabels.swipeOutput(q, shifted = true, behavior = ShiftBehavior.UPPERCASE))
        assertEquals("AQ", KeyLabels.variant(Variant("឴", "AQ")))
        assertNull(KeyLabels.sub(KeySpec(main = "x")))
    }

    @Test
    fun jsonRoundTrip() {
        val l = repo.layout("km-nida")
        assertEquals(l, LayoutCodec.parse(LayoutCodec.toJson(l)))
        // plain-string variants stay plain strings
        assertTrue(LayoutCodec.toJson(l).contains("\"ឝ\""))
    }

    @Test
    fun badJsonGivesReadableError() {
        assertFailsWith<LayoutFormatException> { LayoutCodec.parse("{\"id\": 3}") }
        assertFailsWith<LayoutFormatException> { LayoutCodec.parse("not json") }
    }

    @Test
    fun validatorFindsProblems() {
        val bad = KeyboardLayout(
            id = "bad", language = "km",
            pages = listOf(KeyboardPage("p", listOf(KeyRow(listOf(
                KeySpec(main = ""),
                KeySpec(type = KeyType.PAGE, target = "nowhere"),
                KeySpec(main = "ក", width = 0f),
            ))))),
        )
        val errors = LayoutValidator.validate(bad)
        assertEquals(3, errors.size, errors.toString())
    }

    @Test
    fun importCycleDetected() {
        val a = KeyboardLayout(id = "a", language = "km", imports = listOf("b"))
        val b = KeyboardLayout(id = "b", language = "km", imports = listOf("a"))
        assertFailsWith<LayoutFormatException> { LayoutRepository(listOf(a, b)).layout("a") }
    }
}
