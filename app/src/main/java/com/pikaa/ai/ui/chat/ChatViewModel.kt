package com.pikaa.ai.ui.chat

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.ai.FollowUpAndResearchService
import com.pikaa.ai.data.ai.UniversalAiApiException
import com.pikaa.ai.data.ai.coalesceChunks
import com.pikaa.ai.data.assistant.AndroidAssistantExecutor
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.repository.ChatRepository
import com.pikaa.ai.data.repository.ProductivityAndMemoryRepository
import com.pikaa.ai.data.repository.WorkspaceRepository
import com.pikaa.ai.data.search.WebSearchService
import com.pikaa.ai.data.telemetry.AnalyticsAndCrashLogger
import com.pikaa.ai.data.telemetry.LocalAnalyticsAndCrashLogger
import com.pikaa.ai.data.vision.ImageGenerationClient
import com.pikaa.ai.data.vision.ImageVisionProcessor
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.AssistantActionResult
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.Conversation
import com.pikaa.ai.domain.model.CustomApiConfig
import com.pikaa.ai.domain.model.DeepResearchProgress
import com.pikaa.ai.domain.model.ImageAspectRatio
import com.pikaa.ai.domain.model.MemoryCategory
import com.pikaa.ai.domain.model.MemoryImportance
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.MessageStatus
import com.pikaa.ai.domain.model.PendingMemoryProposal
import com.pikaa.ai.domain.model.PromptLibraryItem
import com.pikaa.ai.domain.model.ResearchStep
import com.pikaa.ai.domain.model.ResearchStepStatus
import com.pikaa.ai.domain.model.RetrievedMemoryContext
import com.pikaa.ai.domain.model.SuggestedPrompt
import com.pikaa.ai.domain.model.TtsVoicePreset
import com.pikaa.ai.domain.model.UserPreferences
import com.pikaa.ai.domain.model.VisionTaskPreset
import com.pikaa.ai.domain.model.VoiceInputLanguage
import com.pikaa.ai.domain.model.WebSearchResult
import com.pikaa.ai.domain.model.WorkspaceItemType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "ChatViewModel"
private const val STREAM_INACTIVITY_TIMEOUT_MS = 75_000L
private const val STREAM_TOTAL_TIMEOUT_MS = 180_000L

data class ChatUiState(
    val conversation: Conversation? = null,
    val messages: List<ChatMessage> = emptyList(),
    val composerText: String = "",
    val attachedImageBase64: String? = null,
    val isExtractingOcr: Boolean = false,
    val isGenerating: Boolean = false,
    val isOffline: Boolean = false,
    val networkErrorBanner: String? = null,
    val retryableMessageId: String? = null,
    val providerDisplayName: String = "Gemini · Live",
    val preferences: UserPreferences = UserPreferences(),
    val starterPrompts: List<SuggestedPrompt> = emptyList(),
    val promptLibrary: List<PromptLibraryItem> = emptyList(),
    val webSearchEnabled: Boolean = false,
    val isSearchingWeb: Boolean = false,
    val deepResearchEnabled: Boolean = false,
    val isDeepResearching: Boolean = false,
    val memoryFactsCount: Int = 0,
    val messageSources: Map<String, List<WebSearchResult>> = emptyMap(),
    val followUpSuggestions: Map<String, List<String>> = emptyMap(),
    val researchProgressByMessage: Map<String, DeepResearchProgress> = emptyMap(),
    val lastAssistantAction: AssistantActionResult? = null,
    val pendingMemoryProposal: PendingMemoryProposal? = null,
    val recalledMemoryCountByMessage: Map<String, Int> = emptyMap(),
    val recalledMemoryByMessage: Map<String, RetrievedMemoryContext> = emptyMap(),
    val savedApiConfigs: List<CustomApiConfig> = emptyList(),
    val activeApiConfig: CustomApiConfig? = null
)

