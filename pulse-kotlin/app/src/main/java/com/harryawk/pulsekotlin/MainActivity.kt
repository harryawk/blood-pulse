package com.harryawk.pulsekotlin

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Bg = Color(10, 11, 15)
private val Surface1 = Color(19, 22, 31)
private val Surface2 = Color(27, 32, 45)
private val Border1 = Color(37, 43, 59)
private val Crimson = Color(244, 63, 94)
private val CrimsonSoft = Color(53, 18, 29)
private val CrimsonGlow = Color(251, 113, 133)
private val Cyan = Color(56, 189, 248)
private val CyanSoft = Color(14, 41, 56)
private val Emerald = Color(16, 185, 129)
private val EmeraldSoft = Color(11, 44, 34)
private val EmeraldText = Color(167, 243, 208)
private val Amber = Color(245, 158, 11)
private val AmberSoft = Color(52, 34, 10)
private val Ink = Color(248, 250, 252)
private val Muted = Color(141, 151, 171)
private val Subtle = Color(88, 98, 118)
private val InkDark = Color(6, 19, 28)
private const val TAU = (2 * PI).toFloat()

class MainActivity : ComponentActivity() {
    private val state = PulseState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(AndroidColor.TRANSPARENT), SystemBarStyle.dark(AndroidColor.TRANSPARENT))
        savedInstanceState?.let(state::restore)
        setContent { PulseApp(state) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        state.save(outState)
    }
}

@Composable
private fun PulseApp(s: PulseState) {
    if (s.wantsFrames) LaunchedEffect(Unit) { while (true) withFrameNanos(s::advance) }
    BackHandler(s.tab != TAB_BREATHE) { s.tab = TAB_BREATHE }
    Column(
        Modifier.fillMaxSize().background(Bg).systemBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        Header(s)
        when (s.tab) {
            TAB_BREATHE -> BreatheTab(s)
            TAB_FOCUS -> FocusTab(s)
            else -> LabTab(s)
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().box(Surface1, Border1, 24.dp).padding(6.dp), Arrangement.spacedBy(6.dp)) {
            TabItem(s, "Breathe", TAB_BREATHE)
            TabItem(s, "Focus", TAB_FOCUS)
            TabItem(s, "Lab", TAB_LAB)
        }
    }
}

@Composable
private fun Header(s: PulseState) {
    val (label, bg, fg) = when (s.tab) {
        TAB_BREATHE -> Triple("KOTLIN GPU", CrimsonSoft, CrimsonGlow)
        TAB_FOCUS -> Triple("STREAK ×${s.focusSessions}", CyanSoft, Cyan)
        else -> Triple("GPU LIVE", EmeraldSoft, Emerald)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(Crimson, CircleShape))
        Label("PULSE", Ink, 1.4f, FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Box(Modifier.weight(1f).box(bg, fg, CircleShape).padding(12.dp, 6.dp)) { Label(label, fg, 0.78f, FontWeight.SemiBold) }
    }
}

@Composable
private fun ColumnScope.BreatheTab(s: PulseState) {
    val p = breathPatterns[s.pattern]
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        breathPatterns.forEachIndexed { i, b -> Chip(b.name, i == s.pattern, CrimsonSoft, CrimsonGlow) { s.selectPattern(i) } }
    }
    Column(Modifier.fillMaxWidth().box(Surface1, Border1, 28.dp).padding(18.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        Box(Modifier.size(280.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) { breathOrb(breathReadout(p, s.breathElapsed, s.breathRunning), s.breathRunning, s.clock) }
            BreathLabel(s)
        }
        Label(p.caption, Muted, 0.82f)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        val minutes by remember { derivedStateOf { s.breathTotal / 60_000 } }
        Stat("CYCLES", two(s.breathCycles), Ink)
        Stat("CALM MIN", two(minutes), Cyan)
        Stat("TEMPO", "${tenths(p.bpmTenths)} bpm", Emerald)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        Action(if (s.breathRunning) "Pause Session" else "Begin Session", Crimson, Color.White, Crimson, Modifier.weight(1f)) { s.breathRunning = !s.breathRunning }
        Action("Reset", Surface2, Ink, Border1, Modifier.width(96.dp), s::resetBreath)
    }
    Label("Pure Kotlin · Jetpack Compose · Zero native code", Subtle, 0.78f)
}

