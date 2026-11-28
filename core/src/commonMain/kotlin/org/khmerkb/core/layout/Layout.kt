package org.khmerkb.core.layout

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.buildJsonObject
import org.khmerkb.core.LocalizedText

/**
 * A keyboard layout, loaded from JSON (see `schemas/layout.schema.json`).
 *
 * Every key has a main output (tap), an optional sub output (swipe down) and optional long-press variants.
 */
@Serializable
data class KeyboardLayout(
    val id: String,
    val version: Int = 1,
    val name: LocalizedText = LocalizedText(),
    /** "km" or "en" */
    val language: String,
    val shiftBehavior: ShiftBehavior = ShiftBehavior.SWAP_SUB,
    /** Digits shown as the main character on number keys unless the user overrides it. */
    val digits: DigitStyle = DigitStyle.KHMER,
    /** Ids of other layouts whose pages are merged into this one (e.g. the shared symbol pages). */
    @SerialName("import") val imports: List<String> = emptyList(),
    val pages: List<KeyboardPage> = emptyList(),
) {
    fun page(id: String): KeyboardPage? = pages.firstOrNull { it.id == id }
}

@Serializable
enum class ShiftBehavior {
    /** Shift shows the sub characters as the main ones (Khmer). */
    @SerialName("swapSub") SWAP_SUB,
    /** Shift upper-cases the main character (Latin). */
    @SerialName("uppercase") UPPERCASE,
}

@Serializable
enum class DigitStyle { @SerialName("khmer") KHMER, @SerialName("arabic") ARABIC }

@Serializable
enum class RowMode { @SerialName("4row") FOUR_ROW, @SerialName("5row") FIVE_ROW }

@Serializable
data class KeyboardPage(
    val id: String,
    val rows: List<KeyRow>,
)

@Serializable
data class KeyRow(
    val keys: List<KeySpec>,
    /** Shown only in this row mode; null = always. */
    val only: RowMode? = null,
) {
    val totalWidth: Float get() = keys.sumOf { it.width.toDouble() }.toFloat()
}

@Serializable
enum class KeyType {
    @SerialName("char") CHAR,
    @SerialName("shift") SHIFT,
    @SerialName("backspace") BACKSPACE,
    @SerialName("space") SPACE,
    @SerialName("zwsp") ZWSP,
    @SerialName("enter") ENTER,
    /** Switches to page [KeySpec.target] ("main" = the layout's first page). */
    @SerialName("page") PAGE,
    /** Tap: Khmer ⇄ English. Long-press: system keyboard picker. */
    @SerialName("language") LANGUAGE,
    @SerialName("emoji") EMOJI,
}

@Serializable
data class KeySpec(
    val type: KeyType = KeyType.CHAR,
    /** Text typed on tap. */
    val main: String = "",
    /** Text typed on swipe-down. */
    val sub: String? = null,
    /** Extra characters offered on long-press. */
    val variants: List<@Serializable(with = VariantSerializer::class) Variant> = emptyList(),
    /** Override for the main label (default: [main], with ◌ for combining marks). */
    val label: String? = null,
    val subLabel: String? = null,
    /** Relative width; 1 = one letter key. */
    val width: Float = 1f,
    /** Page id for [KeyType.PAGE] keys. */
    val target: String? = null,
    /** Screen-reader label; default is derived from the character. */
    val a11y: LocalizedText? = null,
)

@Serializable
data class Variant(val text: String, val label: String? = null)

/** Variants may be written as a plain string ("ឝ") or as an object ({"text": "឴", "label": "AQ"}). */
object VariantSerializer : JsonTransformingSerializer<Variant>(Variant.serializer()) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        if (element is JsonPrimitive) buildJsonObject { put("text", element) } else element

    override fun transformSerialize(element: JsonElement): JsonElement {
        val obj = element as JsonObject
        return if (obj.size == 1 && "text" in obj) obj.getValue("text") else obj
    }
}
