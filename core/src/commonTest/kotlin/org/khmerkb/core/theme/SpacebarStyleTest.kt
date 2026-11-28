package org.khmerkb.core.theme

import org.khmerkb.core.builtin.BuiltIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpacebarStyleTest {

    private fun opaque(c: Color, t: Theme): Color {
        val bd = (Color.parseOrNull(t.background.color) ?: t.background.colors.firstNotNullOfOrNull { Color.parseOrNull(it) }
            ?: Color.BLACK).copy(a = 255)
        return c.over(bd)
    }

    @Test
    fun everyBuiltInThemeGetsAReadableDistinctSpacebar() {
        val problems = BuiltIn.themes.mapNotNull { t ->
            val s = SpacebarStyle.of(t)
            val fill = opaque(s.fill, t)
            val key = opaque(Color.parse(t.key.color).withAlpha(t.key.opacity.toDouble()), t)
            val labelContrast = Color.contrast(s.label, fill)
            val difference = Color.contrast(fill, key)
            when {
                labelContrast < SpacebarStyle.MIN_LABEL_CONTRAST -> "${t.id}: label contrast $labelContrast"
                difference < 1.1 -> "${t.id}: spacebar too close to keys ($difference)"
                else -> null
            }
        }
        assertEquals(emptyList(), problems)
        assertTrue(BuiltIn.themes.size >= 20)
    }

    @Test
    fun tintsTowardsTheAccent() {
        val t = Theme(id = "t")
        val s = SpacebarStyle.of(t)
        val key = Color.parse(t.key.color)
        val accent = Color.parse(t.suggestionBar.highlight)
        assertEquals(key.mix(accent, SpacebarStyle.ACCENT_TINT), s.fill)
    }
}
