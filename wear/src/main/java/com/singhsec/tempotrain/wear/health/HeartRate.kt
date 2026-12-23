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
 * permission first. Values are displayed live on-watch only: never stored,
 * never synced, never uploaded (no INTERNET permission).
 */
object HeartRateMonitor {
    fun flow(context: Context): Flow<Int> = callbackFlow {
        val client = HealthServices.getClient(context).measureClient
        val callback = object : MeasureCallback {
            override fun onAvailabilityChanged(dataType: DeltaDataType<*, *>, availability: Availability) {
                // Sensor lost (watch off wrist etc.): clear rather than show a stale bpm.
                if (!isHrAvailable(availability.toString())) trySend(0)
            }
            override fun onDataReceived(data: DataPointContainer) {
                val points = data.getData(DataType.HEART_RATE_BPM)
                points.lastOrNull()?.let { point ->
                    sanitizeBpm(point.value)?.let { trySend(it) }
                }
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

/** UNAVAILABLE contains AVAILABLE, so the negative case must win. */
internal fun isHrAvailable(availability: String): Boolean =
    availability.contains("AVAILABLE") && !availability.contains("UNAVAILABLE")

/** Plausible live bpm only; sensor garbage/NaN is dropped, never stored. */
internal fun sanitizeBpm(value: Double): Int? =
    if (value.isFinite()) value.toInt().takeIf { it in 20..250 } else null
