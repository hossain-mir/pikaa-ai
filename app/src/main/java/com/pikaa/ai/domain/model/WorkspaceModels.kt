package com.pikaa.ai.domain.model

import java.util.UUID

/**
 * Supported item types in the AI Workspace.
 */
enum class WorkspaceItemType(
    val displayName: String,
    val badgeLabel: String,
    val defaultFileExtension: String,
    val defaultTitlePrefix: String
) {
    DOCUMENT(
        displayName = "Document",
        badgeLabel = "DOC",
        defaultFileExtension = "md",
        defaultTitlePrefix = "Untitled Document"
    ),
    NOTE(
        displayName = "Note",
        badgeLabel = "NOTE",
        defaultFileExtension = "md",
        defaultTitlePrefix = "Quick Note"
    ),
    CODE(
        displayName = "Code",
        badgeLabel = "CODE",
        defaultFileExtension = "txt",
        defaultTitlePrefix = "Code Snippet"
    ),
    DRAFT(
        displayName = "Draft",
        badgeLabel = "DRAFT",
        defaultFileExtension = "md",
        defaultTitlePrefix = "Untitled Draft"
    ),
    SUMMARY(
        displayName = "Summary",
        badgeLabel = "SUMMARY",
        defaultFileExtension = "md",
        defaultTitlePrefix = "Executive Summary"
    );

    companion object {
        fun fromStored(value: String?): WorkspaceItemType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DOCUMENT
    }
}

/**
 * Organized project folder inside the AI Workspace.
 */
data class WorkspaceFolder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val accentHex: String = "#56C8FF",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Editable workspace artifact (Document, Note, Code, Draft, or Summary) with local persistence,
 * autosave metadata, project folder assignment, and AI revision tracking.
 */
data class WorkspaceItem(
    val id: String = UUID.randomUUID().toString(),
    val folderId: String? = null,
    val title: String,
    val content: String,
    val itemType: WorkspaceItemType = WorkspaceItemType.DOCUMENT,
    val languageOrTag: String = "",
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val wordCount: Int = calculateWordCount(content),
    val charCount: Int = content.length,
    val revisionCount: Int = 1,
    val lastAiPrompt: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        fun calculateWordCount(text: String): Int {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return 0
            return trimmed.split(Regex("\\s+")).size
        }
    }
}

/**
 * Quick AI actions available inside the Workspace Editor for one-tap creation & revision.
 */
enum class WorkspaceAiAction(
    val label: String,
    val instruction: String,
    val replacesContentByDefault: Boolean = true
) {
    IMPROVE_WRITING(
        label = "Polish & Improve",
        instruction = "Improve clarity, flow, grammar, and professional tone while preserving the core meaning and structure."
    ),
    EXPAND_CONTENT(
        label = "Expand & Detail",
        instruction = "Expand this content with deeper explanations, concrete examples, and well-structured sections."
    ),
    SUMMARIZE(
        label = "Summarize",
        instruction = "Create a crisp, executive summary with key takeaways and action items.",
        replacesContentByDefault = false
    ),
    REFACTOR_OR_FIX_CODE(
        label = "Refactor / Fix Code",
        instruction = "Review, debug, optimize, and cleanly document this code following modern best practices."
    ),
    CONVERT_TO_OUTLINE(
        label = "Structured Outline",
        instruction = "Reorganize this content into a clean hierarchical Markdown outline with clear headings and bullet points."
    ),
    CONTINUE_WRITING(
        label = "Continue Writing",
        instruction = "Seamlessly continue writing the next section(s) matching the existing style, tone, and topic.",
        replacesContentByDefault = false
    )
}

/**
 * Real-time autosave state shown in the Workspace Editor header.
 */
enum class AutosaveStatus(val displayLabel: String) {
    IDLE("Saved locally"),
    TYPING("Editing…"),
    SAVING("Autosaving…"),
    SAVED("Autosaved")
}
