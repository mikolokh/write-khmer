package org.khmerkb.core.theme

import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

class ThemeFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Result of importing a theme file or share code. */
data class ThemeImport(val theme: Theme, val contrastIssues: List<ContrastIssue>)

/** Theme export/import as a JSON file (`.kktheme`) or a compact share code. */
object ThemeCodec {
    const val FILE_EXTENSION = "kktheme"
    private const val SHARE_PREFIX = "KKT1."

    private val pretty = Json { prettyPrint = true; encodeDefaults = true; explicitNulls = false; ignoreUnknownKeys = true }
    private val compact = Json { encodeDefaults = false; explicitNulls = false; ignoreUnknownKeys = true }

    fun toJson(theme: Theme): String = pretty.encodeToString(Theme.serializer(), theme)

    fun fromJson(text: String): Theme = decode { compact.decodeFromString(Theme.serializer(), text) }

    fun parseList(text: String): List<Theme> = decode { compact.decodeFromString(ListSerializer(Theme.serializer()), text) }

    /**
     * Share code: base64url of the compact JSON. Photos stay on the device, so an image background is
     * replaced by its fallback colour.
     */
    @OptIn(ExperimentalEncodingApi::class)
    fun toShareCode(theme: Theme): String {
        val shareable = if (theme.background.type == BackgroundType.IMAGE)
            theme.copy(background = theme.background.copy(type = BackgroundType.SOLID, image = null, blur = 0f, dim = 0f))
        else theme
        val bytes = compact.encodeToString(Theme.serializer(), shareable).encodeToByteArray()
        return SHARE_PREFIX + Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(bytes)
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun fromShareCode(code: String): Theme {
        val c = code.trim()
        if (!c.startsWith(SHARE_PREFIX)) throw ThemeFormatException("Not a theme share code")
        val bytes = try {
            Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL).decode(c.substring(SHARE_PREFIX.length))
        } catch (e: IllegalArgumentException) {
            throw ThemeFormatException("Damaged share code", e)
        }
        return fromJson(bytes.decodeToString())
    }

    /**
     * Full import: parse, validate, and report contrast problems (a theme that fails contrast is still
     * importable; the UI shows the warning).
     */
    fun importTheme(text: String): ThemeImport {
        val theme = if (text.trim().startsWith(SHARE_PREFIX)) fromShareCode(text) else fromJson(text)
        val errors = ThemeValidator.validate(theme)
        if (errors.isNotEmpty()) throw ThemeFormatException(errors.joinToString("; "))
        return ThemeImport(theme, ContrastChecker.check(theme))
    }

    private inline fun <T> decode(block: () -> T): T = try {
        block()
    } catch (e: SerializationException) {
        throw ThemeFormatException("Invalid theme: ${e.message}", e)
    } catch (e: IllegalArgumentException) {
        throw ThemeFormatException("Invalid theme: ${e.message}", e)
    }
}
