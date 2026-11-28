package org.khmerkb.android.ime

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import org.khmerkb.android.data.SettingsStore
import org.khmerkb.android.keyboard.KeyboardView
import org.khmerkb.android.keyboard.ShiftState
import org.khmerkb.core.builtin.BuiltIn
import org.khmerkb.core.cluster.NormalizerConfig
import org.khmerkb.core.compose.ComposerConfig
import org.khmerkb.core.compose.EditResult
import org.khmerkb.core.compose.KhmerComposer
import org.khmerkb.core.layout.DigitStyle
import org.khmerkb.core.layout.KeySpec
import org.khmerkb.core.layout.KeyType
import org.khmerkb.core.layout.LayoutRepository
import org.khmerkb.core.layout.RowMode
import org.khmerkb.core.settings.KeyboardSettings
import org.khmerkb.core.theme.Theme
import org.khmerkb.core.suggest.EmojiMap
import org.khmerkb.core.suggest.Suggester
import org.khmerkb.core.suggest.WordHistory
import org.khmerkb.core.unicode.Khmer
import java.io.File

/**
 * Android input method. All text decisions are made by the shared engine ([KhmerComposer]); this class only
 * reads the text before the cursor, applies the returned edit through the InputConnection, and drives the view.
 * Fully offline: there is no network code and no INTERNET permission.
 */
