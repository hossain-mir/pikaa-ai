package com.pikaa.ai.data.ai

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.pikaa.ai.data.vision.ImageVisionProcessor
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.ImageAspectRatio
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.WebSearchResponse
import com.pikaa.ai.domain.model.WebSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val TAG = "CustomBackendProvider"

/**
 * Unified client for Pikaa AI's FastAPI backend (`BACKEND_BASE_URL`), cleanly supporting:
 * - `POST /chat` (SSE streaming completions with Groq primary + Gemini fallback)
 * - `POST /search` (sanitized web search results and source links)
 * - `POST /generate-image` (text-to-image and Base64 image editing)
 * - `POST /sync` (encrypted account conversation & preference sync checkpoint)
 */
class CustomBackendProvider(
    private val baseUrl: String,
    private val accessTokenProvider: () -> String = { "" },
    private val client: OkHttpClient = defaultClient()
) : AiProvider {

    override val providerId: String = "custom_backend"
    override val displayName: String = "Novexa Server · Live"

    private val normalizedBaseUrl: String = baseUrl.trim().trimEnd('/')

    val isConfigured: Boolean
        get() = normalizedBaseUrl.startsWith("https://", ignoreCase = true) ||
            normalizedBaseUrl.startsWith("http://", ignoreCase = true)

    override fun streamResponse(
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String,
        attachedImageBase64: String?
    ): Flow<String> = flow {
        val initialBudget = if (!attachedImageBase64.isNullOrBlank()) ContextBudget.COMPACT else ContextBudget.DEFAULT
        var emittedAny = false
        try {
            streamOnce(
                prompt = prompt,
                history = history,
                responseStyle = responseStyle,
                language = language,
                persona = persona,
                customInstructions = customInstructions,
                attachedImageBase64 = attachedImageBase64,
                budget = initialBudget
            ).collect { chunk ->
                if (chunk.isNotEmpty()) {
                    emittedAny = true
                    emit(chunk)
                }
            }
        } catch (err: UniversalAiApiException) {
            if (err.httpCode == 413 && !emittedAny) {
                Log.w(TAG, "Backend returned HTTP 413; retrying once with minimal context budget.")
                streamOnce(
                    prompt = prompt,
                    history = history,
                    responseStyle = responseStyle,
                    language = language,
                    persona = persona,
                    customInstructions = customInstructions,
                    attachedImageBase64 = attachedImageBase64,
                    budget = ContextBudget.MINIMAL_413_RETRY
                ).collect { chunk ->
                    if (chunk.isNotEmpty()) emit(chunk)
                }
            } else {
                throw err
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun streamOnce(
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String,
        attachedImageBase64: String?,
        budget: ContextBudget
    ): Flow<String> = flow {
        val endpoint = "$normalizedBaseUrl/chat"
        val trimmedPrompt = trimPromptText(prompt, maxChars = budget.maxPromptChars)
        val normalizedHistory = normalizeContextMessages(history, budget = budget)
        val systemInstruction = buildSystemInstructionText(
            responseStyle = responseStyle,
            language = language,
            persona = persona,
            customInstructions = customInstructions,
            maxChars = budget.maxSystemChars
        )

        val historyArray = JSONArray().apply {
            normalizedHistory.forEach { msg ->
                put(
                    JSONObject().apply {
                        put("role", if (msg.role == MessageRole.USER) "user" else "assistant")
                        put("content", msg.content)
                    }
                )
            }
        }

        val messagesArray = JSONArray().apply {
            if (systemInstruction.isNotBlank()) {
                put(
                    JSONObject().apply {
                        put("role", "system")
                        put("content", systemInstruction)
                    }
                )
            }
            normalizedHistory.forEach { msg ->
                put(
                    JSONObject().apply {
                        put("role", if (msg.role == MessageRole.USER) "user" else "assistant")
                        put("content", msg.content)
                    }
                )
            }
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", trimmedPrompt)
                }
            )
        }

        val payload = JSONObject().apply {
            put("messages", messagesArray)
            put("prompt", trimmedPrompt)
            put("history", historyArray)
            put("response_style", responseStyle.name.lowercase())
            put("language", language.code)
            put("persona", persona.name.lowercase())
            if (!attachedImageBase64.isNullOrBlank()) {
                put("image_base64", attachedImageBase64)
            }
            put("system_instruction", systemInstruction)
        }

        val request = buildAuthorizedRequest(endpoint)
            .header("Accept", "text/event-stream")
            .header("Cache-Control", "no-cache")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        Log.d(TAG, "Starting SSE stream to $endpoint with ${normalizedHistory.size} context turns")
        val call = client.newCall(request)
        val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause != null && !call.isCanceled()) {
                call.cancel()
            }
        }
        try {
            currentCoroutineContext().ensureActive()
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string()?.take(240).orEmpty()
                    if (response.code == 413) {
                        throw UniversalAiApiException(
                            httpCode = 413,
                            isFallbackEligible = true,
                            userFriendlyMessage = "Request Too Large (413): This prompt or conversation exceeded the server's payload limit. Try shortening your message or starting a new chat, then tap Retry."
                        )
                    }
                    throw IOException(
                        "Backend error (${response.code})${if (errorBody.isNotBlank()) ": $errorBody" else ""}"
                    )
                }

                val body = response.body
                    ?: throw IOException("Backend returned an empty response body.")

                body.charStream().buffered().use { reader ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = reader.readLine() ?: break
                        if (line.isBlank() || line.startsWith(":")) continue

                        val dataPayload = when {
                            line.startsWith("data:") -> line.removePrefix("data:").trimStart()
                            else -> continue
                        }

                        if (dataPayload == "[DONE]") {
                            break
                        }

                        val chunk = extractDeltaText(dataPayload)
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

    suspend fun searchWeb(query: String, maxResults: Int = 5): Result<WebSearchResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(isConfigured) { "Backend URL is not configured." }
                val cleanQuery = query.trim().take(300)
                require(cleanQuery.isNotEmpty()) { "Search query cannot be empty." }

                val payload = JSONObject().apply {
                    put("query", cleanQuery)
                    put("max_results", maxResults.coerceIn(1, 10))
                }
                val request = buildAuthorizedRequest("$normalizedBaseUrl/search")
                    .header("Accept", "application/json")
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IOException("Backend /search HTTP ${response.code}: ${raw.take(180)}")
                    }
                    val root = JSONObject(raw)
                    val arr = root.optJSONArray("results") ?: JSONArray()
                    val parsed = mutableListOf<WebSearchResult>()
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val url = item.optString("url", "").trim()
                        if (!url.startsWith("https://")) continue
                        parsed.add(
                            WebSearchResult(
                                title = item.optString("title", "").ifBlank { url },
                                snippet = item.optString("snippet", ""),
                                url = url,
                                domain = item.optString("domain", "")
                            )
                        )
                    }
                    WebSearchResponse(
                        query = root.optString("query", cleanQuery),
                        results = parsed.take(maxResults),
                        providerName = root.optString("provider", "Novexa Server Search")
                    )
                }
            }
        }

    override suspend fun generateOrEditImage(
        prompt: String,
        inputImageBase64: String?
    ): Result<Pair<String, String>> = generateOrEditImageDetailed(
        prompt = prompt,
        originalPrompt = prompt,
        inputImageBase64 = inputImageBase64,
        aspectRatio = ImageAspectRatio.SQUARE
    ).map { it.first to it.second }

    suspend fun generateOrEditImageDetailed(
        prompt: String,
        originalPrompt: String,
        inputImageBase64: String? = null,
        aspectRatio: ImageAspectRatio = ImageAspectRatio.SQUARE
    ): Result<Triple<String, String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            require(isConfigured) { "Backend URL is not configured." }
            val payload = JSONObject().apply {
                put("prompt", prompt.trim())
                put("original_prompt", originalPrompt.trim())
                put("enhance_prompt", false)
                put("aspect_ratio", aspectRatio.apiValue)
                put("width", aspectRatio.widthPx)
                put("height", aspectRatio.heightPx)
                if (!inputImageBase64.isNullOrBlank()) {
                    put("image_base64", inputImageBase64)
                }
            }

            val request = buildAuthorizedRequest("$normalizedBaseUrl/generate-image")
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Backend /generate-image HTTP ${response.code}: ${raw.take(180)}")
                }
                val json = JSONObject(raw)
                val returnedBase64 = json.optString("image_base64", "").trim()
                if (returnedBase64.isBlank()) {
                    throw IOException("Backend /generate-image response did not contain image_base64.")
                }
                val cleaned = returnedBase64.substringAfter("base64,", returnedBase64)
                val bytes = Base64.decode(cleaned, Base64.DEFAULT)
                val bitmap = ImageVisionProcessor.decodeSampledBitmapFromBytes(bytes, maxDimension = 1536)
                    ?: throw IOException("Backend returned invalid image bytes.")
                val normalizedJpeg = try {
                    ImageVisionProcessor.bitmapToBase64Jpeg(bitmap, quality = 92)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
                val enhancedPrompt = json.optString("enhanced_prompt", prompt)
                val providerName = json.optString("provider", "Novexa Server Image")
                Triple(normalizedJpeg, enhancedPrompt, providerName)
            }
        }
    }

    suspend fun syncSnapshot(snapshotJson: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(isConfigured) { "Backend URL is not configured." }
            val request = buildAuthorizedRequest("$normalizedBaseUrl/sync")
                .header("Accept", "application/json")
                .post(snapshotJson.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Backend /sync HTTP ${response.code}: ${raw.take(180)}")
                }
                runCatching {
                    JSONObject(raw).optString("message", "").ifBlank { "Cloud sync completed." }
                }.getOrDefault("Cloud sync completed.")
            }
        }
    }

    private fun buildAuthorizedRequest(url: String): Request.Builder {
        val builder = Request.Builder().url(url)
        val token = accessTokenProvider().trim()
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder
    }

    private fun extractDeltaText(rawPayload: String): String {
        val trimmed = rawPayload.trim()
        if (trimmed.isEmpty()) return ""
        if (!trimmed.startsWith("{")) {
            return rawPayload
        }
        return runCatching {
            val json = JSONObject(trimmed)
            when {
                json.has("delta") -> json.optString("delta", "")
                json.has("text") -> json.optString("text", "")
                json.has("content") -> json.optString("content", "")
                json.has("token") -> json.optString("token", "")
                json.has("choices") -> {
                    val choices = json.optJSONArray("choices")
                    val first = choices?.optJSONObject(0)
                    first?.optJSONObject("delta")?.optString("content", "")
                        ?: first?.optJSONObject("message")?.optString("content", "")
                        ?: ""
                }
                else -> ""
            }
        }.getOrElse { rawPayload }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(): OkHttpClient =
            com.pikaa.ai.data.network.SharedHttpClient.newClientBuilder(
                connectTimeoutSeconds = 15L,
                writeTimeoutSeconds = 20L,
                readTimeoutSeconds = 60L,
                retryOnConnectionFailure = true
            ).build()
    }
}
