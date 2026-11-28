package org.khmerkb.core.settings

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.khmerkb.core.compose.BackspaceMode
import org.khmerkb.core.cluster.ShifterPosition
import org.khmerkb.core.layout.DigitStyle
import org.khmerkb.core.layout.RowMode
import org.khmerkb.core.theme.KeyFont
import org.khmerkb.core.theme.ThemeSelection

@Serializable
enum class AutoCorrectMode {
    @SerialName("off") OFF,
    @SerialName("suggest") SUGGEST_ONLY,
    @SerialName("ask") ASK,
    @SerialName("replace") AUTO_REPLACE,
}

/**
 * Settings shared by the container app and the keyboard (App Group on iOS, DataStore on Android),
 * stored as JSON so both platforms read the same format.
 */
@Serializable
data class KeyboardSettings(
    val khmerLayoutId: String = "km-nida",
    val englishLayoutId: String = "en-qwerty",
    val rowMode: RowMode = RowMode.FOUR_ROW,
    /** null = the layout's own default (Khmer digits on the Khmer layout). */
    val digits: DigitStyle? = null,
    /** Swipe-down distance that selects the sub character, in points/dp. */
    val swipeThreshold: Float = 24f,
    val longPressMs: Int = 350,
    /** Default: delete only the last typed character (ស្ត្រី → ស្ត្រ). CLUSTER deletes the whole ស្ត្រី. */
    val backspaceMode: BackspaceMode = BackspaceMode.CODE_POINT,
    val shifterPosition: ShifterPosition = ShifterPosition.BEFORE_SUBSCRIPT,
    val autoZwsp: Boolean = false,
    val autoCorrect: AutoCorrectMode = AutoCorrectMode.OFF,
    val underlineUnknownWords: Boolean = true,
    val learnWords: Boolean = true,
    val suggestEmoji: Boolean = true,
    val haptics: Boolean = true,
    val sounds: Boolean = false,
    val spacebarLanguageSwipe: Boolean = true,
    val spacebarCursor: Boolean = true,
    val twoFingerRowSwitch: Boolean = true,
    /** Overrides the theme's font when set. */
    val keyFont: KeyFont? = null,
    val theme: ThemeSelection = ThemeSelection(),
    val customThemeIds: List<String> = emptyList(),
    /** Format version of saved settings; older saves are upgraded once in [fromJson]. */
    val settingsVersion: Int = CURRENT_VERSION,
) {
    fun sanitized(): KeyboardSettings = copy(
        swipeThreshold = swipeThreshold.coerceIn(MIN_SWIPE, MAX_SWIPE),
        longPressMs = longPressMs.coerceIn(200, 1000),
    )

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        const val MIN_SWIPE = 12f
        const val MAX_SWIPE = 48f
        /** 2: backspace default changed from whole cluster to one character. */
        const val CURRENT_VERSION = 2
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

        /** Never fails: unknown or damaged settings fall back to defaults so the keyboard always starts. */
        fun fromJson(text: String?): KeyboardSettings {
            if (text.isNullOrBlank()) return KeyboardSettings()
            return runCatching {
                val obj = json.parseToJsonElement(text).jsonObject
                // saves from before versioning have no version field (a missing field would read as the default)
                val version = obj["settingsVersion"]?.jsonPrimitive?.intOrNull ?: 1
                migrate(json.decodeFromJsonElement(serializer(), obj), version).sanitized()
            }.getOrDefault(KeyboardSettings())
        }

        private fun migrate(s: KeyboardSettings, from: Int): KeyboardSettings {
            var r = s
            // v1 saved "cluster" as the default for everyone; switch to one-character delete once.
            if (from < 2) r = r.copy(backspaceMode = BackspaceMode.CODE_POINT)
            return r.copy(settingsVersion = CURRENT_VERSION)
        }
    }
}
