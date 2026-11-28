package com.pikaa.ai.data.backup

import androidx.room.withTransaction
import com.pikaa.ai.data.local.ChatMessageEntity
import com.pikaa.ai.data.local.ConversationEntity
import com.pikaa.ai.data.local.MemoryFactEntity
import com.pikaa.ai.data.local.NoteEntity
import com.pikaa.ai.data.local.PikaaDatabase
import com.pikaa.ai.data.local.PlannerEventEntity
import com.pikaa.ai.data.local.PromptCollectionEntity
import com.pikaa.ai.data.local.PromptTemplateEntity
import com.pikaa.ai.data.local.TodoItemEntity
import com.pikaa.ai.data.local.WorkspaceFolderEntity
import com.pikaa.ai.data.local.WorkspaceItemEntity
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.domain.model.BackupArchiveSummary
import com.pikaa.ai.domain.model.BackupCategory
import com.pikaa.ai.domain.model.BackupEncryptionMode
import com.pikaa.ai.domain.model.BackupErrorCode
import com.pikaa.ai.domain.model.BackupException
import com.pikaa.ai.domain.model.BackupExportSummary
import com.pikaa.ai.domain.model.BackupLocalInventory
import com.pikaa.ai.domain.model.BackupProgressState
import com.pikaa.ai.domain.model.BackupRestoreReport
import com.pikaa.ai.domain.model.CategoryRestoreStats
import com.pikaa.ai.domain.model.DuplicateHandlingPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LockedBackupEnvelope(
    val schemaVersion: Int,
    val appName: String,
    val exportedAtMillis: Long,
    val fileSizeBytes: Long,
    val checksumSha256: String,
    val categoriesHint: Set<BackupCategory>,
    val encryptedPayload: BackupCryptoEngine.EncryptedPayload
)

sealed class BackupInspectionResult {
    data class NeedsPassphrase(
        val lockedEnvelope: LockedBackupEnvelope
    ) : BackupInspectionResult()

    data class Ready(
        val archive: ParsedBackupArchive,
        val summary: BackupArchiveSummary
    ) : BackupInspectionResult()
}

/**
 * Complete user-controlled local backup & selective restore engine for Novexa.
 *
 * Security & privacy guarantees:
 * - Zero cloud uploads; operates strictly on user-selected streams via Android SAF.
 * - Authenticated AES-256-GCM encryption (PBKDF2-HMAC-SHA256) by default.
 * - Never exports API keys, auth tokens, or credentials.
 * - Automatically excludes encrypted-at-rest memories if user explicitly selects unencrypted JSON.
 * - Enforces 25 MB import ceiling, strict schema/checksum validation, atomic Room transactions,
 *   and dual-layer (ID + normalized content signature) duplicate prevention.
 */
