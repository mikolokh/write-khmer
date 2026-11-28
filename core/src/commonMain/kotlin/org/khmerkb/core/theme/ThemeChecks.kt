package org.khmerkb.core.theme

/** Range / format checks for a theme (used on import and in the editor). */
object ThemeValidator {
    private val idPattern = Regex("^[a-z0-9][a-z0-9_-]{0,63}$")

    fun validate(t: Theme): List<String> {
        val e = ArrayList<String>()
        if (!idPattern.matches(t.id)) e += "id must be 1–64 chars of a-z, 0-9, '-' or '_'"
        fun color(field: String, v: String?) {
            if (v != null && Color.parseOrNull(v) == null) e += "$field: '$v' is not #RRGGBB or #RRGGBBAA"
        }
        fun range(field: String, v: Float, min: Float, max: Float) {
            if (v.isNaN() || v < min || v > max) e += "$field must be between $min and $max"
        }
        val bg = t.background
        color("background.color", bg.color)
        bg.colors.forEachIndexed { i, c -> color("background.colors[$i]", c) }
        if (bg.type == BackgroundType.GRADIENT && bg.colors.size < 2) e += "gradient background needs at least 2 colors"
        if (bg.type == BackgroundType.IMAGE && bg.image.isNullOrBlank()) e += "image background needs 'image'"
        range("background.blur", bg.blur, 0f, 25f)
        range("background.dim", bg.dim, 0f, 1f)
        range("background.angle", bg.angle, -360f, 360f)

        color("key.color", t.key.color)
        color("key.borderColor", t.key.borderColor)
        color("key.shadowColor", t.key.shadowColor)
        color("key.pressedColor", t.key.pressedColor)
        range("key.opacity", t.key.opacity, 0f, 1f)
        range("key.cornerRadius", t.key.cornerRadius, 0f, 32f)
        range("key.borderWidth", t.key.borderWidth, 0f, 6f)
        range("key.shadowRadius", t.key.shadowRadius, 0f, 16f)
        range("key.shadowOffsetY", t.key.shadowOffsetY, -8f, 8f)

        color("functionKey.color", t.functionKey.color)
        range("functionKey.opacity", t.functionKey.opacity, 0f, 1f)

        color("label.mainColor", t.label.mainColor)
        color("label.subColor", t.label.subColor)
        range("label.mainSize", t.label.mainSize, 10f, 40f)
        range("label.subSize", t.label.subSize, 8f, 24f)

        color("suggestionBar.background", t.suggestionBar.background)
        color("suggestionBar.text", t.suggestionBar.text)
        color("suggestionBar.highlight", t.suggestionBar.highlight)
        color("popup.background", t.popup.background)
        color("popup.text", t.popup.text)
        return e
    }
}

data class ContrastIssue(val element: String, val ratio: Double, val required: Double) {
    override fun toString() = "$element: contrast ${(ratio * 100).toInt() / 100.0}:1 < $required:1"
}

/**
 * WCAG 2.x AA contrast check for everything that carries text.
 *
 * Translucent keys are composited over every colour the background can show (each gradient stop, or for a
 * photo the worst cases white and black after the dim overlay), and the lowest ratio counts.
 */
object ContrastChecker {
    const val AA_TEXT = 4.5
    const val AA_NON_TEXT = 3.0

    fun check(t: Theme): List<ContrastIssue> {
        val issues = ArrayList<ContrastIssue>()
        val backdrops = backdrops(t.background)
        val key = Color.parse(t.key.color).let { it.withAlpha(t.key.opacity.toDouble()) }
        val fn = Color.parse(t.functionKey.color).let { it.withAlpha(t.functionKey.opacity.toDouble()) }
        val main = Color.parse(t.label.mainColor)
        val sub = Color.parse(t.label.subColor)

        fun worst(fg: Color, bgFill: Color): Double = backdrops.minOf { bd ->
            val bg = bgFill.over(bd)
            Color.contrast(fg.over(bg), bg)
        }
        fun need(element: String, ratio: Double, required: Double) {
            if (ratio < required) issues += ContrastIssue(element, ratio, required)
        }

        need("key main label", worst(main, key), AA_TEXT)
        need("key sub label", worst(sub, key), AA_TEXT)
        need("function key label", worst(main, fn), AA_TEXT)

        val sbBg = Color.parse(t.suggestionBar.background)
        val sbBackdrops = if (sbBg.a == 255) listOf(sbBg) else backdrops.map { sbBg.over(it) }
        need("suggestion text", sbBackdrops.minOf { Color.contrast(Color.parse(t.suggestionBar.text).over(it), it) }, AA_TEXT)
        need("suggestion highlight", sbBackdrops.minOf { Color.contrast(Color.parse(t.suggestionBar.highlight).over(it), it) }, AA_NON_TEXT)

        val popBg = Color.parse(t.popup.background).over(Color.WHITE)
        need("popup text", Color.contrast(Color.parse(t.popup.text).over(popBg), popBg), AA_TEXT)
        return issues
    }

    fun passes(t: Theme) = check(t).isEmpty()

    private fun backdrops(bg: Background): List<Color> = when (bg.type) {
        BackgroundType.SOLID -> listOf(Color.parse(bg.color).over(Color.BLACK))
        BackgroundType.GRADIENT -> bg.colors.map { Color.parse(it).over(Color.BLACK) }
            .ifEmpty { listOf(Color.parse(bg.color).over(Color.BLACK)) }
        BackgroundType.IMAGE -> {
            val dim = Color.BLACK.withAlpha(bg.dim.toDouble())
            listOf(dim.over(Color.WHITE), dim.over(Color.BLACK))
        }
    }
}
