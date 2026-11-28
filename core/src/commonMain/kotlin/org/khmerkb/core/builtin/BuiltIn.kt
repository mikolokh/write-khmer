package org.khmerkb.core.builtin

import org.khmerkb.core.layout.LayoutRepository
import org.khmerkb.core.theme.Theme
import org.khmerkb.core.theme.ThemeCodec

/** Defaults shipped inside the engine (generated from `core/src/commonMain/builtin/`). Parsed lazily. */
object BuiltIn {
    const val KHMER_LAYOUT = "km-nida"
    const val ENGLISH_LAYOUT = "en-qwerty"

    val layouts: LayoutRepository by lazy {
        LayoutRepository.fromJson(BuiltInResources.files.filterKeys { it.startsWith("layouts/") }.values)
    }

    val themes: List<Theme> by lazy {
        ThemeCodec.parseList(BuiltInResources.files.getValue("themes/builtin-themes.json"))
    }

    fun rawFile(path: String): String? = BuiltInResources.files[path]
}
