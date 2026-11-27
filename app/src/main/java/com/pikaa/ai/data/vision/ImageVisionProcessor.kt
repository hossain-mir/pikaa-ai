package com.pikaa.ai.data.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "ImageVisionProcessor"

/**
 * Handles image loading, Base64 encoding/decoding for Vision AI models (Groq Vision & Gemini Vision),
 * and on-device OCR extraction using Google ML Kit Text Recognition.
 */
object ImageVisionProcessor {

    suspend fun uriToBase64Jpeg(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1024,
        quality: Int = 82
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@runCatching null
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return@runCatching null
            bitmapToBase64Jpeg(decoded, maxDimension = maxDimension, quality = quality)
        }.onFailure { e ->
            Log.e(TAG, "Failed to decode URI to Base64 JPEG", e)
        }.getOrNull()
    }

    fun bitmapToBase64Jpeg(
        bitmap: Bitmap,
        maxDimension: Int = 1024,
        quality: Int = 82
    ): String {
        val scaled = scaleDownIfNeeded(bitmap, maxDimension)
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 95), output)
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    fun base64ToBitmap(base64String: String?): Bitmap? {
        if (base64String.isNullOrBlank()) return null
        return runCatching {
            val clean = base64String
                .substringAfter("base64,", base64String)
                .trim()
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.onFailure { e ->
            Log.e(TAG, "Failed to decode Base64 image", e)
        }.getOrNull()
    }

    /**
     * Runs on-device Google ML Kit Text Recognition on the supplied [base64Image] or [Bitmap]
     * to extract text from documents, receipts, code screenshots, or notes.
     */
    suspend fun extractTextFromBase64(base64Image: String): Result<String> = withContext(Dispatchers.Default) {
        val bitmap = base64ToBitmap(base64Image)
            ?: return@withContext Result.failure(IllegalArgumentException("Unable to decode attached image for OCR."))
        extractTextFromBitmap(bitmap)
    }

    suspend fun extractTextFromBitmap(bitmap: Bitmap): Result<String> = suspendCancellableCoroutine { cont ->
        try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            cont.invokeOnCancellation {
                runCatching { recognizer.close() }
            }
            recognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    val extracted = visionText.text.trim()
                    runCatching { recognizer.close() }
                    if (cont.isActive) {
                        cont.resume(Result.success(extracted))
                    }
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "ML Kit OCR failed", e)
                    runCatching { recognizer.close() }
                    if (cont.isActive) {
                        cont.resume(Result.failure(e))
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "ML Kit initialization error", e)
            if (cont.isActive) {
                cont.resume(Result.failure(e))
            }
        }
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxDimension: Int): Bitmap {
        val width = source.width
        val height = source.height
        val longestSide = max(width, height)
        if (longestSide <= maxDimension || longestSide <= 0) {
            return source
        }
        val ratio = maxDimension.toFloat() / longestSide.toFloat()
        val targetWidth = (width * ratio).roundToInt().coerceAtLeast(1)
        val targetHeight = (height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
    }
}