@Composable
private fun BreathLabel(s: PulseState) {
    val text by remember { derivedStateOf { breathReadout(breathPatterns[s.pattern], s.breathElapsed, s.breathRunning).let { Triple(it.phase, it.remainingTenths, it.cyan) } } }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(text.first, if (text.third) Cyan else CrimsonGlow, 0.92f, FontWeight.Bold)
        Label("${tenths(text.second)}s", Ink, 2.2f, FontWeight.Bold)
    }
}

private fun DrawScope.ring(r: Float, width: Float, color: Color, center: Offset = this.center) =
    drawCircle(color, r.dp.toPx(), center, style = Stroke(width.dp.toPx()))

private fun DrawScope.arc(r: Float, start: Float, sweep: Float, width: Float, color: Color) {
    val px = r.dp.toPx()
    drawArc(color, start * 360 / TAU, sweep * 360 / TAU, false, center - Offset(px, px), Size(2 * px, 2 * px), style = Stroke(width.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.polar(r: Float, a: Float) = center + Offset(cos(a), sin(a)) * r.dp.toPx()

private fun DrawScope.breathOrb(ro: BreathReadout, running: Boolean, t: Float) {
    val max = 280 * 0.44f
    val accent = if (ro.cyan) Cyan else Crimson
    val glow = if (ro.cyan) Color(125, 211, 252, 217) else CrimsonGlow
    ring(max, 1.5f, Color(31, 38, 56))
    ring(max * 0.84f, 3f, Color(24, 30, 46))
    val sweep = TAU * ro.cycle
    if (sweep > 0.05f) arc(max * 0.84f, -TAU / 4, sweep, 4.5f, accent)
    if (running) {
        arc(max, t * 0.9f, 1.15f, 2.5f, glow)
        arc(max, TAU / 2 - t * 0.55f, 0.85f, 2f, Cyan)
    }
    ring(max * (0.48f + 0.24f * ro.expansion), 1.8f, glow)
    ring(max * (0.34f + 0.16f * ro.expansion), 2.5f, accent)
    ring(5f, 5f, Color.White, polar(max * 0.84f, sweep - TAU / 4))
}

@Composable
private fun ColumnScope.FocusTab(s: PulseState) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        focusPresets.forEachIndexed { i, f -> Chip(f.label, i == s.preset, CyanSoft, Cyan) { s.selectPreset(i) } }
    }
    Column(Modifier.fillMaxWidth().box(Surface1, Border1, 28.dp).padding(18.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        Box(Modifier.size(280.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = 280 * 0.42f
                val sweep = TAU * (1f - s.focusRemaining.toFloat() / s.focusTotal)
                ring(r, 12f, Color(30, 37, 54))
                if (sweep > 0.02f) arc(r, -TAU / 4, sweep, 12f, Cyan)
                if (s.focusRunning) arc(r + 14, s.clock * 0.7f, 1.1f, 2f, Cyan.copy(alpha = 0.65f))
                ring(5f, 5f, Color.White, polar(r, sweep - TAU / 4))
            }
            FocusLabel(s)
        }
        Label("State persists across rotation via saved state", Subtle, 0.8f)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        Stat("COMPLETED TODAY", "${s.focusSessions} Sessions", Ink)
        Stat("FOCUSED TIME", "${s.focusMinutes} min", Emerald)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        Action(if (s.focusRunning) "Pause" else "Start Focus", Cyan, InkDark, Cyan, Modifier.weight(1f), s::toggleFocus)
        Action("+5m", Surface2, Ink, Border1, Modifier.width(96.dp), s::addFiveMinutes)
        Action("Reset", Surface2, Muted, Border1, Modifier.width(96.dp), s::resetFocus)
    }
}

@Composable
private fun FocusLabel(s: PulseState) {
    val clock by remember { derivedStateOf { mmss(s.focusRemaining) } }
    val percent by remember { derivedStateOf { (s.focusTotal - s.focusRemaining) * 100 / s.focusTotal } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(focusPresets[s.preset].title, Cyan, 0.82f, FontWeight.SemiBold)
        Label(clock, Ink, 2.9f, FontWeight.Bold)
        Label("$percent% COMPLETE", Muted, 0.85f, FontWeight.Medium)
    }
}

private class ReactLook(val bg: Color, val border: Color, val accent: Color, val title: String, val sub: String)

@Composable
private fun ColumnScope.LabTab(s: PulseState) {
    val look = when (s.react) {
        React.WAITING -> ReactLook(CrimsonSoft, Crimson, CrimsonGlow, "WAIT FOR GREEN...", "Hold steady — tap only when the card turns emerald.")
        React.GO -> ReactLook(Emerald, Emerald, InkDark, "TAP NOW!", "React immediately!")
        React.TOO_SOON -> ReactLook(AmberSoft, Amber, Amber, "TOO SOON!", "False start — tap to try again.")
        React.RESULT -> ReactLook(EmeraldSoft, Emerald, Emerald, "${s.reactLast} ms", reactionVerdict(s.reactLast))
        React.IDLE -> ReactLook(Surface1, Border1, Cyan, "TAP TO START", "Test your reflex latency with monotonic ns timing.")
    }
    val go = s.react == React.GO
    Column(
        Modifier.fillMaxWidth().box(animateColorAsState(look.bg).value, animateColorAsState(look.border).value, 24.dp, 1.5.dp).tap(s::tapReaction).padding(20.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        Label("REACTION SPEED LAB", look.accent, 0.78f, FontWeight.Bold)
        Label(look.title, if (go) InkDark else Ink, 2.4f, FontWeight.Bold)
        Label(look.sub, if (go) InkDark else if (s.react == React.RESULT) EmeraldText else Muted, 0.88f)
        Row(Modifier.fillMaxWidth().height(50.dp), Arrangement.spacedBy(12.dp), Alignment.Bottom) {
            Row(Modifier.weight(1f).height(46.dp), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
                repeat(8) { i ->
                    val ms = s.reactHistory.getOrElse(i) { 0 }
                    val h = if (ms == 0) 6f else ((450 - ms) * 0.14f).coerceIn(12f, 44f)
                    val c = if (ms == 0) Surface2 else if (i == s.reactHistory.lastIndex) Emerald else Color(21, 94, 71)
                    Box(Modifier.size(14.dp, h.dp).background(c, RoundedCornerShape(4.dp)))
                }
            }
            Mini("BEST", if (s.reactBest > 0) "${s.reactBest} ms" else "--", Emerald, 1.05f)
            Mini("AVG", if (s.reactHistory.isEmpty()) "--" else "${s.reactHistory.sum() / s.reactHistory.size} ms", Ink, 1.05f)
        }
    }
    Column(Modifier.fillMaxWidth().box(Surface1, Border1, 24.dp).padding(18.dp), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Label("COMPOSE CONSTELLATION", Cyan, 0.78f, FontWeight.Bold)
            val fps by remember { derivedStateOf { (s.fps + 0.5f).toInt() } }
            Label("$fps FPS", Emerald, 0.85f, FontWeight.Bold)
        }
        Canvas(Modifier.size(332.dp, 196.dp).pointerInput(Unit) {
            awaitEachGesture {
                var change = awaitFirstDown()
                while (change.pressed) {
                    s.orbitX = change.position.x
                    s.orbitY = change.position.y
                    s.orbitActive = true
                    change.consume()
                    change = awaitPointerEvent().changes.first()
                }
                s.orbitActive = false
            }
        }) { constellation(s) }
        Label("Tap or drag inside the canvas to attract nodes", Muted, 0.8f)
    }
    Row(Modifier.fillMaxWidth().box(Surface1, Border1, 20.dp).padding(16.dp, 14.dp)) {
        val frame by remember { derivedStateOf { (s.frameMs * 10 + 0.5f).toLong() } }
        Box(Modifier.weight(1f)) { Mini("ENGINE", "Kotlin 2.0", Ink, 1.02f, 4.dp) }
        Box(Modifier.weight(1f)) { Mini("RENDERER", "Compose", Cyan, 1.02f, 4.dp) }
        Mini("FRAME", "${tenths(frame)} ms", Emerald, 1.02f, 4.dp)
    }
}

private fun DrawScope.constellation(s: PulseState) {
    val at = if (s.orbitActive) Offset(s.orbitX, s.orbitY) else center
    val t = s.clock
    ring(82f, 1.5f, Color(30, 41, 59))
    ring(48f, 1f, Color(51, 65, 85))
    ring(10f, 6f, Crimson, at)
    ring(18f, 1.5f, CrimsonGlow, at)
    val pull = if (s.orbitActive) 0.34f else 0f
    for (i in 0 until 10) {
        val even = i % 2 == 0
        val base = polar(if (even) 82f else 48f, t * (if (even) 0.75f + i * 0.05f else -1.1f - i * 0.04f) + i * 0.6283f)
        val p = base + (at - base) * pull
        drawLine(Cyan.copy(alpha = 0.22f), at, p, 1.dp.toPx())
        ring(4f, 4f, when (i % 3) { 0 -> Cyan; 1 -> Emerald; else -> Amber }, p)
    }
}

private fun Modifier.box(bg: Color, line: Color, shape: Shape, width: Dp = 1.dp) = background(bg, shape).border(width, line, shape)
private fun Modifier.box(bg: Color, line: Color, radius: Dp, width: Dp = 1.dp) = box(bg, line, RoundedCornerShape(radius), width)
private fun Modifier.tap(onClick: () -> Unit) = clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)

@Composable
private fun Label(text: String, color: Color, scale: Float, weight: FontWeight = FontWeight.Normal) =
    BasicText(text, style = TextStyle(color, (14 * scale).sp, weight), maxLines = 1, softWrap = false)

@Composable
private fun Mini(label: String, value: String, color: Color, scale: Float, gap: Dp = 2.dp) =
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        Label(label, Muted, 0.72f, FontWeight.SemiBold)
        Label(value, color, scale, FontWeight.Bold)
    }

