package com.singhsec.tempotrain.wear.sync

import android.content.ComponentName
import android.content.Context
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.singhsec.tempotrain.wear.complication.NextWorkoutComplicationService
import com.singhsec.tempotrain.wear.data.WatchDatabase
import com.singhsec.tempotrain.wear.data.WatchPrefs
import com.singhsec.tempotrain.wear.data.WatchWorkout
import com.singhsec.tempotrain.wear.tile.QuickStartTileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Watch -> phone session sync + retry of unsynced workouts. */
object WatchSender {
    /**
     * Store-and-forward via a DataItem: Play services queues it while the phone
     * is unreachable and delivers on reconnect (MessageClient would just fail).
     * The payload carries a UUID so the phone dedupes redelivery.
     */
    suspend fun sendWorkout(context: Context, workout: WatchWorkout): Boolean {
        return try {
            val id = sessionId(workout.payloadJson, workout.startedAt)
            val request = PutDataMapRequest.create("/tempotrain/session/$id").apply {
                dataMap.putString("json", workout.payloadJson)
                dataMap.putLong("updatedAt", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context).putDataItem(request).await()
            true
        } catch (_: Exception) { false }
    }

    suspend fun saveAndSend(context: Context, name: String, startedAt: Long, payloadJson: String) {
        val dao = WatchDatabase.get(context).dao()
        val workout = WatchWorkout(name = name, startedAt = startedAt,
            endedAt = System.currentTimeMillis(), payloadJson = payloadJson)
        val id = dao.insert(workout)
        if (sendWorkout(context, workout)) dao.update(workout.copy(id = id, synced = true))
    }

    suspend fun retryUnsynced(context: Context) {
        val dao = WatchDatabase.get(context).dao()
        for (w in dao.unsynced()) {
            if (sendWorkout(context, w)) dao.update(w.copy(synced = true))
        }
    }

    fun requestSurfaceUpdates(context: Context) {
        try { TileService.getUpdater(context).requestUpdate(QuickStartTileService::class.java) }
        catch (_: Exception) { }
        try {
            ComplicationDataSourceUpdateRequester.create(
                context, ComponentName(context, NextWorkoutComplicationService::class.java)
            ).requestUpdateAll()
        } catch (_: Exception) { }
    }
}

/** Payload id used as the DataItem path segment; anything path-unsafe falls back. */
internal fun sessionId(payloadJson: String, startedAt: Long): String {
    val id = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(payloadJson)?.groupValues?.get(1)
    return id?.takeIf { it.matches(Regex("[A-Za-z0-9._-]{1,128}")) && it != "." && it != ".." }
        ?: "w$startedAt"
}

class WatchWearListenerService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == "/tempotrain/routines") {
                val json = DataMapItem.fromDataItem(event.dataItem).dataMap.getString("json")
                if (json != null) {
                    WatchPrefs.saveSync(applicationContext, json)
                    WatchSender.requestSurfaceUpdates(applicationContext)
                }
            }
        }
        CoroutineScope(Dispatchers.IO).launch { WatchSender.retryUnsynced(applicationContext) }
    }
}
