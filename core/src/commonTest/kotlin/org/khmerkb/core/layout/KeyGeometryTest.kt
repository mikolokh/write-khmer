package org.khmerkb.core.layout

import org.khmerkb.core.builtin.BuiltIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KeyGeometryTest {
    private val width = 1080f
    private val rowH = 150f

    private fun boxes(mode: RowMode) =
        KeyGeometry.layout(BuiltIn.layouts.page("km-nida", mode = mode), width, 100f, rowH, 12f, 20f)

    @Test
    fun keysStayInsideTheKeyboard() {
        for (mode in RowMode.entries) for (b in boxes(mode)) {
            assertTrue(b.left >= 0f && b.right <= width + 0.5f, "$b")
            assertTrue(b.right > b.left && b.bottom > b.top)
        }
    }

    @Test
    fun fiveRowModeAddsTheNumberRow() {
        assertEquals(4, boxes(RowMode.FOUR_ROW).maxOf { it.row } + 1)
        assertEquals(5, boxes(RowMode.FIVE_ROW).maxOf { it.row } + 1)
        assertEquals("១", boxes(RowMode.FIVE_ROW).first().key.main)
    }

    @Test
    fun hitTesting() {
        val b = boxes(RowMode.FOUR_ROW)
        val ka = b.first { it.key.main == "ក" }
        assertEquals("ក", KeyGeometry.hit(b, ka.cx, ka.cy)!!.key.main)
        // in the gap between two keys → one of the two neighbours, never null
        assertTrue(KeyGeometry.hit(b, ka.right + 3f, ka.cy)!!.row == ka.row)
        // far left of the screen edge in an indented row → first key of that row
        val bottomRow = b.filter { it.row == 3 }
        assertEquals(bottomRow.first(), KeyGeometry.hit(b, 0f, bottomRow.first().cy))
        // below the last row snaps to the bottom row
        assertEquals(KeyType.SPACE, KeyGeometry.hit(b, width / 2, 99999f)!!.key.type)
    }

    @Test
    fun allRowsHaveTheSameUnitWidth() {
        val b = boxes(RowMode.FOUR_ROW)
        val letters = b.filter { it.key.type == KeyType.CHAR && it.key.width == 1f }
        val w = letters.first().width
        assertTrue(letters.all { kotlin.math.abs(it.width - w) < 0.01f })
    }
}
