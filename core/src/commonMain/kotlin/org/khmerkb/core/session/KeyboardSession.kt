package org.khmerkb.core.session

import org.khmerkb.core.builtin.BuiltIn
import org.khmerkb.core.cluster.NormalizerConfig
import org.khmerkb.core.compose.ComposerConfig
import org.khmerkb.core.compose.EditResult
import org.khmerkb.core.compose.KhmerComposer
import org.khmerkb.core.layout.DigitStyle
import org.khmerkb.core.layout.KeyBox
import org.khmerkb.core.layout.KeyGeometry
import org.khmerkb.core.layout.KeyLabels
import org.khmerkb.core.layout.KeySpec
import org.khmerkb.core.layout.KeyType
import org.khmerkb.core.layout.KeyboardPage
import org.khmerkb.core.layout.LayoutRepository
import org.khmerkb.core.layout.RowMode
import org.khmerkb.core.layout.ShiftBehavior
import org.khmerkb.core.settings.KeyboardSettings
import org.khmerkb.core.suggest.EmojiMap
import org.khmerkb.core.suggest.Suggester
import org.khmerkb.core.suggest.WordHistory
import org.khmerkb.core.theme.KeyPalette
import org.khmerkb.core.theme.Theme
import org.khmerkb.core.unicode.Khmer
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/**
 * Everything a platform keyboard must do to the text field. Implemented in Swift by the iOS keyboard
 * extension (on top of UITextDocumentProxy). All counts are UTF-16 code units, like Kotlin and NSString.
 */
interface TextHost {
    /** Text before the cursor (a few dozen characters is enough). */
    fun textBeforeCursor(): String
    fun hasSelection(): Boolean
    fun deleteSelection()
    /** Deletes exactly [deleteCount] UTF-16 units before the cursor, then inserts [text]. */
    fun replace(deleteCount: Int, text: String)
    /** The platform's own single delete (used when the engine sees no text, e.g. an empty or unknown context). */
    fun deleteBackward()
    fun moveCursor(offset: Int)
    /** Return key (iOS: insert "\n"; the app runs its own return action). */
    fun enter()
    /** Long-press on the 🌐 key: the system keyboard switcher. */
    fun advanceToNextKeyboard()
    /** Key click / vibration; [kind] is one of the KeyboardUi.FEEDBACK_* values. */
    fun feedback(kind: Int, haptic: Boolean, sound: Boolean)
    /** The keyboard itself changed a setting (two-finger row switch): store [json]. */
    fun saveSettings(json: String)
    /** Learned words to store (sent every few words and on [KeyboardSession.flushHistory]). */
    fun saveHistory(text: String)
}

/** Constants shared with the platform code (Swift reads them as KeyboardUi.shared.X). */
object KeyboardUi {
    const val STYLE_KEY = 0
    const val STYLE_FUNCTION = 1
    const val STYLE_SPACE = 2

    const val OVERLAY_BUBBLE = 0
    const val OVERLAY_VARIANTS = 1
    const val OVERLAY_CURSOR = 2

    const val FEEDBACK_KEY = 0
    const val FEEDBACK_DELETE = 1
    const val FEEDBACK_SPACE = 2
    const val FEEDBACK_RETURN = 3
    const val FEEDBACK_REJECT = 4
    const val FEEDBACK_SELECT = 5

    /** Values of KeyPalette.pressAnimation. */
    const val PRESS_NONE = KeyPalette.PRESS_NONE
    const val PRESS_SCALE = KeyPalette.PRESS_SCALE
    const val PRESS_RIPPLE = KeyPalette.PRESS_RIPPLE
    const val PRESS_GLOW = KeyPalette.PRESS_GLOW

    const val CAPS_NONE = 0
    const val CAPS_SENTENCES = 1
    const val CAPS_WORDS = 2
    const val CAPS_ALL = 3

    const val WORD_SWIPE_LABEL = "⌫ word"
}

