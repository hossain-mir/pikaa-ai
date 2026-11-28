package com.pikaa.ai.data.repository

import com.pikaa.ai.data.ai.AiProvider
import com.pikaa.ai.data.local.PikaaDao
import com.pikaa.ai.data.local.ToolHistoryEntity
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.domain.model.AiToolId
import com.pikaa.ai.domain.model.AiToolSpec
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.ToolHistoryEntry
import com.pikaa.ai.domain.model.WorkspaceItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Phase 25 repository for the Unified AI Tools Hub.
 * Reuses existing [AiProvider] (UniversalAiRouter), [ChatRepository], and [WorkspaceRepository]
 * instead of duplicating networking, chat, or workspace persistence logic.
 */
class AiToolsHubRepository(
    private val dao: PikaaDao,
    private val aiProvider: AiProvider,
    private val chatRepository: ChatRepository,
    private val workspaceRepository: WorkspaceRepository,
    private val preferencesRepository: UserPreferencesRepository
) {
    val activeProviderDisplayName: String
        get() = aiProvider.displayName

    fun observeHistory(limit: Int = 100): Flow<List<ToolHistoryEntry>> =
        dao.observeToolHistory(limit).map { list -> list.map { it.toDomain() } }

    fun buildStructuredToolPrompt(
        spec: AiToolSpec,
        selectedOption: String,
        rawInput: String
    ): String {
        val cleanInput = rawInput.trim()
        return buildString {
            appendLine("[NOVEXA TOOL: ${spec.title}]")
            if (selectedOption.isNotBlank()) {
                appendLine("${spec.optionGroupLabel}: $selectedOption")
            }
            appendLine()
            append(cleanInput)
        }
    }

    /**
     * Streams an inline tool result using the currently active [AiProvider] (UniversalAiRouter).
     */
    fun streamInlineTool(
        spec: AiToolSpec,
        selectedOption: String,
        rawInput: String
    ): Flow<String> = flow {
        val prefs = preferencesRepository.preferencesFlow.first()
        val structuredPrompt = buildStructuredToolPrompt(spec, selectedOption, rawInput)
        val style = when (spec.id) {
            AiToolId.CODING_ASSISTANT, AiToolId.MATH_SOLVER -> ResponseStyle.TECHNICAL
            AiToolId.SUMMARIZER -> ResponseStyle.CONCISE
            else -> prefs.responseStyle
        }
        aiProvider.streamResponse(
            prompt = structuredPrompt,
            history = emptyList(),
            responseStyle = style,
            language = prefs.language,
            persona = spec.preferredPersona,
            customInstructions = spec.systemInstruction
        ).collect { chunk ->
            emit(chunk)
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Launches a tool prompt directly into a real Chat conversation via [ChatRepository]
     * and records it in tool history so the user can reopen it anytime.
     */
    suspend fun createChatConversationForTool(
        spec: AiToolSpec,
        selectedOption: String,
        rawInput: String,
        existingOutput: String? = null
    ): String {
        val cleanInput = rawInput.trim()
        val structuredPrompt = buildStructuredToolPrompt(spec, selectedOption, cleanInput)
        val shortTitle = "${spec.title}: ${cleanInput.replace("\n", " ").take(36)}"
        val conversation = chatRepository.createConversation(
            initialTitle = shortTitle,
            category = spec.preferredChatCategory
        )
        chatRepository.addUserMessage(
            conversationId = conversation.id,
            content = structuredPrompt
        )
        if (!existingOutput.isNullOrBlank()) {
            val placeholder = chatRepository.createAssistantPlaceholder(conversation.id)
            chatRepository.updateMessageState(
                messageId = placeholder.id,
                content = existingOutput.trim(),
                status = com.pikaa.ai.domain.model.MessageStatus.SENT,
                conversationId = conversation.id
            )
        }
        recordHistory(
            toolId = spec.id,
            title = shortTitle,
            optionUsed = selectedOption,
            inputPreview = cleanInput,
            outputPreview = existingOutput?.trim().orEmpty().ifBlank {
                if (spec.useDeepResearchInChat) "Launched in Deep Research Chat" else "Launched in Novexa Chat"
            },
            conversationId = conversation.id,
            actionType = if (spec.useDeepResearchInChat) "DEEP_RESEARCH_CHAT" else "CHAT_LAUNCH"
        )
        return conversation.id
    }

    /**
     * Reuses [WorkspaceRepository] to save any inline tool output as a structured Workspace artifact.
     */
    suspend fun saveToolOutputToWorkspace(
        spec: AiToolSpec,
        selectedOption: String,
        inputText: String,
        outputText: String
    ): WorkspaceItem {
        val baseTitle = inputText
            .replace("\n", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(40)
            .ifBlank { spec.title }
        val title = "${spec.title} · $baseTitle"
        return workspaceRepository.createWorkspaceItem(
            title = title,
            content = outputText.trim(),
            itemType = spec.preferredWorkspaceType,
            folderId = null,
            languageOrTag = selectedOption.ifBlank { spec.title }
        )
    }

    suspend fun recordHistory(
        toolId: AiToolId,
        title: String,
        optionUsed: String,
        inputPreview: String,
        outputPreview: String,
        conversationId: String? = null,
        actionType: String = "INLINE_RUN"
    ) {
        val entity = ToolHistoryEntity(
            id = UUID.randomUUID().toString(),
            toolId = toolId.name,
            title = title.trim().ifBlank { toolId.displayName }.take(80),
            optionUsed = optionUsed.trim().take(48),
            inputPreview = inputPreview.trim().take(400),
            outputPreview = outputPreview.trim().take(1200),
            conversationId = conversationId,
            actionType = actionType,
            createdAt = System.currentTimeMillis()
        )
        dao.upsertToolHistory(entity)
    }

    suspend fun deleteHistoryEntry(entryId: String) {
        dao.deleteToolHistoryById(entryId)
    }

    suspend fun clearAllHistory() {
        dao.deleteAllToolHistory()
    }
}

private fun ToolHistoryEntity.toDomain(): ToolHistoryEntry = ToolHistoryEntry(
    id = id,
    toolId = AiToolId.fromStored(toolId),
    title = title,
    optionUsed = optionUsed,
    inputPreview = inputPreview,
    outputPreview = outputPreview,
    conversationId = conversationId,
    actionType = actionType,
    createdAt = createdAt
)
