package com.pikaa.ai.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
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
import com.pikaa.ai.PikaaContainer
import com.pikaa.ai.data.local.NotificationHistoryEntity
import com.pikaa.ai.data.local.PikaaDatabase
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.IntelligentNotificationCategory
import com.pikaa.ai.domain.model.NotificationDeliveryStatus
import com.pikaa.ai.domain.model.NotificationRepeatCadence
import com.pikaa.ai.domain.model.ProductivityTab
import com.pikaa.ai.domain.model.QuietHoursBehavior
import com.pikaa.ai.domain.model.QuietHoursEvaluator
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.SmartNotificationRule
import com.pikaa.ai.domain.model.StudyHubTab
import com.pikaa.ai.navigation.PikaaRoute
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "SmartNotifWorker"
private const val KEY_RULE_ID = "smart_rule_id"
private const val SMART_NOTIFICATION_TAG = "pikaa_smart_notification"

object IntelligentNotificationScheduler {

    fun ensureAllChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        IntelligentNotificationCategory.entries.forEach { category ->
            if (manager.getNotificationChannel(category.channelId) == null) {
                val importance = when (category) {
                    IntelligentNotificationCategory.REMINDER,
                    IntelligentNotificationCategory.TASK_DEADLINE,
                    IntelligentNotificationCategory.STUDY_SCHEDULE -> NotificationManager.IMPORTANCE_HIGH
                    IntelligentNotificationCategory.RESEARCH_UPDATE,
                    IntelligentNotificationCategory.CUSTOM_AI -> NotificationManager.IMPORTANCE_DEFAULT
                }
                val channel = NotificationChannel(
                    category.channelId,
                    category.channelName,
                    importance
                ).apply {
                    description = category.description
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }

    fun areNotificationsEnabled(context: Context): Boolean {
        return hasNotificationPermission(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun createAppNotificationSettingsIntent(context: Context): Intent {
        return Intent().apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                action = Settings.ACTION_APP_NOTIFICATION_SETTINGS
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else {
                action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun defaultTargetRouteFor(category: IntelligentNotificationCategory): String {
        return when (category) {
            IntelligentNotificationCategory.REMINDER -> PikaaRoute.productivityRoute(ProductivityTab.REMINDERS)
            IntelligentNotificationCategory.STUDY_SCHEDULE -> PikaaRoute.studyHubRoute(StudyHubTab.STUDY)
            IntelligentNotificationCategory.TASK_DEADLINE -> PikaaRoute.productivityRoute(ProductivityTab.TODOS)
            IntelligentNotificationCategory.RESEARCH_UPDATE -> PikaaRoute.WORKSPACE
            IntelligentNotificationCategory.CUSTOM_AI -> PikaaRoute.NOTIFICATIONS_CENTER
        }
    }

    fun scheduleRule(
        context: Context,
        ruleId: String,
        triggerAtMillis: Long
    ): String {
        ensureAllChannels(context)
        val delayMs = (triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(1_500L)
        val request = OneTimeWorkRequestBuilder<SmartNotificationWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_RULE_ID to ruleId))
            .addTag(SMART_NOTIFICATION_TAG)
            .addTag("pikaa_smart_rule_$ruleId")
            .build()

        WorkManager.getInstance(context.applicationContext).enqueue(request)
        return request.id.toString()
    }

    fun scheduleRule(context: Context, rule: SmartNotificationRule): String =
        scheduleRule(context, rule.id, rule.scheduledAtMillis)

    fun cancelWork(context: Context, workRequestId: String?) {
        val id = workRequestId?.takeIf { it.isNotBlank() } ?: return
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelWorkById(UUID.fromString(id))
        }
    }

    fun cancelRuleWork(context: Context, ruleId: String, workRequestId: String? = null) {
        cancelWork(context, workRequestId)
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelAllWorkByTag("pikaa_smart_rule_$ruleId")
        }
    }

    fun cancelAllSmartNotifications(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelAllWorkByTag(SMART_NOTIFICATION_TAG)
        }
    }

    fun postSystemNotification(
        context: Context,
        notificationId: Int,
        category: IntelligentNotificationCategory,
        title: String,
        body: String,
        targetRoute: String = defaultTargetRouteFor(category)
    ): Boolean {
        ensureAllChannels(context)
        if (!areNotificationsEnabled(context)) return false

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = PikaaRoute.ACTION_OPEN_NOTIFICATIONS
            putExtra(PikaaRoute.EXTRA_NOTIFICATION_TARGET_ROUTE, targetRoute)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = when (category) {
            IntelligentNotificationCategory.REMINDER,
            IntelligentNotificationCategory.TASK_DEADLINE,
            IntelligentNotificationCategory.STUDY_SCHEDULE -> NotificationCompat.PRIORITY_HIGH
            IntelligentNotificationCategory.RESEARCH_UPDATE,
            IntelligentNotificationCategory.CUSTOM_AI -> NotificationCompat.PRIORITY_DEFAULT
        }

        val notification = NotificationCompat.Builder(context, category.channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(category.badgeLabel)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS permission unavailable when posting notification", se)
            false
        }
    }
}

class SmartNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ruleId = inputData.getString(KEY_RULE_ID).orEmpty()
        if (ruleId.isBlank()) return Result.success()

        val dao = PikaaDatabase.getInstance(applicationContext).pikaaDao()
        val rule = dao.getSmartNotificationRuleById(ruleId) ?: return Result.success()
        if (!rule.isEnabled) return Result.success()

        val category = IntelligentNotificationCategory.fromName(rule.category)
        val cadence = NotificationRepeatCadence.fromName(rule.repeatCadence)
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val notifPrefs = runCatching {
            prefsRepo.getIntelligentNotificationPrefsOnce()
        }.getOrNull() ?: return Result.success()

        val now = System.currentTimeMillis()
        val targetRoute = IntelligentNotificationScheduler.defaultTargetRouteFor(category)

        // Strict opt-in enforcement: never deliver unsolicited notifications if master or category opt-in is off.
        if (!notifPrefs.isCategoryEnabled(category)) {
            dao.updateSmartNotificationRuleState(
                ruleId = rule.id,
                isEnabled = false,
                workRequestId = null,
                updatedAt = now
            )
            return Result.success()
        }

        // Quiet Hours enforcement
        if (QuietHoursEvaluator.isWithinQuietHours(notifPrefs, now)) {
            when (notifPrefs.quietHoursBehavior) {
                QuietHoursBehavior.DEFER_UNTIL_END -> {
                    val deferredMillis = QuietHoursEvaluator.nextAllowedTriggerMillis(notifPrefs, now)
                    val newWorkId = IntelligentNotificationScheduler.scheduleRule(
                        context = applicationContext,
                        ruleId = rule.id,
                        triggerAtMillis = deferredMillis
                    )
                    dao.updateSmartNotificationRuleSchedule(
                        ruleId = rule.id,
                        scheduledAtMillis = deferredMillis,
                        workRequestId = newWorkId,
                        updatedAt = now
                    )
                    dao.insertNotificationHistory(
                        NotificationHistoryEntity(
                            id = UUID.randomUUID().toString(),
                            ruleId = rule.id,
                            category = category.name,
                            title = rule.title,
                            body = "Deferred during Quiet Hours (${notifPrefs.formattedQuietWindow()}). Will deliver once Quiet Hours finish.",
                            status = NotificationDeliveryStatus.DEFERRED_QUIET_HOURS.name,
                            isRead = false,
                            actionTargetRoute = targetRoute,
                            createdAt = now
                        )
                    )
                    return Result.success()
                }

                QuietHoursBehavior.LOG_SILENTLY -> {
                    val resolvedBody = resolveNotificationBody(
                        category = category,
                        fallbackMessage = rule.message,
                        aiPrompt = rule.aiPrompt,
                        prefsRepo = prefsRepo
                    )
                    dao.insertNotificationHistory(
                        NotificationHistoryEntity(
                            id = UUID.randomUUID().toString(),
                            ruleId = rule.id,
                            category = category.name,
                            title = rule.title,
                            body = resolvedBody,
                            status = NotificationDeliveryStatus.SILENCED_QUIET_HOURS.name,
                            isRead = false,
                            actionTargetRoute = targetRoute,
                            createdAt = now
                        )
                    )
                    finalizeOrRescheduleRule(dao, rule.id, rule.scheduledAtMillis, cadence, now)
                    return Result.success()
                }
            }
        }

        val resolvedBody = resolveNotificationBody(
            category = category,
            fallbackMessage = rule.message,
            aiPrompt = rule.aiPrompt,
            prefsRepo = prefsRepo
        )

        val posted = IntelligentNotificationScheduler.postSystemNotification(
            context = applicationContext,
            notificationId = rule.id.hashCode(),
            category = category,
            title = rule.title,
            body = resolvedBody,
            targetRoute = targetRoute
        )

        val deliveryStatus = if (posted) {
            NotificationDeliveryStatus.DELIVERED
        } else {
            NotificationDeliveryStatus.PERMISSION_BLOCKED
        }

        dao.insertNotificationHistory(
            NotificationHistoryEntity(
                id = UUID.randomUUID().toString(),
                ruleId = rule.id,
                category = category.name,
                title = rule.title,
                body = if (posted) {
                    resolvedBody
                } else {
                    "Notification permission was off when this alert triggered. $resolvedBody"
                },
                status = deliveryStatus.name,
                isRead = false,
                actionTargetRoute = targetRoute,
                createdAt = now
            )
        )

        finalizeOrRescheduleRule(dao, rule.id, rule.scheduledAtMillis, cadence, now)
        return Result.success()
    }

