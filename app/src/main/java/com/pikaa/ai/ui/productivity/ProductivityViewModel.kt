package com.pikaa.ai.ui.productivity

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.ai.coalesceChunks
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.repository.IntelligentNotificationsRepository
import com.pikaa.ai.data.repository.ProductivityAndMemoryRepository
import com.pikaa.ai.domain.model.LocalReminder
import com.pikaa.ai.domain.model.NoteItem
import com.pikaa.ai.domain.model.NotificationRepeatCadence
import com.pikaa.ai.domain.model.PlannerEvent
import com.pikaa.ai.domain.model.ProductivityTab
import com.pikaa.ai.domain.model.TodoItem
import com.pikaa.ai.domain.model.TodoPriority
import com.pikaa.ai.domain.model.WritingTemplateType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "ProductivityViewModel"

data class ProductivityUiState(
    val selectedTab: ProductivityTab = ProductivityTab.NOTES,
    val notes: List<NoteItem> = emptyList(),
    val todos: List<TodoItem> = emptyList(),
    val plannerEvents: List<PlannerEvent> = emptyList(),
    val reminders: List<LocalReminder> = emptyList(),
    val selectedDateKey: String = todayDateKey(),
    // AI Email & Document Writing Templates
    val selectedTemplate: WritingTemplateType = WritingTemplateType.PROFESSIONAL_EMAIL,
    val templateTone: String = "Professional",
    val templateInput: String = "",
    val templateOutput: String = "",
    val isTemplateStreaming: Boolean = false,
    val templateError: String? = null
) {
    val activeTodoCount: Int get() = todos.count { !it.isCompleted }
    val activeReminderCount: Int get() = reminders.count { it.isActive }
    val eventsForSelectedDate: List<PlannerEvent>
        get() = plannerEvents.filter { it.dateKey == selectedDateKey }
}

private fun todayDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

