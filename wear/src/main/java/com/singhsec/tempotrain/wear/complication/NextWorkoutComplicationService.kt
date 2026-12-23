package com.singhsec.tempotrain.wear.complication

import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService

class NextWorkoutComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        ShortTextComplicationData.Builder(PlainComplicationText.Builder("Push").build(), PlainComplicationText.Builder("Next workout").build()).build()
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? = getPreviewData(request.complicationType)
}
