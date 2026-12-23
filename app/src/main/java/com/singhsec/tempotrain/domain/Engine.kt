package com.singhsec.tempotrain.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

/** Pure training math + interval state machine. No Android dependencies: unit-tested. */

// ---------- Units ----------
enum class WeightUnit(val label: String) { KG("kg"), LB("lb") }

object Units {
    const val KG_PER_LB = 0.45359237
    fun kgToLb(kg: Double) = kg / KG_PER_LB
    fun lbToKg(lb: Double) = lb * KG_PER_LB
    fun display(kg: Double, unit: WeightUnit): Double = if (unit == WeightUnit.KG) kg else kgToLb(kg)
    fun toKg(value: Double, unit: WeightUnit): Double = if (unit == WeightUnit.KG) value else lbToKg(value)
    /** Round to nearest loadable increment (2.5 kg / 5 lb by default). */
    fun roundToIncrement(kg: Double, incrementKg: Double = 2.5): Double {
        if (incrementKg <= 0) return kg
        return round(kg / incrementKg) * incrementKg
    }
    fun format(kg: Double, unit: WeightUnit): String {
        val safeKg = if (kg.isFinite()) kg else 0.0
        val v = display(safeKg, unit)
        val s = if (v == v.roundToInt().toDouble())
            java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(v.roundToInt())
        else String.format(java.util.Locale.US, "%,.1f", v)
        return "$s ${unit.label}"
    }
}

// ---------- 1RM estimates (labelled estimates in UI, never a tested max) ----------
object OneRepMax {
    /** Epley: w * (1 + reps/30). reps==1 returns w. */
    fun epley(weightKg: Double, reps: Int): Double {
        if (weightKg <= 0 || reps <= 0) return 0.0
        if (reps == 1) return weightKg
        return weightKg * (1.0 + reps / 30.0)
    }
    /** Brzycki: w * 36 / (37 - reps). Invalid for reps >= 37. */
    fun brzycki(weightKg: Double, reps: Int): Double {
        if (weightKg <= 0 || reps <= 0 || reps >= 37) return 0.0
        if (reps == 1) return weightKg
        return weightKg * 36.0 / (37.0 - reps)
    }
    /** Weight for a target rep count given an estimated 1RM (Epley inverse). */
    fun weightForReps(estimated1RmKg: Double, reps: Int): Double {
        if (estimated1RmKg <= 0 || reps <= 0) return 0.0
        if (reps == 1) return estimated1RmKg
        return estimated1RmKg / (1.0 + reps / 30.0)
    }
    fun percentOf1Rm(weightKg: Double, estimated1RmKg: Double): Double =
        if (estimated1RmKg <= 0) 0.0 else weightKg / estimated1RmKg * 100.0
}

// ---------- Plate calculator ----------
data class PlatePlan(val perSide: List<Double>, val achievedKg: Double, val remainderKg: Double)

object Plates {
    val KG_PLATES = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25, 0.5)
    val LB_PLATES_KG = listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5).map { Units.lbToKg(it) }

    /** Greedy per-side loading. [availableKg] are plate weights in kg. */
    fun plan(targetKg: Double, barKg: Double, availableKg: List<Double> = KG_PLATES): PlatePlan {
        if (targetKg <= barKg) return PlatePlan(emptyList(), barKg, targetKg - barKg) // negative = bar alone exceeds target
        var perSideNeeded = (targetKg - barKg) / 2.0
        val chosen = mutableListOf<Double>()
        for (plate in availableKg.filter { it.isFinite() && it > 0 }.sortedDescending()) {
            while (perSideNeeded >= plate - 1e-9) {
                chosen.add(plate)
                perSideNeeded -= plate
            }
        }
        val achieved = barKg + chosen.sum() * 2.0
        return PlatePlan(chosen, achieved, targetKg - achieved)
    }
}

// ---------- Warm-up sets ----------
data class WarmupSet(val weightKg: Double, val reps: Int, val percent: Int)

object Warmup {
    /** Standard ramp: bar x10, 40% x8, 60% x5, 75% x3, 90% x1 (skips steps >= work weight). */
    fun ramp(workWeightKg: Double, barKg: Double = 20.0, incrementKg: Double = 2.5): List<WarmupSet> {
        if (workWeightKg <= 0) return emptyList()
        if (workWeightKg <= barKg) {
            // Light work weight (dumbbell/bodyweight): ramp below it, never above.
            val half = Units.roundToIncrement(workWeightKg / 2.0, incrementKg)
            return if (half > 0 && half < workWeightKg) listOf(WarmupSet(half, 10, 50))
                   else listOf(WarmupSet(workWeightKg, 10, 100))
        }
        val steps = listOf(40 to 8, 60 to 5, 75 to 3, 90 to 1)
        val out = mutableListOf(WarmupSet(barKg, 10, 0))
        for ((pct, reps) in steps) {
            val w = Units.roundToIncrement(workWeightKg * pct / 100.0, incrementKg)
            if (w > barKg && w < workWeightKg && out.none { it.weightKg == w }) {
                out.add(WarmupSet(w, reps, pct))
            }
        }
        return out
    }
}

