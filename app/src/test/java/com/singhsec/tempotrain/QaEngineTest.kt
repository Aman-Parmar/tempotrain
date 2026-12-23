package com.singhsec.tempotrain

import com.singhsec.tempotrain.billing.BillingState
import com.singhsec.tempotrain.billing.Entitlement
import com.singhsec.tempotrain.billing.Products
import com.singhsec.tempotrain.data.Catalog
import com.singhsec.tempotrain.data.Exercise
import com.singhsec.tempotrain.data.Exporter
import com.singhsec.tempotrain.data.MiniJson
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
import com.singhsec.tempotrain.domain.Planning
import com.singhsec.tempotrain.domain.Plates
import com.singhsec.tempotrain.domain.PrDetection
import com.singhsec.tempotrain.domain.RestTimer
import com.singhsec.tempotrain.domain.SetPerformance
import com.singhsec.tempotrain.domain.Stats
import com.singhsec.tempotrain.domain.Streaks
import com.singhsec.tempotrain.domain.Units
import com.singhsec.tempotrain.domain.Warmup
import com.singhsec.tempotrain.domain.WeightUnit
import com.singhsec.tempotrain.domain.formatClock
import com.singhsec.tempotrain.sync.PhoneSync
import com.singhsec.tempotrain.ui.PlannedSet
import com.singhsec.tempotrain.ui.presetToConfig
import com.singhsec.tempotrain.data.IntervalPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Exhaustive QA: pure logic for every phone function. */
class QaEngineTest {

    @Test fun unitsDisplayAndSteps() {
        assertEquals("220.5 lb", Units.format(100.0, WeightUnit.LB))
        assertEquals("0 kg", Units.format(Double.NaN, WeightUnit.KG))
        assertEquals("0 lb", Units.format(Double.POSITIVE_INFINITY, WeightUnit.LB))
        assertEquals(2.5, Units.roundToIncrement(2.4, 2.5), 1e-9)
        assertEquals(7.3, Units.roundToIncrement(7.3, 0.0), 1e-9)
        assertEquals(45.359237, Units.toKg(100.0, WeightUnit.LB), 1e-6)
        assertEquals(100.0, Units.display(100.0, WeightUnit.KG), 1e-9)
    }

    @Test fun oneRepMaxEdges() {
        assertEquals(0.0, OneRepMax.epley(0.0, 5), 1e-9)
        assertEquals(0.0, OneRepMax.epley(100.0, 0), 1e-9)
        assertEquals(0.0, OneRepMax.brzycki(-1.0, 5), 1e-9)
        assertEquals(100.0, OneRepMax.weightForReps(100.0, 1), 1e-9)
        assertEquals(0.0, OneRepMax.weightForReps(0.0, 5), 1e-9)
        assertEquals(80.0, OneRepMax.percentOf1Rm(80.0, 100.0), 1e-9)
        assertEquals(0.0, OneRepMax.percentOf1Rm(80.0, 0.0), 1e-9)
    }

    @Test fun platesLbCustomAndDegenerate() {
        val lb = Plates.plan(Units.lbToKg(225.0), Units.lbToKg(45.0), Plates.LB_PLATES_KG)
        assertEquals(Units.lbToKg(225.0), lb.achievedKg, 1e-6)
        // Unsorted custom plates still load greedily.
        val custom = Plates.plan(60.0, 20.0, listOf(5.0, 20.0, 10.0))
        assertEquals(listOf(20.0), custom.perSide)
        // Zero/negative/NaN plates must not hang the calculator.
        val degenerate = Plates.plan(60.0, 20.0, listOf(0.0, -5.0, Double.NaN, 10.0))
        assertEquals(listOf(10.0, 10.0), degenerate.perSide)
        assertEquals(20.0, Plates.plan(10.0, 20.0).achievedKg, 1e-9)
    }

    @Test fun warmupEdges() {
        assertTrue(Warmup.ramp(-5.0).isEmpty())
        assertEquals(listOf(10.0), Warmup.ramp(20.0, 20.0).map { it.weightKg })
        val ramp = Warmup.ramp(60.0, 20.0)
        assertTrue(ramp.zipWithNext().all { (a, b) -> a.weightKg < b.weightKg })
        assertTrue(ramp.all { it.weightKg < 60.0 })
    }

