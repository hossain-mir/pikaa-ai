package com.pikaa.ai.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.pikaa.ai.data.vision.ImageVisionProcessor
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.ResponseStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "FirebaseGeminiAiService"

/**
 * Default live Gemini streaming, multimodal Vision, and runtime Image Generation/Editing provider
 * backed by Firebase AI Logic (`Firebase.ai`) and App Check attestation.
 *
 * Uses `ThinkingLevel.MINIMAL` for low Time-To-First-Token (TTFT) and includes automatic
 * first-token stall recovery (stream -> fast lite fallback -> unary fallback) so chat never
 * hangs silently for 60 seconds with 0 characters.
 */
@OptIn(FlowPreview::class)
class FirebaseGeminiAiService : AiProvider {

    companion object {
        const val PRIMARY_MODEL_NAME = "gemini-3.8-flash"
        const val FAST_FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        private const val IMAGE_GEN_MODEL_NAME = "gemini-nano-banana-2.1"
        private const val MAX_CONTEXT_MESSAGES = 10
        private const val PRIMARY_FIRST_CHUNK_TIMEOUT_MS = 18_000L
        private const val FALLBACK_TIMEOUT_MS = 18_000L
    }

    override val providerId: String = "firebase_gemini"
    override val displayName: String = "Gemini · Live"

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    private val imageGenModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_GEN_MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE, ResponseModality.TEXT)
            }
        )
    }

    private fun getModel(
        modelName: String,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String
    ): GenerativeModel {
        val systemText = buildSystemInstructionText(
            responseStyle = responseStyle,
            language = language,
            persona = persona,
            customInstructions = customInstructions
        )
        val cacheKey = "${modelName}_${responseStyle.name}_${language.code}_${persona.name}_${systemText.hashCode()}"
        return modelCache.getOrPut(cacheKey) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        // MINIMAL minimizes silent pre-token thinking delay and prevents 60s TTFT timeouts
                        thinkingLevel = ThinkingLevel.MINIMAL
                    }
                },
                systemInstruction = content {
                    text(systemText)
                }
            )
        }
    }

    override fun streamResponse(
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona,
        customInstructions: String,
        attachedImageBase64: String?
    ): Flow<String> = flow {
        val budget = if (!attachedImageBase64.isNullOrBlank()) ContextBudget.COMPACT else ContextBudget.DEFAULT
        val primaryModel = getModel(
            modelName = PRIMARY_MODEL_NAME,
            responseStyle = responseStyle,
            language = language,
            persona = persona,
            customInstructions = customInstructions
        )
        val trimmedPrompt = trimPromptText(prompt, maxChars = budget.maxPromptChars)
        val normalized = normalizeContextMessages(history, budget = budget)
        val decodedBitmap = ImageVisionProcessor.base64ToBitmap(attachedImageBase64)

        val requestContents: List<Content> = buildList {
            normalized.forEach { msg ->
                val role = if (msg.role == MessageRole.USER) "user" else "model"
                add(
                    content(role = role) {
                        text(msg.content)
                    }
                )
            }
            add(
                content(role = "user") {
                    if (decodedBitmap != null) {
                        image(decodedBitmap)
                    }
                    text(trimmedPrompt.ifBlank { "Analyze and describe this image in detail." })
                }
            )
        }

        Log.d(
            TAG,
            "Starting Gemini stream ($PRIMARY_MODEL_NAME) with ${normalized.size} context turns (hasImage=${decodedBitmap != null})"
        )

        var emittedAnyText = false
        try {
            primaryModel.generateContentStream(requestContents)
                .timeout(PRIMARY_FIRST_CHUNK_TIMEOUT_MS.milliseconds)
                .collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        if (!emittedAnyText) {
                            emittedAnyText = true
                            Log.d(TAG, "First Gemini stream chunk received from $PRIMARY_MODEL_NAME")
                        }
                        emit(piece)
                    }
                }
            if (emittedAnyText) return@flow
        } catch (e: TimeoutCancellationException) {
            if (emittedAnyText) {
                Log.w(TAG, "Primary stream timed out mid-response after emitting tokens", e)
                return@flow
            }
            Log.w(
                TAG,
                "$PRIMARY_MODEL_NAME stream produced 0 chars after ${PRIMARY_FIRST_CHUNK_TIMEOUT_MS}ms; switching to fast fallback ($FAST_FALLBACK_MODEL_NAME)."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAnyText) throw e
            Log.w(
                TAG,
                "$PRIMARY_MODEL_NAME stream failed before first token (${e.message}); trying fast fallback ($FAST_FALLBACK_MODEL_NAME).",
                e
            )
        }

        // Recovery Path 1: Fast Gemini 3.5 Flash-Lite streaming
        val fallbackModel = getModel(
            modelName = FAST_FALLBACK_MODEL_NAME,
            responseStyle = responseStyle,
            language = language,
            persona = persona,
            customInstructions = customInstructions
        )
        try {
            fallbackModel.generateContentStream(requestContents)
                .timeout(FALLBACK_TIMEOUT_MS.milliseconds)
                .collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        if (!emittedAnyText) {
                            emittedAnyText = true
                            Log.d(TAG, "First fallback stream chunk received from $FAST_FALLBACK_MODEL_NAME")
                        }
                        emit(piece)
                    }
                }
            if (emittedAnyText) return@flow
        } catch (e: TimeoutCancellationException) {
            if (emittedAnyText) return@flow
            Log.w(
                TAG,
                "$FAST_FALLBACK_MODEL_NAME stream also stalled; falling back to unary generateContent()."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAnyText) return@flow
            Log.w(TAG, "$FAST_FALLBACK_MODEL_NAME stream failed; trying unary generateContent()", e)
        }

        // Recovery Path 2: Non-streaming unary POST (bypasses SSE chunk buffering issues)
        val unaryResponse = withTimeout(FALLBACK_TIMEOUT_MS) {
            fallbackModel.generateContent(requestContents)
        }
        val unaryText = unaryResponse.text?.trim().orEmpty()
        if (unaryText.isNotEmpty()) {
            Log.d(TAG, "Unary fallback succeeded (${unaryText.length} chars)")
            emit(unaryText)
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Streams a response explicitly targeting [modelName] (e.g. `gemini-3.8-flash` or
     * `gemini-3.5-flash-lite`) for Phase 26 Multi-Model Comparison without silently swapping models.
     */
    fun streamResponseWithModel(
        modelName: String,
        prompt: String,
        history: List<ChatMessage>,
        responseStyle: ResponseStyle,
        language: AppLanguage,
        persona: AiPersona = AiPersona.DEFAULT,
        customInstructions: String = "",
        attachedImageBase64: String? = null
    ): Flow<String> = flow {
        val budget = if (!attachedImageBase64.isNullOrBlank()) ContextBudget.COMPACT else ContextBudget.DEFAULT
        val targetModel = getModel(
            modelName = modelName,
            responseStyle = responseStyle,
            language = language,
            persona = persona,
            customInstructions = customInstructions
        )
        val trimmedPrompt = trimPromptText(prompt, maxChars = budget.maxPromptChars)
        val normalized = normalizeContextMessages(history, budget = budget)
        val decodedBitmap = ImageVisionProcessor.base64ToBitmap(attachedImageBase64)

        val requestContents: List<Content> = buildList {
            normalized.forEach { msg ->
                val role = if (msg.role == MessageRole.USER) "user" else "model"
                add(content(role = role) { text(msg.content) })
            }
            add(
                content(role = "user") {
                    if (decodedBitmap != null) image(decodedBitmap)
                    text(trimmedPrompt.ifBlank { "Analyze and describe this image in detail." })
                }
            )
        }

        var emittedAnyText = false
        try {
            targetModel.generateContentStream(requestContents)
                .timeout(PRIMARY_FIRST_CHUNK_TIMEOUT_MS.milliseconds)
                .collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        emittedAnyText = true
                        emit(piece)
                    }
                }
            if (emittedAnyText) return@flow
        } catch (e: TimeoutCancellationException) {
            if (emittedAnyText) return@flow
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAnyText) throw e
            Log.w(TAG, "$modelName stream failed before first token (${e.message}); trying unary fallback", e)
        }

        // Unary fallback on the SAME model if SSE stream stalled before first chunk
        val unaryResponse = withTimeout(FALLBACK_TIMEOUT_MS) {
            targetModel.generateContent(requestContents)
        }
        val unaryText = unaryResponse.text?.trim().orEmpty()
        if (unaryText.isNotEmpty()) {
            emit(unaryText)
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun generateOrEditImage(
        prompt: String,
        inputImageBase64: String?
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val inputBitmap = ImageVisionProcessor.base64ToBitmap(inputImageBase64)
            val response = withTimeout(60_000L) {
                if (inputBitmap != null) {
                    imageGenModel.generateContent(
                        content {
                            image(inputBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    imageGenModel.generateContent(prompt)
                }
            }

            val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
            val imagePart = parts.filterIsInstance<ImagePart>().firstOrNull()
                ?: throw IllegalStateException("No generated image was returned by the model.")
            val generatedBase64 = ImageVisionProcessor.bitmapToBase64Jpeg(
                bitmap = imagePart.image,
                maxDimension = 1024,
                quality = 88
            )
            val caption = response.text?.trim().orEmpty().ifBlank {
                if (inputBitmap != null) {
                    "Here is your edited image based on: **\"$prompt\"**"
                } else {
                    "Here is your generated image for: **\"$prompt\"**"
                }
            }
            generatedBase64 to caption
        }
    }
}
