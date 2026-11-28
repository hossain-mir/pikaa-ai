package com.pikaa.ai.data.repository

import android.content.Context
import com.pikaa.ai.data.ai.AiProvider
import com.pikaa.ai.data.local.LocalReminderEntity
import com.pikaa.ai.data.local.MemoryFactEntity
import com.pikaa.ai.data.local.NoteEntity
import com.pikaa.ai.data.local.PikaaDao
import com.pikaa.ai.data.local.PlannerEventEntity
import com.pikaa.ai.data.local.TodoItemEntity
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.productivity.ReminderScheduler
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatCategory
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.LocalReminder
import com.pikaa.ai.domain.model.MemoryCategory
import com.pikaa.ai.domain.model.MemoryFact
import com.pikaa.ai.domain.model.MemoryImportance
import com.pikaa.ai.domain.model.NoteItem
import com.pikaa.ai.domain.model.PendingMemoryProposal
import com.pikaa.ai.domain.model.PlannerEvent
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.RetrievedMemoryContext
import com.pikaa.ai.domain.model.TodoItem
import com.pikaa.ai.domain.model.TodoPriority
import com.pikaa.ai.domain.model.WritingTemplateType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class ProductivityAndMemoryRepository(
    private val appContext: Context,
    private val dao: PikaaDao,
    private val aiProvider: AiProvider,
    private val chatRepository: ChatRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val secretStore: EncryptedSecretStore = EncryptedSecretStore(appContext)
) {
    // --- Phase 6 & Phase 24: Searchable Long-Term AI Memory, Context Retrieval & Encryption ---

    fun observeMemoryFacts(): Flow<List<MemoryFact>> =
        dao.observeAllMemoryFacts().map { list ->
            list.map { it.toDomain(secretStore) }
                .sortedWith(
                    compareByDescending<MemoryFact> { it.importance.weight }
                        .thenByDescending { it.updatedAt }
                )
        }

    suspend fun getMemoryFactsOnce(): List<MemoryFact> =
        dao.getAllMemoryFactsOnce()
            .map { it.toDomain(secretStore) }
            .sortedWith(
                compareByDescending<MemoryFact> { it.importance.weight }
                    .thenByDescending { it.updatedAt }
            )

    suspend fun addMemoryFact(
        content: String,
        category: MemoryCategory = MemoryCategory.PREFERENCE,
        importance: MemoryImportance = MemoryImportance.NORMAL,
        tags: String = "",
        sourceConversationId: String? = null
    ): MemoryFact? = withContext(Dispatchers.IO) {
        val clean = content.trim().take(360)
        if (clean.isEmpty()) return@withContext null

        val existingFacts = getMemoryFactsOnce()
        val duplicate = existingFacts.firstOrNull {
            it.content.equals(clean, ignoreCase = true)
        }
        val now = System.currentTimeMillis()
        val resolvedTags = tags.trim().ifEmpty { inferTagsForMemory(clean, category) }.take(120)
        val shouldEncrypt = preferencesRepository.preferencesFlow.first().memoryEncryptAtRest
        val encryptedPayload = if (shouldEncrypt) secretStore.encryptInlineValue(clean) else null
        val storedContent = encryptedPayload ?: clean
        val isEncrypted = encryptedPayload != null && encryptedPayload.startsWith(EncryptedSecretStore.INLINE_CIPHER_PREFIX)

        if (duplicate != null) {
            val upgradedImportance = if (importance.weight > duplicate.importance.weight) {
                importance
            } else {
                duplicate.importance
            }
            val updatedEntity = MemoryFactEntity(
                id = duplicate.id,
                content = storedContent,
                category = category.name,
                importance = upgradedImportance.name,
                tags = resolvedTags.ifEmpty { duplicate.tags },
                sourceConversationId = sourceConversationId ?: duplicate.sourceConversationId,
                isEncrypted = isEncrypted,
                createdAt = duplicate.createdAt,
                updatedAt = now,
                lastAccessedAt = now
            )
            dao.upsertMemoryFact(updatedEntity)
            return@withContext updatedEntity.toDomain(secretStore)
        }

        val entity = MemoryFactEntity(
            id = UUID.randomUUID().toString(),
            content = storedContent,
            category = category.name,
            importance = importance.name,
            tags = resolvedTags,
            sourceConversationId = sourceConversationId,
            isEncrypted = isEncrypted,
            createdAt = now,
            updatedAt = now,
            lastAccessedAt = now
        )
        dao.upsertMemoryFact(entity)
        entity.toDomain(secretStore)
    }

    suspend fun updateMemoryFact(
        factId: String,
        newContent: String,
        category: MemoryCategory,
        importance: MemoryImportance,
        tags: String
    ): MemoryFact? = withContext(Dispatchers.IO) {
        val clean = newContent.trim().take(360)
        if (clean.isEmpty()) return@withContext null
        val existing = dao.getMemoryFactById(factId)?.toDomain(secretStore) ?: return@withContext null
        val now = System.currentTimeMillis()
        val resolvedTags = tags.trim().ifEmpty { inferTagsForMemory(clean, category) }.take(120)
        val shouldEncrypt = preferencesRepository.preferencesFlow.first().memoryEncryptAtRest
        val encryptedPayload = if (shouldEncrypt) secretStore.encryptInlineValue(clean) else null
        val storedContent = encryptedPayload ?: clean
        val isEncrypted = encryptedPayload != null && encryptedPayload.startsWith(EncryptedSecretStore.INLINE_CIPHER_PREFIX)

        val updatedEntity = MemoryFactEntity(
            id = existing.id,
            content = storedContent,
            category = category.name,
            importance = importance.name,
            tags = resolvedTags,
            sourceConversationId = existing.sourceConversationId,
            isEncrypted = isEncrypted,
            createdAt = existing.createdAt,
            updatedAt = now,
            lastAccessedAt = now
        )
        dao.upsertMemoryFact(updatedEntity)
        updatedEntity.toDomain(secretStore)
    }

    suspend fun updateMemoryImportance(
        factId: String,
        importance: MemoryImportance
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getMemoryFactById(factId) ?: return@withContext
        dao.upsertMemoryFact(
            existing.copy(
                importance = importance.name,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun syncMemoryEncryptionState(encryptAtRest: Boolean) = withContext(Dispatchers.IO) {
        val allEntities = dao.getAllMemoryFactsOnce()
        allEntities.forEach { entity ->
            val plainContent = secretStore.decryptInlineValue(entity.content).ifBlank { entity.content }
            val newStoredContent: String
            val newEncryptedFlag: Boolean
            if (encryptAtRest) {
                val enc = secretStore.encryptInlineValue(plainContent)
                newStoredContent = enc ?: plainContent
                newEncryptedFlag = enc != null && enc.startsWith(EncryptedSecretStore.INLINE_CIPHER_PREFIX)
            } else {
                newStoredContent = plainContent
                newEncryptedFlag = false
            }
            if (newStoredContent != entity.content || newEncryptedFlag != entity.isEncrypted) {
                dao.upsertMemoryFact(
                    entity.copy(
                        content = newStoredContent,
                        isEncrypted = newEncryptedFlag
                    )
                )
            }
        }
    }

    suspend fun deleteMemoryFact(factId: String) {
        dao.deleteMemoryFactById(factId)
    }

    suspend fun clearAllMemoryFacts() {
        dao.deleteAllMemoryFacts()
    }

    suspend fun disableMemoryAndWipeAll() = withContext(Dispatchers.IO) {
        preferencesRepository.setMemoryEnabled(false)
        dao.deleteAllMemoryFacts()
    }

    /**
     * Retrieves and scores long-term memories + relevant past conversation context for a user prompt.
     * Respects the master `memoryEnabled` switch and `memoryCrossChatContextEnabled` privacy toggle.
     */
    suspend fun retrieveContextualMemoriesForPrompt(
        prompt: String,
        currentConversationId: String? = null,
        recentHistory: List<ChatMessage> = emptyList()
    ): RetrievedMemoryContext = withContext(Dispatchers.IO) {
        val prefs = preferencesRepository.preferencesFlow.first()
        if (!prefs.memoryEnabled) {
            return@withContext RetrievedMemoryContext()
        }

        val allFacts = getMemoryFactsOnce()
        val queryTokens = extractSearchTokens(
            buildString {
                append(prompt)
                append(" ")
                recentHistory.takeLast(3).forEach { msg ->
                    append(msg.content.take(200))
                    append(" ")
                }
            }
        )

        val scoredFacts = allFacts.map { fact ->
            val factTokens = extractSearchTokens("${fact.content} ${fact.tags} ${fact.category.label}")
            val tokenOverlap = queryTokens.count { token ->
                factTokens.any { it.contains(token) || token.contains(it) }
            }
            val importanceBoost = when (fact.importance) {
                MemoryImportance.CRITICAL -> 100
                MemoryImportance.HIGH -> 10
                MemoryImportance.NORMAL -> 5
                MemoryImportance.LOW -> 2
            }
            val score = importanceBoost + (tokenOverlap * 6)
            fact to score
        }
            .sortedWith(
                compareByDescending<Pair<MemoryFact, Int>> { it.second }
                    .thenByDescending { it.first.updatedAt }
            )
            .take(18)
            .map { it.first }

        val now = System.currentTimeMillis()
        scoredFacts.take(8).forEach { fact ->
            runCatching { dao.updateMemoryFactLastAccessed(fact.id, now) }
        }

        // Cross-conversation context retrieval
        val relatedSnippets = mutableListOf<String>()
        if (prefs.memoryCrossChatContextEnabled && queryTokens.isNotEmpty()) {
            val pastConversations = dao.getAllConversationsOnce()
                .filter { it.id != currentConversationId && it.messageCount > 0 }
                .take(40)
            val convTitleById = pastConversations.associate { it.id to it.title }

            val recentMessages = dao.getAllMessagesOnce()
                .asReversed()
                .filter {
                    it.conversationId != currentConversationId &&
                        it.status == "SENT" &&
                        it.content.isNotBlank()
                }
                .take(300)

            val scoredMessages = recentMessages
                .map { msg ->
                    val title = convTitleById[msg.conversationId].orEmpty()
                    val hay = "$title ${msg.content}".lowercase(Locale.ROOT)
                    val hits = queryTokens.count { token -> hay.contains(token) }
                    Triple(msg, title.ifBlank { "Past Chat" }, hits)
                }
                .filter { it.third > 0 }
                .sortedWith(
                    compareByDescending<Triple<com.pikaa.ai.data.local.ChatMessageEntity, String, Int>> { it.third }
                        .thenByDescending { it.first.timestamp }
                )

            val seenConvIds = mutableSetOf<String>()
            for ((msg, title, _) in scoredMessages) {
                if (!seenConvIds.add(msg.conversationId)) continue
                val snippet = msg.content.replace("\n", " ").trim().take(180)
                if (snippet.isNotBlank()) {
                    relatedSnippets.add("[Past Conversation \"$title\"]: $snippet")
                }
                if (relatedSnippets.size >= 3) break
            }

            if (relatedSnippets.size < 3) {
                pastConversations
                    .filter { it.id !in seenConvIds }
                    .map { conv ->
                        val hay = "${conv.title} ${conv.previewText}".lowercase(Locale.ROOT)
                        val hits = queryTokens.count { token -> hay.contains(token) }
                        conv to hits
                    }
                    .filter { it.second > 0 }
                    .sortedByDescending { it.second }
                    .take(3 - relatedSnippets.size)
                    .forEach { (conv, _) ->
                        val preview = conv.previewText.replace("\n", " ").trim().take(160)
                        if (preview.isNotBlank()) {
                            relatedSnippets.add("[Past Conversation \"${conv.title}\"]: $preview")
                        }
                    }
            }
        }

        if (scoredFacts.isEmpty() && relatedSnippets.isEmpty()) {
            return@withContext RetrievedMemoryContext()
        }

        val addendum = buildString {
            if (scoredFacts.isNotEmpty()) {
                appendLine("USER LONG-TERM AI MEMORY (user-approved facts ranked by importance & relevance; personalize naturally without repeating verbatim):")
                scoredFacts.forEach { fact ->
                    val tagSuffix = if (fact.tags.isNotBlank()) " (tags: ${fact.tags})" else ""
                    appendLine("- [${fact.importance.label.uppercase()} · ${fact.category.label}] ${fact.content}$tagSuffix")
                }
            }
            if (relatedSnippets.isNotEmpty()) {
                if (isNotEmpty()) appendLine()
                appendLine("RELEVANT PAST CONVERSATION CONTEXT (retrieved from local history):")
                relatedSnippets.forEach { snippet ->
                    appendLine("- $snippet")
                }
            }
        }.trim()

        RetrievedMemoryContext(
            matchedFacts = scoredFacts,
            matchedConversationSnippets = relatedSnippets,
            systemPromptAddendum = addendum
        )
    }

    suspend fun buildMemorySystemPromptAddendum(
        prompt: String = "",
        currentConversationId: String? = null
    ): String {
        return retrieveContextualMemoriesForPrompt(
            prompt = prompt,
            currentConversationId = currentConversationId
        ).systemPromptAddendum
    }

    /**
     * Inspects a user chat message for candidate long-term personal facts, preferences, or goals
     * so Pikaa AI can ask the user for approval before saving to the Long-Term Memory Vault.
     */
    suspend fun detectCandidateMemoryFromUserMessage(
        rawInput: String,
        conversationId: String? = null
    ): PendingMemoryProposal? = withContext(Dispatchers.IO) {
        val prefs = preferencesRepository.preferencesFlow.first()
        if (!prefs.memoryEnabled) return@withContext null

        val clean = rawInput.trim()
        if (clean.length < 10 || clean.length > 360 || clean.endsWith("?")) return@withContext null

        // Explicit "remember that ..." is handled separately or routed through approval
        val explicitRegex = Regex("(?i)^(remember that\\s+|remember:\\s*|save to memory:\\s*|please remember\\s+)(.+)")
        val explicitMatch = explicitRegex.find(clean)
        if (explicitMatch != null) {
            val extracted = explicitMatch.groupValues[2].trim().removeSuffix(".")
            if (extracted.length >= 4 && !isFactAlreadyStored(extracted)) {
                val category = inferCategoryForMemory(extracted)
                return@withContext PendingMemoryProposal(
                    id = UUID.randomUUID().toString(),
                    content = extracted,
                    category = category,
                    importance = MemoryImportance.HIGH,
                    tags = inferTagsForMemory(extracted, category),
                    sourceConversationId = conversationId,
                    reason = "Explicit memory request"
                )
            }
        }

        // Implicit personal profile / preference / project / study statement patterns
        val candidatePatterns = listOf(
            Triple(
                Regex("(?i)\\b(my name is|i am a|i'm a|i work as|i live in|my role is)\\s+([^.?!\\n]{4,140})"),
                MemoryCategory.PROFILE,
                MemoryImportance.HIGH
            ),
            Triple(
                Regex("(?i)\\b(i prefer|i always like|please always use|my favorite language is|i usually code in)\\s+([^.?!\\n]{4,140})"),
                MemoryCategory.PREFERENCE,
                MemoryImportance.HIGH
            ),
            Triple(
                Regex("(?i)\\b(i am building|i'm building|i am working on|i'm working on|my project is|my startup is|my goal is)\\s+([^.?!\\n]{4,140})"),
                MemoryCategory.WORK,
                MemoryImportance.NORMAL
            ),
            Triple(
                Regex("(?i)\\b(i am studying|i'm studying|i am learning|i'm learning|i am preparing for|my exam is)\\s+([^.?!\\n]{4,140})"),
                MemoryCategory.STUDY,
                MemoryImportance.NORMAL
            )
        )

        for ((regex, category, importance) in candidatePatterns) {
            val match = regex.find(clean) ?: continue
            val fullClause = match.value.trim().removeSuffix(".")
            val normalized = fullClause.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            }
            if (normalized.length >= 10 && !isFactAlreadyStored(normalized)) {
                return@withContext PendingMemoryProposal(
                    id = UUID.randomUUID().toString(),
                    content = normalized,
                    category = category,
                    importance = importance,
                    tags = inferTagsForMemory(normalized, category),
                    sourceConversationId = conversationId,
                    reason = "Personal ${category.label.lowercase(Locale.ROOT)} detected in chat"
                )
            }
        }
        null
    }

    private suspend fun isFactAlreadyStored(candidate: String): Boolean {
        val normalizedCandidate = candidate.trim().lowercase(Locale.ROOT)
        return getMemoryFactsOnce().any { existing ->
            val normExisting = existing.content.trim().lowercase(Locale.ROOT)
            normExisting == normalizedCandidate ||
                normExisting.contains(normalizedCandidate) ||
                normalizedCandidate.contains(normExisting)
        }
    }

    private fun inferCategoryForMemory(text: String): MemoryCategory {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("prefer") || lower.contains("always") || lower.contains("concise") ||
                lower.contains("dark mode") || lower.contains("format") || lower.contains("tone") ->
                MemoryCategory.PREFERENCE
            lower.contains("study") || lower.contains("exam") || lower.contains("course") ||
                lower.contains("university") || lower.contains("school") || lower.contains("learn") ->
                MemoryCategory.STUDY
            lower.contains("project") || lower.contains("work") || lower.contains("building") ||
                lower.contains("app") || lower.contains("deadline") || lower.contains("career") ->
                MemoryCategory.WORK
            lower.contains("name") || lower.contains("live in") || lower.contains("i am ") ||
                lower.contains("i'm ") || lower.contains("speak") ->
                MemoryCategory.PROFILE
            else -> MemoryCategory.OTHER
        }
    }

    private fun inferTagsForMemory(text: String, category: MemoryCategory): String {
        val tokens = extractSearchTokens(text).take(4)
        val base = mutableListOf(category.label.lowercase(Locale.ROOT))
        base.addAll(tokens)
        return base.distinct().take(4).joinToString(", ")
    }

    private fun extractSearchTokens(text: String): List<String> {
        val stopWords = setOf(
            "the", "and", "for", "that", "this", "with", "from", "have", "what", "when",
            "where", "which", "about", "into", "your", "please", "can", "you", "help",
            "are", "was", "were", "will", "would", "could", "should", "like", "just"
        )
        return text.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9_+#]+"))
            .map { it.trim() }
            .filter { it.length >= 3 && it !in stopWords }
            .distinct()
    }

    // --- Notes ---

    fun observeNotes(): Flow<List<NoteItem>> =
        dao.observeAllNotes().map { list -> list.map { it.toDomain() } }

    suspend fun saveNote(
        id: String? = null,
        title: String,
        body: String,
        category: String = "Personal",
        isPinned: Boolean = false
    ) {
        val cleanTitle = title.trim().ifBlank { "Untitled Note" }.take(80)
        val cleanBody = body.trim()
        val entity = NoteEntity(
            id = id ?: UUID.randomUUID().toString(),
            title = cleanTitle,
            body = cleanBody,
            category = category.trim().ifBlank { "Personal" },
            isPinned = isPinned,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertNote(entity)
    }

    suspend fun toggleNotePinned(note: NoteItem) {
        dao.upsertNote(
            NoteEntity(
                id = note.id,
                title = note.title,
                body = note.body,
                category = note.category,
                isPinned = !note.isPinned,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteNote(noteId: String) {
        dao.deleteNoteById(noteId)
    }

    // --- To-Do List ---

    fun observeTodos(): Flow<List<TodoItem>> =
        dao.observeAllTodos().map { list -> list.map { it.toDomain() } }

    suspend fun addTodo(
        title: String,
        notes: String = "",
        priority: TodoPriority = TodoPriority.MEDIUM,
        dueDateMillis: Long? = null
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        dao.upsertTodo(
            TodoItemEntity(
                id = UUID.randomUUID().toString(),
                title = clean.take(120),
                notes = notes.trim().take(400),
                isCompleted = false,
                priority = priority.name,
                dueDateMillis = dueDateMillis,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleTodoCompleted(todoId: String, isCompleted: Boolean) {
        dao.updateTodoCompleted(todoId, isCompleted)
    }

    suspend fun deleteTodo(todoId: String) {
        dao.deleteTodoById(todoId)
    }

    // --- Daily Planner ---

    fun observePlannerEvents(): Flow<List<PlannerEvent>> =
        dao.observeAllPlannerEvents().map { list -> list.map { it.toDomain() } }

    suspend fun addPlannerEvent(
        title: String,
        dateKey: String,
        startTime: String,
        endTime: String,
        notes: String = ""
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        dao.upsertPlannerEvent(
            PlannerEventEntity(
                id = UUID.randomUUID().toString(),
                title = cleanTitle.take(100),
                dateKey = dateKey,
                startTime = startTime.trim().ifBlank { "09:00" },
                endTime = endTime.trim().ifBlank { "10:00" },
                notes = notes.trim().take(300),
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deletePlannerEvent(eventId: String) {
        dao.deletePlannerEventById(eventId)
    }

    // --- Local Reminders (WorkManager + Notifications) ---

    fun observeReminders(): Flow<List<LocalReminder>> =
        dao.observeAllReminders().map { list -> list.map { it.toDomain() } }

    suspend fun scheduleLocalReminder(
        title: String,
        message: String,
        triggerAtMillis: Long
    ): LocalReminder? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        // User explicitly scheduled a reminder — enable reminder opt-in so it can be delivered.
        preferencesRepository.setIntelligentNotificationsMasterOptIn(true)
        preferencesRepository.setNotificationCategoryOptIn(
            com.pikaa.ai.domain.model.IntelligentNotificationCategory.REMINDER,
            true
        )
        val reminderId = UUID.randomUUID().toString()
        val cleanMsg = message.trim().ifBlank { "Reminder scheduled from Novexa Productivity Suite." }
        val workId = ReminderScheduler.scheduleReminder(
            context = appContext,
            reminderId = reminderId,
            title = cleanTitle,
            message = cleanMsg,
            triggerAtMillis = triggerAtMillis
        )
        val entity = LocalReminderEntity(
            id = reminderId,
            title = cleanTitle.take(90),
            message = cleanMsg.take(240),
            triggerAtMillis = triggerAtMillis,
            isActive = true,
            workRequestId = workId,
            createdAt = System.currentTimeMillis()
        )
        dao.upsertReminder(entity)
        return entity.toDomain()
    }

    suspend fun deleteReminder(reminder: LocalReminder) {
        ReminderScheduler.cancelReminder(appContext, reminder.workRequestId)
        dao.deleteReminderById(reminder.id)
    }

    // --- AI Email Drafting & Document Writing Templates ---

    fun streamTemplateDraft(
        templateType: WritingTemplateType,
        userDetails: String,
        tone: String,
        language: AppLanguage
    ): Flow<String> {
        val prompt = """
            Template: ${templateType.title}
            Desired Tone: $tone

            User Brief / Details:
            $userDetails
        """.trimIndent()

        return aiProvider.streamResponse(
            prompt = prompt,
            history = emptyList(),
            responseStyle = ResponseStyle.BALANCED,
            language = language,
            persona = AiPersona.EXECUTIVE_ANALYST,
            customInstructions = "${templateType.systemInstruction} Format cleanly in Markdown ready to copy or send."
        )
    }

    suspend fun openDraftInChat(title: String, prompt: String): String {
        val conv = chatRepository.createConversation(
            initialTitle = title.take(54),
            category = ChatCategory.WRITING
        )
        chatRepository.addUserMessage(conv.id, prompt)
        return conv.id
    }

    // --- Full Data Export (JSON) & Full Account / Data Reset ---

    suspend fun buildFullDataJsonExport(): String = withContext(Dispatchers.IO) {
        val prefs = preferencesRepository.preferencesFlow.first()
        val conversations = dao.getAllConversationsOnce()
        val messages = dao.getAllMessagesOnce()
        val savedFiles = dao.getAllSavedFilesOnce()
        val memories = dao.getAllMemoryFactsOnce()
        val notes = dao.getAllNotesOnce()
        val todos = dao.getAllTodosOnce()
        val events = dao.getAllPlannerEventsOnce()
        val reminders = dao.getAllRemindersOnce()

        val exportedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date())

        val root = JSONObject().apply {
            put("app", "Novexa")
            put("exportVersion", 1)
            put("exportedAt", exportedAt)
            put("profile", JSONObject().apply {
                put("isGuestMode", prefs.isGuestMode)
                put("displayName", prefs.profileName)
                put("email", prefs.profileEmail)
                put("bio", prefs.profileBio)
            })
            put("preferences", JSONObject().apply {
                put("themeMode", prefs.themeMode.name)
                put("language", prefs.language.code)
                put("persona", prefs.persona.name)
                put("responseStyle", prefs.responseStyle.name)
                put("customInstructions", prefs.customInstructions)
                put("memoryEnabled", prefs.memoryEnabled)
                put("webSearchDefaultEnabled", prefs.webSearchDefaultEnabled)
                put("voiceInputLanguage", prefs.voiceInputLanguage.localeTag)
                put("ttsVoicePreset", prefs.ttsVoicePreset.name)
                put("ttsSpeechRate", prefs.ttsSpeechRate.toDouble())
                put("autoSpeakResponses", prefs.autoSpeakResponses)
                put("selectedTtsVoiceName", prefs.selectedTtsVoiceName)
                put("continuousVoiceConversation", prefs.continuousVoiceConversation)
                put("vadEnabled", prefs.vadEnabled)
                put("vadBargeInEnabled", prefs.vadBargeInEnabled)
                put("streamingVoicePlaybackEnabled", prefs.streamingVoicePlaybackEnabled)
            })
            put("personalMemory", JSONArray().apply {
                memories.forEach { rawEntity ->
                    val m = rawEntity.toDomain(secretStore)
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("category", m.category.name)
                        put("importance", m.importance.name)
                        put("tags", m.tags)
                        put("content", m.content)
                        put("isEncryptedAtRest", m.isEncrypted)
                        put("createdAt", m.createdAt)
                        put("updatedAt", m.updatedAt)
                    })
                }
            })
            put("conversations", JSONArray().apply {
                val groupedMessages = messages.groupBy { it.conversationId }
                conversations.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("title", c.title)
                        put("category", c.category)
                        put("isPinned", c.isPinned)
                        put("isFavorite", c.isFavorite)
                        put("createdAt", c.createdAt)
                        put("updatedAt", c.updatedAt)
                        put("messages", JSONArray().apply {
                            groupedMessages[c.id].orEmpty().forEach { msg ->
                                put(JSONObject().apply {
                                    put("id", msg.id)
                                    put("role", msg.role)
                                    put("content", msg.content)
                                    put("status", msg.status)
                                    put("timestamp", msg.timestamp)
                                    put("hasAttachedImage", !msg.attachedImageBase64.isNullOrBlank())
                                })
                            }
                        })
                    })
                }
            })
            put("savedFiles", JSONArray().apply {
                savedFiles.forEach { f ->
                    put(JSONObject().apply {
                        put("id", f.id)
                        put("fileName", f.fileName)
                        put("mimeType", f.mimeType)
                        put("fileSizeBytes", f.fileSizeBytes)
                        put("pageCount", f.pageCount)
                        put("summary", f.summary ?: JSONObject.NULL)
                        put("createdAt", f.createdAt)
                    })
                }
            })
            put("notes", JSONArray().apply {
                notes.forEach { n ->
                    put(JSONObject().apply {
                        put("id", n.id)
                        put("title", n.title)
                        put("body", n.body)
                        put("category", n.category)
                        put("isPinned", n.isPinned)
                        put("updatedAt", n.updatedAt)
                    })
                }
            })
            put("todos", JSONArray().apply {
                todos.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("notes", t.notes)
                        put("isCompleted", t.isCompleted)
                        put("priority", t.priority)
                        put("dueDateMillis", t.dueDateMillis ?: JSONObject.NULL)
                        put("createdAt", t.createdAt)
                    })
                }
            })
            put("plannerEvents", JSONArray().apply {
                events.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("title", e.title)
                        put("dateKey", e.dateKey)
                        put("startTime", e.startTime)
                        put("endTime", e.endTime)
                        put("notes", e.notes)
                    })
                }
            })
            put("reminders", JSONArray().apply {
                reminders.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("title", r.title)
                        put("message", r.message)
                        put("triggerAtMillis", r.triggerAtMillis)
                        put("isActive", r.isActive)
                    })
                }
            })
        }
        root.toString(2)
    }

    suspend fun deleteAllUserDataAndResetAccount() = withContext(Dispatchers.IO) {
        ReminderScheduler.cancelAllReminders(appContext)
        com.pikaa.ai.data.notifications.IntelligentNotificationScheduler.cancelAllSmartNotifications(appContext)
        dao.deleteAllConversations()
        dao.deleteAllSavedFiles()
        dao.deleteAllMemoryFacts()
        dao.deleteAllNotes()
        dao.deleteAllTodos()
        dao.deleteAllPlannerEvents()
        dao.deleteAllReminders()
        dao.deleteAllSmartNotificationRules()
        dao.clearNotificationHistory()
        dao.clearRecentSearches()
        dao.deleteAllWorkspaceItems()
        dao.deleteAllWorkspaceFolders()
        dao.deleteAllToolHistory()
        preferencesRepository.resetAllPreferences()
    }
}