    @Test fun overloadMixedAndInvalid() {
        assertNull(Overload.suggest(listOf(SetPerformance(60.0, 10, 8.0)), 12, 8))
        assertNull(Overload.suggest(listOf(SetPerformance(0.0, 10, 8.0)), 8, 12))
        assertNull(Overload.suggest(listOf(SetPerformance(Double.NaN, 10, 8.0)), 8, 12))
        // Only top-weight sets decide; a lighter back-off set does not block +weight.
        val up = Overload.suggest(
            listOf(SetPerformance(60.0, 12, null), SetPerformance(50.0, 12, 9.5)), 8, 12)!!
        assertEquals(62.5, up.weightKg, 1e-9)
        // One top set short of range top -> +1 rep from best.
        val rep = Overload.suggest(
            listOf(SetPerformance(60.0, 12, 8.0), SetPerformance(60.0, 9, 8.0)), 8, 12)!!
        assertEquals(60.0, rep.weightKg, 1e-9)
    }

    @Test fun prEdges() {
        assertTrue(PrDetection.detect("X", emptyList(), listOf(SetPerformance(1.0, 1, null))).isEmpty())
        assertTrue(PrDetection.detect("X", listOf(SetPerformance(0.0, 5, null)),
            listOf(SetPerformance(100.0, 5, null))).isEmpty())
        assertEquals(1000.0, PrDetection.volumeKg(
            listOf(SetPerformance(100.0, 5, null), SetPerformance(50.0, 10, null),
                SetPerformance(Double.NaN, 10, null))), 1e-9)
    }

    @Test fun streakAndWeekEdges() {
        assertEquals(0, Streaks.currentStreak(emptySet(), 100L))
        assertEquals(1, Streaks.currentStreak(setOf(100L, 98L), 100L))
        assertEquals(0, Streaks.currentStreak(setOf(101L), 100L)) // future only
        assertEquals(3, Streaks.sessionsThisWeek(listOf(100L, 100L, 94L, 93L), 100L))
        assertEquals(0, RestTimer.remainingSec(0, 0, 1000))
        assertTrue(RestTimer.isDone(0, 0, 0))
        assertEquals("0:00", formatClock(-5))
        assertEquals("61:01", formatClock(3661))
    }

    @Test fun intervalConfigNormalizationAndTotals() {
        val wild = IntervalConfig(IntervalMode.CUSTOM, -1, 99999, 0, sets = 99,
            setRestSec = -5, prepareSec = 999).normalized()
        assertEquals(1, wild.workSec); assertEquals(3600, wild.restSec)
        assertEquals(1, wild.rounds); assertEquals(20, wild.sets)
        assertEquals(0, wild.setRestSec); assertEquals(60, wild.prepareSec)
        val c = IntervalConfig(IntervalMode.CUSTOM, 10, 5, 3, sets = 2, setRestSec = 30, prepareSec = 5)
        assertEquals(5 + 2 * (30 + 10) + 30, c.totalSec())
        assertEquals(235, IntervalConfig.tabata().totalSec())
        assertEquals(65, IntervalConfig.amrap(1).totalSec())
    }

    @Test fun intervalEngineAllTransitions() {
        // Zero rest: WORK -> WORK next round. Zero set-rest still pauses 1s.
        val e = IntervalEngine(IntervalConfig(IntervalMode.CUSTOM, 2, 0, 2,
            sets = 2, setRestSec = 0, prepareSec = 0))
        e.start(); e.tick()
        assertEquals(Phase.WORK, e.state.phase); assertEquals(1, e.state.round)
        e.advance(2)
        assertEquals(Phase.WORK, e.state.phase); assertEquals(2, e.state.round)
        e.advance(2) // zero set-rest: straight into set 2
        assertEquals(Phase.WORK, e.state.phase); assertEquals(2, e.state.set); assertEquals(1, e.state.round)
        val cues = e.advance(100)
        assertEquals(Phase.DONE, e.state.phase)
        assertEquals(1, cues.count { it == IntervalEngine.Cue.FINISH })
        assertFalse(e.state.running)
        // Skip at DONE is a no-op; start after DONE restarts.
        assertTrue(e.skip().isEmpty())
        e.start(); assertTrue(e.state.running); assertEquals(Phase.READY, e.state.phase)
        // Pause blocks advance; reset restores prepare.
        e.pause(); val frozen = e.state; e.advance(10); assertEquals(frozen, e.state)
        e.reset(); assertEquals(0, e.state.elapsedSec); assertFalse(e.state.running)
        // AMRAP rounds only count in AMRAP mode.
        val custom = IntervalEngine(IntervalConfig(IntervalMode.CUSTOM, 10, 5, 2))
        custom.addAmrapRound(); assertEquals(0, custom.state.amrapRounds)
        // Countdown cues in final 3 seconds of a phase.
        val cd = IntervalEngine(IntervalConfig(IntervalMode.CUSTOM, 4, 0, 1, prepareSec = 0))
        cd.start(); cd.tick() // -> WORK 4
        assertTrue(cd.tick().contains(IntervalEngine.Cue.COUNTDOWN_BEEP))
    }

