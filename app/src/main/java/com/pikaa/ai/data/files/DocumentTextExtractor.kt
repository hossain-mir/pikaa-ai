package com.pikaa.ai.data.files

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "DocumentTextExtractor"
private const val MAX_EXTRACTED_CHARS = 65_000

data class ExtractedDocumentPayload(
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val extractedText: String
)

/**
 * Extracts text from PDF documents (via `pdfbox-android`) and plain text/Markdown files
 * selected through Android's zero-permission Storage Access Framework (`OpenDocument`).
 */
object DocumentTextExtractor {

    private val pdfBoxInitialized = AtomicBoolean(false)

    private fun ensurePdfBoxInitialized(context: Context) {
        if (pdfBoxInitialized.compareAndSet(false, true)) {
            runCatching {
                PDFBoxResourceLoader.init(context.applicationContext)
            }.onFailure { e ->
                pdfBoxInitialized.set(false)
                Log.e(TAG, "Failed to initialize PDFBoxResourceLoader", e)
            }
        }
    }

    suspend fun extractFromUri(
        context: Context,
        uri: Uri
    ): Result<ExtractedDocumentPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            val resolver = appContext.contentResolver
            val mimeType = resolver.getType(uri).orEmpty().ifBlank { "application/octet-stream" }

            var displayName = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.takeIf { it.isNotBlank() }
                ?: "Document"
            var fileSizeBytes = 0L
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx != -1) {
                                displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                            }
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIdx != -1 && !cursor.isNull(sizeIdx)) {
                                fileSizeBytes = cursor.getLong(sizeIdx)
                            }
                        }
                    }
            }

            val isPdf = mimeType.contains("pdf", ignoreCase = true) ||
                displayName.endsWith(".pdf", ignoreCase = true)

            if (isPdf) {
                extractPdf(appContext, uri, displayName, mimeType, fileSizeBytes)
            } else {
                extractPlainText(appContext, uri, displayName, mimeType, fileSizeBytes)
            }
        }.onFailure { e ->
            Log.e(TAG, "Failed to extract document from URI: $uri", e)
        }
    }

    private fun extractPdf(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String,
        reportedSize: Long
    ): ExtractedDocumentPayload {
        ensurePdfBoxInitialized(context)
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open selected PDF file.")

        inputStream.use { stream ->
            PDDocument.load(stream).use { document ->
                val pageCount = document.numberOfPages.coerceAtLeast(1)
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                }
                val rawText = stripper.getText(document).orEmpty()
                val normalized = cleanExtractedText(rawText)
                if (normalized.isBlank()) {
                    throw IllegalStateException(
                        "No selectable text found in \"$fileName\". If this is a scanned PDF, take a screenshot and use Vision OCR in Chat."
                    )
                }
                val resolvedSize = if (reportedSize > 0L) reportedSize else normalized.length.toLong()
                return ExtractedDocumentPayload(
                    fileName = fileName,
                    mimeType = if (mimeType == "application/octet-stream") "application/pdf" else mimeType,
                    fileSizeBytes = resolvedSize,
                    pageCount = pageCount,
                    extractedText = normalized
                )
            }
        }
    }

    private fun extractPlainText(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String,
        reportedSize: Long
    ): ExtractedDocumentPayload {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open selected text file.")

        val content = inputStream.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                val sb = StringBuilder()
                val buffer = CharArray(4096)
                var read = reader.read(buffer)
                while (read != -1 && sb.length < MAX_EXTRACTED_CHARS) {
                    val remaining = MAX_EXTRACTED_CHARS - sb.length
                    sb.append(buffer, 0, minOf(read, remaining))
                    read = reader.read(buffer)
                }
                sb.toString()
            }
        }

        val normalized = cleanExtractedText(content)
        if (normalized.isBlank()) {
            throw IllegalStateException("The selected text file \"$fileName\" is empty.")
        }

        val resolvedSize = if (reportedSize > 0L) reportedSize else normalized.toByteArray(Charsets.UTF_8).size.toLong()
        val estimatedPages = ((normalized.length / 2200) + 1).coerceAtLeast(1)

        return ExtractedDocumentPayload(
            fileName = fileName,
            mimeType = if (mimeType == "application/octet-stream") "text/plain" else mimeType,
            fileSizeBytes = resolvedSize,
            pageCount = estimatedPages,
            extractedText = normalized
        )
    }

    private fun cleanExtractedText(raw: String): String {
        val cleaned = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        return if (cleaned.length > MAX_EXTRACTED_CHARS) {
            cleaned.take(MAX_EXTRACTED_CHARS)
        } else {
            cleaned
        }
    }
}
