package org.khmerkb.core

import kotlinx.serialization.Serializable

/** A user-visible string in Khmer and English. */
@Serializable
data class LocalizedText(val en: String = "", val km: String = "") {
    /** [lang] is a BCP-47 tag such as "km" or "en-US"; falls back to the other language if empty. */
    fun get(lang: String): String =
        if (lang.startsWith("km")) km.ifEmpty { en } else en.ifEmpty { km }
}
