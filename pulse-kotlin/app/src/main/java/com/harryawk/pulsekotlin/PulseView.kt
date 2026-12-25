package com.harryawk.pulsekotlin

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Bg = Color.rgb(10, 11, 15)
private val Surface1 = Color.rgb(19, 22, 31)
private val Surface2 = Color.rgb(27, 32, 45)
private val Border1 = Color.rgb(37, 43, 59)
private val Crimson = Color.rgb(244, 63, 94)
private val CrimsonSoft = Color.rgb(53, 18, 29)
private val CrimsonGlow = Color.rgb(251, 113, 133)
private val Cyan = Color.rgb(56, 189, 248)
private val CyanSoft = Color.rgb(14, 41, 56)
private val CyanGlow = Color.argb(217, 125, 211, 252)
private val Emerald = Color.rgb(16, 185, 129)
private val EmeraldSoft = Color.rgb(11, 44, 34)
private val EmeraldText = Color.rgb(167, 243, 208)
private val Amber = Color.rgb(245, 158, 11)
private val AmberSoft = Color.rgb(52, 34, 10)
private val Ink = Color.rgb(248, 250, 252)
private val Muted = Color.rgb(141, 151, 171)
private val Subtle = Color.rgb(88, 98, 118)
private val InkDark = Color.rgb(6, 19, 28)
private const val TAU = (2 * PI).toFloat()

/** Drawing in dp, with every Paint reused so that a frame allocates nothing. */
private class Pen {
    lateinit var c: Canvas
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val faces = arrayOf(400, 500, 600, 700).associateWith { Typeface.create(Typeface.DEFAULT, it, false) }
    private val metrics = Paint.FontMetrics()
    private val oval = RectF()

    private fun font(scale: Float, weight: Int) {
        text.typeface = faces[weight]
        text.textSize = 14 * scale
        text.getFontMetrics(metrics)
    }

    fun height(scale: Float, weight: Int = 400): Float { font(scale, weight); return metrics.descent - metrics.ascent }
    fun width(s: String, scale: Float, weight: Int = 400): Float { font(scale, weight); return text.measureText(s) }

    /** Draws `s` with its top at `y`; `align` 0 puts its left at `x`, 0.5 its middle, 1 its right. Returns its height. */
    fun label(s: String, x: Float, y: Float, color: Int, scale: Float, weight: Int = 400, align: Float = 0f): Float {
        font(scale, weight)
        text.color = color
        c.drawText(s, if (align == 0f) x else x - align * text.measureText(s), y - metrics.ascent, text)
        return metrics.descent - metrics.ascent
    }

    fun box(r: RectF, bg: Int, line: Int, radius: Float, width: Float = 1f) {
        fill.color = bg
        c.drawRoundRect(r, radius, radius, fill)
        if (Color.alpha(line) == 0) return
        stroke.color = line
        stroke.strokeWidth = width
        stroke.strokeCap = Paint.Cap.BUTT
        val h = width / 2
        c.drawRoundRect(r.left + h, r.top + h, r.right - h, r.bottom - h, radius - h, radius - h, stroke)
    }

    fun dot(x: Float, y: Float, r: Float, color: Int) { fill.color = color; c.drawCircle(x, y, r, fill) }

    fun ring(x: Float, y: Float, r: Float, width: Float, color: Int) {
        stroke.color = color
        stroke.strokeWidth = width
        c.drawCircle(x, y, r, stroke)
    }

    fun arc(x: Float, y: Float, r: Float, start: Float, sweep: Float, width: Float, color: Int) {
        stroke.color = color
        stroke.strokeWidth = width
        stroke.strokeCap = Paint.Cap.ROUND
        oval.set(x - r, y - r, x + r, y + r)
        c.drawArc(oval, start * 360 / TAU, sweep * 360 / TAU, false, stroke)
    }