class BackupRestoreManager(
    private val database: PikaaDatabase,
    private val preferencesRepository: UserPreferencesRepository,
    private val secretStore: EncryptedSecretStore,
    private val cryptoEngine: BackupCryptoEngine = BackupCryptoEngine()
) {
    private val dao get() = database.pikaaDao()

    fun evaluatePassphraseStrength(passphrase: String) =
        cryptoEngine.evaluatePassphraseStrength(passphrase)

    fun suggestedFileName(encryptionMode: BackupEncryptionMode): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return if (encryptionMode == BackupEncryptionMode.ENCRYPTED_AES_GCM) {
            "novexa_encrypted_backup_$stamp.novexa.json"
        } else {
            "novexa_backup_$stamp.json"
        }
    }

    suspend fun loadLocalInventory(): BackupLocalInventory = withContext(Dispatchers.IO) {
        val memories = dao.getAllMemoryFactsOnce()
        val encryptedCount = memories.count {
            it.isEncrypted || it.content.startsWith(EncryptedSecretStore.INLINE_CIPHER_PREFIX)
        }
        BackupLocalInventory(
            conversationCount = dao.countAllConversations(),
            messageCount = dao.countAllMessages(),
            notesCount = dao.countAllNotes(),
            tasksCount = dao.countAllTodos(),
            plannerEventsCount = dao.countAllPlannerEvents(),
            promptCollectionsCount = dao.getPromptCollectionsCount(),
            promptTemplatesCount = dao.getPromptTemplatesCount(),
            memoriesCount = memories.size,
            encryptedMemoriesCount = encryptedCount,
            workspaceFoldersCount = dao.countAllWorkspaceFolders(),
            workspaceDocumentsCount = dao.countAllWorkspaceItems()
        )
    }

    suspend fun exportBackupToStream(
        outputStream: OutputStream,
        fileName: String,
        selectedCategories: Set<BackupCategory>,
        encryptionMode: BackupEncryptionMode,
        passphrase: CharArray?,
        onProgress: (BackupProgressState) -> Unit = {}
    ): BackupExportSummary = withContext(Dispatchers.IO) {
        val (envelopeBytes, summary) = buildBackupEnvelopeBytes(
            fileName = fileName,
            selectedCategories = selectedCategories,
            encryptionMode = encryptionMode,
            passphrase = passphrase,
            onProgress = onProgress
        )
        onProgress(BackupProgressState("Saving backup file…", 0.90f, "Writing ${formatSize(envelopeBytes.size.toLong())}"))
        try {
            outputStream.write(envelopeBytes)
            outputStream.flush()
        } catch (err: IOException) {
            throw BackupException(BackupErrorCode.IO_ERROR, "Unable to write backup file to the chosen location.", err)
        }
        onProgress(BackupProgressState("Backup complete", 1.0f, "Saved safely on device"))
        summary
    }

    suspend fun buildBackupEnvelopeBytes(
        fileName: String,
        selectedCategories: Set<BackupCategory>,
        encryptionMode: BackupEncryptionMode,
        passphrase: CharArray?,
        onProgress: (BackupProgressState) -> Unit = {}
    ): Pair<ByteArray, BackupExportSummary> = withContext(Dispatchers.IO) {
        if (selectedCategories.isEmpty()) {
            throw BackupException(
                BackupErrorCode.EMPTY_SELECTION,
                "Select at least one category to back up."
            )
        }
        if (encryptionMode == BackupEncryptionMode.ENCRYPTED_AES_GCM &&
            (passphrase == null || passphrase.size < BackupCryptoEngine.MIN_PASSPHRASE_LENGTH)
        ) {
            throw BackupException(
                BackupErrorCode.PASSPHRASE_REQUIRED,
                "Enter a passphrase of at least ${BackupCryptoEngine.MIN_PASSPHRASE_LENGTH} characters for encrypted backup."
            )
        }

        val now = System.currentTimeMillis()
        val warnings = mutableListOf<String>()
        val exportedCounts = linkedMapOf<BackupCategory, Int>()

        onProgress(BackupProgressState("Reading local data…", 0.12f, "Collecting selected categories"))

        val conversations = if (BackupCategory.CHATS in selectedCategories) {
            dao.getAllConversationsOnce()
        } else {
            emptyList()
        }
        val messages = if (BackupCategory.CHATS in selectedCategories) {
            dao.getAllMessagesOnce()
        } else {
            emptyList()
        }
        if (BackupCategory.CHATS in selectedCategories) {
            exportedCounts[BackupCategory.CHATS] = conversations.size
        }

        onProgress(BackupProgressState("Reading preferences & notes…", 0.28f))
        val settings = if (BackupCategory.SETTINGS in selectedCategories) {
            exportedCounts[BackupCategory.SETTINGS] = 1
            preferencesRepository.exportBackupSettings()
        } else {
            null
        }

        val notes = if (BackupCategory.NOTES in selectedCategories) {
            dao.getAllNotesOnce().also { exportedCounts[BackupCategory.NOTES] = it.size }
        } else {
            emptyList()
        }

        onProgress(BackupProgressState("Reading tasks & prompts…", 0.44f))
        val todos = if (BackupCategory.TASKS in selectedCategories) {
            dao.getAllTodosOnce()
        } else {
            emptyList()
        }
        val plannerEvents = if (BackupCategory.TASKS in selectedCategories) {
            dao.getAllPlannerEventsOnce()
        } else {
            emptyList()
        }
        if (BackupCategory.TASKS in selectedCategories) {
            exportedCounts[BackupCategory.TASKS] = todos.size + plannerEvents.size
        }

        val promptCollections = if (BackupCategory.PROMPTS in selectedCategories) {
            dao.getAllPromptCollectionsOnce()
        } else {
            emptyList()
        }
        val promptTemplates = if (BackupCategory.PROMPTS in selectedCategories) {
            dao.getAllPromptTemplatesOnce()
        } else {
            emptyList()
        }
        if (BackupCategory.PROMPTS in selectedCategories) {
            exportedCounts[BackupCategory.PROMPTS] = promptTemplates.size
        }

        onProgress(BackupProgressState("Preparing memories & workspace…", 0.60f))
        val memories = if (BackupCategory.MEMORIES in selectedCategories) {
            val rawMemories = dao.getAllMemoryFactsOnce()
            var skippedEncryptedInPlain = 0
            val portable = rawMemories.mapNotNull { entity ->
                val isEnc = entity.isEncrypted || entity.content.startsWith(EncryptedSecretStore.INLINE_CIPHER_PREFIX)
                if (isEnc && encryptionMode == BackupEncryptionMode.STANDARD_JSON) {
                    skippedEncryptedInPlain++
                    return@mapNotNull null
                }
                val decrypted = secretStore.decryptInlineValue(entity.content).ifBlank {
                    if (isEnc) "" else entity.content
                }.trim()
                if (decrypted.isEmpty()) return@mapNotNull null
                BackedUpMemoryRecord(
                    id = entity.id,
                    content = decrypted,
                    category = entity.category,
                    importance = entity.importance,
                    tags = entity.tags,
                    sourceConversationId = entity.sourceConversationId,
                    wasEncryptedAtRest = isEnc,
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt,
                    lastAccessedAt = entity.lastAccessedAt
                )
            }
            if (skippedEncryptedInPlain > 0) {
                warnings.add(
                    "Excluded $skippedEncryptedInPlain encrypted memory fact(s) from unencrypted JSON export to protect privacy. Use AES-256 encrypted export to include them."
                )
            }
            exportedCounts[BackupCategory.MEMORIES] = portable.size
            portable
        } else {
            emptyList()
        }

        val workspaceFolders = if (BackupCategory.WORKSPACE in selectedCategories) {
            dao.getWorkspaceFoldersOnce()
        } else {
            emptyList()
        }
        val workspaceItems = if (BackupCategory.WORKSPACE in selectedCategories) {
            dao.getAllWorkspaceItemsOnce()
        } else {
            emptyList()
        }
        if (BackupCategory.WORKSPACE in selectedCategories) {
            exportedCounts[BackupCategory.WORKSPACE] = workspaceItems.size
        }

        val archive = ParsedBackupArchive(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            appName = APP_NAME,
            exportedAtMillis = now,
            includedCategories = selectedCategories,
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

        onProgress(BackupProgressState("Computing integrity checksum…", 0.72f))
        val payloadBytes = BackupPayloadSerializer.serialize(archive)
        val checksumSha256 = cryptoEngine.sha256Hex(payloadBytes)

        val envelopeJson = JSONObject().apply {
            put("format", BACKUP_FORMAT_ID)
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("app", APP_NAME)
            put("exportedAtMillis", now)
            put("encrypted", encryptionMode == BackupEncryptionMode.ENCRYPTED_AES_GCM)
            put("checksumSha256", checksumSha256)
            put("categories", JSONArray().apply {
                selectedCategories.forEach { put(it.key) }
            })
            if (encryptionMode == BackupEncryptionMode.ENCRYPTED_AES_GCM) {
                onProgress(BackupProgressState("Encrypting with AES-256-GCM…", 0.82f, "Deriving key with PBKDF2-SHA256"))
                val enc = cryptoEngine.encrypt(payloadBytes, passphrase!!)
                put("crypto", JSONObject().apply {
                    put("algorithm", enc.algorithm)
                    put("kdf", enc.kdf)
                    put("iterations", enc.iterations)
                    put("saltB64", enc.saltBase64)
                    put("ivB64", enc.ivBase64)
                })
                put("ciphertextB64", enc.ciphertextBase64)
            } else {
                put("payload", JSONObject(String(payloadBytes, Charsets.UTF_8)))
            }
        }

        val envelopeBytes = envelopeJson.toString(2).toByteArray(Charsets.UTF_8)
        val summary = BackupExportSummary(
            fileName = fileName,
            isEncrypted = encryptionMode == BackupEncryptionMode.ENCRYPTED_AES_GCM,
            bytesWritten = envelopeBytes.size.toLong(),
            exportedAtMillis = now,
            exportedCounts = exportedCounts,
            warnings = warnings,
            checksumShort = checksumSha256.take(12)
        )
        envelopeBytes to summary
    }

    suspend fun inspectBackupStream(
        inputStream: InputStream,
        onProgress: (BackupProgressState) -> Unit = {}
    ): BackupInspectionResult = withContext(Dispatchers.IO) {
        onProgress(BackupProgressState("Reading backup file…", 0.20f))
        val rawBytes = readBoundedBytes(inputStream, MAX_BACKUP_BYTES)
        inspectBackupBytes(rawBytes, onProgress)
    }

    suspend fun inspectBackupBytes(
        rawBytes: ByteArray,
        onProgress: (BackupProgressState) -> Unit = {}
    ): BackupInspectionResult = withContext(Dispatchers.IO) {
        if (rawBytes.isEmpty()) {
            throw BackupException(BackupErrorCode.INVALID_FORMAT, "Selected backup file is empty.")
        }
        if (rawBytes.size > MAX_BACKUP_BYTES) {
            throw BackupException(
                BackupErrorCode.FILE_TOO_LARGE,
                "Backup file exceeds the ${MAX_BACKUP_BYTES / (1024 * 1024)} MB safety limit."
            )
        }

        onProgress(BackupProgressState("Validating backup structure…", 0.45f))
        val envelope = try {
            JSONObject(String(rawBytes, Charsets.UTF_8))
        } catch (err: JSONException) {
            throw BackupException(
                BackupErrorCode.INVALID_FORMAT,
                "Selected file is not a valid Novexa backup JSON archive.",
                err
            )
        }

        val format = envelope.optString("format").trim()
        if (format != BACKUP_FORMAT_ID) {
            throw BackupException(
                BackupErrorCode.INVALID_FORMAT,
                "Unrecognized backup format. Please choose a Novexa backup file."
            )
        }

        val schemaVersion = envelope.optInt("schemaVersion", -1)
        if (schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            throw BackupException(
                BackupErrorCode.UNSUPPORTED_VERSION,
                "This backup uses schema version $schemaVersion, which is not supported by this version of Novexa."
            )
        }

        val appName = envelope.optString("app", APP_NAME).trim().ifBlank { APP_NAME }.take(40)
        val exportedAt = envelope.optLong("exportedAtMillis", 0L).coerceAtLeast(0L)
        val checksum = envelope.optString("checksumSha256").trim()
        if (checksum.length != 64) {
            throw BackupException(
                BackupErrorCode.CORRUPTED_DATA,
                "Backup file is missing a valid SHA-256 integrity checksum."
            )
        }

        val categoriesHint = mutableSetOf<BackupCategory>()
        envelope.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                BackupCategory.fromKey(arr.optString(i))?.let { categoriesHint.add(it) }
            }
        }

        val isEncrypted = envelope.optBoolean("encrypted", false)
        if (isEncrypted) {
            val cryptoObj = envelope.optJSONObject("crypto")
                ?: throw BackupException(BackupErrorCode.CORRUPTED_DATA, "Missing encryption metadata in backup.")
            val encPayload = BackupCryptoEngine.EncryptedPayload(
                algorithm = cryptoObj.optString("algorithm"),
                kdf = cryptoObj.optString("kdf"),
                iterations = cryptoObj.optInt("iterations", 0),
                saltBase64 = cryptoObj.optString("saltB64"),
                ivBase64 = cryptoObj.optString("ivB64"),
                ciphertextBase64 = envelope.optString("ciphertextB64")
            )
            onProgress(BackupProgressState("Encrypted backup detected", 1.0f, "Passphrase required to unlock"))
            return@withContext BackupInspectionResult.NeedsPassphrase(
                LockedBackupEnvelope(
                    schemaVersion = schemaVersion,
                    appName = appName,
                    exportedAtMillis = exportedAt,
                    fileSizeBytes = rawBytes.size.toLong(),
                    checksumSha256 = checksum,
                    categoriesHint = categoriesHint,
                    encryptedPayload = encPayload
                )
            )
        }

        val payloadObj = envelope.optJSONObject("payload")
            ?: throw BackupException(BackupErrorCode.CORRUPTED_DATA, "Backup file is missing payload content.")
        val payloadBytes = payloadObj.toString().toByteArray(Charsets.UTF_8)

        onProgress(BackupProgressState("Verifying SHA-256 checksum…", 0.72f))
        val actualChecksum = cryptoEngine.sha256Hex(payloadBytes)
        if (!cryptoEngine.constantTimeEqualsHex(checksum, actualChecksum)) {
            throw BackupException(
                BackupErrorCode.CHECKSUM_MISMATCH,
                "Integrity verification failed. This backup file may have been modified or corrupted."
            )
        }

        onProgress(BackupProgressState("Analyzing backup contents…", 0.90f))
        val (archive, summary) = BackupPayloadSerializer.parseAndValidate(
            payloadBytes = payloadBytes,
            isEncrypted = false,
            fileSizeBytes = rawBytes.size.toLong(),
            envelopeExportedAtMillis = exportedAt,
            envelopeAppName = appName
        )
        onProgress(BackupProgressState("Backup verified", 1.0f))
        BackupInspectionResult.Ready(archive, summary)
    }

    suspend fun unlockEncryptedBackup(
        locked: LockedBackupEnvelope,
        passphrase: CharArray,
        onProgress: (BackupProgressState) -> Unit = {}
    ): BackupInspectionResult.Ready = withContext(Dispatchers.IO) {
        onProgress(BackupProgressState("Decrypting AES-256-GCM backup…", 0.35f, "Verifying authentication tag"))
        val decryptedBytes = cryptoEngine.decrypt(locked.encryptedPayload, passphrase)

        onProgress(BackupProgressState("Verifying SHA-256 integrity…", 0.68f))
        val actualChecksum = cryptoEngine.sha256Hex(decryptedBytes)
        if (!cryptoEngine.constantTimeEqualsHex(locked.checksumSha256, actualChecksum)) {
            throw BackupException(
                BackupErrorCode.CHECKSUM_MISMATCH,
                "Decrypted payload failed SHA-256 checksum verification."
            )
        }

        onProgress(BackupProgressState("Validating backup records…", 0.88f))
        val (archive, summary) = BackupPayloadSerializer.parseAndValidate(
            payloadBytes = decryptedBytes,
            isEncrypted = true,
            fileSizeBytes = locked.fileSizeBytes,
            envelopeExportedAtMillis = locked.exportedAtMillis,
            envelopeAppName = locked.appName
        )
        onProgress(BackupProgressState("Backup unlocked & verified", 1.0f))
        BackupInspectionResult.Ready(archive, summary)
    }

    suspend fun restoreSelectedCategories(
        archive: ParsedBackupArchive,
        selectedCategories: Set<BackupCategory>,
        duplicatePolicy: DuplicateHandlingPolicy = DuplicateHandlingPolicy.SKIP_DUPLICATES,
        onProgress: (BackupProgressState) -> Unit = {}
    ): BackupRestoreReport = withContext(Dispatchers.IO) {
        val effectiveCategories = selectedCategories.intersect(archive.includedCategories)
        if (effectiveCategories.isEmpty()) {
            throw BackupException(
                BackupErrorCode.EMPTY_SELECTION,
                "Select at least one available category to restore."
            )
        }

        val stats = linkedMapOf<BackupCategory, CategoryRestoreStats>()
        val warnings = archive.warnings.toMutableList()
        var settingsApplied = false

        // Apply settings first if selected so memoryEncryptAtRest preference is up to date
        if (BackupCategory.SETTINGS in effectiveCategories && archive.settings != null) {
            onProgress(BackupProgressState("Restoring app settings…", 0.12f, "API keys & auth remain untouched"))
            preferencesRepository.restoreBackupSettings(archive.settings)
            settingsApplied = true
            stats[BackupCategory.SETTINGS] = CategoryRestoreStats(restored = 1)
        }

        val encryptMemoriesAtRest = preferencesRepository.preferencesFlow.first().memoryEncryptAtRest

        database.withTransaction {
            if (BackupCategory.CHATS in effectiveCategories) {
                onProgress(BackupProgressState("Restoring chats & messages…", 0.28f))
                stats[BackupCategory.CHATS] = restoreChats(archive.conversations, archive.messages, duplicatePolicy)
            }

            if (BackupCategory.NOTES in effectiveCategories) {
                onProgress(BackupProgressState("Restoring notes…", 0.44f))
                stats[BackupCategory.NOTES] = restoreNotes(archive.notes, duplicatePolicy)
            }

            if (BackupCategory.TASKS in effectiveCategories) {
                onProgress(BackupProgressState("Restoring tasks & schedule…", 0.58f))
                stats[BackupCategory.TASKS] = restoreTasksAndSchedule(
                    archive.todos,
                    archive.plannerEvents,
                    duplicatePolicy
                )
            }

            if (BackupCategory.PROMPTS in effectiveCategories) {
                onProgress(BackupProgressState("Restoring Prompt Studio…", 0.72f))
                stats[BackupCategory.PROMPTS] = restorePrompts(
                    archive.promptCollections,
                    archive.promptTemplates,
                    duplicatePolicy
                )
            }

            if (BackupCategory.MEMORIES in effectiveCategories) {
                onProgress(BackupProgressState("Restoring personal memories…", 0.84f))
                stats[BackupCategory.MEMORIES] = restoreMemories(
                    archive.memories,
                    duplicatePolicy,
                    encryptMemoriesAtRest
                )
            }

            if (BackupCategory.WORKSPACE in effectiveCategories) {
                onProgress(BackupProgressState("Restoring Workspace documents…", 0.94f))
                stats[BackupCategory.WORKSPACE] = restoreWorkspace(
                    archive.workspaceFolders,
                    archive.workspaceItems,
                    duplicatePolicy
                )
            }
        }

        onProgress(BackupProgressState("Restore complete", 1.0f))
        BackupRestoreReport(
            restoredAtMillis = System.currentTimeMillis(),
            perCategory = stats,
            settingsApplied = settingsApplied,
            warnings = warnings
        )
    }

    private suspend fun restoreChats(
        incomingConvs: List<ConversationEntity>,
        incomingMsgs: List<ChatMessageEntity>,
        policy: DuplicateHandlingPolicy
    ): CategoryRestoreStats {
        val existingConvs = dao.getAllConversationsOnce()
        val existingById = existingConvs.associateBy { it.id }.toMutableMap()
        val existingBySig = existingConvs.associateBy { convSignature(it) }.toMutableMap()
        val existingMsgs = dao.getAllMessagesOnce()
        val existingMsgIds = existingMsgs.map { it.id }.toMutableSet()
        val existingMsgSigs = existingMsgs.map { msgSignature(it.conversationId, it) }.toMutableSet()

        val convIdRemap = mutableMapOf<String, String>()
        val touchedConvIds = mutableSetOf<String>()
        var restored = 0
        var updated = 0
        var skipped = 0

        for (conv in incomingConvs) {
            val matchById = existingById[conv.id]
            val matchBySig = existingBySig[convSignature(conv)]
            when {
                matchById != null -> {
                    convIdRemap[conv.id] = matchById.id
                    if (policy == DuplicateHandlingPolicy.UPDATE_MATCHING && conv.updatedAt > matchById.updatedAt) {
                        dao.upsertConversation(conv)
                        existingById[conv.id] = conv
                        touchedConvIds.add(conv.id)
                        updated++
                    } else {
                        skipped++
                    }
                }
                matchBySig != null -> {
                    convIdRemap[conv.id] = matchBySig.id
                    skipped++
                }
                else -> {
                    dao.upsertConversation(conv)
                    existingById[conv.id] = conv
                    existingBySig[convSignature(conv)] = conv
                    convIdRemap[conv.id] = conv.id
                    touchedConvIds.add(conv.id)
                    restored++
                }
            }
        }

        for (msg in incomingMsgs) {
            val targetConvId = convIdRemap[msg.conversationId] ?: continue
            val mappedMsg = if (targetConvId == msg.conversationId) msg else msg.copy(conversationId = targetConvId)
            val sig = msgSignature(targetConvId, mappedMsg)
            if (mappedMsg.id in existingMsgIds || sig in existingMsgSigs) {
                continue
            }
            dao.upsertMessage(mappedMsg)
            existingMsgIds.add(mappedMsg.id)
            existingMsgSigs.add(sig)
            touchedConvIds.add(targetConvId)
        }

        // Reconcile conversation messageCount so UI counts are 100% accurate
        for (convId in touchedConvIds) {
            val count = dao.countMessages(convId)
            val existing = existingById[convId] ?: continue
            if (existing.messageCount != count) {
                dao.updateConversationMeta(
                    conversationId = convId,
                    previewText = existing.previewText,
                    updatedAt = existing.updatedAt,
                    messageCount = count
                )
            }
        }

        return CategoryRestoreStats(restored = restored, updated = updated, skippedDuplicates = skipped)
    }

    private suspend fun restoreNotes(
        incoming: List<NoteEntity>,
        policy: DuplicateHandlingPolicy
    ): CategoryRestoreStats {
        val existing = dao.getAllNotesOnce()
        val byId = existing.associateBy { it.id }.toMutableMap()
        val sigs = existing.map { noteSignature(it) }.toMutableSet()
        var restored = 0
        var updated = 0
        var skipped = 0

        for (note in incoming) {
            val sig = noteSignature(note)
            val existingById = byId[note.id]
            when {
                existingById != null -> {
                    if (policy == DuplicateHandlingPolicy.UPDATE_MATCHING &&
                        note.updatedAt > existingById.updatedAt &&
                        noteSignature(existingById) != sig
                    ) {
                        dao.upsertNote(note)
                        byId[note.id] = note
                        sigs.add(sig)
                        updated++
                    } else {
                        skipped++
                    }
                }
                sig in sigs -> skipped++
                else -> {
                    dao.upsertNote(note)
                    byId[note.id] = note
                    sigs.add(sig)
                    restored++
                }
            }
        }
        return CategoryRestoreStats(restored = restored, updated = updated, skippedDuplicates = skipped)
    }

    private suspend fun restoreTasksAndSchedule(
        incomingTodos: List<TodoItemEntity>,
        incomingEvents: List<PlannerEventEntity>,
        policy: DuplicateHandlingPolicy
    ): CategoryRestoreStats {
        val existingTodos = dao.getAllTodosOnce()
        val todoById = existingTodos.associateBy { it.id }.toMutableMap()
        val todoSigs = existingTodos.map { todoSignature(it) }.toMutableSet()

        val existingEvents = dao.getAllPlannerEventsOnce()
        val eventById = existingEvents.associateBy { it.id }.toMutableMap()
        val eventSigs = existingEvents.map { eventSignature(it) }.toMutableSet()

        var restored = 0
        var updated = 0
        var skipped = 0

        for (todo in incomingTodos) {
            val sig = todoSignature(todo)
            val match = todoById[todo.id]
            when {
                match != null -> {
                    if (policy == DuplicateHandlingPolicy.UPDATE_MATCHING && match != todo) {
                        dao.upsertTodo(todo)
                        todoById[todo.id] = todo
                        todoSigs.add(sig)
                        updated++
                    } else {
                        skipped++
                    }
                }
                sig in todoSigs -> skipped++
                else -> {
                    dao.upsertTodo(todo)
                    todoById[todo.id] = todo
                    todoSigs.add(sig)
                    restored++
                }
            }
        }

        for (event in incomingEvents) {
            val sig = eventSignature(event)
            val match = eventById[event.id]
            when {
                match != null -> {
                    if (policy == DuplicateHandlingPolicy.UPDATE_MATCHING && match != event) {
                        dao.upsertPlannerEvent(event)
                        eventById[event.id] = event
                        eventSigs.add(sig)
                        updated++
                    } else {
                        skipped++
                    }
                }
                sig in eventSigs -> skipped++
                else -> {
                    dao.upsertPlannerEvent(event)
                    eventById[event.id] = event
                    eventSigs.add(sig)
                    restored++
                }
            }
        }

        return CategoryRestoreStats(restored = restored, updated = updated, skippedDuplicates = skipped)
    }

    private suspend fun restorePrompts(
        incomingCollections: List<PromptCollectionEntity>,
        incomingTemplates: List<PromptTemplateEntity>,
        policy: DuplicateHandlingPolicy
    ): CategoryRestoreStats {
        val existingCols = dao.getAllPromptCollectionsOnce()
        val colById = existingCols.associateBy { it.id }.toMutableMap()
        val colByName = existingCols.associateBy { normalize(it.name) }.toMutableMap()
        val colIdRemap = mutableMapOf<String, String>()

        for (col in incomingCollections) {
            val normName = normalize(col.name)
            val matchById = colById[col.id]
            val matchByName = colByName[normName]
            when {
                matchById != null -> {
                    colIdRemap[col.id] = matchById.id
                    if (policy == DuplicateHandlingPolicy.UPDATE_MATCHING && col.updatedAt > matchById.updatedAt) {
                        dao.upsertPromptCollection(col)
                        colById[col.id] = col
                    }
                }
                matchByName != null -> {
                    colIdRemap[col.id] = matchByName.id
                }
                else -> {
                    dao.upsertPromptCollection(col)
                    colById[col.id] = col
                    colByName[normName] = col
                    colIdRemap[col.id] = col.id
                }
            }
        }

        val existingTemplates = dao.getAllPromptTemplatesOnce()
        val tplById = existingTemplates.associateBy { it.id }.toMutableMap()
        val tplSigs = existingTemplates.map { promptSignature(it) }.toMutableSet()

        var restored = 0
        var updated = 0
        var skipped = 0

        for (rawTpl in incomingTemplates) {
            val mappedColId = rawTpl.collectionId?.let { colIdRemap[it] ?: if (it in colById) it else null }
            val tpl = rawTpl.copy(collectionId = mappedColId)
            val sig = promptSignature(tpl)
            val match = tplById[tpl.id]
            when {
                match != null -> {
                    if (policy == DuplicateHandlingPolicy.UPDATE_MATCHING &&
                        tpl.updatedAt > match.updatedAt &&
                        promptSignature(match) != sig
                    ) {
                        dao.upsertPromptTemplate(tpl)
                        tplById[tpl.id] = tpl
                        tplSigs.add(sig)
                        updated++
                    } else {
                        skipped++
                    }
                }
                sig in tplSigs -> skipped++
                else -> {
                    dao.upsertPromptTemplate(tpl)
                    tplById[tpl.id] = tpl
                    tplSigs.add(sig)
                    restored++
                }
            }
        }

        return CategoryRestoreStats(restored = restored, updated = updated, skippedDuplicates = skipped)
    }

    private suspend fun restoreMemories(
        incoming: List<BackedUpMemoryRecord>,
        policy: DuplicateHandlingPolicy,
        encryptAtRest: Boolean
    ): CategoryRestoreStats {
        val existingEntities = dao.getAllMemoryFactsOnce()
        val byId = existingEntities.associateBy { it.id }.toMutableMap()
        val plainSigs = existingEntities.map { entity ->
            val decrypted = secretStore.decryptInlineValue(entity.content).ifBlank { entity.content }
            normalize(decrypted)
        }.toMutableSet()

        var restored = 0
        var updated = 0
        var skipped = 0

        for (record in incoming) {
            val normContent = normalize(record.content)
            if (normContent.isEmpty()) continue

            val shouldEncrypt = encryptAtRest || record.wasEncryptedAtRest
            val encryptedPayload = if (shouldEncrypt) secretStore.encryptInlineValue(record.content) else null
            val storedContent = encryptedPayload ?: record.content
            val isEncryptedFlag = encryptedPayload != null &&
                encryptedPayload.startsWith(EncryptedSecretStore.INLINE_CIPHER_PREFIX)

            val entity = MemoryFactEntity(
                id = record.id,
                content = storedContent,
                category = record.category,
                importance = record.importance,
                tags = record.tags,
                sourceConversationId = record.sourceConversationId,
                isEncrypted = isEncryptedFlag,
                createdAt = record.createdAt,
                updatedAt = record.updatedAt,
                lastAccessedAt = record.lastAccessedAt
            )

            val match = byId[record.id]
            when {
                match != null -> {
                    val existingPlain = normalize(secretStore.decryptInlineValue(match.content).ifBlank { match.content })
                    if (policy == DuplicateHandlingPolicy.UPDATE_MATCHING &&
                        record.updatedAt > match.updatedAt &&
                        existingPlain != normContent
                    ) {
                        dao.upsertMemoryFact(entity)
                        byId[record.id] = entity
                        plainSigs.add(normContent)
                        updated++
                    } else {
                        skipped++
                    }
                }
                normContent in plainSigs -> skipped++
                else -> {
                    dao.upsertMemoryFact(entity)
                    byId[record.id] = entity
                    plainSigs.add(normContent)
                    restored++
                }
            }
        }

        return CategoryRestoreStats(restored = restored, updated = updated, skippedDuplicates = skipped)
    }

    private suspend fun restoreWorkspace(
        incomingFolders: List<WorkspaceFolderEntity>,
        incomingItems: List<WorkspaceItemEntity>,
        policy: DuplicateHandlingPolicy
    ): CategoryRestoreStats {
        val existingFolders = dao.getWorkspaceFoldersOnce()
        val folderById = existingFolders.associateBy { it.id }.toMutableMap()
        val folderByName = existingFolders.associateBy { normalize(it.name) }.toMutableMap()
        val folderIdRemap = mutableMapOf<String, String>()

        for (folder in incomingFolders) {
            val normName = normalize(folder.name)
            val matchById = folderById[folder.id]
            val matchByName = folderByName[normName]
            when {
                matchById != null -> {
                    folderIdRemap[folder.id] = matchById.id
                    if (policy == DuplicateHandlingPolicy.UPDATE_MATCHING && folder.updatedAt > matchById.updatedAt) {
                        dao.upsertWorkspaceFolder(folder)
                        folderById[folder.id] = folder
                    }
                }
                matchByName != null -> {
                    folderIdRemap[folder.id] = matchByName.id
                }
                else -> {
                    dao.upsertWorkspaceFolder(folder)
                    folderById[folder.id] = folder
                    folderByName[normName] = folder
                    folderIdRemap[folder.id] = folder.id
                }
            }
        }

        val existingItems = dao.getAllWorkspaceItemsOnce()
        val itemById = existingItems.associateBy { it.id }.toMutableMap()
        val itemSigs = existingItems.map { workspaceSignature(it) }.toMutableSet()

        var restored = 0
        var updated = 0
        var skipped = 0

        for (rawItem in incomingItems) {
            val mappedFolderId = rawItem.folderId?.let { folderIdRemap[it] ?: if (it in folderById) it else null }
            val item = rawItem.copy(folderId = mappedFolderId)
            val sig = workspaceSignature(item)
            val match = itemById[item.id]
            when {
                match != null -> {
                    if (policy == DuplicateHandlingPolicy.UPDATE_MATCHING &&
                        item.updatedAt > match.updatedAt &&
                        workspaceSignature(match) != sig
                    ) {
                        dao.upsertWorkspaceItem(item)
                        itemById[item.id] = item
                        itemSigs.add(sig)
                        updated++
                    } else {
                        skipped++
                    }
                }
                sig in itemSigs -> skipped++
                else -> {
                    dao.upsertWorkspaceItem(item)
                    itemById[item.id] = item
                    itemSigs.add(sig)
                    restored++
                }
            }
        }

        return CategoryRestoreStats(restored = restored, updated = updated, skippedDuplicates = skipped)
    }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        try {
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    throw BackupException(
                        BackupErrorCode.FILE_TOO_LARGE,
                        "Backup file exceeds the ${maxBytes / (1024 * 1024)} MB safety limit."
                    )
                }
                out.write(buffer, 0, read)
            }
        } catch (err: BackupException) {
            throw err
        } catch (err: IOException) {
            throw BackupException(BackupErrorCode.IO_ERROR, "Unable to read the selected backup file.", err)
        }
        return out.toByteArray()
    }

    private fun convSignature(c: ConversationEntity): String =
        "${normalize(c.title)}|${c.createdAt}|${normalize(c.previewText.take(80))}"

    private fun msgSignature(convId: String, m: ChatMessageEntity): String =
        "$convId|${m.role}|${m.timestamp}|${normalize(m.content.take(240))}"

    private fun noteSignature(n: NoteEntity): String =
        "${normalize(n.title)}|${normalize(n.body)}|${normalize(n.category)}"

    private fun todoSignature(t: TodoItemEntity): String =
        "${normalize(t.title)}|${normalize(t.notes)}|${t.dueDateMillis ?: 0L}"

    private fun eventSignature(e: PlannerEventEntity): String =
        "${normalize(e.title)}|${e.dateKey}|${e.startTime}|${e.endTime}"

    private fun promptSignature(p: PromptTemplateEntity): String =
        "${normalize(p.title)}|${normalize(p.templateText)}"

    private fun workspaceSignature(w: WorkspaceItemEntity): String =
        "${normalize(w.title)}|${normalize(w.content)}|${normalize(w.itemType)}"

    private fun normalize(value: String): String =
        value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    companion object {
        const val APP_NAME = "Novexa"
        const val BACKUP_FORMAT_ID = "novexa_backup"
        const val CURRENT_SCHEMA_VERSION = 1
        const val MAX_BACKUP_BYTES = 25 * 1024 * 1024
    }
}
