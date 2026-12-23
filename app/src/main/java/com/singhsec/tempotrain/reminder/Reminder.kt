package com.singhsec.tempotrain.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.singhsec.tempotrain.MainActivity
import com.singhsec.tempotrain.R
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Daily training reminder via WorkManager (no exact-alarm permission needed). */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Training reminders", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "A nudge on training days" }
        )
        val intent = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Time to train")
            .setContentText("Your next workout is waiting in TempoTrain.")
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        try { nm.notify(42, notification) } catch (_: SecurityException) { /* permission not granted */ }
        return Result.success()
    }
    companion object { const val CHANNEL = "reminders" }
}

object Reminders {
    private const val WORK = "tempotrain_daily_reminder"
    /** Minutes until the next [hour]:00 (hour clamped 0..23); always >= 1. */
    internal fun delayMinutes(hour: Int, now: Calendar): Long {
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        return maxOf(1L, (next.timeInMillis - now.timeInMillis) / 60000)
    }

    fun schedule(context: Context, hour: Int) {
        val delayMin = delayMinutes(hour, Calendar.getInstance())
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMin, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
    fun cancel(context: Context) { WorkManager.getInstance(context).cancelUniqueWork(WORK) }
}
