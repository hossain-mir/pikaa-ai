package com.pikaa.ai

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pikaa.ai.data.backup.BackupCryptoEngine
import com.pikaa.ai.data.backup.BackupInspectionResult
import com.pikaa.ai.data.backup.BackupRestoreManager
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
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.BackupCategory
import com.pikaa.ai.domain.model.BackupEncryptionMode
import com.pikaa.ai.domain.model.BackupErrorCode
import com.pikaa.ai.domain.model.BackupException
import com.pikaa.ai.domain.model.DuplicateHandlingPolicy
import com.pikaa.ai.domain.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupRestoreTest {

    private lateinit var context: Context
    private lateinit var db: PikaaDatabase
    private lateinit var secretStore: EncryptedSecretStore
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var manager: BackupRestoreManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PikaaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        secretStore = EncryptedSecretStore(context)
        prefsRepo = UserPreferencesRepository(context, secretStore)
        manager = BackupRestoreManager(
            database = db,
            preferencesRepository = prefsRepo,
            secretStore = secretStore,
            cryptoEngine = BackupCryptoEngine()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun seedSampleData() {
        val dao = db.pikaaDao()
        val now = 1_730_000_000_000L

        // 1. Chats
        dao.upsertConversation(
            ConversationEntity(
                id = "conv-1",
                title = "Architecture Review",
                previewText = "Let's review the backup encryption design.",
                createdAt = now - 5_000L,
                updatedAt = now,
                messageCount = 2,
                isPinned = true,
                isFavorite = true,
                category = "CODING"
            )
        )
        dao.upsertMessage(
            ChatMessageEntity(
                id = "msg-1",
                conversationId = "conv-1",
                role = "USER",
                content = "How should we encrypt local backups?",
                status = "SENT",
                timestamp = now - 4_000L
            )
        )
        dao.upsertMessage(
            ChatMessageEntity(
                id = "msg-2",
                conversationId = "conv-1",
                role = "ASSISTANT",
                content = "Use AES-256-GCM with PBKDF2-HMAC-SHA256 key derivation.",
                status = "SENT",
                timestamp = now - 3_000L
            )
        )

        // 2. Settings (plus a synthetic secret key that must NEVER be exported)
        prefsRepo.setThemeMode(ThemeMode.LIGHT)
        prefsRepo.setPersona(AiPersona.EXECUTIVE_ANALYST)
        prefsRepo.setTextScaleFactor(1.25f)
        prefsRepo.setHighContrastEnabled(true)
        prefsRepo.setCustomInstructions("Prefer concise Kotlin examples.")
        prefsRepo.setCustomGeminiApiKey("SUPER_SECRET_KEY_SHOULD_NOT_EXPORT_12345")

        // 3. Notes
        dao.upsertNote(
            NoteEntity(
                id = "note-1",
                title = "Release Checklist",
                body = "Verify encrypted backup and selective restore tests.",
                category = "Work",
                isPinned = true,
                updatedAt = now
            )
        )

        // 4. Tasks & Planner
        dao.upsertTodo(
            TodoItemEntity(
                id = "todo-1",
                title = "Ship Phase 33 Backup Center",
                notes = "Include duplicate prevention",
                isCompleted = false,
                priority = "HIGH",
                dueDateMillis = now + 86_400_000L,
                createdAt = now
            )
        )
        dao.upsertPlannerEvent(
            PlannerEventEntity(
                id = "event-1",
                title = "Security Audit",
                dateKey = "2026-11-28",
                startTime = "10:00",
                endTime = "11:00",
                notes = "Review crypto parameters",
                createdAt = now
            )
        )

        // 5. Prompts
        dao.upsertPromptCollection(
            PromptCollectionEntity(
                id = "col-1",
                name = "Engineering",
                description = "Code review templates",
                accentHex = "#06B6D4",
                isBuiltIn = false,
                createdAt = now,
                updatedAt = now
            )
        )
        dao.upsertPromptTemplate(
            PromptTemplateEntity(
                id = "tpl-1",
                title = "Kotlin Code Reviewer",
                description = "Reviews PR diffs",
                templateText = "Review {{code}} for thread safety and clarity.",
                category = "CODING",
                collectionId = "col-1",
                recommendedToolId = "CODE_HELPER",
                tags = "kotlin, review",
                isFavorite = true,
                isCustom = true,
                usageCount = 4,
                createdAt = now,
                updatedAt = now
            )
        )

        // 6. Memories
        dao.upsertMemoryFact(
            MemoryFactEntity(
                id = "mem-1",
                content = "Prefers Jetpack Compose with Material 3",
                category = "PREFERENCE",
                importance = "HIGH",
                tags = "compose, android",
                sourceConversationId = "conv-1",
                isEncrypted = false,
                createdAt = now,
                updatedAt = now,
                lastAccessedAt = now
            )
        )

        // 7. Workspace
        dao.upsertWorkspaceFolder(
            WorkspaceFolderEntity(
                id = "folder-1",
                name = "Specs",
                description = "Design docs",
                accentHex = "#38BDF8",
                createdAt = now,
                updatedAt = now
            )
        )
        dao.upsertWorkspaceItem(
            WorkspaceItemEntity(
                id = "doc-1",
                folderId = "folder-1",
                title = "Backup Format Spec",
                content = "Envelope v1 uses AES-256-GCM and SHA-256 checksums.",
                itemType = "DOCUMENT",
                languageOrTag = "architecture",
                isPinned = true,
                isFavorite = false,
                wordCount = 8,
                charCount = 54,
                revisionCount = 2,
                lastAiPrompt = "Summarize spec",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private suspend fun clearLocalData() {
        val dao = db.pikaaDao()
        dao.deleteAllConversations()
        dao.deleteAllNotes()
        dao.deleteAllTodos()
        dao.deleteAllPlannerEvents()
        dao.getAllPromptTemplatesOnce().forEach { dao.deletePromptTemplateById(it.id) }
        dao.getAllPromptCollectionsOnce().forEach { dao.deletePromptCollectionById(it.id) }
        dao.deleteAllMemoryFacts()
        dao.deleteAllWorkspaceItems()
        dao.deleteAllWorkspaceFolders()
        prefsRepo.resetAllPreferences()
    }

    @Test
    fun encryptedBackup_fullRoundTrip_restoresAll7CategoriesAndNeverExportsSecrets() = runBlocking {
        seedSampleData()
        val passphrase = "Novexa#StrongPass2026".toCharArray()

        val (bytes, exportSummary) = manager.buildBackupEnvelopeBytes(
            fileName = "novexa_test.novexa.json",
            selectedCategories = BackupCategory.entries.toSet(),
            encryptionMode = BackupEncryptionMode.ENCRYPTED_AES_GCM,
            passphrase = passphrase
        )

        assertTrue(exportSummary.isEncrypted)
        assertEquals(7, exportSummary.exportedCounts.size)

        // Verify raw file does NOT contain cleartext secret or cleartext user note
        val rawText = String(bytes, Charsets.UTF_8)
        assertFalse("API key must never appear in backup", rawText.contains("SUPER_SECRET_KEY"))
        assertFalse("Encrypted backup must not expose note body in cleartext", rawText.contains("Release Checklist"))
        assertFalse("Encrypted backup must not expose chat content in cleartext", rawText.contains("Architecture Review"))

        // Wipe local database and reset preferences
        clearLocalData()
        assertEquals(0, manager.loadLocalInventory().totalRecordsCount)

        // Inspect -> needs passphrase
        val inspection = manager.inspectBackupBytes(bytes)
        assertTrue(inspection is BackupInspectionResult.NeedsPassphrase)
        val locked = (inspection as BackupInspectionResult.NeedsPassphrase).lockedEnvelope

        // Unlock with correct passphrase
        val unlocked = manager.unlockEncryptedBackup(locked, "Novexa#StrongPass2026".toCharArray())
        assertEquals(BackupCategory.entries.toSet(), unlocked.summary.availableCategories)
        assertEquals(2, unlocked.summary.messageCount)
        assertEquals(1, unlocked.summary.plannerEventCount)
        assertEquals(1, unlocked.summary.promptCollectionCount)
        assertEquals(1, unlocked.summary.workspaceFolderCount)

        // Restore all 7 categories
        val report = manager.restoreSelectedCategories(
            archive = unlocked.archive,
            selectedCategories = unlocked.summary.availableCategories,
            duplicatePolicy = DuplicateHandlingPolicy.SKIP_DUPLICATES
        )

        assertTrue(report.settingsApplied)
        assertEquals(0, report.totalSkippedDuplicates)
        assertEquals(1, db.pikaaDao().countAllConversations())
        assertEquals(2, db.pikaaDao().countAllMessages())
        assertEquals(1, db.pikaaDao().countAllNotes())
        assertEquals(1, db.pikaaDao().countAllTodos())
        assertEquals(1, db.pikaaDao().countAllPlannerEvents())
        assertEquals(1, db.pikaaDao().getPromptCollectionsCount())
        assertEquals(1, db.pikaaDao().getPromptTemplatesCount())
        assertEquals(1, db.pikaaDao().countAllMemoryFacts())
        assertEquals(1, db.pikaaDao().countAllWorkspaceFolders())
        assertEquals(1, db.pikaaDao().countAllWorkspaceItems())

        // Verify settings restored accurately and API key stayed empty (never exported)
        val restoredPrefs = prefsRepo.preferencesFlow.first()
        assertEquals(ThemeMode.LIGHT, restoredPrefs.themeMode)
        assertEquals(AiPersona.EXECUTIVE_ANALYST, restoredPrefs.persona)
        assertEquals(1.25f, restoredPrefs.textScaleFactor, 0.001f)
        assertTrue(restoredPrefs.highContrastEnabled)
        assertEquals("Prefer concise Kotlin examples.", restoredPrefs.customInstructions)
        assertEquals("", restoredPrefs.customGeminiApiKey)
    }

    @Test
    fun encryptedBackup_wrongPassphraseAndTamperedCiphertext_failCleanly() = runBlocking {
        seedSampleData()
        val (bytes, _) = manager.buildBackupEnvelopeBytes(
            fileName = "locked.novexa.json",
            selectedCategories = setOf(BackupCategory.NOTES),
            encryptionMode = BackupEncryptionMode.ENCRYPTED_AES_GCM,
            passphrase = "Correct#Password99".toCharArray()
        )

        val locked = (manager.inspectBackupBytes(bytes) as BackupInspectionResult.NeedsPassphrase).lockedEnvelope

        // Wrong passphrase -> WRONG_PASSPHRASE
        try {
            manager.unlockEncryptedBackup(locked, "Wrong#Password00".toCharArray())
            fail("Expected WRONG_PASSPHRASE BackupException")
        } catch (err: BackupException) {
            assertEquals(BackupErrorCode.WRONG_PASSPHRASE, err.code)
        }

        // Tampered ciphertext -> WRONG_PASSPHRASE (GCM tag verification failure)
        val tamperedJson = JSONObject(String(bytes, Charsets.UTF_8)).apply {
            val orig = getString("ciphertextB64")
            val flippedChar = if (orig.first() == 'A') 'B' else 'A'
            put("ciphertextB64", flippedChar + orig.drop(1))
        }
        val tamperedLocked = (manager.inspectBackupBytes(tamperedJson.toString().toByteArray())
            as BackupInspectionResult.NeedsPassphrase).lockedEnvelope
        try {
            manager.unlockEncryptedBackup(tamperedLocked, "Correct#Password99".toCharArray())
            fail("Expected tampered ciphertext to fail authentication")
        } catch (err: BackupException) {
            assertTrue(
                err.code == BackupErrorCode.WRONG_PASSPHRASE || err.code == BackupErrorCode.CORRUPTED_DATA
            )
        }
    }

    @Test
    fun validation_rejectsInvalidFormatUnsupportedVersionAndChecksumMismatch() = runBlocking {
        // Invalid JSON
        try {
            manager.inspectBackupBytes("not-json-at-all".toByteArray())
            fail("Expected INVALID_FORMAT")
        } catch (err: BackupException) {
            assertEquals(BackupErrorCode.INVALID_FORMAT, err.code)
        }

        // Unsupported future version
        val futureJson = JSONObject().apply {
            put("format", BackupRestoreManager.BACKUP_FORMAT_ID)
            put("schemaVersion", 99)
            put("checksumSha256", "0".repeat(64))
        }.toString().toByteArray()
        try {
            manager.inspectBackupBytes(futureJson)
            fail("Expected UNSUPPORTED_VERSION")
        } catch (err: BackupException) {
            assertEquals(BackupErrorCode.UNSUPPORTED_VERSION, err.code)
        }

        // Checksum mismatch on standard JSON backup
        seedSampleData()
        val (plainBytes, _) = manager.buildBackupEnvelopeBytes(
            fileName = "plain.json",
            selectedCategories = setOf(BackupCategory.NOTES),
            encryptionMode = BackupEncryptionMode.STANDARD_JSON,
            passphrase = null
        )
        val mutated = JSONObject(String(plainBytes, Charsets.UTF_8)).apply {
            getJSONObject("payload").getJSONArray("notes").getJSONObject(0).put("title", "Tampered Note")
        }.toString().toByteArray()
        try {
            manager.inspectBackupBytes(mutated)
            fail("Expected CHECKSUM_MISMATCH")
        } catch (err: BackupException) {
            assertEquals(BackupErrorCode.CHECKSUM_MISMATCH, err.code)
        }
    }

    @Test
    fun duplicatePrevention_skipsBothSameIdAndDifferentIdSemanticDuplicates() = runBlocking {
        seedSampleData()
        val (bytes, _) = manager.buildBackupEnvelopeBytes(
            fileName = "dup_test.json",
            selectedCategories = setOf(
                BackupCategory.CHATS,
                BackupCategory.NOTES,
                BackupCategory.TASKS,
                BackupCategory.PROMPTS,
                BackupCategory.MEMORIES,
                BackupCategory.WORKSPACE
            ),
            encryptionMode = BackupEncryptionMode.STANDARD_JSON,
            passphrase = null
        )

        val ready = manager.inspectBackupBytes(bytes) as BackupInspectionResult.Ready

        // 1. Re-importing exact same backup onto existing DB must skip everything
        val firstReport = manager.restoreSelectedCategories(
            archive = ready.archive,
            selectedCategories = ready.summary.availableCategories,
            duplicatePolicy = DuplicateHandlingPolicy.SKIP_DUPLICATES
        )
        assertEquals(0, firstReport.totalRestored)
        assertTrue(firstReport.totalSkippedDuplicates >= 6)
        assertEquals(1, db.pikaaDao().countAllNotes())
        assertEquals(1, db.pikaaDao().countAllTodos())
        assertEquals(1, db.pikaaDao().countAllMemoryFacts())

        // 2. Semantic duplicates with brand-new IDs must ALSO be prevented!
        val clonedArchive = ready.archive.copy(
            notes = ready.archive.notes.map { it.copy(id = "brand-new-note-id") },
            todos = ready.archive.todos.map { it.copy(id = "brand-new-todo-id") },
            plannerEvents = ready.archive.plannerEvents.map { it.copy(id = "brand-new-event-id") },
            promptTemplates = ready.archive.promptTemplates.map { it.copy(id = "brand-new-tpl-id") },
            memories = ready.archive.memories.map { it.copy(id = "brand-new-mem-id") },
            workspaceItems = ready.archive.workspaceItems.map { it.copy(id = "brand-new-doc-id") }
        )
        val semanticReport = manager.restoreSelectedCategories(
            archive = clonedArchive,
            selectedCategories = setOf(
                BackupCategory.NOTES,
                BackupCategory.TASKS,
                BackupCategory.PROMPTS,
                BackupCategory.MEMORIES,
                BackupCategory.WORKSPACE
            ),
            duplicatePolicy = DuplicateHandlingPolicy.SKIP_DUPLICATES
        )
        assertEquals(0, semanticReport.totalRestored)
        assertEquals(1, db.pikaaDao().countAllNotes())
        assertEquals(1, db.pikaaDao().countAllTodos())
        assertEquals(1, db.pikaaDao().getPromptTemplatesCount())
        assertEquals(1, db.pikaaDao().countAllMemoryFacts())
        assertEquals(1, db.pikaaDao().countAllWorkspaceItems())
    }

    @Test
    fun selectiveRestore_restoresOnlyChosenCategories() = runBlocking {
        seedSampleData()
        val (bytes, _) = manager.buildBackupEnvelopeBytes(
            fileName = "selective.novexa.json",
            selectedCategories = BackupCategory.entries.toSet(),
            encryptionMode = BackupEncryptionMode.ENCRYPTED_AES_GCM,
            passphrase = "Selective#Pass123".toCharArray()
        )

        clearLocalData()
        val locked = (manager.inspectBackupBytes(bytes) as BackupInspectionResult.NeedsPassphrase).lockedEnvelope
        val ready = manager.unlockEncryptedBackup(locked, "Selective#Pass123".toCharArray())

        // Restore ONLY Notes and Prompts
        val report = manager.restoreSelectedCategories(
            archive = ready.archive,
            selectedCategories = setOf(BackupCategory.NOTES, BackupCategory.PROMPTS),
            duplicatePolicy = DuplicateHandlingPolicy.SKIP_DUPLICATES
        )

        assertFalse(report.settingsApplied)
        assertEquals(1, db.pikaaDao().countAllNotes())
        assertEquals(1, db.pikaaDao().getPromptTemplatesCount())
        assertEquals(1, db.pikaaDao().getPromptCollectionsCount())

        // Unselected categories must remain empty
        assertEquals(0, db.pikaaDao().countAllConversations())
        assertEquals(0, db.pikaaDao().countAllTodos())
        assertEquals(0, db.pikaaDao().countAllMemoryFacts())
        assertEquals(0, db.pikaaDao().countAllWorkspaceItems())
        assertEquals(ThemeMode.DARK, prefsRepo.preferencesFlow.first().themeMode)
    }

    @Test
    fun standardJsonExport_excludesEncryptedMemoriesWithPrivacyWarning() = runBlocking {
        db.pikaaDao().upsertMemoryFact(
            MemoryFactEntity(
                id = "mem-enc",
                content = "${EncryptedSecretStore.INLINE_CIPHER_PREFIX}abc123",
                category = "PROFILE",
                importance = "CRITICAL",
                tags = "private",
                isEncrypted = true,
                createdAt = 1_730_000_000_000L
            )
        )
        val (_, summary) = manager.buildBackupEnvelopeBytes(
            fileName = "plain_mem.json",
            selectedCategories = setOf(BackupCategory.MEMORIES),
            encryptionMode = BackupEncryptionMode.STANDARD_JSON,
            passphrase = null
        )

        assertEquals(0, summary.exportedCounts[BackupCategory.MEMORIES])
        assertTrue(summary.warnings.any { it.contains("encrypted memory", ignoreCase = true) })
    }
}
