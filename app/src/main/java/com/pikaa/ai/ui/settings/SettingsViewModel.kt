package com.pikaa.ai.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.ai.UniversalAiRouter
import com.pikaa.ai.data.assistant.NotificationSummaryStore
import com.pikaa.ai.data.auth.AuthRepository
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.repository.ChatRepository
import com.pikaa.ai.data.repository.IntelligentNotificationsRepository
import com.pikaa.ai.data.repository.ProductivityAndMemoryRepository
import com.pikaa.ai.data.sync.SyncRepository
import com.pikaa.ai.data.telemetry.AnalyticsAndCrashLogger
import com.pikaa.ai.data.telemetry.LocalAnalyticsAndCrashLogger
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.ApiConnectionTestResult
import com.pikaa.ai.domain.model.ApiModelsFetchResult
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.AuthSessionState
import com.pikaa.ai.domain.model.CrashReportItem
import com.pikaa.ai.domain.model.CustomApiConfig
import com.pikaa.ai.domain.model.DailyUsageSnapshot
import com.pikaa.ai.domain.model.FeedbackCategory
import com.pikaa.ai.domain.model.IntelligentNotificationPreferences
import com.pikaa.ai.domain.model.MemoryCategory
import com.pikaa.ai.domain.model.MemoryFact
import com.pikaa.ai.domain.model.MemoryImportance
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.SyncState
import com.pikaa.ai.domain.model.ThemeMode
import com.pikaa.ai.domain.model.TtsVoicePreset
import com.pikaa.ai.domain.model.UsageAnalyticsSummary
import com.pikaa.ai.domain.model.UserPreferences
import com.pikaa.ai.domain.model.VoiceInputLanguage
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val customApiConfigRepository: CustomApiConfigRepository,
    private val universalAiRouter: UniversalAiRouter,
    private val chatRepository: ChatRepository,
    private val productivityAndMemoryRepository: ProductivityAndMemoryRepository,
    private val intelligentNotificationsRepository: IntelligentNotificationsRepository,
    private val authRepository: AuthRepository,
    private val syncRepository: SyncRepository,
    private val analyticsAndCrashLogger: AnalyticsAndCrashLogger
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UserPreferences()
        )

    val intelligentNotificationPrefs: StateFlow<IntelligentNotificationPreferences> =
        intelligentNotificationsRepository.preferencesFlow
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = IntelligentNotificationPreferences()
            )

    val unreadNotificationCount: StateFlow<Int> =
        intelligentNotificationsRepository.unreadCountFlow
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = 0
            )

    val memoryFacts: StateFlow<List<MemoryFact>> = productivityAndMemoryRepository.observeMemoryFacts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val authSession: StateFlow<AuthSessionState> = authRepository.sessionState

    val syncState: StateFlow<SyncState> = syncRepository.syncState

    val dailyUsage: StateFlow<DailyUsageSnapshot> = preferencesRepository.dailyUsageFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DailyUsageSnapshot()
        )

    val usageSummary: StateFlow<UsageAnalyticsSummary> = analyticsAndCrashLogger.observeUsageSummary()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UsageAnalyticsSummary()
        )

    val crashReports: StateFlow<List<CrashReportItem>> = analyticsAndCrashLogger.observeCrashReports()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val customApiConfigs: StateFlow<List<CustomApiConfig>> = customApiConfigRepository.configsFlow

    val activeApiConfig: StateFlow<CustomApiConfig?> = customApiConfigRepository.activeConfigFlow

    val autoFallbackEnabled: StateFlow<Boolean> = customApiConfigRepository.autoFallbackEnabledFlow

    val isEncryptedVaultActive: Boolean
        get() = preferencesRepository.isEncryptedStorageActive

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setLanguage(language)
        }
    }

    fun setResponseStyle(style: ResponseStyle) {
        viewModelScope.launch {
            preferencesRepository.setResponseStyle(style)
        }
    }

    fun setPersona(persona: AiPersona) {
        viewModelScope.launch {
            preferencesRepository.setPersona(persona)
        }
    }

    fun setCustomInstructions(instructions: String) {
        viewModelScope.launch {
            preferencesRepository.setCustomInstructions(instructions)
        }
    }

    fun setMarkdownEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setMarkdownEnabled(enabled)
        }
    }

    fun setShowTimestamps(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowTimestamps(enabled)
        }
    }

    fun setSendOnEnter(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSendOnEnter(enabled)
        }
    }

    fun setVoiceInputLanguage(language: VoiceInputLanguage) {
        viewModelScope.launch {
            preferencesRepository.setVoiceInputLanguage(language)
        }
    }

    fun setTtsVoicePreset(preset: TtsVoicePreset) {
        viewModelScope.launch {
            preferencesRepository.setTtsVoicePreset(preset)
        }
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch {
            preferencesRepository.setTtsSpeechRate(rate)
        }
    }

    fun setAutoSpeakResponses(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoSpeakResponses(enabled)
        }
    }

    fun setSelectedTtsVoiceName(voiceName: String) {
        viewModelScope.launch {
            preferencesRepository.setSelectedTtsVoiceName(voiceName)
        }
    }

    fun setContinuousVoiceConversation(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setContinuousVoiceConversation(enabled)
        }
    }

    fun setVadEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVadEnabled(enabled)
        }
    }

    fun setVadBargeInEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVadBargeInEnabled(enabled)
        }
    }

    fun setVadSensitivity(sensitivity: Float) {
        viewModelScope.launch {
            preferencesRepository.setVadSensitivity(sensitivity)
        }
    }

    fun setStreamingVoicePlaybackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setStreamingVoicePlaybackEnabled(enabled)
        }
    }

    fun setTextScaleFactor(scale: Float) {
        viewModelScope.launch {
            preferencesRepository.setTextScaleFactor(scale)
        }
    }

    fun setHighContrastEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHighContrastEnabled(enabled)
        }
    }

    fun setReducedMotionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setReducedMotionEnabled(enabled)
        }
    }

    fun setCustomGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            preferencesRepository.setCustomGeminiApiKey(apiKey)
        }
    }

    fun setCustomGroqApiKey(apiKey: String) {
        viewModelScope.launch {
            preferencesRepository.setCustomGroqApiKey(apiKey)
        }
    }

    // Universal Multi-Provider Custom API Manager
    fun saveCustomApiConfig(config: CustomApiConfig, activateImmediately: Boolean = true) {
        viewModelScope.launch {
            customApiConfigRepository.saveConfig(config, activateImmediately = activateImmediately)
        }
    }

    fun setActiveCustomApiConfig(configId: String?) {
        viewModelScope.launch {
            customApiConfigRepository.setActiveConfig(configId)
        }
    }

    fun deleteCustomApiConfig(configId: String) {
        viewModelScope.launch {
            customApiConfigRepository.deleteConfig(configId)
        }
    }

    fun setAutoFallbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            customApiConfigRepository.setAutoFallbackEnabled(enabled)
        }
    }

    suspend fun fetchModelsForConfig(config: CustomApiConfig): ApiModelsFetchResult =
        universalAiRouter.fetchAvailableModels(config)

    suspend fun testApiConnection(config: CustomApiConfig): ApiConnectionTestResult =
        universalAiRouter.testConnection(config)

    // Phase 6 & Phase 24: Long-Term AI Memory & Privacy Controls
    fun setMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setMemoryEnabled(enabled)
        }
    }

    fun setMemoryRequireApproval(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setMemoryRequireApproval(enabled)
        }
    }

    fun setMemoryCrossChatContextEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setMemoryCrossChatContextEnabled(enabled)
        }
    }

    fun setMemoryEncryptAtRest(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setMemoryEncryptAtRest(enabled)
            productivityAndMemoryRepository.syncMemoryEncryptionState(enabled)
        }
    }

    fun addMemoryFact(
        content: String,
        category: MemoryCategory = MemoryCategory.PREFERENCE,
        importance: MemoryImportance = MemoryImportance.NORMAL,
        tags: String = ""
    ) {
        viewModelScope.launch {
            productivityAndMemoryRepository.addMemoryFact(
                content = content,
                category = category,
                importance = importance,
                tags = tags
            )
        }
    }

    fun updateMemoryFact(
        factId: String,
        newContent: String,
        category: MemoryCategory,
        importance: MemoryImportance,
        tags: String
    ) {
        viewModelScope.launch {
            productivityAndMemoryRepository.updateMemoryFact(
                factId = factId,
                newContent = newContent,
                category = category,
                importance = importance,
                tags = tags
            )
        }
    }

    fun updateMemoryImportance(
        factId: String,
        importance: MemoryImportance
    ) {
        viewModelScope.launch {
            productivityAndMemoryRepository.updateMemoryImportance(
                factId = factId,
                importance = importance
            )
        }
    }

    fun deleteMemoryFact(factId: String) {
        viewModelScope.launch {
            productivityAndMemoryRepository.deleteMemoryFact(factId)
        }
    }

    fun clearAllMemoryFacts() {
        viewModelScope.launch {
            productivityAndMemoryRepository.clearAllMemoryFacts()
        }
    }

    fun disableMemoryAndWipeAll() {
        viewModelScope.launch {
            productivityAndMemoryRepository.disableMemoryAndWipeAll()
        }
    }

    // Phase 6: Web Search Default, User Profile & Full Data Control
    fun setWebSearchDefaultEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setWebSearchDefaultEnabled(enabled)
        }
    }

    fun updateUserProfile(
        isGuestMode: Boolean,
        name: String,
        email: String,
        bio: String
    ) {
        viewModelScope.launch {
            preferencesRepository.updateUserProfile(
                isGuestMode = isGuestMode,
                name = name,
                email = email,
                bio = bio
            )
        }
    }

    // Phase 9: Auth, Cloud Sync, Notifications & Telemetry
    fun continueAsGuest(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            authRepository.continueAsGuest().onSuccess { onSuccess() }
        }
    }

    fun signUpWithEmail(
        displayName: String,
        email: String,
        password: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            authRepository.signUpWithEmail(displayName, email, password).onSuccess {
                onSuccess()
            }
        }
    }

    fun signInWithEmail(
        email: String,
        password: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            authRepository.signInWithEmail(email, password).onSuccess {
                onSuccess()
            }
        }
    }

    fun signInWithGoogle(
        activityContext: Context,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            authRepository.signInWithGoogle(activityContext).onSuccess {
                onSuccess()
            }
        }
    }

    fun logout(onCompleted: () -> Unit = {}) {
        viewModelScope.launch {
            authRepository.logout()
            syncRepository.clearSyncState()
            onCompleted()
        }
    }

    fun clearAuthMessages() {
        authRepository.clearTransientMessages()
    }

    fun syncNow(onCompleted: (String) -> Unit = {}) {
        viewModelScope.launch {
            val result = syncRepository.syncNow()
            val msg = result.fold(
                onSuccess = { it.message },
                onFailure = { it.message ?: "Sync could not complete." }
            )
            onCompleted(msg)
        }
    }

    fun setReminderNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setReminderNotificationsEnabled(enabled)
        }
    }

    fun setAiUpdateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAiUpdateNotificationsEnabled(enabled)
        }
    }

    fun setNotificationSummaryEnabled(enabled: Boolean) {
        if (!enabled) {
            NotificationSummaryStore.clear()
        }
        viewModelScope.launch {
            preferencesRepository.setNotificationSummaryEnabled(enabled)
        }
    }

    fun setAnalyticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAnalyticsEnabled(enabled)
        }
    }

    fun recordTestDiagnosticLog() {
        analyticsAndCrashLogger.recordNonFatal(
            tag = "DiagnosticSelfTest",
            throwable = IllegalStateException("Sample sanitized diagnostic entry (safe test event).")
        )
    }

    fun buildDiagnosticsReport(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val report = analyticsAndCrashLogger.buildDiagnosticsReportText()
            onReady(report)
        }
    }

    fun clearDiagnostics(onCleared: () -> Unit = {}) {
        viewModelScope.launch {
            analyticsAndCrashLogger.clearDiagnostics()
            onCleared()
        }
    }

    fun recordFeedbackEvent(category: FeedbackCategory, rating: Int) {
        analyticsAndCrashLogger.logEvent(
            eventName = LocalAnalyticsAndCrashLogger.EVENT_FEEDBACK_SUBMITTED,
            category = "feedback",
            metadata = "category=${category.name},rating=$rating"
        )
    }

    fun exportFullUserDataJson(onExportReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = productivityAndMemoryRepository.buildFullDataJsonExport()
            onExportReady(json)
        }
    }

    fun clearAllHistory(onCleared: () -> Unit = {}) {
        viewModelScope.launch {
            chatRepository.deleteAllConversations()
            onCleared()
        }
    }

    fun deleteAllDataAndResetAccount(onCompleted: () -> Unit = {}) {
        viewModelScope.launch {
            customApiConfigRepository.clearAllConfigs()
            authRepository.deleteAccount()
            syncRepository.clearSyncState()
            onCompleted()
        }
    }

    companion object {
        fun factory(
            preferencesRepository: UserPreferencesRepository,
            customApiConfigRepository: CustomApiConfigRepository,
            universalAiRouter: UniversalAiRouter,
            chatRepository: ChatRepository,
            productivityAndMemoryRepository: ProductivityAndMemoryRepository,
            intelligentNotificationsRepository: IntelligentNotificationsRepository,
            authRepository: AuthRepository,
            syncRepository: SyncRepository,
            analyticsAndCrashLogger: AnalyticsAndCrashLogger
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(
                        preferencesRepository = preferencesRepository,
                        customApiConfigRepository = customApiConfigRepository,
                        universalAiRouter = universalAiRouter,
                        chatRepository = chatRepository,
                        productivityAndMemoryRepository = productivityAndMemoryRepository,
                        intelligentNotificationsRepository = intelligentNotificationsRepository,
                        authRepository = authRepository,
                        syncRepository = syncRepository,
                        analyticsAndCrashLogger = analyticsAndCrashLogger
                    ) as T
                }
            }
    }
}