private fun MemoryFactEntity.toDomain(secretStore: EncryptedSecretStore): MemoryFact {
    val decrypted = secretStore.decryptInlineValue(content).ifBlank { content }
    val encryptedAtRest = isEncrypted || content.startsWith(EncryptedSecretStore.INLINE_CIPHER_PREFIX)
    return MemoryFact(
        id = id,
        content = decrypted,
        category = MemoryCategory.fromName(category),
        importance = MemoryImportance.fromName(importance),
        tags = tags,
        sourceConversationId = sourceConversationId,
        isEncrypted = encryptedAtRest,
        createdAt = createdAt,
        updatedAt = if (updatedAt > 0L) updatedAt else createdAt,
        lastAccessedAt = if (lastAccessedAt > 0L) lastAccessedAt else createdAt
    )
}

private fun NoteEntity.toDomain() = NoteItem(
    id = id,
    title = title,
    body = body,
    category = category,
    isPinned = isPinned,
    updatedAt = updatedAt
)

private fun TodoItemEntity.toDomain() = TodoItem(
    id = id,
    title = title,
    notes = notes,
    isCompleted = isCompleted,
    priority = TodoPriority.fromName(priority),
    dueDateMillis = dueDateMillis,
    createdAt = createdAt
)

private fun PlannerEventEntity.toDomain() = PlannerEvent(
    id = id,
    title = title,
    dateKey = dateKey,
    startTime = startTime,
    endTime = endTime,
    notes = notes,
    createdAt = createdAt
)

private fun LocalReminderEntity.toDomain() = LocalReminder(
    id = id,
    title = title,
    message = message,
    triggerAtMillis = triggerAtMillis,
    isActive = isActive,
    workRequestId = workRequestId,
    createdAt = createdAt
)
