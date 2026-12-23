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
import com.singhsec.tempotrain.data.TempoDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Phone <-> watch over the Wearable Data Layer (Bluetooth/Wi-Fi via Play services).
 * No server, no INTERNET permission in our process.
 * Phone -> watch: DataItem /tempotrain/routines (routines + next workout + streak + pro flag + unit)
 * Watch -> phone: DataItem /tempotrain/session/<uuid> (store-and-forward: the Data
 * Layer queues it while the phone is unreachable; UUID dedupes redelivery).
 * Legacy Message /tempotrain/session-finished is still accepted.
 */
object PhoneSync {
    @Volatile private var instance: TempoDatabase? = null

    /** Single Room instance: a second instance would not invalidate the UI's flows. */
    fun db(context: Context): TempoDatabase = instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
            context.applicationContext, TempoDatabase::class.java, "tempotrain.db")
            .addMigrations(TempoDatabase.MIGRATION_1_2)
            .build().also { instance = it }
    }

    suspend fun pushRoutines(
        context: Context, routines: List<Routine>,
        items: List<RoutineExercise>, nextWorkout: String, streak: Int, isPro: Boolean,
        unit: String = "kg"
    ) {
        try {
            val json = buildString {
                append("{\"nextWorkout\":").append(Exporter.q(nextWorkout))
                append(",\"streak\":").append(streak)
                append(",\"isPro\":").append(isPro)
                append(",\"unit\":").append(Exporter.q(unit))
                append(",\"routines\":[")
                append(routines.joinToString(",") { r ->
                    val ex = items.filter { it.routineId == r.id }.joinToString(",") { re ->
                        "{\"exercise\":${Exporter.q(re.exerciseName)},\"sets\":${re.sets},\"repBottom\":${re.repBottom}," +
                            "\"repTop\":${re.repTop},\"weightKg\":${re.targetWeightKg},\"restSec\":${re.restSec}," +
                            "\"superset\":${Exporter.q(re.supersetGroup)}}"
                    }
                    "{\"name\":${Exporter.q(r.name)},\"dayLabel\":${Exporter.q(r.dayLabel)},\"items\":[$ex]}"
                })
                append("]}")
            }
            val request = PutDataMapRequest.create("/tempotrain/routines").apply {
                dataMap.putString("json", json)
                dataMap.putLong("updatedAt", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context).putDataItem(request).await()
        } catch (_: Exception) { /* no watch paired: phone app works fully alone */ }
    }

    /** Insert a watch session once (UUID dedupe), with bounds-checked values. */
    suspend fun ingestWatchSession(context: Context, text: String) {
        val root = MiniJson.parse(text) as? Map<*, *> ?: return
        val dao = db(context).dao()
        val externalId = root["id"]?.toString()?.takeIf { it.isNotBlank() }?.take(64)
        if (externalId != null && dao.sessionCountByExternalId(externalId) > 0) return
        val now = System.currentTimeMillis()
        val startedAt = ((root["startedAt"] as? Number)?.toLong() ?: now).coerceIn(1L, now + 86_400_000L)
        val endedAt = ((root["endedAt"] as? Number)?.toLong() ?: now).coerceIn(startedAt, now + 86_400_000L)
        val sessionId = dao.insertSession(
            Session(
                name = (root["name"]?.toString() ?: "Watch workout").take(120).ifBlank { "Watch workout" },
                startedAt = startedAt,
                endedAt = endedAt,
                source = "watch",
                externalId = externalId
            )
        )
        if (sessionId <= 0) return // duplicate externalId raced us
        val sets = ((root["sets"] as? List<*>) ?: emptyList<Any>()).filterIsInstance<Map<*, *>>()
        dao.insertSetLogs(sets.take(500).mapIndexed { idx, s ->
            SetLog(
                sessionId = sessionId,
                exerciseName = (s["exercise"]?.toString() ?: "Exercise").take(120),
                setIndex = ((s["set"] as? Number)?.toInt() ?: (idx + 1)).coerceIn(1, 100),
                weightKg = ((s["weightKg"] as? Number)?.toDouble() ?: 0.0)
                    .takeIf { it.isFinite() }?.coerceIn(0.0, 2000.0) ?: 0.0,
                reps = ((s["reps"] as? Number)?.toInt() ?: 0).coerceIn(0, 1000),
                rpe = (s["rpe"] as? Number)?.toDouble()?.takeIf { it in 1.0..10.0 },
                completedAt = ((s["completedAt"] as? Number)?.toLong() ?: endedAt)
                    .coerceIn(startedAt, endedAt + 3_600_000L)
            )
        })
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
