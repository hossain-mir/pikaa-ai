package com.pikaa.ai.data.repository

import com.pikaa.ai.data.ai.FirebaseGeminiAiService
import com.pikaa.ai.data.ai.UniversalAiRouter
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.domain.model.ChatCategory
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.CompareModelResponse
import com.pikaa.ai.domain.model.CompareModelTarget
import com.pikaa.ai.domain.model.CompareStarterPrompt
import com.pikaa.ai.domain.model.CompareTargetSource
import com.pikaa.ai.domain.model.ComparisonRound
import com.pikaa.ai.domain.model.CustomApiConfig
import com.pikaa.ai.domain.model.CustomApiProviderType
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.MessageStatus
import com.pikaa.ai.domain.model.WorkspaceItem
import com.pikaa.ai.domain.model.WorkspaceItemType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Coordinates Phase 26 Multi-Model Chat Comparison across:
 * - Built-in Pikaa Gemini models (`gemini-3.8-flash` and `gemini-3.5-flash-lite`)
 * - All user-configured [CustomApiConfig] profiles (Groq, Gemini, OpenRouter, OpenAI, DeepSeek, Custom URL)
 *
 * Reuses [UniversalAiRouter], [FirebaseGeminiAiService], [ChatRepository], and [WorkspaceRepository].
 */
