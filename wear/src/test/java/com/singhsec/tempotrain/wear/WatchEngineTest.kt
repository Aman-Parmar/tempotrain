package com.singhsec.tempotrain.wear

import com.singhsec.tempotrain.wear.domain.IntervalConfig
import com.singhsec.tempotrain.wear.domain.IntervalEngine
import com.singhsec.tempotrain.wear.domain.Phase
import com.singhsec.tempotrain.wear.domain.formatClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private fun started(config: IntervalConfig): IntervalEngine =
        IntervalEngine(config).also { it.start() }

    @Test fun initialStateIsReadyAndNotRunning() {
        val e = IntervalEngine(IntervalConfig("Tabata", 20, 10, 8))
        assertEquals(Phase.READY, e.state.phase)
        assertEquals(5, e.state.secondsLeft)
        assertEquals(1, e.state.round)
        assertEquals(1, e.state.set)
        assertEquals(0, e.state.elapsedSec)
        assertFalse(e.state.running)
        assertEquals(0, e.state.amrapRounds)
        // Ticking before start is a no-op.
        assertTrue(e.tick().isEmpty())
        assertEquals(5, e.state.secondsLeft)
        assertEquals(0, e.state.elapsedSec)
    }

    @Test fun readyTransitionsToWorkWithPhaseChangeCue() {
        val e = started(IntervalConfig("HIIT", 40, 20, 3, prepareSec = 2))
        assertEquals(listOf(IntervalEngine.Cue.COUNTDOWN_BEEP), e.tick()) // 2 -> 1
        val cues = e.tick()
        assertEquals(listOf(IntervalEngine.Cue.PHASE_CHANGE), cues)
        assertEquals(Phase.WORK, e.state.phase)
        assertEquals(40, e.state.secondsLeft)
        assertEquals(2, e.state.elapsedSec)
    }

    @Test fun countdownBeepsAtThreeTwoOneOnly() {
        val e = started(IntervalConfig("HIIT", 10, 5, 1, prepareSec = 0))
        val cuesBySecond = mutableListOf<List<IntervalEngine.Cue>>()
        repeat(10) { cuesBySecond += e.tick() }
        // secondsLeft 9..4 silent, 3/2/1 beep, transition tick finishes.
        assertTrue(cuesBySecond.subList(0, 6).all { it.isEmpty() })
        assertEquals(listOf(IntervalEngine.Cue.COUNTDOWN_BEEP), cuesBySecond[6])
        assertEquals(listOf(IntervalEngine.Cue.COUNTDOWN_BEEP), cuesBySecond[7])
        assertEquals(listOf(IntervalEngine.Cue.COUNTDOWN_BEEP), cuesBySecond[8])
        assertEquals(listOf(IntervalEngine.Cue.FINISH), cuesBySecond[9])
        assertEquals(Phase.DONE, e.state.phase)
    }

    @Test fun fullTabataDurationAndNoRestAfterFinalRound() {
        val e = started(IntervalConfig("Tabata", 20, 10, 8))
        var rests = 0
        var guard = 0
        while (e.state.phase != Phase.DONE && guard++ < 1000) {
            val before = e.state.phase
            e.tick()
            if (before != Phase.REST && e.state.phase == Phase.REST) rests++
        }
        assertEquals(7, rests)
        assertEquals(8, e.state.round)
        assertEquals(0, e.state.secondsLeft)
        assertFalse(e.state.running)
        // 5 prepare + 8*20 work + 7*10 rest.
        assertEquals(235, e.state.elapsedSec)
    }

    @Test fun emomShapeAndTotalDuration() {
        val e = started(IntervalConfig("EMOM 10", 40, 20, 10))
        e.advance(10_000)
        assertEquals(Phase.DONE, e.state.phase)
        assertEquals(10, e.state.round)
        assertEquals(5 + 10 * 40 + 9 * 20, e.state.elapsedSec)
    }

    @Test fun pauseFreezesElapsedAndResumeContinues() {
        val e = started(IntervalConfig("HIIT", 40, 20, 10))
        repeat(6) { e.tick() }
        e.pause()
        val frozen = e.state
        repeat(5) { assertTrue(e.tick().isEmpty()) }
        assertEquals(frozen, e.state)
        e.start()
        e.tick()
        assertEquals(frozen.secondsLeft - 1, e.state.secondsLeft)
        assertEquals(frozen.elapsedSec + 1, e.state.elapsedSec)
    }

    @Test fun zeroRestGoesStraightToNextRound() {
        val e = started(IntervalConfig("Sprint", 3, 0, 3, prepareSec = 0))
        repeat(3) { e.tick() }
        assertEquals(Phase.WORK, e.state.phase)
        assertEquals(2, e.state.round)
        assertEquals(3, e.state.secondsLeft)
        repeat(6) { e.tick() }
        assertEquals(Phase.DONE, e.state.phase)
        assertEquals(3, e.state.round)
        assertEquals(9, e.state.elapsedSec)
    }

    @Test fun setsInsertSetRestAndResetRound() {
        val e = started(IntervalConfig("Tabata x2", 2, 1, 2, sets = 2, setRestSec = 4, prepareSec = 0))
        repeat(2 + 1 + 2) { e.tick() } // work, rest, work -> set rest
        assertEquals(Phase.SET_REST, e.state.phase)
        assertEquals(4, e.state.secondsLeft)
        assertEquals(1, e.state.set)
        repeat(4) { e.tick() }
        assertEquals(Phase.WORK, e.state.phase)
        assertEquals(2, e.state.set)
        assertEquals(1, e.state.round)
        e.advance(100)
        assertEquals(Phase.DONE, e.state.phase)
        assertEquals(2, e.state.set)
        assertEquals(2, e.state.round)
    }

    @Test fun zeroSetRestSkipsStraightToNextSet() {
        val e = started(IntervalConfig("Sets", 2, 0, 1, sets = 3, setRestSec = 0, prepareSec = 0))
        repeat(2) { e.tick() }
        assertEquals(Phase.WORK, e.state.phase)
        assertEquals(2, e.state.set)
        assertEquals(2, e.state.secondsLeft)
        repeat(4) { e.tick() }
        assertEquals(Phase.DONE, e.state.phase)
        assertEquals(3, e.state.set)
        assertEquals(6, e.state.elapsedSec)
    }

    @Test fun skipFromEveryPhase() {
        val e = IntervalEngine(IntervalConfig("Tabata x2", 20, 10, 2, sets = 2, setRestSec = 60))
        assertEquals(listOf(IntervalEngine.Cue.PHASE_CHANGE), e.skip()) // READY -> WORK
        assertEquals(Phase.WORK, e.state.phase)
        assertEquals(20, e.state.secondsLeft)
        e.skip(); assertEquals(Phase.REST, e.state.phase)
        e.skip()
        assertEquals(Phase.WORK, e.state.phase)
        assertEquals(2, e.state.round)
        e.skip(); assertEquals(Phase.SET_REST, e.state.phase)
        assertEquals(60, e.state.secondsLeft)
        e.skip()
        assertEquals(Phase.WORK, e.state.phase)
        assertEquals(2, e.state.set)
        assertEquals(1, e.state.round)
        e.skip(); assertEquals(Phase.REST, e.state.phase)
        e.skip(); assertEquals(2, e.state.round)
        assertEquals(listOf(IntervalEngine.Cue.FINISH), e.skip())
        assertEquals(Phase.DONE, e.state.phase)
        assertFalse(e.state.running)
        // Skip after DONE and ticks after DONE are no-ops.
        assertTrue(e.skip().isEmpty())
        assertTrue(e.tick().isEmpty())
        assertEquals(Phase.DONE, e.state.phase)
    }

    @Test fun skipWhilePausedStaysPausedAndKeepsElapsed() {
        val e = started(IntervalConfig("HIIT", 40, 20, 3))
        repeat(7) { e.tick() } // 5 prepare + 2 work
        e.pause()
        e.skip()
        assertEquals(Phase.REST, e.state.phase)
        assertFalse(e.state.running)
        assertEquals(7, e.state.elapsedSec)
        assertEquals(20, e.state.secondsLeft)
    }

    @Test fun resetRestoresInitialAndClearsAmrap() {
        val e = started(IntervalConfig("AMRAP 12", 720, 0, 1, amrap = true))
        repeat(10) { e.tick() }
        e.addAmrapRound(); e.addAmrapRound()
        e.reset()
        assertEquals(Phase.READY, e.state.phase)
        assertEquals(5, e.state.secondsLeft)
        assertEquals(0, e.state.elapsedSec)
        assertEquals(0, e.state.amrapRounds)
        assertFalse(e.state.running)
    }

    @Test fun startAfterDoneRestartsFromPrepare() {
        val e = started(IntervalConfig("HIIT", 2, 0, 1, prepareSec = 1))
        e.advance(10)
        assertEquals(Phase.DONE, e.state.phase)
        e.start()
        assertEquals(Phase.READY, e.state.phase)
        assertEquals(1, e.state.secondsLeft)
        assertTrue(e.state.running)
        assertEquals(0, e.state.elapsedSec)
    }

    @Test fun amrapRoundsOnlyCountDuringWork() {
        val e = IntervalEngine(IntervalConfig("AMRAP 12", 720, 0, 1, amrap = true))
        e.addAmrapRound() // READY: ignored
        assertEquals(0, e.state.amrapRounds)
        e.start()
        repeat(5) { e.tick() }
        assertEquals(Phase.WORK, e.state.phase)
        e.addAmrapRound(); e.addAmrapRound(); e.addAmrapRound()
        assertEquals(3, e.state.amrapRounds)
        e.pause()
        e.addAmrapRound() // paused WORK still counts (UI shows the button)
        assertEquals(4, e.state.amrapRounds)
        e.start()
        assertEquals(listOf(IntervalEngine.Cue.FINISH), e.skip())
        e.addAmrapRound() // DONE: ignored, session already logged
        assertEquals(4, e.state.amrapRounds)
    }

    @Test fun amrapFullDurationFinishesWithRoundsKept() {
        val e = started(IntervalConfig("AMRAP 12", 720, 0, 1, amrap = true))
        repeat(5) { e.tick() }
        repeat(7) { e.addAmrapRound() }
        val cues = e.advance(720)
        assertEquals(Phase.DONE, e.state.phase)
        assertEquals(7, e.state.amrapRounds)
        assertEquals(725, e.state.elapsedSec)
        assertTrue(IntervalEngine.Cue.FINISH in cues)
    }

    @Test fun nonAmrapIgnoresAmrapRounds() {
        val e = started(IntervalConfig("Tabata", 20, 10, 8))
        repeat(5) { e.tick() }
        e.addAmrapRound()
        assertEquals(0, e.state.amrapRounds)
    }

    @Test fun advanceZeroNegativeAndPausedAreNoOps() {
        val e = started(IntervalConfig("Tabata", 20, 10, 8))
        val before = e.state
        assertTrue(e.advance(0).isEmpty())
        assertTrue(e.advance(-30).isEmpty())
        assertEquals(before, e.state)
        e.pause()
        assertTrue(e.advance(60).isEmpty())
        assertEquals(before.copy(running = false), e.state)
    }

    @Test fun advanceMatchesTicksAcrossSets() {
        val config = IntervalConfig("Tabata x2", 20, 10, 8, sets = 2, setRestSec = 60)
        val a = started(config); val b = started(config)
        repeat(300) { a.tick() }
        b.advance(300)
        assertEquals(a.state, b.state)
        assertEquals(Phase.WORK, b.state.phase)
        assertEquals(2, b.state.set)
    }

    @Test fun advanceExactlyToPhaseBoundary() {
        val e = started(IntervalConfig("Tabata", 20, 10, 8))
        val cues = e.advance(5)
        assertEquals(Phase.WORK, e.state.phase)
        assertEquals(20, e.state.secondsLeft)
        assertEquals(listOf(IntervalEngine.Cue.PHASE_CHANGE), cues)
        e.advance(20)
        assertEquals(Phase.REST, e.state.phase)
        assertEquals(10, e.state.secondsLeft)
    }

    @Test fun advanceCoalescesCountdownBeeps() {
        // Ends mid-countdown: exactly one beep survives.
        val e = started(IntervalConfig("HIIT", 40, 20, 3))
        val cues = e.advance(4) // prepare 5 -> 1, beeping at 3/2/1
        assertEquals(listOf(IntervalEngine.Cue.COUNTDOWN_BEEP), cues)
        assertEquals(1, e.state.secondsLeft)
        // Beeps followed by a phase change are dropped, change is kept.
        val f = started(IntervalConfig("HIIT", 40, 20, 3))
        assertEquals(listOf(IntervalEngine.Cue.PHASE_CHANGE), f.advance(5))
    }

    @Test fun advanceKeepsEveryPhaseChange() {
        val e = started(IntervalConfig("Sprint", 2, 1, 3, prepareSec = 1))
        val cues = e.advance(100)
        // READY->WORK, WORK->REST, REST->WORK, WORK->REST, REST->WORK, FINISH.
        assertEquals(5, cues.count { it == IntervalEngine.Cue.PHASE_CHANGE })
        assertEquals(1, cues.count { it == IntervalEngine.Cue.FINISH })
        assertEquals(Phase.DONE, e.state.phase)
        assertEquals(1 + 3 * 2 + 2 * 1, e.state.elapsedSec)
    }

    @Test fun hugeAdvanceStopsAtDoneWithoutOvershoot() {
        val e = started(IntervalConfig("Tabata", 20, 10, 8))
        e.advance(Int.MAX_VALUE)
        assertEquals(Phase.DONE, e.state.phase)
        assertEquals(235, e.state.elapsedSec)
    }

    @Test fun zeroPrepareStartsInWork() {
        val e = IntervalEngine(IntervalConfig("HIIT", 40, 20, 3, prepareSec = 0))
        assertEquals(Phase.WORK, e.state.phase)
        assertEquals(40, e.state.secondsLeft)
        e.start(); e.tick()
        assertEquals(39, e.state.secondsLeft)
        e.reset()
        assertEquals(Phase.WORK, e.state.phase)
        assertEquals(40, e.state.secondsLeft)
    }

    @Test fun degenerateConfigIsCoercedNotStuck() {
        val e = started(IntervalConfig("Bad", 0, -5, 0, sets = 0, setRestSec = -1, prepareSec = -3))
        assertEquals(Phase.WORK, e.state.phase)
        assertEquals(1, e.state.secondsLeft)
        e.tick()
        assertEquals(Phase.DONE, e.state.phase)
        assertEquals(1, e.state.round)
        assertEquals(1, e.state.set)
    }

    @Test fun formatClockValues() {
        assertEquals("0:00", formatClock(0))
        assertEquals("0:00", formatClock(-90))
        assertEquals("0:09", formatClock(9))
        assertEquals("0:59", formatClock(59))
        assertEquals("1:00", formatClock(60))
        assertEquals("1:01", formatClock(61))
        assertEquals("10:00", formatClock(600))
        assertEquals("12:00", formatClock(720))
        assertEquals("59:59", formatClock(3599))
        assertEquals("60:00", formatClock(3600))
    }
}
