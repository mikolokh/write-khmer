package org.khmerkb.core.theme

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * sRGB colour with alpha, parsed from "#RRGGBB" or "#RRGGBBAA" (CSS order).
 * Named KhmerColor in Swift so it doesn't clash with SwiftUI's Color.
 */
@OptIn(kotlin.experimental.ExperimentalObjCName::class)
@kotlin.native.ObjCName("KhmerColor", exact = true)
data class Color(val r: Int, val g: Int, val b: Int, val a: Int = 255) {

    /** Alpha-composite this colour over an opaque [background]. */
    fun over(background: Color): Color {
        val al = a / 255.0
        fun mix(f: Int, bg: Int) = (f * al + bg * (1 - al)).roundToInt()
        return Color(mix(r, background.r), mix(g, background.g), mix(b, background.b), 255)
    }

    fun withAlpha(alpha: Double): Color = copy(a = (a * alpha.coerceIn(0.0, 1.0)).roundToInt())

    /** Moves this colour [t] (0..1) of the way towards [to]; keeps this colour's alpha. */
    fun mix(to: Color, t: Double): Color {
        val k = t.coerceIn(0.0, 1.0)
        fun ch(x: Int, y: Int) = (x + (y - x) * k).roundToInt().coerceIn(0, 255)
        return Color(ch(r, to.r), ch(g, to.g), ch(b, to.b), a)
    }

    /** WCAG 2.x relative luminance. */
    val luminance: Double
        get() {
            fun ch(v: Int): Double {
                val c = v / 255.0
                return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * ch(r) + 0.7152 * ch(g) + 0.0722 * ch(b)
        }

    fun toHex(): String {
        fun h(v: Int) = v.toString(16).padStart(2, '0').uppercase()
        return "#" + h(r) + h(g) + h(b) + if (a == 255) "" else h(a)
    }

    companion object {
        val BLACK = Color(0, 0, 0)
        val WHITE = Color(255, 255, 255)

        fun parse(hex: String): Color = parseOrNull(hex) ?: throw IllegalArgumentException("Bad colour '$hex'")

        fun parseOrNull(hex: String): Color? {
            if (!hex.startsWith("#") || (hex.length != 7 && hex.length != 9)) return null
            val v = hex.substring(1)
            if (v.any { it.lowercaseChar() !in "0123456789abcdef" }) return null
            fun p(i: Int) = v.substring(i, i + 2).toInt(16)
            return Color(p(0), p(2), p(4), if (v.length == 8) p(6) else 255)
        }

        /** WCAG contrast ratio between two opaque colours (1..21). */
        fun contrast(x: Color, y: Color): Double {
            val l1 = x.luminance
            val l2 = y.luminance
            return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
        }
    }
}
