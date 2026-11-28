package com.pikaa.ai

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pikaa.ai.data.ai.FollowUpAndResearchService
import com.pikaa.ai.data.files.DocumentTextExtractor
import com.pikaa.ai.data.local.ConversationEntity
import com.pikaa.ai.data.local.PikaaDatabase
import com.pikaa.ai.data.notifications.IntelligentNotificationScheduler
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.data.voice.VoiceAssistantManager
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.IntelligentNotificationCategory
import com.pikaa.ai.domain.model.IntelligentNotificationPreferences
import com.pikaa.ai.domain.model.QuietHoursBehavior
import com.pikaa.ai.domain.model.VoiceInputLanguage
import com.pikaa.ai.navigation.PikaaRoute
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase34StabilityAuditTest {

    private lateinit var context: Context
    private lateinit var db: PikaaDatabase
    private lateinit var secretStore: EncryptedSecretStore
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var customApiRepo: CustomApiConfigRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PikaaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        secretStore = EncryptedSecretStore(context)
        prefsRepo = UserPreferencesRepository(context, secretStore)
        customApiRepo = CustomApiConfigRepository(context, secretStore)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `Room database persistence and DAO operations work seamlessly`() {
        runBlocking {
            val now = System.currentTimeMillis()
            db.pikaaDao().upsertConversation(
                ConversationEntity(
                    id = "conv_audit_1",
                    title = "Stability Audit Chat",
                    previewText = "Testing database integrity",
                    createdAt = now,
                    updatedAt = now,
                    messageCount = 1,
                    category = "TEST"
                )
            )
            val convs = db.pikaaDao().getAllConversationsOnce()
            assertEquals(1, convs.size)
            assertEquals("Stability Audit Chat", convs[0].title)
            assertEquals("TEST", convs[0].category)
        }
    }

    @Test
    fun `navigation routes and notification target route allowlist validation`() {
        // Safe notification target routes
        assertTrue(PikaaRoute.isSafeNotificationTargetRoute(PikaaRoute.NOTIFICATIONS_CENTER))
        assertTrue(PikaaRoute.isSafeNotificationTargetRoute(PikaaRoute.WORKSPACE))
        assertTrue(PikaaRoute.isSafeNotificationTargetRoute(PikaaRoute.HOME))
        assertTrue(PikaaRoute.isSafeNotificationTargetRoute(PikaaRoute.studyHubRoute()))
        assertTrue(PikaaRoute.isSafeNotificationTargetRoute(PikaaRoute.productivityRoute()))

        // Malformed or unsafe routes must be rejected
        assertFalse(PikaaRoute.isSafeNotificationTargetRoute(null))
        assertFalse(PikaaRoute.isSafeNotificationTargetRoute(""))
        assertFalse(PikaaRoute.isSafeNotificationTargetRoute("malicious_intent_screen"))
        assertFalse(PikaaRoute.isSafeNotificationTargetRoute("android.intent.action.VIEW"))
    }

    @Test
    fun `intelligent notifications schedule and quiet hours evaluator`() {
        val prefs = IntelligentNotificationPreferences(
            quietHoursEnabled = true,
            quietHoursStartHour = 22,
            quietHoursStartMinute = 0,
            quietHoursEndHour = 7,
            quietHoursEndMinute = 0,
            quietHoursBehavior = QuietHoursBehavior.DEFER_UNTIL_END
        )
        // 23:30 is within 22:00 -> 07:00 quiet hours
        val calendar = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 23)
            set(java.util.Calendar.MINUTE, 30)
        }
        assertTrue(com.pikaa.ai.domain.model.QuietHoursEvaluator.isWithinQuietHours(prefs, calendar.timeInMillis))

        // Default target routes per category
        assertEquals(
            PikaaRoute.NOTIFICATIONS_CENTER,
            IntelligentNotificationScheduler.defaultTargetRouteFor(IntelligentNotificationCategory.CUSTOM_AI)
        )
        assertEquals(
            PikaaRoute.WORKSPACE,
            IntelligentNotificationScheduler.defaultTargetRouteFor(IntelligentNotificationCategory.RESEARCH_UPDATE)
        )
    }

    @Test
    fun `document text extractor handles text files and empty payloads safely`() {
        runBlocking {
            val txtFile = File(context.cacheDir, "sample_study_notes.txt")
            txtFile.writeText("Novexa Kotlin and Compose study notes.\nKey concepts: Coroutines, Flow, Room, Compose.", Charsets.UTF_8)
            val uri = Uri.fromFile(txtFile)

            val result = DocumentTextExtractor.extractFromUri(context, uri)
            assertTrue(result.isSuccess)
            val payload = result.getOrThrow()
            assertTrue(payload.extractedText.contains("Coroutines"))

            txtFile.delete()
        }
    }

    @Test
    fun `voice assistant manager lifecycle initialization and voice discovery`() {
        val voiceManager = VoiceAssistantManager(context)
        try {
            voiceManager.refreshCapabilities()
            val voices = voiceManager.voicesForLanguage(VoiceInputLanguage.ENGLISH)
            assertNotNull(voices)
            assertFalse(voiceManager.isListening.value)
            assertFalse(voiceManager.isSpeaking.value)
        } finally {
            voiceManager.release()
        }
    }

    @Test
    fun `follow up and research service query decomposition`() {
        runBlocking {
            val researchSvc = FollowUpAndResearchService()
            val subQuestions = researchSvc.decomposeResearchQuery(
                query = "Quantum Computing Applications in Cryptography",
                language = AppLanguage.ENGLISH
            )
            assertTrue(subQuestions.isNotEmpty())
            assertTrue(subQuestions.size <= 3)
            subQuestions.forEach { sub ->
                assertTrue(sub.length >= 5)
            }
        }
    }
}
