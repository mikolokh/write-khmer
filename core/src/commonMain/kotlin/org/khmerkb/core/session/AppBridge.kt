package org.khmerkb.core.session

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.khmerkb.core.builtin.BuiltIn
import org.khmerkb.core.settings.KeyboardSettings
import org.khmerkb.core.suggest.WordHistory
import org.khmerkb.core.theme.KeyPalette
import org.khmerkb.core.theme.Theme

/**
 * Reads and changes single settings in the saved settings JSON, for the iOS app (Swift can't use Kotlin's
 * data-class copy() comfortably). Keys are the field names of [KeyboardSettings]; enum values are their JSON
 * names ("4row", "codePoint" …). A value the settings don't accept leaves the JSON unchanged.
 */
object SettingsEditor {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

    /** [text] cleaned up: defaults filled in, old versions upgraded, damaged text replaced by defaults. */
    fun normalize(text: String?): String = KeyboardSettings.fromJson(text).toJson()

    private fun obj(text: String?): JsonObject = json.parseToJsonElement(normalize(text)).jsonObject

    fun getBool(text: String?, key: String): Boolean = obj(text)[key]?.jsonPrimitive?.booleanOrNull ?: false
    fun setBool(text: String?, key: String, value: Boolean): String = put(text, key, JsonPrimitive(value))

    /** "" when the value is not set (e.g. digits = the layout's own). */
    fun getString(text: String?, key: String): String = (obj(text)[key] as? JsonPrimitive)?.contentOrNull ?: ""
    /** "" clears the value. */
    fun setString(text: String?, key: String, value: String): String =
        put(text, key, if (value.isEmpty()) JsonNull else JsonPrimitive(value))

    fun getFloat(text: String?, key: String): Float = obj(text)[key]?.jsonPrimitive?.floatOrNull ?: 0f
    fun setFloat(text: String?, key: String, value: Float): String = put(text, key, JsonPrimitive(value))

    /** Theme choice: mode is "system", "light", "dark" or "fixed". */
    fun themeValue(text: String?, key: String): String =
        ((obj(text)["theme"] as? JsonObject)?.get(key) as? JsonPrimitive)?.contentOrNull ?: ""

    fun setThemeValue(text: String?, key: String, value: String): String {
        val theme = (obj(text)["theme"] as? JsonObject).orEmpty().toMutableMap()
        theme[key] = if (value.isEmpty()) JsonNull else JsonPrimitive(value)
        return put(text, "theme", JsonObject(theme))
    }

    private fun put(text: String?, key: String, value: JsonElement): String {
        val o = obj(text).toMutableMap()
        if (value is JsonNull) o.remove(key) else o[key] = value
        val decoded = runCatching { json.decodeFromJsonElement(KeyboardSettings.serializer(), JsonObject(o)) }.getOrNull()
            ?: return normalize(text)
        return decoded.sanitized().toJson()
    }
}

/** The keyboard's saved learned words (the text written by [TextHost.saveHistory]), for the app's word list. */
object LearnedWords {
    private fun load(text: String) = WordHistory().apply { runCatching { load(text) } }

    /** Most used first. */
    fun words(text: String): List<String> = load(text).entries().map { it.first }

    fun count(text: String, word: String): Int = load(text).count(word)

    /** [text] without [word] and the word pairs it is part of. */
    fun forget(text: String, word: String): String = load(text).apply { forget(word) }.serialize()
}

/** Built-in themes for the app's theme picker. */
object ThemeCatalog {
    fun all(): List<Theme> = BuiltIn.themes
    fun name(theme: Theme, language: String): String = theme.name.get(language).ifEmpty { theme.id }
    fun palette(theme: Theme): KeyPalette = KeyPalette(theme)
    fun byId(id: String): Theme? = BuiltIn.themes.firstOrNull { it.id == id }
}
