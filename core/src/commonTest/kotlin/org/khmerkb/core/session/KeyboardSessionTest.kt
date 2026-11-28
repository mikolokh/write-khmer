package org.khmerkb.core.session

import org.khmerkb.core.layout.RowMode
import org.khmerkb.core.settings.KeyboardSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A text field: everything before the cursor, like UITextDocumentProxy.documentContextBeforeInput. */
private class FakeHost : TextHost {
    val text = StringBuilder()
    var savedSettings: String? = null
    var savedHistory: String? = null
    var nextKeyboard = 0
    var cursorMoves = 0
    val feedbacks = mutableListOf<Int>()

    override fun textBeforeCursor() = text.toString()
    override fun hasSelection() = false
    override fun deleteSelection() = Unit
    override fun replace(deleteCount: Int, text: String) {
        require(deleteCount <= this.text.length) { "deletes $deleteCount of '${this.text}'" }
        this.text.setLength(this.text.length - deleteCount)
        this.text.append(text)
    }
    override fun deleteBackward() { if (text.isNotEmpty()) text.setLength(text.length - 1) }
    override fun moveCursor(offset: Int) { cursorMoves += offset }
    override fun enter() { text.append('\n') }
    override fun advanceToNextKeyboard() { nextKeyboard++ }
    override fun feedback(kind: Int, haptic: Boolean, sound: Boolean) { feedbacks += kind }
    override fun saveSettings(json: String) { savedSettings = json }
    override fun saveHistory(text: String) { savedHistory = text }
}

class KeyboardSessionTest {
    private val zw = "​"
    private val host = FakeHost()
    // iPhone-like sizes in points
    private val session = KeyboardSession(host).apply {
        setMetrics(Metrics(390f, 54f, 40f, 4f, 5f, 8f, 0f, 1f, 8f))
    }
    private var clock = 1000L

    private fun cell(label: String) = session.cells().first { it.label == label }
    private fun cx(c: KeyCell) = (c.left + c.right) / 2
    private fun cy(c: KeyCell) = (c.top + c.bottom) / 2

    private fun tap(label: String) {
        val c = cell(label)
        session.touchDown(1, cx(c), cy(c), clock)
        clock += 50
        session.touchUp(1, cx(c), cy(c), clock)
        clock += 50
    }

    private fun tapSpace() {
        val c = session.cells().first { it.style == KeyboardUi.STYLE_SPACE }
        session.touchDown(1, cx(c), cy(c), clock); clock += 50
        session.touchUp(1, cx(c), cy(c), clock); clock += 50
    }

    /** Holds the key until every timer up to [ms] later has run, then lifts. */
    private fun hold(label: String, ms: Long, moveX: Float = 0f, moveY: Float = 0f) {
        val c = cell(label)
        session.touchDown(1, cx(c), cy(c), clock)
        val end = clock + ms
        while (true) {
            val t = session.nextTimerAt()
            if (t < 0 || t > end) break
            clock = t
            session.tick(clock)
        }
        clock = end
        session.touchMove(1, cx(c) + moveX, cy(c) + moveY, clock)
        session.touchUp(1, cx(c) + moveX, cy(c) + moveY, clock)
        clock += 50
    }

    @Test
    fun keysFillTheWidthAndHeightMatchesTheRows() {
        val cells = session.cells()
        assertTrue(cells.all { it.left >= 0f && it.right <= 390.5f })
        assertEquals(40f + 4 * 54f + 4f, session.keyboardHeight()) // 4-row Khmer page
        assertTrue(cells.any { it.label == "ក" && it.sub == "គ" })
        assertEquals(KeyboardUi.STYLE_SPACE, cells.single { it.label == "ដកឃ្លា" }.style)
    }

    @Test
    fun typingAndTheTwoStepKhmerSpace() {
        tap("ក"); tap("◌ា")
        assertEquals("កា", host.text.toString())
        tapSpace()
        assertEquals("កា$zw", host.text.toString()) // first tap: invisible word break
        tapSpace()
        assertEquals("កា ", host.text.toString()) // second tap: real space
    }

    @Test
    fun swipeDownTypesTheSubLetter() {
        host.text.append("ក") // ៃ needs a consonant before it
        val c = cell("ស")
        session.touchDown(1, cx(c), cy(c), clock)
        session.touchMove(1, cx(c), cy(c) + 30f, clock + 40)
        assertEquals(listOf("◌ៃ"), session.overlays().single().labels) // live preview of the sub letter
        session.touchUp(1, cx(c), cy(c) + 30f, clock + 80)
        assertEquals("ៃ", host.text.toString().takeLast(1))
    }

