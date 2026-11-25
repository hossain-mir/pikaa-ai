package com.example.data.local

/**
 * Centralized AI Model Configuration for HANIYA AI.
 *
 * Ensures all API requests, fallback strategies, UI model selectors,
 * and preference defaults use valid, currently supported models on Groq and other providers.
 */
object AiModelRegistry {

    // ==========================================
    // DEFAULT & FALLBACK MODELS
    // ==========================================
    const val DEFAULT_GROQ_MODEL = "openai/gpt-oss-120b"
    const val FALLBACK_GROQ_MODEL = "openai/gpt-oss-20b"

    const val DEFAULT_OPENAI_MODEL = "gpt-4o-mini"
    const val FALLBACK_OPENAI_MODEL = "gpt-4o"

    const val DEFAULT_OPENROUTER_MODEL = "meta-llama/llama-3.3-70b-instruct"
    const val DEFAULT_OPENROUTER_VISION_MODEL = "meta-llama/llama-3.2-11b-vision-instruct"

    const val DEFAULT_GEMINI_MODEL = "gemini-1.5-flash"
    const val DEFAULT_ANTHROPIC_MODEL = "claude-3-5-sonnet-20241022"

    // ==========================================
    // UNSUPPORTED / DEPRECATED GROQ MODELS
    // ==========================================
    private val DEPRECATED_GROQ_MODEL_KEYWORDS = listOf(
        "llama-3.1-70b-versatile",
        "llama-3.3-70b-versatile",
        "llama-3.1-70b",
        "llama-3.3-70b",
        "llama-70b",
        "llama3-70b",
        "llama3-8b",
        "mixtral-8x7b",
        "gemma-7b",
        "versatile"
    )

    /**
     * Checks if a model ID matches any deprecated or decommissioned models.
     */
    fun isDeprecated(modelId: String?, provider: String = SecurePreferences.PROVIDER_GROQ): Boolean {
        if (modelId.isNullOrBlank()) return false
        val clean = modelId.trim().lowercase()
        return if (provider.equals(SecurePreferences.PROVIDER_GROQ, ignoreCase = true)) {
            DEPRECATED_GROQ_MODEL_KEYWORDS.any { clean.contains(it) }
        } else {
            clean.contains("versatile")
        }
    }

    /**
     * Resolves the default model for a given provider.
     */
    fun getDefaultModelForProvider(provider: String): String {
        return when (provider.lowercase()) {
            SecurePreferences.PROVIDER_OPENAI -> DEFAULT_OPENAI_MODEL
            SecurePreferences.PROVIDER_GEMINI -> DEFAULT_GEMINI_MODEL
            SecurePreferences.PROVIDER_ANTHROPIC -> DEFAULT_ANTHROPIC_MODEL
            SecurePreferences.PROVIDER_OPENROUTER -> DEFAULT_OPENROUTER_MODEL
            else -> DEFAULT_GROQ_MODEL
        }
    }

    /**
     * Resolves the fallback model for a given provider.
     */
    fun getFallbackModelForProvider(provider: String): String {
        return when (provider.lowercase()) {
            SecurePreferences.PROVIDER_OPENAI -> FALLBACK_OPENAI_MODEL
            else -> FALLBACK_GROQ_MODEL
        }
    }

    /**
     * Sanitizes and validates a model ID string.
     * Automatically replaces blank or deprecated models with the centralized default.
     */
    fun sanitizeModel(rawModel: String?, provider: String = SecurePreferences.PROVIDER_GROQ): String {
        if (rawModel.isNullOrBlank()) return getDefaultModelForProvider(provider)
        val clean = rawModel.replace("\"", "").replace("'", "").replace("`", "").trim()
        if (clean.isBlank() || isDeprecated(clean, provider)) {
            return getDefaultModelForProvider(provider)
        }
        return clean
    }

