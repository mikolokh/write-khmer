package org.khmerkb.core.layout

/** Checks a resolved layout (imports merged) for mistakes an editor of the JSON could make. */
object LayoutValidator {
    fun validate(layout: KeyboardLayout): List<String> {
        val errors = ArrayList<String>()
        if (layout.id.isBlank()) errors += "layout id is empty"
        if (layout.pages.isEmpty()) errors += "layout '${layout.id}' has no pages"
        val pageIds = layout.pages.map { it.id }
        pageIds.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { errors += "duplicate page id '$it'" }

        for (page in layout.pages) {
            if (page.rows.isEmpty()) errors += "page '${page.id}' has no rows"
            for ((r, row) in page.rows.withIndex()) {
                if (row.keys.isEmpty()) errors += "page '${page.id}' row $r is empty"
                for ((k, key) in row.keys.withIndex()) {
                    val where = "page '${page.id}' row $r key $k"
                    if (key.width <= 0f) errors += "$where: width must be > 0"
                    when (key.type) {
                        KeyType.CHAR -> if (key.main.isEmpty()) errors += "$where: char key needs 'main'"
                        KeyType.PAGE -> {
                            val t = key.target
                            if (t == null) errors += "$where: page key needs 'target'"
                            else if (t != LayoutRepository.MAIN && t !in pageIds) errors += "$where: unknown target page '$t'"
                        }
                        else -> Unit
                    }
                    if (key.variants.any { it.text.isEmpty() }) errors += "$where: empty variant"
                }
            }
            // Each row mode must leave at least one row.
            for (mode in RowMode.entries) {
                if (page.rows.none { it.only == null || it.only == mode }) errors += "page '${page.id}' is empty in $mode"
            }
        }
        return errors
    }

    /** Every string the layout can type (main, sub, variants), across all pages. */
    fun reachableText(layout: KeyboardLayout): Set<String> {
        val out = HashSet<String>()
        for (p in layout.pages) for (row in p.rows) for (k in row.keys) {
            if (k.type != KeyType.CHAR) continue
            out += k.main
            k.sub?.let { out += it }
            k.variants.forEach { out += it.text }
        }
        return out
    }
}
