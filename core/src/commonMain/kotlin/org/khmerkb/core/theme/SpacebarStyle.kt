package org.khmerkb.core.theme

/**
 * The spacebar gets its own colour so it is easy to spot: the key colour tinted towards the theme's accent
 * (the suggestion-bar highlight). Works for every theme, including user themes, without a new theme field.
 * The label switches to black or white when the theme's label colour would be hard to read on the tint.
 */
object SpacebarStyle {
    data class Colors(val fill: Color, val label: Color)

    const val ACCENT_TINT = 0.35
    /** Below this the tint is too close to the normal keys to notice; then tint towards the label colour. */
    const val MIN_DIFFERENCE = 1.25
    const val MIN_LABEL_CONTRAST = 4.5

    fun of(t: Theme): Colors {
        val backdrop = (Color.parseOrNull(t.background.color)
            ?: t.background.colors.firstNotNullOfOrNull { Color.parseOrNull(it) }
            ?: Color.BLACK).copy(a = 255)
        val keyRaw = Color.parseOrNull(t.key.color) ?: Color.WHITE
        val key = keyRaw.withAlpha(t.key.opacity.toDouble())
        val keyOpaque = key.over(backdrop)
        val labelMain = (Color.parseOrNull(t.label.mainColor) ?: Color.BLACK).copy(a = 255)
        val accent = (Color.parseOrNull(t.suggestionBar.highlight) ?: labelMain).copy(a = 255)

        var fill = keyOpaque.mix(accent, ACCENT_TINT)
        if (Color.contrast(fill, keyOpaque) < MIN_DIFFERENCE) fill = keyOpaque.mix(labelMain, ACCENT_TINT)

        val label = when {
            Color.contrast(labelMain, fill) >= MIN_LABEL_CONTRAST -> labelMain
            Color.contrast(Color.BLACK, fill) >= Color.contrast(Color.WHITE, fill) -> Color.BLACK
            else -> Color.WHITE
        }
        // same transparency as the other keys, so photo backgrounds still show through
        return Colors(fill.copy(a = key.a), label)
    }
}