/** What kind of text field the keyboard is typing into. */
class FieldInfo(
    /** Password: no learning, no suggestions, English only. */
    val secure: Boolean,
    /** Number / phone fields: start on the symbols page with ASCII digits. */
    val digitsOnly: Boolean,
    /** E-mail and web addresses: English only, nothing learned. */
    val latinOnly: Boolean,
    /** The app asked for no personalised learning. */
    val noLearning: Boolean,
    /** One of KeyboardUi.CAPS_*. */
    val autoCaps: Int,
    /** Symbol for the return key (🔍 ➤ → ✓ ⇥), or null for ⏎. */
    val enterLabel: String?,
) {
    companion object {
        val PLAIN = FieldInfo(false, false, false, false, KeyboardUi.CAPS_SENTENCES, null)
    }
}

/** Sizes in the platform's drawing units (iOS points); [unit] converts the settings' dp/pt thresholds. */
class Metrics(
    val width: Float,
    val rowHeight: Float,
    val stripHeight: Float,
    val bottomPadding: Float,
    val hGap: Float,
    val vGap: Float,
    /** Empty margin left and right of the keys (iPad). */
    val sideInset: Float,
    val unit: Float,
    /** Movement that cancels a long-press. */
    val touchSlop: Float,
)

/** One key to draw. */
class KeyCell(
    val index: Int,
    /** KeyboardUi.STYLE_* */
    val style: Int,
    val label: String,
    /** Swipe-down character, drawn small below [label]. */
    val sub: String?,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val pressed: Boolean,
    /** Shift is on. */
    val active: Boolean,
    /** Multiply the theme's label size by this (long labels and function keys are smaller). */
    val labelScale: Float,
    val accessibilityLabel: String,
)

/** A bubble or popup drawn above the keys. */
class Overlay(
    /** KeyboardUi.OVERLAY_* */
    val kind: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val labels: List<String>,
    /** Selected cell of a variants popup. */
    val selected: Int,
    val highlighted: Boolean,
)

/**
 * The whole keyboard minus drawing: page and shift state, Khmer composition, word breaks, backspace
 * gestures, suggestions, word learning and touch handling. The platform view forwards touches here, draws
 * [cells], [overlays] and the suggestion strip, and implements [TextHost].
 *
 * The same rules as the Android keyboard (KhmerImeService + KeyboardView); kept free of platform types so it
 * runs, and is tested, on every target.
 */
class KeyboardSession(private val host: TextHost) {

    // ------------------------------------------------------------------ state

    var settings: KeyboardSettings = KeyboardSettings()
        private set
    private var themes: List<Theme> = BuiltIn.themes
    private var dark = false
    var palette: KeyPalette = KeyPalette(settings.theme.resolve(false, themes))
        private set
    private var composer = composerFor(settings)
    private var field = FieldInfo.PLAIN

    var isKhmer = true
        private set
    var pageId = LayoutRepository.MAIN
        private set
    private var shift = Shift.OFF
    private var lastShiftTap = -1_000_000L
    /** "en", "km" …: language for screen-reader key names. */
    var uiLanguage = "en"

    private val history = WordHistory()
    private val suggester by lazy { Suggester(history) }
    private var learnedSinceSave = 0
    private var suggestions: List<String> = emptyList()

    private var page: KeyboardPage = BuiltIn.layouts.page(BuiltIn.KHMER_LAYOUT, LayoutRepository.MAIN, RowMode.FOUR_ROW, null)
    private var shiftBehavior = ShiftBehavior.SWAP_SUB
    private var coengPending = false
    private var metrics: Metrics? = null
    private var boxes: List<KeyBox> = emptyList()

    /** Increases whenever something visible changed; the view redraws when it differs. */
    var version = 0
        private set

    init {
        render()
    }

    // ------------------------------------------------------------------ setup (called by the platform)

    fun loadSettings(json: String?) {
        settings = KeyboardSettings.fromJson(json)
        composer = composerFor(settings)
        updatePalette()
        render()
    }

    private fun composerFor(s: KeyboardSettings) = KhmerComposer(
        ComposerConfig(
            normalizer = NormalizerConfig(shifterPosition = s.shifterPosition),
            backspaceMode = s.backspaceMode,
        )
    )

    fun setDarkMode(isDark: Boolean) {
        if (dark == isDark) return
        dark = isDark
        updatePalette()
        render()
    }

    private fun updatePalette() {
        val t = settings.theme.resolve(dark, themes)
        if (t != palette.theme) palette = KeyPalette(t)
    }

    /** Learned words saved earlier by [TextHost.saveHistory]. Damaged text is ignored. */
    fun loadHistory(text: String) {
        history.clear()
        runCatching { history.load(text) }
        learnedSinceSave = 0
        render()
    }

