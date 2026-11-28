package com.pikaa.ai.domain.model

/**
 * User-selectable data categories for Novexa local backup and selective restore.
 * Raw API keys, auth tokens, and account credentials are strictly excluded from all backups.
 */
enum class BackupCategory(
    val key: String,
    val displayName: String,
    val description: String
) {
    CHATS(
        key = "chats",
        displayName = "Chats",
        description = "Conversations, messages, pins & favorites"
    ),
    SETTINGS(
        key = "settings",
        displayName = "Settings",
        description = "Theme, AI persona, voice, accessibility & alerts"
    ),
    NOTES(
        key = "notes",
        displayName = "Notes",
        description = "Personal notes, categories & pinned notes"
    ),
    TASKS(
        key = "tasks",
        displayName = "Tasks",
        description = "To-do tasks & daily planner schedule"
    ),
    PROMPTS(
        key = "prompts",
        displayName = "Prompts",
        description = "Prompt Studio collections & custom templates"
    ),
    MEMORIES(
        key = "memories",
        displayName = "Memories",
        description = "Long-term personal AI memory facts"
    ),
    WORKSPACE(
        key = "workspace",
        displayName = "Workspace Docs",
        description = "Project folders & editable workspace documents"
    );

    companion object {
        fun fromKey(key: String?): BackupCategory? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

enum class BackupEncryptionMode {
    /** AES-256-GCM authenticated encryption with PBKDF2-HMAC-SHA256 passphrase derivation. */
    ENCRYPTED_AES_GCM,

    /** Unencrypted JSON archive (automatically excludes encrypted-at-rest memory facts). */
    STANDARD_JSON
}

enum class DuplicateHandlingPolicy(
    val displayName: String,
    val description: String
) {
    SKIP_DUPLICATES(
        displayName = "Skip duplicates",
        description = "Keep existing local items untouched and only import new items"
    ),
    UPDATE_MATCHING(
        displayName = "Update newer matches",
        description = "Update items with matching IDs when backup is newer; skip identical copies"
    )
}

enum class PassphraseStrength(
    val label: String,
    val progress: Float
) {
    EMPTY("Enter a passphrase", 0f),
    TOO_SHORT("Too short (min 8 characters)", 0.25f),
    WEAK("Weak — add numbers or symbols", 0.45f),
    MEDIUM("Good — stronger with mixed case & symbols", 0.72f),
    STRONG("Strong AES-256 passphrase", 1.0f)
}

enum class BackupErrorCode {
    FILE_TOO_LARGE,
    INVALID_FORMAT,
    UNSUPPORTED_VERSION,
    PASSPHRASE_REQUIRED,
    WRONG_PASSPHRASE,
    CHECKSUM_MISMATCH,
    CORRUPTED_DATA,
    EMPTY_SELECTION,
    IO_ERROR
}

class BackupException(
    val code: BackupErrorCode,
    override val message: String,
    cause: Throwable? = null
) : Exception(message, cause)

data class BackupProgressState(
    val stageLabel: String,
    val fraction: Float,
    val detail: String = ""
)

/**
 * Snapshot of how many local items exist on this device per backup category.
 */
data class BackupLocalInventory(
    val conversationCount: Int = 0,
    val messageCount: Int = 0,
    val notesCount: Int = 0,
    val tasksCount: Int = 0,
    val plannerEventsCount: Int = 0,
    val promptCollectionsCount: Int = 0,
    val promptTemplatesCount: Int = 0,
    val memoriesCount: Int = 0,
    val encryptedMemoriesCount: Int = 0,
    val workspaceFoldersCount: Int = 0,
    val workspaceDocumentsCount: Int = 0
) {
    fun countFor(category: BackupCategory): Int = when (category) {
        BackupCategory.CHATS -> conversationCount
        BackupCategory.SETTINGS -> 1
        BackupCategory.NOTES -> notesCount
        BackupCategory.TASKS -> tasksCount + plannerEventsCount
        BackupCategory.PROMPTS -> promptTemplatesCount
        BackupCategory.MEMORIES -> memoriesCount
        BackupCategory.WORKSPACE -> workspaceDocumentsCount
    }

    fun subtitleFor(category: BackupCategory): String = when (category) {
        BackupCategory.CHATS -> "$conversationCount chats · $messageCount messages"
        BackupCategory.SETTINGS -> "Theme, AI, voice, accessibility & alerts"
        BackupCategory.NOTES -> "$notesCount notes"
        BackupCategory.TASKS -> "$tasksCount tasks · $plannerEventsCount events"
        BackupCategory.PROMPTS -> "$promptTemplatesCount templates · $promptCollectionsCount collections"
        BackupCategory.MEMORIES -> if (encryptedMemoriesCount > 0) {
            "$memoriesCount facts ($encryptedMemoriesCount encrypted)"
        } else {
            "$memoriesCount facts"
        }
        BackupCategory.WORKSPACE -> "$workspaceDocumentsCount docs · $workspaceFoldersCount folders"
    }

    val totalRecordsCount: Int
        get() = conversationCount + notesCount + tasksCount + plannerEventsCount +
            promptTemplatesCount + memoriesCount + workspaceDocumentsCount
}

/**
 * Non-secret user preferences exported & restored in the Settings backup category.
 * Raw API keys, auth tokens, and account credentials are NEVER included.
 */
data class BackupSettingsPayload(
    val themeMode: String = ThemeMode.DARK.name,
    val languageCode: String = AppLanguage.ENGLISH.code,
    val responseStyle: String = ResponseStyle.BALANCED.name,
    val persona: String = AiPersona.DEFAULT.name,
    val customInstructions: String = "",
    val markdownEnabled: Boolean = true,
    val showTimestamps: Boolean = true,
    val sendOnEnter: Boolean = true,
    val voiceInputLanguageTag: String = VoiceInputLanguage.ENGLISH.localeTag,
    val ttsVoicePreset: String = TtsVoicePreset.NATURAL_DEFAULT.name,
    val ttsSpeechRate: Float = 1.0f,
    val autoSpeakResponses: Boolean = false,
    val selectedTtsVoiceName: String = "",
    val continuousVoiceConversation: Boolean = true,
    val vadEnabled: Boolean = true,
    val vadBargeInEnabled: Boolean = true,
    val vadSensitivity: Float = 0.55f,
    val streamingVoicePlaybackEnabled: Boolean = true,
    val memoryEnabled: Boolean = false,
    val memoryRequireApproval: Boolean = true,
    val memoryCrossChatContextEnabled: Boolean = true,
    val memoryEncryptAtRest: Boolean = true,
    val webSearchDefaultEnabled: Boolean = false,
    val profileName: String = "Guest Explorer",
    val profileBio: String = "",
    val analyticsEnabled: Boolean = true,
    val notifMasterOptIn: Boolean = false,
    val notifRemindersOptIn: Boolean = false,
    val notifStudySchedulesOptIn: Boolean = false,
    val notifTaskDeadlinesOptIn: Boolean = false,
    val notifResearchUpdatesOptIn: Boolean = false,
    val notifCustomAiOptIn: Boolean = false,
    val notifQuietHoursEnabled: Boolean = false,
    val notifQuietStartHour: Int = 22,
    val notifQuietStartMinute: Int = 0,
    val notifQuietEndHour: Int = 7,
    val notifQuietEndMinute: Int = 0,
    val notifQuietBehavior: String = QuietHoursBehavior.DEFER_UNTIL_END.name,
    val textScaleFactor: Float = 1.0f,
    val highContrastEnabled: Boolean = false,
    val reducedMotionEnabled: Boolean = false
)

data class BackupArchiveSummary(
    val schemaVersion: Int,
    val appName: String,
    val exportedAtMillis: Long,
    val isEncrypted: Boolean,
    val fileSizeBytes: Long,
    val availableCategories: Set<BackupCategory>,
    val categoryItemCounts: Map<BackupCategory, Int>,
    val messageCount: Int,
    val plannerEventCount: Int,
    val promptCollectionCount: Int,
    val workspaceFolderCount: Int,
    val warnings: List<String> = emptyList()
) {
    fun detailFor(category: BackupCategory): String = when (category) {
        BackupCategory.CHATS -> "${categoryItemCounts[category] ?: 0} chats · $messageCount messages"
        BackupCategory.SETTINGS -> "App, voice, accessibility & alert preferences"
        BackupCategory.NOTES -> "${categoryItemCounts[category] ?: 0} notes"
        BackupCategory.TASKS -> "${(categoryItemCounts[category] ?: 0) - plannerEventCount} tasks · $plannerEventCount events"
        BackupCategory.PROMPTS -> "${categoryItemCounts[category] ?: 0} templates · $promptCollectionCount collections"
        BackupCategory.MEMORIES -> "${categoryItemCounts[category] ?: 0} memory facts"
        BackupCategory.WORKSPACE -> "${categoryItemCounts[category] ?: 0} docs · $workspaceFolderCount folders"
    }
}

data class BackupExportSummary(
    val fileName: String,
    val isEncrypted: Boolean,
    val bytesWritten: Long,
    val exportedAtMillis: Long,
    val exportedCounts: Map<BackupCategory, Int>,
    val warnings: List<String> = emptyList(),
    val checksumShort: String = ""
) {
    val totalExportedItems: Int
        get() = exportedCounts.values.sum()
}

data class CategoryRestoreStats(
    val restored: Int = 0,
    val updated: Int = 0,
    val skippedDuplicates: Int = 0
)

data class BackupRestoreReport(
    val restoredAtMillis: Long,
    val perCategory: Map<BackupCategory, CategoryRestoreStats>,
    val settingsApplied: Boolean,
    val warnings: List<String> = emptyList()
) {
    val totalRestored: Int
        get() = perCategory.values.sumOf { it.restored }

    val totalUpdated: Int
        get() = perCategory.values.sumOf { it.updated }

    val totalSkippedDuplicates: Int
        get() = perCategory.values.sumOf { it.skippedDuplicates }
}