private data class ActiveStream(
    val messageId: String,
    val conversationId: String,
    val accumulatedText: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

private data class ErrorBannerState(
    val message: String? = null,
    val retryableMessageId: String? = null
)

private data class AttachmentState(
    val imageBase64: String? = null,
    val isExtractingOcr: Boolean = false
)

private data class Phase6ExtrasState(
    val webSearchEnabled: Boolean = false,
    val isSearchingWeb: Boolean = false,
    val deepResearchEnabled: Boolean = false,
    val isDeepResearching: Boolean = false,
    val messageSources: Map<String, List<WebSearchResult>> = emptyMap(),
    val followUpSuggestions: Map<String, List<String>> = emptyMap(),
    val researchProgressByMessage: Map<String, DeepResearchProgress> = emptyMap(),
    val lastAssistantAction: AssistantActionResult? = null,
    val pendingMemoryProposal: PendingMemoryProposal? = null,
    val recalledMemoryCountByMessage: Map<String, Int> = emptyMap(),
    val recalledMemoryByMessage: Map<String, RetrievedMemoryContext> = emptyMap()
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val customApiConfigRepository: CustomApiConfigRepository,
    private val networkMonitor: NetworkMonitor,
    private val productivityAndMemoryRepository: ProductivityAndMemoryRepository,
    private val webSearchService: WebSearchService,
    private val imageGenerationClient: ImageGenerationClient,
    private val followUpAndResearchService: FollowUpAndResearchService,
    private val analyticsAndCrashLogger: AnalyticsAndCrashLogger? = null,
    private val workspaceRepository: WorkspaceRepository? = null,
    initialConversationId: String?,
    private val autoTriggerResponse: Boolean,
    initialDeepResearch: Boolean = false,
    initialDraft: String? = null
) : ViewModel() {

    private val activeConversationId = MutableStateFlow(initialConversationId?.takeIf { it.isNotBlank() })
    private val composerText = MutableStateFlow(initialDraft?.takeIf { it.isNotBlank() }.orEmpty())
    private val attachmentState = MutableStateFlow(AttachmentState())
    private val activeStream = MutableStateFlow<ActiveStream?>(null)
    private val isRequestActive = MutableStateFlow(false)
    private val recentCompletedOverlays = MutableStateFlow<Map<String, ChatMessage>>(emptyMap())
    private val errorBanner = MutableStateFlow(ErrorBannerState())
    private val phase6Extras = MutableStateFlow(
        Phase6ExtrasState(
            deepResearchEnabled = initialDeepResearch,
            webSearchEnabled = false
        )
    )
    private val starterPrompts = chatRepository.getSuggestedPrompts()
    private val promptLibrary = chatRepository.getPromptLibrary()
    private val providerDisplayName = chatRepository.activeProviderDisplayName

    private var generationJob: Job? = null
    private var activeTargetMessageId: String? = null
    private var activeTargetConversationId: String? = null
    private var hasAutoTriggered = false
    private val cleanedStaleConversations = mutableSetOf<String>()

    private val conversationFlow = activeConversationId.flatMapLatest { id ->
        if (id == null) flowOf(null) else chatRepository.observeConversation(id)
    }

    private val messagesFlow = activeConversationId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else chatRepository.observeMessages(id)
    }

    private val isOnlineState: StateFlow<Boolean> = networkMonitor.isOnlineFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = networkMonitor.isCurrentlyOnline()
    )

    private val streamOverlayFlow = combine(
        activeStream,
        isRequestActive,
        recentCompletedOverlays
    ) { stream, requestActive, completedOverlays ->
        Triple(stream, requestActive, completedOverlays)
    }

    private val coreFeedFlow = combine(
        conversationFlow,
        messagesFlow,
        composerText,
        streamOverlayFlow,
        attachmentState
    ) { conversation, persistedMessages, input, (stream, requestActive, completedOverlays), attachment ->
        val activeConvId = activeConversationId.value
        val seenIds = HashSet<String>(persistedMessages.size + 2)
        val mergedList = ArrayList<ChatMessage>(persistedMessages.size + 2)

        for (msg in persistedMessages) {
            seenIds.add(msg.id)
            val overlay = completedOverlays[msg.id]
            val resolved = when {
                stream != null && msg.id == stream.messageId -> {
                    val liveStatus = if (stream.accumulatedText.isNotEmpty()) {
                        MessageStatus.STREAMING
                    } else {
                        MessageStatus.GENERATING
                    }
                    msg.copy(
                        content = stream.accumulatedText,
                        status = liveStatus
                    )
                }
                overlay != null && (
                    msg.status == MessageStatus.GENERATING ||
                        msg.status == MessageStatus.STREAMING ||
                        msg.content.isBlank()
                    ) -> overlay
                else -> msg
            }
            mergedList.add(resolved)
        }

        // If Room hasn't emitted the placeholder row yet, render the active stream immediately
        // so the assistant bubble never flickers or disappears.
        if (stream != null && stream.messageId !in seenIds &&
            (activeConvId == null || stream.conversationId == activeConvId)
        ) {
            seenIds.add(stream.messageId)
            mergedList.add(
                ChatMessage(
                    id = stream.messageId,
                    conversationId = stream.conversationId,
                    role = MessageRole.ASSISTANT,
                    content = stream.accumulatedText,
                    timestamp = stream.createdAtMs,
                    status = if (stream.accumulatedText.isNotEmpty()) {
                        MessageStatus.STREAMING
                    } else {
                        MessageStatus.GENERATING
                    }
                )
            )
        }

        // Preserve recently finished messages until Room's async Flow emits the committed row.
        completedOverlays.values
            .filter { overlay ->
                overlay.id !in seenIds &&
                    (activeConvId == null || overlay.conversationId == activeConvId)
            }
            .sortedBy { it.timestamp }
            .forEach { overlay ->
                mergedList.add(overlay)
            }

        CoreFeedState(
            conversation = conversation,
            messages = mergedList,
            input = input,
            isGenerating = requestActive || stream != null,
            attachedImageBase64 = attachment.imageBase64,
            isExtractingOcr = attachment.isExtractingOcr
        )
    }

    private val memoryFactsCountFlow = productivityAndMemoryRepository.observeMemoryFacts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private val phase6CombinedFlow = combine(
        phase6Extras,
        memoryFactsCountFlow,
        customApiConfigRepository.configsFlow
    ) { extras, facts, apiConfigs ->
        Triple(extras, facts.size, apiConfigs)
    }

    val uiState: StateFlow<ChatUiState> = combine(
        coreFeedFlow,
        preferencesRepository.preferencesFlow,
        isOnlineState,
        errorBanner,
        phase6CombinedFlow
    ) { core, prefs, isOnline, banner, (extras, memoryCount, apiConfigs) ->
        val latestErrorId = banner.retryableMessageId
            ?: core.messages.lastOrNull { it.status == MessageStatus.ERROR }?.id
        val hasImageContext = !core.attachedImageBase64.isNullOrBlank() ||
            core.messages.lastOrNull { it.role == MessageRole.USER }?.attachedImageBase64 != null
        val activeApiConfig = apiConfigs.firstOrNull { it.isActive }

        val activeProviderLabel = when {
            extras.deepResearchEnabled ->
                activeApiConfig?.let { "${it.name} · Deep Research" } ?: "Deep Research · Live"
            extras.webSearchEnabled ->
                activeApiConfig?.let { "${it.name} + Web" } ?: "Gemini + Web Search"
            activeApiConfig != null ->
                activeApiConfig.shortDisplayLabel
            hasImageContext && prefs.customGroqApiKey.isNotBlank() ->
                "Groq Vision · Llama 4"
            providerDisplayName != "Custom Server · Live" && prefs.customGeminiApiKey.isNotBlank() ->
                "Gemini · Custom Key"
            hasImageContext ->
                "Gemini Vision · Live"
            else ->
                providerDisplayName
        }

        ChatUiState(
            conversation = core.conversation,
            messages = core.messages,
            composerText = core.input,
            attachedImageBase64 = core.attachedImageBase64,
            isExtractingOcr = core.isExtractingOcr,
            isGenerating = core.isGenerating || extras.isDeepResearching || extras.isSearchingWeb,
            isOffline = !isOnline,
            networkErrorBanner = banner.message,
            retryableMessageId = latestErrorId,
            providerDisplayName = activeProviderLabel,
            preferences = prefs,
            starterPrompts = starterPrompts,
            promptLibrary = promptLibrary,
            webSearchEnabled = extras.webSearchEnabled,
            isSearchingWeb = extras.isSearchingWeb,
            deepResearchEnabled = extras.deepResearchEnabled,
            isDeepResearching = extras.isDeepResearching,
            memoryFactsCount = memoryCount,
            messageSources = extras.messageSources,
            followUpSuggestions = extras.followUpSuggestions,
            researchProgressByMessage = extras.researchProgressByMessage,
            lastAssistantAction = extras.lastAssistantAction,
            pendingMemoryProposal = extras.pendingMemoryProposal,
            recalledMemoryCountByMessage = extras.recalledMemoryCountByMessage,
            recalledMemoryByMessage = extras.recalledMemoryByMessage,
            savedApiConfigs = apiConfigs,
            activeApiConfig = activeApiConfig
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ChatUiState(
            isOffline = !networkMonitor.isCurrentlyOnline(),
            providerDisplayName = providerDisplayName,
            starterPrompts = starterPrompts,
            promptLibrary = promptLibrary
        )
    )

    init {
        viewModelScope.launch {
            messagesFlow.collect { messages ->
                // Prune any completed overlay once Room has asynchronously emitted the committed row.
                val currentOverlays = recentCompletedOverlays.value
                if (currentOverlays.isNotEmpty()) {
                    val committedIds = messages
                        .filter { msg ->
                            val overlay = currentOverlays[msg.id] ?: return@filter false
                            msg.status == overlay.status &&
                                (msg.content.isNotBlank() || overlay.content.isBlank())
                        }
                        .map { it.id }
                    if (committedIds.isNotEmpty()) {
                        recentCompletedOverlays.value = currentOverlays - committedIds.toSet()
                    }
                }

                // Clean up orphaned GENERATING/STREAMING rows ONLY ONCE on first load of a
                // conversation (e.g. after an app crash), never while or after generating here.
                val convIdForCleanup = activeConversationId.value
                if (convIdForCleanup != null &&
                    convIdForCleanup !in cleanedStaleConversations &&
                    messages.isNotEmpty()
                ) {
                    cleanedStaleConversations.add(convIdForCleanup)
                    if (activeStream.value == null && !isRequestActive.value && generationJob == null) {
                        val protectedIds = recentCompletedOverlays.value.keys
                        messages
                            .filter {
                                (it.status == MessageStatus.GENERATING || it.status == MessageStatus.STREAMING) &&
                                    it.id !in protectedIds
                            }
                            .forEach { stale ->
                                chatRepository.updateMessageState(
                                    messageId = stale.id,
                                    content = stale.content.ifBlank {
                                        "Generation was interrupted. Tap Regenerate to try again."
                                    },
                                    status = MessageStatus.STOPPED
                                )
                            }
                    }
                }

                if (autoTriggerResponse && !initialConversationId.isNullOrBlank() && !hasAutoTriggered && messages.isNotEmpty()) {
                    hasAutoTriggered = true
                    val last = messages.last()
                    if (last.role == MessageRole.USER) {
                        val priorHistory = messages.dropLast(1)
                        launchStreamingResponse(
                            conversationId = initialConversationId,
                            prompt = last.content,
                            attachedImageBase64 = last.attachedImageBase64,
                            contextHistory = priorHistory,
                            existingAssistantMessageId = null
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            val defaultWeb = preferencesRepository.preferencesFlow.first().webSearchDefaultEnabled
            if (defaultWeb && !phase6Extras.value.deepResearchEnabled) {
                phase6Extras.value = phase6Extras.value.copy(webSearchEnabled = true)
            }
        }
        viewModelScope.launch {
            var wasOffline = !networkMonitor.isCurrentlyOnline()
            isOnlineState.collect { isOnline ->
                if (wasOffline && isOnline) {
                    val currentBanner = errorBanner.value
                    val msg = currentBanner.message.orEmpty()
                    val isOfflineBanner = msg.contains("offline", ignoreCase = true) ||
                        msg.contains("internet", ignoreCase = true) ||
                        msg.contains("network", ignoreCase = true)
                    if (isOfflineBanner) {
                        if (currentBanner.retryableMessageId != null) {
                            errorBanner.value = currentBanner.copy(
                                message = "Connection restored. Tap Retry to resend your last message."
                            )
                        } else {
                            errorBanner.value = ErrorBannerState()
                        }
                    }
                }
                wasOffline = !isOnline
            }
        }
    }

    fun onComposerTextChanged(value: String) {
        composerText.value = value
    }

    fun onAttachImageBase64(base64: String?) {
        attachmentState.value = attachmentState.value.copy(
            imageBase64 = base64,
            isExtractingOcr = false
        )
    }

    fun onRemoveAttachedImage() {
        attachmentState.value = AttachmentState()
    }

    fun applyVisionPreset(preset: VisionTaskPreset) {
        composerText.value = preset.promptTemplate
    }

    fun extractOcrFromAttachedImage(
        onOcrCompleted: (String) -> Unit,
        onOcrFailed: (String) -> Unit
    ) {
        val imageBase64 = attachmentState.value.imageBase64 ?: return
        if (attachmentState.value.isExtractingOcr) return

        viewModelScope.launch {
            attachmentState.value = attachmentState.value.copy(isExtractingOcr = true)
            val result = ImageVisionProcessor.extractTextFromBase64(imageBase64)
            attachmentState.value = attachmentState.value.copy(isExtractingOcr = false)

            result.fold(
                onSuccess = { extractedText ->
                    if (extractedText.isNotBlank()) {
                        val current = composerText.value.trim()
                        val formatted = if (current.isEmpty()) {
                            "Extracted text (OCR):\n```\n$extractedText\n```\n\nPlease analyze or explain this text:"
                        } else {
                            "$current\n\nExtracted text (OCR):\n```\n$extractedText\n```"
                        }
                        composerText.value = formatted
                        onOcrCompleted(extractedText)
                    } else {
                        onOcrFailed("No readable text detected in this image.")
                    }
                },
                onFailure = { err ->
                    onOcrFailed(err.localizedMessage ?: "Failed to extract text from image.")
                }
            )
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

    fun setSelectedTtsVoiceName(voiceName: String) {
        viewModelScope.launch {
            preferencesRepository.setSelectedTtsVoiceName(voiceName)
        }
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch {
            preferencesRepository.setTtsSpeechRate(rate)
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

    fun setStreamingVoicePlaybackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setStreamingVoicePlaybackEnabled(enabled)
        }
    }

    fun applyPromptTemplate(item: PromptLibraryItem) {
        val current = composerText.value.trim()
        composerText.value = if (current.isEmpty()) {
            item.template
        } else {
            "${item.template}$current"
        }
    }

    fun dismissErrorBanner() {
        errorBanner.value = ErrorBannerState()
    }

    fun retryLastFailed() {
        val targetId = uiState.value.retryableMessageId ?: return
        regenerateResponse(targetId)
    }

    fun toggleWebSearch() {
        val next = !phase6Extras.value.webSearchEnabled
        phase6Extras.value = phase6Extras.value.copy(
            webSearchEnabled = next,
            deepResearchEnabled = if (next) false else phase6Extras.value.deepResearchEnabled
        )
    }

    fun toggleDeepResearch() {
        val next = !phase6Extras.value.deepResearchEnabled
        phase6Extras.value = phase6Extras.value.copy(
            deepResearchEnabled = next,
            webSearchEnabled = if (next) false else phase6Extras.value.webSearchEnabled
        )
    }

    fun toggleResearchCardExpanded(messageId: String) {
        val currentMap = phase6Extras.value.researchProgressByMessage
        val existing = currentMap[messageId] ?: return
        phase6Extras.value = phase6Extras.value.copy(
            researchProgressByMessage = currentMap + (messageId to existing.copy(isExpanded = !existing.isExpanded))
        )
    }

    fun sendFollowUpQuestion(
        question: String,
        onResponseCompleted: ((String) -> Unit)? = null
    ) {
        val clean = question.trim()
        if (clean.isEmpty() || isBusyGenerating()) return
        submitPromptInternal(
            text = clean,
            attachedImageBase64 = null,
            onResponseCompleted = onResponseCompleted
        )
    }

    private fun isBusyGenerating(): Boolean =
        isRequestActive.value || activeStream.value != null || phase6Extras.value.isDeepResearching || phase6Extras.value.isSearchingWeb

    fun dismissAssistantAction() {
        phase6Extras.value = phase6Extras.value.copy(lastAssistantAction = null)
    }

    fun approvePendingMemoryProposal(
        customContent: String? = null,
        customCategory: MemoryCategory? = null,
        customImportance: MemoryImportance? = null,
        customTags: String? = null
    ) {
        val proposal = phase6Extras.value.pendingMemoryProposal ?: return
        phase6Extras.value = phase6Extras.value.copy(pendingMemoryProposal = null)
        viewModelScope.launch {
            if (!uiState.value.preferences.memoryEnabled) {
                preferencesRepository.setMemoryEnabled(true)
            }
            productivityAndMemoryRepository.addMemoryFact(
                content = customContent?.trim()?.takeIf { it.isNotEmpty() } ?: proposal.content,
                category = customCategory ?: proposal.category,
                importance = customImportance ?: proposal.importance,
                tags = customTags?.trim() ?: proposal.tags,
                sourceConversationId = proposal.sourceConversationId ?: activeConversationId.value
            )
        }
    }

    fun cyclePendingMemoryProposalImportance() {
        val proposal = phase6Extras.value.pendingMemoryProposal ?: return
        val next = when (proposal.importance) {
            MemoryImportance.LOW -> MemoryImportance.NORMAL
            MemoryImportance.NORMAL -> MemoryImportance.HIGH
            MemoryImportance.HIGH -> MemoryImportance.CRITICAL
            MemoryImportance.CRITICAL -> MemoryImportance.LOW
        }
        phase6Extras.value = phase6Extras.value.copy(
            pendingMemoryProposal = proposal.copy(importance = next)
        )
    }

    fun dismissPendingMemoryProposal() {
        phase6Extras.value = phase6Extras.value.copy(pendingMemoryProposal = null)
    }

    fun selectApiConfig(configId: String?) {
        viewModelScope.launch {
            customApiConfigRepository.setActiveConfig(configId)
        }
    }

    fun executeAssistantActionOrSend(
        context: Context,
        onResponseCompleted: ((String) -> Unit)? = null
    ) {
        val text = composerText.value.trim()
        val attachedImage = attachmentState.value.imageBase64
        if ((text.isEmpty() && attachedImage.isNullOrBlank()) || isBusyGenerating()) return

        // 1. Check inline Personal Memory save intent ("Remember that ..." / "Remember: ...")
        val lower = text.lowercase(Locale.ROOT)
        if (attachedImage.isNullOrBlank() &&
            (lower.startsWith("remember that ") || lower.startsWith("remember: ") || lower.startsWith("save to memory: "))
        ) {
            val factContent = text
                .replaceFirst(Regex("(?i)^(remember that |remember:\\s*|save to memory:\\s*)"), "")
                .trim()
            if (factContent.isNotEmpty()) {
                composerText.value = ""
                viewModelScope.launch {
                    val prefs = preferencesRepository.preferencesFlow.first()
                    val convId = activeConversationId.value ?: run {
                        val created = chatRepository.createConversation(initialTitle = "Personal Memory")
                        activeConversationId.value = created.id
                        created.id
                    }
                    chatRepository.addUserMessage(convId, text)
                    val placeholder = chatRepository.createAssistantPlaceholder(convId)

                    val reply = when {
                        !prefs.memoryEnabled -> {
                            phase6Extras.value = phase6Extras.value.copy(
                                pendingMemoryProposal = PendingMemoryProposal(
                                    content = factContent,
                                    category = MemoryCategory.PREFERENCE,
                                    importance = MemoryImportance.HIGH,
                                    sourceConversationId = convId,
                                    reason = "Memory is currently disabled — tap Approve to enable Memory & save"
                                )
                            )
                            "Personal Memory is currently disabled in your privacy settings.\n\nI've prepared an approval card below for:\n> \"$factContent\"\n\nTap **Approve & Save** on the banner below to enable Personal Memory and store this fact, or keep Memory disabled."
                        }
                        prefs.memoryRequireApproval -> {
                            phase6Extras.value = phase6Extras.value.copy(
                                pendingMemoryProposal = PendingMemoryProposal(
                                    content = factContent,
                                    category = MemoryCategory.PREFERENCE,
                                    importance = MemoryImportance.HIGH,
                                    sourceConversationId = convId,
                                    reason = "Explicit 'Remember' command — awaiting your approval"
                                )
                            )
                            "Ready to save to your Personal Memory vault:\n> \"$factContent\"\n\nBecause **User-Approved Memory Creation** is active, tap **Approve & Save** on the Memory Proposal card below to confirm."
                        }
                        else -> {
                            productivityAndMemoryRepository.addMemoryFact(
                                content = factContent,
                                category = MemoryCategory.PREFERENCE,
                                importance = MemoryImportance.HIGH,
                                sourceConversationId = convId
                            )
                            "Saved to your Personal Memory vault:\n> \"$factContent\"\n\nYou can search, change importance, edit, or delete saved memories anytime in **Settings -> Personal Memory**."
                        }
                    }

                    chatRepository.updateMessageState(
                        messageId = placeholder.id,
                        content = reply,
                        status = MessageStatus.SENT,
                        conversationId = convId
                    )
                    onResponseCompleted?.invoke(reply)
                }
                return
            }
        }

        // 2. Check Android Personal Assistant Device Actions (Battery, Call, SMS, Navigation, Share, Notifications, Flashlight, Alarm, Calendar, Volume, Media, Settings, Open App)
        if (attachedImage.isNullOrBlank()) {
            val latestAssistantReply = uiState.value.messages
                .lastOrNull { it.role == MessageRole.ASSISTANT && it.content.isNotBlank() }
                ?.content
            val actionResult = AndroidAssistantExecutor.tryExecuteIntent(
                context = context,
                rawInput = text,
                notificationSummaryOptIn = uiState.value.preferences.notificationSummaryEnabled,
                latestAssistantContent = latestAssistantReply
            )
            if (actionResult != null) {
                composerText.value = ""
                phase6Extras.value = phase6Extras.value.copy(lastAssistantAction = actionResult)
                viewModelScope.launch {
                    val convId = activeConversationId.value ?: run {
                        val created = chatRepository.createConversation(initialTitle = actionResult.title)
                        activeConversationId.value = created.id
                        created.id
                    }
                    chatRepository.addUserMessage(convId, text)
                    val placeholder = chatRepository.createAssistantPlaceholder(convId)
                    val statusEmoji = if (actionResult.succeeded) "Done" else "Action Notice"
                    val reply = "**$statusEmoji · ${actionResult.type.label}**\n${actionResult.summary}"
                    chatRepository.updateMessageState(
                        messageId = placeholder.id,
                        content = reply,
                        status = MessageStatus.SENT,
                        conversationId = convId
                    )
                    onResponseCompleted?.invoke(actionResult.summary)
                }
                return
            }
        }

        // 3. Default AI Chat / Vision / Web Search flow
        sendMessage(onResponseCompleted = onResponseCompleted)
    }

    fun sendMessage(onResponseCompleted: ((String) -> Unit)? = null) {
        val text = composerText.value.trim()
        val attachedImage = attachmentState.value.imageBase64
        if ((text.isEmpty() && attachedImage.isNullOrBlank()) || isBusyGenerating()) return

        val finalPrompt = text.ifEmpty {
            "Analyze this image in detail and explain what it shows."
        }
        composerText.value = ""
        attachmentState.value = AttachmentState()
        submitPromptInternal(
            text = finalPrompt,
            attachedImageBase64 = attachedImage,
            onResponseCompleted = onResponseCompleted
        )
    }

    fun sendVoiceQuery(
        spokenText: String,
        onResponseCompleted: ((String) -> Unit)? = null
    ) {
        val clean = spokenText.trim()
        if (clean.isEmpty() || isBusyGenerating()) return
        val attachedImage = attachmentState.value.imageBase64
        attachmentState.value = AttachmentState()
        submitPromptInternal(
            text = clean,
            attachedImageBase64 = attachedImage,
            onResponseCompleted = onResponseCompleted
        )
    }

    fun sendStarterPrompt(prompt: String) {
        val text = prompt.trim()
        if (text.isEmpty() || isBusyGenerating()) return
        submitPromptInternal(text = text, attachedImageBase64 = null)
    }

    fun submitImageGenerationPrompt(
        prompt: String,
        editAttachedImage: Boolean = false
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || isBusyGenerating()) return

        val sourceImage = if (editAttachedImage) attachmentState.value.imageBase64 else null
        if (editAttachedImage) {
            attachmentState.value = AttachmentState()
        }
        errorBanner.value = ErrorBannerState()

        generationJob?.cancel()
        isRequestActive.value = true
        generationJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            val convId = activeConversationId.value ?: run {
                val created = chatRepository.createConversation()
                activeConversationId.value = created.id
                created.id
            }

            val userLabel = if (!sourceImage.isNullOrBlank()) {
                "🎨 Edit Image: $cleanPrompt"
            } else {
                "🎨 Generate Image: $cleanPrompt"
            }
            chatRepository.addUserMessage(
                conversationId = convId,
                content = userLabel,
                attachedImageBase64 = sourceImage
            )

            val placeholder = chatRepository.createAssistantPlaceholder(convId)
            val targetMessageId = placeholder.id
            activeTargetMessageId = targetMessageId
            activeTargetConversationId = convId

            if (!networkMonitor.isCurrentlyOnline()) {
                val offlineMsg = "You're offline. Reconnect to the internet and tap Retry."
                recordOverlay(targetMessageId, convId, offlineMsg, MessageStatus.ERROR)
                chatRepository.updateMessageState(
                    messageId = targetMessageId,
                    content = offlineMsg,
                    status = MessageStatus.ERROR,
                    conversationId = convId
                )
                errorBanner.value = ErrorBannerState(
                    message = offlineMsg,
                    retryableMessageId = targetMessageId
                )
                if (generationJob == thisJob) {
                    isRequestActive.value = false
                    generationJob = null
                    activeTargetMessageId = null
                    activeTargetConversationId = null
                }
                return@launch
            }

            activeStream.value = ActiveStream(
                messageId = targetMessageId,
                conversationId = convId,
                accumulatedText = if (sourceImage != null) {
                    "Enhancing prompt & editing your image…"
                } else {
                    "Enhancing prompt & generating AI image…"
                }
            )

            try {
                val result = imageGenerationClient.generateOrEdit(
                    prompt = cleanPrompt,
                    inputImageBase64 = sourceImage,
                    aspectRatio = ImageAspectRatio.SQUARE,
                    enhancePromptEnabled = true
                )
                result.fold(
                    onSuccess = { generated ->
                        val richCaption = buildString {
                            append("**${generated.providerLabel}** · ${generated.caption}")
                            if (!generated.enhancedPrompt.isNullOrBlank()) {
                                append("\n\n_Enhanced prompt: ${generated.enhancedPrompt}_")
                            }
                            append("\n\nTap the image to preview fullscreen, **Save to Gallery**, or **Share**.")
                        }
                        recordOverlay(
                            messageId = targetMessageId,
                            conversationId = convId,
                            content = richCaption,
                            status = MessageStatus.SENT,
                            attachedImageBase64 = generated.imageBase64
                        )
                        chatRepository.updateMessageStateWithImage(
                            messageId = targetMessageId,
                            content = richCaption,
                            status = MessageStatus.SENT,
                            attachedImageBase64 = generated.imageBase64,
                            conversationId = convId
                        )
                    },
                    onFailure = { err ->
                        Log.e(TAG, "Image generation failed", err)
                        val detail = err.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Image generation failed. Check your connection or try another prompt."
                        recordOverlay(targetMessageId, convId, detail, MessageStatus.ERROR)
                        chatRepository.updateMessageState(
                            messageId = targetMessageId,
                            content = detail,
                            status = MessageStatus.ERROR,
                            conversationId = convId
                        )
                        errorBanner.value = ErrorBannerState(
                            message = detail,
                            retryableMessageId = targetMessageId
                        )
                    }
                )
            } catch (e: CancellationException) {
                withContext(NonCancellable) {
                    val stoppedText = "Image generation stopped by user."
                    recordOverlay(targetMessageId, convId, stoppedText, MessageStatus.STOPPED)
                    chatRepository.updateMessageState(
                        messageId = targetMessageId,
                        content = stoppedText,
                        status = MessageStatus.STOPPED,
                        conversationId = convId
                    )
                }
                throw e
            } finally {
                if (activeStream.value?.messageId == targetMessageId) {
                    activeStream.value = null
                }
                if (generationJob == thisJob) {
                    isRequestActive.value = false
                    generationJob = null
                    activeTargetMessageId = null
                    activeTargetConversationId = null
                }
            }
        }
    }

    private fun submitPromptInternal(
        text: String,
        attachedImageBase64: String?,
        onResponseCompleted: ((String) -> Unit)? = null
    ) {
        // Lock request state synchronously to prevent rapid double-taps from inserting duplicate user messages.
        isRequestActive.value = true
        errorBanner.value = ErrorBannerState()
        val priorHistory = uiState.value.messages
        viewModelScope.launch {
            try {
                val convId = activeConversationId.value ?: run {
                    val created = chatRepository.createConversation()
                    activeConversationId.value = created.id
                    created.id
                }
                chatRepository.addUserMessage(
                    conversationId = convId,
                    content = text,
                    attachedImageBase64 = attachedImageBase64
                )
                launchStreamingResponse(
                    conversationId = convId,
                    prompt = text,
                    attachedImageBase64 = attachedImageBase64,
                    contextHistory = priorHistory,
                    existingAssistantMessageId = null,
                    onResponseCompleted = onResponseCompleted
                )
            } catch (e: CancellationException) {
                isRequestActive.value = false
                throw e
            } catch (e: Exception) {
                isRequestActive.value = false
                Log.e(TAG, "Failed to submit user message", e)
                errorBanner.value = ErrorBannerState(
                    message = e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not send message. Please try again."
                )
            }
        }
    }

    fun editUserMessage(userMessageId: String, updatedText: String) {
        val sanitized = updatedText.trim()
        if (sanitized.isEmpty() || isBusyGenerating()) return
        val convId = activeConversationId.value ?: return
        val currentMessages = uiState.value.messages
        val targetIndex = currentMessages.indexOfFirst {
            it.id == userMessageId && it.role == MessageRole.USER
        }
        if (targetIndex == -1) return

        val targetMessage = currentMessages[targetIndex]
        val contextBeforeEdit = currentMessages.subList(0, targetIndex)
        errorBanner.value = ErrorBannerState()

        viewModelScope.launch {
            chatRepository.editUserMessageAndPruneFollowing(
                conversationId = convId,
                messageId = targetMessage.id,
                messageTimestamp = targetMessage.timestamp,
                newContent = sanitized
            )
            launchStreamingResponse(
                conversationId = convId,
                prompt = sanitized,
                attachedImageBase64 = targetMessage.attachedImageBase64,
                contextHistory = contextBeforeEdit,
                existingAssistantMessageId = null
            )
        }
    }

    fun stopGeneration() {
        val currentStream = activeStream.value
        val targetId = currentStream?.messageId ?: activeTargetMessageId
        val targetConvId = currentStream?.conversationId ?: activeTargetConversationId ?: activeConversationId.value
        val activeJob = generationJob

        if (activeJob == null &&
            !isRequestActive.value &&
            currentStream == null &&
            !phase6Extras.value.isDeepResearching &&
            !phase6Extras.value.isSearchingWeb
        ) {
            return
        }

        // Immediately clear all loading flags so the UI unlocks and the user can send again right away.
        isRequestActive.value = false
        activeStream.value = null
        generationJob = null
        activeTargetMessageId = null
        activeTargetConversationId = null

        if (targetId != null) {
            markDeepResearchStoppedOrFailed(targetId, "Research stopped by user")
        }
        phase6Extras.value = phase6Extras.value.copy(
            isSearchingWeb = false,
            isDeepResearching = false,
            deepResearchEnabled = if (phase6Extras.value.isDeepResearching) false else phase6Extras.value.deepResearchEnabled
        )

        val partialText = currentStream?.accumulatedText?.trim().orEmpty()
        val finalStoppedText = partialText.ifEmpty { "Generation stopped by user." }
        if (targetId != null && targetConvId != null) {
            recordOverlay(
                messageId = targetId,
                conversationId = targetConvId,
                content = finalStoppedText,
                status = MessageStatus.STOPPED
            )
        }

        activeJob?.cancel()

        if (targetId != null) {
            viewModelScope.launch {
                chatRepository.updateMessageState(
                    messageId = targetId,
                    content = finalStoppedText,
                    status = MessageStatus.STOPPED,
                    conversationId = targetConvId
                )
            }
        }
    }

    fun regenerateResponse(assistantMessageId: String) {
        if (isBusyGenerating()) return
        val convId = activeConversationId.value ?: return
        val messages = uiState.value.messages
        val targetIndex = messages.indexOfFirst { it.id == assistantMessageId }
        if (targetIndex == -1) return

        val promptIndex = messages
            .subList(0, targetIndex)
            .indexOfLast { it.role == MessageRole.USER }
        if (promptIndex == -1) return

        errorBanner.value = ErrorBannerState()
        val promptMsg = messages[promptIndex]
        val contextBeforePrompt = messages.subList(0, promptIndex)

        launchStreamingResponse(
            conversationId = convId,
            prompt = promptMsg.content,
            attachedImageBase64 = promptMsg.attachedImageBase64,
            contextHistory = contextBeforePrompt,
            existingAssistantMessageId = assistantMessageId
        )
    }

    fun renameCurrentConversation(newTitle: String) {
        val sanitized = newTitle.trim()
        if (sanitized.isEmpty()) return
        viewModelScope.launch {
            val convId = activeConversationId.value
            if (convId == null) {
                val created = chatRepository.createConversation(initialTitle = sanitized)
                activeConversationId.value = created.id
            } else {
                chatRepository.renameConversation(convId, sanitized)
            }
        }
    }

    fun buildConversationTranscript(asMarkdown: Boolean): String {
        val state = uiState.value
        val title = state.conversation?.title ?: "Novexa Conversation"
        val dateLabel = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        return buildString {
            if (asMarkdown) {
                appendLine("# $title")
                appendLine("_Exported from Novexa · ${dateLabel}_")
                appendLine()
                state.messages.forEach { msg ->
                    val speaker = if (msg.role == MessageRole.USER) "You" else "Novexa"
                    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.timestamp))
                    appendLine("### $speaker ($time)")
                    if (!msg.attachedImageBase64.isNullOrBlank()) {
                        appendLine("_[Image Attached]_")
                    }
                    appendLine(msg.content)
                    appendLine()
                    appendLine("---")
                    appendLine()
                }
            } else {
                appendLine(title.uppercase())
                appendLine("Exported from Novexa · $dateLabel")
                appendLine("========================================")
                appendLine()
                state.messages.forEach { msg ->
                    val speaker = if (msg.role == MessageRole.USER) "YOU" else "NOVEXA"
                    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.timestamp))
                    appendLine("[$time] $speaker:")
                    if (!msg.attachedImageBase64.isNullOrBlank()) {
                        appendLine("[Image Attached]")
                    }
                    appendLine(msg.content)
                    appendLine()
                }
            }
        }.trim()
    }

    private fun recordOverlay(
        messageId: String,
        conversationId: String,
        content: String,
        status: MessageStatus,
        attachedImageBase64: String? = null
    ) {
        recentCompletedOverlays.value = recentCompletedOverlays.value + (
            messageId to ChatMessage(
                id = messageId,
                conversationId = conversationId,
                role = MessageRole.ASSISTANT,
                content = content,
                timestamp = System.currentTimeMillis(),
                status = status,
                attachedImageBase64 = attachedImageBase64
            )
        )
    }

    private fun launchStreamingResponse(
        conversationId: String,
        prompt: String,
        attachedImageBase64: String?,
        contextHistory: List<ChatMessage>,
        existingAssistantMessageId: String?,
        onResponseCompleted: ((String) -> Unit)? = null
    ) {
        generationJob?.cancel()
        isRequestActive.value = true
        generationJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            var targetMessageId = existingAssistantMessageId
            val shouldRunDeepResearch = phase6Extras.value.deepResearchEnabled && attachedImageBase64.isNullOrBlank()
            val shouldRunWebSearch = !shouldRunDeepResearch &&
                phase6Extras.value.webSearchEnabled &&
                attachedImageBase64.isNullOrBlank()
            val buffer = StringBuilder()

            try {
                val resolvedMessageId = if (existingAssistantMessageId != null) {
                    recentCompletedOverlays.value = recentCompletedOverlays.value - existingAssistantMessageId
                    chatRepository.updateMessageState(
                        messageId = existingAssistantMessageId,
                        content = "",
                        status = MessageStatus.GENERATING,
                        conversationId = conversationId
                    )
                    existingAssistantMessageId
                } else {
                    chatRepository.createAssistantPlaceholder(conversationId).id
                }
                targetMessageId = resolvedMessageId
                activeTargetMessageId = resolvedMessageId
                activeTargetConversationId = conversationId

                if (!networkMonitor.isCurrentlyOnline()) {
                    val offlineMsg = "You're offline. Reconnect to the internet and tap Retry."
                    if (shouldRunDeepResearch) {
                        markDeepResearchStoppedOrFailed(resolvedMessageId, "Offline — reconnect to run research")
                    }
                    recordOverlay(resolvedMessageId, conversationId, offlineMsg, MessageStatus.ERROR)
                    chatRepository.updateMessageState(
                        messageId = resolvedMessageId,
                        content = offlineMsg,
                        status = MessageStatus.ERROR,
                        conversationId = conversationId
                    )
                    errorBanner.value = ErrorBannerState(
                        message = offlineMsg,
                        retryableMessageId = resolvedMessageId
                    )
                    return@launch
                }

                activeStream.value = ActiveStream(
                    messageId = resolvedMessageId,
                    conversationId = conversationId,
                    accumulatedText = ""
                )

                val prefs = preferencesRepository.preferencesFlow.first()
                currentCoroutineContext().ensureActive()

                val retrievedMemory = productivityAndMemoryRepository.retrieveContextualMemoriesForPrompt(
                    prompt = prompt,
                    currentConversationId = conversationId,
                    recentHistory = contextHistory
                )
                if (retrievedMemory.totalRecalledCount > 0) {
                    phase6Extras.value = phase6Extras.value.copy(
                        recalledMemoryCountByMessage = phase6Extras.value.recalledMemoryCountByMessage +
                            (resolvedMessageId to retrievedMemory.totalRecalledCount),
                        recalledMemoryByMessage = phase6Extras.value.recalledMemoryByMessage +
                            (resolvedMessageId to retrievedMemory)
                    )
                }
                if (prefs.memoryEnabled && existingAssistantMessageId == null) {
                    val candidate = productivityAndMemoryRepository.detectCandidateMemoryFromUserMessage(
                        rawInput = prompt,
                        conversationId = conversationId
                    )
                    if (candidate != null) {
                        if (prefs.memoryRequireApproval) {
                            phase6Extras.value = phase6Extras.value.copy(pendingMemoryProposal = candidate)
                        } else {
                            productivityAndMemoryRepository.addMemoryFact(
                                content = candidate.content,
                                category = candidate.category,
                                importance = candidate.importance,
                                tags = candidate.tags,
                                sourceConversationId = conversationId
                            )
                        }
                    }
                }
                val combinedCustomInstructions = listOf(
                    prefs.customInstructions.trim(),
                    retrievedMemory.systemPromptAddendum.trim()
                ).filter { it.isNotEmpty() }.joinToString("\n\n")

                val effectivePrompt = when {
                    shouldRunDeepResearch -> runDeepResearchPreparation(
                        messageId = resolvedMessageId,
                        query = prompt,
                        language = prefs.language
                    )
                    shouldRunWebSearch -> {
                        phase6Extras.value = phase6Extras.value.copy(isSearchingWeb = true)
                        val searchResp = webSearchService.search(prompt, maxResults = 5).getOrNull()
                        phase6Extras.value = phase6Extras.value.copy(isSearchingWeb = false)
                        currentCoroutineContext().ensureActive()
                        val results = searchResp?.results.orEmpty()
                        if (results.isNotEmpty()) {
                            phase6Extras.value = phase6Extras.value.copy(
                                messageSources = phase6Extras.value.messageSources + (resolvedMessageId to results)
                            )
                            buildString {
                                appendLine("LIVE WEB SEARCH CONTEXT (synthesize accurately and cite ONLY the sources listed below; never fabricate URLs or sources):")
                                results.forEachIndexed { idx, item ->
                                    appendLine("${idx + 1}. ${item.title} (${item.domain}) — ${item.snippet} [URL: ${item.url}]")
                                }
                                appendLine()
                                appendLine("USER QUESTION:")
                                append(prompt)
                            }
                        } else {
                            prompt
                        }
                    }
                    else -> prompt
                }

                currentCoroutineContext().ensureActive()
                var lastRoomCheckpointMs = System.currentTimeMillis()

                withTimeout(STREAM_TOTAL_TIMEOUT_MS) {
                    chatRepository.streamAssistantResponse(
                        prompt = effectivePrompt,
                        history = contextHistory,
                        responseStyle = prefs.responseStyle,
                        language = prefs.language,
                        persona = prefs.persona,
                        customInstructions = combinedCustomInstructions,
                        attachedImageBase64 = attachedImageBase64
                    )
                        .timeout(STREAM_INACTIVITY_TIMEOUT_MS.milliseconds)
                        .coalesceChunks(minEmitIntervalMs = 40L)
                        .collect { chunk ->
                            currentCoroutineContext().ensureActive()
                            buffer.append(chunk)
                            val snapshot = buffer.toString()
                            activeStream.value = ActiveStream(
                                messageId = resolvedMessageId,
                                conversationId = conversationId,
                                accumulatedText = snapshot
                            )
                            val now = System.currentTimeMillis()
                            if (now - lastRoomCheckpointMs >= 1_500L && snapshot.isNotBlank()) {
                                lastRoomCheckpointMs = now
                                chatRepository.updateMessageState(
                                    messageId = resolvedMessageId,
                                    content = snapshot,
                                    status = MessageStatus.STREAMING,
                                    conversationId = conversationId
                                )
                            }
                        }
                }

                val finalText = buffer.toString().trim()
                if (finalText.isNotEmpty()) {
                    errorBanner.value = ErrorBannerState()
                    if (shouldRunDeepResearch) {
                        markDeepResearchCompleted(resolvedMessageId)
                        analyticsAndCrashLogger?.logEvent(
                            LocalAnalyticsAndCrashLogger.EVENT_DEEP_RESEARCH,
                            LocalAnalyticsAndCrashLogger.CATEGORY_CHAT,
                            "completed"
                        )
                    }
                    preferencesRepository.recordDailyMessageUsage()
                    analyticsAndCrashLogger?.logEvent(
                        LocalAnalyticsAndCrashLogger.EVENT_MESSAGE_SENT,
                        LocalAnalyticsAndCrashLogger.CATEGORY_CHAT,
                        if (attachedImageBase64 != null) "vision" else "text"
                    )
                    // Commit overlay BEFORE Room async write + clearing activeStream so the answer
                    // never flickers, disappears, or gets overwritten during Room Flow propagation.
                    recordOverlay(resolvedMessageId, conversationId, finalText, MessageStatus.SENT)
                    chatRepository.updateMessageState(
                        messageId = resolvedMessageId,
                        content = finalText,
                        status = MessageStatus.SENT,
                        conversationId = conversationId
                    )
                    onResponseCompleted?.invoke(finalText)
                    launchFollowUpGeneration(
                        messageId = resolvedMessageId,
                        userPrompt = prompt,
                        assistantReply = finalText,
                        language = prefs.language
                    )
                } else {
                    if (shouldRunDeepResearch) {
                        markDeepResearchStoppedOrFailed(resolvedMessageId, "No report text returned")
                    }
                    val emptyError = "No response text was returned. Tap Retry to try again."
                    recordOverlay(resolvedMessageId, conversationId, emptyError, MessageStatus.ERROR)
                    chatRepository.updateMessageState(
                        messageId = resolvedMessageId,
                        content = emptyError,
                        status = MessageStatus.ERROR,
                        conversationId = conversationId
                    )
                    errorBanner.value = ErrorBannerState(
                        message = emptyError,
                        retryableMessageId = resolvedMessageId
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(
                    TAG,
                    "AI streaming timed out (received ${buffer.length} chars before timeout)",
                    e
                )
                val msgId = targetMessageId
                if (msgId != null) {
                    if (shouldRunDeepResearch) {
                        markDeepResearchStoppedOrFailed(msgId, "Timed out before completion")
                    }
                    val partial = buffer.toString().trim()
                    val message = if (partial.isNotEmpty()) {
                        "$partial\n\n---\n*Response timed out before completion. Tap Retry to regenerate.*"
                    } else {
                        "No response received before timeout. Check your internet connection and tap Retry."
                    }
                    recordOverlay(msgId, conversationId, message, MessageStatus.ERROR)
                    chatRepository.updateMessageState(
                        messageId = msgId,
                        content = message,
                        status = MessageStatus.ERROR,
                        conversationId = conversationId
                    )
                    errorBanner.value = ErrorBannerState(
                        message = "Connection timed out. Tap Retry to try again.",
                        retryableMessageId = msgId
                    )
                }
            } catch (e: CancellationException) {
                val msgId = targetMessageId
                if (msgId != null) {
                    withContext(NonCancellable) {
                        if (shouldRunDeepResearch) {
                            markDeepResearchStoppedOrFailed(msgId, "Research stopped by user")
                        }
                        val partial = buffer.toString().trim()
                        val stoppedContent = partial.ifEmpty { "Generation stopped by user." }
                        recordOverlay(msgId, conversationId, stoppedContent, MessageStatus.STOPPED)
                        chatRepository.updateMessageState(
                            messageId = msgId,
                            content = stoppedContent,
                            status = MessageStatus.STOPPED,
                            conversationId = conversationId
                        )
                    }
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI streaming failed", e)
                analyticsAndCrashLogger?.recordNonFatal("ChatStreaming", e)
                val msgId = targetMessageId
                val isNetworkIssue = e is IOException || !networkMonitor.isCurrentlyOnline()
                val detail = when {
                    !networkMonitor.isCurrentlyOnline() ->
                        "Network Offline: Reconnect to the internet and tap Retry."
                    e is UniversalAiApiException ->
                        e.userFriendlyMessage
                    isNetworkIssue ->
                        e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Network error while streaming response. Check your connection and tap Retry."
                    else ->
                        e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Unable to reach Novexa right now. Tap Retry to try again."
                }
                if (msgId != null) {
                    if (shouldRunDeepResearch) {
                        markDeepResearchStoppedOrFailed(msgId, "Research failed — tap Retry")
                    }
                    val partial = buffer.toString().trim()
                    val persistedContent = if (partial.isNotEmpty()) {
                        "$partial\n\n---\n*$detail*"
                    } else {
                        detail
                    }
                    recordOverlay(msgId, conversationId, persistedContent, MessageStatus.ERROR)
                    chatRepository.updateMessageState(
                        messageId = msgId,
                        content = persistedContent,
                        status = MessageStatus.ERROR,
                        conversationId = conversationId
                    )
                    errorBanner.value = ErrorBannerState(
                        message = detail,
                        retryableMessageId = msgId
                    )
                }
            } finally {
                // Auto-reset Deep Research toggle after a Deep Research run so subsequent normal prompts
                // never unintentionally trigger Deep Research.
                val needsExtrasReset = phase6Extras.value.isSearchingWeb ||
                    phase6Extras.value.isDeepResearching ||
                    (shouldRunDeepResearch && phase6Extras.value.deepResearchEnabled)
                if (needsExtrasReset) {
                    phase6Extras.value = phase6Extras.value.copy(
                        isSearchingWeb = false,
                        isDeepResearching = false,
                        deepResearchEnabled = if (shouldRunDeepResearch) false else phase6Extras.value.deepResearchEnabled
                    )
                }
                if (targetMessageId != null && activeStream.value?.messageId == targetMessageId) {
                    activeStream.value = null
                }
                if (generationJob == thisJob) {
                    isRequestActive.value = false
                    generationJob = null
                    activeTargetMessageId = null
                    activeTargetConversationId = null
                }
            }
        }
    }

    private suspend fun runDeepResearchPreparation(
        messageId: String,
        query: String,
        language: AppLanguage
    ): String {
        fun updateProgress(progress: DeepResearchProgress) {
            phase6Extras.value = phase6Extras.value.copy(
                isDeepResearching = !progress.isComplete,
                researchProgressByMessage = phase6Extras.value.researchProgressByMessage + (messageId to progress)
            )
        }

        currentCoroutineContext().ensureActive()

        // Step 1: Decompose query into focused sub-questions
        val step1Start = DeepResearchProgress(
            query = query,
            steps = listOf(
                ResearchStep(1, "Plan Research", "Breaking your query into focused sub-questions…", ResearchStepStatus.IN_PROGRESS),
                ResearchStep(2, "Gather Web Sources", "Waiting for sub-questions", ResearchStepStatus.PENDING),
                ResearchStep(3, "Synthesize Report", "Waiting for gathered findings", ResearchStepStatus.PENDING)
            ),
            isComplete = false,
            isExpanded = true
        )
        updateProgress(step1Start)

        val subQuestions = followUpAndResearchService.decomposeResearchQuery(query, language)
        currentCoroutineContext().ensureActive()

        // Step 2: Search across each sub-question and deduplicate live web sources
        updateProgress(
            step1Start.copy(
                subQuestions = subQuestions,
                steps = listOf(
                    ResearchStep(1, "Plan Research", "Generated ${subQuestions.size} targeted sub-questions", ResearchStepStatus.COMPLETED),
                    ResearchStep(2, "Gather Web Sources", "Searching ${subQuestions.size} angles across live web sources…", ResearchStepStatus.IN_PROGRESS),
                    ResearchStep(3, "Synthesize Report", "Waiting for gathered findings", ResearchStepStatus.PENDING)
                )
            )
        )

        val gatheredByUrl = LinkedHashMap<String, WebSearchResult>()

        subQuestions.forEachIndexed { idx, subQ ->
            currentCoroutineContext().ensureActive()
            val found = webSearchService.search(subQ, maxResults = 3).getOrNull()?.results.orEmpty()
            currentCoroutineContext().ensureActive()
            found.forEach { item ->
                if (!gatheredByUrl.containsKey(item.url)) {
                    gatheredByUrl[item.url] = item
                }
            }
            updateProgress(
                DeepResearchProgress(
                    query = query,
                    subQuestions = subQuestions,
                    sourcesFoundCount = gatheredByUrl.size,
                    steps = listOf(
                        ResearchStep(1, "Plan Research", "Generated ${subQuestions.size} targeted sub-questions", ResearchStepStatus.COMPLETED),
                        ResearchStep(
                            2,
                            "Gather Web Sources",
                            "Searched ${idx + 1}/${subQuestions.size} sub-questions · ${gatheredByUrl.size} sources found",
                            ResearchStepStatus.IN_PROGRESS
                        ),
                        ResearchStep(3, "Synthesize Report", "Waiting for gathered findings", ResearchStepStatus.PENDING)
                    ),
                    isComplete = false,
                    isExpanded = true
                )
            )
        }

        // Also run a direct lookup on the root query if few sources were collected
        if (gatheredByUrl.size < 3) {
            currentCoroutineContext().ensureActive()
            webSearchService.search(query, maxResults = 4).getOrNull()?.results.orEmpty().forEach { item ->
                if (!gatheredByUrl.containsKey(item.url)) {
                    gatheredByUrl[item.url] = item
                }
            }
        }

        currentCoroutineContext().ensureActive()
        val allSources = gatheredByUrl.values.toList().take(8)
        if (allSources.isNotEmpty()) {
            phase6Extras.value = phase6Extras.value.copy(
                messageSources = phase6Extras.value.messageSources + (messageId to allSources)
            )
        }

        val step2Detail = if (allSources.isNotEmpty()) {
            "Collected ${allSources.size} verified web sources"
        } else {
            "No live web sources retrieved — answering from general knowledge without fabricated citations"
        }

        // Step 3: Transition to Report Synthesis
        updateProgress(
            DeepResearchProgress(
                query = query,
                subQuestions = subQuestions,
                sourcesFoundCount = allSources.size,
                steps = listOf(
                    ResearchStep(1, "Plan Research", "Generated ${subQuestions.size} targeted sub-questions", ResearchStepStatus.COMPLETED),
                    ResearchStep(2, "Gather Web Sources", step2Detail, ResearchStepStatus.COMPLETED),
                    ResearchStep(3, "Synthesize Report", "Writing structured Deep Research report…", ResearchStepStatus.IN_PROGRESS)
                ),
                isComplete = false,
                isExpanded = true
            )
        )

        return buildString {
            appendLine("DEEP RESEARCH MODE — SYNTHESIZE A STRUCTURED RESEARCH REPORT")
            appendLine("Original Query: $query")
            appendLine()
            appendLine("Sub-Questions Investigated:")
            subQuestions.forEachIndexed { idx, sq ->
                appendLine("${idx + 1}. $sq")
            }
            appendLine()
            if (allSources.isNotEmpty()) {
                appendLine("Verified Web Sources (cite ONLY from this list by source name/domain):")
                allSources.forEachIndexed { idx, src ->
                    appendLine("[${idx + 1}] ${src.title} (${src.domain}) — ${src.snippet.take(260)} [URL: ${src.url}]")
                }
                appendLine()
                appendLine("STRICT CITATION RULE: Only cite sources explicitly listed in Verified Web Sources above. NEVER invent, guess, or fabricate URLs, domains, papers, or quotes.")
            } else {
                appendLine("NO LIVE WEB SOURCES WERE RETRIEVED FOR THIS QUERY.")
                appendLine("STRICT ANTI-FABRICATION RULE: Clearly state in a brief note that live web search returned no external sources, answer conservatively from general knowledge, and NEVER fabricate URLs, domains, source names, or citations.")
            }
            appendLine()
            appendLine("Formatting instructions:")
            appendLine("- Start with a clear ## Executive Summary.")
            appendLine("- Organize findings into crisp sections with bullet points.")
            appendLine("- Include a Markdown comparison or summary table when helpful.")
            appendLine("- Finish with ## Key Takeaways.")
        }
    }

    private fun markDeepResearchCompleted(messageId: String) {
        val current = phase6Extras.value.researchProgressByMessage[messageId] ?: return
        val completedSteps = current.steps.map { step ->
            if (step.stepNumber == 3) {
                step.copy(
                    detail = if (current.sourcesFoundCount > 0) {
                        "Structured report synthesized with ${current.sourcesFoundCount} verified sources"
                    } else {
                        "Structured report synthesized without external web sources"
                    },
                    status = ResearchStepStatus.COMPLETED
                )
            } else {
                step.copy(status = ResearchStepStatus.COMPLETED)
            }
        }
        phase6Extras.value = phase6Extras.value.copy(
            isDeepResearching = false,
            researchProgressByMessage = phase6Extras.value.researchProgressByMessage + (
                messageId to current.copy(
                    steps = completedSteps,
                    isComplete = true,
                    isExpanded = false
                )
            )
        )
    }

    private fun markDeepResearchStoppedOrFailed(messageId: String, reason: String) {
        val current = phase6Extras.value.researchProgressByMessage[messageId] ?: return
        if (current.isComplete) return
        val updatedSteps = current.steps.map { step ->
            when (step.status) {
                ResearchStepStatus.IN_PROGRESS -> step.copy(
                    detail = reason,
                    status = ResearchStepStatus.FAILED
                )
                else -> step
            }
        }
        phase6Extras.value = phase6Extras.value.copy(
            isDeepResearching = false,
            researchProgressByMessage = phase6Extras.value.researchProgressByMessage + (
                messageId to current.copy(
                    steps = updatedSteps,
                    isComplete = true,
                    isExpanded = false
                )
            )
        )
    }

    private fun launchFollowUpGeneration(
        messageId: String,
        userPrompt: String,
        assistantReply: String,
        language: AppLanguage
    ) {
        viewModelScope.launch {
            val suggestions = followUpAndResearchService.generateFollowUpQuestions(
                userPrompt = userPrompt,
                assistantReply = assistantReply,
                language = language
            )
            if (suggestions.isNotEmpty()) {
                phase6Extras.value = phase6Extras.value.copy(
                    followUpSuggestions = phase6Extras.value.followUpSuggestions + (messageId to suggestions)
                )
            }
        }
    }

    fun saveMessageToWorkspace(
        messageContent: String,
        onSaved: (String) -> Unit = {}
    ) {
        val repo = workspaceRepository ?: return
        val clean = messageContent.trim()
        if (clean.isEmpty()) return

        viewModelScope.launch {
            val firstHeading = clean.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() }
                ?.removePrefix("#")
                ?.removePrefix("#")
                ?.removePrefix("#")
                ?.replace("**", "")
                ?.trim()
                ?.take(54)
                ?.takeIf { it.isNotBlank() }

            val convTitle = uiState.value.conversation?.title?.takeIf {
                it.isNotBlank() && it != "New Conversation"
            }

            val codeFenceMatch = Regex("```([a-zA-Z0-9_+-]*)").find(clean)
            val inferredType = when {
                codeFenceMatch != null && clean.count { it == '`' } >= 6 &&
                    clean.lines().size <= 120 && !clean.contains("## Executive Summary") ->
                    WorkspaceItemType.CODE
                clean.contains("## Executive Summary", ignoreCase = true) ||
                    clean.contains("Key Takeaways", ignoreCase = true) ->
                    WorkspaceItemType.SUMMARY
                else ->
                    WorkspaceItemType.DOCUMENT
            }
            val codeLang = codeFenceMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val title = firstHeading ?: convTitle ?: "Chat ${inferredType.displayName}"

            val created = repo.createWorkspaceItem(
                title = title,
                content = clean,
                itemType = inferredType,
                folderId = null,
                languageOrTag = codeLang.ifBlank { "From Chat" }
            )
            onSaved(created.title)
        }
    }

    private data class CoreFeedState(
        val conversation: Conversation?,
        val messages: List<ChatMessage>,
        val input: String,
        val isGenerating: Boolean,
        val attachedImageBase64: String?,
        val isExtractingOcr: Boolean
    )

    companion object {
        fun factory(
            chatRepository: ChatRepository,
            preferencesRepository: UserPreferencesRepository,
            customApiConfigRepository: CustomApiConfigRepository,
            networkMonitor: NetworkMonitor,
            productivityAndMemoryRepository: ProductivityAndMemoryRepository,
            webSearchService: WebSearchService,
            imageGenerationClient: ImageGenerationClient,
            followUpAndResearchService: FollowUpAndResearchService,
            analyticsAndCrashLogger: AnalyticsAndCrashLogger? = null,
            workspaceRepository: WorkspaceRepository? = null,
            conversationId: String?,
            autoTriggerResponse: Boolean,
            initialDeepResearch: Boolean = false,
            initialDraft: String? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ChatViewModel(
                    chatRepository = chatRepository,
                    preferencesRepository = preferencesRepository,
                    customApiConfigRepository = customApiConfigRepository,
                    networkMonitor = networkMonitor,
                    productivityAndMemoryRepository = productivityAndMemoryRepository,
                    webSearchService = webSearchService,
                    imageGenerationClient = imageGenerationClient,
                    followUpAndResearchService = followUpAndResearchService,
                    analyticsAndCrashLogger = analyticsAndCrashLogger,
                    workspaceRepository = workspaceRepository,
                    initialConversationId = conversationId,
                    autoTriggerResponse = autoTriggerResponse,
                    initialDeepResearch = initialDeepResearch,
                    initialDraft = initialDraft
                ) as T
            }
        }
    }
}
