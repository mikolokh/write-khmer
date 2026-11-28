package org.khmerkb.android.keyboard

import android.graphics.Typeface
import org.khmerkb.core.theme.KeyFont
import org.khmerkb.core.theme.KeyPalette
import org.khmerkb.core.theme.Theme

/** A theme converted to Android colour ints once, so drawing does no parsing (shared with iOS via [KeyPalette]). */
class ThemePalette(val theme: Theme, fontOverride: KeyFont?) {
    private val k = KeyPalette(theme)

    val background = k.background
    val gradient: IntArray = k.gradient.toIntArray()
    val key = k.key
    val functionKey = k.functionKey
    val border = k.border
    val shadow = k.shadow
    val main = k.main
    val sub = k.sub
    val stripBackground = k.stripBackground
    val stripText = k.stripText
    val stripHighlight = k.stripHighlight
    val popupBackground = k.popupBackground
    val popupText = k.popupText
    val keyPressed = k.keyPressed
    val functionKeyPressed = k.functionKeyPressed
    val spaceKey = k.spaceKey
    val spaceLabel = k.spaceLabel
    val spaceKeyPressed = k.spaceKeyPressed

    val typeface: Typeface = when (fontOverride ?: theme.label.font) {
        // Android's system fallback for Khmer is Noto Sans Khmer. Bundled fonts (Kantumruy Pro) are added in
        // res/font in a later step; until then they fall back to the system font.
        KeyFont.NOTO_SANS_KHMER, KeyFont.KANTUMRUY_PRO -> Typeface.create("sans-serif", Typeface.NORMAL)
        KeyFont.SYSTEM -> Typeface.DEFAULT
    }
}