    /** Sends the learned words to [TextHost.saveHistory] if anything changed. Call when the keyboard hides. */
    fun flushHistory() {
        if (!history.dirty) return
        host.saveHistory(history.serialize())
        history.markSaved()
        learnedSinceSave = 0
    }

    /** A new text field got focus. */
    fun start(info: FieldInfo) {
        field = info
        composer.reset()
        shift = Shift.OFF
        pageId = if (info.digitsOnly) SYMBOLS_PAGE else LayoutRepository.MAIN
        if (info.secure || info.latinOnly) isKhmer = false
        cancelTouches()
        updateAutoShift()
        render()
    }

    /** The text or cursor changed outside the keyboard (the user tapped elsewhere in the text …). */
    fun textChanged() {
        updateAutoShift()
        render()
    }

    fun setMetrics(m: Metrics) {
        metrics = m
        relayout()
        version++
    }

    /** Height the keyboard needs for the current page with the current [Metrics]. */
    fun keyboardHeight(): Float {
        val m = metrics ?: return 0f
        return KeyGeometry.height(page.rows.size, m.rowHeight, m.stripHeight, m.bottomPadding)
    }

    // ------------------------------------------------------------------ state → drawing

    private fun layoutId() = if (isKhmer) settings.khmerLayoutId else settings.englishLayoutId

    private fun render() {
        val repo = BuiltIn.layouts
        val id = layoutId().takeIf { it in repo.ids } ?: if (isKhmer) BuiltIn.KHMER_LAYOUT else BuiltIn.ENGLISH_LAYOUT
        val digits = if (field.digitsOnly) DigitStyle.ARABIC else settings.digits
        page = runCatching { repo.page(id, pageId, settings.rowMode, digits) }
            .getOrElse { pageId = LayoutRepository.MAIN; repo.page(id, LayoutRepository.MAIN, settings.rowMode, digits) }
        shiftBehavior = repo.layout(id).shiftBehavior
        val before = before()
        coengPending = before.endsWith(Khmer.COENG)
        suggestions = computeSuggestions(before)
        relayout()
        version++
    }

    private fun relayout() {
        val m = metrics ?: return
        val side = m.sideInset
        boxes = KeyGeometry.layout(page, m.width - 2 * side, m.stripHeight, m.rowHeight, m.hGap, m.vGap)
            .map { if (side == 0f) it else it.shifted(side) }
    }

    private fun KeyBox.shifted(dx: Float) = copy(
        left = left + dx, right = right + dx,
        slotLeft = if (slotLeft == 0f) 0f else slotLeft + dx,
        slotRight = slotRight + dx,
    )

    /** The keys of the current page, positioned for the current [Metrics]. */
    fun cells(): List<KeyCell> {
        val pressed = pointers.values.filter { it.mode != Mode.CANCELLED }.map { it.box }.toSet()
        val shifted = shift != Shift.OFF
        return boxes.mapIndexed { i, b ->
            val k = b.key
            val style = when (k.type) {
                KeyType.CHAR -> KeyboardUi.STYLE_KEY
                KeyType.SPACE -> KeyboardUi.STYLE_SPACE
                else -> KeyboardUi.STYLE_FUNCTION
            }
            val label = mainLabel(k)
            val sub = if (k.type == KeyType.CHAR) KeyLabels.sub(k, shifted, shiftBehavior) else null
            val scale = if (codePoints(label) > 2 || style == KeyboardUi.STYLE_FUNCTION) 0.72f else 1f
            KeyCell(
                i, style, label, sub, b.left, b.top, b.right, b.bottom,
                pressed = b in pressed,
                active = k.type == KeyType.SHIFT && shift != Shift.OFF,
                labelScale = scale,
                accessibilityLabel = describe(k),
            )
        }
    }

    /** Suggestion strip, three slots left to right ("" = empty). The best one is in the middle. */
    fun stripLabels(): List<String> {
        val items = suggestions.take(3)
        val out = mutableListOf("", "", "")
        for ((slot, item) in stripOrder(items.size)) out[slot] = items[item]
        return out
    }

    /** Slot of the best suggestion, or -1. */
    fun stripBest(): Int = when (suggestions.size) { 0 -> -1; else -> 1 }

