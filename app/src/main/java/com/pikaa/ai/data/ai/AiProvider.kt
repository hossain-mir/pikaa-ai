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

internal fun buildSystemInstructionText(
    responseStyle: ResponseStyle,
    language: AppLanguage,
    persona: AiPersona,
    customInstructions: String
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
        "\nAdditional user instructions: $it"
    }.orEmpty()

    return "${persona.systemPrompt} $styleGuidance $languageGuidance " +
        "Use clean Markdown formatting (headings, bullet lists, tables, and fenced code blocks) when helpful. " +
        "When presenting numerical comparisons, trends, or breakdowns that benefit from a visual chart, you may include a fenced ```chart JSON block like " +
        "{\"type\":\"bar\",\"title\":\"Chart Title\",\"labels\":[\"A\",\"B\"],\"values\":[10,20]} (supported types: bar, line, pie).$customPart"
}

/**
 * Keeps up to [maxMessages] valid non-empty messages, normalized to strict user/assistant
 * alternation starting with USER and ending with ASSISTANT before the current user prompt.
 */
internal fun normalizeContextMessages(
    history: List<ChatMessage>,
    maxMessages: Int = 10
): List<ChatMessage> {
    val filtered = history
        .filter { msg ->
            msg.content.isNotBlank() &&
                msg.status != MessageStatus.ERROR &&
                msg.status != MessageStatus.GENERATING
        }
        .takeLast(maxMessages)

    val normalized = mutableListOf<ChatMessage>()
    for (msg in filtered) {
        if (normalized.isEmpty()) {
            if (msg.role == MessageRole.USER) {
                normalized.add(msg)
            }
        } else if (normalized.last().role != msg.role) {
            normalized.add(msg)
        } else {
            normalized[normalized.lastIndex] = msg
        }
    }
    if (normalized.lastOrNull()?.role == MessageRole.USER) {
        normalized.removeAt(normalized.lastIndex)
    }
    return normalized
}
