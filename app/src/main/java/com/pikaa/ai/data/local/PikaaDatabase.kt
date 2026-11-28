package com.pikaa.ai.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "conversations",
    indices = [
        Index(value = ["updatedAt"]),
        Index(value = ["isPinned", "updatedAt"]),
        Index(value = ["category"])
    ]
)
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val previewText: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messageCount: Int,
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val category: String = "GENERAL"
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["conversationId"]),
        Index(value = ["timestamp"]),
        Index(value = ["conversationId", "timestamp"])
    ]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val status: String,
    val timestamp: Long,
    val attachedImageBase64: String? = null
)

@Entity(
    tableName = "saved_files",
    indices = [Index(value = ["createdAt"])]
)
data class SavedFileEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val extractedText: String,
    val summary: String?,
    val createdAt: Long
)

@Entity(
    tableName = "memory_facts",
    indices = [Index(value = ["updatedAt"])]
)
data class MemoryFactEntity(
    @PrimaryKey val id: String,
    val content: String,
    val category: String,
    val importance: String = "NORMAL",
    val tags: String = "",
    val sourceConversationId: String? = null,
    val isEncrypted: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    val lastAccessedAt: Long = createdAt
)

@Entity(
    tableName = "notes",
    indices = [Index(value = ["updatedAt"])]
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val category: String,
    val isPinned: Boolean,
    val updatedAt: Long
)

@Entity(
    tableName = "todo_items",
    indices = [Index(value = ["isCompleted", "createdAt"])]
)
data class TodoItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String,
    val isCompleted: Boolean,
    val priority: String,
    val dueDateMillis: Long?,
    val createdAt: Long
)

@Entity(tableName = "planner_events")
data class PlannerEventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val dateKey: String,
    val startTime: String,
    val endTime: String,
    val notes: String,
    val createdAt: Long
)

@Entity(tableName = "local_reminders")
data class LocalReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val message: String,
    val triggerAtMillis: Long,
    val isActive: Boolean,
    val workRequestId: String?,
    val createdAt: Long
)

@Entity(tableName = "analytics_events")
data class AnalyticsEventEntity(
    @PrimaryKey val id: String,
    val eventName: String,
    val category: String,
    val metadata: String,
    val createdAt: Long
)

@Entity(tableName = "crash_reports")
data class CrashReportEntity(
    @PrimaryKey val id: String,
    val threadName: String,
    val exceptionType: String,
    val message: String,
    val stackTrace: String,
    val isFatal: Boolean,
    val createdAt: Long
)

@Entity(tableName = "workspace_folders")
data class WorkspaceFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val accentHex: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "workspace_items",
    indices = [
        Index(value = ["folderId"]),
        Index(value = ["itemType"]),
        Index(value = ["updatedAt"])
    ]
)
data class WorkspaceItemEntity(
    @PrimaryKey val id: String,
    val folderId: String?,
    val title: String,
    val content: String,
    val itemType: String,
    val languageOrTag: String,
    val isPinned: Boolean,
    val isFavorite: Boolean,
    val wordCount: Int,
    val charCount: Int,
    val revisionCount: Int,
    val lastAiPrompt: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "tool_history",
    indices = [Index(value = ["toolId"]), Index(value = ["createdAt"])]
)
data class ToolHistoryEntity(
    @PrimaryKey val id: String,
    val toolId: String,
    val title: String,
    val optionUsed: String,
    val inputPreview: String,
    val outputPreview: String,
    val conversationId: String?,
    val actionType: String,
    val createdAt: Long
)

@Entity(tableName = "prompt_collections")
data class PromptCollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val accentHex: String,
    val isBuiltIn: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "prompt_templates",
    indices = [
        Index(value = ["category"]),
        Index(value = ["collectionId"]),
        Index(value = ["isFavorite"])
    ]
)
data class PromptTemplateEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val templateText: String,
    val category: String,
    val collectionId: String?,
    val recommendedToolId: String?,
    val tags: String,
    val isFavorite: Boolean,
    val isCustom: Boolean,
    val usageCount: Int,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "smart_notification_rules",
    indices = [
        Index(value = ["category"]),
        Index(value = ["isEnabled"]),
        Index(value = ["scheduledAtMillis"])
    ]
)
data class SmartNotificationRuleEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val message: String,
    val aiPrompt: String,
    val linkedEntityId: String?,
    val linkedEntityType: String?,
    val scheduledAtMillis: Long,
    val repeatCadence: String,
    val isEnabled: Boolean,
    val workRequestId: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "notification_history",
    indices = [
        Index(value = ["category"]),
        Index(value = ["isRead"]),
        Index(value = ["createdAt"])
    ]
)
data class NotificationHistoryEntity(
    @PrimaryKey val id: String,
    val ruleId: String?,
    val category: String,
    val title: String,
    val body: String,
    val status: String,
    val isRead: Boolean,
    val actionTargetRoute: String?,
    val createdAt: Long
)

