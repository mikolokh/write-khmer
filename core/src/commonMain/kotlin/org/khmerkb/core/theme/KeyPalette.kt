package org.khmerkb.core.theme

/**
 * A theme converted once into ARGB colour ints (0xAARRGGBB), so the drawing code on each platform does no
 * parsing. Android uses the ints directly; iOS turns them into UIColor.
 */
class KeyPalette(val theme: Theme) {
    val background: Int = c(theme.background.color, "#D1D4DA")
    val gradient: List<Int> = theme.background.colors.mapNotNull { Color.parseOrNull(it) }.map(::argb)
    val gradientAngle: Float = theme.background.angle
    /** File name of the background photo, or null when the background is not a photo. */
    val backgroundImage: String? = theme.background.image.takeIf { theme.background.type == BackgroundType.IMAGE }
    val backgroundBlur: Float = theme.background.blur
    val backgroundDim: Float = theme.background.dim

    val key: Int = argb((Color.parseOrNull(theme.key.color) ?: Color.WHITE).withAlpha(theme.key.opacity.toDouble()))
    val functionKey: Int =
        argb((Color.parseOrNull(theme.functionKey.color) ?: Color.parse("#ADB3BC")).withAlpha(theme.functionKey.opacity.toDouble()))
    val border: Int = c(theme.key.borderColor)
    val shadow: Int = c(theme.key.shadowColor)
    val main: Int = c(theme.label.mainColor, "#111111")
    val sub: Int = c(theme.label.subColor, "#4A4F57")
    val stripBackground: Int = c(theme.suggestionBar.background)
    val stripText: Int = c(theme.suggestionBar.text, "#111111")
    val stripHighlight: Int = c(theme.suggestionBar.highlight, "#0B57D0")
    val popupBackground: Int = c(theme.popup.background, "#FFFFFF")
    val popupText: Int = c(theme.popup.text, "#111111")

    /** Pressed fill: explicit, or the key colour moved 20% towards the label colour. */
    val keyPressed: Int = theme.key.pressedColor?.let { c(it) } ?: blend(key, main, 0.2f)
    val functionKeyPressed: Int = blend(functionKey, main, 0.2f)

    /** Spacebar: its own tint so it is easy to spot (see [SpacebarStyle]). */
    private val spaceStyle = SpacebarStyle.of(theme)
    val spaceKey: Int = argb(spaceStyle.fill)
    val spaceLabel: Int = argb(spaceStyle.label)
    val spaceKeyPressed: Int = blend(spaceKey, spaceLabel, 0.2f)

    val cornerRadius: Float = theme.key.cornerRadius
    val borderWidth: Float = theme.key.borderWidth
    val shadowOffsetY: Float = theme.key.shadowOffsetY
    val mainSize: Float = theme.label.mainSize
    val subSize: Float = theme.label.subSize
    val pressAnimation: Int = when (theme.pressAnimation) {
        PressAnimation.NONE -> PRESS_NONE
        PressAnimation.SCALE -> PRESS_SCALE
        PressAnimation.RIPPLE -> PRESS_RIPPLE
        PressAnimation.GLOW -> PRESS_GLOW
    }
    val isDark: Boolean = theme.appearance == Appearance.DARK

    private fun c(hex: String?, fallback: String = "#00000000"): Int =
        argb(Color.parseOrNull(hex ?: fallback) ?: Color.parse(fallback))

    companion object {
        const val PRESS_NONE = 0
        const val PRESS_SCALE = 1
        const val PRESS_RIPPLE = 2
        const val PRESS_GLOW = 3

        fun argb(k: Color): Int = (k.a shl 24) or (k.r shl 16) or (k.g shl 8) or k.b

        /** Moves [from] [t] of the way towards [to]; the result is at least ~80% opaque so presses stay visible. */
        fun blend(from: Int, to: Int, t: Float): Int {
            fun ch(shift: Int): Int {
                val a = (from shr shift) and 0xFF
                val b = (to shr shift) and 0xFF
                return (a + (b - a) * t).toInt().coerceIn(0, 255)
            }
            val alpha = maxOf((from ushr 24) and 0xFF, 0xD0)
            return (alpha shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
    }
}
