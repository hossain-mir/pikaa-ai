package com.pikaa.ai.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.repository.IntelligentNotificationsRepository
import com.pikaa.ai.data.repository.ProductivityAndMemoryRepository
import com.pikaa.ai.data.repository.WorkspaceRepository
import com.pikaa.ai.domain.model.IntelligentNotificationCategory
import com.pikaa.ai.domain.model.IntelligentNotificationPreferences
import com.pikaa.ai.domain.model.LocalReminder
import com.pikaa.ai.domain.model.NotificationHistoryItem
import com.pikaa.ai.domain.model.NotificationRepeatCadence
import com.pikaa.ai.domain.model.PlannerEvent
import com.pikaa.ai.domain.model.QuietHoursBehavior
import com.pikaa.ai.domain.model.SmartNotificationRule
import com.pikaa.ai.domain.model.TodoItem
import com.pikaa.ai.domain.model.WorkspaceItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class NotificationsCenterTab(val label: String) {
    SCHEDULES("Schedules"),
    PREFERENCES("Preferences"),
    HISTORY("History")
}

data class NotificationsCenterUiState(
    val selectedTab: NotificationsCenterTab = NotificationsCenterTab.SCHEDULES,
    val selectedCategoryFilter: IntelligentNotificationCategory? = null,
    val preferences: IntelligentNotificationPreferences = IntelligentNotificationPreferences(),
    val rules: List<SmartNotificationRule> = emptyList(),
    val history: List<NotificationHistoryItem> = emptyList(),
    val unreadCount: Int = 0,
    val activeTodos: List<TodoItem> = emptyList(),
    val plannerEvents: List<PlannerEvent> = emptyList(),
    val legacyReminders: List<LocalReminder> = emptyList(),
    val workspaceDocs: List<WorkspaceItem> = emptyList(),
    val hasNotificationPermission: Boolean = true,
    val areSystemNotificationsEnabled: Boolean = true
) {
    val filteredRules: List<SmartNotificationRule>
        get() = selectedCategoryFilter?.let { filter ->
            rules.filter { it.category == filter }
        } ?: rules

    val filteredHistory: List<NotificationHistoryItem>
        get() = selectedCategoryFilter?.let { filter ->
            history.filter { it.category == filter }
        } ?: history

    val activeRuleCount: Int
        get() = rules.count { it.isEnabled }
}

private data class LocalScreenState(
    val selectedTab: NotificationsCenterTab = NotificationsCenterTab.SCHEDULES,
    val selectedCategoryFilter: IntelligentNotificationCategory? = null,
    val hasNotificationPermission: Boolean = true,
    val areSystemNotificationsEnabled: Boolean = true
)

private data class ProductivitySnapshot(
    val activeTodos: List<TodoItem> = emptyList(),
    val plannerEvents: List<PlannerEvent> = emptyList(),
    val reminders: List<LocalReminder> = emptyList(),
    val workspaceDocs: List<WorkspaceItem> = emptyList()
)