// ---------- Progressive overload suggestion (transparent rule) ----------
data class SetPerformance(val weightKg: Double, val reps: Int, val rpe: Double?)
data class OverloadTarget(val weightKg: Double, val reps: Int, val reason: String)

object Overload {
    /** 5% drop, guaranteed below [topWeight] even for light weights where rounding would erase it. */
    internal fun deloadWeight(topWeight: Double, incrementKg: Double): Double {
        var w = Units.roundToIncrement(topWeight * 0.95, incrementKg)
        if (w >= topWeight) w = topWeight - incrementKg
        if (w <= 0) w = topWeight * 0.9
        return w
    }

    /**
     * Rule (shown verbatim in UI so it is never a black box):
     * - Hit top of rep range on all sets at RPE <= 8.5 (or no RPE): +increment, reps reset to range bottom.
     * - Hit top of range but RPE > 8.5: same weight, +1 rep target capped at range top... if already top, hold.
     * - Inside range: same weight, target = best reps + 1 (capped at top).
     * - Below range bottom: -5% (rounded to increment), reps = range bottom.
     * User can always edit; this is a suggestion, not a prescription.
     */
    fun suggest(
        lastSets: List<SetPerformance>,
        repRangeBottom: Int,
        repRangeTop: Int,
        incrementKg: Double = 2.5
    ): OverloadTarget? {
        if (repRangeBottom < 1 || repRangeTop < repRangeBottom || incrementKg <= 0) return null
        val work = lastSets.filter { it.weightKg.isFinite() && it.weightKg > 0 && it.reps > 0 }
        if (work.isEmpty()) return null
        val topWeight = work.maxOf { it.weightKg }
        val atTop = work.filter { it.weightKg >= topWeight - 1e-9 }
        val bestReps = atTop.maxOf { it.reps }
        val allHitTop = atTop.all { it.reps >= repRangeTop }
        val maxRpe = atTop.mapNotNull { it.rpe }.maxOrNull()
        return when {
            bestReps < repRangeBottom -> OverloadTarget(
                deloadWeight(topWeight, incrementKg), repRangeBottom,
                "Last session was below $repRangeBottom reps, so the suggestion drops 5% to rebuild."
            )
            allHitTop && (maxRpe == null || maxRpe <= 8.5) -> OverloadTarget(
                Units.roundToIncrement(topWeight + incrementKg, incrementKg), repRangeBottom,
                "You hit $repRangeTop reps on every set${if (maxRpe != null) " at RPE $maxRpe" else ""}, so the suggestion adds ${Units.format(incrementKg, WeightUnit.KG)} and resets reps to $repRangeBottom."
            )
            allHitTop -> OverloadTarget(
                topWeight, repRangeTop,
                "You hit $repRangeTop reps but at RPE $maxRpe, so the suggestion holds weight and reps to consolidate."
            )
            else -> OverloadTarget(
                topWeight, min(repRangeTop, bestReps + 1),
                "Same weight, one more rep than your best set last time ($bestReps -> ${min(repRangeTop, bestReps + 1)})."
            )
        }
    }
}

// ---------- PR detection ----------
enum class PrKind { WEIGHT, REPS_AT_WEIGHT, ESTIMATED_1RM, VOLUME }
data class Pr(val exerciseName: String, val kind: PrKind, val value: Double, val previous: Double)

