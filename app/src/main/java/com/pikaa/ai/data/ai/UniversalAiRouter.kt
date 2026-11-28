package com.pikaa.ai.data.ai

import android.util.Log
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.ApiConnectionTestResult
import com.pikaa.ai.domain.model.ApiModelsFetchResult
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.CustomApiConfig
import com.pikaa.ai.domain.model.CustomApiProviderType
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.ResponseStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

private const val TAG = "UniversalAiRouter"

/**
 * Structured API exception carrying clear, user-friendly error messaging and
 * fallback eligibility (e.g., HTTP 429 rate limit or transient failure).
 */
class UniversalAiApiException(
    val httpCode: Int?,
    val isFallbackEligible: Boolean,
    val userFriendlyMessage: String,
    cause: Throwable? = null
) : IOException(userFriendlyMessage, cause)

/**
 * Universal streaming AI router supporting:
 * 1. Any OpenAI-compatible API (`POST {baseUrl}/chat/completions`, `stream = true`, SSE)
 *    including Groq, OpenRouter (`HTTP-Referer` & `X-Title` headers), OpenAI, DeepSeek,
 *    Gemini OpenAI-compatible endpoint, and custom URLs.
 * 2. Native Google Gemini REST SSE (`{baseUrl}/models/{modelId}:streamGenerateContent?alt=sse`).
 * 3. Optional Auto-Fallback across saved [CustomApiConfig] profiles when the active key hits
 *    rate limits (HTTP 429) or fails before emitting content.
 * 4. Seamless fallback to the existing default [fallbackProvider] (Built-in Pikaa AI / Firebase
 *    AI Logic / Backend) whenever no custom API config is active.
 */
