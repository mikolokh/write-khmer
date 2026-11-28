package org.khmerkb.android.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityManager
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper
import org.khmerkb.core.layout.KeyBox
import org.khmerkb.core.layout.KeyGeometry
import org.khmerkb.core.layout.KeyLabels
import org.khmerkb.core.layout.KeySpec
import org.khmerkb.core.layout.KeyType
import org.khmerkb.core.layout.KeyboardPage
import org.khmerkb.core.layout.LayoutRepository
import org.khmerkb.core.layout.ShiftBehavior
import org.khmerkb.core.settings.KeyboardSettings
import org.khmerkb.core.theme.BackgroundType
import org.khmerkb.core.theme.PressAnimation
import org.khmerkb.core.theme.Theme
import org.khmerkb.core.unicode.Khmer
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin

enum class ShiftState { OFF, ON, LOCKED }

/**
 * The keyboard surface: draws keys with Canvas (no view per key, so cold start and per-key latency stay low)
 * and turns touches into key events.
 *
 * Gestures: tap = main, swipe down = sub (live preview bubble), long-press = variants popup,
 * spacebar swipe = language switch, spacebar long-press = cursor, two-finger vertical swipe = 4/5-row toggle,
 * backspace hold = delete the word before the cursor, then word by word while held;
 * backspace swipe left = delete the word before the cursor on release.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class KeyboardView(context: Context, private val listener: Listener) : View(context) {

    interface Listener {
        fun onKeyDown(key: KeySpec)
        fun onText(text: String)
        fun onBackspace()
        fun onDeleteWord()
        fun onSpace()
        fun onZwsp()
        fun onEnter()
        fun onShift()
        fun onPage(target: String)
        fun onLanguageSwitch()
        fun onShowImePicker()
        fun onRowModeToggle()
        fun onCursorMove(steps: Int)
        fun onSuggestion(index: Int)
    }

    data class State(
        val page: KeyboardPage,
        val shiftBehavior: ShiftBehavior,
        val shift: ShiftState,
        val coengPending: Boolean,
        val enterLabel: String?,
        val suggestions: List<String>,
        val theme: Theme,
        val settings: KeyboardSettings,
    )

    private var state: State? = null
    private var palette: ThemePalette? = null
    private var boxes: List<KeyBox> = emptyList()
    private val settings get() = state?.settings ?: KeyboardSettings()

    // ------------------------------------------------------------------ metrics
    private val density = resources.displayMetrics.density
    /** px per sp (respects the user's font size; keys are additionally capped by key height). */
    private val scaledDensity get() = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 1f, resources.displayMetrics)
    private fun dp(v: Float) = v * density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val stripHeight get() = dp(40f)
    private val bottomPadding get() = dp(4f)
    private val rowHeight: Float
        get() {
            val cfg = resources.configuration
            return when {
                cfg.smallestScreenWidthDp >= 600 -> dp(if (cfg.orientation == Configuration.ORIENTATION_LANDSCAPE) 56f else 64f)
                cfg.orientation == Configuration.ORIENTATION_LANDSCAPE -> dp(42f)
                else -> dp(54f)
            }
        }
    private val isTablet get() = resources.configuration.smallestScreenWidthDp >= 600

    // ------------------------------------------------------------------ paints
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rect = RectF()
    private var backgroundShader: Shader? = null
    private var backgroundBitmap: Bitmap? = null
    private var backgroundBitmapFor: String? = null

    init {
        isHapticFeedbackEnabled = true
    }

    fun setState(s: State) {
        val old = state
        state = s
        if (old?.theme != s.theme || old.settings.keyFont != s.settings.keyFont) {
            palette = ThemePalette(s.theme, s.settings.keyFont)
            backgroundShader = null
        }
        if (old?.page?.rows?.size != s.page.rows.size) requestLayout()
        relayout()
        invalidate()
        a11y.invalidateRoot()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val rows = state?.page?.rows?.size ?: 4
        setMeasuredDimension(w, KeyGeometry.height(rows, rowHeight, stripHeight, bottomPadding).toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        backgroundShader = null
        relayout()
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        requestLayout()
    }

    private fun relayout() {
        val s = state ?: return
        val side = if (isTablet) dp(8f) else 0f
        boxes = KeyGeometry.layout(s.page, width - 2 * side, stripHeight, rowHeight, dp(if (isTablet) 8f else 5f), dp(8f))
            .map { if (side == 0f) it else it.shift(side) }
    }

    private fun KeyBox.shift(dx: Float) = copy(
        left = left + dx, right = right + dx,
        slotLeft = if (slotLeft == 0f) 0f else slotLeft + dx,
        slotRight = slotRight + dx,
    )

    // ------------------------------------------------------------------ drawing

    override fun onDraw(canvas: Canvas) {
        val s = state ?: return
        val p = palette ?: return
        drawBackground(canvas, s.theme, p)
        drawStrip(canvas, s, p)
        val pressed = pointers.values.filter { it.mode != Mode.CANCELLED }.map { it.box }.toSet()
        for (b in boxes) drawKey(canvas, b, s, p, b in pressed)
        for (ptr in pointers.values) drawOverlay(canvas, ptr, s, p)
    }

    private fun drawBackground(c: Canvas, theme: Theme, p: ThemePalette) {
        c.drawColor(p.background)
        val bg = theme.background
        when (bg.type) {
            BackgroundType.SOLID -> Unit
            BackgroundType.GRADIENT -> if (p.gradient.size >= 2) {
                val shader = backgroundShader ?: run {
                    val a = Math.toRadians(bg.angle.toDouble())
                    val dx = (cos(a) * width / 2).toFloat()
                    val dy = (sin(a) * height / 2).toFloat()
                    LinearGradient(width / 2f - dx, height / 2f - dy, width / 2f + dx, height / 2f + dy, p.gradient, null, Shader.TileMode.CLAMP)
                }.also { backgroundShader = it }
                fill.shader = shader
                c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
                fill.shader = null
            }
            BackgroundType.IMAGE -> {
                loadBackground(bg.image, bg.blur)?.let { bmp ->
                    // centre-crop
                    val scale = max(width / bmp.width.toFloat(), height / bmp.height.toFloat())
                    val w = bmp.width * scale
                    val h = bmp.height * scale
                    rect.set((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2)
                    fill.isFilterBitmap = true
                    c.drawBitmap(bmp, null, rect, fill)
                }
                if (bg.dim > 0f) c.drawColor(android.graphics.Color.argb((bg.dim * 255).toInt(), 0, 0, 0))
            }
        }
    }

    /** Photos live in files/themes/images. Blur = draw a down-scaled copy with filtering (cheap and smooth). */
    private fun loadBackground(name: String?, blur: Float): Bitmap? {
        if (name == null) return null
        val keyStr = "$name@$blur"
        if (backgroundBitmapFor == keyStr) return backgroundBitmap
        backgroundBitmapFor = keyStr
        val file = File(context.filesDir, "themes/images/$name")
        backgroundBitmap = runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            val bmp = BitmapFactory.decodeFile(file.path, opts) ?: return@runCatching null
            if (blur <= 0f) bmp else {
                val f = 1f + blur / 2f
                Bitmap.createScaledBitmap(bmp, max(1, (bmp.width / f).toInt()), max(1, (bmp.height / f).toInt()), true)
            }
        }.getOrNull()
        return backgroundBitmap
    }

    private fun drawStrip(c: Canvas, s: State, p: ThemePalette) {
        fill.color = p.stripBackground
        c.drawRect(0f, 0f, width.toFloat(), stripHeight, fill)
        val items = s.suggestions.take(3)
        if (items.isEmpty()) return
        val slot = width / 3f
        text.typeface = p.typeface
        text.textSize = 17f * scaledDensity
        // Best suggestion in the middle, like most keyboards.
        val order = when (items.size) { 1 -> listOf(1 to 0); 2 -> listOf(0 to 1, 1 to 0); else -> listOf(0 to 1, 1 to 0, 2 to 2) }
        for ((slotIdx, itemIdx) in order) {
            val cx = slot * slotIdx + slot / 2
            text.color = if (itemIdx == 0) p.stripHighlight else p.stripText
            text.isFakeBoldText = itemIdx == 0
            drawCentered(c, ellipsize(items[itemIdx], slot - dp(12f)), cx, stripHeight / 2)
        }
        text.isFakeBoldText = false
    }

    private fun drawKey(c: Canvas, b: KeyBox, s: State, p: ThemePalette, pressed: Boolean) {
        val k = b.key
        val isFunction = k.type != KeyType.CHAR && k.type != KeyType.SPACE
        val th = s.theme.key
        rect.set(b.left, b.top, b.right, b.bottom)
        if (pressed && s.theme.pressAnimation == PressAnimation.SCALE) rect.inset(b.width * 0.03f, b.height * 0.03f)
        val radius = dp(th.cornerRadius)

        if ((p.shadow ushr 24) != 0 && th.shadowOffsetY != 0f) {
            fill.color = p.shadow
            rect.offset(0f, dp(th.shadowOffsetY))
            c.drawRoundRect(rect, radius, radius, fill)
            rect.offset(0f, -dp(th.shadowOffsetY))
        }
        val shiftActive = k.type == KeyType.SHIFT && s.shift != ShiftState.OFF
        val isSpace = k.type == KeyType.SPACE
        fill.color = when {
            isSpace -> if (pressed) p.spaceKeyPressed else p.spaceKey
            pressed || shiftActive -> if (isFunction) p.functionKeyPressed else p.keyPressed
            isFunction -> p.functionKey
            else -> p.key
        }
        c.drawRoundRect(rect, radius, radius, fill)
        if (pressed && s.theme.pressAnimation == PressAnimation.RIPPLE) {
            fill.color = (p.main and 0x00FFFFFF) or 0x22000000
            c.drawCircle(b.cx, b.cy, min(b.width, b.height) * 0.45f, fill)
        }
        if (th.borderWidth > 0f || (pressed && s.theme.pressAnimation == PressAnimation.GLOW)) {
            stroke.strokeWidth = dp(if (pressed && s.theme.pressAnimation == PressAnimation.GLOW) max(2f, th.borderWidth) else th.borderWidth)
            stroke.color = if (pressed && s.theme.pressAnimation == PressAnimation.GLOW) p.main else p.border
            c.drawRoundRect(rect, radius, radius, stroke)
        }

        // Labels
        val shifted = s.shift != ShiftState.OFF
        val main = mainLabel(k, s)
        text.typeface = p.typeface
        text.color = if (isSpace) p.spaceLabel else p.main
        val maxMain = min(s.theme.label.mainSize * scaledDensity * (if (isTablet) 1.15f else 1f), b.height * 0.5f)
        text.textSize = if (main.codePointCount(0, main.length) > 2 || isFunction) maxMain * 0.72f else maxMain
        fitWidth(main, b.width * 0.86f)
        val sub = if (k.type == KeyType.CHAR) KeyLabels.sub(k, shifted, s.shiftBehavior) else null
        // Main letter in the middle (nudged up a little when a sub letter sits below it).
        drawCentered(c, main, b.cx, b.cy - if (sub != null) b.height * 0.08f else 0f)

        if (sub != null) {
            text.color = p.sub
            text.textSize = min(s.theme.label.subSize * scaledDensity, b.height * 0.26f)
            fitWidth(sub, b.width * 0.7f)
            drawCentered(c, sub, b.cx, b.bottom - b.height * 0.18f)
        }
    }

    private fun mainLabel(k: KeySpec, s: State): String = when (k.type) {
        KeyType.CHAR -> KeyLabels.main(k, s.coengPending, s.shift != ShiftState.OFF, s.shiftBehavior)
        KeyType.SHIFT -> when (s.shift) { ShiftState.OFF -> "⇧"; ShiftState.ON -> "⬆"; ShiftState.LOCKED -> "⇪" }
        KeyType.ENTER -> s.enterLabel ?: k.label ?: "⏎"
        else -> k.label ?: ""
    }

    private fun drawOverlay(c: Canvas, ptr: Pointer, s: State, p: ThemePalette) {
        val b = ptr.box
        when (ptr.mode) {
            Mode.TAP -> if (b.key.type == KeyType.CHAR) {
                val shifted = s.shift != ShiftState.OFF
                val label = if (ptr.subSelected) {
                    KeyLabels.swipeOutput(b.key, shifted, s.shiftBehavior)?.let(Khmer::keyLabel) ?: return
                } else mainLabel(b.key, s)
                val w = b.width * 1.35f
                val h = b.height * 1.25f
                val left = (b.cx - w / 2).coerceIn(0f, width - w)
                val top = max(0f, b.top - h - dp(4f))
                bubble(c, p, RectF(left, top, left + w, top + h), label, highlighted = ptr.subSelected)
            } else if (b.key.type == KeyType.BACKSPACE && ptr.wordSwipe) {
                // preview: releasing now deletes a whole word
                val w = b.width * 1.6f
                val h = b.height * 1.1f
                val left = (b.cx - w / 2).coerceIn(0f, width - w)
                val top = max(0f, b.top - h - dp(4f))
                bubble(c, p, RectF(left, top, left + w, top + h), WORD_SWIPE_LABEL, highlighted = true)
            }
            Mode.VARIANTS -> {
                val r = ptr.popup
                fill.color = p.popupBackground
                c.drawRoundRect(r, dp(10f), dp(10f), fill)
                ptr.variantLabels.forEachIndexed { i, label ->
                    val cell = RectF(r.left + i * ptr.cellW, r.top, r.left + (i + 1) * ptr.cellW, r.bottom)
                    if (i == ptr.variantIndex) {
                        fill.color = p.popupText
                        c.drawRoundRect(cell, dp(8f), dp(8f), fill)
                    }
                    text.color = if (i == ptr.variantIndex) p.popupBackground else p.popupText
                    text.typeface = p.typeface
                    text.textSize = min(s.theme.label.mainSize * scaledDensity, cell.height() * 0.5f)
                    fitWidth(label, ptr.cellW * 0.9f)
                    drawCentered(c, label, cell.centerX(), cell.centerY())
                }
            }
            Mode.CURSOR -> {
                text.color = p.spaceLabel // drawn on the spacebar
                text.textSize = 16f * scaledDensity
                drawCentered(c, "◀  ▶", b.cx, b.cy)
            }
            else -> Unit
        }
    }

    private fun bubble(c: Canvas, p: ThemePalette, r: RectF, label: String, highlighted: Boolean) {
        fill.color = p.popupBackground
        c.drawRoundRect(r, dp(10f), dp(10f), fill)
        if (highlighted) {
            stroke.color = p.popupText
            stroke.strokeWidth = dp(2f)
            c.drawRoundRect(r, dp(10f), dp(10f), stroke)
        }
        text.color = p.popupText
        text.textSize = r.height() * 0.5f
        fitWidth(label, r.width() * 0.9f)
        drawCentered(c, label, r.centerX(), r.centerY())
    }

    private val bounds = Rect()
    private fun drawCentered(c: Canvas, s: String, cx: Float, cy: Float) {
        val fm = text.fontMetrics
        c.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2, text)
    }

    private fun fitWidth(s: String, maxW: Float) {
        var w = text.measureText(s)
        while (w > maxW && text.textSize > 8f * density) {
            text.textSize *= 0.9f
            w = text.measureText(s)
        }
    }

    private fun ellipsize(s: String, maxW: Float): String {
        if (text.measureText(s) <= maxW) return s
        var t = s
        while (t.isNotEmpty() && text.measureText("$t…") > maxW) t = t.dropLast(1)
        return "$t…"
    }

    // ------------------------------------------------------------------ touch

    private enum class Mode { TAP, VARIANTS, CURSOR, REPEAT, CANCELLED }

    private inner class Pointer(val id: Int, val box: KeyBox, val downX: Float, val downY: Float, val downTime: Long) {
        var mode = Mode.TAP
        var x = downX
        var y = downY
        var subSelected = false
        var spaceSwipe = false
        /** Backspace swiped left: releasing deletes the word before the cursor. */
        var wordSwipe = false
        var variants: List<String> = emptyList()
        var variantLabels: List<String> = emptyList()
        var variantIndex = 0
        var popup = RectF()
        var cellW = 0f
        var cursorAnchor = downX
        val longPress = Runnable { onLongPress(this) }
        val repeat: Runnable = object : Runnable {
            override fun run() {
                if (mode == Mode.REPEAT && pointers[id] === this@Pointer) {
                    // still holding: keep deleting word by word, slow enough to stop at the right place
                    listener.onKeyDown(box.key)
                    listener.onDeleteWord()
                    postDelayed(this, WORD_REPEAT_MS)
                }
            }
        }
    }

    private val pointers = LinkedHashMap<Int, Pointer>()
    private var twoFingerCandidate = false
    private var stripIndex = -1

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> down(e)
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val p = pointers[e.getPointerId(i)] ?: continue
                    p.x = e.getX(i); p.y = e.getY(i)
                    move(p)
                }
                if (twoFingerCandidate) checkTwoFinger()
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> up(e)
            MotionEvent.ACTION_CANCEL -> {
                pointers.values.forEach { removeCallbacks(it.longPress); removeCallbacks(it.repeat) }
                pointers.clear()
                twoFingerCandidate = false
                stripIndex = -1
                invalidate()
            }
        }
        return true
    }

    private fun down(e: MotionEvent) {
        val i = e.actionIndex
        val x = e.getX(i)
        val y = e.getY(i)
        if (y < stripHeight && pointers.isEmpty()) {
            stripIndex = (x / (width / 3f)).toInt().coerceIn(0, 2)
            return
        }
        val box = KeyGeometry.hit(boxes, x, y) ?: return
        if (pointers.isNotEmpty()) {
            val first = pointers.values.first()
            if (pointers.size == 1 && first.mode == Mode.TAP && e.eventTime - first.downTime < TWO_FINGER_WINDOW_MS && settings.twoFingerRowSwitch) {
                twoFingerCandidate = true
            } else {
                // Fast typing (roll-over): the earlier key is committed as soon as the next one goes down.
                for (p in pointers.values.toList()) if (p.mode == Mode.TAP) { removeCallbacks(p.longPress); finish(p); pointers.remove(p.id) }
            }
        }
        val p = Pointer(e.getPointerId(i), box, x, y, e.eventTime)
        pointers[p.id] = p
        listener.onKeyDown(box.key)
        val delay = if (box.key.type == KeyType.BACKSPACE) BACKSPACE_DELAY_MS else settings.longPressMs.toLong()
        postDelayed(p.longPress, delay)
        invalidate()
    }

    private fun move(p: Pointer) {
        val dx = p.x - p.downX
        val dy = p.y - p.downY
        val th = dp(settings.swipeThreshold)
        when (p.mode) {
            Mode.TAP -> {
                if (hypot(dx, dy) > touchSlop) removeCallbacks(p.longPress)
                when (p.box.key.type) {
                    KeyType.SPACE -> if (settings.spacebarLanguageSwipe && abs(dx) > th * 3 && abs(dx) > abs(dy) * 2) p.spaceSwipe = true
                    // follows the finger: sliding back before release cancels it (plain backspace again)
                    KeyType.BACKSPACE -> p.wordSwipe = dx < -th && abs(dx) > abs(dy) * 1.5f
                    KeyType.CHAR -> {
                        val s = state ?: return
                        val canSwipe = KeyLabels.swipeOutput(p.box.key, s.shift != ShiftState.OFF, s.shiftBehavior) != null
                        p.subSelected = canSwipe && dy > th && dy > abs(dx)
                    }
                    else -> Unit
                }
            }
            Mode.VARIANTS -> p.variantIndex = ((p.x - p.popup.left) / p.cellW).toInt().coerceIn(0, p.variants.lastIndex)
            Mode.CURSOR -> {
                val step = dp(10f)
                val n = ((p.x - p.cursorAnchor) / step).toInt()
                if (n != 0) { listener.onCursorMove(n); p.cursorAnchor += n * step }
            }
            else -> Unit
        }
    }

    private fun checkTwoFinger() {
        if (pointers.size != 2) return
        val (a, b) = pointers.values.toList()
        val need = dp(settings.swipeThreshold) * 2.5f
        val dyA = a.y - a.downY
        val dyB = b.y - b.downY
        if (abs(dyA) > need && abs(dyB) > need && sign(dyA) == sign(dyB) && abs(dyA) > abs(a.x - a.downX)) {
            listener.onRowModeToggle()
            for (p in pointers.values) { p.mode = Mode.CANCELLED; removeCallbacks(p.longPress) }
            twoFingerCandidate = false
        }
    }

    private fun up(e: MotionEvent) {
        val i = e.actionIndex
        if (stripIndex >= 0 && pointers.isEmpty()) {
            val idx = (e.getX(i) / (width / 3f)).toInt().coerceIn(0, 2)
            if (idx == stripIndex && e.getY(i) < stripHeight + dp(8f)) {
                // slot → suggestion index (best one is in the middle)
                val n = state?.suggestions?.size ?: 0
                val item = when (n) { 1 -> if (idx == 1) 0 else -1; 2 -> if (idx == 0) 1 else if (idx == 1) 0 else -1; else -> listOf(1, 0, 2)[idx] }
                if (item in 0 until n) listener.onSuggestion(item)
            }
            stripIndex = -1
            return
        }
        val p = pointers.remove(e.getPointerId(i)) ?: return
        removeCallbacks(p.longPress)
        removeCallbacks(p.repeat)
        finish(p)
        if (pointers.isEmpty()) twoFingerCandidate = false
        invalidate()
    }

    private fun finish(p: Pointer) {
        when (p.mode) {
            Mode.TAP -> commit(p.box.key, p.subSelected, p.spaceSwipe, p.wordSwipe)
            Mode.VARIANTS -> p.variants.getOrNull(p.variantIndex)?.let(listener::onText)
            else -> Unit
        }
        p.mode = Mode.CANCELLED
    }

    private fun commit(key: KeySpec, sub: Boolean, spaceSwipe: Boolean, wordSwipe: Boolean = false) {
        val s = state ?: return
        when (key.type) {
            KeyType.CHAR -> {
                val shifted = s.shift != ShiftState.OFF
                val out = (if (sub) KeyLabels.swipeOutput(key, shifted, s.shiftBehavior) else null)
                    ?: KeyLabels.output(key, shifted, s.shiftBehavior)
                listener.onText(out)
            }
            KeyType.SPACE -> if (spaceSwipe) listener.onLanguageSwitch() else listener.onSpace()
            KeyType.BACKSPACE -> if (wordSwipe) listener.onDeleteWord() else listener.onBackspace()
            KeyType.ZWSP -> listener.onZwsp()
            KeyType.ENTER -> listener.onEnter()
            KeyType.SHIFT -> listener.onShift()
            KeyType.PAGE -> listener.onPage(key.target ?: LayoutRepository.MAIN)
            KeyType.LANGUAGE -> listener.onLanguageSwitch()
            KeyType.EMOJI -> listener.onPage(EMOJI_PAGE)
        }
    }

    private fun onLongPress(p: Pointer) {
        if (p.mode != Mode.TAP || pointers[p.id] !== p) return
        val s = state ?: return
        when (p.box.key.type) {
            KeyType.CHAR -> {
                val k = p.box.key
                val shifted = s.shift != ShiftState.OFF
                val entries = buildList {
                    add(KeyLabels.output(k, shifted, s.shiftBehavior) to KeyLabels.main(k, false, shifted, s.shiftBehavior))
                    KeyLabels.swipeOutput(k, shifted, s.shiftBehavior)?.let { add(it to Khmer.keyLabel(it)) }
                    k.variants.forEach { add(it.text to KeyLabels.variant(it)) }
                }.distinctBy { it.first }
                if (entries.size < 2) return
                p.variants = entries.map { it.first }
                p.variantLabels = entries.map { it.second }
                var cellW = p.box.width
                if (cellW * entries.size > width) cellW = width / entries.size.toFloat()
                p.cellW = cellW
                val w = cellW * entries.size
                val left = (p.box.cx - w / 2).coerceIn(0f, width - w)
                val top = max(0f, p.box.top - p.box.height - dp(6f))
                p.popup = RectF(left, top, left + w, top + p.box.height)
                p.variantIndex = ((p.x - left) / cellW).toInt().coerceIn(0, entries.lastIndex)
                p.mode = Mode.VARIANTS
                listener.onKeyDown(k)
            }
            KeyType.SPACE -> if (s.settings.spacebarCursor && !p.spaceSwipe) p.mode = Mode.CURSOR
            KeyType.BACKSPACE -> {
                // long-press: delete the whole word before the cursor, then word by word while held
                p.mode = Mode.REPEAT
                listener.onKeyDown(p.box.key)
                listener.onDeleteWord()
                postDelayed(p.repeat, WORD_REPEAT_MS)
            }
            KeyType.LANGUAGE -> { p.mode = Mode.CANCELLED; listener.onShowImePicker() }
            else -> Unit
        }
        invalidate()
    }

    // ------------------------------------------------------------------ accessibility (TalkBack)

    private val a11y = object : ExploreByTouchHelper(this) {
        override fun getVirtualViewAt(x: Float, y: Float): Int {
            if (y < stripHeight) return INVALID_ID
            val b = KeyGeometry.hit(boxes, x, y) ?: return INVALID_ID
            return boxes.indexOf(b)
        }

        override fun getVisibleVirtualViews(ids: MutableList<Int>) { boxes.indices.forEach { ids.add(it) } }

        @Suppress("DEPRECATION") // ExploreByTouchHelper still requires setBoundsInParent
        override fun onPopulateNodeForVirtualView(id: Int, node: AccessibilityNodeInfoCompat) {
            val b = boxes.getOrNull(id)
            if (b == null) {
                node.contentDescription = ""
                node.setBoundsInParent(Rect(0, 0, 1, 1))
                return
            }
            node.contentDescription = describe(b.key)
            node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
            node.setBoundsInParent(Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt()))
        }

        override fun onPerformActionForVirtualView(id: Int, action: Int, args: Bundle?): Boolean {
            val b = boxes.getOrNull(id) ?: return false
            if (action != AccessibilityNodeInfoCompat.ACTION_CLICK) return false
            commit(b.key, sub = false, spaceSwipe = false)
            return true
        }
    }

    init {
        ViewCompat.setAccessibilityDelegate(this, a11y) // after `a11y` is initialised
    }

    private fun describe(k: KeySpec): String {
        val lang = Locale.getDefault().language
        k.a11y?.let { return it.get(lang) }
        val s = state
        val main = if (k.type == KeyType.CHAR && s != null) KeyLabels.output(k, s.shift != ShiftState.OFF, s.shiftBehavior) else k.label ?: ""
        val sub = k.sub
        val swipe = if (lang == "km") "អូសចុះ" else "swipe down"
        return if (k.type == KeyType.CHAR && sub != null) "$main, $swipe $sub" else main
    }

    private val accessibilityManager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager

    override fun dispatchHoverEvent(event: MotionEvent): Boolean {
        // TalkBack "lift to type": the key under the finger is typed when the finger lifts.
        if (event.action == MotionEvent.ACTION_HOVER_EXIT && accessibilityManager.isTouchExplorationEnabled &&
            event.y >= stripHeight && event.y <= height && event.x >= 0 && event.x <= width
        ) {
            KeyGeometry.hit(boxes, event.x, event.y)?.let { commit(it.key, sub = false, spaceSwipe = false) }
        }
        return a11y.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)
    }

    companion object {
        const val EMOJI_PAGE = "emoji"
        private const val WORD_REPEAT_MS = 350L
        private const val WORD_SWIPE_LABEL = "⌫ word"
        private const val BACKSPACE_DELAY_MS = 400L
        private const val TWO_FINGER_WINDOW_MS = 120L
    }
}
