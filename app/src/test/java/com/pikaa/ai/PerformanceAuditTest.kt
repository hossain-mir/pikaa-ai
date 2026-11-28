package com.pikaa.ai

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pikaa.ai.data.ai.coalesceChunks
import com.pikaa.ai.data.local.ChatMessageEntity
import com.pikaa.ai.data.local.ConversationEntity
import com.pikaa.ai.data.local.PikaaDatabase
import com.pikaa.ai.data.network.SharedHttpClient
import com.pikaa.ai.data.vision.ImageVisionProcessor
import com.pikaa.ai.ui.components.FastDateFormatter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PerformanceAuditTest {

    @Test
    fun `SharedHttpClient shares single ConnectionPool and Dispatcher across custom timeout clients`() {
        val streamClient = SharedHttpClient.newClientBuilder(
            connectTimeoutSeconds = 20L,
            readTimeoutSeconds = 90L
        ).build()
        val searchClient = SharedHttpClient.newClientBuilder(
            connectTimeoutSeconds = 10L,
            readTimeoutSeconds = 12L
        ).build()

        assertSame(SharedHttpClient.baseClient.connectionPool, streamClient.connectionPool)
        assertSame(SharedHttpClient.baseClient.connectionPool, searchClient.connectionPool)
        assertSame(SharedHttpClient.baseClient.dispatcher, streamClient.dispatcher)
        assertSame(SharedHttpClient.baseClient.dispatcher, searchClient.dispatcher)
        assertEquals(90_000, streamClient.readTimeoutMillis)
        assertEquals(12_000, searchClient.readTimeoutMillis)
    }

    @Test
    fun `coalesceChunks emits first token immediately batches rapid bursts and flushes remainder`() = runBlocking {
        var fakeClockNanos = 1_000_000_000L
        val emitted = flow {
            emit("") // skipped
            emit("Hello") // emitted immediately (TTFT = 0)
            fakeClockNanos += 10_000_000L // +10ms -> buffered
            emit(" ")
            fakeClockNanos += 10_000_000L // +20ms -> buffered
            emit("Pikaa")
            fakeClockNanos += 25_000_000L // +45ms (>= 40ms) -> flushes " Pikaa"
            emit("!")
            fakeClockNanos += 5_000_000L // +5ms -> buffered until completion
            emit(" Done.")
        }.coalesceChunks(
            minEmitIntervalMs = 40L,
            maxBufferedChars = 256,
            nanoClock = { fakeClockNanos }
        ).toList()

        assertEquals(listOf("Hello", " Pikaa!", " Done."), emitted)
        assertEquals("Hello Pikaa! Done.", emitted.joinToString(""))
    }

    @Test
    fun `FastDateFormatter is accurate and thread-safe under concurrent formatting`() {
        val sampleMillis = 1_700_000_000_000L
        val expected = FastDateFormatter.format("yyyy-MM-dd HH:mm", sampleMillis, Locale.US)

        val pool = Executors.newFixedThreadPool(4)
        try {
            val tasks = (1..40).map {
                Callable {
                    FastDateFormatter.format("yyyy-MM-dd HH:mm", sampleMillis, Locale.US)
                }
            }
            val results = pool.invokeAll(tasks).map { it.get() }
            assertTrue(results.all { it == expected })
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun `ImageVisionProcessor calculates power-of-2 sample size and caches decoded Base64 bitmaps`() {
        assertEquals(1, ImageVisionProcessor.calculateInSampleSize(800, 600, 1024))
        assertEquals(2, ImageVisionProcessor.calculateInSampleSize(4000, 3000, 1024))
        assertEquals(4, ImageVisionProcessor.calculateInSampleSize(4096, 3072, 1024))
        assertEquals(8, ImageVisionProcessor.calculateInSampleSize(8192, 6144, 1024))

        ImageVisionProcessor.clearBitmapCache()
        val sample = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val b64 = ImageVisionProcessor.bitmapToBase64Jpeg(sample, maxDimension = 64, quality = 85)
        sample.recycle()

        assertNull(ImageVisionProcessor.getCachedBitmap(b64, maxDimension = 128))
        val firstDecode = ImageVisionProcessor.base64ToBitmap(b64, maxDimension = 128)
        assertNotNull(firstDecode)

        val cacheHit = ImageVisionProcessor.getCachedBitmap(b64, maxDimension = 128)
        assertSame(firstDecode, cacheHit)

        ImageVisionProcessor.clearBitmapCache()
        assertNull(ImageVisionProcessor.getCachedBitmap(b64, maxDimension = 128))
    }

    @Test
    fun `PikaaContainer getInstance returns process-wide singleton`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = PikaaContainer.getInstance(context)
        val second = PikaaContainer.getInstance(context)
        assertSame(first, second)
    }

    @Test
    fun `PikaaDatabase v13 builds cleanly with performance indices and executes indexed queries`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PikaaDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val dao = db.pikaaDao()
            val now = System.currentTimeMillis()
            dao.upsertConversation(
                ConversationEntity(
                    id = "conv_perf_1",
                    title = "Performance Audit Notes",
                    previewText = "Indexed search verification",
                    createdAt = now - 5_000L,
                    updatedAt = now,
                    messageCount = 1,
                    isPinned = true,
                    isFavorite = false,
                    category = "RESEARCH"
                )
            )
            dao.upsertMessage(
                ChatMessageEntity(
                    id = "msg_perf_1",
                    conversationId = "conv_perf_1",
                    role = "ASSISTANT",
                    content = "SQLite indices and WAL mode verified.",
                    status = "SENT",
                    timestamp = now
                )
            )

            val convResults = dao.searchConversationsGlobal(
                pattern = "%Performance%",
                startMillis = now - 60_000L,
                endMillis = now + 60_000L
            )
            assertEquals(1, convResults.size)
            assertEquals("conv_perf_1", convResults.first().id)

            val msgResults = dao.searchMessagesGlobal(
                pattern = "%WAL%",
                startMillis = now - 60_000L,
                endMillis = now + 60_000L
            )
            assertEquals(1, msgResults.size)
            assertEquals("msg_perf_1", msgResults.first().id)

            // Verify key SQLite indices exist in schema
            val sqliteDb = db.openHelper.readableDatabase
            val convIndices = mutableSetOf<String>()
            sqliteDb.query("PRAGMA index_list(`conversations`)").use { cursor ->
                val nameCol = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    convIndices.add(cursor.getString(nameCol))
                }
            }
            assertTrue(convIndices.contains("index_conversations_updatedAt"))
            assertTrue(convIndices.contains("index_conversations_isPinned_updatedAt"))
            assertTrue(convIndices.contains("index_conversations_category"))

            val msgIndices = mutableSetOf<String>()
            sqliteDb.query("PRAGMA index_list(`chat_messages`)").use { cursor ->
                val nameCol = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    msgIndices.add(cursor.getString(nameCol))
                }
            }
            assertTrue(msgIndices.contains("index_chat_messages_timestamp"))
            assertTrue(msgIndices.contains("index_chat_messages_conversationId_timestamp"))
        } finally {
            db.close()
        }
    }
}