class MultiModelCompareRepository(
    private val customApiConfigRepository: CustomApiConfigRepository,
    private val universalAiRouter: UniversalAiRouter,
    private val builtInGeminiService: FirebaseGeminiAiService,
    private val preferencesRepository: UserPreferencesRepository,
    private val chatRepository: ChatRepository,
    private val workspaceRepository: WorkspaceRepository
) {
    fun observeAvailableTargets(): Flow<List<CompareModelTarget>> =
        customApiConfigRepository.configsFlow.map { customConfigs ->
            buildList {
                add(
                    CompareModelTarget(
                        id = TARGET_BUILTIN_GEMINI_FLASH,
                        displayName = "Novexa Gemini Flash",
                        providerBadge = "Built-in",
                        modelId = FirebaseGeminiAiService.PRIMARY_MODEL_NAME,
                        accentHex = "#56C8FF",
                        source = CompareTargetSource.BuiltInGemini(
                            modelName = FirebaseGeminiAiService.PRIMARY_MODEL_NAME
                        ),
                        isAvailable = true
                    )
                )
                add(
                    CompareModelTarget(
                        id = TARGET_BUILTIN_GEMINI_LITE,
                        displayName = "Novexa Gemini Lite",
                        providerBadge = "Built-in · Fast",
                        modelId = FirebaseGeminiAiService.FAST_FALLBACK_MODEL_NAME,
                        accentHex = "#A78BFA",
                        source = CompareTargetSource.BuiltInGemini(
                            modelName = FirebaseGeminiAiService.FAST_FALLBACK_MODEL_NAME
                        ),
                        isAvailable = true
                    )
                )
                customConfigs.forEach { cfg ->
                    add(cfg.toCompareTarget())
                }
            }
        }

    fun streamForTarget(
        target: CompareModelTarget,
        prompt: String,
        history: List<ChatMessage>
    ): Flow<String> = flow {
        val prefs = preferencesRepository.preferencesFlow.first()
        when (val source = target.source) {
            is CompareTargetSource.BuiltInGemini -> {
                builtInGeminiService.streamResponseWithModel(
                    modelName = source.modelName,
                    prompt = prompt,
                    history = history,
                    responseStyle = prefs.responseStyle,
                    language = prefs.language,
                    persona = prefs.persona,
                    customInstructions = prefs.customInstructions
                ).collect { chunk ->
                    emit(chunk)
                }
            }

            is CompareTargetSource.CustomProfile -> {
                universalAiRouter.streamResponseForConfig(
                    config = source.config,
                    prompt = prompt,
                    history = history,
                    responseStyle = prefs.responseStyle,
                    language = prefs.language,
                    persona = prefs.persona,
                    customInstructions = prefs.customInstructions
                ).collect { chunk ->
                    emit(chunk)
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Builds clean conversation history from prior comparison rounds using whichever response
     * the user marked as preferred (or the first completed response if none was marked yet).
     */
    fun buildHistoryFromRounds(rounds: List<ComparisonRound>): List<ChatMessage> {
        val messages = mutableListOf<ChatMessage>()
        rounds.forEach { round ->
            val chosen = round.preferredResponse
                ?: round.responses.firstOrNull { it.content.isNotBlank() }
            if (chosen != null && chosen.content.isNotBlank()) {
                messages.add(
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        conversationId = "compare_context",
                        role = MessageRole.USER,
                        content = round.prompt,
                        status = MessageStatus.SENT,
                        timestamp = round.createdAt
                    )
                )
                messages.add(
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        conversationId = "compare_context",
                        role = MessageRole.ASSISTANT,
                        content = chosen.content,
                        status = MessageStatus.SENT,
                        timestamp = round.createdAt + 1L
                    )
                )
            }
        }
        return messages
    }

    /**
     * Reuses [ChatRepository] to promote a preferred comparison answer into a full Pikaa Chat
     * conversation so the user can continue seamlessly.
     */
    suspend fun promotePreferredToChat(
        rounds: List<ComparisonRound>,
        selectedRound: ComparisonRound,
        preferredResponse: CompareModelResponse
    ): String {
        val title = "Compare: ${selectedRound.prompt.replace("\n", " ").trim().take(36)}"
        val conversation = chatRepository.createConversation(
            initialTitle = title,
            category = ChatCategory.RESEARCH
        )

        val priorRounds = rounds.takeWhile { it.id != selectedRound.id }
        priorRounds.forEach { prior ->
            val priorBest = prior.preferredResponse
                ?: prior.responses.firstOrNull { it.content.isNotBlank() }
            if (priorBest != null && priorBest.content.isNotBlank()) {
                chatRepository.addUserMessage(conversation.id, prior.prompt)
                val placeholder = chatRepository.createAssistantPlaceholder(conversation.id)
                chatRepository.updateMessageState(
                    messageId = placeholder.id,
                    content = priorBest.content,
                    status = MessageStatus.SENT,
                    conversationId = conversation.id
                )
            }
        }

        chatRepository.addUserMessage(conversation.id, selectedRound.prompt)
        val winnerPlaceholder = chatRepository.createAssistantPlaceholder(conversation.id)
        chatRepository.updateMessageState(
            messageId = winnerPlaceholder.id,
            content = preferredResponse.content.trim(),
            status = MessageStatus.SENT,
            conversationId = conversation.id
        )
        return conversation.id
    }

    /**
     * Reuses [WorkspaceRepository] to save a preferred response into AI Workspace.
     */
    suspend fun savePreferredToWorkspace(
        prompt: String,
        response: CompareModelResponse
    ): WorkspaceItem {
        val shortPrompt = prompt.replace("\n", " ").trim().take(36).ifBlank { "Comparison" }
        val title = "${response.target.displayName} · $shortPrompt"
        val body = buildString {
            appendLine("# $shortPrompt")
            appendLine()
            appendLine("_Provider: ${response.target.displayName} (${response.target.modelId})_")
            appendLine()
            append(response.content.trim())
        }
        return workspaceRepository.createWorkspaceItem(
            title = title,
            content = body,
            itemType = WorkspaceItemType.DOCUMENT,
            folderId = null,
            languageOrTag = response.target.providerBadge
        )
    }

    fun getStarterPrompts(): List<CompareStarterPrompt> = listOf(
        CompareStarterPrompt(
            id = "cmp_reasoning",
            badge = "Reasoning",
            title = "REST vs GraphQL vs gRPC",
            prompt = "Compare REST, GraphQL, and gRPC in a concise Markdown table covering latency, payload size, caching, and ideal use cases."
        ),
        CompareStarterPrompt(
            id = "cmp_coding",
            badge = "Coding",
            title = "Kotlin Coroutine Debounce",
            prompt = "Write a clean, production-ready Kotlin Coroutines debounce helper for Jetpack Compose search input with brief comments."
        ),
        CompareStarterPrompt(
            id = "cmp_writing",
            badge = "Writing",
            title = "Product Launch Pitch",
            prompt = "Write a sharp 3-sentence launch pitch for an offline-first AI mobile assistant with a Liquid Glass interface."
        )
    )

    companion object {
        const val TARGET_BUILTIN_GEMINI_FLASH = "builtin_gemini_flash"
        const val TARGET_BUILTIN_GEMINI_LITE = "builtin_gemini_lite"
    }
}

private fun CustomApiConfig.toCompareTarget(): CompareModelTarget {
    val accent = when (providerType) {
        CustomApiProviderType.GROQ -> "#F59E0B"
        CustomApiProviderType.GEMINI -> "#38BDF8"
        CustomApiProviderType.OPENROUTER -> "#34D399"
        CustomApiProviderType.OPENAI -> "#10B981"
        CustomApiProviderType.DEEPSEEK -> "#818CF8"
        CustomApiProviderType.CUSTOM_OPENAI_COMPATIBLE -> "#EC4899"
    }
    val needsKey = providerType != CustomApiProviderType.CUSTOM_OPENAI_COMPATIBLE
    val missingKey = needsKey && apiKey.isBlank()
    val missingUrl = baseUrl.isBlank()
    val missingModel = modelId.isBlank()
    val warning = when {
        missingUrl -> "Missing Base URL in Settings"
        missingModel -> "Missing Model ID in Settings"
        missingKey -> "Missing API Key in Settings"
        else -> null
    }
    return CompareModelTarget(
        id = "custom_$id",
        displayName = name.ifBlank { providerType.displayName },
        providerBadge = providerType.shortChipLabel,
        modelId = modelId.ifBlank { providerType.defaultModelId },
        accentHex = accent,
        source = CompareTargetSource.CustomProfile(this),
        isAvailable = warning == null,
        availabilityWarning = warning
    )
}
