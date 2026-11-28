package org.khmerkb.core.theme

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.khmerkb.core.LocalizedText

/**
 * A keyboard theme (see `schemas/theme.schema.json`). Every field has a default, so a custom theme file only
 * needs the values it changes. Colours are "#RRGGBB" or "#RRGGBBAA".
 */
@Serializable
data class Theme(
    val id: String,
    val version: Int = 1,
    val name: LocalizedText = LocalizedText(),
    val appearance: Appearance = Appearance.LIGHT,
    val background: Background = Background(),
    val key: KeyStyle = KeyStyle(),
    /** Shift, backspace, page, enter … keys. Labels use [LabelStyle.mainColor]. */
    val functionKey: FunctionKeyStyle = FunctionKeyStyle(),
    val label: LabelStyle = LabelStyle(),
    val suggestionBar: SuggestionBarStyle = SuggestionBarStyle(),
    val popup: PopupStyle = PopupStyle(),
    val pressAnimation: PressAnimation = PressAnimation.SCALE,
) {
    fun duplicate(newId: String, newName: LocalizedText = name.copy(en = name.en + " copy", km = name.km + " ចម្លង")) =
        copy(id = newId, name = newName)

    fun renamed(newName: LocalizedText) = copy(name = newName)
}

@Serializable
enum class Appearance { @SerialName("light") LIGHT, @SerialName("dark") DARK }

@Serializable
enum class BackgroundType { @SerialName("solid") SOLID, @SerialName("gradient") GRADIENT, @SerialName("image") IMAGE }

@Serializable
data class Background(
    val type: BackgroundType = BackgroundType.SOLID,
    /** Solid colour, and the fallback for gradient/image while loading or when shared without the photo. */
    val color: String = "#D1D4DA",
    /** Gradient stops (≥ 2) for [BackgroundType.GRADIENT]. */
    val colors: List<String> = emptyList(),
    /** Gradient angle in degrees, 0 = left→right, 90 = top→bottom. */
    val angle: Float = 90f,
    /** Local file name of the photo inside the app's theme folder, for [BackgroundType.IMAGE]. */
    val image: String? = null,
    /** Blur radius in points, 0–25. */
    val blur: Float = 0f,
    /** Black overlay opacity, 0–1. */
    val dim: Float = 0f,
)

@Serializable
data class KeyStyle(
    val color: String = "#FFFFFF",
    val opacity: Float = 1f,
    val cornerRadius: Float = 6f,
    val borderWidth: Float = 0f,
    val borderColor: String = "#00000000",
    val shadowColor: String = "#0000004D",
    val shadowRadius: Float = 0f,
    val shadowOffsetY: Float = 1f,
    /** Colour while pressed; null = derived automatically (slightly darker/lighter). */
    val pressedColor: String? = null,
)

@Serializable
data class FunctionKeyStyle(
    val color: String = "#ADB3BC",
    val opacity: Float = 1f,
)

@Serializable
enum class KeyFont {
    @SerialName("notoSansKhmer") NOTO_SANS_KHMER,
    @SerialName("kantumruyPro") KANTUMRUY_PRO,
    @SerialName("system") SYSTEM,
}

/** Named KeyLabelStyle in Swift so it doesn't clash with SwiftUI's LabelStyle. */
@OptIn(kotlin.experimental.ExperimentalObjCName::class)
@kotlin.native.ObjCName("KeyLabelStyle", exact = true)
@Serializable
data class LabelStyle(
    val mainColor: String = "#111111",
    val subColor: String = "#4A4F57",
    val font: KeyFont = KeyFont.NOTO_SANS_KHMER,
    /** Points (Dynamic Type / font scale is applied on top by the platform). */
    val mainSize: Float = 22f,
    val subSize: Float = 11f,
)

@Serializable
data class SuggestionBarStyle(
    val background: String = "#D1D4DA",
    val text: String = "#111111",
    /** Colour of the highlighted (best) suggestion / underline. */
    val highlight: String = "#0B57D0",
)

@Serializable
data class PopupStyle(
    val background: String = "#FFFFFF",
    val text: String = "#111111",
)

@Serializable
enum class PressAnimation {
    @SerialName("none") NONE,
    @SerialName("scale") SCALE,
    @SerialName("ripple") RIPPLE,
    @SerialName("glow") GLOW,
}

/** Which theme is active. Default: follow the system light/dark setting. */
@Serializable
data class ThemeSelection(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val lightThemeId: String = "classic-light",
    val darkThemeId: String = "classic-dark",
    /** Used when [mode] is [ThemeMode.FIXED]. */
    val themeId: String? = null,
) {
    fun resolve(systemIsDark: Boolean, available: List<Theme>): Theme {
        val wanted = when (mode) {
            ThemeMode.SYSTEM -> if (systemIsDark) darkThemeId else lightThemeId
            ThemeMode.LIGHT -> lightThemeId
            ThemeMode.DARK -> darkThemeId
            ThemeMode.FIXED -> themeId ?: lightThemeId
        }
        val fallback = if (systemIsDark && mode != ThemeMode.LIGHT) "classic-dark" else "classic-light"
        return available.firstOrNull { it.id == wanted }
            ?: available.firstOrNull { it.id == fallback }
            ?: Theme(id = fallback)
    }
}

@Serializable
enum class ThemeMode { @SerialName("system") SYSTEM, @SerialName("light") LIGHT, @SerialName("dark") DARK, @SerialName("fixed") FIXED }
