package com.pikaa.ai.data.backup

import com.pikaa.ai.data.local.ChatMessageEntity
import com.pikaa.ai.data.local.ConversationEntity
import com.pikaa.ai.data.local.NoteEntity
import com.pikaa.ai.data.local.PlannerEventEntity
import com.pikaa.ai.data.local.PromptCollectionEntity
import com.pikaa.ai.data.local.PromptTemplateEntity
import com.pikaa.ai.data.local.TodoItemEntity
import com.pikaa.ai.data.local.WorkspaceFolderEntity
import com.pikaa.ai.data.local.WorkspaceItemEntity
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.BackupArchiveSummary
import com.pikaa.ai.domain.model.BackupCategory
import com.pikaa.ai.domain.model.BackupErrorCode
import com.pikaa.ai.domain.model.BackupException
import com.pikaa.ai.domain.model.BackupSettingsPayload
import com.pikaa.ai.domain.model.ChatCategory
import com.pikaa.ai.domain.model.MemoryCategory
import com.pikaa.ai.domain.model.MemoryImportance
import com.pikaa.ai.domain.model.QuietHoursBehavior
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.ThemeMode
import com.pikaa.ai.domain.model.TodoPriority
import com.pikaa.ai.domain.model.TtsVoicePreset
import com.pikaa.ai.domain.model.VoiceInputLanguage
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID

/**
 * Decrypted portable representation of a personal memory fact inside a backup archive.
 * Re-encrypted with the local Android Keystore upon restore when encryption-at-rest is enabled.
 */
data class BackedUpMemoryRecord(
    val id: String,
    val content: String,
    val category: String,
    val importance: String,
    val tags: String,
    val sourceConversationId: String?,
    val wasEncryptedAtRest: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val lastAccessedAt: Long
)

data class ParsedBackupArchive(
    val schemaVersion: Int,
    val appName: String,
    val exportedAtMillis: Long,
    val includedCategories: Set<BackupCategory>,
    val conversations: List<ConversationEntity> = emptyList(),
    val messages: List<ChatMessageEntity> = emptyList(),
    val settings: BackupSettingsPayload? = null,
    val notes: List<NoteEntity> = emptyList(),
    val todos: List<TodoItemEntity> = emptyList(),
    val plannerEvents: List<PlannerEventEntity> = emptyList(),
    val promptCollections: List<PromptCollectionEntity> = emptyList(),
    val promptTemplates: List<PromptTemplateEntity> = emptyList(),
    val memories: List<BackedUpMemoryRecord> = emptyList(),
    val workspaceFolders: List<WorkspaceFolderEntity> = emptyList(),
    val workspaceItems: List<WorkspaceItemEntity> = emptyList(),
    val warnings: List<String> = emptyList()
)

/**
 * Strict, bounded serializer & validator for Novexa backup inner payloads.
 * Sanitizes all fields, validates enum values against known whitelists, and caps record counts
 * to defend against malformed or adversarial backup files.
 */
internal object BackupPayloadSerializer {

    private const val MAX_RECORDS_PER_TABLE = 5_000
    private const val MAX_MESSAGES_COUNT = 25_000
    private const val MAX_CONTENT_LENGTH = 200_000
    private const val MAX_IMAGE_BASE64_LENGTH = 4_000_000
    private val VALID_ROLES = setOf("USER", "ASSISTANT")
    private val VALID_STATUSES = setOf("SENT", "ERROR")