    @Test fun presetToConfigUnknownMode() {
        val c = presetToConfig(IntervalPreset(name = "X", mode = "BOGUS",
            workSec = 30, restSec = 15, rounds = 4, sets = 2, setRestSec = 45))
        assertEquals(IntervalMode.CUSTOM, c.mode)
        assertEquals(30, c.workSec); assertEquals(2, c.sets)
    }

    @Test fun catalogIntegrity() {
        val names = Catalog.exercises.map { it.name }
        assertEquals(names.size, names.distinct().size)
        assertTrue(names.size >= 50)
        for (t in Catalog.starterRoutines + Catalog.programs.flatMap { it.second }) {
            for (item in t.items) assertTrue("${t.name}: ${item.exercise}", item.exercise in names)
            assertTrue(t.items.all { it.sets in 1..10 && it.repBottom >= 1 && it.repTop >= it.repBottom })
        }
        assertEquals(3, Catalog.starterRoutines.size)
        assertTrue(Catalog.starterRoutines.size <= Planning.FREE_ROUTINES)
        assertEquals(Catalog.programs.size, Catalog.programs.map { it.first }.distinct().size)
        for (p in Catalog.presets) {
            val c = presetToConfig(p)
            assertTrue(c.totalSec() > 0)
        }
    }

    @Test fun freeLimitsAndProLapse() {
        assertTrue(Planning.canCreateRoutine(false, 3))
        assertFalse(Planning.canCreateRoutine(false, 4))
        assertTrue(Planning.canCreateRoutine(true, 100))
        // Lapse with many existing routines: creation blocked, nothing else locked.
        assertFalse(Planning.canCreateRoutine(false, 12))
        assertTrue(Planning.canCreateCustomExercise(false, 2))
        assertFalse(Planning.canCreateCustomExercise(false, 3))
        assertTrue(Planning.canCreateCustomExercise(true, 50))
        for (f in Planning.Feature.values()) {
            assertFalse(Planning.featureUnlocked(false, f))
            assertTrue(Planning.featureUnlocked(true, f))
        }
    }

    @Test fun planningRoutineFreeVsPro() {
        val items = listOf(
            RoutineExercise(1, 1, 1, "Bench", 2, 8, 12, 0.0, 8.0, 90, "A", 0),
            RoutineExercise(2, 1, 2, "Row", 1, 5, 8, 70.0, 8.0, 120, "", 1)
        )
        val last = mapOf("Bench" to listOf(SetPerformance(60.0, 12, 8.0)))
        val free = Planning.planRoutine(items, last, isPro = false)
        assertEquals(3, free.size)
        assertEquals(60.0, free[0].weightKg, 1e-9) // last weight, no overload
        assertEquals(8, free[0].reps)
        assertEquals("A", free[0].supersetGroup)
        assertEquals(70.0, free[2].weightKg, 1e-9) // routine target
        val pro = Planning.planRoutine(items, last, isPro = true)
        assertEquals(62.5, pro[0].weightKg, 1e-9) // overload suggestion
        // No history, no target -> 20kg default.
        val fresh = Planning.planRoutine(items, emptyMap(), isPro = false)
        assertEquals(20.0, fresh[0].weightKg, 1e-9)
    }

