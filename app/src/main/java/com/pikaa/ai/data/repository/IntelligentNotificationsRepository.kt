package com.pikaa.ai.data.repository

import android.content.Context
import com.pikaa.ai.data.local.NotificationHistoryEntity
import com.pikaa.ai.data.local.PikaaDao
import com.pikaa.ai.data.local.SmartNotificationRuleEntity
import com.pikaa.ai.data.notifications.IntelligentNotificationScheduler
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.productivity.ReminderScheduler
import com.pikaa.ai.domain.model.IntelligentNotificationCategory
import com.pikaa.ai.domain.model.IntelligentNotificationPreferences
import com.pikaa.ai.domain.model.NotificationDeliveryStatus
import com.pikaa.ai.domain.model.NotificationHistoryItem
import com.pikaa.ai.domain.model.NotificationRepeatCadence
import com.pikaa.ai.domain.model.PlannerEvent
import com.pikaa.ai.domain.model.QuietHoursBehavior
import com.pikaa.ai.domain.model.SmartNotificationRule
import com.pikaa.ai.domain.model.TodoItem
import com.pikaa.ai.domain.model.WorkspaceItem
import com.pikaa.ai.navigation.PikaaRoute
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class IntelligentNotificationsRepository(
    private val appContext: Context,
    private val dao: PikaaDao,
    private val preferencesRepository: UserPreferencesRepository
) {
    val preferencesFlow: Flow<IntelligentNotificationPreferences> =
        preferencesRepository.intelligentNotificationPrefsFlow

    val rulesFlow: Flow<List<SmartNotificationRule>> =
        dao.observeAllSmartNotificationRules().map { list -> list.map { it.toDomain() } }

    val historyFlow: Flow<List<NotificationHistoryItem>> =
        dao.observeNotificationHistory().map { list -> list.map { it.toDomain() } }

    val unreadCountFlow: Flow<Int> =
        dao.observeUnreadNotificationCount()

    fun hasNotificationPermission(): Boolean =
        IntelligentNotificationScheduler.hasNotificationPermission(appContext)

    fun areNotificationsEnabled(): Boolean =
        IntelligentNotificationScheduler.areNotificationsEnabled(appContext)

    suspend fun setMasterOptIn(enabled: Boolean) {
        preferencesRepository.setIntelligentNotificationsMasterOptIn(enabled)
        if (!enabled) {
            IntelligentNotificationScheduler.cancelAllSmartNotifications(appContext)
            ReminderScheduler.cancelAllReminders(appContext)
        } else {
            IntelligentNotificationScheduler.ensureAllChannels(appContext)
            rescheduleEligibleRules()
        }
    }

    suspend fun setCategoryOptIn(category: IntelligentNotificationCategory, enabled: Boolean) {
        preferencesRepository.setNotificationCategoryOptIn(category, enabled)
        if (enabled) {
            IntelligentNotificationScheduler.ensureAllChannels(appContext)
        }
        val prefs = preferencesRepository.getIntelligentNotificationPrefsOnce()
        val rules = dao.getAllSmartNotificationRulesOnce()
            .filter { IntelligentNotificationCategory.fromName(it.category) == category }

        val now = System.currentTimeMillis()
        rules.forEach { rule ->
            if (!enabled || !prefs.masterOptInEnabled) {
                IntelligentNotificationScheduler.cancelRuleWork(appContext, rule.id, rule.workRequestId)
                dao.updateSmartNotificationRuleSchedule(
                    ruleId = rule.id,
                    scheduledAtMillis = rule.scheduledAtMillis,
                    workRequestId = null,
                    updatedAt = now
                )
            } else if (rule.isEnabled && rule.scheduledAtMillis > now) {
                val workId = IntelligentNotificationScheduler.scheduleRule(
                    context = appContext,
                    ruleId = rule.id,
                    triggerAtMillis = rule.scheduledAtMillis
                )
                dao.updateSmartNotificationRuleSchedule(
                    ruleId = rule.id,
                    scheduledAtMillis = rule.scheduledAtMillis,
                    workRequestId = workId,
                    updatedAt = now
                )
            }
        }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        preferencesRepository.setQuietHoursEnabled(enabled)
    }

    suspend fun setQuietHoursWindow(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ) {
        preferencesRepository.setQuietHoursWindow(startHour, startMinute, endHour, endMinute)
    }

    suspend fun setQuietHoursBehavior(behavior: QuietHoursBehavior) {
        preferencesRepository.setQuietHoursBehavior(behavior)
    }

    suspend fun createOrUpdateRule(
        existingRuleId: String? = null,
        category: IntelligentNotificationCategory,
        title: String,
        message: String,
        aiPrompt: String = "",
        linkedEntityId: String? = null,
        linkedEntityType: String? = null,
        scheduledAtMillis: Long,
        repeatCadence: NotificationRepeatCadence = NotificationRepeatCadence.ONCE,
        optInIfNeeded: Boolean = true
    ): SmartNotificationRule? {
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.isEmpty()) return null
        val cleanMessage = message.trim().ifBlank {
            when (category) {
                IntelligentNotificationCategory.REMINDER -> "Scheduled reminder in Novexa."
                IntelligentNotificationCategory.STUDY_SCHEDULE -> "Time for your scheduled study session."
                IntelligentNotificationCategory.TASK_DEADLINE -> "Upcoming task deadline in Productivity Suite."
                IntelligentNotificationCategory.RESEARCH_UPDATE -> "Scheduled research check-in ready."
                IntelligentNotificationCategory.CUSTOM_AI -> "Your custom AI briefing is ready."
            }
        }.take(260)

        if (optInIfNeeded) {
            preferencesRepository.setIntelligentNotificationsMasterOptIn(true)
            preferencesRepository.setNotificationCategoryOptIn(category, true)
        }

        val prefs = preferencesRepository.getIntelligentNotificationPrefsOnce()
        val now = System.currentTimeMillis()
        val ruleId = existingRuleId ?: UUID.randomUUID().toString()
        val existing = existingRuleId?.let { dao.getSmartNotificationRuleById(it) }
        if (existing != null) {
            IntelligentNotificationScheduler.cancelRuleWork(appContext, existing.id, existing.workRequestId)
        }

        val effectiveTrigger = scheduledAtMillis.coerceAtLeast(now + 10_000L)
        val workId = if (prefs.isCategoryEnabled(category)) {
            IntelligentNotificationScheduler.scheduleRule(
                context = appContext,
                ruleId = ruleId,
                triggerAtMillis = effectiveTrigger
            )
        } else {
            null
        }

        val entity = SmartNotificationRuleEntity(
            id = ruleId,
            category = category.name,
            title = cleanTitle,
            message = cleanMessage,
            aiPrompt = aiPrompt.trim().take(500),
            linkedEntityId = linkedEntityId,
            linkedEntityType = linkedEntityType,
            scheduledAtMillis = effectiveTrigger,
            repeatCadence = repeatCadence.name,
            isEnabled = true,
            workRequestId = workId,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        dao.upsertSmartNotificationRule(entity)
        return entity.toDomain()
    }

    suspend fun scheduleTaskDeadlineAlert(
        todo: TodoItem,
        triggerAtMillis: Long
    ): SmartNotificationRule? {
        val detail = todo.notes.takeIf { it.isNotBlank() }
            ?: "Priority: ${todo.priority.label} • Tap to review your task."
        return createOrUpdateRule(
            category = IntelligentNotificationCategory.TASK_DEADLINE,
            title = "Deadline: ${todo.title}",
            message = detail,
            linkedEntityId = todo.id,
            linkedEntityType = "todo",
            scheduledAtMillis = triggerAtMillis,
            repeatCadence = NotificationRepeatCadence.ONCE,
            optInIfNeeded = true
        )
    }

    suspend fun scheduleStudyEventAlert(
        event: PlannerEvent,
        triggerAtMillis: Long,
        repeatCadence: NotificationRepeatCadence = NotificationRepeatCadence.ONCE
    ): SmartNotificationRule? {
        val detail = buildString {
            append("${event.startTime} – ${event.endTime}")
            if (event.notes.isNotBlank()) {
                append(" • ")
                append(event.notes)
            }
        }
        return createOrUpdateRule(
            category = IntelligentNotificationCategory.STUDY_SCHEDULE,
            title = "Study Block: ${event.title}",
            message = detail,
            linkedEntityId = event.id,
            linkedEntityType = "planner_event",
            scheduledAtMillis = triggerAtMillis,
            repeatCadence = repeatCadence,
            optInIfNeeded = true
        )
    }

    suspend fun scheduleResearchUpdateAlert(
        workspaceItem: WorkspaceItem,
        triggerAtMillis: Long,
        repeatCadence: NotificationRepeatCadence = NotificationRepeatCadence.WEEKLY
    ): SmartNotificationRule? {
        val snippet = workspaceItem.content.take(160).replace("\n", " ").trim()
        val prompt = "Provide a concise 1-2 sentence follow-up research prompt or next-step insight for my saved research document titled '${workspaceItem.title}'. Context: $snippet"
        return createOrUpdateRule(
            category = IntelligentNotificationCategory.RESEARCH_UPDATE,
            title = "Research Check-In: ${workspaceItem.title}",
            message = "Time to revisit your saved research document '${workspaceItem.title}'.",
            aiPrompt = prompt,
            linkedEntityId = workspaceItem.id,
            linkedEntityType = "workspace_item",
            scheduledAtMillis = triggerAtMillis,
            repeatCadence = repeatCadence,
            optInIfNeeded = true
        )
    }

    suspend fun toggleRuleEnabled(rule: SmartNotificationRule, enabled: Boolean) {
        val now = System.currentTimeMillis()
        IntelligentNotificationScheduler.cancelRuleWork(appContext, rule.id, rule.workRequestId)

        if (!enabled) {
            dao.updateSmartNotificationRuleState(
                ruleId = rule.id,
                isEnabled = false,
                workRequestId = null,
                updatedAt = now
            )
            return
        }

        val prefs = preferencesRepository.getIntelligentNotificationPrefsOnce()
        var targetMillis = rule.scheduledAtMillis
        if (targetMillis <= now + 5_000L) {
            targetMillis = rule.repeatCadence.computeNextTriggerMillis(targetMillis, now)
                ?: (now + 15 * 60_000L)
        }

        val workId = if (prefs.isCategoryEnabled(rule.category)) {
            IntelligentNotificationScheduler.scheduleRule(
                context = appContext,
                ruleId = rule.id,
                triggerAtMillis = targetMillis
            )
        } else {
            null
        }

        dao.upsertSmartNotificationRule(
            SmartNotificationRuleEntity(
                id = rule.id,
                category = rule.category.name,
                title = rule.title,
                message = rule.message,
                aiPrompt = rule.aiPrompt,
                linkedEntityId = rule.linkedEntityId,
                linkedEntityType = rule.linkedEntityType,
                scheduledAtMillis = targetMillis,
                repeatCadence = rule.repeatCadence.name,
                isEnabled = true,
                workRequestId = workId,
                createdAt = rule.createdAt,
                updatedAt = now
            )
        )
    }

    suspend fun deleteRule(rule: SmartNotificationRule) {
        IntelligentNotificationScheduler.cancelRuleWork(appContext, rule.id, rule.workRequestId)
        dao.deleteSmartNotificationRuleById(rule.id)
    }

    suspend fun sendUserInitiatedTestNotification(): Boolean {
        val now = System.currentTimeMillis()
        val title = "Novexa Smart Notifications Active"
        val body = "Your opt-in notification channel is working. Novexa only alerts you for schedules you configure."
        val posted = IntelligentNotificationScheduler.postSystemNotification(
            context = appContext,
            notificationId = (now % Int.MAX_VALUE).toInt(),
            category = IntelligentNotificationCategory.CUSTOM_AI,
            title = title,
            body = body,
            targetRoute = PikaaRoute.NOTIFICATIONS_CENTER
        )
        dao.insertNotificationHistory(
            NotificationHistoryEntity(
                id = UUID.randomUUID().toString(),
                ruleId = null,
                category = IntelligentNotificationCategory.CUSTOM_AI.name,
                title = title,
                body = if (posted) body else "Notification permission is currently disabled in Android Settings.",
                status = if (posted) {
                    NotificationDeliveryStatus.PREVIEW_SENT.name
                } else {
                    NotificationDeliveryStatus.PERMISSION_BLOCKED.name
                },
                isRead = posted,
                actionTargetRoute = PikaaRoute.NOTIFICATIONS_CENTER,
                createdAt = now
            )
        )
        return posted
    }

    suspend fun markHistoryRead(historyId: String) {
        dao.markNotificationHistoryRead(historyId)
    }

    suspend fun markAllHistoryRead() {
        dao.markAllNotificationHistoryRead()
    }

    suspend fun deleteHistoryItem(historyId: String) {
        dao.deleteNotificationHistoryById(historyId)
    }

    suspend fun clearHistory() {
        dao.clearNotificationHistory()
    }

    private suspend fun rescheduleEligibleRules() {
        val prefs = preferencesRepository.getIntelligentNotificationPrefsOnce()
        if (!prefs.masterOptInEnabled) return
        val now = System.currentTimeMillis()
        dao.getAllSmartNotificationRulesOnce().forEach { rule ->
            val category = IntelligentNotificationCategory.fromName(rule.category)
            if (rule.isEnabled && prefs.isCategoryEnabled(category)) {
                val targetTime = if (rule.scheduledAtMillis > now + 5_000L) {
                    rule.scheduledAtMillis
                } else {
                    NotificationRepeatCadence.fromName(rule.repeatCadence)
                        .computeNextTriggerMillis(rule.scheduledAtMillis, now)
                }
                if (targetTime != null) {
                    IntelligentNotificationScheduler.cancelRuleWork(appContext, rule.id, rule.workRequestId)
                    val workId = IntelligentNotificationScheduler.scheduleRule(
                        context = appContext,
                        ruleId = rule.id,
                        triggerAtMillis = targetTime
                    )
                    dao.updateSmartNotificationRuleSchedule(
                        ruleId = rule.id,
                        scheduledAtMillis = targetTime,
                        workRequestId = workId,
                        updatedAt = now
                    )
                }
            }
        }
    }
}

private fun SmartNotificationRuleEntity.toDomain() = SmartNotificationRule(
    id = id,
    category = IntelligentNotificationCategory.fromName(category),
    title = title,
    message = message,
    aiPrompt = aiPrompt,
    linkedEntityId = linkedEntityId,
    linkedEntityType = linkedEntityType,
    scheduledAtMillis = scheduledAtMillis,
    repeatCadence = NotificationRepeatCadence.fromName(repeatCadence),
    isEnabled = isEnabled,
    workRequestId = workRequestId,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun NotificationHistoryEntity.toDomain() = NotificationHistoryItem(
    id = id,
    ruleId = ruleId,
    category = IntelligentNotificationCategory.fromName(category),
    title = title,
    body = body,
    status = NotificationDeliveryStatus.fromName(status),
    isRead = isRead,
    actionTargetRoute = actionTargetRoute,
    createdAt = createdAt
)
