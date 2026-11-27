package com.pikaa.ai.data.productivity

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.pikaa.ai.data.local.PikaaDatabase
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "ReminderWorker"
const val PIKAA_REMINDER_CHANNEL_ID = "pikaa_local_reminders"
private const val KEY_REMINDER_ID = "reminder_id"
private const val KEY_REMINDER_TITLE = "reminder_title"
private const val KEY_REMINDER_MESSAGE = "reminder_message"

class ReminderNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getString(KEY_REMINDER_ID).orEmpty()
        val title = inputData.getString(KEY_REMINDER_TITLE).orEmpty().ifBlank { "Pikaa AI Reminder" }
        val message = inputData.getString(KEY_REMINDER_MESSAGE).orEmpty().ifBlank { "Scheduled reminder from Pikaa AI." }

        ReminderScheduler.ensureNotificationChannel(applicationContext)

        val remindersEnabled = runCatching {
            com.pikaa.ai.data.preferences.UserPreferencesRepository(applicationContext)
                .isReminderNotificationsEnabled()
        }.getOrDefault(true)

        val canNotify = remindersEnabled && (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    applicationContext,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            )

        if (canNotify) {
            val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                applicationContext,
                reminderId.hashCode(),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(applicationContext, PIKAA_REMINDER_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            try {
                NotificationManagerCompat.from(applicationContext)
                    .notify(reminderId.hashCode(), notification)
            } catch (se: SecurityException) {
                Log.w(TAG, "Notification permission unavailable at fire time", se)
            }
        }

        if (reminderId.isNotBlank()) {
            runCatching {
                PikaaDatabase.getInstance(applicationContext)
                    .pikaaDao()
                    .updateReminderActive(reminderId, false)
            }
        }

        return Result.success()
    }
}

object ReminderScheduler {
    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(PIKAA_REMINDER_CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    PIKAA_REMINDER_CHANNEL_ID,
                    "Pikaa AI Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Local productivity reminders scheduled in Pikaa AI"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun scheduleReminder(
        context: Context,
        reminderId: String,
        title: String,
        message: String,
        triggerAtMillis: Long
    ): String {
        ensureNotificationChannel(context)
        val delayMs = (triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)
        val workRequest = OneTimeWorkRequestBuilder<ReminderNotificationWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    KEY_REMINDER_ID to reminderId,
                    KEY_REMINDER_TITLE to title,
                    KEY_REMINDER_MESSAGE to message
                )
            )
            .addTag("pikaa_reminder")
            .build()

        WorkManager.getInstance(context.applicationContext).enqueue(workRequest)
        return workRequest.id.toString()
    }

    fun cancelReminder(context: Context, workRequestId: String?) {
        val id = workRequestId?.takeIf { it.isNotBlank() } ?: return
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelWorkById(UUID.fromString(id))
        }
    }

    fun cancelAllReminders(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelAllWorkByTag("pikaa_reminder")
        }
    }
}