    private fun stripOrder(n: Int): List<Pair<Int, Int>> = when (n) {
        0 -> emptyList()
        1 -> listOf(1 to 0)
        2 -> listOf(0 to 1, 1 to 0)
        else -> listOf(0 to 1, 1 to 0, 2 to 2)
    }

    private fun mainLabel(k: KeySpec): String = when (k.type) {
        KeyType.CHAR -> KeyLabels.main(k, coengPending, shift != Shift.OFF, shiftBehavior)
        KeyType.SHIFT -> when (shift) { Shift.OFF -> "⇧"; Shift.ON -> "⬆"; Shift.LOCKED -> "⇪" }
        KeyType.ENTER -> field.enterLabel ?: k.label ?: "⏎"
        else -> k.label ?: ""
    }

    /** Key preview bubbles, the variants popup and the spacebar cursor hint. */
    fun overlays(): List<Overlay> {
        val m = metrics ?: return emptyList()
        val width = m.width
        val out = ArrayList<Overlay>()
        for (ptr in pointers.values) {
            val b = ptr.box
            when (ptr.mode) {
                Mode.TAP -> if (b.key.type == KeyType.CHAR) {
                    val shifted = shift != Shift.OFF
                    val label = if (ptr.subSelected) {
                        KeyLabels.swipeOutput(b.key, shifted, shiftBehavior)?.let(Khmer::keyLabel) ?: continue
                    } else mainLabel(b.key)
                    val w = b.width * 1.35f
                    val h = b.height * 1.25f
                    val left = (b.cx - w / 2).coerceIn(0f, max(0f, width - w))
                    val top = max(0f, b.top - h - 4f * m.unit)
                    out += Overlay(KeyboardUi.OVERLAY_BUBBLE, left, top, left + w, top + h, listOf(label), 0, ptr.subSelected)
                } else if (b.key.type == KeyType.BACKSPACE && ptr.wordSwipe) {
                    val w = b.width * 1.6f
                    val h = b.height * 1.1f
                    val left = (b.cx - w / 2).coerceIn(0f, max(0f, width - w))
                    val top = max(0f, b.top - h - 4f * m.unit)
                    out += Overlay(KeyboardUi.OVERLAY_BUBBLE, left, top, left + w, top + h, listOf(KeyboardUi.WORD_SWIPE_LABEL), 0, true)
                }
                Mode.VARIANTS -> out += Overlay(
                    KeyboardUi.OVERLAY_VARIANTS, ptr.popLeft, ptr.popTop, ptr.popLeft + ptr.cellW * ptr.variants.size, ptr.popBottom,
                    ptr.variantLabels, ptr.variantIndex, false,
                )
                Mode.CURSOR -> out += Overlay(KeyboardUi.OVERLAY_CURSOR, b.left, b.top, b.right, b.bottom, listOf("◀  ▶"), 0, false)
                else -> Unit
            }
        }
        return out
    }

    // ------------------------------------------------------------------ learning / suggestions

    private fun canLearn() = settings.learnWords && !field.secure && !field.noLearning && !field.latinOnly && !field.digitsOnly

    private fun learnCurrentWord(before: String = before()) {
        if (!canLearn()) return
        val w = WordHistory.currentWord(before)
        if (w.isEmpty()) return
        learnWord(w, WordHistory.previousWord(before))
    }

    private fun learnWord(word: String, previous: String?) {
        history.learn(word)
        if (previous != null) history.learnPair(previous, word)
        if (++learnedSinceSave >= SAVE_EVERY) flushHistory()
    }

    private fun computeSuggestions(before: String): List<String> {
        if (field.secure || pageId != LayoutRepository.MAIN && pageId != SPECIAL_PAGE) return emptyList()
        val current = WordHistory.currentWord(before)
        val previous = WordHistory.previousWord(before)
        val words = suggester.suggest(current, 3, isKhmer, previous)
        val emoji = if (settings.suggestEmoji) EmojiMap.builtIn.suggest(current, previous, 3) else emptyList()
        return EmojiMap.merge(words, emoji, 3)
    }

    /** The user cleared their learned words in the app. */
    fun clearLearnedWords() {
        history.clear()
        learnedSinceSave = 0
        render()
    }

