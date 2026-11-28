package com.pikaa.ai.domain.model

import java.util.Calendar
import java.util.Locale

enum class IntelligentNotificationCategory(
    val channelId: String,
    val channelName: String,
    val displayName: String,
    val description: String,
    val badgeLabel: String
) {
    REMINDER(
        channelId = "pikaa_local_reminders",
        channelName = "Novexa Reminders",
        displayName = "Reminders",
        description = "Local productivity reminders you explicitly schedule",
        badgeLabel = "Reminder"
    ),
    STUDY_SCHEDULE(
        channelId = "pikaa_study_schedules",
        channelName = "Study Schedules",
        displayName = "Study Schedules",
        description = "Study blocks, focus sessions, and spaced-repetition alerts",
        badgeLabel = "Study"
    ),
    TASK_DEADLINE(
        channelId = "pikaa_task_deadlines",
        channelName = "Task Deadlines",
        displayName = "Task Deadlines",
        description = "Due-date alerts linked to your Productivity To-Do tasks",
        badgeLabel = "Deadline"
    ),
    RESEARCH_UPDATE(
        channelId = "pikaa_research_updates",
        channelName = "Saved Research Updates",
        displayName = "Saved Research Updates",
        description = "Scheduled check-ins and AI refresh digests for saved research topics",
        badgeLabel = "Research"
    ),
    CUSTOM_AI(
        channelId = "pikaa_ai_briefings",
        channelName = "Custom AI Notifications",
        displayName = "Custom AI Alerts",
        description = "User-configured AI prompts, daily briefs, and check-ins on your schedule",
        badgeLabel = "AI Alert"
    );

    companion object {
        fun fromName(name: String?): IntelligentNotificationCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: REMINDER
    }
}

