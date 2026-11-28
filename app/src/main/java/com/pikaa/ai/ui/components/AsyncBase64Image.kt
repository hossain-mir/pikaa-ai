package com.pikaa.ai.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.pikaa.ai.data.vision.ImageVisionProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Decodes a Base64 image into a Compose [ImageBitmap] without blocking the main thread.
 *
 * - On LRU cache hit, initializes state immediately with zero flicker or extra recomposition.
 * - On cache miss, decodes and downsamples on [Dispatchers.Default] and caches the bitmap
 *   inside [ImageVisionProcessor] for instant reuse when scrolling.
 */
@Composable
fun rememberDecodedImageBitmap(
    imageBase64: String?,
    maxDimension: Int = 1024
): State<ImageBitmap?> {
    val cachedInitial = if (!imageBase64.isNullOrBlank()) {
        ImageVisionProcessor.getCachedBitmap(imageBase64, maxDimension)?.asImageBitmap()
    } else {
        null
    }

    return produceState<ImageBitmap?>(
        initialValue = cachedInitial,
        key1 = imageBase64,
        key2 = maxDimension
    ) {
        if (imageBase64.isNullOrBlank()) {
            value = null
            return@produceState
        }
        val hit = ImageVisionProcessor.getCachedBitmap(imageBase64, maxDimension)
        if (hit != null) {
            value = hit.asImageBitmap()
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            ImageVisionProcessor.base64ToBitmap(imageBase64, maxDimension = maxDimension)?.asImageBitmap()
        }
    }
}
