package com.pikaa.ai.data.ai

import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.MessageStatus
import com.pikaa.ai.domain.model.ResponseStyle
import kotlinx.coroutines.flow.Flow

/**
 * Clean abstraction for streaming AI chat, multimodal Vision (Base64 image Q&A),
 * and AI Image Generation / Editing.
 */
interface AiProvider {
    val providerId: String
    val displayName: String

    fun streamResponse(
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona = AiPersona.DEFAULT,
        customInstructions: String = "",
        attachedImageBase64: String? = null
    ): Flow<String>

    suspend fun generateOrEditImage(
        prompt: String,
        inputImageBase64: String? = null
    ): Result<Pair<String, String>> = Result.failure(
        UnsupportedOperationException("Image generation is handled by the primary Gemini image model.")
    )
}

/**
 * Explicit payload budget to prevent HTTP 413 (Payload Too Large) across providers
 * with varying context and request-body limits (e.g., Groq, OpenRouter, custom servers).
 */
data class ContextBudget(
    val maxMessages: Int,
    val maxTotalHistoryChars: Int,
    val maxSingleMessageChars: Int,
    val maxSystemChars: Int,
    val maxPromptChars: Int
) {
    companion object {
        val DEFAULT = ContextBudget(
            maxMessages = 8,
            maxTotalHistoryChars = 10_000,
            maxSingleMessageChars = 2_400,
            maxSystemChars = 2_200,
            maxPromptChars = 12_000
        )

        val COMPACT = ContextBudget(
            maxMessages = 6,
            maxTotalHistoryChars = 5_500,
            maxSingleMessageChars = 1_500,
            maxSystemChars = 1_600,
            maxPromptChars = 8_000
        )

        val MINIMAL_413_RETRY = ContextBudget(
            maxMessages = 2,
            maxTotalHistoryChars = 1_600,
            maxSingleMessageChars = 800,
            maxSystemChars = 1_000,
            maxPromptChars = 4_000
        )
    }
}

internal fun trimSystemInstructionText(
    raw: String,
    maxChars: Int = ContextBudget.DEFAULT.maxSystemChars
): String {
    val clean = raw.trim()
    if (clean.length <= maxChars) return clean
    return clean.take((maxChars - 1).coerceAtLeast(120)).trimEnd() + "…"
}

/**
 * Safely trims an oversized prompt while preserving both the opening context
 * and the final user question/instructions so intent is never lost.
 */
internal fun trimPromptText(
    raw: String,
    maxChars: Int = ContextBudget.DEFAULT.maxPromptChars
): String {
    val clean = raw.trim()
    if (clean.length <= maxChars) return clean
    val marker = "\n\n[…trimmed for request size limit…]\n\n"
    val available = (maxChars - marker.length).coerceAtLeast(200)
    val headLen = (available * 0.55f).toInt().coerceAtLeast(100)
    val tailLen = (available - headLen).coerceAtLeast(100)
    return clean.take(headLen).trimEnd() + marker + clean.takeLast(tailLen).trimStart()
}

internal fun buildSystemInstructionText(
    responseStyle: ResponseStyle,
    language: AppLanguage,
    persona: AiPersona,
    customInstructions: String,
    maxChars: Int = ContextBudget.DEFAULT.maxSystemChars
): String {
    val styleGuidance = when (responseStyle) {
        ResponseStyle.BALANCED -> "Provide clear, helpful, well-structured responses."
        ResponseStyle.CONCISE -> "Be brief, direct, and concise. Avoid unnecessary filler."
        ResponseStyle.CREATIVE -> "Be imaginative, expressive, and offer fresh creative angles."
        ResponseStyle.TECHNICAL -> "Prioritize technical precision, clean code examples, and engineering depth."
    }
    val languageGuidance = if (language == AppLanguage.ENGLISH) {
        "Respond in English unless the user writes in another language."
    } else {
        "Prefer responding in ${language.displayName} (${language.nativeLabel}) unless the user explicitly asks for another language."
    }
    val customPart = customInstructions.trim().takeIf { it.isNotEmpty() }?.let {
        "\nAdditional user instructions: ${it.take(900)}"
    }.orEmpty()

    val full = "${persona.systemPrompt} $styleGuidance $languageGuidance " +
        "Use clean Markdown formatting (headings, bullet lists, tables, and fenced code blocks) when helpful. " +
        "When presenting numerical comparisons, trends, or breakdowns that benefit from a visual chart, you may include a fenced ```chart JSON block like " +
        "{\"type\":\"bar\",\"title\":\"Chart Title\",\"labels\":[\"A\",\"B\"],\"values\":[10,20]} (supported types: bar, line, pie).$customPart"
    return trimSystemInstructionText(full, maxChars = maxChars)
}

/**
 * Keeps up to [budget.maxMessages] valid non-empty messages within [budget.maxTotalHistoryChars],
 * normalized to strict USER/ASSISTANT alternation starting with USER and ending with ASSISTANT
 * before the current user prompt.
 */
internal fun normalizeContextMessages(
    history: List<ChatMessage>,
    budget: ContextBudget = ContextBudget.DEFAULT
): List<ChatMessage> {
    val filtered = history
        .filter { msg ->
            msg.content.isNotBlank() &&
                msg.status != MessageStatus.ERROR &&
                msg.status != MessageStatus.GENERATING
        }
        .takeLast(budget.maxMessages.coerceAtLeast(0))

    val normalized = mutableListOf<ChatMessage>()
    for (msg in filtered) {
        val trimmedContent = if (msg.content.length > budget.maxSingleMessageChars) {
            msg.content.take((budget.maxSingleMessageChars - 1).coerceAtLeast(64)).trimEnd() + "…"
        } else {
            msg.content
        }
        val compactMsg = if (trimmedContent !== msg.content || msg.attachedImageBase64 != null) {
            // Never resend old Base64 image blobs inside text history turns
            msg.copy(content = trimmedContent, attachedImageBase64 = null)
        } else {
            msg
        }
        if (normalized.isEmpty()) {
            if (compactMsg.role == MessageRole.USER) {
                normalized.add(compactMsg)
            }
        } else if (normalized.last().role != compactMsg.role) {
            normalized.add(compactMsg)
        } else {
            normalized[normalized.lastIndex] = compactMsg
        }
    }
    if (normalized.lastOrNull()?.role == MessageRole.USER) {
        normalized.removeAt(normalized.lastIndex)
    }

    if (normalized.isEmpty() || budget.maxTotalHistoryChars <= 0) {
        return emptyList()
    }

    // Walk backwards in USER+ASSISTANT pairs to prioritize the most recent turns within char budget
    val keptReversed = mutableListOf<ChatMessage>()
    var usedChars = 0
    var idx = normalized.lastIndex
    while (idx >= 1) {
        val assistantMsg = normalized[idx]
        val userMsg = normalized[idx - 1]
        val pairChars = userMsg.content.length + assistantMsg.content.length
        if (usedChars + pairChars <= budget.maxTotalHistoryChars) {
            keptReversed.add(assistantMsg)
            keptReversed.add(userMsg)
            usedChars += pairChars
            idx -= 2
        } else {
            break
        }
    }
    return keptReversed.asReversed()
}

/**
 * Legacy convenience overload preserving call compatibility while enforcing character limits.
 */
internal fun normalizeContextMessages(
    history: List<ChatMessage>,
    maxMessages: Int
): List<ChatMessage> = normalizeContextMessages(
    history = history,
    budget = ContextBudget.DEFAULT.copy(maxMessages = maxMessages)
)