enum class NotificationRepeatCadence(
    val label: String,
    val shortLabel: String
) {
    ONCE("One-time", "Once"),
    DAILY("Every day", "Daily"),
    WEEKDAYS("Weekdays (Mon–Fri)", "Weekdays"),
    WEEKLY("Every week", "Weekly");

    fun computeNextTriggerMillis(previousTriggerMillis: Long, nowMillis: Long = System.currentTimeMillis()): Long? {
        if (this == ONCE) return null
        val cal = Calendar.getInstance().apply {
            timeInMillis = previousTriggerMillis
        }
        var guard = 0
        while (cal.timeInMillis <= nowMillis + 30_000L && guard < 400) {
            when (this) {
                DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
                WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                WEEKDAYS -> {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                    while (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                        cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                    ) {
                        cal.add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                ONCE -> return null
            }
            guard++
        }
        return cal.timeInMillis
    }

    companion object {
        fun fromName(name: String?): NotificationRepeatCadence =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: ONCE
    }
}

enum class QuietHoursBehavior(
    val label: String,
    val description: String
) {
    DEFER_UNTIL_END(
        label = "Defer until Quiet Hours end",
        description = "Hold notifications quietly and deliver them when Quiet Hours finish"
    ),
    LOG_SILENTLY(
        label = "Log silently in History",
        description = "Never ring or pop up; record quietly in Notification History instead"
    );

    companion object {
        fun fromName(name: String?): QuietHoursBehavior =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DEFER_UNTIL_END
    }
}

enum class NotificationDeliveryStatus(val label: String) {
    DELIVERED("Delivered"),
    DEFERRED_QUIET_HOURS("Deferred (Quiet Hours)"),
    SILENCED_QUIET_HOURS("Silenced (Quiet Hours)"),
    SKIPPED_OPT_OUT("Paused (Opted Out)"),
    PERMISSION_BLOCKED("Permission Needed"),
    PREVIEW_SENT("Test Alert");

    companion object {
        fun fromName(name: String?): NotificationDeliveryStatus =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DELIVERED
    }
}

data class IntelligentNotificationPreferences(
    val masterOptInEnabled: Boolean = false,
    val remindersEnabled: Boolean = false,
    val studySchedulesEnabled: Boolean = false,
    val taskDeadlinesEnabled: Boolean = false,
    val researchUpdatesEnabled: Boolean = false,
    val customAiNotificationsEnabled: Boolean = false,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartHour: Int = 22,
    val quietHoursStartMinute: Int = 0,
    val quietHoursEndHour: Int = 7,
    val quietHoursEndMinute: Int = 0,
    val quietHoursBehavior: QuietHoursBehavior = QuietHoursBehavior.DEFER_UNTIL_END
) {
    fun isCategoryEnabled(category: IntelligentNotificationCategory): Boolean {
        if (!masterOptInEnabled) return false
        return when (category) {
            IntelligentNotificationCategory.REMINDER -> remindersEnabled
            IntelligentNotificationCategory.STUDY_SCHEDULE -> studySchedulesEnabled
            IntelligentNotificationCategory.TASK_DEADLINE -> taskDeadlinesEnabled
            IntelligentNotificationCategory.RESEARCH_UPDATE -> researchUpdatesEnabled
            IntelligentNotificationCategory.CUSTOM_AI -> customAiNotificationsEnabled
        }
    }

    val enabledCategoryCount: Int
        get() = IntelligentNotificationCategory.entries.count { isCategoryEnabled(it) }

    fun formattedQuietWindow(): String =
        String.format(
            Locale.US,
            "%02d:%02d – %02d:%02d",
            quietHoursStartHour.coerceIn(0, 23),
            quietHoursStartMinute.coerceIn(0, 59),
            quietHoursEndHour.coerceIn(0, 23),
            quietHoursEndMinute.coerceIn(0, 59)
        )
}

data class SmartNotificationRule(
    val id: String,
    val category: IntelligentNotificationCategory,
    val title: String,
    val message: String,
    val aiPrompt: String = "",
    val linkedEntityId: String? = null,
    val linkedEntityType: String? = null,
    val scheduledAtMillis: Long,
    val repeatCadence: NotificationRepeatCadence = NotificationRepeatCadence.ONCE,
    val isEnabled: Boolean = true,
    val workRequestId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class NotificationHistoryItem(
    val id: String,
    val ruleId: String? = null,
    val category: IntelligentNotificationCategory,
    val title: String,
    val body: String,
    val status: NotificationDeliveryStatus,
    val isRead: Boolean = false,
    val actionTargetRoute: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

object QuietHoursEvaluator {

    fun isWithinQuietHours(
        prefs: IntelligentNotificationPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!prefs.quietHoursEnabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMinutes = prefs.quietHoursStartHour.coerceIn(0, 23) * 60 + prefs.quietHoursStartMinute.coerceIn(0, 59)
        val endMinutes = prefs.quietHoursEndHour.coerceIn(0, 23) * 60 + prefs.quietHoursEndMinute.coerceIn(0, 59)

        if (startMinutes == endMinutes) return false
        return if (startMinutes < endMinutes) {
            nowMinutes in startMinutes until endMinutes
        } else {
            // Overnight span e.g. 22:00 to 07:00
            nowMinutes >= startMinutes || nowMinutes < endMinutes
        }
    }

    fun nextAllowedTriggerMillis(
        prefs: IntelligentNotificationPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        if (!isWithinQuietHours(prefs, nowMillis)) return nowMillis
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMinutes = prefs.quietHoursStartHour.coerceIn(0, 23) * 60 + prefs.quietHoursStartMinute.coerceIn(0, 59)
        val endMinutes = prefs.quietHoursEndHour.coerceIn(0, 23) * 60 + prefs.quietHoursEndMinute.coerceIn(0, 59)

        if (startMinutes > endMinutes && nowMinutes >= startMinutes) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        cal.set(Calendar.HOUR_OF_DAY, prefs.quietHoursEndHour.coerceIn(0, 23))
        cal.set(Calendar.MINUTE, prefs.quietHoursEndMinute.coerceIn(0, 59))
        cal.set(Calendar.SECOND, 5)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }
}
