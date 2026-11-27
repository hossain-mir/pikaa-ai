package com.pikaa.ai.domain.model

import java.util.UUID

/**
 * Phase 26: Domain models for Multi-Model Chat Comparison.
 * Supports comparing built-in Pikaa Gemini models and any user-configured CustomApiConfig
 * profiles side by side with parallel streaming, latency metrics, isolated retries, and
 * preferred-response selection.
 */
sealed class CompareTargetSource {
    data class BuiltInGemini(val modelName: String) : CompareTargetSource()
    data class CustomProfile(val config: CustomApiConfig) : CompareTargetSource()
}

data class CompareModelTarget(
    val id: String,
    val displayName: String,
    val providerBadge: String,
    val modelId: String,
    val accentHex: String,
    val source: CompareTargetSource,
    val isAvailable: Boolean = true,
    val availabilityWarning: String? = null
)

enum class CompareSlotStatus {
    IDLE,
    STREAMING,
    COMPLETED,
    ERROR,
    STOPPED
}

data class CompareModelResponse(
    val target: CompareModelTarget,
    val status: CompareSlotStatus = CompareSlotStatus.IDLE,
    val content: String = "",
    val errorMessage: String? = null,
    val startedAtMs: Long = System.currentTimeMillis(),
    val firstTokenLatencyMs: Long? = null,
    val totalDurationMs: Long? = null,
    val wordCount: Int = 0,
    val isPreferred: Boolean = false
)

data class ComparisonRound(
    val id: String = UUID.randomUUID().toString(),
    val prompt: String,
    val createdAt: Long = System.currentTimeMillis(),
    val responses: List<CompareModelResponse>
) {
    val preferredResponse: CompareModelResponse?
        get() = responses.firstOrNull { it.isPreferred }

    val isAnyStreaming: Boolean
        get() = responses.any { it.status == CompareSlotStatus.STREAMING }
}

enum class CompareLayoutMode {
    SIDE_BY_SIDE,
    STACKED
}

data class CompareStarterPrompt(
    val id: String,
    val badge: String,
    val title: String,
    val prompt: String
)