    /**
     * Returns human-readable display name for standard models.
     */
    fun getDisplayName(modelId: String): String {
        val clean = sanitizeModel(modelId)
        return when {
            clean == DEFAULT_GROQ_MODEL -> "GPT-OSS 120B (Default)"
            clean == FALLBACK_GROQ_MODEL -> "GPT-OSS 20B (Fast Fallback)"
            clean == DEFAULT_OPENAI_MODEL -> "GPT-4o Mini"
            clean == FALLBACK_OPENAI_MODEL -> "GPT-4o"
            clean == DEFAULT_GEMINI_MODEL -> "Gemini 1.5 Flash"
            clean == DEFAULT_ANTHROPIC_MODEL -> "Claude 3.5 Sonnet"
            else -> clean
        }
    }

    /**
     * Centralized catalog of standard supported models for UI selectors.
     */
    fun getStandardCatalog(
        activeProvider: String,
        activeModelId: String,
        isGroqEnabled: Boolean = true,
        isOpenAiEnabled: Boolean = false,
        isGeminiEnabled: Boolean = false,
        isAnthropicEnabled: Boolean = false,
        isOpenRouterEnabled: Boolean = false
    ): List<AiModelConfig> {
        val currentModel = sanitizeModel(activeModelId, activeProvider)

        return listOf(
            AiModelConfig(
                id = "groq_gpt_oss_120b",
                providerId = SecurePreferences.PROVIDER_GROQ,
                modelId = DEFAULT_GROQ_MODEL,
                displayName = "GPT-OSS 120B",
                isEnabled = isGroqEnabled,
                isDefault = activeProvider == SecurePreferences.PROVIDER_GROQ && currentModel == DEFAULT_GROQ_MODEL
            ),
            AiModelConfig(
                id = "groq_gpt_oss_20b",
                providerId = SecurePreferences.PROVIDER_GROQ,
                modelId = FALLBACK_GROQ_MODEL,
                displayName = "GPT-OSS 20B",
                isEnabled = isGroqEnabled,
                isDefault = activeProvider == SecurePreferences.PROVIDER_GROQ && currentModel == FALLBACK_GROQ_MODEL
            ),
            AiModelConfig(
                id = "openai_gpt4o_mini",
                providerId = SecurePreferences.PROVIDER_OPENAI,
                modelId = DEFAULT_OPENAI_MODEL,
                displayName = "GPT-4o Mini",
                isEnabled = isOpenAiEnabled,
                isDefault = activeProvider == SecurePreferences.PROVIDER_OPENAI && currentModel == DEFAULT_OPENAI_MODEL
            ),
            AiModelConfig(
                id = "openai_gpt4o",
                providerId = SecurePreferences.PROVIDER_OPENAI,
                modelId = FALLBACK_OPENAI_MODEL,
                displayName = "GPT-4o",
                isEnabled = isOpenAiEnabled,
                isDefault = activeProvider == SecurePreferences.PROVIDER_OPENAI && currentModel == FALLBACK_OPENAI_MODEL
            ),
            AiModelConfig(
                id = "gemini_15_flash",
                providerId = SecurePreferences.PROVIDER_GEMINI,
                modelId = DEFAULT_GEMINI_MODEL,
                displayName = "Gemini 1.5 Flash",
                isEnabled = isGeminiEnabled,
                isDefault = activeProvider == SecurePreferences.PROVIDER_GEMINI && currentModel == DEFAULT_GEMINI_MODEL
            ),
            AiModelConfig(
                id = "anthropic_claude35_sonnet",
                providerId = SecurePreferences.PROVIDER_ANTHROPIC,
                modelId = DEFAULT_ANTHROPIC_MODEL,
                displayName = "Claude 3.5 Sonnet",
                isEnabled = isAnthropicEnabled,
                isDefault = activeProvider == SecurePreferences.PROVIDER_ANTHROPIC && currentModel == DEFAULT_ANTHROPIC_MODEL
            )
        )
    }
}
