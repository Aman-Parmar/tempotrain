package com.singhsec.tempotrain.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Sound + haptic cues for rest/interval transitions. Both user-toggleable. */
object Cues {
    fun beep(context: Context, enabled: Boolean, long: Boolean = false) {
        if (!enabled) return
        try {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tg.startTone(if (long) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, if (long) 600 else 200)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tg.release() }, 800)
        } catch (_: Exception) { /* audio unavailable: haptics still fire */ }
    }
    fun buzz(context: Context, enabled: Boolean, pattern: LongArray = longArrayOf(0, 120, 80, 200)) {
        if (!enabled) return
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (_: Exception) { }
    }
    fun phaseChange(context: Context, sound: Boolean, haptics: Boolean) {
        beep(context, sound); buzz(context, haptics, longArrayOf(0, 150, 70, 150))
    }
    fun finish(context: Context, sound: Boolean, haptics: Boolean) {
        beep(context, sound, long = true); buzz(context, haptics, longArrayOf(0, 250, 100, 250, 100, 400))
    }
    fun countdown(context: Context, sound: Boolean, haptics: Boolean) {
        beep(context, sound); buzz(context, haptics, longArrayOf(0, 60))
    }
}

/** Keep the screen awake during a workout/interval; clears on dispose. */
@androidx.compose.runtime.Composable
fun KeepScreenOn() {
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.DisposableEffect(Unit) {
        val window = (context as? android.app.Activity)?.window
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}