    fun serialize(archive: ParsedBackupArchive): ByteArray {
        val root = JSONObject().apply {
            put("schemaVersion", archive.schemaVersion)
            put("app", archive.appName)
            put("exportedAtMillis", archive.exportedAtMillis)
            put("categories", JSONArray().apply {
                archive.includedCategories.forEach { put(it.key) }
            })

            if (BackupCategory.CHATS in archive.includedCategories) {
                put("chats", JSONObject().apply {
                    put("conversations", JSONArray().apply {
                        archive.conversations.forEach { c ->
                            put(JSONObject().apply {
                                put("id", c.id)
                                put("title", c.title)
                                put("previewText", c.previewText)
                                put("createdAt", c.createdAt)
                                put("updatedAt", c.updatedAt)
                                put("messageCount", c.messageCount)
                                put("isPinned", c.isPinned)
                                put("isFavorite", c.isFavorite)
                                put("category", c.category)
                            })
                        }
                    })
                    put("messages", JSONArray().apply {
                        archive.messages.forEach { m ->
                            put(JSONObject().apply {
                                put("id", m.id)
                                put("conversationId", m.conversationId)
                                put("role", m.role)
                                put("content", m.content)
                                put("status", m.status)
                                put("timestamp", m.timestamp)
                                if (!m.attachedImageBase64.isNullOrBlank()) {
                                    put("attachedImageBase64", m.attachedImageBase64)
                                }
                            })
                        }
                    })
                })
            }

            if (BackupCategory.SETTINGS in archive.includedCategories && archive.settings != null) {
                val s = archive.settings
                put("settings", JSONObject().apply {
                    put("themeMode", s.themeMode)
                    put("languageCode", s.languageCode)
                    put("responseStyle", s.responseStyle)
                    put("persona", s.persona)
                    put("customInstructions", s.customInstructions)
                    put("markdownEnabled", s.markdownEnabled)
                    put("showTimestamps", s.showTimestamps)
                    put("sendOnEnter", s.sendOnEnter)
                    put("voiceInputLanguageTag", s.voiceInputLanguageTag)
                    put("ttsVoicePreset", s.ttsVoicePreset)
                    put("ttsSpeechRate", s.ttsSpeechRate.toDouble())
                    put("autoSpeakResponses", s.autoSpeakResponses)
                    put("selectedTtsVoiceName", s.selectedTtsVoiceName)
                    put("continuousVoiceConversation", s.continuousVoiceConversation)
                    put("vadEnabled", s.vadEnabled)
                    put("vadBargeInEnabled", s.vadBargeInEnabled)
                    put("vadSensitivity", s.vadSensitivity.toDouble())
                    put("streamingVoicePlaybackEnabled", s.streamingVoicePlaybackEnabled)
                    put("memoryEnabled", s.memoryEnabled)
                    put("memoryRequireApproval", s.memoryRequireApproval)
                    put("memoryCrossChatContextEnabled", s.memoryCrossChatContextEnabled)
                    put("memoryEncryptAtRest", s.memoryEncryptAtRest)
                    put("webSearchDefaultEnabled", s.webSearchDefaultEnabled)
                    put("profileName", s.profileName)
                    put("profileBio", s.profileBio)
                    put("analyticsEnabled", s.analyticsEnabled)
                    put("notifMasterOptIn", s.notifMasterOptIn)
                    put("notifRemindersOptIn", s.notifRemindersOptIn)
                    put("notifStudySchedulesOptIn", s.notifStudySchedulesOptIn)
                    put("notifTaskDeadlinesOptIn", s.notifTaskDeadlinesOptIn)
                    put("notifResearchUpdatesOptIn", s.notifResearchUpdatesOptIn)
                    put("notifCustomAiOptIn", s.notifCustomAiOptIn)
                    put("notifQuietHoursEnabled", s.notifQuietHoursEnabled)
                    put("notifQuietStartHour", s.notifQuietStartHour)
                    put("notifQuietStartMinute", s.notifQuietStartMinute)
                    put("notifQuietEndHour", s.notifQuietEndHour)
                    put("notifQuietEndMinute", s.notifQuietEndMinute)
                    put("notifQuietBehavior", s.notifQuietBehavior)
                    put("textScaleFactor", s.textScaleFactor.toDouble())
                    put("highContrastEnabled", s.highContrastEnabled)
                    put("reducedMotionEnabled", s.reducedMotionEnabled)
                })
            }

            if (BackupCategory.NOTES in archive.includedCategories) {
                put("notes", JSONArray().apply {
                    archive.notes.forEach { n ->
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
            }

            if (BackupCategory.TASKS in archive.includedCategories) {
                put("tasks", JSONObject().apply {
                    put("todos", JSONArray().apply {
                        archive.todos.forEach { t ->
                            put(JSONObject().apply {
                                put("id", t.id)
                                put("title", t.title)
                                put("notes", t.notes)
                                put("isCompleted", t.isCompleted)
                                put("priority", t.priority)
                                if (t.dueDateMillis != null) {
                                    put("dueDateMillis", t.dueDateMillis)
                                }
                                put("createdAt", t.createdAt)
                            })
                        }
                    })
                    put("plannerEvents", JSONArray().apply {
                        archive.plannerEvents.forEach { e ->
                            put(JSONObject().apply {
                                put("id", e.id)
                                put("title", e.title)
                                put("dateKey", e.dateKey)
                                put("startTime", e.startTime)
                                put("endTime", e.endTime)
                                put("notes", e.notes)
                                put("createdAt", e.createdAt)
                            })
                        }
                    })
                })
            }

            if (BackupCategory.PROMPTS in archive.includedCategories) {
                put("prompts", JSONObject().apply {
                    put("collections", JSONArray().apply {
                        archive.promptCollections.forEach { col ->
                            put(JSONObject().apply {
                                put("id", col.id)
                                put("name", col.name)
                                put("description", col.description)
                                put("accentHex", col.accentHex)
                                put("isBuiltIn", col.isBuiltIn)
                                put("createdAt", col.createdAt)
                                put("updatedAt", col.updatedAt)
                            })
                        }
                    })
                    put("templates", JSONArray().apply {
                        archive.promptTemplates.forEach { tpl ->
                            put(JSONObject().apply {
                                put("id", tpl.id)
                                put("title", tpl.title)
                                put("description", tpl.description)
                                put("templateText", tpl.templateText)
                                put("category", tpl.category)
                                if (!tpl.collectionId.isNullOrBlank()) {
                                    put("collectionId", tpl.collectionId)
                                }
                                if (!tpl.recommendedToolId.isNullOrBlank()) {
                                    put("recommendedToolId", tpl.recommendedToolId)
                                }
                                put("tags", tpl.tags)
                                put("isFavorite", tpl.isFavorite)
                                put("isCustom", tpl.isCustom)
                                put("usageCount", tpl.usageCount)
                                put("createdAt", tpl.createdAt)
                                put("updatedAt", tpl.updatedAt)
                            })
                        }
                    })
                })
            }

            if (BackupCategory.MEMORIES in archive.includedCategories) {
                put("memories", JSONArray().apply {
                    archive.memories.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("content", m.content)
                            put("category", m.category)
                            put("importance", m.importance)
                            put("tags", m.tags)
                            if (!m.sourceConversationId.isNullOrBlank()) {
                                put("sourceConversationId", m.sourceConversationId)
                            }
                            put("wasEncryptedAtRest", m.wasEncryptedAtRest)
                            put("createdAt", m.createdAt)
                            put("updatedAt", m.updatedAt)
                            put("lastAccessedAt", m.lastAccessedAt)
                        })
                    }
                })
            }

            if (BackupCategory.WORKSPACE in archive.includedCategories) {
                put("workspace", JSONObject().apply {
                    put("folders", JSONArray().apply {
                        archive.workspaceFolders.forEach { f ->
                            put(JSONObject().apply {
                                put("id", f.id)
                                put("name", f.name)
                                put("description", f.description)
                                put("accentHex", f.accentHex)
                                put("createdAt", f.createdAt)
                                put("updatedAt", f.updatedAt)
                            })
                        }
                    })
                    put("documents", JSONArray().apply {
                        archive.workspaceItems.forEach { item ->
                            put(JSONObject().apply {
                                put("id", item.id)
                                if (!item.folderId.isNullOrBlank()) {
                                    put("folderId", item.folderId)
                                }
                                put("title", item.title)
                                put("content", item.content)
                                put("itemType", item.itemType)
                                put("languageOrTag", item.languageOrTag)
                                put("isPinned", item.isPinned)
                                put("isFavorite", item.isFavorite)
                                put("wordCount", item.wordCount)
                                put("charCount", item.charCount)
                                put("revisionCount", item.revisionCount)
                                put("lastAiPrompt", item.lastAiPrompt)
                                put("createdAt", item.createdAt)
                                put("updatedAt", item.updatedAt)
                            })
                        }
                    })
                })
            }
        }
        return root.toString().toByteArray(Charsets.UTF_8)
    }