class KhmerImeService : InputMethodService(), KeyboardView.Listener, SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var store: SettingsStore
    private var settings = KeyboardSettings()
    private var themes: List<Theme> = emptyList()
    private var composer = KhmerComposer()
    private var view: KeyboardView? = null

    private var khmer = true
    private var pageId = LayoutRepository.MAIN
    private var shift = ShiftState.OFF
    private var lastShiftTap = 0L
    private var forceArabicDigits = false
    private var passwordField = false
    private var noLearning = false
    private val history = WordHistory()
    private val suggester by lazy { Suggester(history) } // parses the built-in word list on first use
    private var learnedSinceSave = 0
    private var suggestions: List<String> = emptyList()

    private val audio by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val historyFile get() = store.historyFile

    override fun onCreate() {
        super.onCreate()
        store = SettingsStore(this)
        reload()
        store.prefs.registerOnSharedPreferenceChangeListener(this)
        runCatching { if (historyFile.exists()) history.load(historyFile.readText()) }
    }

    override fun onDestroy() {
        saveHistory()
        store.prefs.unregisterOnSharedPreferenceChangeListener(this)
        super.onDestroy()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        saveHistory()
        super.onFinishInputView(finishingInput)
    }

    private fun saveHistory() {
        if (!history.dirty) return
        runCatching {
            val tmp = File(filesDir, SettingsStore.HISTORY_FILE + ".tmp")
            tmp.writeText(history.serialize())
            if (tmp.renameTo(historyFile) || run { historyFile.delete(); tmp.renameTo(historyFile) }) history.markSaved()
        }
        learnedSinceSave = 0
    }

    // ------------------------------------------------------------------ word learning / suggestions

    private fun canLearn() = settings.learnWords && !passwordField && !noLearning

    /** Called just before a word separator is inserted: the word before the cursor is finished. */
    private fun learnCurrentWord(before: String = before()) {
        if (!canLearn()) return
        val w = WordHistory.currentWord(before)
        if (w.isEmpty()) return
        learnWord(w, WordHistory.previousWord(before))
    }

    private fun learnWord(word: String, previous: String?) {
        history.learn(word)
        if (previous != null) history.learnPair(previous, word)
        if (++learnedSinceSave >= SAVE_EVERY) saveHistory()
    }

    private fun computeSuggestions(before: String): List<String> {
        if (passwordField || pageId != LayoutRepository.MAIN && pageId != "special") return emptyList()
        val current = WordHistory.currentWord(before)
        val previous = WordHistory.previousWord(before)
        val words = suggester.suggest(current, limit = 3, khmer = khmer, previous = previous)
        val emoji = if (settings.suggestEmoji) EmojiMap.builtIn.suggest(current, previous, limit = 3) else emptyList()
        return EmojiMap.merge(words, emoji, limit = 3)
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
        if (key == SettingsStore.KEY_CLEAR_WORDS) {
            history.clear()
            learnedSinceSave = 0
            historyFile.delete()
            render()
            return
        }
        if (key == SettingsStore.KEY_FORGET_WORD) {
            prefs?.getString(key, null)?.substringBefore(SettingsStore.FORGET_SEPARATOR)?.let { word ->
                history.forget(word)
                saveHistory()
            }
            render()
            return
        }
        reload()
        render()
    }

    private fun reload() {
        settings = store.load()
        themes = store.allThemes()
        composer = KhmerComposer(
            ComposerConfig(
                normalizer = NormalizerConfig(shifterPosition = settings.shifterPosition),
                backspaceMode = settings.backspaceMode,
            )
        )
    }

    override fun onCreateInputView(): View = KeyboardView(this, this).also { view = it; render() }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        composer.reset()
        shift = ShiftState.OFF
        pageId = LayoutRepository.MAIN
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        passwordField = cls == InputType.TYPE_CLASS_TEXT && variation in PASSWORD_VARIATIONS ||
            cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        // Numeric fields only accept ASCII digits.
        forceArabicDigits = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME
        if (forceArabicDigits) pageId = "symbols"
        noLearning = info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0 ||
            variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || variation == InputType.TYPE_TEXT_VARIATION_URI ||
            cls != InputType.TYPE_CLASS_TEXT
        if (passwordField || variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || variation == InputType.TYPE_TEXT_VARIATION_URI) khmer = false
        updateAutoShift()
        render()
    }

    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        render() // coeng-pending preview depends on the text before the cursor
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        render()
    }

    // ------------------------------------------------------------------ state → view

    private fun layoutId() = if (khmer) settings.khmerLayoutId else settings.englishLayoutId

    private fun render() {
        val v = view ?: return
        val repo = BuiltIn.layouts
        val id = layoutId().takeIf { it in repo.ids } ?: if (khmer) BuiltIn.KHMER_LAYOUT else BuiltIn.ENGLISH_LAYOUT
        val digits = if (forceArabicDigits) DigitStyle.ARABIC else settings.digits
        val page = runCatching { repo.page(id, pageId, settings.rowMode, digits) }
            .getOrElse { pageId = LayoutRepository.MAIN; repo.page(id, LayoutRepository.MAIN, settings.rowMode, digits) }
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val before = before()
        suggestions = computeSuggestions(before)
        v.setState(
            KeyboardView.State(
                page = page,
                shiftBehavior = repo.layout(id).shiftBehavior,
                shift = shift,
                coengPending = before.endsWith(Khmer.COENG),
                enterLabel = enterLabel(),
                suggestions = suggestions,
                theme = settings.theme.resolve(dark, themes),
                settings = settings,
            )
        )
    }

    private fun enterLabel(): String? {
        val ei = currentInputEditorInfo ?: return null
        if (ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return null
        return when (ei.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> "🔍"
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_GO -> "→"
            EditorInfo.IME_ACTION_DONE -> "✓"
            EditorInfo.IME_ACTION_NEXT -> "⇥"
            else -> null
        }
    }

    // ------------------------------------------------------------------ editing

    private fun before(): String =
        currentInputConnection?.getTextBeforeCursor(CONTEXT_CHARS, 0)?.toString().orEmpty()

    private fun hasSelection(): Boolean = !currentInputConnection?.getSelectedText(0).isNullOrEmpty()

    private fun apply(r: EditResult, nativeDelete: Boolean = false) {
        val ic = currentInputConnection ?: return
        when (r) {
            is EditResult.Apply -> {
                ic.beginBatchEdit()
                if (r.deleteBefore > 0) ic.deleteSurroundingText(r.deleteBefore, 0)
                if (r.insert.isNotEmpty()) ic.commitText(r.insert, 1)
                ic.endBatchEdit()
            }
            is EditResult.Rejected -> rejectFeedback()
            EditResult.Native -> if (nativeDelete) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }
    }

    override fun onText(text: String) {
        val ic = currentInputConnection ?: return
        if (hasSelection()) ic.commitText("", 1)
        val b = before()
        // punctuation, digits, emoji … end the word before them
        if (text.isNotEmpty() && !WordHistory.isWordChar(text[0])) learnCurrentWord(b)
        apply(composer.onText(b, text))
        if (shift == ShiftState.ON) shift = ShiftState.OFF
        updateAutoShift()
        render()
    }

    override fun onBackspace() {
        val ic = currentInputConnection ?: return
        if (hasSelection()) { ic.commitText("", 1); render(); return }
        apply(composer.onBackspace(before()), nativeDelete = true)
        updateAutoShift()
        render()
    }

    override fun onDeleteWord() {
        val ic = currentInputConnection ?: return
        if (hasSelection()) { ic.commitText("", 1); render(); return }
        apply(composer.onDeleteWord(before()), nativeDelete = true)
        updateAutoShift()
        render()
    }

    override fun onSpace() {
        val b = before()
        learnCurrentWord(b)
        val khmerSpace = khmer && (pageId == LayoutRepository.MAIN || pageId == "special")
        apply(if (khmerSpace) composer.onKhmerSpace(b) else composer.onSpace(b))
        updateAutoShift()
        render()
    }

    override fun onZwsp() {
        val b = before()
        learnCurrentWord(b)
        apply(composer.onZwsp(b))
        render()
    }

    override fun onEnter() {
        val ic = currentInputConnection ?: return
        learnCurrentWord()
        composer.reset()
        val ei = currentInputEditorInfo
        val action = ei?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val noAction = ei == null || ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0 ||
            action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED
        if (noAction) ic.commitText("\n", 1) else ic.performEditorAction(action)
        updateAutoShift()
        render()
    }

    override fun onShift() {
        val now = System.currentTimeMillis()
        shift = when (shift) {
            ShiftState.OFF -> ShiftState.ON
            ShiftState.ON -> if (now - lastShiftTap < DOUBLE_TAP_MS) ShiftState.LOCKED else ShiftState.OFF
            ShiftState.LOCKED -> ShiftState.OFF
        }
        lastShiftTap = now
        render()
    }

    override fun onPage(target: String) {
        pageId = target
        shift = ShiftState.OFF
        render()
    }

    override fun onLanguageSwitch() {
        if (passwordField) return
        khmer = !khmer
        pageId = LayoutRepository.MAIN
        shift = ShiftState.OFF
        composer.reset()
        updateAutoShift()
        render()
    }

    override fun onShowImePicker() {
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
    }

    override fun onRowModeToggle() {
        store.update { it.copy(rowMode = if (it.rowMode == RowMode.FOUR_ROW) RowMode.FIVE_ROW else RowMode.FOUR_ROW) }
        // the preference listener reloads and re-renders
    }

    override fun onCursorMove(steps: Int) {
        composer.reset()
        val code = if (steps < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        repeat(kotlin.math.abs(steps)) { sendDownUpKeyEvents(code) }
    }

    /** Replaces the partial word with the chosen one and ends it (ZWSP on Khmer, space otherwise). */
    override fun onSuggestion(index: Int) {
        val word = suggestions.getOrNull(index) ?: return
        // Emoji are added after the word (never replace it); onText also learns the finished word.
        if (EmojiMap.isEmoji(word)) { onText(word); return }
        val ic = currentInputConnection ?: return
        val b = before()
        val partial = WordHistory.currentWord(b)
        val previous = WordHistory.previousWord(b)
        ic.beginBatchEdit()
        if (partial.isNotEmpty()) ic.deleteSurroundingText(partial.length, 0)
        ic.commitText(word + if (WordHistory.isKhmerWord(word)) Khmer.ZWSP else ' ', 1)
        ic.endBatchEdit()
        composer.reset()
        if (canLearn()) learnWord(word, previous)
        if (shift == ShiftState.ON) shift = ShiftState.OFF
        updateAutoShift()
        render()
    }

    /** English only: capitalise at sentence start when the field asks for it. */
    private fun updateAutoShift() {
        if (khmer || shift == ShiftState.LOCKED) return
        val ei = currentInputEditorInfo ?: return
        val caps = currentInputConnection?.getCursorCapsMode(ei.inputType) ?: 0
        shift = if (caps != 0) ShiftState.ON else ShiftState.OFF
    }

    // ------------------------------------------------------------------ feedback

    override fun onKeyDown(key: KeySpec) {
        val v = view ?: return
        if (settings.haptics) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (settings.sounds) {
            val fx = when (key.type) {
                KeyType.BACKSPACE -> AudioManager.FX_KEYPRESS_DELETE
                KeyType.SPACE, KeyType.ZWSP -> AudioManager.FX_KEYPRESS_SPACEBAR
                KeyType.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }
            audio.playSoundEffect(fx, -1f)
        }
    }

    private fun rejectFeedback() {
        val v = view ?: return
        if (!settings.haptics) return
        val c = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        v.performHapticFeedback(c)
    }

    companion object {
        private const val CONTEXT_CHARS = 64
        private const val DOUBLE_TAP_MS = 300L
        private const val SAVE_EVERY = 20
        private val PASSWORD_VARIATIONS = setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        )
    }
}
