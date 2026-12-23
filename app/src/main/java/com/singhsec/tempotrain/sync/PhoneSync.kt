package com.singhsec.tempotrain.sync

import android.content.Context
import androidx.room.Room
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.singhsec.tempotrain.data.Exporter
import com.singhsec.tempotrain.data.MiniJson
import com.singhsec.tempotrain.data.Routine
import com.singhsec.tempotrain.data.RoutineExercise
import com.singhsec.tempotrain.data.Session
import com.singhsec.tempotrain.data.SetLog
import com.singhsec.tempotrain.data.TempoDao
import com.singhsec.tempotrain.data.TempoDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Phone <-> watch over the Wearable Data Layer. No server, no INTERNET
 * permission in our process. Heart rate is never in either payload.
 */
object PhoneSync {
    @Volatile private var instance: TempoDatabase? = null

    fun db(context: Context): TempoDatabase = instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
            context.applicationContext, TempoDatabase::class.java, "tempotrain.db")
            .addMigrations(TempoDatabase.MIGRATION_1_2)
            .build().also { instance = it }
    }

    internal fun buildRoutinesJson(
        routines: List<Routine>, items: List<RoutineExercise>,
        nextWorkout: String, streak: Int, isPro: Boolean, unit: String = "kg"
    ): String = buildString {
        append("{\"nextWorkout\":").append(Exporter.q(nextWorkout))
        append(",\"streak\":").append(streak.coerceAtLeast(0))
        append(",\"isPro\":").append(isPro)
        append(",\"unit\":").append(Exporter.q(if (unit == "lb") "lb" else "kg"))
        append(",\"routines\":[")
        append(routines.joinToString(",") { r ->
            val ex = items.filter { it.routineId == r.id }.joinToString(",") { re ->
                "{\"exercise\":${Exporter.q(re.exerciseName)},\"sets\":${re.sets.coerceIn(1, 20)},\"repBottom\":${re.repBottom.coerceIn(1, 200)}," +
                    "\"repTop\":${maxOf(re.repBottom, re.repTop).coerceIn(1, 200)},\"weightKg\":${Exporter.finite(re.targetWeightKg)},\"restSec\":${re.restSec.coerceIn(0, 3600)}," +
                    "\"superset\":${Exporter.q(re.supersetGroup)}}"
            }
            "{\"name\":${Exporter.q(r.name)},\"dayLabel\":${Exporter.q(r.dayLabel)},\"items\":[$ex]}"
        })
        append("]}")
    }

    suspend fun pushRoutines(
        context: Context, routines: List<Routine>,
        items: List<RoutineExercise>, nextWorkout: String, streak: Int, isPro: Boolean,
        unit: String = "kg"
    ) {
        try {
            val json = buildRoutinesJson(routines, items, nextWorkout, streak, isPro, unit)
            val request = PutDataMapRequest.create("/tempotrain/routines").apply {
                dataMap.putString("json", json)
                dataMap.putLong("updatedAt", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context).putDataItem(request).await()
        } catch (_: Exception) { /* no watch paired: phone app works fully alone */ }
    }

    data class ParsedWatchSession(val session: Session, val sets: List<SetLog>)

    internal fun parseWatchSession(text: String, nowMs: Long): ParsedWatchSession? {
        val root = try {
            MiniJson.parse(text) as? Map<*, *> ?: return null
        } catch (_: Exception) {
            return null
        }
        val externalId = root["id"]?.toString()?.takeIf { it.isNotBlank() }?.take(64)
        val startedAt = ((root["startedAt"] as? Number)?.toLong() ?: nowMs)
            .coerceIn(1L, nowMs + 86_400_000L)
        val endedAt = ((root["endedAt"] as? Number)?.toLong() ?: nowMs)
            .coerceIn(startedAt, nowMs + 86_400_000L)
        val rawSets = ((root["sets"] as? List<*>) ?: emptyList<Any>())
            .filterIsInstance<Map<*, *>>()
        val sets = rawSets.take(500).mapIndexedNotNull { idx, s ->
            val exercise = (s["exercise"]?.toString() ?: "").take(120)
            if (exercise.isBlank()) return@mapIndexedNotNull null
            SetLog(
                sessionId = 0,
                exerciseName = exercise,
                setIndex = ((s["set"] as? Number)?.toInt() ?: (idx + 1)).coerceIn(1, 100),
                weightKg = ((s["weightKg"] as? Number)?.toDouble() ?: 0.0)
                    .takeIf { it.isFinite() }?.coerceIn(0.0, 2000.0) ?: 0.0,
                reps = ((s["reps"] as? Number)?.toInt() ?: 0).coerceIn(0, 1000),
                rpe = (s["rpe"] as? Number)?.toDouble()?.takeIf { it in 1.0..10.0 },
                supersetGroup = (s["superset"]?.toString() ?: "").take(8),
                completedAt = ((s["completedAt"] as? Number)?.toLong() ?: endedAt)
                    .coerceIn(startedAt, endedAt + 3_600_000L)
            )
        }
        if (sets.isEmpty()) return null
        return ParsedWatchSession(
            Session(
                name = (root["name"]?.toString() ?: "Watch workout").take(120)
                    .ifBlank { "Watch workout" },
                startedAt = startedAt,
                endedAt = endedAt,
                source = "watch",
                externalId = externalId
            ),
            sets
        )
    }

    internal suspend fun ingestWatchSession(
        dao: TempoDao, text: String, nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val parsed = parseWatchSession(text, nowMs) ?: return false
        val externalId = parsed.session.externalId
        if (externalId != null && dao.sessionCountByExternalId(externalId) > 0) return false
        val sessionId = dao.insertSession(parsed.session)
        if (sessionId <= 0) return false
        dao.insertSetLogs(parsed.sets.map { it.copy(sessionId = sessionId) })
        return true
    }

    suspend fun ingestWatchSession(context: Context, text: String) {
        ingestWatchSession(db(context).dao(), text)
    }
}

class PhoneWearListenerService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != "/tempotrain/session-finished") return
        val text = String(event.data, Charsets.UTF_8)
        CoroutineScope(Dispatchers.IO).launch {
            try { PhoneSync.ingestWatchSession(applicationContext, text) }
            catch (_: Exception) { /* malformed watch payload: drop, never crash */ }
        }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path?.startsWith("/tempotrain/session/") == true) {
                val json = DataMapItem.fromDataItem(event.dataItem).dataMap.getString("json")
                if (json != null) {
                    CoroutineScope(Dispatchers.IO).launch {
                        try { PhoneSync.ingestWatchSession(applicationContext, json) }
                        catch (_: Exception) { /* drop malformed */ }
                    }
                }
            }
        }
    }
}