    @Test fun planningSessionEdits() {
        assertEquals(7.0, Planning.cycleRpe(null))
        assertEquals(10.0, Planning.cycleRpe(9.0))
        assertNull(Planning.cycleRpe(10.0))
        assertNull(Planning.cycleRpe(6.0))
        assertEquals(0.0, Planning.clampWeight(-1.0), 1e-9)
        assertEquals(2000.0, Planning.clampWeight(9999.0), 1e-9)
        assertEquals(0.0, Planning.clampWeight(Double.NaN), 1e-9)
        assertEquals(1000, Planning.clampReps(5000))
        val existing = listOf(
            PlannedSet("Bench", 1, 60.0, 8, warmup = true),
            PlannedSet("Bench", 1, 85.0, 8), PlannedSet("Bench", 2, 85.0, 8)
        )
        assertEquals(3, Planning.nextSetIndex(existing, "Bench"))
        val added = Planning.addedExerciseSets(
            Exercise(9, "Bench", "Chest", "Barbell"), existing,
            listOf(SetPerformance(90.0, 5, null)), 75)
        assertEquals(listOf(3, 4, 5), added.map { it.setIndex })
        assertEquals(90.0, added[0].weightKg, 1e-9)
        assertEquals(75, added[0].restSec)
    }

    @Test fun finishMappingRenumbersAndFilters() {
        val sets = listOf(
            PlannedSet("Bench", 1, 40.0, 10, warmup = true, done = true, completedAt = 10),
            PlannedSet("Bench", 1, 85.0, 8, done = true, completedAt = 20),
            PlannedSet("Bench", 2, 85.0, 8, done = false),
            PlannedSet("Row", 1, 60.0, 10, done = true)
        )
        assertTrue(Planning.hasSavableSets(sets))
        assertFalse(Planning.hasSavableSets(listOf(sets[0]))) // warmup only
        assertFalse(Planning.hasSavableSets(emptyList()))
        val logs = Planning.finishSetLogs(42, sets, 999)
        assertEquals(3, logs.size)
        assertEquals(listOf(1, 1, 1), logs.map { it.setIndex })
        assertTrue(logs.all { it.sessionId == 42L })
        assertEquals(999L, logs.last().completedAt)
    }

    @Test fun statsEmptyAndBoundaries() {
        val zone = ZoneId.of("America/New_York")
        val today = LocalDate.of(2026, 12, 23)
        assertEquals(List(8) { 0f }, Stats.weeklyVolume(emptyList(), today, zone))
        assertTrue(Stats.heatmapDays(emptyList(), today, zone).isEmpty())
        assertTrue(Stats.prBoard(emptyList()).isEmpty())
        assertTrue(Stats.progression(null, emptyList(), emptyList()).isEmpty())
        assertEquals(0 to 0.0, Stats.weekStats(emptyList(), emptyList(), 1000))
        assertNull(Stats.nextRoutine(emptyList(), emptyList()))
        assertEquals("", Stats.historySummary(emptyList(), WeightUnit.KG))
    }

