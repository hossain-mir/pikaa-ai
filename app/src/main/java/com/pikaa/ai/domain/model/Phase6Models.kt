package com.pikaa.ai.domain.model

/**
 * Opt-in Personal Memory fact stored locally in Room and injected into the AI system prompt
 * whenever Personal Memory is enabled in Settings.
 */
enum class MemoryCategory(val label: String) {
    PREFERENCE("Preference"),
    PROFILE("About Me"),
    WORK("Work & Goals"),
    STUDY("Study"),
    OTHER("General");

    companion object {
        fun fromName(name: String?): MemoryCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: OTHER
    }
}

enum class MemoryImportance(
    val label: String,
    val weight: Int,
    val badgeText: String
) {
    CRITICAL("Critical", 4, "CRITICAL · Always Active"),
    HIGH("High", 3, "HIGH"),
    NORMAL("Normal", 2, "NORMAL"),
    LOW("Low", 1, "LOW");

    companion object {
        fun fromName(name: String?): MemoryImportance =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NORMAL
    }
}

data class MemoryFact(
    val id: String,
    val content: String,
    val category: MemoryCategory = MemoryCategory.PREFERENCE,
    val importance: MemoryImportance = MemoryImportance.NORMAL,
    val tags: String = "",
    val sourceConversationId: String? = null,
    val isEncrypted: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    val lastAccessedAt: Long = createdAt
)

data class PendingMemoryProposal(
    val id: String = java.util.UUID.randomUUID().toString(),
    val content: String,
    val category: MemoryCategory,
    val importance: MemoryImportance,
    val tags: String = "",
    val sourceConversationId: String? = null,
    val reason: String = "Detected from your conversation"
)

data class RetrievedMemoryContext(
    val matchedFacts: List<MemoryFact> = emptyList(),
    val matchedConversationSnippets: List<String> = emptyList(),
    val systemPromptAddendum: String = ""
) {
    val totalRecalledCount: Int
        get() = matchedFacts.size + matchedConversationSnippets.size
}

enum class ProductivityTab(val label: String) {
    NOTES("Notes"),
    TODOS("To-Do"),
    PLANNER("Planner"),
    REMINDERS("Reminders"),
    TEMPLATES("Templates")
}

data class NoteItem(
    val id: String,
    val title: String,
    val body: String,
    val category: String = "Personal",
    val isPinned: Boolean = false,
    val updatedAt: Long
)

enum class TodoPriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun fromName(name: String?): TodoPriority =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
    }
}

data class TodoItem(
    val id: String,
    val title: String,
    val notes: String = "",
    val isCompleted: Boolean = false,
    val priority: TodoPriority = TodoPriority.MEDIUM,
    val dueDateMillis: Long? = null,
    val createdAt: Long
)

data class PlannerEvent(
    val id: String,
    val title: String,
    val dateKey: String, // yyyy-MM-dd
    val startTime: String, // e.g. "09:00"
    val endTime: String,   // e.g. "10:00"
    val notes: String = "",
    val createdAt: Long
)

data class LocalReminder(
    val id: String,
    val title: String,
    val message: String,
    val triggerAtMillis: Long,
    val isActive: Boolean = true,
    val workRequestId: String? = null,
    val createdAt: Long
)

enum class WritingTemplateType(
    val title: String,
    val badge: String,
    val subtitle: String,
    val inputHint: String,
    val sampleInput: String,
    val systemInstruction: String
) {
    PROFESSIONAL_EMAIL(
        title = "Professional Email",
        badge = "Email",
        subtitle = "Polished business, client, or team email with clear CTA",
        inputHint = "Who is the recipient, goal, and key points to include?",
        sampleInput = "Write to Sarah (Product Lead) confirming our Android Q4 release is on track for Friday and asking for final sign-off on the release notes.",
        systemInstruction = "Draft a crisp, professional email with a compelling Subject line, polite greeting, concise structured body, clear call-to-action, and professional sign-off."
    ),
    FOLLOW_UP_EMAIL(
        title = "Follow-Up Email",
        badge = "Follow-Up",
        subtitle = "Warm, persuasive check-in for interviews, leads, or requests",
        inputHint = "Describe what you're following up on and when you last connected…",
        sampleInput = "Following up 4 days after a Senior Android Engineer interview with Alex at NovaTech. Express enthusiasm and ask about next steps.",
        systemInstruction = "Draft a warm, confident, concise follow-up email with a clear Subject line that adds value without sounding pushy."
    ),
    COVER_LETTER(
        title = "Cover Letter",
        badge = "Career",
        subtitle = "Tailored job application letter highlighting measurable impact",
        inputHint = "Enter the role, company, and 2–3 achievements or skills…",
        sampleInput = "Android Engineer role at SkyGlass Labs. 4 years Kotlin & Jetpack Compose, shipped apps with 500k+ downloads, passionate about AI UX.",
        systemInstruction = "Write a standout, modern cover letter with a strong opening hook, concrete impact highlights, alignment with the company, and confident closing."
    ),
    MEETING_MINUTES(
        title = "Meeting Summary & Minutes",
        badge = "Docs",
        subtitle = "Structured decisions, owners, and deadlines from rough notes",
        inputHint = "Paste raw meeting bullets, attendees, or discussion notes…",
        sampleInput = "Sprint planning with Maya, Liam, and Priya. Decided to ship offline reminders by Wednesday, Maya owns QA, Liam handles release build.",
        systemInstruction = "Format the notes into clean executive Meeting Minutes with Attendees, Key Decisions, Action Items (Owner + Deadline), and Open Questions."
    ),
    PROJECT_PROPOSAL(
        title = "Project Proposal / Brief",
        badge = "Proposal",
        subtitle = "Executive 1-pager with problem, solution, milestones & KPIs",
        inputHint = "Describe the project idea, target audience, and timeline…",
        sampleInput = "Launch an AI-powered study companion mode inside our student app before finals season in 6 weeks.",
        systemInstruction = "Create a persuasive 1-page Project Proposal with Executive Summary, Problem Statement, Proposed Solution, Milestones, and Success Metrics."
    ),
    FORMAL_LETTER(
        title = "Formal Request / Letter",
        badge = "Formal",
        subtitle = "Official academic, landlord, HR, or institutional letter",
        inputHint = "Explain the formal request, recipient, and required dates…",
        sampleInput = "Request 3 days of remote work next month from HR while traveling for a family wedding, assuring full sprint coverage.",
        systemInstruction = "Write a courteous, formal letter with clear structure, respectful tone, exact dates/details, and proper closing salutation."
    )
}

data class WebSearchResult(
    val title: String,
    val snippet: String,
    val url: String,
    val domain: String
)

data class WebSearchResponse(
    val query: String,
    val results: List<WebSearchResult>,
    val providerName: String
)

enum class AssistantActionType(val label: String) {
    OPEN_APP("Open App"),
    SET_ALARM("Set Alarm"),
    CALENDAR_EVENT("Calendar Event"),
    FLASHLIGHT("Flashlight"),
    VOLUME("Volume Control"),
    MEDIA_CONTROL("Media Control"),
    DEVICE_SETTINGS("Phone Settings"),
    SAVE_MEMORY("Personal Memory"),
    BATTERY_STATUS("Battery Status"),
    PHONE_CALL("Phone Call"),
    SEND_SMS("Send SMS"),
    NAVIGATION("Navigation"),
    SHARE_FILE("Share File"),
    NOTIFICATION_SUMMARY("Notification Summary")
}

data class AssistantActionResult(
    val type: AssistantActionType,
    val title: String,
    val summary: String,
    val succeeded: Boolean
)
