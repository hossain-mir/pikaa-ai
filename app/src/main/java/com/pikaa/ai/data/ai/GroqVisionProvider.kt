package com.pikaa.ai.data.ai

import android.util.Log
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.ResponseStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private const val TAG = "GroqVisionProvider"

/**
 * Vision-capable Groq provider (`meta-llama/llama-4-scout-17b-16e-instruct`) that routes
 * Base64-encoded images (`data:image/jpeg;base64,...`) and text prompts to Groq's
 * OpenAI-compatible `/openai/v1/chat/completions` streaming SSE endpoint for Image Understanding,
 * Screenshot Analysis, and Image Q&A.
 */
class GroqVisionProvider(
    private val apiKey: String,
    private val client: OkHttpClient = defaultClient()
) : AiProvider {

    override val providerId: String = "groq_vision"
    override val displayName: String = "Groq Vision · Llama 4"

    override fun streamResponse(
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String,
        attachedImageBase64: String?
    ): Flow<String> = flow {
        val cleanKey = apiKey.trim()
        require(cleanKey.isNotEmpty()) {
            "Groq Vision API key is empty."
        }

        var emittedAny = false
        try {
            streamOnce(
                cleanKey = cleanKey,
                prompt = prompt,
                history = history,
                responseStyle = responseStyle,
                language = language,
                persona = persona,
                customInstructions = customInstructions,
                attachedImageBase64 = attachedImageBase64,
                budget = ContextBudget.COMPACT
            ).collect { chunk ->
                if (chunk.isNotEmpty()) {
                    emittedAny = true
                    emit(chunk)
                }
            }
        } catch (err: UniversalAiApiException) {
            if (err.httpCode == 413 && !emittedAny) {
                Log.w(TAG, "Groq Vision returned HTTP 413; retrying once with minimal context budget.")
                streamOnce(
                    cleanKey = cleanKey,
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
        cleanKey: String,
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String,
        attachedImageBase64: String?,
        budget: ContextBudget
    ): Flow<String> = flow {
        val systemText = buildSystemInstructionText(
            responseStyle = responseStyle,
            language = language,
            persona = persona,
            customInstructions = customInstructions,
            maxChars = budget.maxSystemChars
        )
        val trimmedPrompt = trimPromptText(prompt, maxChars = budget.maxPromptChars)

        val messagesArray = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemText)
                }
            )

            // Include recent text history before the multimodal turn
            val normalizedHistory = normalizeContextMessages(history, budget = budget)
            normalizedHistory.forEach { msg ->
                put(
                    JSONObject().apply {
                        put("role", if (msg.role == MessageRole.USER) "user" else "assistant")
                        put("content", msg.content)
                    }
                )
            }

            // Build current user turn with Base64 image_url if attached
            if (!attachedImageBase64.isNullOrBlank()) {
                val cleanBase64 = attachedImageBase64.substringAfter("base64,", attachedImageBase64).trim()
                val contentParts = JSONArray().apply {
                    put(
                        JSONObject().apply {
                            put("type", "text")
                            put("text", trimmedPrompt.ifBlank { "Describe and analyze this image in detail." })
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
            put("model", VISION_MODEL)
            put("messages", messagesArray)
            put("stream", true)
            put("temperature", 0.5)
            put("max_completion_tokens", 2048)
        }

        val request = Request.Builder()
            .url(ENDPOINT)
            .header("Authorization", "Bearer $cleanKey")
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        Log.d(TAG, "Starting Groq Vision stream ($VISION_MODEL) with image=${!attachedImageBase64.isNullOrBlank()}")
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
                    val err = extractError(response.body?.string())
                    if (response.code == 413) {
                        throw UniversalAiApiException(
                            httpCode = 413,
                            isFallbackEligible = true,
                            userFriendlyMessage = "Request Too Large (413): This prompt or image exceeded Groq's payload limit. Try shortening your message or starting a new chat, then tap Retry."
                        )
                    }
                    throw IOException(
                        "Groq Vision API error (${response.code})${if (err.isNotBlank()) ": $err" else ""}"
                    )
                }

                val body = response.body
                    ?: throw IOException("Groq Vision API returned an empty response body.")

                body.charStream().buffered().use { reader ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = reader.readLine() ?: break
                        if (line.isBlank() || !line.startsWith("data:")) continue

                        val dataPayload = line.removePrefix("data:").trimStart()
                        if (dataPayload == "[DONE]") break

                        val delta = extractDelta(dataPayload)
                        if (delta.isNotEmpty()) {
                            emit(delta)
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

    private fun extractDelta(rawJson: String): String = runCatching {
        val root = JSONObject(rawJson)
        val choices = root.optJSONArray("choices") ?: return ""
        val first = choices.optJSONObject(0) ?: return ""
        first.optJSONObject("delta")?.optString("content", "").orEmpty()
    }.getOrDefault("")

    private fun extractError(rawBody: String?): String {
        if (rawBody.isNullOrBlank()) return ""
        return runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message", "").orEmpty()
        }.getOrElse { rawBody.take(180) }
    }

    companion object {
        private const val ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"
        private const val VISION_MODEL = "meta-llama/llama-4-scout-17b-16e-instruct"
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