@Entity(
    tableName = "recent_searches",
    indices = [
        Index(value = ["lastSearchedAt"]),
        Index(value = ["normalizedQuery"], unique = true)
    ]
)
data class RecentSearchEntity(
    @PrimaryKey val id: String,
    val query: String,
    val normalizedQuery: String,
    val scopeHint: String?,
    val resultCount: Int,
    val lastSearchedAt: Long
)

data class MessageSearchRow(
    val id: String,
    val conversationId: String,
    val conversationTitle: String,
    val conversationCategory: String,
    val role: String,
    val content: String,
    val timestamp: Long
)

@Dao
interface PikaaDao {
    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllConversationsOnce(): List<ConversationEntity>

    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, updatedAt DESC LIMIT :limit")
    fun observeRecentConversations(limit: Int): Flow<List<ConversationEntity>>

    @Query(
        """
        SELECT * FROM conversations
        WHERE title LIKE '%' || :query || '%'
           OR previewText LIKE '%' || :query || '%'
           OR category LIKE '%' || :query || '%'
        ORDER BY isPinned DESC, updatedAt DESC
        """
    )
    fun searchConversations(query: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    fun observeConversation(conversationId: String): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    suspend fun getConversationById(conversationId: String): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: ConversationEntity)

    @Query("UPDATE conversations SET title = :title, updatedAt = :updatedAt WHERE id = :conversationId")
    suspend fun updateConversationTitle(conversationId: String, title: String, updatedAt: Long)

    @Query("UPDATE conversations SET isPinned = :isPinned WHERE id = :conversationId")
    suspend fun updateConversationPinned(conversationId: String, isPinned: Boolean)

    @Query("UPDATE conversations SET isFavorite = :isFavorite WHERE id = :conversationId")
    suspend fun updateConversationFavorite(conversationId: String, isFavorite: Boolean)

    @Query("UPDATE conversations SET category = :category WHERE id = :conversationId")
    suspend fun updateConversationCategory(conversationId: String, category: String)

    @Query(
        """
        UPDATE conversations
        SET previewText = :previewText, updatedAt = :updatedAt, messageCount = :messageCount
        WHERE id = :conversationId
        """
    )
    suspend fun updateConversationMeta(
        conversationId: String,
        previewText: String,
        updatedAt: Long,
        messageCount: Int
    )

