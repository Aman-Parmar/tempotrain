package com.singhsec.tempotrain.wear

import android.content.Context
import com.singhsec.tempotrain.wear.data.MiniJson

/**
 * Persists the in-progress watch workout so process death mid-session does
 * not lose logged sets (mirrors the phone ActiveSessionStore). Plain
 * SharedPreferences JSON; cleared on finish. Rest countdown is not restored.
 */
internal data class WatchActiveWorkout(
    val routineName: String,
    val startedAt: Long,
    val exerciseIdx: Int,
    val setIdx: Int,
    val weightKg: Double,
    val reps: Int,
    val logged: List<LoggedSet>
)

internal object ActiveWorkoutStore {
    private const val PREFS = "tempotrain_watch_active"
    private const val KEY = "json"

    fun save(context: Context, workout: WatchActiveWorkout?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (workout == null) prefs.edit().remove(KEY).apply()
        else prefs.edit().putString(KEY, serialize(workout)).apply()
    }

    fun load(context: Context): WatchActiveWorkout? {
        val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return null
        return try { parse(json) } catch (_: Exception) { null }
    }

    internal fun serialize(w: WatchActiveWorkout): String {
        val sets = w.logged.joinToString(",") {
            val weightKg = if (it.weightKg.isFinite()) it.weightKg.coerceIn(0.0, 2000.0) else 0.0
            "{\"exercise\":${jsonQuote(it.exercise)},\"set\":${it.set.coerceAtLeast(1)}," +
                "\"weightKg\":$weightKg,\"reps\":${it.reps.coerceIn(0, 1000)}," +
                "\"completedAt\":${it.completedAt}}"
        }
        val weightKg = if (w.weightKg.isFinite()) w.weightKg.coerceIn(0.0, 2000.0) else 0.0
        return "{\"routine\":${jsonQuote(w.routineName)},\"startedAt\":${w.startedAt}," +
            "\"exerciseIdx\":${w.exerciseIdx.coerceAtLeast(0)},\"setIdx\":${w.setIdx.coerceAtLeast(1)}," +
            "\"weightKg\":$weightKg,\"reps\":${w.reps.coerceIn(0, 1000)},\"logged\":[$sets]}"
    }

    internal fun parse(json: String, nowMs: Long = System.currentTimeMillis()): WatchActiveWorkout? {
        val root = try { MiniJson.parse(json) } catch (_: Exception) { return null }
            as? Map<*, *> ?: return null
        val startedAt = (root["startedAt"] as? Number)?.toLong() ?: return null
        // Stale (days old) or future-dated state is not a workout in progress.
        val ageMs = nowMs - startedAt
        if (ageMs > 12L * 3600 * 1000 || ageMs < -5L * 60 * 1000) return null
        val routine = (root["routine"] as? String)?.trim()
            ?.take(80)?.takeIf { it.isNotEmpty() } ?: return null
        fun num(key: String): Double? =
            (root[key] as? Number)?.toDouble()?.takeIf { it.isFinite() }
        val logged = ((root["logged"] as? List<*>) ?: emptyList<Any>())
            .filterIsInstance<Map<*, *>>().take(500).map { m ->
                LoggedSet(
                    exercise = (m["exercise"] as? String)?.take(80)
                        ?.takeIf { it.isNotBlank() } ?: "Exercise",
                    set = ((m["set"] as? Number)?.toInt() ?: 1).coerceIn(1, 100),
                    weightKg = ((m["weightKg"] as? Number)?.toDouble() ?: 0.0)
                        .takeIf { it.isFinite() }?.coerceIn(0.0, 2000.0) ?: 0.0,
                    reps = ((m["reps"] as? Number)?.toInt() ?: 0).coerceIn(0, 1000),
                    completedAt = (m["completedAt"] as? Number)?.toLong() ?: 0L
                )
            }
        return WatchActiveWorkout(
            routineName = routine,
            startedAt = startedAt,
            exerciseIdx = (num("exerciseIdx")?.toInt() ?: 0).coerceIn(0, 200),
            setIdx = (num("setIdx")?.toInt() ?: 1).coerceIn(1, 100),
            weightKg = (num("weightKg") ?: 20.0).coerceIn(0.0, 2000.0),
            reps = (num("reps")?.toInt() ?: 8).coerceIn(0, 1000),
            logged = logged
        )
    }
}
