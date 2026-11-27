package com.pikaa.ai.data.ai

import com.example.BuildConfig
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.ResponseStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/**
 * Routes AI requests seamlessly:
 * 1. [GroqVisionProvider] when an image is attached and a Groq API key (`GROQ_API_KEY` or DataStore) is set.
 * 2. [CustomBackendProvider] when `BuildConfig.BACKEND_BASE_URL` is configured.
 * 3. [DirectGeminiKeyProvider] when the user saves a custom Gemini API key in Settings (DataStore).
 * 4. [FirebaseGeminiAiService] (Firebase AI Logic + App Check) as the zero-config default for Chat, Vision, and Image Generation.
 */
class AiProviderRouter(
    private val preferencesRepository: UserPreferencesRepository? = null,
    private val backendBaseUrl: String = BuildConfig.BACKEND_BASE_URL,
    private val buildConfigGroqKey: String = BuildConfig.GROQ_API_KEY,
    private val defaultProviderFactory: () -> AiProvider = { FirebaseGeminiAiService() },
    private val customBackendFactory: (String) -> AiProvider = { url -> CustomBackendProvider(url) },
    private val customKeyProviderFactory: (String) -> AiProvider = { key -> DirectGeminiKeyProvider(key) },
    private val groqVisionProviderFactory: (String) -> AiProvider = { key -> GroqVisionProvider(key) }
) : AiProvider {

    private val defaultProvider: AiProvider by lazy(defaultProviderFactory)
    private val customBackendProvider: AiProvider? by lazy {
        val candidate = backendBaseUrl.trim()
        if (candidate.startsWith("https://", ignoreCase = true) ||
            candidate.startsWith("http://", ignoreCase = true)
        ) {
            customBackendFactory(candidate)
        } else {
            null
        }
    }

    override val providerId: String
        get() = customBackendProvider?.providerId ?: defaultProvider.providerId

    override val displayName: String
        get() = customBackendProvider?.displayName ?: defaultProvider.displayName

    override fun streamResponse(
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String,
        attachedImageBase64: String?
    ): Flow<String> = flow {
        val userGroqKey = preferencesRepository?.getCustomGroqApiKey().orEmpty().trim()
        val effectiveGroqKey = userGroqKey.ifEmpty { buildConfigGroqKey.trim() }

        val provider = when {
            !attachedImageBase64.isNullOrBlank() && effectiveGroqKey.isNotEmpty() -> {
                groqVisionProviderFactory(effectiveGroqKey)
            }
            customBackendProvider != null -> {
                customBackendProvider!!
            }
            else -> {
                val userGeminiKey = preferencesRepository?.getCustomGeminiApiKey().orEmpty().trim()
                if (userGeminiKey.isNotEmpty()) {
                    customKeyProviderFactory(userGeminiKey)
                } else {
                    defaultProvider
                }
            }
        }

        emitAll(
            provider.streamResponse(
                prompt = prompt,
                history = history,
                responseStyle = responseStyle,
                language = language,
                persona = persona,
                customInstructions = customInstructions,
                attachedImageBase64 = attachedImageBase64
            )
        )
    }

    override suspend fun generateOrEditImage(
        prompt: String,
        inputImageBase64: String?
    ): Result<Pair<String, String>> = defaultProvider.generateOrEditImage(
        prompt = prompt,
        inputImageBase64 = inputImageBase64
    )
}
