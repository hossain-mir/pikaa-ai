package com.pikaa.ai.data.vision

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Zero-permission MediaStore gallery saver and FileProvider image sharer
 * compliant with Google Play scoped-storage policies.
 */
object ImageMediaStoreHelper {

    suspend fun saveBase64ImageToGallery(
        context: Context,
        imageBase64: String,
        filePrefix: String = "pikaa_ai"
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = ImageVisionProcessor.base64ToBitmap(imageBase64)
                ?: throw IllegalArgumentException("Could not decode image for saving.")

            val fileName = "${filePrefix}_${System.currentTimeMillis()}.jpg"
            val resolver = context.contentResolver
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/PikaaAI"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val insertedUri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Unable to create MediaStore gallery entry.")

            try {
                resolver.openOutputStream(insertedUri)?.use { output ->
                    val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 94, output)
                    if (!ok) throw IllegalStateException("Failed to write JPEG bytes to gallery.")
                } ?: throw IllegalStateException("Unable to open gallery output stream.")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val publishValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(insertedUri, publishValues, null, null)
                }
                insertedUri
            } catch (e: Exception) {
                resolver.delete(insertedUri, null, null)
                throw e
            }
        }
    }

    suspend fun shareBase64Image(
        context: Context,
        imageBase64: String,
        caption: String = "Created with Pikaa AI"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = ImageVisionProcessor.base64ToBitmap(imageBase64)
                ?: throw IllegalArgumentException("Could not decode image for sharing.")

            val shareDir = File(context.cacheDir, "shared_images").apply {
                if (!exists()) mkdirs()
            }
            // Keep cache tidy by removing older temporary share files
            shareDir.listFiles()
                ?.sortedByDescending { it.lastModified() }
                ?.drop(8)
                ?.forEach { runCatching { it.delete() } }

            val outFile = File(shareDir, "pikaa_share_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { stream ->
                val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 94, stream)
                if (!ok) throw IllegalStateException("Failed to prepare image file for sharing.")
            }

            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, outFile)

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share Pikaa AI Image").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
        }
    }
}
