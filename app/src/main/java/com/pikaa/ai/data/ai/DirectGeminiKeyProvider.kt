package com.pikaa.ai.data.ai

import android.util.Log
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.ResponseStyle
import kotlinx.coroutines.Dispatchers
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
import java.util.concurrent.TimeUnit

private const val TAG = "DirectGeminiKeyProvider"

/**
 * Optional OkHttp SSE streaming provider used when an end user saves their own
 * Gemini API key in Settings (stored in DataStore).
 * Supports both text and Base64 image (`inline_data`) multimodal Vision requests.
 */
class DirectGeminiKeyProvider(
    private val apiKey: String,
    private val client: OkHttpClient = defaultClient()
) : AiProvider {

    override val providerId: String = "direct_gemini_key"
    override val displayName: String = "Gemini · Custom Key"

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
            "Custom Gemini API key is empty."
        }

        val normalizedHistory = normalizeContextMessages(history, maxMessages = MAX_CONTEXT_MESSAGES)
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
                        prompt.ifBlank { "Analyze and describe this image in detail." }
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
            customInstructions = customInstructions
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

        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:streamGenerateContent?alt=sse"
        val request = Request.Builder()
            .url(endpoint)
            .header("x-goog-api-key", cleanKey)
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        Log.d(TAG, "Starting custom-key SSE stream ($MODEL_NAME) with ${normalizedHistory.size} context turns")
        val call = client.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val errorDetail = extractApiError(response.body?.string())
                    throw IOException(
                        "Gemini API error (${response.code})${if (errorDetail.isNotBlank()) ": $errorDetail" else ""}"
                    )
                }

                val body = response.body
                    ?: throw IOException("Gemini API returned an empty response body.")

                body.charStream().buffered().use { reader ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = reader.readLine() ?: break
                        if (line.isBlank() || !line.startsWith("data:")) continue

                        val dataPayload = line.removePrefix("data:").trimStart()
                        if (dataPayload == "[DONE]") break

                        val chunk = extractCandidateText(dataPayload)
                        if (chunk.isNotEmpty()) {
                            emit(chunk)
                        }
                    }
                }
            }
        } finally {
            if (!call.isCanceled()) {
                call.cancel()
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun extractCandidateText(rawJson: String): String = runCatching {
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

    private fun extractApiError(rawBody: String?): String {
        if (rawBody.isNullOrBlank()) return ""
        return runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message", "").orEmpty()
        }.getOrElse { rawBody.take(180) }
    }

    companion object {
        private const val MODEL_NAME = "gemini-3.8-flash"
        private const val MAX_CONTEXT_MESSAGES = 10
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
