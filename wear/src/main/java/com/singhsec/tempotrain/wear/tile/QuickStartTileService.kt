package com.singhsec.tempotrain.wear.tile

import android.content.ComponentName
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.FontStyleBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.singhsec.tempotrain.wear.MainActivity
import com.singhsec.tempotrain.wear.data.WatchPrefs

/** Quick-start Tile: next workout + streak, tap opens TempoTrain. */
class QuickStartTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val sync = WatchPrefs.load(this)
        val deviceParams = requestParams.deviceConfiguration
        val layout = LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHeight(DimensionBuilders.expand())
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setClickable(
                        ModifiersBuilders.Clickable.Builder()
                            .setId("open")
                            .setOnClick(
                                ActionBuilders.LaunchAction.Builder()
                                    .setAndroidActivity(
                                        ActionBuilders.AndroidActivity.Builder()
                                            .setPackageName(packageName)
                                            .setClassName(ComponentName(this, MainActivity::class.java).className)
                                            .build()
                                    ).build()
                            ).build()
                    ).build()
            )
            .addContent(
                LayoutElementBuilders.Column.Builder()
                    .setWidth(DimensionBuilders.wrap())
                    .setHeight(DimensionBuilders.wrap())
                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    .addContent(text("TEMPO TRAIN", 13f, 0xFFB6F09C.toInt(), bold = true))
                    .addContent(spacer(6f))
                    .addContent(text("Next: ${sync.nextWorkout}", 22f, 0xFFFFFFFF.toInt(), bold = true))
                    .addContent(spacer(4f))
                    .addContent(text(
                        if (sync.streak > 0) "${sync.streak}-day streak" else "Tap to train",
                        15f, 0xFFC9D4C5.toInt(), bold = false))
                    .addContent(spacer(8f))
                    .addContent(text("▶ Start", 16f, 0xFFB6F09C.toInt(), bold = true))
                    .build()
            )
            .build()
        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion("1")
            .setTileTimeline(
                TimelineBuilders.Timeline.Builder()
                    .addTimelineEntry(
                        TimelineBuilders.TimelineEntry.Builder()
                            .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(layout).build())
                            .build()
                    ).build()
            )
            .setFreshnessIntervalMillis(30 * 60 * 1000L)
            .build()
        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> =
        Futures.immediateFuture(ResourceBuilders.Resources.Builder().setVersion("1").build())

    private fun text(value: String, sizeSp: Float, color: Int, bold: Boolean): LayoutElementBuilders.Text =
        LayoutElementBuilders.Text.Builder()
            .setText(value)
            .setMaxLines(2)
            .setFontStyle(
                FontStyleBuilders.FontStyle.Builder()
                    .setSize(DimensionBuilders.sp(sizeSp))
                    .setColor(ColorBuilders.argb(color))
                    .setWeight(if (bold) FontStyleBuilders.FONT_WEIGHT_BOLD else FontStyleBuilders.FONT_WEIGHT_NORMAL)
                    .build()
            ).build()

    private fun spacer(heightDp: Float): LayoutElementBuilders.Spacer =
        LayoutElementBuilders.Spacer.Builder()
            .setHeight(DimensionBuilders.dp(heightDp)).build()
}