    fun parseAndValidate(
        payloadBytes: ByteArray,
        isEncrypted: Boolean,
        fileSizeBytes: Long,
        envelopeExportedAtMillis: Long,
        envelopeAppName: String
    ): Pair<ParsedBackupArchive, BackupArchiveSummary> {
        val json = try {
            JSONObject(String(payloadBytes, Charsets.UTF_8))
        } catch (err: JSONException) {
            throw BackupException(
                BackupErrorCode.CORRUPTED_DATA,
                "Backup payload is not valid JSON.",
                err
            )
        }

        val schemaVersion = json.optInt("schemaVersion", -1)
        if (schemaVersion !in 1..BackupRestoreManager.CURRENT_SCHEMA_VERSION) {
            throw BackupException(
                BackupErrorCode.UNSUPPORTED_VERSION,
                "Unsupported backup schema version ($schemaVersion)."
            )
        }

        val now = System.currentTimeMillis()
        val exportedAt = json.optLong("exportedAtMillis", envelopeExportedAtMillis).coerceAtLeast(0L)
        val appName = json.optString("app", envelopeAppName).trim().ifBlank { "Novexa" }.take(40)
        val warnings = mutableListOf<String>()
        val declaredCategories = mutableSetOf<BackupCategory>()
        json.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                BackupCategory.fromKey(arr.optString(i))?.let { declaredCategories.add(it) }
            }
        }

        // 1. Chats
        val conversations = mutableListOf<ConversationEntity>()
        val messages = mutableListOf<ChatMessageEntity>()
        val chatsObj = json.optJSONObject("chats")
        if (chatsObj != null) {
            declaredCategories.add(BackupCategory.CHATS)
            val convArr = chatsObj.optJSONArray("conversations") ?: JSONArray()
            val validConvIds = mutableSetOf<String>()
            val limit = minOf(convArr.length(), MAX_RECORDS_PER_TABLE)
            if (convArr.length() > MAX_RECORDS_PER_TABLE) {
                warnings.add("Conversations truncated to $MAX_RECORDS_PER_TABLE items for safety.")
            }
            for (i in 0 until limit) {
                val obj = convArr.optJSONObject(i) ?: continue
                val id = sanitizeId(obj.optString("id"))
                val title = obj.optString("title").trim().ifBlank { "Restored Chat" }.take(120)
                val preview = obj.optString("previewText").trim().take(240)
                val createdAt = obj.optLong("createdAt", now).coerceAtLeast(0L)
                val updatedAt = obj.optLong("updatedAt", createdAt).coerceAtLeast(createdAt)
                val catName = ChatCategory.fromName(obj.optString("category")).name
                validConvIds.add(id)
                conversations.add(
                    ConversationEntity(
                        id = id,
                        title = title,
                        previewText = preview,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        messageCount = obj.optInt("messageCount", 0).coerceAtLeast(0),
                        isPinned = obj.optBoolean("isPinned", false),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        category = catName
                    )
                )
            }
            val msgArr = chatsObj.optJSONArray("messages") ?: JSONArray()
            val msgLimit = minOf(msgArr.length(), MAX_MESSAGES_COUNT)
            if (msgArr.length() > MAX_MESSAGES_COUNT) {
                warnings.add("Messages truncated to $MAX_MESSAGES_COUNT entries for safety.")
            }
            var orphanMessagesSkipped = 0
            for (i in 0 until msgLimit) {
                val obj = msgArr.optJSONObject(i) ?: continue
                val convId = obj.optString("conversationId").trim()
                if (convId.isEmpty() || convId !in validConvIds) {
                    orphanMessagesSkipped++
                    continue
                }
                val id = sanitizeId(obj.optString("id"))
                val roleRaw = obj.optString("role").uppercase()
                val role = if (roleRaw in VALID_ROLES) roleRaw else "USER"
                val content = obj.optString("content").take(MAX_CONTENT_LENGTH)
                val image = obj.optString("attachedImageBase64", "")
                    .takeIf { it.isNotBlank() && it.length <= MAX_IMAGE_BASE64_LENGTH }
                if (content.isBlank() && image == null) continue
                val statusRaw = obj.optString("status", "SENT").uppercase()
                val status = if (statusRaw in VALID_STATUSES) statusRaw else "SENT"
                val ts = obj.optLong("timestamp", now).coerceAtLeast(0L)
                messages.add(
                    ChatMessageEntity(
                        id = id,
                        conversationId = convId,
                        role = role,
                        content = content,
                        status = status,
                        timestamp = ts,
                        attachedImageBase64 = image
                    )
                )
            }
            if (orphanMessagesSkipped > 0) {
                warnings.add("Skipped $orphanMessagesSkipped orphaned chat message(s) without a parent conversation.")
            }
        }

        // 2. Settings (non-secret only)
        val settingsObj = json.optJSONObject("settings")
        val settings = if (settingsObj != null) {
            declaredCategories.add(BackupCategory.SETTINGS)
            BackupSettingsPayload(
                themeMode = if (settingsObj.optString("themeMode") == ThemeMode.LIGHT.name) ThemeMode.LIGHT.name else ThemeMode.DARK.name,
                languageCode = AppLanguage.fromCode(settingsObj.optString("languageCode")).code,
                responseStyle = ResponseStyle.fromName(settingsObj.optString("responseStyle")).name,
                persona = AiPersona.fromName(settingsObj.optString("persona")).name,
                customInstructions = settingsObj.optString("customInstructions").trim().take(600),
                markdownEnabled = settingsObj.optBoolean("markdownEnabled", true),
                showTimestamps = settingsObj.optBoolean("showTimestamps", true),
                sendOnEnter = settingsObj.optBoolean("sendOnEnter", true),
                voiceInputLanguageTag = VoiceInputLanguage.fromTag(settingsObj.optString("voiceInputLanguageTag")).localeTag,
                ttsVoicePreset = TtsVoicePreset.fromName(settingsObj.optString("ttsVoicePreset")).name,
                ttsSpeechRate = settingsObj.optDouble("ttsSpeechRate", 1.0).toFloat().coerceIn(0.5f, 2.0f),
                autoSpeakResponses = settingsObj.optBoolean("autoSpeakResponses", false),
                selectedTtsVoiceName = settingsObj.optString("selectedTtsVoiceName").trim().take(120),
                continuousVoiceConversation = settingsObj.optBoolean("continuousVoiceConversation", true),
                vadEnabled = settingsObj.optBoolean("vadEnabled", true),
                vadBargeInEnabled = settingsObj.optBoolean("vadBargeInEnabled", true),
                vadSensitivity = settingsObj.optDouble("vadSensitivity", 0.55).toFloat().coerceIn(0.2f, 0.9f),
                streamingVoicePlaybackEnabled = settingsObj.optBoolean("streamingVoicePlaybackEnabled", true),
                memoryEnabled = settingsObj.optBoolean("memoryEnabled", false),
                memoryRequireApproval = settingsObj.optBoolean("memoryRequireApproval", true),
                memoryCrossChatContextEnabled = settingsObj.optBoolean("memoryCrossChatContextEnabled", true),
                memoryEncryptAtRest = settingsObj.optBoolean("memoryEncryptAtRest", true),
                webSearchDefaultEnabled = settingsObj.optBoolean("webSearchDefaultEnabled", false),
                profileName = settingsObj.optString("profileName", "Guest Explorer").trim().take(48).ifBlank { "Guest Explorer" },
                profileBio = settingsObj.optString("profileBio").trim().take(240),
                analyticsEnabled = settingsObj.optBoolean("analyticsEnabled", true),
                notifMasterOptIn = settingsObj.optBoolean("notifMasterOptIn", false),
                notifRemindersOptIn = settingsObj.optBoolean("notifRemindersOptIn", false),
                notifStudySchedulesOptIn = settingsObj.optBoolean("notifStudySchedulesOptIn", false),
                notifTaskDeadlinesOptIn = settingsObj.optBoolean("notifTaskDeadlinesOptIn", false),
                notifResearchUpdatesOptIn = settingsObj.optBoolean("notifResearchUpdatesOptIn", false),
                notifCustomAiOptIn = settingsObj.optBoolean("notifCustomAiOptIn", false),
                notifQuietHoursEnabled = settingsObj.optBoolean("notifQuietHoursEnabled", false),
                notifQuietStartHour = settingsObj.optInt("notifQuietStartHour", 22).coerceIn(0, 23),
                notifQuietStartMinute = settingsObj.optInt("notifQuietStartMinute", 0).coerceIn(0, 59),
                notifQuietEndHour = settingsObj.optInt("notifQuietEndHour", 7).coerceIn(0, 23),
                notifQuietEndMinute = settingsObj.optInt("notifQuietEndMinute", 0).coerceIn(0, 59),
                notifQuietBehavior = QuietHoursBehavior.fromName(settingsObj.optString("notifQuietBehavior")).name,
                textScaleFactor = settingsObj.optDouble("textScaleFactor", 1.0).toFloat().coerceIn(0.85f, 1.50f),
                highContrastEnabled = settingsObj.optBoolean("highContrastEnabled", false),
                reducedMotionEnabled = settingsObj.optBoolean("reducedMotionEnabled", false)
            )
        } else {
            null
        }

        // 3. Notes
        val notes = mutableListOf<NoteEntity>()
        json.optJSONArray("notes")?.let { arr ->
            declaredCategories.add(BackupCategory.NOTES)
            for (i in 0 until minOf(arr.length(), MAX_RECORDS_PER_TABLE)) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim().take(120)
                val body = obj.optString("body").trim().take(MAX_CONTENT_LENGTH)
                if (title.isEmpty() && body.isEmpty()) continue
                notes.add(
                    NoteEntity(
                        id = sanitizeId(obj.optString("id")),
                        title = title.ifBlank { "Untitled Note" },
                        body = body,
                        category = obj.optString("category", "Personal").trim().ifBlank { "Personal" }.take(40),
                        isPinned = obj.optBoolean("isPinned", false),
                        updatedAt = obj.optLong("updatedAt", now).coerceAtLeast(0L)
                    )
                )
            }
        }

        // 4. Tasks & Planner Events
        val todos = mutableListOf<TodoItemEntity>()
        val plannerEvents = mutableListOf<PlannerEventEntity>()
        json.optJSONObject("tasks")?.let { tasksObj ->
            declaredCategories.add(BackupCategory.TASKS)
            val todosArr = tasksObj.optJSONArray("todos") ?: JSONArray()
            for (i in 0 until minOf(todosArr.length(), MAX_RECORDS_PER_TABLE)) {
                val obj = todosArr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim().take(160)
                if (title.isEmpty()) continue
                val due = if (obj.has("dueDateMillis") && !obj.isNull("dueDateMillis")) {
                    obj.optLong("dueDateMillis").takeIf { it > 0L }
                } else {
                    null
                }
                todos.add(
                    TodoItemEntity(
                        id = sanitizeId(obj.optString("id")),
                        title = title,
                        notes = obj.optString("notes").trim().take(600),
                        isCompleted = obj.optBoolean("isCompleted", false),
                        priority = TodoPriority.fromName(obj.optString("priority")).name,
                        dueDateMillis = due,
                        createdAt = obj.optLong("createdAt", now).coerceAtLeast(0L)
                    )
                )
            }
            val eventsArr = tasksObj.optJSONArray("plannerEvents") ?: JSONArray()
            for (i in 0 until minOf(eventsArr.length(), MAX_RECORDS_PER_TABLE)) {
                val obj = eventsArr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim().take(120)
                val dateKey = obj.optString("dateKey").trim().take(20)
                if (title.isEmpty() || dateKey.isEmpty()) continue
                plannerEvents.add(
                    PlannerEventEntity(
                        id = sanitizeId(obj.optString("id")),
                        title = title,
                        dateKey = dateKey,
                        startTime = obj.optString("startTime", "09:00").trim().take(16).ifBlank { "09:00" },
                        endTime = obj.optString("endTime", "10:00").trim().take(16).ifBlank { "10:00" },
                        notes = obj.optString("notes").trim().take(400),
                        createdAt = obj.optLong("createdAt", now).coerceAtLeast(0L)
                    )
                )
            }
        }

        // 5. Prompts
        val promptCollections = mutableListOf<PromptCollectionEntity>()
        val promptTemplates = mutableListOf<PromptTemplateEntity>()
        json.optJSONObject("prompts")?.let { promptsObj ->
            declaredCategories.add(BackupCategory.PROMPTS)
            val colArr = promptsObj.optJSONArray("collections") ?: JSONArray()
            for (i in 0 until minOf(colArr.length(), MAX_RECORDS_PER_TABLE)) {
                val obj = colArr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim().take(80)
                if (name.isEmpty()) continue
                val created = obj.optLong("createdAt", now).coerceAtLeast(0L)
                promptCollections.add(
                    PromptCollectionEntity(
                        id = sanitizeId(obj.optString("id")),
                        name = name,
                        description = obj.optString("description").trim().take(240),
                        accentHex = sanitizeHexColor(obj.optString("accentHex", "#06B6D4")),
                        isBuiltIn = obj.optBoolean("isBuiltIn", false),
                        createdAt = created,
                        updatedAt = obj.optLong("updatedAt", created).coerceAtLeast(created)
                    )
                )
            }
            val tplArr = promptsObj.optJSONArray("templates") ?: JSONArray()
            for (i in 0 until minOf(tplArr.length(), MAX_RECORDS_PER_TABLE)) {
                val obj = tplArr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim().take(120)
                val templateText = obj.optString("templateText").trim().take(MAX_CONTENT_LENGTH)
                if (title.isEmpty() || templateText.isEmpty()) continue
                val created = obj.optLong("createdAt", now).coerceAtLeast(0L)
                promptTemplates.add(
                    PromptTemplateEntity(
                        id = sanitizeId(obj.optString("id")),
                        title = title,
                        description = obj.optString("description").trim().take(320),
                        templateText = templateText,
                        category = obj.optString("category", "CUSTOM").trim().ifBlank { "CUSTOM" }.take(40),
                        collectionId = obj.optString("collectionId").trim().takeIf { it.isNotEmpty() }?.take(128),
                        recommendedToolId = obj.optString("recommendedToolId").trim().takeIf { it.isNotEmpty() }?.take(64),
                        tags = obj.optString("tags").trim().take(200),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        isCustom = obj.optBoolean("isCustom", true),
                        usageCount = obj.optInt("usageCount", 0).coerceAtLeast(0),
                        createdAt = created,
                        updatedAt = obj.optLong("updatedAt", created).coerceAtLeast(created)
                    )
                )
            }
        }

        // 6. Memories
        val memories = mutableListOf<BackedUpMemoryRecord>()
        json.optJSONArray("memories")?.let { memArr ->
            declaredCategories.add(BackupCategory.MEMORIES)
            for (i in 0 until minOf(memArr.length(), MAX_RECORDS_PER_TABLE)) {
                val obj = memArr.optJSONObject(i) ?: continue
                val content = obj.optString("content").trim().take(500)
                if (content.isEmpty()) continue
                val created = obj.optLong("createdAt", now).coerceAtLeast(0L)
                memories.add(
                    BackedUpMemoryRecord(
                        id = sanitizeId(obj.optString("id")),
                        content = content,
                        category = MemoryCategory.fromName(obj.optString("category")).name,
                        importance = MemoryImportance.fromName(obj.optString("importance")).name,
                        tags = obj.optString("tags").trim().take(160),
                        sourceConversationId = obj.optString("sourceConversationId").trim().takeIf { it.isNotEmpty() }?.take(128),
                        wasEncryptedAtRest = obj.optBoolean("wasEncryptedAtRest", true),
                        createdAt = created,
                        updatedAt = obj.optLong("updatedAt", created).coerceAtLeast(created),
                        lastAccessedAt = obj.optLong("lastAccessedAt", created).coerceAtLeast(created)
                    )
                )
            }
        }

        // 7. Workspace
        val workspaceFolders = mutableListOf<WorkspaceFolderEntity>()
        val workspaceItems = mutableListOf<WorkspaceItemEntity>()
        json.optJSONObject("workspace")?.let { wsObj ->
            declaredCategories.add(BackupCategory.WORKSPACE)
            val foldersArr = wsObj.optJSONArray("folders") ?: JSONArray()
            for (i in 0 until minOf(foldersArr.length(), MAX_RECORDS_PER_TABLE)) {
                val obj = foldersArr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim().take(80)
                if (name.isEmpty()) continue
                val created = obj.optLong("createdAt", now).coerceAtLeast(0L)
                workspaceFolders.add(
                    WorkspaceFolderEntity(
                        id = sanitizeId(obj.optString("id")),
                        name = name,
                        description = obj.optString("description").trim().take(240),
                        accentHex = sanitizeHexColor(obj.optString("accentHex", "#38BDF8")),
                        createdAt = created,
                        updatedAt = obj.optLong("updatedAt", created).coerceAtLeast(created)
                    )
                )
            }
            val docsArr = wsObj.optJSONArray("documents") ?: JSONArray()
            for (i in 0 until minOf(docsArr.length(), MAX_RECORDS_PER_TABLE)) {
                val obj = docsArr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim().take(140)
                val content = obj.optString("content").take(MAX_CONTENT_LENGTH)
                if (title.isEmpty() && content.isBlank()) continue
                val created = obj.optLong("createdAt", now).coerceAtLeast(0L)
                val words = obj.optInt("wordCount", -1).takeIf { it >= 0 }
                    ?: content.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                val chars = obj.optInt("charCount", -1).takeIf { it >= 0 } ?: content.length
                workspaceItems.add(
                    WorkspaceItemEntity(
                        id = sanitizeId(obj.optString("id")),
                        folderId = obj.optString("folderId").trim().takeIf { it.isNotEmpty() }?.take(128),
                        title = title.ifBlank { "Restored Document" },
                        content = content,
                        itemType = obj.optString("itemType", "DOCUMENT").trim().ifBlank { "DOCUMENT" }.take(32),
                        languageOrTag = obj.optString("languageOrTag").trim().take(48),
                        isPinned = obj.optBoolean("isPinned", false),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        wordCount = words,
                        charCount = chars,
                        revisionCount = obj.optInt("revisionCount", 1).coerceAtLeast(1),
                        lastAiPrompt = obj.optString("lastAiPrompt").trim().take(400),
                        createdAt = created,
                        updatedAt = obj.optLong("updatedAt", created).coerceAtLeast(created)
                    )
                )
            }
        }

        if (declaredCategories.isEmpty()) {
            throw BackupException(
                BackupErrorCode.CORRUPTED_DATA,
                "Backup file contains no recognized Novexa data sections."
            )
        }

        val archive = ParsedBackupArchive(
            schemaVersion = schemaVersion,
            appName = appName,
            exportedAtMillis = exportedAt,
            includedCategories = declaredCategories,
            conversations = conversations,
            messages = messages,
            settings = settings,
            notes = notes,
            todos = todos,
            plannerEvents = plannerEvents,
            promptCollections = promptCollections,
            promptTemplates = promptTemplates,
            memories = memories,
            workspaceFolders = workspaceFolders,
            workspaceItems = workspaceItems,
            warnings = warnings
        )

        val counts = linkedMapOf<BackupCategory, Int>()
        if (BackupCategory.CHATS in declaredCategories) counts[BackupCategory.CHATS] = conversations.size
        if (BackupCategory.SETTINGS in declaredCategories && settings != null) counts[BackupCategory.SETTINGS] = 1
        if (BackupCategory.NOTES in declaredCategories) counts[BackupCategory.NOTES] = notes.size
        if (BackupCategory.TASKS in declaredCategories) counts[BackupCategory.TASKS] = todos.size + plannerEvents.size
        if (BackupCategory.PROMPTS in declaredCategories) counts[BackupCategory.PROMPTS] = promptTemplates.size
        if (BackupCategory.MEMORIES in declaredCategories) counts[BackupCategory.MEMORIES] = memories.size
        if (BackupCategory.WORKSPACE in declaredCategories) counts[BackupCategory.WORKSPACE] = workspaceItems.size

        val summary = BackupArchiveSummary(
            schemaVersion = schemaVersion,
            appName = appName,
            exportedAtMillis = exportedAt,
            isEncrypted = isEncrypted,
            fileSizeBytes = fileSizeBytes,
            availableCategories = counts.keys,
            categoryItemCounts = counts,
            messageCount = messages.size,
            plannerEventCount = plannerEvents.size,
            promptCollectionCount = promptCollections.size,
            workspaceFolderCount = workspaceFolders.size,
            warnings = warnings
        )
        return archive to summary
    }

    private fun sanitizeId(raw: String): String {
        val trimmed = raw.trim().take(128)
        return if (trimmed.isNotEmpty()) trimmed else UUID.randomUUID().toString()
    }

    private fun sanitizeHexColor(raw: String): String {
        val cleaned = raw.trim()
        return if (Regex("^#[0-9A-Fa-f]{6,8}$").matches(cleaned)) cleaned else "#06B6D4"
    }
}