    @Test
    fun longPressOpensVariants() {
        val c = cell("ស")
        session.touchDown(1, cx(c), cy(c), clock)
        session.tick(clock + 400)
        val popup = session.overlays().single()
        assertEquals(KeyboardUi.OVERLAY_VARIANTS, popup.kind)
        assertEquals(listOf("ស", "◌ៃ", "ឝ", "ឞ"), popup.labels)
        // slide to the third cell and release
        val third = popup.left + (popup.right - popup.left) / 4 * 2.5f
        session.touchMove(1, third, cy(c), clock + 450)
        session.touchUp(1, third, cy(c), clock + 500)
        assertEquals("ឝ", host.text.toString())
    }

    @Test
    fun backspaceDeletesOneCharacterThenHoldDeletesWords() {
        host.text.append("សួស្តី")
        session.textChanged()
        tap("⌫")
        assertEquals("សួស្ត", host.text.toString()) // only the last typed character
        host.text.clear(); host.text.append("សូម${zw}អរគុណ")
        hold("⌫", 500) // one word at 400 ms
        assertEquals("សូម$zw", host.text.toString())
        host.text.clear(); host.text.append("one two three")
        hold("⌫", 400 + 350 + 10) // first word, then one repeat
        assertEquals("one ", host.text.toString())
    }

    @Test
    fun backspaceSwipeLeftDeletesAWord() {
        host.text.append("hello world")
        val c = cell("⌫")
        session.touchDown(1, cx(c), cy(c), clock)
        session.touchMove(1, cx(c) - 40f, cy(c), clock + 60)
        assertEquals(listOf(KeyboardUi.WORD_SWIPE_LABEL), session.overlays().single().labels)
        session.touchUp(1, cx(c) - 40f, cy(c), clock + 100)
        assertEquals("hello ", host.text.toString())
    }

    @Test
    fun suggestionReplacesThePartialWord() {
        host.text.append("សួ")
        session.textChanged()
        val strip = session.stripLabels()
        assertEquals(3, strip.size)
        val best = strip[session.stripBest()]
        assertTrue(best.startsWith("សួ"), "$strip")
        session.touchDown(1, 390f / 2, 20f, clock)
        session.touchUp(1, 390f / 2, 20f, clock + 50)
        assertEquals(best + zw, host.text.toString())
    }

    @Test
    fun learnedWordsAreSavedOnFlush() {
        for (ch in listOf("ក", "◌ា")) tap(ch)
        tapSpace()
        assertNull(host.savedHistory)
        session.flushHistory()
        assertTrue(host.savedHistory!!.startsWith("កា\t1"), host.savedHistory)
        // a password field learns nothing
        val other = KeyboardSession(FakeHost()).apply { start(FieldInfo(true, false, false, false, KeyboardUi.CAPS_NONE, null)) }
        assertTrue(!other.isKhmer)
    }

    @Test
    fun twoFingerSwipeTogglesRowsAndSavesIt() {
        val a = cell("ក")
        val b = cell("ស")
        session.touchDown(1, cx(a), cy(a), clock)
        session.touchDown(2, cx(b), cy(b), clock + 30)
        session.touchMove(1, cx(a), cy(a) + 80f, clock + 80)
        session.touchMove(2, cx(b), cy(b) + 80f, clock + 80)
        session.touchUp(1, cx(a), cy(a) + 80f, clock + 120)
        session.touchUp(2, cx(b), cy(b) + 80f, clock + 120)
        assertEquals(RowMode.FIVE_ROW, KeyboardSettings.fromJson(host.savedSettings).rowMode)
        assertEquals(40f + 5 * 54f + 4f, session.keyboardHeight())
        assertEquals("", host.text.toString()) // neither key was typed
    }

    @Test
    fun oneFingerNeverTogglesRows() {
        repeat(30) { tap("ក") }
        assertNull(host.savedSettings)
    }

