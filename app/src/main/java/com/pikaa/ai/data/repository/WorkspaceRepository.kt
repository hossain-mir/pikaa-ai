package com.pikaa.ai.data.repository

import com.pikaa.ai.data.ai.AiProvider
import com.pikaa.ai.data.local.PikaaDao
import com.pikaa.ai.data.local.WorkspaceFolderEntity
import com.pikaa.ai.data.local.WorkspaceItemEntity
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.WorkspaceAiAction
import com.pikaa.ai.domain.model.WorkspaceFolder
import com.pikaa.ai.domain.model.WorkspaceItem
import com.pikaa.ai.domain.model.WorkspaceItemType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Repository powering the Phase 23 AI Workspace:
 * - Organizes project folders and editable workspace items (Documents, Notes, Code, Drafts, Summaries)
 * - Supports debounced local autosave in Room
 * - Integrates with the active [AiProvider] (`UniversalAiRouter`) so any configured provider
 *   (Built-in Gemini, Groq, OpenRouter, OpenAI, DeepSeek, or Custom URL) can create or revise
 *   workspace content with real-time streaming
 * - Seeds starter folders and sample workspace items on first launch
 */
class WorkspaceRepository(
    private val dao: PikaaDao,
    private val aiProvider: AiProvider,
    private val preferencesRepository: UserPreferencesRepository
) {
    val activeProviderDisplayName: String
        get() = aiProvider.displayName

    fun observeFolders(): Flow<List<WorkspaceFolder>> =
        dao.observeWorkspaceFolders().map { entities -> entities.map { it.toDomain() } }

    fun observeAllItems(): Flow<List<WorkspaceItem>> =
        dao.observeAllWorkspaceItems().map { entities -> entities.map { it.toDomain() } }

    fun observeItemById(itemId: String): Flow<WorkspaceItem?> =
        dao.observeWorkspaceItemById(itemId).map { it?.toDomain() }

    suspend fun getItemById(itemId: String): WorkspaceItem? =
        dao.getWorkspaceItemById(itemId)?.toDomain()

    suspend fun ensureStarterWorkspaceSeeded() = withContext(Dispatchers.IO) {
        val existingFolders = dao.getWorkspaceFoldersOnce()
        val existingItems = dao.getAllWorkspaceItemsOnce()
        if (existingFolders.isNotEmpty() || existingItems.isNotEmpty()) return@withContext

        val now = System.currentTimeMillis()
        val productFolder = WorkspaceFolderEntity(
            id = "folder_product_launch",
            name = "Product & Strategy",
            description = "PRDs, launch plans, and executive summaries",
            accentHex = "#56C8FF",
            createdAt = now - 300_000L,
            updatedAt = now - 60_000L
        )
        val engineeringFolder = WorkspaceFolderEntity(
            id = "folder_engineering",
            name = "Engineering & Code",
            description = "Architecture notes, Kotlin/Python modules, and SQL queries",
            accentHex = "#7C83FF",
            createdAt = now - 240_000L,
            updatedAt = now - 30_000L
        )
        val writingFolder = WorkspaceFolderEntity(
            id = "folder_writing_drafts",
            name = "Research & Drafts",
            description = "Articles, emails, study notes, and AI summaries",
            accentHex = "#A78BFA",
            createdAt = now - 180_000L,
            updatedAt = now - 10_000L
        )

        dao.upsertWorkspaceFolder(productFolder)
        dao.upsertWorkspaceFolder(engineeringFolder)
        dao.upsertWorkspaceFolder(writingFolder)

        val sampleDocContent = """
            # Pikaa AI Workspace — Product Brief
            
            ## Overview
            Welcome to **Pikaa AI Workspace**, a unified canvas for editable documents, structured notes, production code, drafts, and executive summaries.
            
            ## Key Capabilities
            - **Project Folders**: Organize artifacts across dedicated folders with instant filtering.
            - **Real-Time Autosave**: Every keystroke is automatically persisted locally on your device.
            - **AI Co-Writer & Code Architect**: Highlight ideas or use the **Ask AI to Create / Revise** bar to generate, polish, expand, summarize, or refactor content using your active AI provider.
            - **One-Tap Export**: Export any item as Markdown (`.md`), Plain Text (`.txt`), or code file, or share via Android Share Sheet.
        """.trimIndent()

        val sampleCodeContent = """
            package com.pikaa.workspace.sample

            import kotlinx.coroutines.flow.Flow
            import kotlinx.coroutines.flow.flow

            /**
             * Sample reactive stream processor ready for AI refactoring or expansion.
             */
            class TokenStreamAggregator {
                fun aggregateChunks(chunks: List<String>): Flow<String> = flow {
                    val builder = StringBuilder()
                    for (chunk in chunks) {
                        builder.append(chunk)
                        emit(builder.toString())
                    }
                }
            }
        """.trimIndent()

        val sampleSummaryContent = """
            # Weekly AI Research Summary
            
            ## Executive Highlights
            1. **Multi-Provider Routing**: Combining ultra-fast LPU inference (Groq) with long-context multimodal reasoning (Gemini) provides both low latency and high reliability.
            2. **On-Device Privacy**: Hardware-backed Android Keystore (AES-256-GCM) keeps custom API credentials encrypted at rest while Room persists documents offline.
            
            ## Next Action Items
            - Review architecture milestones in the Engineering folder.
            - Use **AI Revise -> Expand & Detail** to turn bullet points into a full report.
        """.trimIndent()

        dao.upsertWorkspaceItem(
            WorkspaceItem(
                id = "ws_item_welcome_doc",
                folderId = productFolder.id,
                title = "Pikaa AI Workspace Guide",
                content = sampleDocContent,
                itemType = WorkspaceItemType.DOCUMENT,
                languageOrTag = "Markdown",
                isPinned = true,
                isFavorite = true,
                createdAt = now - 120_000L,
                updatedAt = now - 40_000L
            ).toEntity()
        )
        dao.upsertWorkspaceItem(
            WorkspaceItem(
                id = "ws_item_sample_code",
                folderId = engineeringFolder.id,
                title = "TokenStreamAggregator.kt",
                content = sampleCodeContent,
                itemType = WorkspaceItemType.CODE,
                languageOrTag = "Kotlin",
                isPinned = false,
                isFavorite = true,
                createdAt = now - 90_000L,
                updatedAt = now - 25_000L
            ).toEntity()
        )
        dao.upsertWorkspaceItem(
            WorkspaceItem(
                id = "ws_item_sample_summary",
                folderId = writingFolder.id,
                title = "Weekly AI Research Summary",
                content = sampleSummaryContent,
                itemType = WorkspaceItemType.SUMMARY,
                languageOrTag = "Research",
                isPinned = false,
                isFavorite = false,
                createdAt = now - 60_000L,
                updatedAt = now - 5_000L
            ).toEntity()
        )
    }

    suspend fun createFolder(
        name: String,
        description: String = "",
        accentHex: String = "#56C8FF"
    ): WorkspaceFolder {
        val cleanName = name.trim().ifEmpty { "New Project Folder" }.take(60)
        val now = System.currentTimeMillis()
        val folder = WorkspaceFolder(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            description = description.trim().take(160),
            accentHex = accentHex,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertWorkspaceFolder(folder.toEntity())
        return folder
    }

    suspend fun renameFolder(
        folder: WorkspaceFolder,
        newName: String,
        newDescription: String
    ) {
        val updated = folder.copy(
            name = newName.trim().ifEmpty { folder.name }.take(60),
            description = newDescription.trim().take(160),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertWorkspaceFolder(updated.toEntity())
    }

    suspend fun deleteFolder(folderId: String) {
        dao.clearFolderFromWorkspaceItems(folderId)
        dao.deleteWorkspaceFolderById(folderId)
    }

    suspend fun createWorkspaceItem(
        title: String,
        content: String = "",
        itemType: WorkspaceItemType = WorkspaceItemType.DOCUMENT,
        folderId: String? = null,
        languageOrTag: String = ""
    ): WorkspaceItem {
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifEmpty { itemType.defaultTitlePrefix }.take(120)
        val defaultTag = languageOrTag.trim().ifEmpty {
            when (itemType) {
                WorkspaceItemType.CODE -> "Kotlin"
                WorkspaceItemType.DOCUMENT -> "Document"
                WorkspaceItemType.NOTE -> "Note"
                WorkspaceItemType.DRAFT -> "Draft"
                WorkspaceItemType.SUMMARY -> "Summary"
            }
        }
        val item = WorkspaceItem(
            id = UUID.randomUUID().toString(),
            folderId = folderId,
            title = cleanTitle,
            content = content,
            itemType = itemType,
            languageOrTag = defaultTag,
            isPinned = false,
            isFavorite = false,
            wordCount = WorkspaceItem.calculateWordCount(content),
            charCount = content.length,
            revisionCount = 1,
            lastAiPrompt = "",
            createdAt = now,
            updatedAt = now
        )
        dao.upsertWorkspaceItem(item.toEntity())
        return item
    }

    suspend fun saveWorkspaceItem(
        item: WorkspaceItem,
        incrementRevision: Boolean = false
    ): WorkspaceItem {
        val now = System.currentTimeMillis()
        val cleanTitle = item.title.trim().ifEmpty { item.itemType.defaultTitlePrefix }.take(120)
        val updated = item.copy(
            title = cleanTitle,
            wordCount = WorkspaceItem.calculateWordCount(item.content),
            charCount = item.content.length,
            revisionCount = if (incrementRevision) item.revisionCount + 1 else item.revisionCount,
            updatedAt = now
        )
        dao.upsertWorkspaceItem(updated.toEntity())
        return updated
    }

    suspend fun togglePinned(item: WorkspaceItem) {
        dao.upsertWorkspaceItem(
            item.copy(
                isPinned = !item.isPinned,
                updatedAt = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun toggleFavorite(item: WorkspaceItem) {
        dao.upsertWorkspaceItem(
            item.copy(
                isFavorite = !item.isFavorite,
                updatedAt = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun moveItemToFolder(item: WorkspaceItem, folderId: String?) {
        dao.upsertWorkspaceItem(
            item.copy(
                folderId = folderId,
                updatedAt = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun deleteWorkspaceItem(itemId: String) {
        dao.deleteWorkspaceItemById(itemId)
    }

    /**
     * Streams AI-generated or AI-revised content for the given workspace item using
     * the currently active [AiProvider] (respecting custom API keys and multi-provider settings).
     */
    fun streamAiWorkspaceRevision(
        itemType: WorkspaceItemType,
        title: String,
        currentContent: String,
        userInstruction: String,
        quickAction: WorkspaceAiAction? = null,
        languageOrTag: String = ""
    ): Flow<String> {
        val prompt = buildWorkspaceAiPrompt(
            itemType = itemType,
            title = title,
            currentContent = currentContent,
            userInstruction = userInstruction,
            quickAction = quickAction,
            languageOrTag = languageOrTag
        )
        return kotlinx.coroutines.flow.flow {
            val prefs = preferencesRepository.preferencesFlow.first()
            val effectiveStyle = if (itemType == WorkspaceItemType.CODE) {
                ResponseStyle.TECHNICAL
            } else {
                prefs.responseStyle
            }
            val effectivePersona = when (itemType) {
                WorkspaceItemType.CODE -> AiPersona.SOFTWARE_ARCHITECT
                WorkspaceItemType.DRAFT, WorkspaceItemType.DOCUMENT -> AiPersona.CREATIVE_WRITER
                else -> prefs.persona
            }
            aiProvider.streamResponse(
                prompt = prompt,
                history = emptyList(),
                responseStyle = effectiveStyle,
                language = prefs.language,
                persona = effectivePersona,
                customInstructions = "You are operating inside Pikaa AI Workspace Editor. Output ONLY the ready-to-use workspace document/code/summary content without conversational filler like 'Sure, here is your revised document:'."
            ).collect { chunk ->
                emit(chunk)
            }
        }.flowOn(Dispatchers.IO)
    }

    fun buildExportContent(item: WorkspaceItem, asMarkdown: Boolean): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(item.updatedAt))
        return if (asMarkdown) {
            buildString {
                if (!item.content.trimStart().startsWith("#")) {
                    appendLine("# ${item.title}")
                    appendLine()
                }
                appendLine("_Type: ${item.itemType.displayName} · Tag: ${item.languageOrTag.ifBlank { "General" }} · Updated: ${dateStr}_")
                appendLine()
                if (item.itemType == WorkspaceItemType.CODE && !item.content.contains("```")) {
                    val fenceLang = item.languageOrTag.lowercase(Locale.ROOT).takeIf { it.isNotBlank() } ?: ""
                    appendLine("```$fenceLang")
                    appendLine(item.content)
                    appendLine("```")
                } else {
                    appendLine(item.content)
                }
            }.trim()
        } else {
            buildString {
                appendLine(item.title)
                appendLine("${item.itemType.displayName} | ${item.languageOrTag.ifBlank { "General" }} | Updated $dateStr")
                appendLine("----------------------------------------")
                appendLine()
                appendLine(item.content)
            }.trim()
        }
    }

    private fun buildWorkspaceAiPrompt(
        itemType: WorkspaceItemType,
        title: String,
        currentContent: String,
        userInstruction: String,
        quickAction: WorkspaceAiAction?,
        languageOrTag: String
    ): String = buildString {
        appendLine("PIKAA AI WORKSPACE TASK — ${itemType.displayName.uppercase()}")
        appendLine("Artifact Title: ${title.ifBlank { itemType.defaultTitlePrefix }}")
        if (languageOrTag.isNotBlank()) {
            appendLine("Language / Domain Tag: $languageOrTag")
        }
        appendLine()
        if (quickAction != null) {
            appendLine("Requested Revision Action: ${quickAction.label}")
            appendLine("Action Guideline: ${quickAction.instruction}")
        }
        if (userInstruction.isNotBlank()) {
            appendLine("User Instruction: ${userInstruction.trim()}")
        }
        appendLine()
        if (currentContent.isNotBlank()) {
            appendLine("EXISTING WORKSPACE CONTENT:")
            appendLine("--- BEGIN CONTENT ---")
            appendLine(currentContent.take(16_000))
            appendLine("--- END CONTENT ---")
            appendLine()
            appendLine("Produce the complete, updated ${itemType.displayName.lowercase()} content applying the requested changes.")
        } else {
            appendLine("Create a complete, high-quality ${itemType.displayName.lowercase()} from scratch based on the title and user instruction.")
        }
        if (itemType == WorkspaceItemType.CODE) {
            appendLine("For code items, output clean, well-structured, runnable code with concise comments (no surrounding markdown triple-backtick fences unless multiple files are shown).")
        }
    }
}

private fun WorkspaceFolderEntity.toDomain(): WorkspaceFolder = WorkspaceFolder(
    id = id,
    name = name,
    description = description,
    accentHex = accentHex,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun WorkspaceFolder.toEntity(): WorkspaceFolderEntity = WorkspaceFolderEntity(
    id = id,
    name = name,
    description = description,
    accentHex = accentHex,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun WorkspaceItemEntity.toDomain(): WorkspaceItem = WorkspaceItem(
    id = id,
    folderId = folderId,
    title = title,
    content = content,
    itemType = WorkspaceItemType.fromStored(itemType),
    languageOrTag = languageOrTag,
    isPinned = isPinned,
    isFavorite = isFavorite,
    wordCount = wordCount,
    charCount = charCount,
    revisionCount = revisionCount,
    lastAiPrompt = lastAiPrompt,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun WorkspaceItem.toEntity(): WorkspaceItemEntity = WorkspaceItemEntity(
    id = id,
    folderId = folderId,
    title = title,
    content = content,
    itemType = itemType.name,
    languageOrTag = languageOrTag,
    isPinned = isPinned,
    isFavorite = isFavorite,
    wordCount = wordCount,
    charCount = charCount,
    revisionCount = revisionCount,
    lastAiPrompt = lastAiPrompt,
    createdAt = createdAt,
    updatedAt = updatedAt
)