    fun forgetLearnedWord(word: String) {
        history.forget(word)
        flushHistory()
        render()
    }

    // ------------------------------------------------------------------ editing

    private fun before(): String = runCatching { host.textBeforeCursor() }.getOrDefault("").takeLast(CONTEXT_CHARS)

    private fun apply(r: EditResult, nativeDelete: Boolean = false) {
        when (r) {
            is EditResult.Apply -> if (r.deleteBefore > 0 || r.insert.isNotEmpty()) host.replace(r.deleteBefore, r.insert)
            is EditResult.Rejected -> feedback(KeyboardUi.FEEDBACK_REJECT)
            EditResult.Native -> if (nativeDelete) host.deleteBackward()
        }
    }

    private fun feedback(kind: Int) = host.feedback(kind, settings.haptics, settings.sounds)

    fun onText(text: String) {
        if (host.hasSelection()) host.deleteSelection()
        val b = before()
        // punctuation, digits, emoji … end the word before them
        if (text.isNotEmpty() && !WordHistory.isWordChar(text[0])) learnCurrentWord(b)
        apply(composer.onText(b, text))
        if (shift == Shift.ON) shift = Shift.OFF
        updateAutoShift()
        render()
    }

    fun onBackspace() {
        if (host.hasSelection()) { host.deleteSelection(); render(); return }
        apply(composer.onBackspace(before()), nativeDelete = true)
        updateAutoShift()
        render()
    }

    fun onDeleteWord() {
        if (host.hasSelection()) { host.deleteSelection(); render(); return }
        apply(composer.onDeleteWord(before()), nativeDelete = true)
        updateAutoShift()
        render()
    }

    fun onSpace() {
        val b = before()
        learnCurrentWord(b)
        val khmerSpace = isKhmer && (pageId == LayoutRepository.MAIN || pageId == SPECIAL_PAGE)
        apply(if (khmerSpace) composer.onKhmerSpace(b) else composer.onSpace(b))
        updateAutoShift()
        render()
    }

    fun onZwsp() {
        val b = before()
        learnCurrentWord(b)
        apply(composer.onZwsp(b))
        render()
    }

    fun onEnter() {
        learnCurrentWord()
        composer.reset()
        host.enter()
        updateAutoShift()
        render()
    }

    private fun onShift(now: Long) {
        shift = when (shift) {
            Shift.OFF -> Shift.ON
            Shift.ON -> if (now - lastShiftTap < DOUBLE_TAP_MS) Shift.LOCKED else Shift.OFF
            Shift.LOCKED -> Shift.OFF
        }
        lastShiftTap = now
        render()
    }

    fun onPage(target: String) {
        pageId = target
        shift = Shift.OFF
        render()
    }

    fun onLanguageSwitch() {
        if (field.secure || field.latinOnly) return
        isKhmer = !isKhmer
        pageId = LayoutRepository.MAIN
        shift = Shift.OFF
        composer.reset()
        updateAutoShift()
        render()
    }

    private fun onRowModeToggle() {
        settings = settings.copy(rowMode = if (settings.rowMode == RowMode.FOUR_ROW) RowMode.FIVE_ROW else RowMode.FOUR_ROW)
        host.saveSettings(settings.toJson())
        render()
    }

    private fun onCursorMove(steps: Int) {
        composer.reset()
        host.moveCursor(steps)
    }

    /** Taps the suggestion at [index] (0 = best). Words replace the partial word; emoji are added after it. */
    fun onSuggestion(index: Int) {
        val word = suggestions.getOrNull(index) ?: return
        if (EmojiMap.isEmoji(word)) { onText(word); return }
        val b = before()
        val partial = WordHistory.currentWord(b)
        val previous = WordHistory.previousWord(b)
        host.replace(partial.length, word + if (WordHistory.isKhmerWord(word)) Khmer.ZWSP else ' ')
        composer.reset()
        if (canLearn()) learnWord(word, previous)
        if (shift == Shift.ON) shift = Shift.OFF
        updateAutoShift()
        render()
    }

    /** English only: capital letter where the field asks for one. */
    private fun updateAutoShift() {
        if (isKhmer || shift == Shift.LOCKED) return
        shift = if (AutoCaps.shouldCapitalize(before(), field.autoCaps)) Shift.ON else Shift.OFF
    }

