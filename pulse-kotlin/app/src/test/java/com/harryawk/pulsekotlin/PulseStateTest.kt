package com.harryawk.pulsekotlin

import org.junit.Assert.assertEquals
import org.junit.Test

private const val MS = 1_000_000L

class PulseStateTest {
    private fun PulseState.run(fromMs: Long, toMs: Long) { for (t in fromMs..toMs step 10) advance(t * MS) }

    @Test fun breathPhasesAndCyclesMatchBlood() {
        val s = PulseState()
        s.run(1, 16_501)
        assertEquals(1L, s.breathCycles)
        val box = breathPatterns[0]
        assertEquals(listOf("INHALE", "HOLD", "EXHALE", "REST"), listOf(1000L, 5000L, 9000L, 13000L).map { breathReadout(box, it, true).phase })
        assertEquals("3.8", tenths(box.bpmTenths))
    }

    @Test fun focusCountsDownAndCompletes() {
        val s = PulseState()
        s.selectPreset(3)
        s.toggleFocus()
        s.focusRemaining = 1000
        s.run(1, 1501)
        assertEquals(1L, s.focusSessions)
        assertEquals(5L, s.focusMinutes)
        assertEquals("05:00", mmss(300_000))
    }

    @Test fun reactionFalseStartAndScore() {
        val s = PulseState()
        s.run(1, 11)
        s.tapReaction(); s.tapReaction()
        assertEquals(React.TOO_SOON, s.react)
        s.tapReaction()
        var t = 21L
        while (s.react == React.WAITING) { s.advance(t * MS); t += 10 }
        s.advance((t + 190) * MS)
        s.tapReaction()
        assertEquals(200, s.reactLast)
        repeat(9) { s.record(100 + it) }
        assertEquals(8, s.reactHistory.size)
        assertEquals(100, s.reactBest)
    }
}