    @Test
    fun languageKeyAndAutoCaps() {
        tap("🌐")
        assertTrue(!session.isKhmer)
        assertEquals("Q", session.cells().first { it.style == KeyboardUi.STYLE_KEY }.label) // sentence start → capital
        tap("Q")
        assertEquals("q", session.cells().first { it.style == KeyboardUi.STYLE_KEY }.label)
        // long-press 🌐 = the system keyboard switcher
        hold("🌐", 600)
        assertEquals(1, host.nextKeyboard)
    }

    @Test
    fun numberFieldsStartOnSymbolsWithAsciiDigits() {
        session.start(FieldInfo(false, true, false, true, KeyboardUi.CAPS_NONE, "✓"))
        assertEquals(KeyboardSession.SYMBOLS_PAGE, session.pageId)
        tap("1")
        assertEquals("1", host.text.toString())
        assertTrue(session.cells().any { it.label == "✓" })
    }

    @Test
    fun spacebarSwipeSwitchesLanguage() {
        val c = session.cells().first { it.style == KeyboardUi.STYLE_SPACE }
        session.touchDown(1, cx(c), cy(c), clock)
        session.touchMove(1, cx(c) + 100f, cy(c), clock + 100)
        session.touchUp(1, cx(c) + 100f, cy(c), clock + 150)
        assertTrue(!session.isKhmer)
        assertEquals("", host.text.toString())
    }

    @Test
    fun versionChangesWhenSomethingVisibleChanges() {
        val v = session.version
        tap("ក")
        assertNotEquals(v, session.version)
    }

    @Test
    fun autoCapsRules() {
        assertTrue(AutoCaps.shouldCapitalize("", KeyboardUi.CAPS_SENTENCES))
        assertTrue(AutoCaps.shouldCapitalize("Hi. ", KeyboardUi.CAPS_SENTENCES))
        assertTrue(AutoCaps.shouldCapitalize("Hi\n", KeyboardUi.CAPS_SENTENCES))
        assertTrue(!AutoCaps.shouldCapitalize("Hi.", KeyboardUi.CAPS_SENTENCES))
        assertTrue(!AutoCaps.shouldCapitalize("Hi there ", KeyboardUi.CAPS_SENTENCES))
        assertTrue(AutoCaps.shouldCapitalize("Hi there ", KeyboardUi.CAPS_WORDS))
        assertTrue(!AutoCaps.shouldCapitalize("", KeyboardUi.CAPS_NONE))
    }
}

class AppBridgeTest {
    @Test
    fun settingsEditorChangesOneValue() {
        var s = SettingsEditor.normalize(null)
        assertTrue(SettingsEditor.getBool(s, "learnWords"))
        s = SettingsEditor.setBool(s, "learnWords", false)
        assertTrue(!KeyboardSettings.fromJson(s).learnWords)
        s = SettingsEditor.setString(s, "rowMode", "5row")
        assertEquals("5row", SettingsEditor.getString(s, "rowMode"))
        assertEquals("", SettingsEditor.getString(s, "digits"))
        s = SettingsEditor.setString(s, "digits", "arabic")
        assertEquals("arabic", SettingsEditor.getString(s, "digits"))
        // a value the settings don't accept changes nothing
        assertEquals(s, SettingsEditor.setString(s, "rowMode", "7row"))
        assertTrue(!KeyboardSettings.fromJson(s).learnWords)
        s = SettingsEditor.setThemeValue(s, "mode", "fixed")
        s = SettingsEditor.setThemeValue(s, "themeId", "classic-dark")
        assertEquals("classic-dark", KeyboardSettings.fromJson(s).theme.themeId)
        assertEquals("fixed", SettingsEditor.themeValue(s, "mode"))
    }

    @Test
    fun learnedWordsCanBeListedAndForgotten() {
        val h = org.khmerkb.core.suggest.WordHistory().apply { repeat(2) { learn("សួស្តី") }; learn("hello"); learnPair("hello", "សួស្តី") }
        val text = h.serialize()
        assertEquals(listOf("សួស្តី", "hello"), LearnedWords.words(text))
        val after = LearnedWords.forget(text, "សួស្តី")
        assertEquals(listOf("hello"), LearnedWords.words(after))
        assertEquals(emptyList(), LearnedWords.words("garbage\tline"))
    }

    @Test
    fun everyBuiltInThemeHasAPalette() {
        for (t in ThemeCatalog.all()) {
            val p = ThemeCatalog.palette(t)
            assertTrue((p.main ushr 24) > 0, t.id)
            assertTrue(ThemeCatalog.name(t, "km").isNotEmpty())
        }
    }
}