    // ------------------------------------------------------------------ touch

    private enum class Shift { OFF, ON, LOCKED }
    private enum class Mode { TAP, VARIANTS, CURSOR, REPEAT, CANCELLED }

    private class Pointer(val id: Long, val box: KeyBox, val downX: Float, val downY: Float, val downTime: Long) {
        var mode = Mode.TAP
        var x = downX
        var y = downY
        var subSelected = false
        var spaceSwipe = false
        var wordSwipe = false
        var variants: List<String> = emptyList()
        var variantLabels: List<String> = emptyList()
        var variantIndex = 0
        var popLeft = 0f
        var popTop = 0f
        var popBottom = 0f
        var cellW = 0f
        var cursorAnchor = downX
        /** When the long-press fires (-1 = never). */
        var longPressAt = -1L
        /** Backspace hold: when the next word is deleted (-1 = not repeating). */
        var repeatAt = -1L
    }

    private val pointers = LinkedHashMap<Long, Pointer>()
    private var twoFingerCandidate = false
    private var stripSlot = -1

    private fun unit() = metrics?.unit ?: 1f

    fun touchDown(id: Long, x: Float, y: Float, time: Long) {
        val m = metrics ?: return
        if (y < m.stripHeight && pointers.isEmpty()) {
            stripSlot = (x / (m.width / 3f)).toInt().coerceIn(0, 2)
            return
        }
        val box = KeyGeometry.hit(boxes, x, y) ?: return
        if (pointers.isNotEmpty()) {
            val first = pointers.values.first()
            if (pointers.size == 1 && first.mode == Mode.TAP && time - first.downTime < TWO_FINGER_WINDOW_MS && settings.twoFingerRowSwitch) {
                twoFingerCandidate = true
            } else {
                // Fast typing (roll-over): the earlier key is committed as soon as the next one goes down.
                for (p in pointers.values.toList()) if (p.mode == Mode.TAP) { finish(p, time); pointers.remove(p.id) }
            }
        }
        val p = Pointer(id, box, x, y, time)
        pointers[id] = p
        keyFeedback(box.key)
        p.longPressAt = time + if (box.key.type == KeyType.BACKSPACE) BACKSPACE_DELAY_MS else settings.longPressMs.toLong()
        version++
    }

    fun touchMove(id: Long, x: Float, y: Float, time: Long) {
        val p = pointers[id] ?: return
        p.x = x
        p.y = y
        move(p)
        if (twoFingerCandidate) checkTwoFinger()
        tick(time)
        version++
    }

    fun touchUp(id: Long, x: Float, y: Float, time: Long) {
        val m = metrics ?: return
        if (stripSlot >= 0 && pointers.isEmpty()) {
            val slot = (x / (m.width / 3f)).toInt().coerceIn(0, 2)
            if (slot == stripSlot && y < m.stripHeight + 8f * m.unit) {
                val item = stripOrder(min(3, suggestions.size)).firstOrNull { it.first == slot }?.second
                if (item != null) { feedback(KeyboardUi.FEEDBACK_SELECT); onSuggestion(item) }
            }
            stripSlot = -1
            return
        }
        val p = pointers[id] ?: return
        p.x = x
        p.y = y
        move(p)
        pointers.remove(id)
        finish(p, time)
        if (pointers.isEmpty()) twoFingerCandidate = false
        version++
    }

    fun touchCancel() {
        cancelTouches()
        version++
    }

    private fun cancelTouches() {
        pointers.clear()
        twoFingerCandidate = false
        stripSlot = -1
    }

    /** Runs long-presses and backspace repeats that are due. Call at [nextTimerAt]. */
    fun tick(time: Long) {
        for (p in pointers.values.toList()) {
            if (pointers[p.id] !== p) continue
            if (p.mode == Mode.TAP && p.longPressAt in 0..time) {
                p.longPressAt = -1
                onLongPress(p, time)
                version++
            }
            if (p.mode == Mode.REPEAT && p.repeatAt in 0..time) {
                // still holding: keep deleting word by word, slow enough to stop at the right place
                keyFeedback(p.box.key)
                onDeleteWord()
                p.repeatAt = time + WORD_REPEAT_MS
            }
        }
    }

