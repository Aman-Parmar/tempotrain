package com.singhsec.tempotrain.wear.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update

data class WatchExercisePlan(
    val exercise: String, val sets: Int, val repBottom: Int, val repTop: Int,
    val weightKg: Double, val restSec: Int, val superset: String = ""
)
data class WatchRoutine(val name: String, val dayLabel: String, val items: List<WatchExercisePlan>)

object WatchPrefs {
    private const val PREFS = "tempotrain_watch"
    fun saveSync(context: Context, json: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("routines_json", json).apply()
    }
    fun routinesJson(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("routines_json", null)
    fun setHeartRateEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("hr_enabled", enabled).apply()
    }
    fun heartRateEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("hr_enabled", false)

    /** Parse the phone's Data Layer payload; fall back to built-in starter routines standalone. */
    fun load(context: Context): WatchSync {
        val json = routinesJson(context)
        if (json != null) {
            try {
                val root = MiniJson.parse(json) as Map<*, *>
                val routines = ((root["routines"] as? List<*>) ?: emptyList<Any>())
                    .filterIsInstance<Map<*, *>>().map { r ->
                        WatchRoutine(
                            name = r["name"]?.toString() ?: "Workout",
                            dayLabel = r["dayLabel"]?.toString() ?: "",
                            items = ((r["items"] as? List<*>) ?: emptyList<Any>())
                                .filterIsInstance<Map<*, *>>().map { i ->
                                    WatchExercisePlan(
                                        exercise = i["exercise"]?.toString() ?: "Exercise",
                                        sets = ((i["sets"] as? Number)?.toInt() ?: 3).coerceIn(1, 20),
                                        repBottom = ((i["repBottom"] as? Number)?.toInt() ?: 8).coerceIn(1, 200),
                                        repTop = ((i["repTop"] as? Number)?.toInt() ?: 12).coerceIn(1, 200),
                                        weightKg = ((i["weightKg"] as? Number)?.toDouble() ?: 20.0)
                                            .takeIf { it.isFinite() }?.coerceIn(0.0, 2000.0) ?: 20.0,
                                        restSec = ((i["restSec"] as? Number)?.toInt() ?: 90).coerceIn(0, 3600),
                                        superset = i["superset"]?.toString() ?: ""
                                    )
                                }
                        )
                    }.filter { it.items.isNotEmpty() }
                if (routines.isNotEmpty()) return WatchSync(
                    routines = routines,
                    nextWorkout = root["nextWorkout"]?.toString() ?: routines.first().name,
                    streak = (root["streak"] as? Number)?.toInt() ?: 0,
                    isPro = root["isPro"] == true,
                    fromPhone = true,
                    unit = if (root["unit"]?.toString() == "lb") "lb" else "kg"
                )
            } catch (_: Exception) { /* fall through to starter */ }
        }
        return WatchSync(starterRoutines, "Push Day", 0, false, fromPhone = false)
    }

    val starterRoutines: List<WatchRoutine> = listOf(
        WatchRoutine("Push Day", "Day 1", listOf(
            WatchExercisePlan("Barbell Bench Press", 4, 5, 8, 60.0, 150),
            WatchExercisePlan("Overhead Press", 3, 6, 10, 30.0, 120),
            WatchExercisePlan("Incline Dumbbell Press", 3, 8, 12, 20.0, 90),
            WatchExercisePlan("Triceps Pushdown", 3, 10, 15, 25.0, 60, "A")
        )),
        WatchRoutine("Pull Day", "Day 2", listOf(
            WatchExercisePlan("Deadlift", 3, 3, 5, 100.0, 180),
            WatchExercisePlan("Pull-Up", 4, 5, 10, 0.0, 120),
            WatchExercisePlan("Barbell Row", 3, 8, 12, 50.0, 90),
            WatchExercisePlan("Dumbbell Curl", 3, 10, 15, 12.5, 60, "A")
        )),
        WatchRoutine("Leg Day", "Day 3", listOf(
            WatchExercisePlan("Barbell Back Squat", 4, 5, 8, 80.0, 180),
            WatchExercisePlan("Romanian Deadlift", 3, 8, 12, 60.0, 120),
            WatchExercisePlan("Leg Press", 3, 10, 15, 120.0, 90),
            WatchExercisePlan("Standing Calf Raise", 4, 10, 20, 40.0, 60, "A")
        ))
    )
}