@Composable
private fun RowScope.Chip(label: String, active: Boolean, bg: Color, fg: Color, onClick: () -> Unit) =
    Box(
        Modifier.weight(1f).height(38.dp).box(animateColorAsState(if (active) bg else Surface1).value, animateColorAsState(if (active) fg else Border1).value, CircleShape).tap(onClick),
        Alignment.Center,
    ) { Label(label, if (active) fg else Muted, 0.86f, if (active) FontWeight.SemiBold else FontWeight.Medium) }

@Composable
private fun RowScope.Stat(label: String, value: String, color: Color) =
    Box(Modifier.weight(1f).box(Surface1, Border1, 20.dp).padding(14.dp)) { Mini(label, value, color, 1.45f, 6.dp) }

@Composable
private fun Action(label: String, bg: Color, fg: Color, line: Color, modifier: Modifier, onClick: () -> Unit) =
    Box(modifier.height(56.dp).box(bg, line, 18.dp).tap(onClick), Alignment.Center) { Label(label, fg, 1.02f, FontWeight.SemiBold) }

@Composable
private fun RowScope.TabItem(s: PulseState, label: String, id: Int) {
    val active = s.tab == id
    Column(
        Modifier.weight(1f).height(52.dp)
            .box(animateColorAsState(if (active) CrimsonSoft else Color.Transparent).value, animateColorAsState(if (active) Crimson else Color.Transparent).value, 18.dp)
            .tap { s.tab = id },
        Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(8.dp).background(if (active) Crimson else Subtle, CircleShape))
        Label(label, if (active) Ink else Muted, 0.85f, if (active) FontWeight.SemiBold else FontWeight.Medium)
    }
}
