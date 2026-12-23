package com.singhsec.tempotrain.sync

import android.content.Context
import androidx.room.Room
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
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
 * Phone -> watch: DataItem /tempotrain/routines (routines + next workout + streak + pro flag)
 * Watch -> phone: Message /tempotrain/session-finished (JSON session + sets)
 */
object PhoneSync {
    fun db(context: Context): TempoDatabase =
        Room.databaseBuilder(context.applicationContext, TempoDatabase::class.java, "tempotrain.db")
            .fallbackToDestructiveMigration()
            .build()

    suspend fun pushRoutines(
        context: Context, routines: List<Routine>,
        items: List<RoutineExercise>, nextWorkout: String, streak: Int, isPro: Boolean
    ) {
        try {
            val json = buildString {
                append("{\"nextWorkout\":").append(q(nextWorkout))
                append(",\"streak\":").append(streak)
                append(",\"isPro\":").append(isPro)
                append(",\"routines\":[")
                append(routines.joinToString(",") { r ->
                    val ex = items.filter { it.routineId == r.id }.joinToString(",") { re ->
                        "{\"exercise\":${q(re.exerciseName)},\"sets\":${re.sets},\"repBottom\":${re.repBottom}," +
                            "\"repTop\":${re.repTop},\"weightKg\":${re.targetWeightKg},\"restSec\":${re.restSec}," +
                            "\"superset\":${q(re.supersetGroup)}}"
                    }
                    "{\"name\":${q(r.name)},\"dayLabel\":${q(r.dayLabel)},\"items\":[$ex]}"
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

    private fun q(v: String) = "\"" + v.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

class PhoneWearListenerService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != "/tempotrain/session-finished") return
        val text = String(event.data, Charsets.UTF_8)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val root = MiniJson.parse(text) as? Map<*, *> ?: return@launch
                val dao = PhoneSync.db(applicationContext).dao()
                val startedAt = (root["startedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                val sessionId = dao.insertSession(
                    Session(
                        name = root["name"]?.toString() ?: "Watch workout",
                        startedAt = startedAt,
                        endedAt = (root["endedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                        source = "watch"
                    )
                )
                val sets = ((root["sets"] as? List<*>) ?: emptyList<Any>()).filterIsInstance<Map<*, *>>()
                dao.insertSetLogs(sets.mapIndexed { idx, s ->
                    SetLog(
                        sessionId = sessionId,
                        exerciseName = s["exercise"]?.toString() ?: "Exercise",
                        setIndex = (s["set"] as? Number)?.toInt() ?: (idx + 1),
                        weightKg = (s["weightKg"] as? Number)?.toDouble() ?: 0.0,
                        reps = (s["reps"] as? Number)?.toInt() ?: 0,
                        rpe = (s["rpe"] as? Number)?.toDouble(),
                        completedAt = (s["completedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                    )
                })
            } catch (_: Exception) { /* malformed watch payload: drop, never crash */ }
        }
    }
}