    /** Time (same clock as the touch times) of the next long-press or repeat, or -1 if none is pending. */
    fun nextTimerAt(): Long {
        var next = Long.MAX_VALUE
        for (p in pointers.values) {
            if (p.mode == Mode.TAP && p.longPressAt >= 0) next = min(next, p.longPressAt)
            if (p.mode == Mode.REPEAT && p.repeatAt >= 0) next = min(next, p.repeatAt)
        }
        return if (next == Long.MAX_VALUE) -1 else next
    }

    private fun move(p: Pointer) {
        val dx = p.x - p.downX
        val dy = p.y - p.downY
        val th = settings.swipeThreshold * unit()
        when (p.mode) {
            Mode.TAP -> {
                if (hypot(dx, dy) > (metrics?.touchSlop ?: 8f)) p.longPressAt = -1
                when (p.box.key.type) {
                    KeyType.SPACE -> if (settings.spacebarLanguageSwipe && abs(dx) > th * 3 && abs(dx) > abs(dy) * 2) p.spaceSwipe = true
                    // follows the finger: sliding back before release cancels it (plain backspace again)
                    KeyType.BACKSPACE -> p.wordSwipe = dx < -th && abs(dx) > abs(dy) * 1.5f
                    KeyType.CHAR -> {
                        val canSwipe = KeyLabels.swipeOutput(p.box.key, shift != Shift.OFF, shiftBehavior) != null
                        p.subSelected = canSwipe && dy > th && dy > abs(dx)
                    }
                    else -> Unit
                }
            }
            Mode.VARIANTS -> p.variantIndex = ((p.x - p.popLeft) / p.cellW).toInt().coerceIn(0, p.variants.lastIndex)
            Mode.CURSOR -> {
                val step = 10f * unit()
                val n = ((p.x - p.cursorAnchor) / step).toInt()
                if (n != 0) { onCursorMove(n); p.cursorAnchor += n * step }
            }
            else -> Unit
        }
    }

    private fun checkTwoFinger() {
        if (pointers.size != 2) return
        val (a, b) = pointers.values.toList()
        val need = settings.swipeThreshold * unit() * 2.5f
        val dyA = a.y - a.downY
        val dyB = b.y - b.downY
        if (abs(dyA) > need && abs(dyB) > need && sign(dyA) == sign(dyB) && abs(dyA) > abs(a.x - a.downX)) {
            for (p in pointers.values) { p.mode = Mode.CANCELLED; p.longPressAt = -1 }
            twoFingerCandidate = false
            onRowModeToggle()
        }
    }

    private fun finish(p: Pointer, time: Long) {
        when (p.mode) {
            Mode.TAP -> commit(p.box.key, p.subSelected, p.spaceSwipe, p.wordSwipe, time)
            Mode.VARIANTS -> p.variants.getOrNull(p.variantIndex)?.let(::onText)
            else -> Unit
        }
        p.mode = Mode.CANCELLED
    }

    private fun commit(key: KeySpec, sub: Boolean, spaceSwipe: Boolean, wordSwipe: Boolean, time: Long) {
        when (key.type) {
            KeyType.CHAR -> {
                val shifted = shift != Shift.OFF
                val out = (if (sub) KeyLabels.swipeOutput(key, shifted, shiftBehavior) else null)
                    ?: KeyLabels.output(key, shifted, shiftBehavior)
                onText(out)
            }
            KeyType.SPACE -> if (spaceSwipe) onLanguageSwitch() else onSpace()
            KeyType.BACKSPACE -> if (wordSwipe) onDeleteWord() else onBackspace()
            KeyType.ZWSP -> onZwsp()
            KeyType.ENTER -> onEnter()
            KeyType.SHIFT -> onShift(time)
            KeyType.PAGE -> onPage(key.target ?: LayoutRepository.MAIN)
            KeyType.LANGUAGE -> onLanguageSwitch()
            KeyType.EMOJI -> onPage(EMOJI_PAGE)
        }
    }

