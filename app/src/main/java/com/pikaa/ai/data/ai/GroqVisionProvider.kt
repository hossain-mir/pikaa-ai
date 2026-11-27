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

        val systemText = buildSystemInstructionText(
            responseStyle = responseStyle,
            language = language,
            persona = persona,
            customInstructions = customInstructions
        )

        val messagesArray = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemText)
                }
            )

            // Include recent text history before the multimodal turn
            val normalizedHistory = normalizeContextMessages(history, maxMessages = 6)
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
                            put("text", prompt.ifBlank { "Describe and analyze this image in detail." })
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
                        put("content", prompt)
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
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val err = extractError(response.body?.string())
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
            if (!call.isCanceled()) {
                call.cancel()
            }
        }
    }.flowOn(Dispatchers.IO)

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

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