    fun line(x0: Float, y0: Float, x1: Float, y1: Float, color: Int) {
        stroke.color = color
        stroke.strokeWidth = 1f
        c.drawLine(x0, y0, x1, y1, stroke)
    }
}

private class Zone(val rect: RectF, val act: () -> Unit)

/**
 * The page draws itself only when something on it changes. What moves on every frame is in [Live],
 * so a frame records and redraws that part alone.
 */
@SuppressLint("ViewConstructor")
class PulseView(context: Context, private val s: PulseState) : FrameLayout(context), Choreographer.FrameCallback {
    private val density = resources.displayMetrics.density
    private val pen = Pen()
    private val live = Live(context)
    private val zones = ArrayList<Zone>()
    private var pressed: Zone? = null
    private var insetTop = 0f
    private var insetBottom = 0f
    private var ticking = false
    private var shown = 0L

    init {
        setBackgroundColor(Bg)
        setWillNotDraw(false)
        addView(live)
    }

    /** Runs a state change made by the user. */
    fun act(change: () -> Unit) {
        change()
        refresh()
        requestLayout()
        tick()
    }

    private fun refresh() { invalidate(); live.invalidate() }

    private fun tick() {
        if (ticking || !s.wantsFrames || !isAttachedToWindow || windowVisibility != VISIBLE) return
        ticking = true
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun doFrame(now: Long) {
        ticking = false
        s.advance(now)
        live.invalidate()
        val key = pageKey()
        if (key != shown) { shown = key; invalidate() }
        tick()
    }

    /** Changes whenever time alone changed something the page draws. */
    private fun pageKey(): Long {
        val slow = if (s.tab == TAB_LAB) (s.frameMs * 10 + 0.5f).toLong() else s.breathTotal / 60_000
        return ((slow * 31 + s.breathCycles) * 31 + s.focusSessions) * 31 + s.react.ordinal * 2 + if (s.focusRunning) 1 else 0
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); tick() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); tick() }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        @Suppress("DEPRECATION")
        run { insetTop = insets.systemWindowInsetTop / density; insetBottom = insets.systemWindowInsetBottom / density }
        requestLayout()
        invalidate()
        return insets
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x / density
        val y = e.y / density
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> pressed = zones.firstOrNull { it.rect.contains(x, y) }
            MotionEvent.ACTION_UP -> { pressed?.let { if (it.rect.contains(x, y)) act(it.act) }; pressed = null }
            MotionEvent.ACTION_CANCEL -> pressed = null
        }
        return true
    }

    // Positions, top to bottom, in dp.
    private val w get() = width / density - 40
    private val top get() = insetTop + 10
    private val chips get() = top + pen.height(0.78f, 600) + 12 + 16
    private val card get() = chips + 38 + 16
    private val reactHeight get() = 40 + pen.height(0.78f, 700) + pen.height(2.4f, 700) + pen.height(0.88f) + 50 + 30
    private val orbit get() = chips + reactHeight + 16

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val lab = s.tab == TAB_LAB
        val x = if (lab) 38f else 20 + (w - 280) / 2
        val y = if (lab) orbit + 18 else card + 18
        live.layout(px(x), px(y), px(x + if (lab) w - 36 else 280f), px(y + if (lab) headHeight + 206 else 280f))
    }

    private val headHeight get() = pen.height(0.85f, 700)
    private fun px(dp: Float) = (dp * density + 0.5f).toInt()

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.scale(density, density)
        pen.c = canvas
        zones.clear()
        header()
        when (s.tab) {
            TAB_BREATHE -> breathe()
            TAB_FOCUS -> focus()
            else -> lab()
        }
        tabs()
        canvas.restore()
    }

    private fun rect(x: Float, y: Float, w: Float, h: Float) = RectF(x, y, x + w, y + h)

    private fun header() {
        val bg: Int; val fg: Int; val text: String
        when (s.tab) {
            TAB_BREATHE -> { text = "KOTLIN GPU"; bg = CrimsonSoft; fg = CrimsonGlow }
            TAB_FOCUS -> { text = "STREAK ×${s.focusSessions}"; bg = CyanSoft; fg = Cyan }
            else -> { text = "GPU LIVE"; bg = EmeraldSoft; fg = Emerald }
        }
        val h = pen.height(0.78f, 600) + 12
        pen.dot(25f, top + h / 2, 5f, Crimson)
        pen.label("PULSE", 40f, top + (h - pen.height(1.4f, 700)) / 2, Ink, 1.4f, 700)
        val rest = (w - 40 - pen.width("PULSE", 1.4f, 700)) / 2
        val r = rect(20 + w - rest, top, rest, h)
        pen.box(r, bg, fg, h / 2)
        pen.label(text, r.left + 12, r.top + 6, fg, 0.78f, 600)
    }

    private fun button(r: RectF, label: String, bg: Int, fg: Int, line: Int, radius: Float, scale: Float, weight: Int, act: () -> Unit) {
        pen.box(r, bg, line, radius)
        pen.label(label, r.centerX(), r.centerY() - pen.height(scale, weight) / 2, fg, scale, weight, 0.5f)
        zones += Zone(r, act)
    }

    private inline fun chipRow(n: Int, active: Int, bg: Int, fg: Int, label: (Int) -> String, crossinline pick: (Int) -> Unit) {
        val cw = (w - 8 * (n - 1)) / n
        for (i in 0 until n) {
            val on = i == active
            button(rect(20 + i * (cw + 8), chips, cw, 38f), label(i), if (on) bg else Surface1, if (on) fg else Muted, if (on) fg else Border1, 19f, 0.86f, if (on) 600 else 500) { pick(i) }
        }
    }

    /** Draws the big card with its caption; returns the y under it. */
    private fun bigCard(caption: String, color: Int, scale: Float): Float {
        val h = 36 + 280 + 14 + pen.height(scale)
        pen.box(rect(20f, card, w, h), Surface1, Border1, 28f)
        pen.label(caption, 20 + w / 2, card + 18 + 280 + 14, color, scale, align = 0.5f)
        return card + h + 16
    }

    private fun mini(x: Float, y: Float, label: String, value: String, color: Int, scale: Float, gap: Float) {
        val h = pen.label(label, x, y, Muted, 0.72f, 600)
        pen.label(value, x, y + h + gap, color, scale, 700)
    }

    /** One of `n` equal cards; returns its height. */
    private fun stat(i: Int, n: Int, gap: Float, y: Float, label: String, value: String, color: Int): Float {
        val cw = (w - gap * (n - 1)) / n
        val h = 28 + pen.height(0.72f, 600) + 6 + pen.height(1.45f, 700)
        val r = rect(20 + i * (cw + gap), y, cw, h)
        pen.box(r, Surface1, Border1, 20f)
        mini(r.left + 14, y + 14, label, value, color, 1.45f, 6f)
        return h
    }

    private fun breathe() {
        val p = breathPatterns[s.pattern]
        chipRow(4, s.pattern, CrimsonSoft, CrimsonGlow, { breathPatterns[it].name }) { s.selectPattern(it) }
        var y = bigCard(p.caption, Muted, 0.82f)
        stat(0, 3, 10f, y, "CYCLES", two(s.breathCycles), Ink)
        stat(1, 3, 10f, y, "CALM MIN", two(s.breathTotal / 60_000), Cyan)
        y += stat(2, 3, 10f, y, "TEMPO", "${tenths(p.bpmTenths)} bpm", Emerald) + 16
        button(rect(20f, y, w - 108, 56f), if (s.breathRunning) "Pause Session" else "Begin Session", Crimson, Color.WHITE, Crimson, 18f, 1.02f, 600) { s.breathRunning = !s.breathRunning }
        button(rect(20 + w - 96, y, 96f, 56f), "Reset", Surface2, Ink, Border1, 18f, 1.02f, 600) { s.resetBreath() }
        pen.label("Pure Kotlin · Android Canvas · Zero libraries", 20f, y + 72, Subtle, 0.78f)
    }

    private fun focus() {
        chipRow(4, s.preset, CyanSoft, Cyan, { focusPresets[it].label }) { s.selectPreset(it) }
        var y = bigCard("State persists across rotation via saved state", Subtle, 0.8f)
        stat(0, 2, 12f, y, "COMPLETED TODAY", "${s.focusSessions} Sessions", Ink)
        y += stat(1, 2, 12f, y, "FOCUSED TIME", "${s.focusMinutes} min", Emerald) + 16
        button(rect(20f, y, w - 212, 56f), if (s.focusRunning) "Pause" else "Start Focus", Cyan, InkDark, Cyan, 18f, 1.02f, 600) { s.toggleFocus() }
        button(rect(20 + w - 202, y, 96f, 56f), "+5m", Surface2, Ink, Border1, 18f, 1.02f, 600) { s.addFiveMinutes() }
        button(rect(20 + w - 96, y, 96f, 56f), "Reset", Surface2, Muted, Border1, 18f, 1.02f, 600) { s.resetFocus() }
    }

    private fun lab() {
        val go = s.react == React.GO
        val bg: Int; val line: Int; val accent: Int; val title: String; val sub: String
        when (s.react) {
            React.WAITING -> { bg = CrimsonSoft; line = Crimson; accent = CrimsonGlow; title = "WAIT FOR GREEN..."; sub = "Hold steady — tap only when the card turns emerald." }
            React.GO -> { bg = Emerald; line = Emerald; accent = InkDark; title = "TAP NOW!"; sub = "React immediately!" }
            React.TOO_SOON -> { bg = AmberSoft; line = Amber; accent = Amber; title = "TOO SOON!"; sub = "False start — tap to try again." }
            React.RESULT -> { bg = EmeraldSoft; line = Emerald; accent = Emerald; title = "${s.reactLast} ms"; sub = reactionVerdict(s.reactLast) }
            React.IDLE -> { bg = Surface1; line = Border1; accent = Cyan; title = "TAP TO START"; sub = "Test your reflex latency with monotonic ns timing." }
        }
        val r = rect(20f, chips, w, reactHeight)
        pen.box(r, bg, line, 24f, 1.5f)
        zones += Zone(r) { s.tapReaction() }
        var y = r.top + 20
        y += pen.label("REACTION SPEED LAB", 40f, y, accent, 0.78f, 700) + 10
        y += pen.label(title, 40f, y, if (go) InkDark else Ink, 2.4f, 700) + 10
        pen.label(sub, 40f, y, if (go) InkDark else if (s.react == React.RESULT) EmeraldText else Muted, 0.88f)
        val foot = r.bottom - 20
        for (i in 0 until 8) {
            val ms = s.reactHistory.getOrElse(i) { 0 }
            val h = if (ms == 0) 6f else ((450 - ms) * 0.14f).coerceIn(12f, 44f)
            val c = if (ms == 0) Surface2 else if (i == s.reactHistory.lastIndex) Emerald else Color.rgb(21, 94, 71)
            pen.box(rect(40f + i * 20, foot - h, 14f, h), c, 0, minOf(4f, h / 2))
        }
        val best = if (s.reactBest > 0) "${s.reactBest} ms" else "--"
        val avg = if (s.reactHistory.isEmpty()) "--" else "${s.reactHistory.sum() / s.reactHistory.size} ms"
        val avgX = 20 + w - 20 - maxOf(pen.width("AVG", 0.72f, 600), pen.width(avg, 1.05f, 700))
        val bestX = avgX - 12 - maxOf(pen.width("BEST", 0.72f, 600), pen.width(best, 1.05f, 700))
        val miniY = foot - pen.height(0.72f, 600) - 2 - pen.height(1.05f, 700)
        mini(bestX, miniY, "BEST", best, Emerald, 1.05f, 2f)
        mini(avgX, miniY, "AVG", avg, Ink, 1.05f, 2f)

        val cardHeight = 36 + headHeight + 10 + 196 + 10 + pen.height(0.8f)
        pen.box(rect(20f, orbit, w, cardHeight), Surface1, Border1, 24f)
        pen.label("CANVAS CONSTELLATION", 38f, orbit + 18, Cyan, 0.78f, 700)
        pen.label("Tap or drag inside the canvas to attract nodes", 38f, orbit + 18 + headHeight + 10 + 196 + 10, Muted, 0.8f)

        y = orbit + cardHeight + 16
        pen.box(rect(20f, y, w, 28 + pen.height(0.72f, 600) + 4 + pen.height(1.02f, 700)), Surface1, Border1, 20f)
        val frame = "${tenths((s.frameMs * 10 + 0.5f).toLong())} ms"
        val last = maxOf(pen.width("FRAME", 0.72f, 600), pen.width(frame, 1.02f, 700))
        val third = (w - 32 - last) / 2
        mini(36f, y + 14, "ENGINE", "Kotlin 2.0", Ink, 1.02f, 4f)
        mini(36 + third, y + 14, "RENDERER", "Canvas", Cyan, 1.02f, 4f)
        mini(36 + 2 * third, y + 14, "FRAME", frame, Emerald, 1.02f, 4f)
    }

    private fun tabs() {
        val bar = rect(20f, height / density - insetBottom - 10 - 64, w, 64f)
        pen.box(bar, Surface1, Border1, 24f)
        val tw = (w - 24) / 3
        for (i in 0..2) {
            val on = s.tab == i
            val r = rect(26 + i * (tw + 6), bar.top + 6, tw, 52f)
            if (on) pen.box(r, CrimsonSoft, Crimson, 18f)
            val weight = if (on) 600 else 500
            val y = r.centerY() - (8 + 4 + pen.height(0.85f, weight)) / 2
            pen.dot(r.centerX(), y + 4, 4f, if (on) Crimson else Subtle)
            pen.label(TABS[i], r.centerX(), y + 12, if (on) Ink else Muted, 0.85f, weight, 0.5f)
            zones += Zone(r) { s.tab = i }
        }
    }

    /** The breathing orb, focus ring or constellation, with the numbers that change along with it. */
    private inner class Live(context: Context) : View(context) {
        private val pen = Pen()
        private var tenth = -1L
        private var second = -1L
        private var secondsText = ""
        private var clockText = ""

        override fun onDraw(canvas: Canvas) {
            canvas.scale(density, density)
            pen.c = canvas
            when (s.tab) {
                TAB_BREATHE -> orb()
                TAB_FOCUS -> ring()
                else -> constellation()
            }
        }

        private fun orb() {
            val ro = breathReadout(breathPatterns[s.pattern], s.breathElapsed, s.breathRunning)
            val max = 280 * 0.44f
            val accent = if (ro.cyan) Cyan else Crimson
            val glow = if (ro.cyan) CyanGlow else CrimsonGlow
            pen.ring(140f, 140f, max, 1.5f, Color.rgb(31, 38, 56))
            pen.ring(140f, 140f, max * 0.84f, 3f, Color.rgb(24, 30, 46))
            val sweep = TAU * ro.cycle
            if (sweep > 0.05f) pen.arc(140f, 140f, max * 0.84f, -TAU / 4, sweep, 4.5f, accent)
            if (s.breathRunning) {
                pen.arc(140f, 140f, max, s.clock * 0.9f, 1.15f, 2.5f, glow)
                pen.arc(140f, 140f, max, TAU / 2 - s.clock * 0.55f, 0.85f, 2f, Cyan)
            }
            pen.ring(140f, 140f, max * (0.48f + 0.24f * ro.expansion), 1.8f, glow)
            pen.ring(140f, 140f, max * (0.34f + 0.16f * ro.expansion), 2.5f, accent)
            tip(max * 0.84f, sweep)
            if (ro.remainingTenths != tenth) { tenth = ro.remainingTenths; secondsText = "${tenths(tenth)}s" }
            val y = 140 - (pen.height(0.92f, 700) + 4 + pen.height(2.2f, 700)) / 2
            val h = pen.label(ro.phase, 140f, y, if (ro.cyan) Cyan else CrimsonGlow, 0.92f, 700, 0.5f)
            pen.label(secondsText, 140f, y + h + 4, Ink, 2.2f, 700, 0.5f)
        }

        private fun tip(r: Float, sweep: Float) =
            pen.ring(140 + cos(sweep - TAU / 4) * r, 140 + sin(sweep - TAU / 4) * r, 5f, 5f, Color.WHITE)

        private fun ring() {
            val r = 280 * 0.42f
            val sweep = TAU * (1f - s.focusRemaining.toFloat() / s.focusTotal)
            pen.ring(140f, 140f, r, 12f, Color.rgb(30, 37, 54))
            if (sweep > 0.02f) pen.arc(140f, 140f, r, -TAU / 4, sweep, 12f, Cyan)
            if (s.focusRunning) pen.arc(140f, 140f, r + 14, s.clock * 0.7f, 1.1f, 2f, Color.argb(166, 56, 189, 248))
            tip(r, sweep)
            val now = (s.focusRemaining + 999) / 1000
            if (now != second) { second = now; clockText = mmss(s.focusRemaining) }
            var y = 140 - (pen.height(0.82f, 600) + 6 + pen.height(2.9f, 700) + 6 + pen.height(0.85f, 500)) / 2
            y += pen.label(focusPresets[s.preset].title, 140f, y, Cyan, 0.82f, 600, 0.5f) + 6
            y += pen.label(clockText, 140f, y, Ink, 2.9f, 700, 0.5f) + 6
            pen.label("${(s.focusTotal - s.focusRemaining) * 100 / s.focusTotal}% COMPLETE", 140f, y, Muted, 0.85f, 500, 0.5f)
        }

        private fun constellation() {
            pen.label("${(s.fps + 0.5f).toInt()} FPS", width / density, 0f, Emerald, 0.85f, 700, 1f)
            val dy = headHeight + 10
            pen.c.translate(0f, dy)
            val cx = 166f
            val cy = 98f
            val ax = if (s.orbitActive) s.orbitX / density else cx
            val ay = if (s.orbitActive) s.orbitY / density - dy else cy
            pen.ring(cx, cy, 82f, 1.5f, Color.rgb(30, 41, 59))
            pen.ring(cx, cy, 48f, 1f, Color.rgb(51, 65, 85))
            pen.ring(ax, ay, 10f, 6f, Crimson)
            pen.ring(ax, ay, 18f, 1.5f, CrimsonGlow)
            val pull = if (s.orbitActive) 0.34f else 0f
            for (i in 0 until 10) {
                val even = i % 2 == 0
                val r = if (even) 82f else 48f
                val a = s.clock * (if (even) 0.75f + i * 0.05f else -1.1f - i * 0.04f) + i * 0.6283f
                val bx = cx + cos(a) * r
                val by = cy + sin(a) * r
                val x = bx + (ax - bx) * pull
                val y = by + (ay - by) * pull
                pen.line(ax, ay, x, y, Color.argb(56, 56, 189, 248))
                pen.ring(x, y, 4f, 4f, if (i % 3 == 0) Cyan else if (i % 3 == 1) Emerald else Amber)
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (s.tab != TAB_LAB) return false
            s.orbitX = e.x
            s.orbitY = e.y
            s.orbitActive = e.actionMasked != MotionEvent.ACTION_UP && e.actionMasked != MotionEvent.ACTION_CANCEL
            return true
        }
    }
}

private val TABS = arrayOf("Breathe", "Focus", "Lab")
