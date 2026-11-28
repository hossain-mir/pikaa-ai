package com.pikaa.ai.data.vision

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.pikaa.ai.data.ai.AiProvider
import com.pikaa.ai.data.ai.CustomBackendProvider
import com.pikaa.ai.domain.model.GeneratedImageItem
import com.pikaa.ai.domain.model.ImageAspectRatio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private const val TAG = "ImageGenerationClient"
private const val PROMPT_ENHANCER_MODEL = "gemini-3.5-flash-lite"
private const val MAX_IMAGE_DOWNLOAD_BYTES = 16L * 1024L * 1024L

/**
 * Real HTTP & Firebase AI image generation and image editing client.
 *
 * Routing order:
 * 1. Optional AI prompt enhancement (turns short prompts into vivid visual descriptions).
 * 2. Custom Pikaa FastAPI backend (`POST ${BACKEND_BASE_URL}/generate-image`) when configured
 *    — supports both text-to-image and image-to-image editing (`image_base64`).
 * 3. For image editing (`inputImageBase64 != null`): Firebase AI Logic multimodal image editing
 *    (`gemini-nano-banana-2.1` via [AiProvider.generateOrEditImage]).
 * 4. For text-to-image: Real public HTTPS generation endpoint (`image.pollinations.ai`) with
 *    automatic fallback to Firebase AI Logic (`gemini-nano-banana-2.1`) if unavailable.
 */
