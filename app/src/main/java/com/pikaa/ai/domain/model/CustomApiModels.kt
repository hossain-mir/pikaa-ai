package com.pikaa.ai.domain.model

import java.util.UUID

/**
 * Supported AI API provider presets and custom OpenAI-compatible endpoints.
 */
enum class CustomApiProviderType(
    val displayName: String,
    val shortChipLabel: String,
    val defaultBaseUrl: String,
    val defaultModelId: String,
    val suggestedModels: List<String>,
    val isNativeGeminiByDefault: Boolean = false
) {
    GROQ(
        displayName = "Groq",
        shortChipLabel = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModelId = "llama-3.3-70b-versatile",
        suggestedModels = listOf(
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant",
            "meta-llama/llama-4-scout-17b-16e-instruct",
            "mixtral-8x7b-32768",
            "gemma2-9b-it"
        )
    ),
    GEMINI(
        displayName = "Google Gemini",
        shortChipLabel = "Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModelId = "gemini-2.5-flash",
        suggestedModels = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            "gemini-2.0-flash",
            "gemini-2.0-flash-lite"
        ),
        isNativeGeminiByDefault = true
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        shortChipLabel = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModelId = "meta-llama/llama-3.3-70b-instruct:free",
        suggestedModels = listOf(
            "meta-llama/llama-3.3-70b-instruct:free",
            "deepseek/deepseek-r1:free",
            "google/gemini-2.0-flash-exp:free",
            "openai/gpt-4o-mini",
            "anthropic/claude-3.5-sonnet"
        )
    ),
    OPENAI(
        displayName = "OpenAI",
        shortChipLabel = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModelId = "gpt-4o-mini",
        suggestedModels = listOf(
            "gpt-4o-mini",
            "gpt-4o",
            "gpt-4.1-mini",
            "o4-mini"
        )
    ),
    DEEPSEEK(
        displayName = "DeepSeek",
        shortChipLabel = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModelId = "deepseek-chat",
        suggestedModels = listOf(
            "deepseek-chat",
            "deepseek-reasoner"
        )
    ),
    CUSTOM_OPENAI_COMPATIBLE(
        displayName = "Custom URL",
        shortChipLabel = "Custom URL",
        defaultBaseUrl = "",
        defaultModelId = "",
        suggestedModels = emptyList()
    );

    companion object {
        fun fromStored(value: String?): CustomApiProviderType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
                ?: CUSTOM_OPENAI_COMPATIBLE
    }
}

/**
 * User-configured AI API profile.
 * [apiKey] is stored exclusively in hardware-backed Android Keystore AES-256-GCM encryption
 * and hydrated in memory only when needed.
 */
data class CustomApiConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val providerType: CustomApiProviderType,
    val baseUrl: String,
    val apiKey: String = "",
    val modelId: String,
    val isActive: Boolean = false
) {
    /**
     * Uses Native Google Gemini REST (`:streamGenerateContent?alt=sse`) unless the user
     * explicitly configured Gemini's OpenAI-compatible URL (`/openai`).
     */
    val usesNativeGeminiProtocol: Boolean
        get() = providerType == CustomApiProviderType.GEMINI &&
            !baseUrl.contains("/openai", ignoreCase = true)

    val shortDisplayLabel: String
        get() {
            val cleanModel = modelId.substringAfterLast('/').take(24)
            return if (cleanModel.isNotBlank()) "$name · $cleanModel" else name
        }
}

data class ApiConnectionTestResult(
    val success: Boolean,
    val message: String,
    val latencyMs: Long = 0L
)

data class ApiModelsFetchResult(
    val success: Boolean,
    val models: List<String> = emptyList(),
    val message: String = ""
)