    private suspend fun finalizeOrRescheduleRule(
        dao: com.pikaa.ai.data.local.PikaaDao,
        ruleId: String,
        previousTriggerMillis: Long,
        cadence: NotificationRepeatCadence,
        nowMillis: Long
    ) {
        val nextTrigger = cadence.computeNextTriggerMillis(previousTriggerMillis, nowMillis)
        if (nextTrigger != null) {
            val nextWorkId = IntelligentNotificationScheduler.scheduleRule(
                context = applicationContext,
                ruleId = ruleId,
                triggerAtMillis = nextTrigger
            )
            dao.updateSmartNotificationRuleSchedule(
                ruleId = ruleId,
                scheduledAtMillis = nextTrigger,
                workRequestId = nextWorkId,
                updatedAt = nowMillis
            )
        } else {
            dao.updateSmartNotificationRuleState(
                ruleId = ruleId,
                isEnabled = false,
                workRequestId = null,
                updatedAt = nowMillis
            )
        }
    }

    private suspend fun resolveNotificationBody(
        category: IntelligentNotificationCategory,
        fallbackMessage: String,
        aiPrompt: String,
        prefsRepo: UserPreferencesRepository
    ): String {
        val cleanPrompt = aiPrompt.trim()
        val supportsAiSynthesis = category == IntelligentNotificationCategory.CUSTOM_AI ||
            category == IntelligentNotificationCategory.RESEARCH_UPDATE
        if (!supportsAiSynthesis || cleanPrompt.isEmpty()) {
            return fallbackMessage.ifBlank { "Scheduled update from Novexa." }
        }

        return runCatching {
            val container = PikaaContainer.getInstance(applicationContext)
            if (!container.networkMonitor.isCurrentlyOnline()) {
                return@runCatching fallbackMessage
            }
            val userPrefs = prefsRepo.preferencesFlow.first()
            val generated = withTimeoutOrNull(15_000L) {
                val builder = StringBuilder()
                container.aiProvider.streamResponse(
                    prompt = cleanPrompt,
                    history = emptyList(),
                    responseStyle = ResponseStyle.CONCISE,
                    language = userPrefs.language,
                    persona = AiPersona.DEFAULT,
                    customInstructions = "Write a single, clear, helpful Android notification briefing in plain text (no Markdown symbols or headers), maximum 210 characters."
                ).collect { chunk ->
                    builder.append(chunk)
                }
                builder.toString()
                    .replace(com.pikaa.ai.ui.components.FastRegex.MARKDOWN_SYMBOLS, "")
                    .replace(com.pikaa.ai.ui.components.FastRegex.WHITESPACE, " ")
                    .trim()
                    .take(220)
            }
            generated?.takeIf { it.isNotBlank() } ?: fallbackMessage
        }.getOrElse {
            Log.w(TAG, "AI notification synthesis fell back to local message", it)
            fallbackMessage
        }.ifBlank { "Scheduled briefing ready in Novexa." }
    }
}
