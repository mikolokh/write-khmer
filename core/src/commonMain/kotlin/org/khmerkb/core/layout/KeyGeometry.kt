package org.khmerkb.core.layout

import kotlin.math.abs

/**
 * Position of one key. [left]..[bottom] is the drawn key; the slot (with half the gap on each side) is the
 * touch target, so taps between keys still hit the nearest one.
 */
data class KeyBox(
    val key: KeySpec,
    val row: Int,
    val index: Int,
    val left: Float, val top: Float, val right: Float, val bottom: Float,
    val slotLeft: Float, val slotTop: Float, val slotRight: Float, val slotBottom: Float,
) {
    val width get() = right - left
    val height get() = bottom - top
    val cx get() = (left + right) / 2
    val cy get() = (top + bottom) / 2
}

/** Pure geometry (no Android types) so it can be unit-tested on the JVM. */
object KeyGeometry {

    /**
     * Lays out [page] in a box of [width] starting at [top]. One width unit = width / widest row; narrower
     * rows are centred (like the indented middle row on phone keyboards).
     */
    fun layout(page: KeyboardPage, width: Float, top: Float, rowHeight: Float, hGap: Float, vGap: Float): List<KeyBox> {
        if (page.rows.isEmpty() || width <= 0f) return emptyList()
        val maxUnits = page.rows.maxOf { it.totalWidth }.coerceAtLeast(1f)
        val unit = width / maxUnits
        val out = ArrayList<KeyBox>()
        page.rows.forEachIndexed { r, row ->
            val y = top + r * rowHeight
            var x = (width - row.totalWidth * unit) / 2f
            row.keys.forEachIndexed { i, key ->
                val w = key.width * unit
                out += KeyBox(
                    key, r, i,
                    x + hGap / 2, y + vGap / 2, x + w - hGap / 2, y + rowHeight - vGap / 2,
                    x, y, x + w, y + rowHeight,
                )
                x += w
            }
        }
        // Widen the first/last slot of centred rows to the screen edge.
        val byRow = out.groupBy { it.row }
        return out.map { b ->
            val row = byRow.getValue(b.row)
            when {
                row.size == 1 -> b.copy(slotLeft = 0f, slotRight = width)
                b.index == 0 -> b.copy(slotLeft = 0f)
                b.index == row.lastIndex -> b.copy(slotRight = width)
                else -> b
            }
        }
    }

    fun height(rows: Int, rowHeight: Float, top: Float, bottomPadding: Float) = top + rows * rowHeight + bottomPadding

    /** Key under (x, y); touches outside every slot snap to the nearest key in the nearest row. */
    fun hit(boxes: List<KeyBox>, x: Float, y: Float): KeyBox? {
        if (boxes.isEmpty()) return null
        val nearestRow = boxes.minBy { b ->
            when {
                y < b.slotTop -> b.slotTop - y
                y > b.slotBottom -> y - b.slotBottom
                else -> 0f
            }
        }.row
        val inRow = boxes.filter { it.row == nearestRow }
        return inRow.firstOrNull { x >= it.slotLeft && x < it.slotRight } ?: inRow.minBy { abs(it.cx - x) }
    }
}
