package com.pikaa.ai.data.repository

import com.pikaa.ai.data.ai.AiProvider
import com.pikaa.ai.data.ai.FirebaseGeminiAiService
import com.pikaa.ai.data.local.ChatMessageEntity
import com.pikaa.ai.data.local.ConversationEntity
import com.pikaa.ai.data.local.PikaaDao
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatCategory
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.Conversation
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.MessageStatus
import com.pikaa.ai.domain.model.PromptLibraryItem
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.SuggestedPrompt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ChatRepository(
    private val dao: PikaaDao,
    private val aiProvider: AiProvider = FirebaseGeminiAiService()
) {
    val activeProviderDisplayName: String
        get() = aiProvider.displayName

    fun observeAllConversations(): Flow<List<Conversation>> =
        dao.observeAllConversations().map { list -> list.map { it.toDomain() } }

    fun observeRecentConversations(limit: Int = 5): Flow<List<Conversation>> =
        dao.observeRecentConversations(limit).map { list -> list.map { it.toDomain() } }

    fun searchConversations(query: String): Flow<List<Conversation>> {
        val trimmed = query.trim()
        val source = if (trimmed.isEmpty()) {
            dao.observeAllConversations()
        } else {
            dao.searchConversations(trimmed)
        }
        return source.map { list -> list.map { it.toDomain() } }
    }

    fun observeConversation(conversationId: String): Flow<Conversation?> =
        dao.observeConversation(conversationId).map { it?.toDomain() }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        dao.observeMessagesForConversation(conversationId).map { list -> list.map { it.toDomain() } }

    suspend fun createConversation(
        initialTitle: String = "New Conversation",
        category: ChatCategory = ChatCategory.GENERAL
    ): Conversation {
        val now = System.currentTimeMillis()
        val cleanTitle = initialTitle.trim().ifBlank { "New Conversation" }.take(64)
        val entity = ConversationEntity(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            previewText = "Empty conversation",
            createdAt = now,
            updatedAt = now,
            messageCount = 0,
            isPinned = false,
            isFavorite = false,
            category = category.name
        )
        dao.upsertConversation(entity)
        return entity.toDomain()
    }

    suspend fun renameConversation(conversationId: String, newTitle: String) {
        val sanitized = newTitle.trim().take(64)
        if (sanitized.isEmpty()) return
        dao.updateConversationTitle(
            conversationId = conversationId,
            title = sanitized,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun toggleConversationPinned(conversationId: String, isPinned: Boolean) {
        dao.updateConversationPinned(conversationId, isPinned)
    }

    suspend fun toggleConversationFavorite(conversationId: String, isFavorite: Boolean) {
        dao.updateConversationFavorite(conversationId, isFavorite)
    }

    suspend fun setConversationCategory(conversationId: String, category: ChatCategory) {
        dao.updateConversationCategory(conversationId, category.name)
    }

    suspend fun deleteConversation(conversationId: String) {
        dao.deleteConversationById(conversationId)
    }

    suspend fun deleteAllConversations() {
        dao.deleteAllConversations()
    }

    suspend fun addUserMessage(
        conversationId: String,
        content: String,
        attachedImageBase64: String? = null
    ): ChatMessage {
        val trimmed = content.trim().ifEmpty {
            if (!attachedImageBase64.isNullOrBlank()) "Analyze this image" else ""
        }
        val now = System.currentTimeMillis()
        val existing = dao.getConversationById(conversationId)
        val messageEntity = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = MessageRole.USER.name,
            content = trimmed,
            status = MessageStatus.SENT.name,
            timestamp = now,
            attachedImageBase64 = attachedImageBase64
        )
        dao.upsertMessage(messageEntity)

        val count = dao.countMessages(conversationId)
        if (existing != null) {
            val shouldDeriveTitle = existing.title == "New Conversation" && count == 1
            if (shouldDeriveTitle) {
                val derived = deriveConversationTitle(trimmed)
                dao.updateConversationTitle(conversationId, derived, now)
                val autoCategory = inferCategoryFromPrompt(trimmed)
                if (existing.category == ChatCategory.GENERAL.name && autoCategory != ChatCategory.GENERAL) {
                    dao.updateConversationCategory(conversationId, autoCategory.name)
                }
            }
            dao.updateConversationMeta(
                conversationId = conversationId,
                previewText = trimmed.take(100),
                updatedAt = now,
                messageCount = count
            )
        }
        return messageEntity.toDomain()
    }

    suspend fun editUserMessageAndPruneFollowing(
        conversationId: String,
        messageId: String,
        messageTimestamp: Long,
        newContent: String
    ) {
        val trimmed = newContent.trim()
        if (trimmed.isEmpty()) return
        dao.updateMessageState(
            messageId = messageId,
            content = trimmed,
            status = MessageStatus.SENT.name
        )
        dao.deleteMessagesAfter(
            conversationId = conversationId,
            afterTimestamp = messageTimestamp
        )
        val count = dao.countMessages(conversationId)
        dao.updateConversationMeta(
            conversationId = conversationId,
            previewText = trimmed.take(100),
            updatedAt = System.currentTimeMillis(),
            messageCount = count
        )
    }

    suspend fun createAssistantPlaceholder(conversationId: String): ChatMessage {
        val now = System.currentTimeMillis() + 1L
        val entity = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = MessageRole.ASSISTANT.name,
            content = "",
            status = MessageStatus.GENERATING.name,
            timestamp = now
        )
        dao.upsertMessage(entity)
        val count = dao.countMessages(conversationId)
        val existing = dao.getConversationById(conversationId)
        if (existing != null) {
            dao.updateConversationMeta(
                conversationId = conversationId,
                previewText = existing.previewText,
                updatedAt = now,
                messageCount = count
            )
        }
        return entity.toDomain()
    }

    suspend fun updateMessageState(
        messageId: String,
        content: String,
        status: MessageStatus,
        conversationId: String? = null
    ) {
        dao.updateMessageState(
            messageId = messageId,
            content = content,
            status = status.name
        )
        if (conversationId != null && content.isNotBlank() && status == MessageStatus.SENT) {
            updateConversationPreviewFromAssistant(conversationId, content)
        }
    }

    suspend fun updateMessageStateWithImage(
        messageId: String,
        content: String,
        status: MessageStatus,
        attachedImageBase64: String?,
        conversationId: String? = null
    ) {
        dao.updateMessageStateWithImage(
            messageId = messageId,
            content = content,
            status = status.name,
            attachedImageBase64 = attachedImageBase64
        )
        if (conversationId != null && content.isNotBlank() && status == MessageStatus.SENT) {
            updateConversationPreviewFromAssistant(conversationId, content)
        }
    }

    private suspend fun updateConversationPreviewFromAssistant(
        conversationId: String,
        content: String
    ) {
        val count = dao.countMessages(conversationId)
        val cleanPreview = content
            .replace(Regex("[*`#>_]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(100)
        dao.updateConversationMeta(
            conversationId = conversationId,
            previewText = cleanPreview,
            updatedAt = System.currentTimeMillis(),
            messageCount = count
        )
    }

    fun streamAssistantResponse(
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona = AiPersona.DEFAULT,
        customInstructions: String = "",
        attachedImageBase64: String? = null
    ): Flow<String> = aiProvider.streamResponse(
        prompt = prompt,
        history = history,
        responseStyle = responseStyle,
        language = language,
        persona = persona,
        customInstructions = customInstructions,
        attachedImageBase64 = attachedImageBase64
    )

    suspend fun generateOrEditImage(
        prompt: String,
        inputImageBase64: String? = null
    ): Result<Pair<String, String>> = aiProvider.generateOrEditImage(
        prompt = prompt,
        inputImageBase64 = inputImageBase64
    )

    fun getSuggestedPrompts(): List<SuggestedPrompt> = listOf(
        SuggestedPrompt(
            id = "prompt_kotlin_arch",
            category = "Architecture",
            title = "Design an MVVM flow",
            promptText = "Outline a clean **MVVM + Repository** architecture for an offline-first Android app using `StateFlow` and Room."
        ),
        SuggestedPrompt(
            id = "prompt_compose_ui",
            category = "Compose UI",
            title = "Liquid Glass card shader",
            promptText = "Show how to build a translucent frosted glass card in Jetpack Compose with specular gradient borders."
        ),
        SuggestedPrompt(
            id = "prompt_productivity",
            category = "Writing",
            title = "Draft a release changelog",
            promptText = "Help me write a concise release summary for a new mobile app launch."
        ),
        SuggestedPrompt(
            id = "prompt_study",
            category = "Explain",
            title = "Coroutines vs Flows",
            promptText = "Compare Kotlin `suspend` functions, `Flow`, and `StateFlow` with practical Android examples."
        )
    )

    fun getPromptLibrary(): List<PromptLibraryItem> = listOf(
        PromptLibraryItem(
            id = "lib_explain_simply",
            category = "Explain Simply",
            title = "Explain Like I'm 12",
            subtitle = "Break down a complex topic using everyday analogies",
            template = "Explain the following concept simply using an everyday analogy and 3 key takeaways:\n\n"
        ),
        PromptLibraryItem(
            id = "lib_summarize",
            category = "Summarize",
            title = "Executive TL;DR & Action Items",
            subtitle = "Condense notes or articles into structured bullet points",
            template = "Summarize the following text into a concise TL;DR, key bullet points, and actionable takeaways:\n\n"
        ),
        PromptLibraryItem(
            id = "lib_translate",
            category = "Translate",
            title = "Natural Multilingual Translator",
            subtitle = "Translate with tone preservation & cultural nuance",
            template = "Translate the following text into fluent, natural-sounding English, Bengali, and Hindi:\n\n"
        ),
        PromptLibraryItem(
            id = "lib_creative_writing",
            category = "Creative Writing",
            title = "Story & Copy Polisher",
            subtitle = "Transform rough ideas into vivid, compelling prose",
            template = "Rewrite and elevate the following draft with vivid imagery, strong rhythm, and an engaging hook:\n\n"
        ),
        PromptLibraryItem(
            id = "lib_coding_helper",
            category = "Coding Helper",
            title = "Code Review & Refactor",
            subtitle = "Find edge cases, optimize performance & clean up code",
            template = "Review the following code for bugs, edge cases, and readability, then provide a clean refactored version:\n\n"
        ),
        PromptLibraryItem(
            id = "lib_brainstorm",
            category = "Creative Writing",
            title = "10 High-Impact Ideas",
            subtitle = "Generate distinctive product or content angles",
            template = "Brainstorm 10 original, high-impact ideas and angles for: "
        )
    )

    private fun deriveConversationTitle(firstPrompt: String): String {
        val cleaned = firstPrompt
            .replace(Regex("[*`#>_]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleaned.length <= 42) cleaned else cleaned.take(42).trimEnd() + "…"
    }

    private fun inferCategoryFromPrompt(prompt: String): ChatCategory {
        val lower = prompt.lowercase()
        return when {
            listOf("kotlin", "compose", "code", "function", "bug", "sql", "api", "android", "class").any { it in lower } ->
                ChatCategory.CODING
            listOf("write", "essay", "email", "blog", "copy", "changelog", "draft", "rewrite").any { it in lower } ->
                ChatCategory.WRITING
            listOf("story", "poem", "creative", "brainstorm", "idea", "slogan", "generate image", "draw").any { it in lower } ->
                ChatCategory.CREATIVE
            listOf("compare", "explain", "research", "analyze", "summary", "summarize", "why", "screenshot", "ocr").any { it in lower } ->
                ChatCategory.RESEARCH
            listOf("meeting", "project", "roadmap", "plan", "strategy").any { it in lower } ->
                ChatCategory.WORK
            else -> ChatCategory.GENERAL
        }
    }
}

private fun ConversationEntity.toDomain(): Conversation = Conversation(
    id = id,
    title = title,
    previewText = previewText,
    createdAt = createdAt,
    updatedAt = updatedAt,
    messageCount = messageCount,
    isPinned = isPinned,
    isFavorite = isFavorite,
    category = ChatCategory.fromName(category)
)

private fun ChatMessageEntity.toDomain(): ChatMessage = ChatMessage(
    id = id,
    conversationId = conversationId,
    role = when (role) {
        "USER" -> MessageRole.USER
        else -> MessageRole.ASSISTANT
    },
    content = content,
    status = when (status) {
        "SENT", "PENDING_BACKEND" -> MessageStatus.SENT
        "GENERATING" -> MessageStatus.GENERATING
        "STREAMING" -> MessageStatus.STREAMING
        "STOPPED" -> MessageStatus.STOPPED
        "ERROR" -> MessageStatus.ERROR
        else -> MessageStatus.SENT
    },
    timestamp = timestamp,
    attachedImageBase64 = attachedImageBase64
)