    @Query("DELETE FROM conversations WHERE id = :conversationId")
    suspend fun deleteConversationById(conversationId: String)

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun observeMessagesForConversation(conversationId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    suspend fun getAllMessagesOnce(): List<ChatMessageEntity>

    @Query("SELECT COUNT(*) FROM chat_messages WHERE conversationId = :conversationId")
    suspend fun countMessages(conversationId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: ChatMessageEntity)

    @Query("UPDATE chat_messages SET content = :content, status = :status WHERE id = :messageId")
    suspend fun updateMessageState(messageId: String, content: String, status: String)

    @Query(
        """
        UPDATE chat_messages
        SET content = :content, status = :status, attachedImageBase64 = :attachedImageBase64
        WHERE id = :messageId
        """
    )
    suspend fun updateMessageStateWithImage(
        messageId: String,
        content: String,
        status: String,
        attachedImageBase64: String?
    )

    @Query("DELETE FROM chat_messages WHERE conversationId = :conversationId AND timestamp > :afterTimestamp")
    suspend fun deleteMessagesAfter(conversationId: String, afterTimestamp: Long)

    // Saved Files (PDF & TXT) Queries
    @Query("SELECT * FROM saved_files ORDER BY createdAt DESC")
    fun observeAllSavedFiles(): Flow<List<SavedFileEntity>>

    @Query("SELECT * FROM saved_files ORDER BY createdAt DESC")
    suspend fun getAllSavedFilesOnce(): List<SavedFileEntity>

    @Query("SELECT * FROM saved_files WHERE id = :fileId LIMIT 1")
    suspend fun getSavedFileById(fileId: String): SavedFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedFile(file: SavedFileEntity)

    @Query("UPDATE saved_files SET summary = :summary WHERE id = :fileId")
    suspend fun updateSavedFileSummary(fileId: String, summary: String)

    @Query("DELETE FROM saved_files WHERE id = :fileId")
    suspend fun deleteSavedFileById(fileId: String)

    @Query("DELETE FROM saved_files")
    suspend fun deleteAllSavedFiles()

    // Phase 6 & Phase 24: Personal Memory Facts
    @Query("SELECT * FROM memory_facts ORDER BY updatedAt DESC")
    fun observeAllMemoryFacts(): Flow<List<MemoryFactEntity>>

    @Query("SELECT * FROM memory_facts ORDER BY updatedAt DESC")
    suspend fun getAllMemoryFactsOnce(): List<MemoryFactEntity>

    @Query("SELECT * FROM memory_facts WHERE id = :factId LIMIT 1")
    suspend fun getMemoryFactById(factId: String): MemoryFactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemoryFact(fact: MemoryFactEntity)

    @Query("UPDATE memory_facts SET lastAccessedAt = :lastAccessedAt WHERE id = :factId")
    suspend fun updateMemoryFactLastAccessed(factId: String, lastAccessedAt: Long)

    @Query("DELETE FROM memory_facts WHERE id = :factId")
    suspend fun deleteMemoryFactById(factId: String)

    @Query("DELETE FROM memory_facts")
    suspend fun deleteAllMemoryFacts()

    // Phase 6: Notes
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllNotesOnce(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: String)

    @Query("DELETE FROM notes")
    suspend fun deleteAllNotes()

    // Phase 6: To-Do List
    @Query("SELECT * FROM todo_items ORDER BY isCompleted ASC, createdAt DESC")
    fun observeAllTodos(): Flow<List<TodoItemEntity>>

    @Query("SELECT * FROM todo_items ORDER BY isCompleted ASC, createdAt DESC")
    suspend fun getAllTodosOnce(): List<TodoItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTodo(todo: TodoItemEntity)

    @Query("UPDATE todo_items SET isCompleted = :isCompleted WHERE id = :todoId")
    suspend fun updateTodoCompleted(todoId: String, isCompleted: Boolean)

    @Query("DELETE FROM todo_items WHERE id = :todoId")
    suspend fun deleteTodoById(todoId: String)

    @Query("DELETE FROM todo_items")
    suspend fun deleteAllTodos()

    // Phase 6: Daily Planner
    @Query("SELECT * FROM planner_events ORDER BY dateKey ASC, startTime ASC")
    fun observeAllPlannerEvents(): Flow<List<PlannerEventEntity>>

    @Query("SELECT * FROM planner_events ORDER BY dateKey ASC, startTime ASC")
    suspend fun getAllPlannerEventsOnce(): List<PlannerEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlannerEvent(event: PlannerEventEntity)

    @Query("DELETE FROM planner_events WHERE id = :eventId")
    suspend fun deletePlannerEventById(eventId: String)

    @Query("DELETE FROM planner_events")
    suspend fun deleteAllPlannerEvents()

    // Phase 6: Local Reminders
    @Query("SELECT * FROM local_reminders ORDER BY isActive DESC, triggerAtMillis ASC")
    fun observeAllReminders(): Flow<List<LocalReminderEntity>>

    @Query("SELECT * FROM local_reminders ORDER BY isActive DESC, triggerAtMillis ASC")
    suspend fun getAllRemindersOnce(): List<LocalReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: LocalReminderEntity)

    @Query("UPDATE local_reminders SET isActive = :isActive WHERE id = :reminderId")
    suspend fun updateReminderActive(reminderId: String, isActive: Boolean)

    @Query("DELETE FROM local_reminders WHERE id = :reminderId")
    suspend fun deleteReminderById(reminderId: String)

    @Query("DELETE FROM local_reminders")
    suspend fun deleteAllReminders()

    // Phase 9: Local Usage Analytics & Crash Diagnostics
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalyticsEvent(event: AnalyticsEventEntity)

    @Query("SELECT * FROM analytics_events ORDER BY createdAt DESC LIMIT 500")
    fun observeAnalyticsEvents(): Flow<List<AnalyticsEventEntity>>