data class WatchSync(
    val routines: List<WatchRoutine>, val nextWorkout: String,
    val streak: Int, val isPro: Boolean, val fromPhone: Boolean,
    val unit: String = "kg"
)

@Entity(tableName = "watch_workouts")
data class WatchWorkout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, val startedAt: Long, val endedAt: Long,
    val payloadJson: String, val synced: Boolean = false
)

@Dao
interface WatchDao {
    @Insert suspend fun insert(w: WatchWorkout): Long
    @Update suspend fun update(w: WatchWorkout)
    @Query("SELECT * FROM watch_workouts WHERE synced = 0 ORDER BY startedAt ASC")
    suspend fun unsynced(): List<WatchWorkout>
    @Query("SELECT COUNT(*) FROM watch_workouts") suspend fun count(): Int
}

@Database(entities = [WatchWorkout::class], version = 1, exportSchema = false)
abstract class WatchDatabase : RoomDatabase() {
    abstract fun dao(): WatchDao
    companion object {
        @Volatile private var instance: WatchDatabase? = null
        fun get(context: Context): WatchDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WatchDatabase::class.java, "tempotrain-watch.db")
                .build().also { instance = it } // never destructive: unsynced workouts are user data
        }
    }
}

/** Tiny JSON parser (watch copy; no dependency). */
object MiniJson {
    fun parse(text: String): Any? {
        require(text.length <= 5_000_000) { "too large" }
        val p = Parser(text); val v = p.value(); p.ws()
        require(p.i >= text.length) { "trailing data" }
        return v
    }
    private class Parser(private val s: String) {
        var i = 0
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        private var depth = 0
        fun value(): Any? {
            ws(); if (i >= s.length) return null
            require(++depth <= 64) { "nested too deeply" }
            try {
                return when (s[i]) {
                    '{' -> obj(); '[' -> arr(); '"' -> str()
                    't' -> { expect("true"); true }
                    'f' -> { expect("false"); false }
                    'n' -> { expect("null"); null }
                    else -> num()
                }
            } finally { depth-- }
        }
        private fun expect(lit: String) { require(s.startsWith(lit, i)); i += lit.length }
        private fun obj(): Map<String, Any?> {
            i++; val m = mutableMapOf<String, Any?>(); ws()
            if (i < s.length && s[i] == '}') { i++; return m }
            while (true) {
                ws(); val k = str(); ws(); require(i < s.length && s[i] == ':'); i++
                m[k] = value(); ws()
                if (i < s.length && s[i] == ',') { i++; continue }
                if (i < s.length && s[i] == '}') { i++; break }
                throw IllegalArgumentException("bad object")
            }
            return m
        }
        private fun arr(): List<Any?> {
            i++; val l = mutableListOf<Any?>(); ws()
            if (i < s.length && s[i] == ']') { i++; return l }
            while (true) {
                l.add(value()); ws()
                if (i < s.length && s[i] == ',') { i++; continue }
                if (i < s.length && s[i] == ']') { i++; break }
                throw IllegalArgumentException("bad array")
            }
            return l
        }
        private fun str(): String {
            require(i < s.length && s[i] == '"'); i++
            val sb = StringBuilder()
            while (i < s.length && s[i] != '"') {
                if (s[i] == '\\' && i + 1 < s.length) {
                    i++
                    when (s[i]) {
                        'n' -> sb.append('\n'); 'r' -> sb.append('\r'); 't' -> sb.append('\t')
                        'u' -> { sb.append(s.substring(i + 1, minOf(i + 5, s.length)).toIntOrNull(16)?.toChar() ?: '?'); i += 4 }
                        else -> sb.append(s[i])
                    }
                    i++
                } else { sb.append(s[i]); i++ }
            }
            require(i < s.length) { "unterminated string" }
            i++; return sb.toString()
        }
        private fun num(): Double {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] in "-+.eE")) i++
            return s.substring(start, i).toDoubleOrNull() ?: throw IllegalArgumentException("bad number")
        }
    }
}