class ImageGenerationClient(
    private val aiProvider: AiProvider,
    private val customBackendProvider: CustomBackendProvider? = null,
    private val httpClient: OkHttpClient = com.pikaa.ai.data.network.SharedHttpClient.newClientBuilder(
        connectTimeoutSeconds = 25L,
        readTimeoutSeconds = 90L,
        writeTimeoutSeconds = 30L,
        followRedirects = true
    ).build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun enhancePrompt(
        rawPrompt: String,
        isEdit: Boolean
    ): String = withContext(Dispatchers.IO) {
        val clean = rawPrompt.trim()
        if (clean.length < 3) return@withContext clean

        runCatching {
            withTimeout(10_000L) {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = PROMPT_ENHANCER_MODEL,
                    generationConfig = generationConfig {
                        temperature = 0.7f
                        maxOutputTokens = 160
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                    },
                    systemInstruction = content {
                        text(
                            if (isEdit) {
                                "Rewrite the user's image editing request into one concise, crystal-clear visual editing instruction (max 45 words) preserving subject consistency, lighting, and realism. Output ONLY the improved prompt text with no quotes or preamble."
                            } else {
                                "Expand the user's image idea into one vivid, detailed, high-aesthetic image generation prompt (max 50 words) specifying composition, lighting, materials, and atmosphere. Output ONLY the improved prompt text with no quotes or preamble."
                            }
                        )
                    }
                )
                val response = model.generateContent(clean)
                val enhanced = response.text?.trim()?.trim('"', '\'', '`')?.trim()
                if (!enhanced.isNullOrBlank() && enhanced.length >= clean.length / 2) {
                    enhanced
                } else {
                    clean
                }
            }
        }.getOrElse { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Prompt enhancement skipped (${err.message}); using original prompt")
            clean
        }
    }

    suspend fun generateOrEdit(
        prompt: String,
        inputImageBase64: String? = null,
        aspectRatio: ImageAspectRatio = ImageAspectRatio.SQUARE,
        enhancePromptEnabled: Boolean = true
    ): Result<GeneratedImageItem> = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter an image prompt."))
        }

        val isEdit = !inputImageBase64.isNullOrBlank()
        val effectivePrompt = if (enhancePromptEnabled) {
            enhancePrompt(cleanPrompt, isEdit = isEdit)
        } else {
            cleanPrompt
        }
        val enhancedDisplay = effectivePrompt.takeIf { !it.equals(cleanPrompt, ignoreCase = true) }

        val backendBase = BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/')
        var lastFailure: Throwable? = null

        // Route 1: Unified CustomBackendProvider POST /generate-image (supports both generation and editing with auth header)
        if (customBackendProvider != null && customBackendProvider.isConfigured) {
            val unifiedResult = customBackendProvider.generateOrEditImageDetailed(
                prompt = effectivePrompt,
                originalPrompt = cleanPrompt,
                inputImageBase64 = inputImageBase64,
                aspectRatio = aspectRatio
            )
            if (unifiedResult.isSuccess) {
                val (normalizedJpeg, backendEnhanced, providerLabel) = unifiedResult.getOrThrow()
                return@withContext Result.success(
                    GeneratedImageItem(
                        id = UUID.randomUUID().toString(),
                        imageBase64 = normalizedJpeg,
                        originalPrompt = cleanPrompt,
                        enhancedPrompt = backendEnhanced.takeIf { it.isNotBlank() && !it.equals(cleanPrompt, ignoreCase = true) }
                            ?: enhancedDisplay,
                        caption = if (isEdit) "Edited via $providerLabel" else "Generated via $providerLabel",
                        providerLabel = providerLabel,
                        aspectRatio = aspectRatio,
                        isEdit = isEdit
                    )
                )
            }
            lastFailure = unifiedResult.exceptionOrNull()
            Log.w(TAG, "CustomBackendProvider /generate-image failed, trying direct route", lastFailure)
        } else if (backendBase.isNotEmpty() &&
            (backendBase.startsWith("https://") || backendBase.startsWith("http://"))
        ) {
            val backendResult = callCustomBackendGenerateImage(
                backendBaseUrl = backendBase,
                originalPrompt = cleanPrompt,
                effectivePrompt = effectivePrompt,
                enhancedPrompt = enhancedDisplay,
                inputImageBase64 = inputImageBase64,
                aspectRatio = aspectRatio,
                isEdit = isEdit
            )
            if (backendResult.isSuccess) {
                return@withContext backendResult
            }
            lastFailure = backendResult.exceptionOrNull()
            Log.w(TAG, "Custom backend /generate-image failed, trying direct route", lastFailure)
        }

        // Route 2: Image Editing via Firebase AI multimodal image model
        if (isEdit) {
            val firebaseEdit = aiProvider.generateOrEditImage(
                prompt = effectivePrompt,
                inputImageBase64 = inputImageBase64
            )
            return@withContext firebaseEdit.fold(
                onSuccess = { (outBase64, caption) ->
                    Result.success(
                        GeneratedImageItem(
                            id = UUID.randomUUID().toString(),
                            imageBase64 = outBase64,
                            originalPrompt = cleanPrompt,
                            enhancedPrompt = enhancedDisplay,
                            caption = caption,
                            providerLabel = "Gemini Vision Edit",
                            aspectRatio = aspectRatio,
                            isEdit = true
                        )
                    )
                },
                onFailure = { err ->
                    val detail = err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: lastFailure?.localizedMessage
                        ?: "Image editing requires either your Novexa backend /generate-image route or an enabled Gemini image model."
                    Result.failure(IllegalStateException(detail, err))
                }
            )
        }

        // Route 3: Text-to-Image via real free HTTPS image endpoint (no API key needed)
        val freeHttpResult = callFreeHttpsImageEndpoint(
            originalPrompt = cleanPrompt,
            effectivePrompt = effectivePrompt,
            enhancedPrompt = enhancedDisplay,
            aspectRatio = aspectRatio
        )
        if (freeHttpResult.isSuccess) {
            return@withContext freeHttpResult
        }
        lastFailure = freeHttpResult.exceptionOrNull()
        Log.w(TAG, "Free HTTPS image endpoint failed, trying Firebase AI image model", lastFailure)

        // Route 4: Fallback to Firebase AI Logic image generation model
        val firebaseGen = aiProvider.generateOrEditImage(
            prompt = effectivePrompt,
            inputImageBase64 = null
        )
        firebaseGen.fold(
            onSuccess = { (outBase64, caption) ->
                Result.success(
                    GeneratedImageItem(
                        id = UUID.randomUUID().toString(),
                        imageBase64 = outBase64,
                        originalPrompt = cleanPrompt,
                        enhancedPrompt = enhancedDisplay,
                        caption = caption,
                        providerLabel = "Gemini Image",
                        aspectRatio = aspectRatio,
                        isEdit = false
                    )
                )
            },
            onFailure = { fbErr ->
                val message = lastFailure?.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: fbErr.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not generate image right now. Please check your internet connection and try again."
                Result.failure(IllegalStateException(message, fbErr))
            }
        )
    }

    private fun callCustomBackendGenerateImage(
        backendBaseUrl: String,
        originalPrompt: String,
        effectivePrompt: String,
        enhancedPrompt: String?,
        inputImageBase64: String?,
        aspectRatio: ImageAspectRatio,
        isEdit: Boolean
    ): Result<GeneratedImageItem> = runCatching {
        val payload = JSONObject().apply {
            put("prompt", effectivePrompt)
            put("original_prompt", originalPrompt)
            put("enhance_prompt", false) // Already enhanced client-side when enabled
            put("aspect_ratio", aspectRatio.apiValue)
            put("width", aspectRatio.widthPx)
            put("height", aspectRatio.heightPx)
            if (!inputImageBase64.isNullOrBlank()) {
                put("image_base64", inputImageBase64)
            }
        }

        val request = Request.Builder()
            .url("$backendBaseUrl/generate-image")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .build()

        httpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Backend image endpoint HTTP ${response.code}: ${rawBody.take(180)}")
            }
            val json = JSONObject(rawBody)
            val returnedBase64 = json.optString("image_base64", "").trim()
            val returnedUrl = json.optString("image_url", "").trim()
            val returnedEnhanced = json.optString("enhanced_prompt", "").trim()
                .ifBlank { enhancedPrompt.orEmpty() }
                .takeIf { it.isNotBlank() }
            val providerName = json.optString("provider", "Novexa Backend Image")

            val finalBase64 = when {
                returnedBase64.isNotEmpty() -> {
                    val cleaned = returnedBase64.substringAfter("base64,", returnedBase64)
                    val rawBytes = Base64.decode(cleaned, Base64.DEFAULT)
                    val decoded = ImageVisionProcessor.decodeSampledBitmapFromBytes(rawBytes, maxDimension = 1536)
                        ?: throw IOException("Backend returned invalid image bytes.")
                    try {
                        ImageVisionProcessor.bitmapToBase64Jpeg(decoded, quality = 92)
                    } finally {
                        if (!decoded.isRecycled) decoded.recycle()
                    }
                }
                returnedUrl.startsWith("https://") -> downloadHttpsImageAsBase64(returnedUrl)
                else -> throw IOException("Backend /generate-image response did not contain image_base64 or image_url.")
            }

            GeneratedImageItem(
                id = UUID.randomUUID().toString(),
                imageBase64 = finalBase64,
                originalPrompt = originalPrompt,
                enhancedPrompt = returnedEnhanced,
                caption = if (isEdit) "Edited image: \"$originalPrompt\"" else "Generated image: \"$originalPrompt\"",
                providerLabel = providerName,
                aspectRatio = aspectRatio,
                isEdit = isEdit
            )
        }
    }

    private fun callFreeHttpsImageEndpoint(
        originalPrompt: String,
        effectivePrompt: String,
        enhancedPrompt: String?,
        aspectRatio: ImageAspectRatio
    ): Result<GeneratedImageItem> = runCatching {
        val encodedPrompt = URLEncoder.encode(effectivePrompt.take(480), "UTF-8")
            .replace("+", "%20")
        val seed = abs((System.currentTimeMillis() xor originalPrompt.hashCode().toLong()).toInt()) % 999_999
        val url = "https://image.pollinations.ai/prompt/$encodedPrompt" +
            "?width=${aspectRatio.widthPx}&height=${aspectRatio.heightPx}&nologo=true&seed=$seed&model=flux"

        val base64 = downloadHttpsImageAsBase64(url)
        GeneratedImageItem(
            id = UUID.randomUUID().toString(),
            imageBase64 = base64,
            originalPrompt = originalPrompt,
            enhancedPrompt = enhancedPrompt,
            caption = "Generated image for \"$originalPrompt\"",
            providerLabel = "Flux HTTP Studio",
            aspectRatio = aspectRatio,
            isEdit = false
        )
    }

    private fun downloadHttpsImageAsBase64(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "image/*")
            .header("User-Agent", "Novexa-Android/1.0")
            .get()
            .build()

        httpClient.newCall(req).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Image service returned HTTP ${response.code}")
            }
            val body = response.body ?: throw IOException("Image service returned an empty body.")
            val declaredLength = body.contentLength()
            if (declaredLength > MAX_IMAGE_DOWNLOAD_BYTES) {
                throw IOException("Image exceeds maximum allowed size (${MAX_IMAGE_DOWNLOAD_BYTES / (1024 * 1024)} MB).")
            }
            val bytes = body.bytes()
            if (bytes.size > MAX_IMAGE_DOWNLOAD_BYTES) {
                throw IOException("Image exceeds maximum allowed size (${MAX_IMAGE_DOWNLOAD_BYTES / (1024 * 1024)} MB).")
            }
            if (bytes.size < 256) {
                throw IOException("Image service returned an invalid payload.")
            }
            val bitmap = ImageVisionProcessor.decodeSampledBitmapFromBytes(bytes, maxDimension = 1536)
                ?: throw IOException("Could not decode returned image bitmap.")
            return try {
                ImageVisionProcessor.bitmapToBase64Jpeg(bitmap, maxDimension = 1536, quality = 92)
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }
}
