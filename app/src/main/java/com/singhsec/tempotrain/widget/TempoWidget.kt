package com.singhsec.tempotrain.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.singhsec.tempotrain.MainActivity
import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.state.updateAppWidgetState

/** Home-screen widget: next workout + streak. State pushed from the app (no DB in widget). */
class TempoWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { WidgetContent() }
    }
    @Composable
    private fun WidgetContent() {
        val prefs = currentState<Preferences>()
        val next = WidgetText.nextLabel(prefs[stringPreferencesKey("next_workout")])
        val streak = prefs[intPreferencesKey("streak")] ?: 0
        Column(
            GlanceModifier.fillMaxSize().background(Color(0xFF101210)).padding(16.dp)
                .clickable(actionStartActivity(Intent(androidx.glance.LocalContext.current, MainActivity::class.java)))
        ) {
            Text("TEMPOTRAIN", style = TextStyle(color = ColorProvider(Color(0xFFC8FF00)), fontSize = 12.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.height(6.dp))
            Text(next.uppercase(), style = TextStyle(color = ColorProvider(Color(0xFFF2F0E6)), fontSize = 28.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.height(4.dp))
            Text(
                WidgetText.streakLabel(streak),
                style = TextStyle(color = ColorProvider(Color(0xFFA8ADA3)), fontSize = 14.sp)
            )
        }
    }
    companion object {
        suspend fun pushState(context: Context, nextWorkout: String, streak: Int) {
            try {
                val manager = GlanceAppWidgetManager(context)
                val ids = manager.getGlanceIds(TempoWidget::class.java)
                for (id in ids) {
                    updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
                        prefs.toMutablePreferences().apply {
                            this[stringPreferencesKey("next_workout")] = nextWorkout
                            this[intPreferencesKey("streak")] = streak
                        }
                    }
                    TempoWidget().update(context, id)
                }
            } catch (_: Exception) { /* no widget placed */ }
        }
    }
}

class TempoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TempoWidget()
}

object WidgetText {
    fun nextLabel(raw: String?): String =
        raw?.trim()?.takeIf { it.isNotEmpty() }?.take(60) ?: "Push Day"
    fun streakLabel(streak: Int): String =
        if (streak > 0) "$streak-DAY STREAK — KEEP IT ALIVE" else "TAP TO START TRAINING"
}