@OptIn(FlowPreview::class)
class ProductivityViewModel(
    private val repository: ProductivityAndMemoryRepository,
    private val notificationsRepository: IntelligentNotificationsRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val networkMonitor: NetworkMonitor,
    initialTab: ProductivityTab = ProductivityTab.NOTES
) : ViewModel() {

    private val internalState = MutableStateFlow(
        ProductivityUiState(selectedTab = initialTab)
    )
    private var templateJob: Job? = null

    val uiState: StateFlow<ProductivityUiState> = combine(
        internalState,
        repository.observeNotes(),
        repository.observeTodos(),
        repository.observePlannerEvents(),
        repository.observeReminders()
    ) { state, notes, todos, events, reminders ->
        state.copy(
            notes = notes,
            todos = todos,
            plannerEvents = events,
            reminders = reminders
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = internalState.value
    )

    fun selectTab(tab: ProductivityTab) {
        internalState.update { it.copy(selectedTab = tab) }
    }

    // Notes
    fun saveNote(id: String?, title: String, body: String, category: String) {
        viewModelScope.launch {
            repository.saveNote(id = id, title = title, body = body, category = category)
        }
    }

    fun toggleNotePinned(note: NoteItem) {
        viewModelScope.launch {
            repository.toggleNotePinned(note)
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
        }
    }

    // To-Do List
    fun addTodo(
        title: String,
        notes: String,
        priority: TodoPriority,
        dueDateMillis: Long? = null
    ) {
        viewModelScope.launch {
            repository.addTodo(
                title = title,
                notes = notes,
                priority = priority,
                dueDateMillis = dueDateMillis
            )
        }
    }

    fun toggleTodo(todo: TodoItem) {
        viewModelScope.launch {
            repository.toggleTodoCompleted(todo.id, !todo.isCompleted)
        }
    }

    fun deleteTodo(todoId: String) {
        viewModelScope.launch {
            repository.deleteTodo(todoId)
        }
    }

    fun scheduleTaskDeadlineAlert(
        todo: TodoItem,
        delayMinutes: Int = 60,
        onScheduled: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val triggerAt = todo.dueDateMillis?.takeIf { it > System.currentTimeMillis() + 60_000L }
                ?: (System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L)
            notificationsRepository.scheduleTaskDeadlineAlert(todo, triggerAt)
            onScheduled()
        }
    }

    fun scheduleStudyEventAlert(
        event: PlannerEvent,
        delayMinutes: Int = 30,
        onScheduled: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val triggerAt = System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L
            notificationsRepository.scheduleStudyEventAlert(
                event = event,
                triggerAtMillis = triggerAt,
                repeatCadence = NotificationRepeatCadence.ONCE
            )
            onScheduled()
        }
    }

    // Daily Planner
    fun selectDateKey(dateKey: String) {
        internalState.update { it.copy(selectedDateKey = dateKey) }
    }

    fun addPlannerEvent(title: String, startTime: String, endTime: String, notes: String) {
        val dateKey = uiState.value.selectedDateKey
        viewModelScope.launch {
            repository.addPlannerEvent(
                title = title,
                dateKey = dateKey,
                startTime = startTime,
                endTime = endTime,
                notes = notes
            )
        }
    }

    fun deletePlannerEvent(eventId: String) {
        viewModelScope.launch {
            repository.deletePlannerEvent(eventId)
        }
    }

    // Local Reminders
    fun scheduleReminder(
        title: String,
        message: String,
        delayMinutes: Int,
        onScheduled: () -> Unit = {}
    ) {
        val triggerAt = System.currentTimeMillis() + (delayMinutes.coerceAtLeast(1) * 60_000L)
        viewModelScope.launch {
            repository.scheduleLocalReminder(
                title = title,
                message = message,
                triggerAtMillis = triggerAt
            )
            onScheduled()
        }
    }

    fun deleteReminder(reminder: LocalReminder) {
        viewModelScope.launch {
            repository.deleteReminder(reminder)
        }
    }

    // AI Email & Document Writing Templates
    fun selectTemplate(type: WritingTemplateType) {
        internalState.update { it.copy(selectedTemplate = type, templateError = null) }
    }

    fun selectTemplateTone(tone: String) {
        internalState.update { it.copy(templateTone = tone) }
    }

    fun onTemplateInputChanged(value: String) {
        internalState.update { it.copy(templateInput = value) }
    }

    fun useTemplateSample() {
        val sample = uiState.value.selectedTemplate.sampleInput
        internalState.update { it.copy(templateInput = sample, templateError = null) }
    }

    fun generateTemplateDraft() {
        val state = uiState.value
        val input = state.templateInput.trim()
        if (input.isEmpty() || state.isTemplateStreaming) return
        if (!networkMonitor.isCurrentlyOnline()) {
            internalState.update { it.copy(templateError = "You're offline. Reconnect to draft with AI.") }
            return
        }

        templateJob?.cancel()
        templateJob = viewModelScope.launch {
            internalState.update {
                it.copy(
                    isTemplateStreaming = true,
                    templateOutput = "",
                    templateError = null
                )
            }
            val buffer = StringBuilder()
            try {
                val prefs = preferencesRepository.preferencesFlow.first()
                withTimeout(150_000L) {
                    repository.streamTemplateDraft(
                        templateType = state.selectedTemplate,
                        userDetails = input,
                        tone = state.templateTone,
                        language = prefs.language
                    )
                        .timeout(60_000L.milliseconds)
                        .coalesceChunks(minEmitIntervalMs = 40L)
                        .collect { chunk ->
                            buffer.append(chunk)
                            internalState.update { it.copy(templateOutput = buffer.toString()) }
                        }
                }
                if (buffer.isBlank()) {
                    internalState.update { it.copy(templateError = "No draft returned. Please try again.") }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Template draft timed out", e)
                internalState.update { it.copy(templateError = "Draft generation timed out. Please retry.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Template draft failed", e)
                internalState.update { it.copy(templateError = e.localizedMessage ?: "Failed to generate draft.") }
            } finally {
                internalState.update { it.copy(isTemplateStreaming = false) }
                templateJob = null
            }
        }
    }

    fun stopTemplateStreaming() {
        templateJob?.cancel()
        templateJob = null
        internalState.update { it.copy(isTemplateStreaming = false) }
    }

    fun continueTemplateInChat(onChatCreated: (String) -> Unit) {
        val state = uiState.value
        val input = state.templateInput.trim().ifEmpty { state.selectedTemplate.sampleInput }
        viewModelScope.launch {
            val prompt = "[${state.selectedTemplate.title} · Tone: ${state.templateTone}]\n$input"
            val convId = repository.openDraftInChat(
                title = "${state.selectedTemplate.badge}: ${input.take(34)}",
                prompt = prompt
            )
            onChatCreated(convId)
        }
    }

    companion object {
        fun factory(
            repository: ProductivityAndMemoryRepository,
            notificationsRepository: IntelligentNotificationsRepository,
            preferencesRepository: UserPreferencesRepository,
            networkMonitor: NetworkMonitor,
            initialTab: ProductivityTab = ProductivityTab.NOTES
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ProductivityViewModel(
                    repository = repository,
                    notificationsRepository = notificationsRepository,
                    preferencesRepository = preferencesRepository,
                    networkMonitor = networkMonitor,
                    initialTab = initialTab
                ) as T
            }
        }
    }
}
