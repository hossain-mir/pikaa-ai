package com.pikaa.ai.data.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.util.LruCache
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "ImageVisionProcessor"

/**
 * Handles memory-safe image loading, LRU-cached Base64 encoding/decoding for Vision AI models
 * (Groq Vision & Gemini Vision), and on-device OCR extraction using Google ML Kit Text Recognition.
 */
object ImageVisionProcessor {

    // Bounded in-memory bitmap cache (~1/12th of VM heap, capped at 24 MB)
    private val maxCacheBytes: Int = run {
        val heapBytes = Runtime.getRuntime().maxMemory().coerceAtLeast(16L * 1024L * 1024L)
        val twelfth = (heapBytes / 12L).coerceIn(4L * 1024L * 1024L, 24L * 1024L * 1024L)
        twelfth.toInt()
    }

    private val bitmapCache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return value.allocationByteCount.coerceAtLeast(1)
        }
    }

    /**
     * Two-pass memory-safe URI decode: probes image bounds first (`inJustDecodeBounds = true`),
     * computes a power-of-2 `inSampleSize`, decodes directly near [maxDimension], and recycles
     * temporary bitmaps so high-megapixel photos never trigger OOMs.
     */
    suspend fun uriToBase64Jpeg(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1024,
        quality: Int = 82
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            val sampleSize = calculateInSampleSize(
                rawWidth = boundsOptions.outWidth,
                rawHeight = boundsOptions.outHeight,
                maxDimension = maxDimension
            )

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@runCatching null

            try {
                bitmapToBase64Jpeg(decoded, maxDimension = maxDimension, quality = quality)
            } finally {
                if (!decoded.isRecycled) {
                    decoded.recycle()
                }
            }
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
        return try {
            val output = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 95), output)
            Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        } finally {
            if (scaled !== bitmap && !scaled.isRecycled) {
                scaled.recycle()
            }
        }
    }

    /**
     * Memory-safe sampled decode from raw image [bytes] bounded near [maxDimension].
     */
    fun decodeSampledBitmapFromBytes(
        bytes: ByteArray,
        maxDimension: Int = 1280
    ): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val sampleSize = calculateInSampleSize(
            rawWidth = bounds.outWidth,
            rawHeight = bounds.outHeight,
            maxDimension = maxDimension
        )
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    /**
     * Returns an already-decoded [Bitmap] from the in-memory LRU cache without decoding,
     * or null on cache miss. Safe to call from composition for zero-flicker cache hits.
     */
    fun getCachedBitmap(base64String: String?, maxDimension: Int = 1280): Bitmap? {
        if (base64String.isNullOrBlank()) return null
        val key = buildCacheKey(base64String, maxDimension)
        val cached = bitmapCache.get(key)
        return if (cached != null && !cached.isRecycled) cached else null
    }

    fun base64ToBitmap(base64String: String?, maxDimension: Int = 1280): Bitmap? {
        if (base64String.isNullOrBlank()) return null
        val key = buildCacheKey(base64String, maxDimension)
        bitmapCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }

        return runCatching {
            val clean = base64String
                .substringAfter("base64,", base64String)
                .trim()
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            val decoded = decodeSampledBitmapFromBytes(bytes, maxDimension = maxDimension)
            if (decoded != null) {
                bitmapCache.put(key, decoded)
            }
            decoded
        }.onFailure { e ->
            Log.e(TAG, "Failed to decode Base64 image", e)
        }.getOrNull()
    }

    fun clearBitmapCache() {
        bitmapCache.evictAll()
    }

    fun trimBitmapCache(fractionToKeep: Float = 0.5f) {
        val targetBytes = (maxCacheBytes * fractionToKeep.coerceIn(0f, 1f)).roundToInt()
        bitmapCache.trimToSize(targetBytes)
    }

    internal fun calculateInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        maxDimension: Int
    ): Int {
        if (rawWidth <= 0 || rawHeight <= 0 || maxDimension <= 0) return 1
        var inSampleSize = 1
        val longest = max(rawWidth, rawHeight)
        while ((longest / (inSampleSize * 2)) >= maxDimension) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun buildCacheKey(base64String: String, maxDimension: Int): String {
        val len = base64String.length
        // Fast collision-resistant fingerprint using length + prefix/middle/suffix SHA-256
        val sample = if (len <= 384) {
            base64String
        } else {
            val midStart = (len / 2 - 64).coerceAtLeast(0)
            base64String.substring(0, 128) +
                base64String.substring(midStart, (midStart + 128).coerceAtMost(len)) +
                base64String.substring(len - 128)
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(sample.toByteArray())
        val hex = buildString(20) {
            for (i in 0 until 8) {
                val b = digest[i].toInt() and 0xFF
                append("0123456789abcdef"[b ushr 4])
                append("0123456789abcdef"[b and 0x0F])
            }
        }
        return "${len}_${maxDimension}_$hex"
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
