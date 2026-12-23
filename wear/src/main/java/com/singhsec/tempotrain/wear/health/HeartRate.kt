package com.singhsec.tempotrain.wear.health

import android.content.Context
import androidx.health.services.client.HealthServices
import androidx.health.services.client.MeasureCallback
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.DeltaDataType
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Optional live heart rate via Health Services (MeasureClient).
 * Off by default; caller must hold BODY_SENSORS (Wear target 35) runtime
 * permission first. Values are displayed on-watch and stored only in the
 * on-device workout payload — never uploaded (no INTERNET permission).
 */
object HeartRateMonitor {
    fun flow(context: Context): Flow<Int> = callbackFlow {
        val client = HealthServices.getClient(context).measureClient
        val callback = object : MeasureCallback {
            override fun onAvailabilityChanged(dataType: DeltaDataType<*, *>, availability: Availability) {}
            override fun onDataReceived(data: DataPointContainer) {
                val points = data.getData(DataType.HEART_RATE_BPM)
                points.lastOrNull()?.let { trySend(it.value.toInt()) }
            }
        }
        try {
            client.registerMeasureCallback(DataType.HEART_RATE_BPM, callback)
        } catch (_: Exception) { /* sensor unavailable on this watch */ }
        awaitClose {
            try { client.unregisterMeasureCallbackAsync(DataType.HEART_RATE_BPM, callback) }
            catch (_: Exception) { }
        }
    }
}