    @Test fun statsCalculations() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 23)
        fun ms(day: LocalDate, hour: Int = 12) =
            day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        val sessions = listOf(
            Session(1, 10, "Push", ms(today.minusDays(14)), ms(today.minusDays(14), 13)),
            Session(2, 11, "Pull", ms(today), ms(today, 13)),
            Session(3, 10, "Push", ms(today.minusDays(1)), ms(today.minusDays(1), 13))
        )
        val sets = listOf(
            SetLog(1, 1, 0, "Bench", 1, 100.0, 5, null, false, "", ms(today.minusDays(14))),
            SetLog(2, 3, 0, "Bench", 1, 90.0, 5, null, false, "", ms(today.minusDays(1))),
            SetLog(3, 2, 0, "Row", 1, 60.0, 10, null, false, "", ms(today)),
            SetLog(4, 2, 0, "Row", 1, 20.0, 10, null, true, "", ms(today)) // warmup excluded
        )
        val weekly = Stats.weeklyVolume(sets, today, zone)
        assertEquals(500f, weekly[5], 0.01f) // 2 weeks ago bucket
        assertEquals(1050f, weekly[7], 0.01f)
        assertEquals(setOf(83, 82, 69), Stats.heatmapDays(sessions, today, zone))
        val board = Stats.prBoard(sets)
        assertEquals("Bench", board.first().name)
        assertEquals(100.0, board.first().heaviestKg, 1e-9)
        // Chronological progression even though session list order differs.
        val prog = Stats.progression("Bench", sessions, sets)
        assertEquals(2, prog.size)
        assertTrue(prog[0] > prog[1])
        val (count, volume) = Stats.weekStats(sessions, sets, ms(today, 18))
        assertEquals(2, count); assertEquals(1050.0, volume, 1e-9)
        // History meta always carries source (regression: precedence bug).
        assertEquals("3 sets · 1,050 kg · watch",
            Stats.historyMeta(3, 1050.0, WeightUnit.KG, "watch"))
        assertEquals("1 sets · interval", Stats.historyMeta(1, 0.0, WeightUnit.KG, "interval"))
        assertEquals("Bench 100 kg×5", Stats.historySummary(sets.take(1), WeightUnit.KG))
        val routines = listOf(Routine(10, "Push"), Routine(11, "Pull"), Routine(12, "Legs"))
        assertEquals("Legs", Stats.nextRoutine(routines, sessions)?.name) // after Pull today
        assertEquals("Push", Stats.nextRoutine(routines, emptyList())?.name)
    }

    @Test fun libraryFilter() {
        val ex = listOf(
            Exercise(1, "Bench Press", "Chest", "Barbell"),
            Exercise(2, "Squat", "Legs", "Barbell"),
            Exercise(3, "bench dip", "Chest", "Bodyweight", custom = true)
        )
        assertEquals(2, Stats.filterExercises(ex, "bench", "All").size)
        assertEquals(1, Stats.filterExercises(ex, "", "Legs").size)
        assertEquals(0, Stats.filterExercises(ex, "zzz", "All").size)
        assertEquals(3, Stats.filterExercises(ex, "  ", "All").size)
    }

    @Test fun entitlementRules() {
        fun snap(id: String, state: Entitlement.State) =
            Entitlement.Snapshot(listOf(id), state)
        assertTrue(Entitlement.evaluate(listOf(
            snap(Products.MONTHLY, Entitlement.State.PURCHASED))).isPro)
        assertTrue(Entitlement.evaluate(listOf(
            snap(Products.LIFETIME, Entitlement.State.PURCHASED))).isPro)
        val pending = Entitlement.evaluate(listOf(
            snap(Products.ANNUAL, Entitlement.State.PENDING)))
        assertFalse(pending.isPro); assertTrue(pending.pending)
        assertFalse(Entitlement.evaluate(listOf(
            snap("other_product", Entitlement.State.PURCHASED))).isPro)
        assertFalse(Entitlement.evaluate(emptyList()).isPro)
        // Purchased + pending -> Pro, pending cleared.
        val both = Entitlement.evaluate(listOf(
            snap(Products.ANNUAL, Entitlement.State.PENDING),
            snap(Products.LIFETIME, Entitlement.State.PURCHASED)))
        assertTrue(both.isPro); assertFalse(both.pending)
        // Cache: lapse revokes only when checked; offline keeps cache.
        assertTrue(Entitlement.nextProCached(false, BillingState(isPro = true)))
        assertFalse(Entitlement.nextProCached(true,
            BillingState(isPro = false, entitlementChecked = true)))
        assertTrue(Entitlement.nextProCached(true,
            BillingState(isPro = false, entitlementChecked = false)))
        assertFalse(Entitlement.nextProCached(false, BillingState()))
        assertTrue(Entitlement.effectivePro(BillingState(), proCached = true))
        assertFalse(Entitlement.effectivePro(BillingState(), proCached = false))
    }

    @Test fun exportEmptyAndNonFinite() {
        assertEquals("date,session,source,exercise,set,weight_kg,reps,rpe,warmup,superset\n",
            Exporter.csv(emptyList(), emptyList()))
        val json = Exporter.json(emptyList(), emptyList(), emptyList(),
            listOf(Session(1, null, "X", 1000, 2000)),
            listOf(SetLog(1, 1, 0, "Squat", 1, Double.NaN, 5, Double.NaN, false, "", 1500)))
        assertFalse(json.contains("NaN"))
        val back = Exporter.parseJson(json) // must be valid JSON
        assertEquals(0.0, back.sessions[0].second[0].weightKg, 1e-9)
        assertNull(back.sessions[0].second[0].rpe)
        // Orphan set in CSV: blank session fields, row still exported.
        val csv = Exporter.csv(emptyList(),
            listOf(SetLog(1, 99, 0, "Squat \"A\"\nB", 1, 100.0, 5, null, false, "", 1500)))
        assertTrue(csv.contains("\"Squat \"\"A\"\"\nB\""))
    }

    @Test fun importRejectsAndUnicode() {
        assertThrows(IllegalArgumentException::class.java) { Exporter.parseJson("[]") }
        assertThrows(IllegalArgumentException::class.java) {
            Exporter.parseJson("{\"app\":\"other\"}") }
        assertThrows(IllegalArgumentException::class.java) { MiniJson.parse("") }
        assertThrows(IllegalArgumentException::class.java) { MiniJson.parse("{\"a\":}") }
        val parsed = Exporter.parseJson(
            "{\"app\":\"tempotrain\",\"exercises\":[{\"name\":\"Caf\\u00e9 \\ud83d\\ude00\"," +
                "\"muscle\":\"Core\",\"equipment\":\"Other\",\"custom\":true}]}")
        assertEquals("Café 😀", parsed.exercises[0].name)
        // Exponent numbers + blank-name rows filtered.
        val p2 = Exporter.parseJson(
            "{\"app\":\"tempotrain\",\"sessions\":[{\"name\":\"  \",\"startedAt\":1e3,\"sets\":[]}," +
                "{\"name\":\"Ok\",\"startedAt\":1700000000000,\"sets\":[]}]}")
        assertEquals(1, p2.sessions.size)
    }

    @Test fun phoneSyncPayloads() {
        val routines = listOf(Routine(1, "Push \"A\"", "Day 1"))
        val items = listOf(RoutineExercise(1, 1, 1, "Bench", 4, 5, 8, 85.0, 8.0, 150, "A", 0))
        val json = PhoneSync.buildRoutinesJson(routines, items, "Push \"A\"", -3, true, "lb")
        val root = MiniJson.parse(json) as Map<*, *>
        assertEquals("Push \"A\"", root["nextWorkout"])
        assertEquals(0.0, (root["streak"] as Number).toDouble(), 1e-9)
        assertEquals(true, root["isPro"])
        assertEquals("lb", root["unit"])
        assertFalse(json.contains("heart", ignoreCase = true))
        assertFalse(json.contains("bpm", ignoreCase = true))
        // Unknown unit coerces to kg.
        assertTrue(PhoneSync.buildRoutinesJson(emptyList(), emptyList(), "X", 0, false, "stone")
            .contains("\"unit\":\"kg\""))
    }

    @Test fun watchSessionParsing() {
        val now = 1_700_000_000_000L
        val good = PhoneSync.parseWatchSession(
            "{\"id\":\"uuid-1\",\"name\":\"Push\",\"startedAt\":${now - 3600000}," +
                "\"endedAt\":$now,\"sets\":[{\"exercise\":\"Bench\",\"set\":1," +
                "\"weightKg\":85,\"reps\":8,\"completedAt\":$now}]}", now)!!
        assertEquals("uuid-1", good.session.externalId)
        assertEquals("watch", good.session.source)
        assertEquals(1, good.sets.size)
        // Malformed / empty / blank-exercise payloads dropped.
        assertNull(PhoneSync.parseWatchSession("not json", now))
        assertNull(PhoneSync.parseWatchSession("{\"sets\":[]}", now))
        assertNull(PhoneSync.parseWatchSession(
            "{\"sets\":[{\"exercise\":\"  \",\"reps\":5}]}", now))
        // Bounds clamped.
        val wild = PhoneSync.parseWatchSession(
            "{\"name\":\"\",\"startedAt\":99999999999999,\"sets\":[{\"exercise\":\"Squat\"," +
                "\"set\":-2,\"weightKg\":-50,\"reps\":99999,\"rpe\":42}]}", now)!!
        assertEquals("Watch workout", wild.session.name)
        assertEquals(0.0, wild.sets[0].weightKg, 1e-9)
        assertEquals(1000, wild.sets[0].reps)
        assertNull(wild.sets[0].rpe)
        assertTrue(wild.session.startedAt <= now + 86_400_000L)
    }
}
