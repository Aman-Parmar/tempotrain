package com.singhsec.tempotrain

import com.singhsec.tempotrain.data.Exporter
import com.singhsec.tempotrain.data.Exercise
import com.singhsec.tempotrain.data.Routine
import com.singhsec.tempotrain.data.RoutineExercise
import com.singhsec.tempotrain.data.Session
import com.singhsec.tempotrain.data.SetLog
import com.singhsec.tempotrain.domain.IntervalConfig
import com.singhsec.tempotrain.domain.IntervalEngine
import com.singhsec.tempotrain.domain.IntervalMode
import com.singhsec.tempotrain.domain.OneRepMax
import com.singhsec.tempotrain.domain.Overload
import com.singhsec.tempotrain.domain.Phase
import com.singhsec.tempotrain.domain.Plates
import com.singhsec.tempotrain.domain.PrDetection
import com.singhsec.tempotrain.domain.PrKind
import com.singhsec.tempotrain.domain.RestTimer
import com.singhsec.tempotrain.domain.SetPerformance
import com.singhsec.tempotrain.domain.Streaks
import com.singhsec.tempotrain.domain.Units
import com.singhsec.tempotrain.domain.Warmup
import com.singhsec.tempotrain.domain.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
    @Test fun unitConversionRoundTrip() {
        assertEquals(100.0, Units.lbToKg(Units.kgToLb(100.0)), 1e-9)
        assertEquals(45.359237, Units.lbToKg(100.0), 1e-6)
        assertEquals("100 kg", Units.format(100.0, WeightUnit.KG))
        assertEquals(102.5, Units.roundToIncrement(101.4, 2.5), 1e-9)
    }

    @Test fun oneRepMaxFormulas() {
        assertEquals(100.0, OneRepMax.epley(100.0, 1), 1e-9)
        assertEquals(116.666, OneRepMax.epley(100.0, 5), 0.01)
        assertEquals(112.5, OneRepMax.brzycki(100.0, 5), 1e-9)
        assertEquals(0.0, OneRepMax.brzycki(100.0, 37), 1e-9)
        assertEquals(85.714, OneRepMax.weightForReps(100.0, 5), 0.01)
    }

    @Test fun plateCalculator() {
        val plan = Plates.plan(100.0, 20.0)
        assertEquals(listOf(25.0, 15.0), plan.perSide)
        assertEquals(100.0, plan.achievedKg, 1e-9)
        // 101 kg loads exactly with a 0.5 plate per side
        assertEquals(101.0, Plates.plan(101.0, 20.0).achievedKg, 1e-9)
        val odd = Plates.plan(100.4, 20.0)
        assertEquals(100.0, odd.achievedKg, 1e-9)
        assertEquals(0.4, odd.remainderKg, 1e-9)
        assertTrue(Plates.plan(20.0, 20.0).perSide.isEmpty())
    }

    @Test fun warmupRamp() {
        val ramp = Warmup.ramp(100.0, 20.0)
        assertEquals(20.0, ramp.first().weightKg, 1e-9)
        assertTrue(ramp.all { it.weightKg < 100.0 })
        assertTrue(ramp.zipWithNext().all { (a, b) -> a.weightKg < b.weightKg })
        assertEquals(1, Warmup.ramp(20.0, 20.0).size)
    }

    @Test fun overloadRules() {
        // hit top of range, easy RPE -> add weight
        val up = Overload.suggest(listOf(SetPerformance(60.0, 12, 8.0), SetPerformance(60.0, 12, 8.5)), 8, 12)!!
        assertEquals(62.5, up.weightKg, 1e-9); assertEquals(8, up.reps)
        // hit top but hard -> hold
        val hold = Overload.suggest(listOf(SetPerformance(60.0, 12, 9.5)), 8, 12)!!
        assertEquals(60.0, hold.weightKg, 1e-9); assertEquals(12, hold.reps)
        // inside range -> +1 rep
        val rep = Overload.suggest(listOf(SetPerformance(60.0, 10, 8.0)), 8, 12)!!
        assertEquals(60.0, rep.weightKg, 1e-9); assertEquals(11, rep.reps)
        // below range -> -5%
        val down = Overload.suggest(listOf(SetPerformance(100.0, 5, 9.0)), 8, 12)!!
        assertEquals(95.0, down.weightKg, 1e-9); assertEquals(8, down.reps)
        assertEquals(null, Overload.suggest(emptyList(), 8, 12))
    }

    @Test fun prDetection() {
        val prior = listOf(SetPerformance(100.0, 5, 8.0))
        val prs = PrDetection.detect("Squat", listOf(SetPerformance(102.5, 5, 8.0)), prior)
        assertTrue(prs.any { it.kind == PrKind.WEIGHT })
        assertTrue(prs.any { it.kind == PrKind.ESTIMATED_1RM })
        // first ever session is a baseline, not a PR
        assertTrue(PrDetection.detect("Squat", listOf(SetPerformance(100.0, 5, null)), emptyList()).isEmpty())
        // no improvement -> no PR
        assertTrue(PrDetection.detect("Squat", listOf(SetPerformance(95.0, 5, 8.0)), prior).isEmpty())
        // reps PR at same weight
        val repPr = PrDetection.detect("Squat", listOf(SetPerformance(100.0, 7, 9.0)), prior)
        assertTrue(repPr.any { it.kind == PrKind.REPS_AT_WEIGHT })
    }

    @Test fun restTimerMath() {
        assertEquals(90, RestTimer.remainingSec(1_000, 90, 1_000))
        assertEquals(60, RestTimer.remainingSec(1_000, 90, 31_000))
        assertEquals(0, RestTimer.remainingSec(1_000, 90, 999_000))
        assertTrue(RestTimer.isDone(1_000, 90, 91_000))
    }

    @Test fun streaks() {
        assertEquals(3, Streaks.currentStreak(setOf(10L, 11L, 12L), 12L))
        assertEquals(3, Streaks.currentStreak(setOf(10L, 11L, 12L), 13L)) // yesterday counts
        assertEquals(0, Streaks.currentStreak(setOf(10L), 13L))
        assertEquals(2, Streaks.sessionsThisWeek(listOf(12L, 10L, 1L), 12L))
    }

    @Test fun tabataStateMachine() {
        val engine = IntervalEngine(IntervalConfig.tabata())
        assertEquals(Phase.READY, engine.state.phase)
        engine.start()
        repeat(5) { engine.tick() } // prepare
        assertEquals(Phase.WORK, engine.state.phase)
        assertEquals(1, engine.state.round)
        assertEquals(20, engine.state.secondsLeftInPhase)
        repeat(20) { engine.tick() }
        assertEquals(Phase.REST, engine.state.phase)
        repeat(10) { engine.tick() }
        assertEquals(Phase.WORK, engine.state.phase)
        assertEquals(2, engine.state.round)
        // run to completion: total = 5 + 8*20 + 7*10 = 235 ticks from start
        var ticks = 5 + 20 + 10
        var finishCues = 0
        while (engine.state.phase != Phase.DONE && ticks < 400) {
            finishCues += engine.tick().count { it == IntervalEngine.Cue.FINISH }
            ticks++
        }
        assertEquals(Phase.DONE, engine.state.phase)
        assertEquals(235, ticks)
        assertEquals(1, finishCues)
    }

    @Test fun intervalPauseSkipSetsAndAmrap() {
        val engine = IntervalEngine(IntervalConfig(IntervalMode.CUSTOM, 10, 5, 2, sets = 2, setRestSec = 30, prepareSec = 0))
        engine.start()
        engine.tick() // READY 0 -> WORK
        assertEquals(Phase.WORK, engine.state.phase)
        engine.pause()
        val before = engine.state.secondsLeftInPhase
        engine.tick()
        assertEquals(before, engine.state.secondsLeftInPhase) // paused: no progress
        engine.start()
        engine.skip() // -> REST
        assertEquals(Phase.REST, engine.state.phase)
        engine.skip() // -> WORK round 2
        assertEquals(2, engine.state.round)
        engine.skip() // -> SET_REST
        assertEquals(Phase.SET_REST, engine.state.phase)
        engine.skip() // -> WORK set 2 round 1
        assertEquals(2, engine.state.set); assertEquals(1, engine.state.round)

        val amrap = IntervalEngine(IntervalConfig.amrap(1))
        amrap.start(); repeat(5) { amrap.tick() }
        assertEquals(Phase.WORK, amrap.state.phase)
        amrap.addAmrapRound(); amrap.addAmrapRound()
        assertEquals(2, amrap.state.amrapRounds)
        repeat(60) { amrap.tick() }
        assertEquals(Phase.DONE, amrap.state.phase)
    }

    @Test fun emomConfig() {
        val c = IntervalConfig.emom(minutes = 10, workSec = 40)
        assertEquals(20, c.restSec)
        assertEquals(5 + 10 * 40 + 9 * 20, c.totalSec())
    }

    @Test fun exportImportRoundTrip() {
        val exercises = listOf(Exercise(1, "Squat, Barbell", "Legs", "Barbell", custom = true))
        val routines = listOf(Routine(1, "Leg Day", "Day 3", "PPL"))
        val items = listOf(RoutineExercise(1, 1, 1, "Squat, Barbell", 4, 5, 8, 100.0, 8.0, 180, "A", 0))
        val sessions = listOf(Session(1, 1, "Leg Day", 1_700_000_000_000, 1_700_003_600_000, "", "phone"))
        val sets = listOf(SetLog(1, 1, 1, "Squat, Barbell", 1, 100.0, 5, 8.0, false, "", 1_700_000_100_000))
        val json = Exporter.json(exercises, routines, items, sessions, sets)
        val imported = Exporter.parseJson(json)
        assertEquals(1, imported.exercises.size)
        assertEquals("Squat, Barbell", imported.exercises[0].name)
        assertEquals(1, imported.routines.size)
        assertEquals(100.0, imported.routines[0].second[0].targetWeightKg, 1e-9)
        assertEquals(1, imported.sessions.size)
        assertEquals(5, imported.sessions[0].second[0].reps)
        val csv = Exporter.csv(sessions, sets)
        assertTrue(csv.contains("\"Squat, Barbell\""))
        assertTrue(csv.lines().size >= 2)
    }
}