object PrDetection {
    /**
     * Compare a finished session's sets for one exercise against all prior sets.
     * A first-ever performance is a baseline, not a PR (previous must exist).
     */
    fun detect(
        exerciseName: String,
        sessionInput: List<SetPerformance>,
        priorInput: List<SetPerformance>
    ): List<Pr> {
        val sessionSets = sessionInput.filter { it.weightKg.isFinite() && it.weightKg > 0 && it.reps > 0 }
        val priorSets = priorInput.filter { it.weightKg.isFinite() && it.weightKg > 0 && it.reps > 0 }
        if (sessionSets.isEmpty() || priorSets.isEmpty()) return emptyList()
        val out = mutableListOf<Pr>()
        val priorMaxWeight = priorSets.maxOf { it.weightKg }
        val sessionMaxWeight = sessionSets.maxOf { it.weightKg }
        if (sessionMaxWeight > priorMaxWeight + 1e-9) {
            out.add(Pr(exerciseName, PrKind.WEIGHT, sessionMaxWeight, priorMaxWeight))
        }
        // reps at the session's top weight vs prior best reps at >= that weight
        val sessionRepsAtTop = sessionSets.filter { it.weightKg >= sessionMaxWeight - 1e-9 }.maxOf { it.reps }
        val priorRepsAtTop = priorSets.filter { it.weightKg >= sessionMaxWeight - 1e-9 }.maxOfOrNull { it.reps }
        if (priorRepsAtTop != null && sessionRepsAtTop > priorRepsAtTop) {
            out.add(Pr(exerciseName, PrKind.REPS_AT_WEIGHT, sessionRepsAtTop.toDouble(), priorRepsAtTop.toDouble()))
        }
        val priorE1rm = priorSets.maxOf { OneRepMax.epley(it.weightKg, it.reps) }
        val sessionE1rm = sessionSets.maxOf { OneRepMax.epley(it.weightKg, it.reps) }
        if (sessionE1rm > priorE1rm + 1e-9) {
            out.add(Pr(exerciseName, PrKind.ESTIMATED_1RM, sessionE1rm, priorE1rm))
        }
        return out
    }

    fun volumeKg(sets: List<SetPerformance>): Double = sets.filter { it.weightKg.isFinite() && it.weightKg > 0 && it.reps > 0 }.sumOf { it.weightKg * it.reps }
}

// ---------- Streaks / calendar ----------
object Streaks {
    /** Consecutive-day streak ending today or yesterday (epoch days). */
    fun currentStreak(trainingDays: Set<Long>, todayEpochDay: Long): Int {
        var day = when {
            todayEpochDay in trainingDays -> todayEpochDay
            (todayEpochDay - 1) in trainingDays -> todayEpochDay - 1
            else -> return 0
        }
        var streak = 0
        while (day in trainingDays) { streak++; day-- }
        return streak
    }
    fun sessionsThisWeek(trainingDays: List<Long>, todayEpochDay: Long): Int =
        trainingDays.count { it in (todayEpochDay - 6)..todayEpochDay }
}

// ---------- Rest timer ----------
object RestTimer {
    /** Remaining seconds given start timestamp; never negative. */
    fun remainingSec(startedAtMs: Long, durationSec: Int, nowMs: Long): Int {
        val elapsed = max(0L, (nowMs - startedAtMs) / 1000).toInt()
        return min(durationSec, max(0, durationSec - elapsed))
    }
    fun isDone(startedAtMs: Long, durationSec: Int, nowMs: Long): Boolean =
        remainingSec(startedAtMs, durationSec, nowMs) == 0
}

// ---------- Interval engine ----------
enum class IntervalMode { TABATA, EMOM, AMRAP, CUSTOM }
enum class Phase { READY, WORK, REST, SET_REST, DONE }

data class IntervalConfig(
    val mode: IntervalMode = IntervalMode.CUSTOM,
    val workSec: Int = 40,
    val restSec: Int = 20,
    val rounds: Int = 8,
    val sets: Int = 1,
    val setRestSec: Int = 60,
    val prepareSec: Int = 5
) {
    /** Clamp to sane bounds and enforce mode semantics (EMOM minute, AMRAP single block). */
    fun normalized(): IntervalConfig {
        var c = copy(
            workSec = workSec.coerceIn(1, 7200), restSec = restSec.coerceIn(0, 3600),
            rounds = rounds.coerceIn(1, 200), sets = sets.coerceIn(1, 20),
            setRestSec = setRestSec.coerceIn(0, 3600), prepareSec = prepareSec.coerceIn(0, 60))
        c = when (mode) {
            IntervalMode.EMOM -> c.copy(workSec = min(60, c.workSec),
                restSec = max(0, 60 - min(60, c.workSec)), sets = 1)
            IntervalMode.AMRAP -> c.copy(restSec = 0, rounds = 1, sets = 1)
            else -> c
        }
        return c
    }
    fun totalSec(): Int {
        val perSet = rounds * workSec + max(0, rounds - 1) * restSec
        return prepareSec + sets * perSet + max(0, sets - 1) * setRestSec
    }
    companion object {
        fun tabata() = IntervalConfig(IntervalMode.TABATA, workSec = 20, restSec = 10, rounds = 8, sets = 1)
        /** EMOM: a new minute every 60s; workSec is the target work inside the minute. */
        fun emom(minutes: Int = 10, workSec: Int = 40) =
            IntervalConfig(IntervalMode.EMOM, workSec = workSec, restSec = max(0, 60 - workSec), rounds = minutes, sets = 1)
        /** AMRAP: one long work block; UI counts completed rounds manually. */
        fun amrap(minutes: Int = 12) =
            IntervalConfig(IntervalMode.AMRAP, workSec = minutes * 60, restSec = 0, rounds = 1, sets = 1)
    }
}

