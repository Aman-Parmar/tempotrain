package com.singhsec.tempotrain.domain

import com.singhsec.tempotrain.data.Exercise
import com.singhsec.tempotrain.data.RoutineExercise
import com.singhsec.tempotrain.data.SetLog
import com.singhsec.tempotrain.ui.PlannedSet

/** Pure session-planning rules (unit-tested; ViewModel/UI only apply them). */
object Planning {
    const val FREE_ROUTINES = 4
    const val FREE_CUSTOM_EXERCISES = 3

    fun canCreateRoutine(isPro: Boolean, routineCount: Int): Boolean =
        isPro || routineCount < FREE_ROUTINES

    fun canCreateCustomExercise(isPro: Boolean, customCount: Int): Boolean =
        isPro || customCount < FREE_CUSTOM_EXERCISES

    /** Pro-only features; logging/history/export/intervals/watch stay free. */
    enum class Feature { OVERLOAD, PROGRAMS, TOOLS, CHARTS, UNLIMITED }

    fun featureUnlocked(isPro: Boolean, @Suppress("UNUSED_PARAMETER") feature: Feature): Boolean = isPro

    fun planRoutine(
        items: List<RoutineExercise>,
        lastByExercise: Map<String, List<SetPerformance>>,
        isPro: Boolean
    ): List<PlannedSet> {
        val sets = mutableListOf<PlannedSet>()
        for (re in items) {
            val last = lastByExercise[re.exerciseName]
            val suggestion = if (isPro && last != null)
                Overload.suggest(last, re.repBottom, re.repTop) else null
            val weight = suggestion?.weightKg
                ?: re.targetWeightKg.takeIf { it.isFinite() && it > 0 }
                ?: last?.maxOfOrNull { it.weightKg }
                ?: 20.0
            val reps = suggestion?.reps ?: re.repBottom
            repeat(re.sets.coerceIn(1, 20)) { i ->
                sets.add(
                    PlannedSet(
                        re.exerciseName, i + 1, weight, reps,
                        rpe = re.targetRpe, supersetGroup = re.supersetGroup,
                        restSec = re.restSec
                    )
                )
            }
        }
        return sets
    }

    /** Sets for an exercise added mid-session; index continues if already present. */
    fun addedExerciseSets(
        exercise: Exercise,
        existing: List<PlannedSet>,
        last: List<SetPerformance>?,
        defaultRestSec: Int
    ): List<PlannedSet> {
        val weight = last?.maxOfOrNull { it.weightKg } ?: 20.0
        val startIndex = existing.count { it.exerciseName == exercise.name && !it.warmup } + 1
        return (0 until 3).map {
            PlannedSet(exercise.name, startIndex + it, weight, 8, restSec = defaultRestSec)
        }
    }

    fun nextSetIndex(existing: List<PlannedSet>, exerciseName: String): Int =
        existing.count { it.exerciseName == exerciseName && !it.warmup } + 1

    fun cycleRpe(current: Double?): Double? = when (current) {
        null -> 7.0; 7.0 -> 8.0; 8.0 -> 9.0; 9.0 -> 10.0; else -> null
    }

    fun clampWeight(kg: Double): Double =
        if (kg.isFinite()) kg.coerceIn(0.0, 2000.0) else 0.0

    fun clampReps(reps: Int): Int = reps.coerceIn(0, 1000)

    /** Done sets -> persisted logs; indices renumbered per exercise (warmup/work apart). */
    fun finishSetLogs(sessionId: Long, sets: List<PlannedSet>, nowMs: Long): List<SetLog> {
        val counters = mutableMapOf<Pair<String, Boolean>, Int>()
        return sets.filter { it.done }.map { s ->
            val key = s.exerciseName to s.warmup
            val index = (counters[key] ?: 0) + 1
            counters[key] = index
            SetLog(
                sessionId = sessionId, exerciseName = s.exerciseName, setIndex = index,
                weightKg = clampWeight(s.weightKg), reps = clampReps(s.reps),
                rpe = s.rpe?.takeIf { it in 1.0..10.0 }, warmup = s.warmup,
                supersetGroup = s.supersetGroup,
                completedAt = if (s.completedAt > 0) s.completedAt else nowMs
            )
        }
    }

    fun hasSavableSets(sets: List<PlannedSet>): Boolean =
        sets.any { it.done && !it.warmup }

    /** Trimmed/capped routine name, or null when blank (rename keeps the old name). */
    fun cleanedRoutineName(raw: String): String? =
        raw.trim().take(80).trim().takeIf { it.isNotEmpty() }

    fun cleanedDayLabel(raw: String): String = raw.trim().take(40).trim()

    /**
     * Superset partner still owing a set in the same round as [completed]:
     * after A1 set 2, guidance points straight at A2 set 2 (no rest between
     * partners). Null when the round is complete or not a superset.
     */
    fun supersetPartnerNext(sets: List<PlannedSet>, completed: PlannedSet): String? {
        if (completed.warmup || completed.supersetGroup.isBlank()) return null
        return sets.firstOrNull {
            !it.done && !it.warmup && it.exerciseName != completed.exerciseName &&
                it.supersetGroup == completed.supersetGroup &&
                it.setIndex == completed.setIndex
        }?.exerciseName
    }

    /**
     * One-line alternating prompt for the current set, e.g.
     * "Superset A · A2 next: Dumbbell Curl". Null outside a multi-exercise group.
     */
    fun supersetPrompt(sets: List<PlannedSet>): String? {
        val current = sets.firstOrNull { !it.done && !it.warmup } ?: return null
        val group = current.supersetGroup
        if (group.isBlank()) return null
        val partners = sets.filter { it.supersetGroup == group && !it.warmup }
            .map { it.exerciseName }.distinct()
        if (partners.size < 2) return null
        val slot = partners.indexOf(current.exerciseName) + 1
        return "Superset $group · $group$slot next: ${current.exerciseName}"
    }
}