    private fun onLongPress(p: Pointer, time: Long) {
        if (p.mode != Mode.TAP) return
        val m = metrics ?: return
        when (p.box.key.type) {
            KeyType.CHAR -> {
                val k = p.box.key
                val shifted = shift != Shift.OFF
                val entries = buildList {
                    add(KeyLabels.output(k, shifted, shiftBehavior) to KeyLabels.main(k, false, shifted, shiftBehavior))
                    KeyLabels.swipeOutput(k, shifted, shiftBehavior)?.let { add(it to Khmer.keyLabel(it)) }
                    k.variants.forEach { add(it.text to KeyLabels.variant(it)) }
                }.distinctBy { it.first }
                if (entries.size < 2) return
                p.variants = entries.map { it.first }
                p.variantLabels = entries.map { it.second }
                var cellW = p.box.width
                if (cellW * entries.size > m.width) cellW = m.width / entries.size.toFloat()
                p.cellW = cellW
                val w = cellW * entries.size
                p.popLeft = (p.box.cx - w / 2).coerceIn(0f, max(0f, m.width - w))
                p.popTop = max(0f, p.box.top - p.box.height - 6f * m.unit)
                p.popBottom = p.popTop + p.box.height
                p.variantIndex = ((p.x - p.popLeft) / cellW).toInt().coerceIn(0, entries.lastIndex)
                p.mode = Mode.VARIANTS
                keyFeedback(k)
            }
            KeyType.SPACE -> if (settings.spacebarCursor && !p.spaceSwipe) p.mode = Mode.CURSOR
            KeyType.BACKSPACE -> {
                // long-press: delete the whole word before the cursor, then word by word while held
                p.mode = Mode.REPEAT
                keyFeedback(p.box.key)
                onDeleteWord()
                p.repeatAt = time + WORD_REPEAT_MS
            }
            KeyType.LANGUAGE -> { p.mode = Mode.CANCELLED; host.advanceToNextKeyboard() }
            else -> Unit
        }
    }

    private fun keyFeedback(k: KeySpec) = feedback(
        when (k.type) {
            KeyType.BACKSPACE -> KeyboardUi.FEEDBACK_DELETE
            KeyType.SPACE, KeyType.ZWSP -> KeyboardUi.FEEDBACK_SPACE
            KeyType.ENTER -> KeyboardUi.FEEDBACK_RETURN
            else -> KeyboardUi.FEEDBACK_KEY
        }
    )

    // ------------------------------------------------------------------ accessibility (VoiceOver)

    /** Types key [index] of [cells] (VoiceOver double-tap). */
    fun activateKey(index: Int) {
        val b = boxes.getOrNull(index) ?: return
        commit(b.key, sub = false, spaceSwipe = false, wordSwipe = false, time = 0)
    }

    private fun describe(k: KeySpec): String {
        k.a11y?.let { return it.get(uiLanguage) }
        val main = if (k.type == KeyType.CHAR) KeyLabels.output(k, shift != Shift.OFF, shiftBehavior) else k.label ?: ""
        val sub = k.sub
        val swipe = if (uiLanguage.startsWith("km")) "អូសចុះ" else "swipe down"
        return if (k.type == KeyType.CHAR && sub != null) "$main, $swipe $sub" else main
    }

    private fun codePoints(s: String): Int {
        var n = 0
        var i = 0
        while (i < s.length) { if (s[i].isHighSurrogate() && i + 1 < s.length && s[i + 1].isLowSurrogate()) i++; i++; n++ }
        return n
    }

    companion object {
        const val EMOJI_PAGE = "emoji"
        const val SYMBOLS_PAGE = "symbols"
        const val SPECIAL_PAGE = "special"
        private const val CONTEXT_CHARS = 64
        private const val DOUBLE_TAP_MS = 300L
        private const val SAVE_EVERY = 20
        private const val WORD_REPEAT_MS = 350L
        private const val BACKSPACE_DELAY_MS = 400L
        private const val TWO_FINGER_WINDOW_MS = 120L
    }
}

/** Sentence-start capitals for English, from the text before the cursor. */
object AutoCaps {
    fun shouldCapitalize(before: String, mode: Int): Boolean = when (mode) {
        KeyboardUi.CAPS_NONE -> false
        KeyboardUi.CAPS_ALL -> true
        KeyboardUi.CAPS_WORDS -> before.isEmpty() || before.last().isWhitespace()
        else -> {
            val t = before.trimEnd { it == ' ' || it == ' ' || it == '\t' }
            when {
                t.isEmpty() || t.last() == '\n' -> true
                t.length == before.length -> false // still inside a word
                else -> t.last() in ".!?។៕"
            }
        }
    }
}
