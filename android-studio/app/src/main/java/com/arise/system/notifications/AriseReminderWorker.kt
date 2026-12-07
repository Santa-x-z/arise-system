package com.arise.system.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

class AriseReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString("title") ?: "ARISE System Reminder"
        val body = inputData.getString("body") ?: "Your daily quests are waiting."
        showNotification(applicationContext, title, body)
        return Result.success()
    }

    companion object {
        private const val CHANNEL_ID = "arise_system_reminders"
        private const val HYDRATION_WORK = "arise_hydration_reminder"
        private const val WORKOUT_WORK = "arise_workout_reminder"

        fun scheduleHydrationReminder(context: Context, intervalMinutes: Long = 120L) {
            if (intervalMinutes <= 0L) {
                WorkManager.getInstance(context).cancelUniqueWork(HYDRATION_WORK)
                return
            }
            val safeInterval = intervalMinutes.coerceAtLeast(15L)
            val request = PeriodicWorkRequestBuilder<AriseReminderWorker>(safeInterval, TimeUnit.MINUTES)
                .setInputData(
                    workDataOf(
                        "title" to "ARISE Hydration Protocol",
                        "body" to "Log your next water serving to stay on track."
                    )
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                HYDRATION_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun scheduleDailyWorkoutReminder(context: Context, hourOfDay: Int = 18) {
            val request = PeriodicWorkRequestBuilder<AriseReminderWorker>(24L, TimeUnit.HOURS)
                .setInputData(
                    workDataOf(
                        "title" to "ARISE Hunter Training",
                        "body" to "Scheduled training window (${String.format("%02d:00", hourOfDay)}). Stay consistent, Player."
                    )
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORKOUT_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancelAllReminders(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(HYDRATION_WORK)
            wm.cancelUniqueWork(WORKOUT_WORK)
        }

        private fun showNotification(context: Context, title: String, body: String) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "ARISE System Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                manager.createNotificationChannel(channel)
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .build()
            manager.notify(title.hashCode(), notification)
        }
    }
}
