package com.singhsec.tempotrain.domain

import com.singhsec.tempotrain.data.Exercise
import com.singhsec.tempotrain.data.Routine
import com.singhsec.tempotrain.data.Session
import com.singhsec.tempotrain.data.SetLog
import java.time.LocalDate
import java.time.ZoneId

/** Pure progress/history calculations (unit-tested; UI only renders). */
object Stats {
    fun workSets(sets: List<SetLog>): List<SetLog> =
        sets.filter { !it.warmup && it.weightKg.isFinite() && it.weightKg > 0 && it.reps > 0 }

    fun volumeKg(sets: List<SetLog>): Double =
        sets.filter { !it.warmup && it.weightKg.isFinite() }
            .sumOf { it.weightKg * it.reps.coerceAtLeast(0) }

    /** Sessions/volume in the trailing 7 days from [nowMs] (inclusive). */
    fun weekStats(sessions: List<Session>, sets: List<SetLog>, nowMs: Long): Pair<Int, Double> {
        val weekAgo = nowMs - 7L * 24 * 3600 * 1000
        return sessions.count { it.startedAt >= weekAgo } to
            volumeKg(sets.filter { it.completedAt >= weekAgo })
    }

    /** Weekly volume for the last 8 calendar weeks, oldest first. */
    fun weeklyVolume(sets: List<SetLog>, today: LocalDate, zone: ZoneId): List<Float> =
        (7 downTo 0).map { weeksAgo ->
            val start = today.minusDays((weeksAgo * 7 + 6).toLong())
                .atStartOfDay(zone).toInstant().toEpochMilli()
            val end = today.minusDays((weeksAgo * 7).toLong()).plusDays(1)
                .atStartOfDay(zone).toInstant().toEpochMilli()
            volumeKg(sets.filter { it.completedAt in start until end }).toFloat()
        }

    /** Indices (0=83 days ago .. 83=today) with a session, for the heatmap. */
    fun heatmapDays(sessions: List<Session>, today: LocalDate, zone: ZoneId): Set<Int> {
        val trainingDays = sessions.map {
            java.time.Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate().toEpochDay()
        }.toSet()
        return (0 until 84).filter { idx ->
            (today.toEpochDay() - (83 - idx)) in trainingDays
        }.toSet()
    }

    data class PrBoardEntry(val name: String, val heaviestKg: Double, val estimated1RmKg: Double)

    fun prBoard(sets: List<SetLog>): List<PrBoardEntry> =
        workSets(sets).groupBy { it.exerciseName }.map { (name, logs) ->
            PrBoardEntry(
                name,
                logs.maxOf { it.weightKg },
                logs.maxOf { OneRepMax.epley(it.weightKg, it.reps) }
            )
        }.sortedByDescending { it.estimated1RmKg }

    /** Best estimated 1RM per session for [exercise], chronological by session start. */
    fun progression(
        exercise: String?,
        sessions: List<Session>,
        sets: List<SetLog>
    ): List<Float> {
        if (exercise == null) return emptyList()
        val startedById = sessions.associate { it.id to it.startedAt }
        return workSets(sets).filter { it.exerciseName == exercise }
            .groupBy { it.sessionId }
            .entries
            .sortedBy { startedById[it.key] ?: it.value.minOf { s -> s.completedAt } }
            .map { (_, logs) -> logs.maxOf { OneRepMax.epley(it.weightKg, it.reps) }.toFloat() }
    }

    /** "12 sets · 1,200 kg · watch" — source always present. */
    fun historyMeta(setCount: Int, volumeKg: Double, unit: WeightUnit, source: String): String =
        "$setCount sets" +
            (if (volumeKg > 0) " · ${Units.format(volumeKg, unit)}" else "") +
            " · $source"

    /** Per-exercise top set summary, e.g. "Bench 85 kg×8 · Row 60 kg×10". */
    fun historySummary(sets: List<SetLog>, unit: WeightUnit): String =
        sets.filter { !it.warmup }.groupBy { it.exerciseName }
            .entries.joinToString("  ·  ") { (ex, ls) ->
                val top = ls.maxWithOrNull(
                    compareBy<SetLog> { it.weightKg }.thenBy { it.reps }
                )!!
                "$ex ${Units.format(top.weightKg, unit)}×${top.reps}"
            }

    /** Routine after the most recent routine session (wraps; first if none/unknown). */
    fun nextRoutine(routines: List<Routine>, sessions: List<Session>): Routine? {
        if (routines.isEmpty()) return null
        val lastRoutineId = sessions.filter { it.endedAt != null }
            .maxByOrNull { it.startedAt }?.routineId
        val idx = routines.indexOfFirst { it.id == lastRoutineId }
        return routines[(idx + 1).mod(routines.size)]
    }

    fun filterExercises(exercises: List<Exercise>, query: String, muscle: String): List<Exercise> =
        exercises.filter {
            (muscle == "All" || it.muscle == muscle) &&
                (query.isBlank() || it.name.contains(query.trim(), ignoreCase = true))
        }
}