class UniversalAiRouter(
    private val configRepository: CustomApiConfigRepository,
    private val fallbackProvider: AiProvider,
    private val streamClient: OkHttpClient = defaultStreamClient(),
    private val probeClient: OkHttpClient = defaultProbeClient()
) : AiProvider {

    override val providerId: String
        get() = configRepository.activeConfigFlow.value?.let { "custom_${it.providerType.name.lowercase()}" }
            ?: fallbackProvider.providerId

    override val displayName: String
        get() = configRepository.activeConfigFlow.value?.shortDisplayLabel
            ?: fallbackProvider.displayName

    override fun streamResponse(
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String,
        attachedImageBase64: String?
    ): Flow<String> = flow {
        val allConfigs = configRepository.getConfigsSnapshot()
        val activeConfig = allConfigs.firstOrNull { it.isActive }

        // If no custom API profile is active, preserve 100% of existing built-in Novexa behavior.
        if (activeConfig == null) {
            emitAll(
                fallbackProvider.streamResponse(
                    prompt = prompt,
                    history = history,
                    responseStyle = responseStyle,
                    language = language,
                    persona = persona,
                    customInstructions = customInstructions,
                    attachedImageBase64 = attachedImageBase64
                )
            )
            return@flow
        }

        val autoFallbackEnabled = configRepository.isAutoFallbackEnabled()
        val candidateChain = buildList {
            add(activeConfig)
            if (autoFallbackEnabled) {
                addAll(
                    allConfigs.filter {
                        it.id != activeConfig.id &&
                            it.baseUrl.isNotBlank() &&
                            it.modelId.isNotBlank()
                    }
                )
            }
        }

        var lastError: Throwable? = null
        for ((index, candidate) in candidateChain.withIndex()) {
            var emittedAnyChunk = false
            try {
                Log.d(
                    TAG,
                    "Streaming via profile='${candidate.name}' type=${candidate.providerType.name} model='${candidate.modelId}' (attempt ${index + 1}/${candidateChain.size})"
                )
                streamWithAuto413Retry(
                    config = candidate,
                    prompt = prompt,
                    history = history,
                    responseStyle = responseStyle,
                    language = language,
                    persona = persona,
                    customInstructions = customInstructions,
                    attachedImageBase64 = attachedImageBase64
                ).collect { chunk ->
                    if (chunk.isNotEmpty()) {
                        emittedAnyChunk = true
                        emit(chunk)
                    }
                }
                return@flow
            } catch (err: Throwable) {
                if (err is CancellationException) throw err
                lastError = err
                val canTryNext = !emittedAnyChunk &&
                    autoFallbackEnabled &&
                    index < candidateChain.lastIndex &&
                    shouldFallbackOnError(err)

                if (canTryNext) {
                    Log.w(
                        TAG,
                        "Profile '${candidate.name}' failed (${err.message}); auto-falling back to '${candidateChain[index + 1].name}'"
                    )
                    continue
                }
                throw mapToFriendlyException(err, candidate)
            }
        }

        throw mapToFriendlyException(
            lastError ?: IOException("No available AI provider responded."),
            activeConfig
        )
    }.flowOn(Dispatchers.IO)

    override suspend fun generateOrEditImage(
        prompt: String,
        inputImageBase64: String?
    ): Result<Pair<String, String>> = fallbackProvider.generateOrEditImage(
        prompt = prompt,
        inputImageBase64 = inputImageBase64
    )

    /**
     * Streams a response strictly against [config] without triggering global auto-fallback,
     * ideal for Phase 26 Multi-Model Chat Comparison where each provider card reports its own
     * live stream or isolated error.
     */
    fun streamResponseForConfig(
        config: CustomApiConfig,
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona = AiPersona.DEFAULT,
        customInstructions: String = "",
        attachedImageBase64: String? = null
    ): Flow<String> = flow {
        try {
            streamWithAuto413Retry(
                config = config,
                prompt = prompt,
                history = history,
                responseStyle = responseStyle,
                language = language,
                persona = persona,
                customInstructions = customInstructions,
                attachedImageBase64 = attachedImageBase64
            ).collect { chunk ->
                if (chunk.isNotEmpty()) emit(chunk)
            }
        } catch (err: Throwable) {
            if (err is CancellationException) throw err
            throw mapToFriendlyException(err, config)
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Fetches available models from `{baseUrl}/models` (supports both OpenAI-compatible
     * `data[].id` and Native Gemini `models[].name`).
     */
    suspend fun fetchAvailableModels(config: CustomApiConfig): ApiModelsFetchResult =
        withContext(Dispatchers.IO) {
            val cleanBaseUrl = validateAndNormalizeBaseUrl(config.baseUrl)
                ?: return@withContext ApiModelsFetchResult(
                    success = false,
                    message = "Enter a valid http:// or https:// Base URL first."
                )
            val cleanKey = config.apiKey.trim()
            if (cleanKey.isEmpty() && config.providerType != CustomApiProviderType.CUSTOM_OPENAI_COMPATIBLE) {
                return@withContext ApiModelsFetchResult(
                    success = false,
                    message = "Enter an API key before fetching models."
                )
            }

            try {
                val modelsUrl = buildModelsEndpoint(cleanBaseUrl)
                val requestBuilder = Request.Builder()
                    .url(modelsUrl)
                    .header("Accept", "application/json")
                    .get()

                applyAuthAndProviderHeaders(
                    builder = requestBuilder,
                    config = config,
                    apiKey = cleanKey
                )

                probeClient.newCall(requestBuilder.build()).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val friendly = buildHttpErrorMessage(
                            code = response.code,
                            rawBody = rawBody,
                            providerName = config.name.ifBlank { config.providerType.displayName }
                        )
                        return@withContext ApiModelsFetchResult(
                            success = false,
                            message = friendly
                        )
                    }

                    val parsed = parseModelsList(rawBody, config.usesNativeGeminiProtocol)
                    if (parsed.isEmpty()) {
                        ApiModelsFetchResult(
                            success = false,
                            message = "Connected, but no chat models were returned. You can still type any Model ID manually."
                        )
                    } else {
                        ApiModelsFetchResult(
                            success = true,
                            models = parsed,
                            message = "Loaded ${parsed.size} models."
                        )
                    }
                }
            } catch (err: Throwable) {
                val mapped = mapToFriendlyException(err, config)
                ApiModelsFetchResult(
                    success = false,
                    message = mapped.userFriendlyMessage
                )
            }
        }

    /**
     * Sends a lightweight test completion request and returns instant connection status + latency.
     */
    suspend fun testConnection(config: CustomApiConfig): ApiConnectionTestResult =
        withContext(Dispatchers.IO) {
            val cleanBaseUrl = validateAndNormalizeBaseUrl(config.baseUrl)
                ?: return@withContext ApiConnectionTestResult(
                    success = false,
                    message = "Invalid Base URL. Use a full https:// or http:// endpoint."
                )
            val cleanModel = config.modelId.trim()
            if (cleanModel.isEmpty()) {
                return@withContext ApiConnectionTestResult(
                    success = false,
                    message = "Please enter or fetch a Model ID first."
                )
            }
            val cleanKey = config.apiKey.trim()
            if (cleanKey.isEmpty() && config.providerType != CustomApiProviderType.CUSTOM_OPENAI_COMPATIBLE) {
                return@withContext ApiConnectionTestResult(
                    success = false,
                    message = "Please enter an API key before testing."
                )
            }

            val startMs = System.currentTimeMillis()
            try {
                val request = if (config.usesNativeGeminiProtocol) {
                    val endpoint = buildNativeGeminiEndpoint(
                        baseUrl = cleanBaseUrl,
                        modelId = cleanModel,
                        streaming = false
                    )
                    val payload = JSONObject().apply {
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("role", "user")
                                    put(
                                        "parts",
                                        JSONArray().put(JSONObject().put("text", "Reply with OK."))
                                    )
                                }
                            )
                        )
                        put(
                            "generationConfig",
                            JSONObject().put("maxOutputTokens", 12)
                        )
                    }
                    Request.Builder()
                        .url(endpoint)
                        .header("x-goog-api-key", cleanKey)
                        .header("Accept", "application/json")
                        .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                        .build()
                } else {
                    val endpoint = buildOpenAiChatCompletionsEndpoint(cleanBaseUrl)
                    val payload = JSONObject().apply {
                        put("model", cleanModel)
                        put("stream", false)
                        put("max_tokens", 12)
                        put(
                            "messages",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("role", "user")
                                    put("content", "Reply with OK.")
                                }
                            )
                        )
                    }
                    val builder = Request.Builder()
                        .url(endpoint)
                        .header("Accept", "application/json")
                        .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    applyAuthAndProviderHeaders(builder, config, cleanKey)
                    builder.build()
                }

                probeClient.newCall(request).execute().use { response ->
                    val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val friendly = buildHttpErrorMessage(
                            code = response.code,
                            rawBody = rawBody,
                            providerName = config.name.ifBlank { config.providerType.displayName }
                        )
                        return@withContext ApiConnectionTestResult(
                            success = false,
                            message = friendly,
                            latencyMs = elapsed
                        )
                    }

                    ApiConnectionTestResult(
                        success = true,
                        message = "Connected! ($cleanModel · ${elapsed}ms)",
                        latencyMs = elapsed
                    )
                }
            } catch (err: Throwable) {
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val mapped = mapToFriendlyException(err, config)
                ApiConnectionTestResult(
                    success = false,
                    message = mapped.userFriendlyMessage,
                    latencyMs = elapsed
                )
            }
        }

    private fun budgetFor(config: CustomApiConfig, hasImage: Boolean): ContextBudget =
        if (config.providerType == CustomApiProviderType.GROQ || hasImage) {
            ContextBudget.COMPACT
        } else {
            ContextBudget.DEFAULT
        }

    private fun isTransientRetryableError(err: Throwable): Boolean = when (err) {
        is CancellationException -> false
        is SSLException -> false
        is UniversalAiApiException -> {
            val code = err.httpCode
            code == 408 || (code != null && code in 500..599) ||
                (code == null && err.cause !is SSLException)
        }
        is SocketTimeoutException,
        is ConnectException,
        is UnknownHostException,
        is IOException -> true
        else -> false
    }

    /**
     * Streams with [budgetFor].
     * - If the upstream API responds with HTTP 413 (Payload Too Large) before emitting any tokens,
     *   automatically retries ONCE using [ContextBudget.MINIMAL_413_RETRY].
     * - If a transient network/DNS/timeout/5xx error occurs before any tokens are emitted,
     *   retries up to [MAX_TRANSIENT_RETRIES] times with cancellation-aware exponential backoff.
     */
    private fun streamWithAuto413Retry(
        config: CustomApiConfig,
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String,
        attachedImageBase64: String?
    ): Flow<String> = flow {
        val primaryBudget = budgetFor(config, !attachedImageBase64.isNullOrBlank())
        var activeBudget = primaryBudget
        var emittedAny = false
        var retried413 = false
        var transientRetries = 0
        val maxTransientRetries = 2
        val backoffDelaysMs = longArrayOf(350L, 900L)

        while (true) {
            currentCoroutineContext().ensureActive()
            try {
                streamWithSingleConfig(
                    config = config,
                    prompt = prompt,
                    history = history,
                    responseStyle = responseStyle,
                    language = language,
                    persona = persona,
                    customInstructions = customInstructions,
                    attachedImageBase64 = attachedImageBase64,
                    budget = activeBudget
                ).collect { chunk ->
                    if (chunk.isNotEmpty()) {
                        emittedAny = true
                        emit(chunk)
                    }
                }
                return@flow
            } catch (err: Throwable) {
                if (err is CancellationException) throw err
                if (!emittedAny && err is UniversalAiApiException && err.httpCode == 413 && !retried413) {
                    retried413 = true
                    activeBudget = ContextBudget.MINIMAL_413_RETRY
                    Log.w(
                        TAG,
                        "HTTP 413 from '${config.name}'; retrying once with minimal context budget."
                    )
                    continue
                }
                if (!emittedAny && transientRetries < maxTransientRetries && isTransientRetryableError(err)) {
                    val delayMs = backoffDelaysMs.getOrElse(transientRetries) { 900L }
                    transientRetries++
                    Log.w(
                        TAG,
                        "Transient failure from '${config.name}' (${err.message}); retry #$transientRetries in ${delayMs}ms."
                    )
                    delay(delayMs)
                    continue
                }
                throw err
            }
        }
    }

    private fun streamWithSingleConfig(
        config: CustomApiConfig,
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String,
        attachedImageBase64: String?,
        budget: ContextBudget
    ): Flow<String> = if (config.usesNativeGeminiProtocol) {
        streamNativeGemini(
            config = config,
            prompt = prompt,
            history = history,
            responseStyle = responseStyle,
            language = language,
            persona = persona,
            customInstructions = customInstructions,
            attachedImageBase64 = attachedImageBase64,
            budget = budget
        )
    } else {
        streamOpenAiCompatible(
            config = config,
            prompt = prompt,
            history = history,
            responseStyle = responseStyle,
            language = language,
            persona = persona,
            customInstructions = customInstructions,
            attachedImageBase64 = attachedImageBase64,
            budget = budget
        )
    }

    private fun streamOpenAiCompatible(
        config: CustomApiConfig,
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String,
        attachedImageBase64: String?,
        budget: ContextBudget
    ): Flow<String> = flow {
        val cleanBaseUrl = validateAndNormalizeBaseUrl(config.baseUrl)
            ?: throw UniversalAiApiException(
                httpCode = null,
                isFallbackEligible = true,
                userFriendlyMessage = "Invalid Endpoint URL for ${config.name}. Update the Base URL in Settings."
            )
        val cleanModel = config.modelId.trim()
        if (cleanModel.isEmpty()) {
            throw UniversalAiApiException(
                httpCode = null,
                isFallbackEligible = true,
                userFriendlyMessage = "Model ID is empty for ${config.name}. Set a model in Settings."
            )
        }
        val cleanKey = config.apiKey.trim()

        val systemText = buildSystemInstructionText(
            responseStyle = responseStyle,
            language = language,
            persona = persona,
            customInstructions = customInstructions,
            maxChars = budget.maxSystemChars
        )
        val trimmedPrompt = trimPromptText(prompt, maxChars = budget.maxPromptChars)
        val normalizedHistory = normalizeContextMessages(history, budget = budget)
        val messagesArray = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemText)
                }
            )
            normalizedHistory.forEach { msg ->
                put(
                    JSONObject().apply {
                        put("role", if (msg.role == MessageRole.USER) "user" else "assistant")
                        put("content", msg.content)
                    }
                )
            }
            if (!attachedImageBase64.isNullOrBlank()) {
                val cleanBase64 = attachedImageBase64
                    .substringAfter("base64,", attachedImageBase64)
                    .trim()
                val contentParts = JSONArray().apply {
                    put(
                        JSONObject().apply {
                            put("type", "text")
                            put("text", trimmedPrompt.ifBlank { "Analyze and describe this image in detail." })
                        }
                    )
                    put(
                        JSONObject().apply {
                            put("type", "image_url")
                            put(
                                "image_url",
                                JSONObject().put("url", "data:image/jpeg;base64,$cleanBase64")
                            )
                        }
                    )
                }
                put(
                    JSONObject().apply {
                        put("role", "user")
                        put("content", contentParts)
                    }
                )
            } else {
                put(
                    JSONObject().apply {
                        put("role", "user")
                        put("content", trimmedPrompt)
                    }
                )
            }
        }

        val payload = JSONObject().apply {
            put("model", cleanModel)
            put("messages", messagesArray)
            put("stream", true)
        }

        val endpoint = buildOpenAiChatCompletionsEndpoint(cleanBaseUrl)
        val requestBuilder = Request.Builder()
            .url(endpoint)
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
        applyAuthAndProviderHeaders(requestBuilder, config, cleanKey)

        val call = streamClient.newCall(requestBuilder.build())
        val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause != null && !call.isCanceled()) {
                call.cancel()
            }
        }
        try {
            currentCoroutineContext().ensureActive()
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val rawErr = response.body?.string()
                    throw UniversalAiApiException(
                        httpCode = response.code,
                        isFallbackEligible = isFallbackHttpCode(response.code),
                        userFriendlyMessage = buildHttpErrorMessage(
                            code = response.code,
                            rawBody = rawErr,
                            providerName = config.name
                        )
                    )
                }

                val body = response.body
                    ?: throw UniversalAiApiException(
                        httpCode = null,
                        isFallbackEligible = true,
                        userFriendlyMessage = "${config.name} returned an empty response body."
                    )

                val contentType = response.header("Content-Type").orEmpty()
                if (contentType.contains("application/json", ignoreCase = true) &&
                    !contentType.contains("text/event-stream", ignoreCase = true)
                ) {
                    // Handle non-streaming JSON fallback gracefully if a custom server ignored stream=true
                    val singleText = extractOpenAiDeltaOrMessage(body.string())
                    if (singleText.isNotEmpty()) emit(singleText)
                    return@use
                }

                body.charStream().buffered().use { reader ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = reader.readLine() ?: break
                        if (line.isBlank() || line.startsWith(":")) continue
                        if (!line.startsWith("data:")) continue

                        val dataPayload = line.removePrefix("data:").trim()
                        if (dataPayload == "[DONE]" || dataPayload.isEmpty()) break

                        val chunk = extractOpenAiDeltaOrMessage(dataPayload)
                        if (chunk.isNotEmpty()) {
                            emit(chunk)
                        }
                    }
                }
            }
        } finally {
            cancelHandle?.dispose()
            if (!call.isCanceled()) {
                call.cancel()
            }
        }
    }

    private fun streamNativeGemini(
        config: CustomApiConfig,
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String,
        attachedImageBase64: String?,
        budget: ContextBudget
    ): Flow<String> = flow {
        val cleanBaseUrl = validateAndNormalizeBaseUrl(config.baseUrl)
            ?: throw UniversalAiApiException(
                httpCode = null,
                isFallbackEligible = true,
                userFriendlyMessage = "Invalid Gemini Base URL for ${config.name}."
            )
        val cleanModel = config.modelId.trim().ifEmpty { CustomApiProviderType.GEMINI.defaultModelId }
        val cleanKey = config.apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw UniversalAiApiException(
                httpCode = 401,
                isFallbackEligible = true,
                userFriendlyMessage = "Invalid API Key (401): Gemini API key is missing for ${config.name}."
            )
        }

        val trimmedPrompt = trimPromptText(prompt, maxChars = budget.maxPromptChars)
        val normalizedHistory = normalizeContextMessages(history, budget = budget)
        val contentsArray = JSONArray().apply {
            normalizedHistory.forEach { msg ->
                put(
                    JSONObject().apply {
                        put("role", if (msg.role == MessageRole.USER) "user" else "model")
                        put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", msg.content))
                        )
                    }
                )
            }
            val currentParts = JSONArray().apply {
                if (!attachedImageBase64.isNullOrBlank()) {
                    val cleanBase64 = attachedImageBase64
                        .substringAfter("base64,", attachedImageBase64)
                        .trim()
                    put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject().apply {
                                put("mime_type", "image/jpeg")
                                put("data", cleanBase64)
                            }
                        )
                    )
                }
                put(
                    JSONObject().put(
                        "text",
                        trimmedPrompt.ifBlank { "Analyze and describe this image in detail." }
                    )
                )
            }
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", currentParts)
                }
            )
        }

        val systemText = buildSystemInstructionText(
            responseStyle = responseStyle,
            language = language,
            persona = persona,
            customInstructions = customInstructions,
            maxChars = budget.maxSystemChars
        )

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemText))
                )
            )
            put("contents", contentsArray)
        }

        val endpoint = buildNativeGeminiEndpoint(
            baseUrl = cleanBaseUrl,
            modelId = cleanModel,
            streaming = true
        )
        val request = Request.Builder()
            .url(endpoint)
            .header("x-goog-api-key", cleanKey)
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call = streamClient.newCall(request)
        val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause != null && !call.isCanceled()) {
                call.cancel()
            }
        }
        try {
            currentCoroutineContext().ensureActive()
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val rawErr = response.body?.string()
                    throw UniversalAiApiException(
                        httpCode = response.code,
                        isFallbackEligible = isFallbackHttpCode(response.code),
                        userFriendlyMessage = buildHttpErrorMessage(
                            code = response.code,
                            rawBody = rawErr,
                            providerName = config.name
                        )
                    )
                }

                val body = response.body
                    ?: throw UniversalAiApiException(
                        httpCode = null,
                        isFallbackEligible = true,
                        userFriendlyMessage = "${config.name} returned an empty response body."
                    )

                body.charStream().buffered().use { reader ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = reader.readLine() ?: break
                        if (line.isBlank() || !line.startsWith("data:")) continue

                        val dataPayload = line.removePrefix("data:").trimStart()
                        if (dataPayload == "[DONE]" || dataPayload.isEmpty()) break

                        val chunk = extractGeminiCandidateText(dataPayload)
                        if (chunk.isNotEmpty()) {
                            emit(chunk)
                        }
                    }
                }
            }
        } finally {
            cancelHandle?.dispose()
            if (!call.isCanceled()) {
                call.cancel()
            }
        }
    }

    private fun applyAuthAndProviderHeaders(
        builder: Request.Builder,
        config: CustomApiConfig,
        apiKey: String
    ) {
        if (config.usesNativeGeminiProtocol) {
            if (apiKey.isNotEmpty()) {
                builder.header("x-goog-api-key", apiKey)
            }
        } else {
            if (apiKey.isNotEmpty()) {
                builder.header("Authorization", "Bearer $apiKey")
            }
            if (config.providerType == CustomApiProviderType.OPENROUTER ||
                config.baseUrl.contains("openrouter.ai", ignoreCase = true)
            ) {
                builder.header("HTTP-Referer", "https://novexa.ai")
                builder.header("X-Title", "Novexa")
            }
        }
    }

    private fun validateAndNormalizeBaseUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val parsed = trimmed.toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "https" && parsed.scheme != "http") return null
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
        if (parsed.host.isBlank()) return null
        return trimmed
    }

    private fun buildOpenAiChatCompletionsEndpoint(baseUrl: String): String {
        val clean = baseUrl.trimEnd('/')
        return if (clean.endsWith("/chat/completions", ignoreCase = true)) {
            clean
        } else {
            "$clean/chat/completions"
        }
    }

    private fun buildModelsEndpoint(baseUrl: String): String {
        val clean = baseUrl.trimEnd('/')
        return when {
            clean.endsWith("/chat/completions", ignoreCase = true) ->
                clean.removeSuffix("/chat/completions") + "/models"
            clean.endsWith("/models", ignoreCase = true) ->
                clean
            else ->
                "$clean/models"
        }
    }

    private fun buildNativeGeminiEndpoint(
        baseUrl: String,
        modelId: String,
        streaming: Boolean
    ): String {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanModel = modelId.trim().removePrefix("models/")
        val encodedModel = URLEncoder.encode(cleanModel, "UTF-8").replace("+", "%20")
        val action = if (streaming) "streamGenerateContent?alt=sse" else "generateContent"
        return "$cleanBase/models/$encodedModel:$action"
    }

    private fun parseModelsList(rawBody: String, isNativeGemini: Boolean): List<String> =
        runCatching {
            val root = JSONObject(rawBody)
            val result = LinkedHashSet<String>()

            // Standard OpenAI format: { "data": [ { "id": "..." } ] }
            root.optJSONArray("data")?.let { dataArray ->
                for (i in 0 until dataArray.length()) {
                    val item = dataArray.optJSONObject(i) ?: continue
                    val id = item.optString("id", "").trim()
                    if (id.isNotEmpty()) result.add(id)
                }
            }

            // Native Google Gemini format: { "models": [ { "name": "models/gemini-2.5-flash", "supportedGenerationMethods": [...] } ] }
            if (isNativeGemini || result.isEmpty()) {
                root.optJSONArray("models")?.let { modelsArray ->
                    for (i in 0 until modelsArray.length()) {
                        val item = modelsArray.optJSONObject(i) ?: continue
                        val methods = item.optJSONArray("supportedGenerationMethods")
                        val supportsGenerate = if (methods == null) {
                            true
                        } else {
                            (0 until methods.length()).any { idx ->
                                methods.optString(idx).contains("generateContent", ignoreCase = true)
                            }
                        }
                        if (!supportsGenerate) continue
                        val name = item.optString("name", "").trim().removePrefix("models/")
                        if (name.isNotEmpty()) result.add(name)
                    }
                }
            }

            result.sorted().take(120)
        }.getOrDefault(emptyList())

    private fun extractOpenAiDeltaOrMessage(rawJson: String): String = runCatching {
        val root = JSONObject(rawJson)
        val choices = root.optJSONArray("choices") ?: return ""
        val first = choices.optJSONObject(0) ?: return ""
        val delta = first.optJSONObject("delta")
        if (delta != null) {
            val content = delta.optString("content", "")
            if (content.isNotEmpty() && content != "null") return content
            // Some reasoning models stream reasoning_content; ignore unless content empty? Keep content only to avoid clutter.
        }
        val message = first.optJSONObject("message")
        if (message != null) {
            val content = message.optString("content", "")
            if (content.isNotEmpty() && content != "null") return content
        }
        first.optString("text", "")
    }.getOrDefault("")

    private fun extractGeminiCandidateText(rawJson: String): String = runCatching {
        val root = JSONObject(rawJson)
        val candidates = root.optJSONArray("candidates") ?: return ""
        val firstCandidate = candidates.optJSONObject(0) ?: return ""
        val content = firstCandidate.optJSONObject("content") ?: return ""
        val parts = content.optJSONArray("parts") ?: return ""
        buildString {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (!part.optBoolean("thought", false)) {
                    append(part.optString("text", ""))
                }
            }
        }
    }.getOrDefault("")

    private fun isFallbackHttpCode(code: Int): Boolean =
        code == 429 || code == 413 || code == 402 || code == 408 || code >= 500 || code == 401 || code == 403 || code == 404

    private fun shouldFallbackOnError(err: Throwable): Boolean = when (err) {
        is UniversalAiApiException -> err.isFallbackEligible
        is SocketTimeoutException,
        is ConnectException,
        is UnknownHostException,
        is IOException -> true
        else -> false
    }

    private fun mapToFriendlyException(
        err: Throwable,
        config: CustomApiConfig
    ): UniversalAiApiException {
        if (err is UniversalAiApiException) return err
        val providerLabel = config.name.ifBlank { config.providerType.displayName }
        return when (err) {
            is UnknownHostException, is ConnectException -> UniversalAiApiException(
                httpCode = null,
                isFallbackEligible = true,
                userFriendlyMessage = "Network Offline or Host Unreachable: Could not reach $providerLabel. Check your internet connection and Base URL.",
                cause = err
            )
            is SocketTimeoutException -> UniversalAiApiException(
                httpCode = 408,
                isFallbackEligible = true,
                userFriendlyMessage = "Connection Timed Out: $providerLabel took too long to respond.",
                cause = err
            )
            is SSLException -> UniversalAiApiException(
                httpCode = null,
                isFallbackEligible = true,
                userFriendlyMessage = "Secure HTTPS handshake failed for $providerLabel. Verify the endpoint URL.",
                cause = err
            )
            else -> UniversalAiApiException(
                httpCode = null,
                isFallbackEligible = true,
                userFriendlyMessage = err.message?.take(200)?.ifBlank { null }
                    ?: "Request to $providerLabel failed. Please verify your API settings.",
                cause = err
            )
        }
    }

    private fun buildHttpErrorMessage(
        code: Int,
        rawBody: String?,
        providerName: String
    ): String {
        val serverDetail = extractSafeErrorDetail(rawBody)
        val suffix = if (serverDetail.isNotBlank()) " ($serverDetail)" else ""
        return when (code) {
            401, 403 -> "Invalid API Key ($code): $providerName rejected your credentials.$suffix"
            413 -> "Request Too Large (413): This prompt or conversation exceeded $providerName's size limit. Try shortening your message or starting a new chat, then tap Retry.$suffix"
            429 -> "Rate Limit Exceeded (429): $providerName quota or rate limit reached.$suffix"
            404 -> "Invalid Model or Endpoint URL (404): Verify the Model ID and Base URL for $providerName.$suffix"
            400 -> "Bad Request (400) from $providerName: Check your Model ID or request format.$suffix"
            402 -> "Insufficient Credits (402) on $providerName.$suffix"
            in 500..599 -> "Server Error ($code) on $providerName: Provider is temporarily unavailable.$suffix"
            else -> "$providerName returned HTTP $code.$suffix"
        }
    }

    private fun extractSafeErrorDetail(rawBody: String?): String {
        if (rawBody.isNullOrBlank()) return ""
        val extracted = runCatching {
            val root = JSONObject(rawBody)
            val errObj = root.optJSONObject("error")
            when {
                errObj != null -> errObj.optString("message", "").ifBlank { errObj.optString("type", "") }
                root.has("message") -> root.optString("message", "")
                root.has("detail") -> root.optString("detail", "")
                else -> ""
            }
        }.getOrDefault("")
        // Sanitize so no accidental secret echo appears in UI
        return extracted
            .replace(com.pikaa.ai.ui.components.FastRegex.SECRET_REDACT, "[REDACTED]")
            .trim()
            .take(140)
    }

    companion object {
        private const val MAX_CONTEXT_MESSAGES = 10
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultStreamClient(): OkHttpClient =
            com.pikaa.ai.data.network.SharedHttpClient.newClientBuilder(
                connectTimeoutSeconds = 20L,
                writeTimeoutSeconds = 20L,
                readTimeoutSeconds = 90L,
                retryOnConnectionFailure = true
            ).build()

        private fun defaultProbeClient(): OkHttpClient =
            com.pikaa.ai.data.network.SharedHttpClient.newClientBuilder(
                connectTimeoutSeconds = 12L,
                writeTimeoutSeconds = 12L,
                readTimeoutSeconds = 20L,
                retryOnConnectionFailure = true
            ).build()
    }
}
