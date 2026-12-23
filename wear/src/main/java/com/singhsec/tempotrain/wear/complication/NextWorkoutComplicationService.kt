package com.singhsec.tempotrain.wear.complication

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.singhsec.tempotrain.wear.MainActivity
import com.singhsec.tempotrain.wear.data.WatchPrefs

/** Watch-face complication: next workout (tap opens app). */
class NextWorkoutComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData =
        buildData("Push Day", 3)

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val sync = WatchPrefs.load(this)
        return buildData(sync.nextWorkout, sync.streak)
    }

    private fun buildData(nextWorkout: String, streak: Int): ComplicationData {
        val tap = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return ShortTextComplicationData.Builder(
            PlainComplicationText.Builder(complicationShortText(nextWorkout)).build(),
            PlainComplicationText.Builder(complicationDescription(nextWorkout, streak)).build()
        )
            .setTitle(PlainComplicationText.Builder("TEMPO").build())
            .setTapAction(tap)
            .build()
    }
}

/** Short text is capped without splitting a surrogate pair; blank falls back. */
internal fun complicationShortText(nextWorkout: String): String {
    val name = nextWorkout.trim().takeIf { it.isNotEmpty() } ?: return "TempoTrain"
    var end = minOf(name.length, 12)
    if (end < name.length && name[end - 1].isHighSurrogate()) end--
    return name.substring(0, end)
}

internal fun complicationDescription(nextWorkout: String, streak: Int): String =
    "Next workout ${nextWorkout.trim().takeIf { it.isNotEmpty() } ?: "TempoTrain"}" +
        if (streak > 0) ", $streak day streak" else ""
