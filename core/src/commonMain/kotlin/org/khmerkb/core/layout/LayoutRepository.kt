package org.khmerkb.core.layout

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.khmerkb.core.unicode.Khmer

class LayoutFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

object LayoutCodec {
    val json = Json {
        ignoreUnknownKeys = true // allows "$schema" and future fields
        prettyPrint = true
        encodeDefaults = false
        explicitNulls = false
    }

    fun parse(text: String): KeyboardLayout = try {
        json.decodeFromString(KeyboardLayout.serializer(), text)
    } catch (e: SerializationException) {
        throw LayoutFormatException("Invalid layout JSON: ${e.message}", e)
    } catch (e: IllegalArgumentException) {
        throw LayoutFormatException("Invalid layout JSON: ${e.message}", e)
    }

    fun toJson(layout: KeyboardLayout): String = json.encodeToString(KeyboardLayout.serializer(), layout)
}

/**
 * Holds the available layouts, resolves `import`s and produces the page to draw for the current
 * row mode and digit preference.
 */
class LayoutRepository(layouts: List<KeyboardLayout>) {
    private val raw: Map<String, KeyboardLayout> = layouts.associateBy { it.id }
    private val resolved = HashMap<String, KeyboardLayout>()

    val ids: Set<String> get() = raw.keys

    /** The layout with imported pages appended (own pages win on id clashes). */
    fun layout(id: String): KeyboardLayout = resolved.getOrPut(id) { resolve(id, ArrayList()) }

    private fun resolve(id: String, stack: MutableList<String>): KeyboardLayout {
        val l = raw[id] ?: throw LayoutFormatException("Unknown layout '$id'")
        if (id in stack) throw LayoutFormatException("Import cycle: ${(stack + id).joinToString(" → ")}")
        stack += id
        val pages = l.pages.toMutableList()
        for (imp in l.imports) {
            for (p in resolve(imp, stack).pages) if (pages.none { it.id == p.id }) pages += p
        }
        stack.removeAt(stack.lastIndex)
        return l.copy(imports = emptyList(), pages = pages)
    }

    /**
     * The page as it should be drawn: rows filtered for [mode], number keys swapped when the effective
     * digit style differs from how the JSON is written (JSON always has Khmer digits as main).
     */
    fun page(layoutId: String, pageId: String = MAIN, mode: RowMode, digits: DigitStyle? = null): KeyboardPage {
        val l = layout(layoutId)
        val p = (if (pageId == MAIN) l.pages.firstOrNull() else l.page(pageId))
            ?: throw LayoutFormatException("Layout '$layoutId' has no page '$pageId'")
        val effective = digits ?: l.digits
        val rows = p.rows.filter { it.only == null || it.only == mode }
            .map { row -> if (effective == DigitStyle.ARABIC) row.copy(keys = row.keys.map(::swapDigits)) else row }
        return p.copy(rows = rows)
    }

    private fun swapDigits(k: KeySpec): KeySpec {
        val sub = k.sub ?: return k
        val isKhmerDigit = k.main.length == 1 && k.main[0] in '០'..'៩'
        val isAsciiDigit = sub.length == 1 && sub[0] in '0'..'9'
        return if (isKhmerDigit && isAsciiDigit) k.copy(main = sub, sub = k.main, label = null, subLabel = null) else k
    }

    companion object {
        /** Page id alias for the layout's first page. */
        const val MAIN = "main"

        fun fromJson(texts: Collection<String>) = LayoutRepository(texts.map(LayoutCodec::parse))
    }
}

/** Labels drawn on keys. */
object KeyLabels {
    /**
     * Main label. Combining marks get a dotted circle (◌ា). While a COENG is pending, consonant keys
     * preview their subscript form (◌្ក) so the user sees what will be typed.
     */
    fun main(key: KeySpec, coengPending: Boolean = false, shifted: Boolean = false, behavior: ShiftBehavior = ShiftBehavior.SWAP_SUB): String {
        key.label?.let { return it }
        val text = output(key, shifted, behavior)
        if (coengPending && key.type == KeyType.CHAR && text.length == 1 && Khmer.isConsonant(text[0])) {
            return "${Khmer.DOTTED_CIRCLE}${Khmer.COENG}$text"
        }
        return Khmer.keyLabel(text)
    }

    fun sub(key: KeySpec, shifted: Boolean = false, behavior: ShiftBehavior = ShiftBehavior.SWAP_SUB): String? {
        key.subLabel?.let { return it }
        if (shifted && behavior == ShiftBehavior.SWAP_SUB && key.sub != null) return Khmer.keyLabel(key.main)
        return key.sub?.let(Khmer::keyLabel)
    }

    fun variant(v: Variant): String = v.label ?: Khmer.keyLabel(v.text)

    /** Text a tap produces, taking shift into account. */
    fun output(key: KeySpec, shifted: Boolean, behavior: ShiftBehavior): String = when {
        !shifted -> key.main
        behavior == ShiftBehavior.SWAP_SUB -> key.sub ?: key.main
        else -> key.main.uppercase()
    }

    /** Text a swipe-down produces. */
    fun swipeOutput(key: KeySpec, shifted: Boolean, behavior: ShiftBehavior): String? = when {
        shifted && behavior == ShiftBehavior.SWAP_SUB && key.sub != null -> key.main
        else -> key.sub
    }
}
