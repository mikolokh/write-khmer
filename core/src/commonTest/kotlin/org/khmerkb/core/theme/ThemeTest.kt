package org.khmerkb.core.theme

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.khmerkb.core.LocalizedText
import org.khmerkb.core.builtin.BuiltIn
import org.khmerkb.core.settings.KeyboardSettings
import org.khmerkb.core.layout.RowMode
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ThemeTest {
    private val themes = BuiltIn.themes

    @Test
    fun builtInFileUsesOnlyKnownFields() {
        Json { ignoreUnknownKeys = false }
            .decodeFromString(ListSerializer(Theme.serializer()), BuiltIn.rawFile("themes/builtin-themes.json")!!)
    }

    @Test
    fun atLeastTwentyUniqueValidThemes() {
        assertTrue(themes.size >= 20, "only ${themes.size} themes")
        assertEquals(themes.size, themes.map { it.id }.toSet().size, "duplicate ids")
        for (t in themes) {
            assertEquals(emptyList(), ThemeValidator.validate(t), t.id)
            assertTrue(t.name.en.isNotEmpty() && t.name.km.isNotEmpty(), "${t.id} needs km + en names")
        }
        val ids = themes.map { it.id }
        for (required in listOf("classic-light", "classic-dark", "amoled-black", "high-contrast-light",
            "high-contrast-dark", "angkor-gold", "silk-red", "lotus-pink")) {
            assertTrue(required in ids, required)
        }
    }

    @Test
    fun everyBuiltInThemeMeetsWcagAA() {
        val failures = themes.associate { it.id to ContrastChecker.check(it) }.filterValues { it.isNotEmpty() }
        assertEquals(emptyMap(), failures)
    }

    @Test
    fun contrastMath() {
        assertTrue(abs(Color.contrast(Color.BLACK, Color.WHITE) - 21.0) < 0.01)
        assertTrue(abs(Color.contrast(Color.WHITE, Color.WHITE) - 1.0) < 0.001)
        // #767676 on white is the classic 4.54:1 AA boundary
        assertTrue(abs(Color.contrast(Color.parse("#767676"), Color.WHITE) - 4.54) < 0.01)
        assertEquals(Color(128, 128, 128), Color.parse("#00000080").over(Color.WHITE).let { Color(it.r + 1, it.g + 1, it.b + 1) })
        assertEquals("#1A2B3C", Color.parse("#1a2b3c").toHex())
        assertEquals(null, Color.parseOrNull("#12345"))
    }

    @Test
    fun lowContrastCustomThemeIsFlagged() {
        val t = Theme(
            id = "bad",
            key = KeyStyle(color = "#FFFFFF"),
            label = LabelStyle(mainColor = "#DDDDDD", subColor = "#EEEEEE"),
        )
        val issues = ContrastChecker.check(t).map { it.element }
        assertTrue("key main label" in issues && "key sub label" in issues, issues.toString())
    }

    @Test
    fun translucentKeysAreCheckedAgainstEveryGradientStop() {
        // Dark translucent keys with white text: fine over black, fails over the white stop.
        val t = Theme(
            id = "grad",
            background = Background(type = BackgroundType.GRADIENT, colors = listOf("#000000", "#FFFFFF")),
            key = KeyStyle(color = "#000000", opacity = 0.2f),
            label = LabelStyle(mainColor = "#FFFFFF", subColor = "#FFFFFF"),
            functionKey = FunctionKeyStyle(color = "#000000"),
            suggestionBar = SuggestionBarStyle(background = "#000000", text = "#FFFFFF", highlight = "#FFFFFF"),
        )
        assertTrue(ContrastChecker.check(t).any { it.element == "key main label" })
    }

    @Test
    fun photoBackgroundNeedsEnoughDim() {
        fun photo(dim: Float) = Theme(
            id = "photo",
            background = Background(type = BackgroundType.IMAGE, image = "bg.jpg", dim = dim),
            key = KeyStyle(color = "#000000", opacity = 0f),
            label = LabelStyle(mainColor = "#FFFFFF", subColor = "#FFFFFF"),
            functionKey = FunctionKeyStyle(color = "#000000"),
            suggestionBar = SuggestionBarStyle(background = "#000000", text = "#FFFFFF", highlight = "#FFFFFF"),
        )
        assertTrue(ContrastChecker.check(photo(0f)).isNotEmpty())
        assertTrue(ContrastChecker.passes(photo(0.7f)))
    }

    @Test
    fun validatorRejectsBadValues() {
        val t = Theme(id = "Bad Id!", key = KeyStyle(color = "red", opacity = 2f),
            background = Background(type = BackgroundType.GRADIENT, colors = listOf("#000000")))
        val errors = ThemeValidator.validate(t)
        assertEquals(4, errors.size, errors.toString())
    }

    @Test
    fun fileRoundTrip() {
        for (t in themes) assertEquals(t, ThemeCodec.fromJson(ThemeCodec.toJson(t)))
    }

    @Test
    fun minimalCustomThemeUsesDefaults() {
        val t = ThemeCodec.fromJson("""{"id":"mine","key":{"color":"#FFEEDD"}}""")
        assertEquals("#FFEEDD", t.key.color)
        assertEquals(LabelStyle(), t.label)
    }

    @Test
    fun shareCodeRoundTrip() {
        for (t in themes) {
            val code = ThemeCodec.toShareCode(t)
            assertTrue(code.startsWith("KKT1.") && code.none { it == '+' || it == '/' || it == '=' })
            assertEquals(t, ThemeCodec.fromShareCode(code))
        }
    }

    @Test
    fun shareCodeDropsPhoto() {
        val t = Theme(id = "p", background = Background(type = BackgroundType.IMAGE, color = "#123456", image = "me.jpg", dim = 0.5f))
        val back = ThemeCodec.fromShareCode(ThemeCodec.toShareCode(t))
        assertEquals(BackgroundType.SOLID, back.background.type)
        assertEquals("#123456", back.background.color)
        assertEquals(null, back.background.image)
    }

    @Test
    fun importReportsProblems() {
        assertFailsWith<ThemeFormatException> { ThemeCodec.importTheme("KKT1.!!!") }
        assertFailsWith<ThemeFormatException> { ThemeCodec.importTheme("""{"id":"x","key":{"color":"blue"}}""") }
        val ok = ThemeCodec.importTheme(ThemeCodec.toShareCode(themes.first()))
        assertTrue(ok.contrastIssues.isEmpty())
        val warn = ThemeCodec.importTheme("""{"id":"pale","label":{"mainColor":"#EEEEEE"}}""")
        assertTrue(warn.contrastIssues.isNotEmpty())
    }

    @Test
    fun duplicateAndRename() {
        val d = themes.first().duplicate("my-copy")
        assertEquals("my-copy", d.id)
        assertEquals(themes.first().key, d.key)
        assertEquals("Mine", d.renamed(LocalizedText(en = "Mine")).name.en)
    }

    @Test
    fun followSystemIsDefault() {
        val sel = KeyboardSettings().theme
        assertEquals(ThemeMode.SYSTEM, sel.mode)
        assertEquals("classic-dark", sel.resolve(systemIsDark = true, available = themes).id)
        assertEquals("classic-light", sel.resolve(systemIsDark = false, available = themes).id)
        assertEquals("classic-dark", sel.copy(mode = ThemeMode.DARK).resolve(false, themes).id)
        assertEquals("angkor-gold", ThemeSelection(ThemeMode.FIXED, themeId = "angkor-gold").resolve(false, themes).id)
        // missing theme falls back instead of crashing the keyboard
        assertEquals("classic-light", ThemeSelection(ThemeMode.FIXED, themeId = "deleted").resolve(false, themes).id)
    }
}

