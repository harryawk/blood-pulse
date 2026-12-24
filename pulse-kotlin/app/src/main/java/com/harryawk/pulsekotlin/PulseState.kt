package com.harryawk.pulsekotlin

import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.random.Random

const val TAB_BREATHE = 0
const val TAB_FOCUS = 1
const val TAB_LAB = 2

enum class React { IDLE, WAITING, GO, TOO_SOON, RESULT }

class BreathPattern(val name: String, val inhale: Long, val hold1: Long, val exhale: Long, val hold2: Long, val caption: String) {
    val cycle = inhale + hold1 + exhale + hold2
    val bpmTenths = (600_000 + cycle / 2) / cycle
}

val breathPatterns = listOf(
    BreathPattern("Box 4-4", 4000, 4000, 4000, 4000, "4s Inhale · 4s Hold · 4s Exhale · 4s Hold"),
    BreathPattern("4-7-8", 4000, 7000, 8000, 0, "4s Inhale · 7s Hold · 8s Exhale"),
    BreathPattern("Flow", 4000, 2000, 4000, 0, "4s Inhale · 2s Hold · 4s Exhale"),
    BreathPattern("Deep", 5000, 0, 5000, 0, "5s Inhale · 5s Exhale · Coherent rhythm"),
)

class FocusPreset(val label: String, val title: String, val ms: Long)

val focusPresets = listOf(
    FocusPreset("15m", "SPRINT SESSION", 900_000),
    FocusPreset("25m Flow", "FLOW SESSION", 1_500_000),
    FocusPreset("45m", "DEEP WORK", 2_700_000),
    FocusPreset("5m Break", "SHORT BREAK", 300_000),
)

data class BreathReadout(val phase: String, val remainingTenths: Long, val expansion: Float, val cycle: Float, val cyan: Boolean)

fun breathReadout(p: BreathPattern, elapsed: Long, running: Boolean): BreathReadout {
    if (!running && elapsed == 0L) return BreathReadout("READY", p.inhale / 100, 0.35f, 0f, false)
    val pos = elapsed % p.cycle
    val cycle = pos.toFloat() / p.cycle
    if (pos < p.inhale) return BreathReadout("INHALE", (p.inhale - pos + 50) / 100, pos.toFloat() / p.inhale, cycle, false)
    val h1 = pos - p.inhale
    if (h1 < p.hold1) return BreathReadout("HOLD", (p.hold1 - h1 + 50) / 100, 1f, cycle, true)
    val ex = h1 - p.hold1
    if (ex < p.exhale) return BreathReadout("EXHALE", (p.exhale - ex + 50) / 100, 1f - ex.toFloat() / p.exhale, cycle, true)
    return BreathReadout("REST", (p.hold2 - (ex - p.exhale) + 50) / 100, 0f, cycle, false)
}

/** Same state machine as state.blood; each field is Compose state so only its readers update. */
class PulseState {
    var tab by mutableIntStateOf(TAB_BREATHE)
    var nowNs = 0L
    private var lastTickNs = 0L
    var frameMs by mutableFloatStateOf(8.3f)
    var fps by mutableFloatStateOf(60f)

    var pattern by mutableIntStateOf(0)
    var breathRunning by mutableStateOf(true)
    var breathElapsed by mutableLongStateOf(0L)
    var breathCycles by mutableLongStateOf(0L)
    var breathTotal by mutableLongStateOf(0L)

    var preset by mutableIntStateOf(1)
    var focusRunning by mutableStateOf(false)
    var focusTotal by mutableLongStateOf(1_500_000L)
    var focusRemaining by mutableLongStateOf(1_500_000L)
    var focusSessions by mutableLongStateOf(0L)
    var focusMinutes by mutableLongStateOf(0L)

    var react by mutableStateOf(React.IDLE)
    private var reactWaitNs = 0L
    private var reactGoNs = 0L
    var reactLast by mutableIntStateOf(0)
    var reactBest by mutableIntStateOf(0)
    var reactHistory by mutableStateOf(emptyList<Int>())

    var orbitX by mutableFloatStateOf(0f)
    var orbitY by mutableFloatStateOf(0f)
    var orbitActive by mutableStateOf(false)
    var clock by mutableFloatStateOf(0f)

