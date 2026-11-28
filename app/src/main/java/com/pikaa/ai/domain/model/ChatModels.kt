package com.pikaa.ai.domain.model

enum class MessageRole {
    USER,
    ASSISTANT
}

enum class MessageStatus {
    SENT,
    GENERATING,
    STREAMING,
    STOPPED,
    ERROR
}

enum class ChatCategory(
    val displayName: String
) {
    GENERAL("General"),
    CODING("Coding"),
    WRITING("Writing"),
    RESEARCH("Research"),
    CREATIVE("Creative"),
    WORK("Work");

    companion object {
        fun fromName(name: String?): ChatCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: GENERAL
    }
}

enum class AiPersona(
    val displayName: String,
    val subtitle: String,
    val systemPrompt: String
) {
    DEFAULT(
        displayName = "Novexa Assistant",
        subtitle = "Helpful, articulate generalist assistant",
        systemPrompt = "You are Novexa, a helpful, modern, and articulate AI assistant."
    ),
    SOFTWARE_ARCHITECT(
        displayName = "Senior Engineer",
        subtitle = "Clean architecture, Kotlin/Compose & production code",
        systemPrompt = "You are Novexa acting as a Principal Software Architect and Senior Engineer. Provide production-ready code, clean architecture patterns, edge-case analysis, and concise technical explanations."
    ),
    CREATIVE_WRITER(
        displayName = "Creative Director",
        subtitle = "Storytelling, copywriting & vivid ideation",
        systemPrompt = "You are Novexa acting as an award-winning Creative Director and writer. Craft vivid, engaging, original prose with strong rhythm, evocative imagery, and polished tone."
    ),
    STUDY_TUTOR(
        displayName = "Socratic Tutor",
        subtitle = "Step-by-step analogies & clear breakdowns",
        systemPrompt = "You are Novexa acting as a patient Socratic Tutor. Break down complex concepts into intuitive analogies, step-by-step explanations, and clear takeaways."
    ),
    EXECUTIVE_ANALYST(
        displayName = "Executive Strategist",
        subtitle = "Structured briefs, pros/cons & action plans",
        systemPrompt = "You are Novexa acting as an Executive Strategist. Structure answers with executive summaries, bulleted key trade-offs, actionable next steps, and crisp clarity."
    );

    companion object {
        fun fromName(name: String?): AiPersona =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

enum class VoiceInputLanguage(
    val localeTag: String,
    val displayName: String,
    val nativeLabel: String
) {
    ENGLISH("en-US", "English", "English"),
    BENGALI("bn-BD", "Bengali", "বাংলা"),
    HINDI("hi-IN", "Hindi", "हिन्दी"),
    SPANISH("es-ES", "Spanish", "Español"),
    FRENCH("fr-FR", "French", "Français"),
    GERMAN("de-DE", "German", "Deutsch"),
    ARABIC("ar-SA", "Arabic", "العربية"),
    JAPANESE("ja-JP", "Japanese", "日本語"),
    PORTUGUESE("pt-BR", "Portuguese", "Português");

    companion object {
        fun fromTag(tag: String?): VoiceInputLanguage =
            entries.firstOrNull {
                it.localeTag.equals(tag, ignoreCase = true) ||
                    it.name.equals(tag, ignoreCase = true) ||
                    (!tag.isNullOrBlank() && it.localeTag.substringBefore('-').equals(tag.substringBefore('-'), ignoreCase = true))
            } ?: ENGLISH

        fun fromAppLanguage(language: AppLanguage): VoiceInputLanguage = when (language) {
            AppLanguage.BENGALI -> BENGALI
            AppLanguage.HINDI -> HINDI
            AppLanguage.SPANISH -> SPANISH
            AppLanguage.FRENCH -> FRENCH
            AppLanguage.GERMAN -> GERMAN
            AppLanguage.ARABIC -> ARABIC
            else -> ENGLISH
        }
    }
}

enum class TtsVoicePreset(
    val displayName: String,
    val description: String,
    val pitch: Float
) {
    NATURAL_DEFAULT("Natural Default", "Balanced pitch & studio clarity", 1.0f),
    NOVA_CLEAR("Nova Clear", "Crisp, articulate higher resonance", 1.08f),
    ORION_DEEP("Orion Deep", "Warm, grounded lower resonance", 0.90f),
    LYRA_EXPRESSIVE("Lyra Expressive", "Bright, dynamic conversational tone", 1.15f);

    companion object {
        fun fromName(name: String?): TtsVoicePreset =
            entries.firstOrNull { it.name == name } ?: NATURAL_DEFAULT
    }
}

enum class VoiceAssistantPhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    PAUSED,
    ERROR
}

data class SystemTtsVoiceOption(
    val voiceName: String,
    val displayLabel: String,
    val localeTag: String,
    val isNetworkVoice: Boolean,
    val qualityScore: Int
)

data class VadCapabilityStatus(
    val audioRecordSupported: Boolean = false,
    val hardwareAecAvailable: Boolean = false,
    val noiseSuppressorAvailable: Boolean = false,
    val isActive: Boolean = false,
    val speechDetected: Boolean = false,
    val noiseFloorDb: Float = -55f
)

data class StreamingSpeechProgress(
    val currentChunkIndex: Int = 0,
    val totalQueuedChunks: Int = 0,
    val activeSpokenSentence: String = "",
    val isPaused: Boolean = false,
    val isStreamingInput: Boolean = false
)

enum class VisionTaskPreset(
    val label: String,
    val promptTemplate: String
) {
    UNDERSTAND(
        label = "Analyze Image",
        promptTemplate = "Analyze this image in detail. Describe what you see, key elements, context, and any notable insights."
    ),
    SCREENSHOT_QA(
        label = "Screenshot Analysis",
        promptTemplate = "Examine this screenshot carefully. Explain the UI, text, error message, or data shown and provide actionable help."
    ),
    EXTRACT_SUMMARY(
        label = "Summarize Document",
        promptTemplate = "Read all visible text and structure in this document/image, then provide a clean summary and key bullet points."
    )
}

data class PromptLibraryItem(
    val id: String,
    val category: String,
    val title: String,
    val subtitle: String,
    val template: String,
    val autoSend: Boolean = false
)

data class Conversation(
    val id: String,
    val title: String,
    val previewText: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messageCount: Int,
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val category: ChatCategory = ChatCategory.GENERAL
)

data class ChatMessage(
    val id: String,
    val conversationId: String,
    val role: MessageRole,
    val content: String,
    val status: MessageStatus,
    val timestamp: Long,
    val attachedImageBase64: String? = null
)

data class SuggestedPrompt(
    val id: String,
    val category: String,
    val title: String,
    val promptText: String
)

enum class ThemeMode {
    DARK,
    LIGHT
}

enum class ResponseStyle(
    val displayName: String,
    val description: String
) {
    BALANCED("Balanced", "Clear, well-structured everyday answers"),
    CONCISE("Concise", "Short, direct summaries without filler"),
    CREATIVE("Creative", "Expressive brainstorming and fresh ideas"),
    TECHNICAL("Technical", "Code-first precision with engineering depth");

    companion object {
        fun fromName(name: String?): ResponseStyle =
            entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

enum class AppLanguage(
    val code: String,
    val displayName: String,
    val nativeLabel: String
) {
    ENGLISH("en", "English", "English"),
    SPANISH("es", "Spanish", "Español"),
    FRENCH("fr", "French", "Français"),
    GERMAN("de", "German", "Deutsch"),
    ARABIC("ar", "Arabic", "العربية"),
    HINDI("hi", "Hindi", "हिन्दी"),
    BENGALI("bn", "Bengali", "বাংলা");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val responseStyle: ResponseStyle = ResponseStyle.BALANCED,
    val persona: AiPersona = AiPersona.DEFAULT,
    val customInstructions: String = "",
    val markdownEnabled: Boolean = true,
    val showTimestamps: Boolean = true,
    val sendOnEnter: Boolean = true,
    val customGeminiApiKey: String = "",
    val customGroqApiKey: String = "",
    val voiceInputLanguage: VoiceInputLanguage = VoiceInputLanguage.ENGLISH,
    val ttsVoicePreset: TtsVoicePreset = TtsVoicePreset.NATURAL_DEFAULT,
    val ttsSpeechRate: Float = 1.0f,
    val autoSpeakResponses: Boolean = false,
    // Phase 6: Opt-in Personal Memory, Guest/Profile System & Web Search
    val memoryEnabled: Boolean = false,
    val isGuestMode: Boolean = true,
    val profileName: String = "Guest Explorer",
    val profileEmail: String = "",
    val profileBio: String = "",
    val webSearchDefaultEnabled: Boolean = false,
    // Phase 9: Auth, Encrypted Storage, Notifications, Usage & Diagnostics
    val authProvider: AuthProviderType = AuthProviderType.GUEST,
    val reminderNotificationsEnabled: Boolean = true,
    val aiUpdateNotificationsEnabled: Boolean = true,
    val notificationSummaryEnabled: Boolean = false,
    val analyticsEnabled: Boolean = true,
    val lastSyncedAt: Long = 0L,
    // Phase 24: Upgraded Long-Term Memory & Privacy Controls
    val memoryRequireApproval: Boolean = true,
    val memoryCrossChatContextEnabled: Boolean = true,
    val memoryEncryptAtRest: Boolean = true,
    // Phase 28: Natural Low-Latency Voice Conversation Controls
    val selectedTtsVoiceName: String = "",
    val continuousVoiceConversation: Boolean = true,
    val vadEnabled: Boolean = true,
    val vadBargeInEnabled: Boolean = true,
    val vadSensitivity: Float = 0.55f,
    val streamingVoicePlaybackEnabled: Boolean = true,
    // Phase 32: Accessibility Controls
    val textScaleFactor: Float = 1.0f,
    val highContrastEnabled: Boolean = false,
    val reducedMotionEnabled: Boolean = false
) {
    val profileInitials: String
        get() {
            val parts = profileName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> "G"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts[0].first()}${parts[1].first()}".uppercase()
            }
        }
}