class SettingsTest {
    @Test
    fun roundTripAndDefaults() {
        val s = KeyboardSettings(rowMode = RowMode.FIVE_ROW, swipeThreshold = 28f)
        assertEquals(s, KeyboardSettings.fromJson(s.toJson()))
        assertEquals(KeyboardSettings(), KeyboardSettings.fromJson(null))
        assertEquals(KeyboardSettings(), KeyboardSettings.fromJson("garbage"))
        assertEquals(KeyboardSettings.MAX_SWIPE, KeyboardSettings.fromJson("""{"swipeThreshold": 500}""").swipeThreshold)
        assertEquals(24f, KeyboardSettings().swipeThreshold)
    }

    @Test
    fun backspaceDefaultsToOneCharacterAndOldSavesAreUpgradedOnce() {
        assertEquals(org.khmerkb.core.compose.BackspaceMode.CODE_POINT, KeyboardSettings().backspaceMode)
        // a save from before versioning had "cluster" for everyone → upgraded
        val old = KeyboardSettings.fromJson("""{"backspaceMode":"cluster","rowMode":"5row"}""")
        assertEquals(org.khmerkb.core.compose.BackspaceMode.CODE_POINT, old.backspaceMode)
        assertEquals(RowMode.FIVE_ROW, old.rowMode) // other settings kept
        assertEquals(KeyboardSettings.CURRENT_VERSION, old.settingsVersion)
        // choosing "cluster" again after the upgrade sticks
        val chosen = old.copy(backspaceMode = org.khmerkb.core.compose.BackspaceMode.CLUSTER)
        assertEquals(org.khmerkb.core.compose.BackspaceMode.CLUSTER, KeyboardSettings.fromJson(chosen.toJson()).backspaceMode)
    }
}
