package com.singhsec.tempotrain.ui

import android.content.Context
import com.singhsec.tempotrain.data.Exporter
import com.singhsec.tempotrain.data.MiniJson

/**
 * Persists the in-progress workout so process death (Android killing the app
 * mid-session in the gym) does not lose logged sets. Plain SharedPreferences
 * JSON; cleared on finish/discard.
 */
object ActiveSessionStore {
    private const val PREFS = "tempotrain_active_session"
    private const val KEY = "json"

    fun save(context: Context, session: ActiveSession?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (session == null) {
            prefs.edit().remove(KEY).apply()
        } else {
            prefs.edit().putString(KEY, serialize(session)).apply()
        }
    }

    fun load(context: Context): ActiveSession? {
        val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return null
        return try { parse(json) } catch (_: Exception) { null }
    }

    internal fun serialize(s: ActiveSession): String {
        val sets = s.sets.joinToString(",") { p ->
            "{\"exercise\":${Exporter.q(p.exerciseName)},\"set\":${p.setIndex}," +
                "\"weightKg\":${p.weightKg},\"reps\":${p.reps},\"rpe\":${p.rpe?.toString() ?: "null"}," +
                "\"warmup\":${p.warmup},\"superset\":${Exporter.q(p.supersetGroup)}," +
                "\"restSec\":${p.restSec},\"done\":${p.done},\"completedAt\":${p.completedAt}}"
        }
        return "{\"name\":${Exporter.q(s.name)},\"routineId\":${s.routineId?.toString() ?: "null"}," +
            "\"startedAt\":${s.startedAt},\"sets\":[$sets]}"
    }

    internal fun parse(json: String): ActiveSession? {
        val root = MiniJson.parse(json) as? Map<*, *> ?: return null
        val startedAt = (root["startedAt"] as? Number)?.toLong() ?: return null
        // A stale session from days ago is not a workout in progress;
        // a future-dated one is corrupt/clock-skewed beyond trust.
        val ageMs = System.currentTimeMillis() - startedAt
        if (ageMs > 12L * 3600 * 1000 || ageMs < -5L * 60 * 1000) return null
        val sets = ((root["sets"] as? List<*>) ?: emptyList<Any>())
            .filterIsInstance<Map<*, *>>().take(500).map { m ->
                PlannedSet(
                    exerciseName = m["exercise"]?.toString() ?: "Exercise",
                    setIndex = ((m["set"] as? Number)?.toInt() ?: 1).coerceIn(1, 100),
                    weightKg = ((m["weightKg"] as? Number)?.toDouble() ?: 0.0)
                        .takeIf { it.isFinite() }?.coerceIn(0.0, 2000.0) ?: 0.0,
                    reps = ((m["reps"] as? Number)?.toInt() ?: 0).coerceIn(0, 1000),
                    rpe = (m["rpe"] as? Number)?.toDouble()?.takeIf { it in 1.0..10.0 },
                    warmup = m["warmup"] == true,
                    supersetGroup = m["superset"]?.toString() ?: "",
                    restSec = ((m["restSec"] as? Number)?.toInt() ?: 90).coerceIn(0, 3600),
                    done = m["done"] == true,
                    completedAt = (m["completedAt"] as? Number)?.toLong() ?: 0L
                )
            }
        return ActiveSession(
            name = root["name"]?.toString()?.take(120)?.ifBlank { "Workout" } ?: "Workout",
            routineId = (root["routineId"] as? Number)?.toLong(),
            startedAt = startedAt,
            sets = sets
        )
    }
}
