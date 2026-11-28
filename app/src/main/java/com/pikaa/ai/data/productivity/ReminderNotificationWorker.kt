package com.pikaa.ai.data.productivity

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.pikaa.ai.data.local.NotificationHistoryEntity
import com.pikaa.ai.data.local.PikaaDatabase
import com.pikaa.ai.data.notifications.IntelligentNotificationScheduler
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.domain.model.IntelligentNotificationCategory
import com.pikaa.ai.domain.model.NotificationDeliveryStatus
import com.pikaa.ai.domain.model.ProductivityTab
import com.pikaa.ai.domain.model.QuietHoursBehavior
import com.pikaa.ai.domain.model.QuietHoursEvaluator
import com.pikaa.ai.navigation.PikaaRoute
import java.util.UUID
import java.util.concurrent.TimeUnit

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
        val title = inputData.getString(KEY_REMINDER_TITLE).orEmpty().ifBlank { "Novexa Reminder" }
        val message = inputData.getString(KEY_REMINDER_MESSAGE).orEmpty().ifBlank { "Scheduled reminder from Novexa." }

        IntelligentNotificationScheduler.ensureAllChannels(applicationContext)

        val dao = PikaaDatabase.getInstance(applicationContext).pikaaDao()
        val notifPrefs = runCatching {
            UserPreferencesRepository(applicationContext).getIntelligentNotificationPrefsOnce()
        }.getOrNull()

        val now = System.currentTimeMillis()
        val targetRoute = PikaaRoute.productivityRoute(ProductivityTab.REMINDERS)

        // Strict opt-in guard: never send unsolicited reminders if user opted out.
        if (notifPrefs == null || !notifPrefs.isCategoryEnabled(IntelligentNotificationCategory.REMINDER)) {
            if (reminderId.isNotBlank()) {
                runCatching { dao.updateReminderActive(reminderId, false) }
            }
            return Result.success()
        }

        // Respect Quiet Hours
        if (QuietHoursEvaluator.isWithinQuietHours(notifPrefs, now)) {
            when (notifPrefs.quietHoursBehavior) {
                QuietHoursBehavior.DEFER_UNTIL_END -> {
                    val nextAllowed = QuietHoursEvaluator.nextAllowedTriggerMillis(notifPrefs, now)
                    ReminderScheduler.scheduleReminder(
                        context = applicationContext,
                        reminderId = reminderId,
                        title = title,
                        message = message,
                        triggerAtMillis = nextAllowed
                    )
                    runCatching {
                        dao.insertNotificationHistory(
                            NotificationHistoryEntity(
                                id = UUID.randomUUID().toString(),
                                ruleId = reminderId.takeIf { it.isNotBlank() },
                                category = IntelligentNotificationCategory.REMINDER.name,
                                title = title,
                                body = "Deferred during Quiet Hours (${notifPrefs.formattedQuietWindow()}).",
                                status = NotificationDeliveryStatus.DEFERRED_QUIET_HOURS.name,
                                isRead = false,
                                actionTargetRoute = targetRoute,
                                createdAt = now
                            )
                        )
                    }
                    return Result.success()
                }

                QuietHoursBehavior.LOG_SILENTLY -> {
                    runCatching {
                        dao.insertNotificationHistory(
                            NotificationHistoryEntity(
                                id = UUID.randomUUID().toString(),
                                ruleId = reminderId.takeIf { it.isNotBlank() },
                                category = IntelligentNotificationCategory.REMINDER.name,
                                title = title,
                                body = message,
                                status = NotificationDeliveryStatus.SILENCED_QUIET_HOURS.name,
                                isRead = false,
                                actionTargetRoute = targetRoute,
                                createdAt = now
                            )
                        )
                        if (reminderId.isNotBlank()) {
                            dao.updateReminderActive(reminderId, false)
                        }
                    }
                    return Result.success()
                }
            }
        }

        val posted = IntelligentNotificationScheduler.postSystemNotification(
            context = applicationContext,
            notificationId = reminderId.ifBlank { title }.hashCode(),
            category = IntelligentNotificationCategory.REMINDER,
            title = title,
            body = message,
            targetRoute = targetRoute
        )

        runCatching {
            dao.insertNotificationHistory(
                NotificationHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    ruleId = reminderId.takeIf { it.isNotBlank() },
                    category = IntelligentNotificationCategory.REMINDER.name,
                    title = title,
                    body = if (posted) message else "Notification permission was off. $message",
                    status = if (posted) {
                        NotificationDeliveryStatus.DELIVERED.name
                    } else {
                        NotificationDeliveryStatus.PERMISSION_BLOCKED.name
                    },
                    isRead = false,
                    actionTargetRoute = targetRoute,
                    createdAt = now
                )
            )
            if (reminderId.isNotBlank()) {
                dao.updateReminderActive(reminderId, false)
            }
        }

        return Result.success()
    }
}

object ReminderScheduler {
    fun ensureNotificationChannel(context: Context) {
        IntelligentNotificationScheduler.ensureAllChannels(context)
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