class NotificationsCenterViewModel(
    private val notificationsRepository: IntelligentNotificationsRepository,
    private val productivityRepository: ProductivityAndMemoryRepository,
    private val workspaceRepository: WorkspaceRepository
) : ViewModel() {

    private val localState = MutableStateFlow(
        LocalScreenState(
            hasNotificationPermission = notificationsRepository.hasNotificationPermission(),
            areSystemNotificationsEnabled = notificationsRepository.areNotificationsEnabled()
        )
    )

    private val productivitySnapshotFlow = combine(
        productivityRepository.observeTodos(),
        productivityRepository.observePlannerEvents(),
        productivityRepository.observeReminders(),
        workspaceRepository.observeAllItems()
    ) { todos, events, reminders, docs ->
        ProductivitySnapshot(
            activeTodos = todos.filter { !it.isCompleted }.take(8),
            plannerEvents = events.take(8),
            reminders = reminders.filter { it.isActive }.take(8),
            workspaceDocs = docs.take(8)
        )
    }

    val uiState: StateFlow<NotificationsCenterUiState> = combine(
        localState,
        notificationsRepository.preferencesFlow,
        notificationsRepository.rulesFlow,
        notificationsRepository.historyFlow,
        productivitySnapshotFlow
    ) { local, prefs, rules, history, prod ->
        NotificationsCenterUiState(
            selectedTab = local.selectedTab,
            selectedCategoryFilter = local.selectedCategoryFilter,
            preferences = prefs,
            rules = rules,
            history = history,
            unreadCount = history.count { !it.isRead },
            activeTodos = prod.activeTodos,
            plannerEvents = prod.plannerEvents,
            legacyReminders = prod.reminders,
            workspaceDocs = prod.workspaceDocs,
            hasNotificationPermission = local.hasNotificationPermission,
            areSystemNotificationsEnabled = local.areSystemNotificationsEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = NotificationsCenterUiState(
            hasNotificationPermission = notificationsRepository.hasNotificationPermission(),
            areSystemNotificationsEnabled = notificationsRepository.areNotificationsEnabled()
        )
    )

    fun refreshPermissionStatus() {
        localState.update {
            it.copy(
                hasNotificationPermission = notificationsRepository.hasNotificationPermission(),
                areSystemNotificationsEnabled = notificationsRepository.areNotificationsEnabled()
            )
        }
    }

    fun selectTab(tab: NotificationsCenterTab) {
        localState.update { it.copy(selectedTab = tab) }
    }

    fun selectCategoryFilter(category: IntelligentNotificationCategory?) {
        localState.update { it.copy(selectedCategoryFilter = category) }
    }

    fun setMasterOptIn(enabled: Boolean) {
        viewModelScope.launch {
            notificationsRepository.setMasterOptIn(enabled)
        }
    }

    fun setCategoryOptIn(category: IntelligentNotificationCategory, enabled: Boolean) {
        viewModelScope.launch {
            notificationsRepository.setCategoryOptIn(category, enabled)
        }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch {
            notificationsRepository.setQuietHoursEnabled(enabled)
        }
    }

    fun setQuietHoursWindow(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        viewModelScope.launch {
            notificationsRepository.setQuietHoursWindow(startHour, startMinute, endHour, endMinute)
        }
    }

    fun setQuietHoursBehavior(behavior: QuietHoursBehavior) {
        viewModelScope.launch {
            notificationsRepository.setQuietHoursBehavior(behavior)
        }
    }

    fun saveRule(
        existingRuleId: String?,
        category: IntelligentNotificationCategory,
        title: String,
        message: String,
        aiPrompt: String,
        scheduledAtMillis: Long,
        repeatCadence: NotificationRepeatCadence,
        onSaved: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = notificationsRepository.createOrUpdateRule(
                existingRuleId = existingRuleId,
                category = category,
                title = title,
                message = message,
                aiPrompt = aiPrompt,
                scheduledAtMillis = scheduledAtMillis,
                repeatCadence = repeatCadence,
                optInIfNeeded = true
            )
            onSaved(saved != null)
        }
    }

    fun quickScheduleTodoDeadline(todo: TodoItem, delayMinutes: Int = 60, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val triggerAt = todo.dueDateMillis?.takeIf { it > System.currentTimeMillis() + 60_000L }
                ?: (System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L)
            val saved = notificationsRepository.scheduleTaskDeadlineAlert(todo, triggerAt)
            onDone(saved != null)
        }
    }

    fun quickScheduleStudyEvent(event: PlannerEvent, delayMinutes: Int = 30, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val triggerAt = System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L
            val saved = notificationsRepository.scheduleStudyEventAlert(
                event = event,
                triggerAtMillis = triggerAt,
                repeatCadence = NotificationRepeatCadence.ONCE
            )
            onDone(saved != null)
        }
    }

    fun quickScheduleResearchUpdate(doc: WorkspaceItem, delayMinutes: Int = 1440, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val triggerAt = System.currentTimeMillis() + delayMinutes.coerceAtLeast(5) * 60_000L
            val saved = notificationsRepository.scheduleResearchUpdateAlert(
                workspaceItem = doc,
                triggerAtMillis = triggerAt,
                repeatCadence = NotificationRepeatCadence.WEEKLY
            )
            onDone(saved != null)
        }
    }

    fun toggleRuleEnabled(rule: SmartNotificationRule, enabled: Boolean) {
        viewModelScope.launch {
            notificationsRepository.toggleRuleEnabled(rule, enabled)
        }
    }

    fun deleteRule(rule: SmartNotificationRule) {
        viewModelScope.launch {
            notificationsRepository.deleteRule(rule)
        }
    }

    fun sendTestNotification(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val posted = notificationsRepository.sendUserInitiatedTestNotification()
            refreshPermissionStatus()
            onResult(posted)
        }
    }

    fun markHistoryRead(historyId: String) {
        viewModelScope.launch {
            notificationsRepository.markHistoryRead(historyId)
        }
    }

    fun markAllHistoryRead() {
        viewModelScope.launch {
            notificationsRepository.markAllHistoryRead()
        }
    }

    fun deleteHistoryItem(historyId: String) {
        viewModelScope.launch {
            notificationsRepository.deleteHistoryItem(historyId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            notificationsRepository.clearHistory()
        }
    }

    companion object {
        fun factory(
            notificationsRepository: IntelligentNotificationsRepository,
            productivityRepository: ProductivityAndMemoryRepository,
            workspaceRepository: WorkspaceRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NotificationsCenterViewModel(
                    notificationsRepository = notificationsRepository,
                    productivityRepository = productivityRepository,
                    workspaceRepository = workspaceRepository
                ) as T
            }
        }
    }
}