    val wantsFrames: Boolean
        get() = (tab == TAB_BREATHE && breathRunning) || (tab == TAB_FOCUS && focusRunning) ||
            tab == TAB_LAB || react == React.WAITING

    fun advance(now: Long) {
        val prev = lastTickNs
        if (now < prev) return
        nowNs = now
        lastTickNs = now
        if (react == React.WAITING && now >= reactWaitNs) {
            react = React.GO
            reactGoNs = now
        }
        if (prev == 0L) return
        val dt = (now - prev) / 1_000_000f
        if (dt in 1f..250f) {
            frameMs = frameMs * 0.88f + dt * 0.12f
            fps = minOf(240f, 1000f / frameMs)
        }
        val step = minOf(250L, (now - prev) / 1_000_000)
        clock += step * 0.001f
        if (breathRunning) {
            val cycle = breathPatterns[pattern].cycle
            val before = breathElapsed / cycle
            breathElapsed += step
            breathTotal += step
            breathCycles += breathElapsed / cycle - before
        }
        if (focusRunning) {
            if (step >= focusRemaining) {
                focusRemaining = 0
                focusRunning = false
                focusSessions++
                focusMinutes += focusTotal / 60_000
            } else focusRemaining -= step
        }
    }

    fun selectPattern(i: Int) { pattern = i; breathElapsed = 0 }
    fun resetBreath() { breathRunning = false; breathElapsed = 0; breathCycles = 0; breathTotal = 0 }
    fun selectPreset(i: Int) { preset = i; resetFocus() }
    fun toggleFocus() { if (focusRemaining == 0L) focusRemaining = focusTotal; focusRunning = !focusRunning }
    fun addFiveMinutes() { focusTotal += 300_000; focusRemaining += 300_000 }
    fun resetFocus() { focusTotal = focusPresets[preset].ms; focusRemaining = focusTotal; focusRunning = false }

    fun tapReaction() {
        when (react) {
            React.WAITING -> react = React.TOO_SOON
            React.GO -> { record(((nowNs - reactGoNs) / 1_000_000).toInt()); react = React.RESULT }
            else -> { reactWaitNs = nowNs + (1400 + Random.nextLong(2400)) * 1_000_000; react = React.WAITING }
        }
    }

    fun record(ms: Int) {
        val v = ms.coerceIn(1, 9999)
        reactLast = v
        if (reactBest == 0 || v < reactBest) reactBest = v
        reactHistory = (reactHistory + v).takeLast(8)
    }

    fun save(b: Bundle) {
        b.putIntArray("i", intArrayOf(tab, pattern, preset, reactLast, reactBest))
        b.putBooleanArray("b", booleanArrayOf(breathRunning, focusRunning))
        b.putLongArray("l", longArrayOf(breathCycles, breathTotal, focusTotal, focusRemaining, focusSessions, focusMinutes))
        b.putIntArray("h", reactHistory.toIntArray())
    }

    fun restore(b: Bundle) {
        val i = b.getIntArray("i") ?: return
        val f = b.getBooleanArray("b") ?: return
        val l = b.getLongArray("l") ?: return
        tab = i[0]; pattern = i[1]; preset = i[2]; reactLast = i[3]; reactBest = i[4]
        breathRunning = f[0]; focusRunning = f[1]
        breathCycles = l[0]; breathTotal = l[1]; focusTotal = l[2]
        focusRemaining = l[3]; focusSessions = l[4]; focusMinutes = l[5]
        reactHistory = b.getIntArray("h")?.toList().orEmpty()
    }
}

fun reactionVerdict(ms: Int) = when {
    ms < 180 -> "Lightning fast! Tap to try again."
    ms < 240 -> "Sharp reflexes! Tap to run again."
    ms < 320 -> "Solid reaction. Tap to beat your best."
    else -> "Warming up — tap to run again."
}

fun two(v: Long) = if (v < 10) "0$v" else "$v"
fun tenths(v: Long) = "${v / 10}.${v % 10}"
fun mmss(ms: Long): String { val s = (ms + 999) / 1000; return "${two(s / 60)}:${two(s % 60)}" }