data class IntervalState(
    val phase: Phase = Phase.READY,
    val round: Int = 1,
    val set: Int = 1,
    val secondsLeftInPhase: Int = 0,
    val elapsedSec: Int = 0,
    val running: Boolean = false,
    val amrapRounds: Int = 0
)

/**
 * Deterministic tick-driven state machine (1 tick = 1 second). UI drives ticks
 * from a clock; tests drive them directly. Transitions return cue events.
 */
class IntervalEngine(val config: IntervalConfig) {
    var state: IntervalState = IntervalState(secondsLeftInPhase = config.prepareSec)
        private set

    enum class Cue { PHASE_CHANGE, COUNTDOWN_BEEP, FINISH }

    fun start(): List<Cue> {
        if (state.phase == Phase.DONE) reset()
        state = state.copy(running = true)
        return emptyList()
    }
    fun pause() { state = state.copy(running = false) }
    fun reset() { state = IntervalState(secondsLeftInPhase = config.prepareSec) }
    fun addAmrapRound() { if (config.mode == IntervalMode.AMRAP) state = state.copy(amrapRounds = state.amrapRounds + 1) }

    /** Skip to next phase immediately. */
    fun skip(): List<Cue> {
        if (state.phase == Phase.DONE) return emptyList()
        return advancePhase()
    }

    /** Advance [seconds] ticks at once (wall-clock catch-up after backgrounding/drift). */
    fun advance(seconds: Int): List<Cue> {
        if (seconds <= 0) return emptyList()
        val cues = mutableListOf<Cue>()
        repeat(seconds) {
            if (state.phase == Phase.DONE) return@repeat
            cues += tick()
        }
        // Collapse repeated countdown beeps from catch-up; keep phase/finish events.
        return cues.filter { it != Cue.COUNTDOWN_BEEP } +
            if (cues.lastOrNull() == Cue.COUNTDOWN_BEEP) listOf(Cue.COUNTDOWN_BEEP) else emptyList()
    }

    fun tick(): List<Cue> {
        if (!state.running || state.phase == Phase.DONE) return emptyList()
        val left = state.secondsLeftInPhase - 1
        state = state.copy(elapsedSec = state.elapsedSec + 1)
        if (left > 0) {
            state = state.copy(secondsLeftInPhase = left)
            return if (left <= 3) listOf(Cue.COUNTDOWN_BEEP) else emptyList()
        }
        return advancePhase()
    }

    private fun advancePhase(): List<Cue> {
        val s = state
        state = when (s.phase) {
            Phase.READY -> s.copy(phase = Phase.WORK, round = 1, set = 1, secondsLeftInPhase = config.workSec)
            Phase.WORK -> when {
                s.round < config.rounds ->
                    if (config.restSec > 0) s.copy(phase = Phase.REST, secondsLeftInPhase = config.restSec)
                    else s.copy(phase = Phase.WORK, round = s.round + 1, secondsLeftInPhase = config.workSec)
                s.set < config.sets ->
                    if (config.setRestSec > 0) s.copy(phase = Phase.SET_REST, secondsLeftInPhase = config.setRestSec)
                    else s.copy(phase = Phase.WORK, set = s.set + 1, round = 1, secondsLeftInPhase = config.workSec)
                else -> s.copy(phase = Phase.DONE, secondsLeftInPhase = 0, running = false)
            }
            Phase.REST -> s.copy(phase = Phase.WORK, round = s.round + 1, secondsLeftInPhase = config.workSec)
            Phase.SET_REST -> s.copy(phase = Phase.WORK, set = s.set + 1, round = 1, secondsLeftInPhase = config.workSec)
            Phase.DONE -> s
        }
        return if (state.phase == Phase.DONE) listOf(Cue.FINISH) else listOf(Cue.PHASE_CHANGE)
    }
}

fun formatClock(totalSec: Int): String {
    val s = max(0, totalSec)
    return "%d:%02d".format(s / 60, s % 60)
}
