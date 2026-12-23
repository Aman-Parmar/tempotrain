package com.singhsec.tempotrain.wear

import com.singhsec.tempotrain.wear.domain.IntervalConfig
import com.singhsec.tempotrain.wear.domain.IntervalEngine
import com.singhsec.tempotrain.wear.domain.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchEngineTest {
    @Test fun tabataOnWatch() {
        val e = IntervalEngine(IntervalConfig("Tabata", 20, 10, 8))
        e.start()
        repeat(5) { e.tick() }
        assertEquals(Phase.WORK, e.state.phase)
        repeat(20) { e.tick() }
        assertEquals(Phase.REST, e.state.phase)
        var guard = 0
        while (e.state.phase != Phase.DONE && guard++ < 400) e.tick()
        assertEquals(Phase.DONE, e.state.phase)
        assertEquals(8, e.state.round)
    }
    @Test fun pauseHolds() {
        val e = IntervalEngine(IntervalConfig("HIIT", 40, 20, 10))
        e.start(); repeat(6) { e.tick() }
        e.pause()
        val left = e.state.secondsLeft
        e.tick()
        assertEquals(left, e.state.secondsLeft)
    }

    @Test fun advanceCatchUpMatchesTicks() {
        val a = IntervalEngine(IntervalConfig("Tabata", 20, 10, 8)); a.start()
        val b = IntervalEngine(IntervalConfig("Tabata", 20, 10, 8)); b.start()
        repeat(100) { a.tick() }
        b.advance(100)
        assertEquals(a.state, b.state)
        val c = IntervalEngine(IntervalConfig("Tabata", 20, 10, 8)); c.start()
        val cues = c.advance(10_000)
        assertEquals(Phase.DONE, c.state.phase)
        assertTrue(IntervalEngine.Cue.FINISH in cues)
        assertTrue(cues.count { it == IntervalEngine.Cue.COUNTDOWN_BEEP } <= 1)
    }
}