    @Query("DELETE FROM analytics_events")
    suspend fun deleteAllAnalyticsEvents()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrashReport(report: CrashReportEntity)

    @Query("SELECT * FROM crash_reports ORDER BY createdAt DESC LIMIT 50")
    fun observeCrashReports(): Flow<List<CrashReportEntity>>

    @Query("SELECT * FROM crash_reports ORDER BY createdAt DESC LIMIT 50")
    suspend fun getCrashReportsOnce(): List<CrashReportEntity>

    @Query("DELETE FROM crash_reports")
    suspend fun deleteAllCrashReports()

    // Phase 23: AI Workspace Project Folders & Editable Items
    @Query("SELECT * FROM workspace_folders ORDER BY updatedAt DESC")
    fun observeWorkspaceFolders(): Flow<List<WorkspaceFolderEntity>>

    @Query("SELECT * FROM workspace_folders ORDER BY updatedAt DESC")
    suspend fun getWorkspaceFoldersOnce(): List<WorkspaceFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspaceFolder(folder: WorkspaceFolderEntity)

    @Query("DELETE FROM workspace_folders WHERE id = :folderId")
    suspend fun deleteWorkspaceFolderById(folderId: String)

    @Query("UPDATE workspace_items SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromWorkspaceItems(folderId: String)

    @Query("DELETE FROM workspace_folders")
    suspend fun deleteAllWorkspaceFolders()

    @Query("SELECT * FROM workspace_items ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllWorkspaceItems(): Flow<List<WorkspaceItemEntity>>

    @Query("SELECT * FROM workspace_items ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllWorkspaceItemsOnce(): List<WorkspaceItemEntity>

    @Query("SELECT * FROM workspace_items WHERE id = :itemId LIMIT 1")
    fun observeWorkspaceItemById(itemId: String): Flow<WorkspaceItemEntity?>

    @Query("SELECT * FROM workspace_items WHERE id = :itemId LIMIT 1")
    suspend fun getWorkspaceItemById(itemId: String): WorkspaceItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspaceItem(item: WorkspaceItemEntity)

    @Query("DELETE FROM workspace_items WHERE id = :itemId")
    suspend fun deleteWorkspaceItemById(itemId: String)

    @Query("DELETE FROM workspace_items")
    suspend fun deleteAllWorkspaceItems()

    // Phase 25: Unified AI Tools Hub History
    @Query("SELECT * FROM tool_history ORDER BY createdAt DESC LIMIT :limit")
    fun observeToolHistory(limit: Int = 100): Flow<List<ToolHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertToolHistory(entry: ToolHistoryEntity)

    @Query("DELETE FROM tool_history WHERE id = :entryId")
    suspend fun deleteToolHistoryById(entryId: String)

    @Query("DELETE FROM tool_history")
    suspend fun deleteAllToolHistory()

    // Phase 27: Prompt Studio Collections & Templates
    @Query("SELECT * FROM prompt_collections ORDER BY isBuiltIn DESC, updatedAt DESC")
    fun observePromptCollections(): Flow<List<PromptCollectionEntity>>

    @Query("SELECT * FROM prompt_collections ORDER BY isBuiltIn DESC, updatedAt DESC")
    suspend fun getAllPromptCollectionsOnce(): List<PromptCollectionEntity>

    @Query("SELECT COUNT(*) FROM prompt_collections")
    suspend fun getPromptCollectionsCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPromptCollection(collection: PromptCollectionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPromptCollectionsIgnore(collections: List<PromptCollectionEntity>)

    @Query("DELETE FROM prompt_collections WHERE id = :collectionId")
    suspend fun deletePromptCollectionById(collectionId: String)

    @Query("UPDATE prompt_templates SET collectionId = NULL WHERE collectionId = :collectionId")
    suspend fun clearCollectionFromPromptTemplates(collectionId: String)

    @Query("SELECT * FROM prompt_templates ORDER BY isFavorite DESC, usageCount DESC, updatedAt DESC")
    fun observePromptTemplates(): Flow<List<PromptTemplateEntity>>

    @Query("SELECT * FROM prompt_templates ORDER BY isFavorite DESC, usageCount DESC, updatedAt DESC")
    suspend fun getAllPromptTemplatesOnce(): List<PromptTemplateEntity>

    @Query("SELECT * FROM prompt_templates WHERE id = :templateId LIMIT 1")
    suspend fun getPromptTemplateById(templateId: String): PromptTemplateEntity?

    @Query("SELECT COUNT(*) FROM prompt_templates")
    suspend fun getPromptTemplatesCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPromptTemplate(template: PromptTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPromptTemplatesIgnore(templates: List<PromptTemplateEntity>)

    @Query("UPDATE prompt_templates SET isFavorite = :isFavorite, updatedAt = :updatedAt WHERE id = :templateId")
    suspend fun updatePromptTemplateFavorite(templateId: String, isFavorite: Boolean, updatedAt: Long)

    @Query("UPDATE prompt_templates SET usageCount = usageCount + 1, updatedAt = :updatedAt WHERE id = :templateId")
    suspend fun incrementPromptTemplateUsage(templateId: String, updatedAt: Long)

    @Query("DELETE FROM prompt_templates WHERE id = :templateId")
    suspend fun deletePromptTemplateById(templateId: String)

    // Phase 29: Opt-In Intelligent Notification Rules & Notification History
    @Query("SELECT * FROM smart_notification_rules ORDER BY isEnabled DESC, scheduledAtMillis ASC")
    fun observeAllSmartNotificationRules(): Flow<List<SmartNotificationRuleEntity>>

    @Query("SELECT * FROM smart_notification_rules ORDER BY scheduledAtMillis ASC")
    suspend fun getAllSmartNotificationRulesOnce(): List<SmartNotificationRuleEntity>

    @Query("SELECT * FROM smart_notification_rules WHERE id = :ruleId LIMIT 1")
    suspend fun getSmartNotificationRuleById(ruleId: String): SmartNotificationRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSmartNotificationRule(rule: SmartNotificationRuleEntity)

    @Query("UPDATE smart_notification_rules SET isEnabled = :isEnabled, workRequestId = :workRequestId, updatedAt = :updatedAt WHERE id = :ruleId")
    suspend fun updateSmartNotificationRuleState(ruleId: String, isEnabled: Boolean, workRequestId: String?, updatedAt: Long)

    @Query("UPDATE smart_notification_rules SET scheduledAtMillis = :scheduledAtMillis, workRequestId = :workRequestId, updatedAt = :updatedAt WHERE id = :ruleId")
    suspend fun updateSmartNotificationRuleSchedule(ruleId: String, scheduledAtMillis: Long, workRequestId: String?, updatedAt: Long)

    @Query("DELETE FROM smart_notification_rules WHERE id = :ruleId")
    suspend fun deleteSmartNotificationRuleById(ruleId: String)

    @Query("DELETE FROM smart_notification_rules")
    suspend fun deleteAllSmartNotificationRules()

    @Query("SELECT * FROM notification_history ORDER BY createdAt DESC LIMIT 120")
    fun observeNotificationHistory(): Flow<List<NotificationHistoryEntity>>

    @Query("SELECT COUNT(*) FROM notification_history WHERE isRead = 0")
    fun observeUnreadNotificationCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotificationHistory(item: NotificationHistoryEntity)

    @Query("UPDATE notification_history SET isRead = 1 WHERE id = :historyId")
    suspend fun markNotificationHistoryRead(historyId: String)

    @Query("UPDATE notification_history SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllNotificationHistoryRead()

    @Query("DELETE FROM notification_history WHERE id = :historyId")
    suspend fun deleteNotificationHistoryById(historyId: String)

    @Query("DELETE FROM notification_history")
    suspend fun clearNotificationHistory()

    // Phase 30: Fast Global Search Queries & Recent Searches
    @Query(
        """
        SELECT * FROM conversations
        WHERE updatedAt >= :startMillis AND updatedAt <= :endMillis
          AND (
              :pattern = '%%'
              OR title LIKE :pattern
              OR previewText LIKE :pattern
              OR category LIKE :pattern
          )
        ORDER BY isPinned DESC, updatedAt DESC
        LIMIT :limit
        """
    )
    suspend fun searchConversationsGlobal(
        pattern: String,
        startMillis: Long,
        endMillis: Long,
        limit: Int = 60
    ): List<ConversationEntity>

    @Query(
        """
        SELECT m.id AS id,
               m.conversationId AS conversationId,
               c.title AS conversationTitle,
               c.category AS conversationCategory,
               m.role AS role,
               m.content AS content,
               m.timestamp AS timestamp
        FROM chat_messages m
        INNER JOIN conversations c ON c.id = m.conversationId
        WHERE m.timestamp >= :startMillis AND m.timestamp <= :endMillis
          AND m.status != 'ERROR'
          AND (
              :pattern = '%%'
              OR m.content LIKE :pattern
              OR c.title LIKE :pattern
          )
        ORDER BY m.timestamp DESC
        LIMIT :limit
        """
    )
    suspend fun searchMessagesGlobal(
        pattern: String,
        startMillis: Long,
        endMillis: Long,
        limit: Int = 80
    ): List<MessageSearchRow>

    @Query(
        """
        SELECT * FROM saved_files
        WHERE createdAt >= :startMillis AND createdAt <= :endMillis
          AND (
              :pattern = '%%'
              OR fileName LIKE :pattern
              OR extractedText LIKE :pattern
              OR IFNULL(summary, '') LIKE :pattern
              OR mimeType LIKE :pattern
          )
        ORDER BY createdAt DESC
        LIMIT :limit
        """
    )
    suspend fun searchSavedFilesGlobal(
        pattern: String,
        startMillis: Long,
        endMillis: Long,
        limit: Int = 50
    ): List<SavedFileEntity>

    @Query(
        """
        SELECT * FROM notes
        WHERE updatedAt >= :startMillis AND updatedAt <= :endMillis
          AND (
              :pattern = '%%'
              OR title LIKE :pattern
              OR body LIKE :pattern
              OR category LIKE :pattern
          )
        ORDER BY isPinned DESC, updatedAt DESC
        LIMIT :limit
        """
    )
    suspend fun searchNotesGlobal(
        pattern: String,
        startMillis: Long,
        endMillis: Long,
        limit: Int = 60
    ): List<NoteEntity>

    @Query(
        """
        SELECT * FROM memory_facts
        WHERE updatedAt >= :startMillis AND updatedAt <= :endMillis
        ORDER BY updatedAt DESC
        LIMIT :limit
        """
    )
    suspend fun getMemoryFactsInDateRange(
        startMillis: Long,
        endMillis: Long,
        limit: Int = 120
    ): List<MemoryFactEntity>

    @Query(
        """
        SELECT * FROM workspace_items
        WHERE updatedAt >= :startMillis AND updatedAt <= :endMillis
          AND (
              :pattern = '%%'
              OR title LIKE :pattern
              OR content LIKE :pattern
              OR languageOrTag LIKE :pattern
              OR itemType LIKE :pattern
              OR lastAiPrompt LIKE :pattern
          )
        ORDER BY isPinned DESC, updatedAt DESC
        LIMIT :limit
        """
    )
    suspend fun searchWorkspaceItemsGlobal(
        pattern: String,
        startMillis: Long,
        endMillis: Long,
        limit: Int = 60
    ): List<WorkspaceItemEntity>

    @Query(
        """
        SELECT * FROM conversations
        WHERE category = 'RESEARCH'
          AND updatedAt >= :startMillis AND updatedAt <= :endMillis
          AND (
              :pattern = '%%'
              OR title LIKE :pattern
              OR previewText LIKE :pattern
          )
        ORDER BY isPinned DESC, updatedAt DESC
        LIMIT :limit
        """
    )
    suspend fun searchResearchConversationsGlobal(
        pattern: String,
        startMillis: Long,
        endMillis: Long,
        limit: Int = 40
    ): List<ConversationEntity>

    @Query(
        """
        SELECT * FROM tool_history
        WHERE (toolId = 'RESEARCH_ASSISTANT' OR actionType = 'DEEP_RESEARCH_CHAT')
          AND createdAt >= :startMillis AND createdAt <= :endMillis
          AND (
              :pattern = '%%'
              OR title LIKE :pattern
              OR inputPreview LIKE :pattern
              OR outputPreview LIKE :pattern
              OR optionUsed LIKE :pattern
          )
        ORDER BY createdAt DESC
        LIMIT :limit
        """
    )
    suspend fun searchResearchToolHistoryGlobal(
        pattern: String,
        startMillis: Long,
        endMillis: Long,
        limit: Int = 40
    ): List<ToolHistoryEntity>

    @Query(
        """
        SELECT * FROM workspace_items
        WHERE (itemType = 'SUMMARY' OR LOWER(languageOrTag) LIKE '%research%' OR LOWER(title) LIKE '%research%')
          AND updatedAt >= :startMillis AND updatedAt <= :endMillis
          AND (
              :pattern = '%%'
              OR title LIKE :pattern
              OR content LIKE :pattern
              OR languageOrTag LIKE :pattern
          )
        ORDER BY isPinned DESC, updatedAt DESC
        LIMIT :limit
        """
    )
    suspend fun searchResearchWorkspaceItemsGlobal(
        pattern: String,
        startMillis: Long,
        endMillis: Long,
        limit: Int = 40
    ): List<WorkspaceItemEntity>

    @Query("SELECT COUNT(*) FROM conversations")
    suspend fun countAllConversations(): Int

    @Query("SELECT COUNT(*) FROM chat_messages")
    suspend fun countAllMessages(): Int

    @Query("SELECT COUNT(*) FROM saved_files")
    suspend fun countAllSavedFiles(): Int

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun countAllNotes(): Int

    @Query("SELECT COUNT(*) FROM todo_items")
    suspend fun countAllTodos(): Int

    @Query("SELECT COUNT(*) FROM planner_events")
    suspend fun countAllPlannerEvents(): Int

    @Query("SELECT COUNT(*) FROM memory_facts")
    suspend fun countAllMemoryFacts(): Int

    @Query("SELECT COUNT(*) FROM workspace_folders")
    suspend fun countAllWorkspaceFolders(): Int

    @Query("SELECT COUNT(*) FROM workspace_items")
    suspend fun countAllWorkspaceItems(): Int

    @Query("SELECT COUNT(*) FROM conversations WHERE category = 'RESEARCH'")
    suspend fun countResearchConversations(): Int

    @Query("SELECT COUNT(*) FROM tool_history WHERE toolId = 'RESEARCH_ASSISTANT' OR actionType = 'DEEP_RESEARCH_CHAT'")
    suspend fun countResearchToolHistory(): Int

    @Query("SELECT COUNT(*) FROM workspace_items WHERE itemType = 'SUMMARY' OR LOWER(languageOrTag) LIKE '%research%' OR LOWER(title) LIKE '%research%'")
    suspend fun countResearchWorkspaceItems(): Int

    @Query("SELECT * FROM recent_searches ORDER BY lastSearchedAt DESC LIMIT :limit")
    fun observeRecentSearches(limit: Int = 15): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentSearch(entry: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE normalizedQuery = :normalizedQuery")
    suspend fun deleteRecentSearchByNormalizedQuery(normalizedQuery: String)

    @Query("DELETE FROM recent_searches WHERE id = :id")
    suspend fun deleteRecentSearchById(id: String)

    @Query("DELETE FROM recent_searches")
    suspend fun clearRecentSearches()
}

@Database(
    entities = [
        ConversationEntity::class,
        ChatMessageEntity::class,
        SavedFileEntity::class,
        MemoryFactEntity::class,
        NoteEntity::class,
        TodoItemEntity::class,
        PlannerEventEntity::class,
        LocalReminderEntity::class,
        AnalyticsEventEntity::class,
        CrashReportEntity::class,
        WorkspaceFolderEntity::class,
        WorkspaceItemEntity::class,
        ToolHistoryEntity::class,
        PromptCollectionEntity::class,
        PromptTemplateEntity::class,
        SmartNotificationRuleEntity::class,
        NotificationHistoryEntity::class,
        RecentSearchEntity::class
    ],
    version = 13,
    exportSchema = false
)
abstract class PikaaDatabase : RoomDatabase() {
    abstract fun pikaaDao(): PikaaDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE conversations ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE conversations ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE conversations ADD COLUMN category TEXT NOT NULL DEFAULT 'GENERAL'")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN attachedImageBase64 TEXT")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_files` (
                        `id` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `pageCount` INTEGER NOT NULL,
                        `extractedText` TEXT NOT NULL,
                        `summary` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `memory_facts` (
                        `id` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notes` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `todo_items` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `priority` TEXT NOT NULL,
                        `dueDateMillis` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `planner_events` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `startTime` TEXT NOT NULL,
                        `endTime` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_reminders` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `triggerAtMillis` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `workRequestId` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `analytics_events` (
                        `id` TEXT NOT NULL,
                        `eventName` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `metadata` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `crash_reports` (
                        `id` TEXT NOT NULL,
                        `threadName` TEXT NOT NULL,
                        `exceptionType` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `stackTrace` TEXT NOT NULL,
                        `isFatal` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workspace_folders` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `accentHex` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workspace_items` (
                        `id` TEXT NOT NULL,
                        `folderId` TEXT,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `itemType` TEXT NOT NULL,
                        `languageOrTag` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `wordCount` INTEGER NOT NULL,
                        `charCount` INTEGER NOT NULL,
                        `revisionCount` INTEGER NOT NULL,
                        `lastAiPrompt` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workspace_items_folderId` ON `workspace_items` (`folderId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workspace_items_itemType` ON `workspace_items` (`itemType`)")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `memory_facts` ADD COLUMN `importance` TEXT NOT NULL DEFAULT 'NORMAL'")
                db.execSQL("ALTER TABLE `memory_facts` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `memory_facts` ADD COLUMN `sourceConversationId` TEXT")
                db.execSQL("ALTER TABLE `memory_facts` ADD COLUMN `isEncrypted` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `memory_facts` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `memory_facts` ADD COLUMN `lastAccessedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `memory_facts` SET `updatedAt` = `createdAt`, `lastAccessedAt` = `createdAt` WHERE `updatedAt` = 0")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tool_history` (
                        `id` TEXT NOT NULL,
                        `toolId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `optionUsed` TEXT NOT NULL,
                        `inputPreview` TEXT NOT NULL,
                        `outputPreview` TEXT NOT NULL,
                        `conversationId` TEXT,
                        `actionType` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tool_history_toolId` ON `tool_history` (`toolId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tool_history_createdAt` ON `tool_history` (`createdAt`)")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `prompt_collections` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `accentHex` TEXT NOT NULL,
                        `isBuiltIn` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `prompt_templates` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `templateText` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `collectionId` TEXT,
                        `recommendedToolId` TEXT,
                        `tags` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `isCustom` INTEGER NOT NULL,
                        `usageCount` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_prompt_templates_category` ON `prompt_templates` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_prompt_templates_collectionId` ON `prompt_templates` (`collectionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_prompt_templates_isFavorite` ON `prompt_templates` (`isFavorite`)")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `smart_notification_rules` (
                        `id` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `aiPrompt` TEXT NOT NULL,
                        `linkedEntityId` TEXT,
                        `linkedEntityType` TEXT,
                        `scheduledAtMillis` INTEGER NOT NULL,
                        `repeatCadence` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `workRequestId` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_smart_notification_rules_category` ON `smart_notification_rules` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_smart_notification_rules_isEnabled` ON `smart_notification_rules` (`isEnabled`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_smart_notification_rules_scheduledAtMillis` ON `smart_notification_rules` (`scheduledAtMillis`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notification_history` (
                        `id` TEXT NOT NULL,
                        `ruleId` TEXT,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `isRead` INTEGER NOT NULL,
                        `actionTargetRoute` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_history_category` ON `notification_history` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_history_isRead` ON `notification_history` (`isRead`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_history_createdAt` ON `notification_history` (`createdAt`)")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recent_searches` (
                        `id` TEXT NOT NULL,
                        `query` TEXT NOT NULL,
                        `normalizedQuery` TEXT NOT NULL,
                        `scopeHint` TEXT,
                        `resultCount` INTEGER NOT NULL,
                        `lastSearchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recent_searches_lastSearchedAt` ON `recent_searches` (`lastSearchedAt`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_recent_searches_normalizedQuery` ON `recent_searches` (`normalizedQuery`)")
            }
        }

        internal val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversations_updatedAt` ON `conversations` (`updatedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversations_isPinned_updatedAt` ON `conversations` (`isPinned`, `updatedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversations_category` ON `conversations` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_conversationId` ON `chat_messages` (`conversationId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_timestamp` ON `chat_messages` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_conversationId_timestamp` ON `chat_messages` (`conversationId`, `timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_files_createdAt` ON `saved_files` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_memory_facts_updatedAt` ON `memory_facts` (`updatedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_updatedAt` ON `notes` (`updatedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_todo_items_isCompleted_createdAt` ON `todo_items` (`isCompleted`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workspace_items_updatedAt` ON `workspace_items` (`updatedAt`)")
            }
        }

        internal val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13
        )

        @Volatile
        private var INSTANCE: PikaaDatabase? = null

        fun getInstance(context: Context): PikaaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PikaaDatabase::class.java,
                    "pikaa_ai_local.db"
                )
                    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(*ALL_MIGRATIONS)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
