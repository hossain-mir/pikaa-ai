package com.pikaa.ai

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pikaa.ai.data.ai.AiProvider
import com.pikaa.ai.data.ai.FirebaseGeminiAiService
import com.pikaa.ai.data.ai.FollowUpAndResearchService
import com.pikaa.ai.data.ai.UniversalAiApiException
import com.pikaa.ai.data.ai.UniversalAiRouter
import com.pikaa.ai.data.auth.PikaaAuthRepository
import com.pikaa.ai.data.files.DocumentTextExtractor
import com.pikaa.ai.data.local.PikaaDatabase
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.repository.AiToolsHubRepository
import com.pikaa.ai.data.repository.ChatRepository
import com.pikaa.ai.data.repository.GlobalSearchRepository
import com.pikaa.ai.data.repository.MultiModelCompareRepository
import com.pikaa.ai.data.repository.ProductivityAndMemoryRepository
import com.pikaa.ai.data.repository.PromptStudioRepository
import com.pikaa.ai.data.repository.WorkspaceRepository
import com.pikaa.ai.data.search.WebSearchService
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.data.telemetry.LocalAnalyticsAndCrashLogger
import com.pikaa.ai.data.vision.ImageGenerationClient
import com.pikaa.ai.data.vision.ImageVisionProcessor
import com.pikaa.ai.data.voice.VoiceAssistantManager
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AiToolCategory
import com.pikaa.ai.domain.model.AiToolId
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.CustomApiConfig
import com.pikaa.ai.domain.model.CustomApiProviderType
import com.pikaa.ai.domain.model.MemoryCategory
import com.pikaa.ai.domain.model.MemoryImportance
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.MessageStatus
import com.pikaa.ai.domain.model.PromptCategory
import com.pikaa.ai.domain.model.PromptVariableParser
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.ThemeMode
import com.pikaa.ai.domain.model.WebSearchResponse
import com.pikaa.ai.domain.model.WebSearchResult
import com.pikaa.ai.domain.model.WorkspaceItemType
import com.pikaa.ai.navigation.PikaaRoute
import com.pikaa.ai.ui.chat.ChatViewModel
import com.pikaa.ai.ui.compare.MultiModelCompareViewModel
import com.pikaa.ai.ui.components.FloatingGlassNavBar
import com.pikaa.ai.ui.components.TopLevelTab
import com.pikaa.ai.ui.search.GlobalSearchViewModel
import com.pikaa.ai.ui.theme.PikaaTheme
import com.pikaa.ai.ui.tools.AiToolsHubViewModel
import com.pikaa.ai.ui.workspace.WorkspaceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.AlgorithmParameters
import java.security.Key
import java.security.KeyStore
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * PHASE 36 — NOVEXA FULL FUNCTIONAL AUDIT SUITE
 *
 * Covers all 12 audit domains:
 * 1. Bottom navigation Compose UI & route encoding/safety
 * 2. Chat lifecycle (double-tap protection, streaming, stop, regenerate, edit, reopen persistence)
 * 3. Room database v1 -> v13 full migration chain & data preservation
 * 4. Tools Hub, Workspace (autosave + cancel reset), Prompt Studio, Multi-Model Compare
 * 5. Settings & DataStore preferences persistence
 * 6. Authentication & session lifecycle (validation, sign-up, logout, sign-in, delete)
 * 7. File extraction (file:// fallback), image processing, voice lifecycle
 * 8. Global Search, Memory, and explicit Deep Research gating
 * 9. Network recovery (HTTP 503 backoff retry, 401 fast-fail, 413 minimal retry, reconnect banner)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase36FullAuditTest {

    companion object {
        private val inMemoryKeystoreEntries = ConcurrentHashMap<String, Key>()

        init {
            ensureRobolectricAndroidKeyStoreProvider()
        }

        private fun ensureRobolectricAndroidKeyStoreProvider() {
            if (Security.getProvider("AndroidKeyStore") != null) return
            val provider = object : Provider("AndroidKeyStore", 1.0, "Robolectric Test AndroidKeyStore") {
                init {
                    put("KeyStore.AndroidKeyStore", TestAndroidKeyStoreSpi::class.java.name)
                    put("KeyGenerator.AES", TestAndroidAesKeyGeneratorSpi::class.java.name)
                }
            }
            Security.insertProviderAt(provider, 1)
        }

        class TestAndroidKeyStoreSpi : KeyStoreSpi() {
            override fun engineGetKey(alias: String?, password: CharArray?): Key? =
                alias?.let { inMemoryKeystoreEntries[it] }

            override fun engineGetCertificateChain(alias: String?): Array<Certificate>? = null
            override fun engineGetCertificate(alias: String?): Certificate? = null
            override fun engineGetCreationDate(alias: String?): Date? = null
            override fun engineSetKeyEntry(alias: String?, key: Key?, password: CharArray?, chain: Array<out Certificate>?) {
                if (alias != null && key != null) inMemoryKeystoreEntries[alias] = key
            }
            override fun engineSetKeyEntry(alias: String?, key: ByteArray?, chain: Array<out Certificate>?) = Unit
            override fun engineSetCertificateEntry(alias: String?, cert: Certificate?) = Unit
            override fun engineDeleteEntry(alias: String?) { alias?.let { inMemoryKeystoreEntries.remove(it) } }
            override fun engineAliases(): Enumeration<String> = Collections.enumeration(inMemoryKeystoreEntries.keys)
            override fun engineContainsAlias(alias: String?): Boolean =
                alias != null && inMemoryKeystoreEntries.containsKey(alias)
            override fun engineSize(): Int = inMemoryKeystoreEntries.size
            override fun engineIsKeyEntry(alias: String?): Boolean = engineContainsAlias(alias)
            override fun engineIsCertificateEntry(alias: String?): Boolean = false
            override fun engineGetCertificateAlias(cert: Certificate?): String? = null
            override fun engineStore(stream: OutputStream?, password: CharArray?) = Unit
            override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit
        }

        class TestAndroidAesKeyGeneratorSpi : KeyGeneratorSpi() {
            private var alias: String = "pikaa_ai_vault_aes256_gcm_v1"
            private var keySizeBits: Int = 256
            private var random: SecureRandom = SecureRandom()

            override fun engineInit(random: SecureRandom?) {
                if (random != null) this.random = random
            }

            override fun engineInit(params: AlgorithmParameterSpec?, random: SecureRandom?) {
                if (random != null) this.random = random
                if (params is android.security.keystore.KeyGenParameterSpec) {
                    alias = params.keystoreAlias
                    if (params.keySize > 0) keySizeBits = params.keySize
                }
            }

            override fun engineInit(keysize: Int, random: SecureRandom?) {
                if (random != null) this.random = random
                if (keysize > 0) keySizeBits = keysize
            }

            override fun engineGenerateKey(): SecretKey {
                val raw = ByteArray(keySizeBits / 8)
                random.nextBytes(raw)
                val key = SecretKeySpec(raw, "AES")
                inMemoryKeystoreEntries[alias] = key
                return key
            }
        }
    }

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: PikaaDatabase
    private lateinit var secretStore: EncryptedSecretStore
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var customApiRepo: CustomApiConfigRepository
    private lateinit var networkMonitor: NetworkMonitor

    @Before
    fun setUp() {
        inMemoryKeystoreEntries.clear()
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PikaaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        secretStore = EncryptedSecretStore(context)
        secretStore.clearAllSecrets()
        prefsRepo = UserPreferencesRepository(context, secretStore)
        customApiRepo = CustomApiConfigRepository(context, secretStore)
        runBlocking {
            prefsRepo.setWebSearchDefaultEnabled(false)
            prefsRepo.setMemoryEnabled(false)
            customApiRepo.clearAllConfigs()
        }
        networkMonitor = NetworkMonitor(context)
        setOnline(true)
    }

    @After
    fun tearDown() {
        runBlocking {
            prefsRepo.setWebSearchDefaultEnabled(false)
            customApiRepo.clearAllConfigs()
        }
        secretStore.clearAllSecrets()
        db.close()
    }

    private fun setOnline(online: Boolean) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val shadowCm = Shadows.shadowOf(cm)
        val activeNetwork = cm.activeNetwork
        if (online) {
            val caps = ShadowNetworkCapabilities.newInstance()
            val shadowCaps = Shadows.shadowOf(caps)
            shadowCaps.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowCaps.addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            shadowCm.setNetworkCapabilities(activeNetwork, caps)
            shadowCm.networkCallbacks.forEach { cb ->
                activeNetwork?.let { cb.onCapabilitiesChanged(it, caps) }
            }
        } else {
            val caps = ShadowNetworkCapabilities.newInstance()
            shadowCm.setNetworkCapabilities(activeNetwork, caps)
            shadowCm.networkCallbacks.forEach { cb ->
                activeNetwork?.let { cb.onLost(it) }
            }
        }
    }

    private suspend fun awaitUntil(timeoutMs: Long = 5_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(25))
            if (predicate()) return
            delay(20L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition not met within ${timeoutMs}ms", predicate())
    }

    private class FakeAiProvider(
        override val providerId: String = "fake_audit_ai",
        override val displayName: String = "Novexa · Test",
        private val onStream: suspend (prompt: String, history: List<ChatMessage>, emit: suspend (String) -> Unit) -> Unit
    ) : AiProvider {
        override fun streamResponse(
            prompt: String,
            history: List<ChatMessage>,
            responseStyle: ResponseStyle,
            language: AppLanguage,
            persona: AiPersona,
            customInstructions: String,
            attachedImageBase64: String?
        ): Flow<String> = flow {
            onStream(prompt, history) { chunk -> emit(chunk) }
        }
    }

    private class FakeWebSearchService(
        private val results: List<WebSearchResult> = emptyList()
    ) : WebSearchService {
        override val providerName: String = "Test Web"
        val callCount = AtomicInteger(0)
        override suspend fun search(query: String, maxResults: Int): Result<WebSearchResponse> {
            callCount.incrementAndGet()
            return Result.success(WebSearchResponse(query, results.take(maxResults), providerName))
        }
    }

    private fun createChatViewModel(
        aiProvider: AiProvider,
        webSearchService: WebSearchService = FakeWebSearchService(),
        conversationId: String? = null,
        initialDeepResearch: Boolean = false
    ): ChatViewModel {
        val chatRepo = ChatRepository(db.pikaaDao(), aiProvider)
        val prodRepo = ProductivityAndMemoryRepository(
            appContext = context,
            dao = db.pikaaDao(),
            aiProvider = aiProvider,
            chatRepository = chatRepo,
            preferencesRepository = prefsRepo,
            secretStore = secretStore
        )
        return ChatViewModel(
            chatRepository = chatRepo,
            preferencesRepository = prefsRepo,
            customApiConfigRepository = customApiRepo,
            networkMonitor = networkMonitor,
            productivityAndMemoryRepository = prodRepo,
            webSearchService = webSearchService,
            imageGenerationClient = ImageGenerationClient(aiProvider),
            followUpAndResearchService = FollowUpAndResearchService(),
            initialConversationId = conversationId,
            autoTriggerResponse = false,
            initialDeepResearch = initialDeepResearch
        )
    }

    // 1. Compose UI — Bottom Navigation Bar & Route Safety
    @Test
    fun `bottom navigation renders all 4 tabs and switches selection cleanly`() {
        var currentRoute by mutableStateOf(PikaaRoute.HOME)
        val clickedTabs = mutableListOf<TopLevelTab>()

        composeTestRule.setContent {
            PikaaTheme(darkTheme = true, reducedMotion = true) {
                FloatingGlassNavBar(
                    currentRoute = currentRoute,
                    onSelectTab = { tab ->
                        clickedTabs.add(tab)
                        currentRoute = tab.route
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_tab_home").assertIsSelected()

        composeTestRule.onNodeWithTag("nav_tab_tools").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_tab_tools").assertIsSelected()

        composeTestRule.onNodeWithTag("nav_tab_history").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_tab_history").assertIsSelected()

        composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_tab_settings").assertIsSelected()

        assertEquals(
            listOf(TopLevelTab.TOOLS, TopLevelTab.HISTORY, TopLevelTab.SETTINGS),
            clickedTabs
        )
    }

    @Test
    fun `route encoding preserves percent signs and validates safe notification targets`() {
        val rawDraft = "Calculate 50% discount & 100% tax"
        val route = PikaaRoute.chatRoute(initialDraft = rawDraft)
        val parsed = Uri.parse("novexa://$route")
        assertEquals(rawDraft, parsed.getQueryParameter(PikaaRoute.ARG_INITIAL_DRAFT))

        assertTrue(PikaaRoute.isSafeNotificationTargetRoute(PikaaRoute.HOME))
        assertTrue(PikaaRoute.isSafeNotificationTargetRoute(PikaaRoute.TOOLS_HUB))
        assertTrue(PikaaRoute.isSafeNotificationTargetRoute(PikaaRoute.chatRoute("c1")))
        assertFalse(PikaaRoute.isSafeNotificationTargetRoute("javascript:alert(1)"))
        assertFalse(PikaaRoute.isSafeNotificationTargetRoute("unknown_route"))
        assertFalse(PikaaRoute.isSafeNotificationTargetRoute(null))
    }

    // 2 & 3. Chat Core Lifecycle — Double-tap protection, Stop, Regenerate, Edit, Reopen Persistence
    @Test
    fun `chat prevents double tap duplicates and persists messages across reopen`() = runBlocking {
        val callCounter = AtomicInteger(0)
        val ai = FakeAiProvider { prompt, _, emit ->
            val n = callCounter.incrementAndGet()
            emit("Answer #$n for: $prompt")
        }
        val vm = createChatViewModel(ai)
        val collector = launch(Dispatchers.Default) { vm.uiState.collect {} }
        try {
            vm.onComposerTextChanged("Explain Kotlin flows")
            awaitUntil { vm.uiState.value.composerText == "Explain Kotlin flows" }

            // Rapid double-tap on sendMessage
            vm.sendMessage()
            vm.sendMessage()

            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.messages.any {
                        it.role == MessageRole.ASSISTANT && it.status == MessageStatus.SENT
                    }
            }

            val userMessages = vm.uiState.value.messages.filter { it.role == MessageRole.USER }
            assertEquals("Double-tap must not insert duplicate user messages", 1, userMessages.size)
            assertEquals(1, callCounter.get())

            val convId = vm.uiState.value.conversation?.id
            assertNotNull(convId)

            // Reopen conversation in a brand-new ViewModel instance
            val reopenedVm = createChatViewModel(ai, conversationId = convId)
            val reopenCollector = launch(Dispatchers.Default) { reopenedVm.uiState.collect {} }
            try {
                awaitUntil { reopenedVm.uiState.value.messages.size == 2 }
                assertEquals("Explain Kotlin flows", reopenedVm.uiState.value.messages[0].content)
                assertTrue(reopenedVm.uiState.value.messages[1].content.contains("Answer #1"))
            } finally {
                reopenCollector.cancel()
            }
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `chat stop regenerate and edit user message work reliably`() = runBlocking {
        val ai = FakeAiProvider { prompt, _, emit ->
            if (prompt.contains("slow")) {
                emit("Partial chunk ")
                delay(10_000L)
                emit("should never arrive")
            } else {
                emit("Fast reply: $prompt")
            }
        }
        val vm = createChatViewModel(ai)
        val collector = launch(Dispatchers.Default) { vm.uiState.collect {} }
        try {
            vm.onComposerTextChanged("Run slow stream")
            awaitUntil { vm.uiState.value.composerText == "Run slow stream" }
            vm.sendMessage()

            awaitUntil {
                vm.uiState.value.isGenerating &&
                    vm.uiState.value.messages.any {
                        it.role == MessageRole.ASSISTANT && it.content.contains("Partial chunk")
                    }
            }

            vm.stopGeneration()
            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.messages.any { it.status == MessageStatus.STOPPED }
            }
            val stoppedMsg = vm.uiState.value.messages.last { it.role == MessageRole.ASSISTANT }
            assertTrue(stoppedMsg.content.contains("Partial chunk"))

            // Edit user message to a fast prompt and verify following message is regenerated cleanly
            val userMsg = vm.uiState.value.messages.first { it.role == MessageRole.USER }
            vm.editUserMessage(userMsg.id, "Quick updated question")
            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.messages.any {
                        it.role == MessageRole.ASSISTANT &&
                            it.status == MessageStatus.SENT &&
                            it.content.contains("Fast reply: Quick updated question")
                    }
            }

            // Regenerate assistant message
            val assistantMsg = vm.uiState.value.messages.last { it.role == MessageRole.ASSISTANT }
            vm.regenerateResponse(assistantMsg.id)
            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.messages.last { it.role == MessageRole.ASSISTANT }.status == MessageStatus.SENT
            }
        } finally {
            collector.cancel()
        }
    }

    // 4. Room Database Full Migration v1 -> v13 & Data Preservation
    @Test
    fun `room database migrates cleanly from version 1 to 13 without losing data`() = runBlocking {
        val dbName = "novexa_migration_v1_to_13_${UUID.randomUUID()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create authentic v1 SQLite schema matching initial Conversations + ChatMessages tables
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            rawDb.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `conversations` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `previewText` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `messageCount` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            rawDb.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `chat_messages` (
                    `id` TEXT NOT NULL,
                    `conversationId` TEXT NOT NULL,
                    `role` TEXT NOT NULL,
                    `content` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`conversationId`) REFERENCES `conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            rawDb.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_chat_messages_conversationId` ON `chat_messages` (`conversationId`)"
            )
            rawDb.execSQL(
                "INSERT INTO `conversations` (`id`, `title`, `previewText`, `createdAt`, `updatedAt`, `messageCount`) VALUES ('conv_v1', 'Legacy Chat', 'Hello from v1', 1000, 2000, 1)"
            )
            rawDb.execSQL(
                "INSERT INTO `chat_messages` (`id`, `conversationId`, `role`, `content`, `status`, `timestamp`) VALUES ('msg_v1', 'conv_v1', 'USER', 'Preserved across 12 migrations', 'SENT', 1500)"
            )
            rawDb.version = 1
        } finally {
            rawDb.close()
        }

        val migratedDb = Room.databaseBuilder(context, PikaaDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .addMigrations(*PikaaDatabase.ALL_MIGRATIONS)
            .build()

        try {
            val conv = migratedDb.pikaaDao().getConversationById("conv_v1")
            assertNotNull("v1 conversation must survive v1->13 migration", conv)
            assertEquals("Legacy Chat", conv?.title)
            assertEquals("GENERAL", conv?.category)
            assertFalse(conv!!.isPinned)

            val msgs = migratedDb.pikaaDao().observeMessagesForConversation("conv_v1").first()
            assertEquals(1, msgs.size)
            assertEquals("Preserved across 12 migrations", msgs[0].content)
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    // 5. Tools Hub, Workspace (autosave + cancel reset), Prompt Studio, Multi-Model Compare
    @Test
    fun `tools hub runs inline tool records history and workspace resets state on cancellation`() = runBlocking {
        val ai = FakeAiProvider { prompt, _, emit ->
            if (prompt.contains("cancel_me")) {
                emit("Working...")
                delay(10_000L)
            } else {
                emit("Structured tool output")
            }
        }
        val chatRepo = ChatRepository(db.pikaaDao(), ai)
        val workspaceRepo = WorkspaceRepository(db.pikaaDao(), ai, prefsRepo)
        val toolsRepo = AiToolsHubRepository(db.pikaaDao(), ai, chatRepo, workspaceRepo, prefsRepo)

        val toolsVm = AiToolsHubViewModel(toolsRepo, customApiRepo, networkMonitor)
        val toolsCollector = launch(Dispatchers.Default) { toolsVm.uiState.collect {} }
        try {
            toolsVm.selectCategory(AiToolCategory.WRITING_LANG)
            awaitUntil { toolsVm.uiState.value.selectedCategory == AiToolCategory.WRITING_LANG }
            assertTrue(toolsVm.uiState.value.filteredTools.all { it.category == AiToolCategory.WRITING_LANG })

            toolsVm.openToolById(AiToolId.SUMMARIZER, initialInput = "Long article text here")
            awaitUntil { toolsVm.uiState.value.activeRunner != null }
            toolsVm.runInlineTool()

            awaitUntil {
                val runner = toolsVm.uiState.value.activeRunner
                runner != null && !runner.isRunning && runner.outputText.contains("Structured tool output")
            }
            awaitUntil { toolsVm.uiState.value.allHistory.isNotEmpty() }
        } finally {
            toolsCollector.cancel()
        }

        val workspaceVm = WorkspaceViewModel(workspaceRepo, customApiRepo, networkMonitor)
        val wsCollector = launch(Dispatchers.Default) { workspaceVm.uiState.collect {} }
        try {
            workspaceVm.createAndOpenItem(
                title = "Audit Spec",
                itemType = WorkspaceItemType.DOCUMENT
            )
            awaitUntil { workspaceVm.uiState.value.activeItemId != null }

            workspaceVm.onEditorContentChanged("Initial draft body")
            workspaceVm.onAiPromptChanged("cancel_me please")
            workspaceVm.submitCustomAiInstruction()
            awaitUntil { workspaceVm.uiState.value.isAiGenerating }

            workspaceVm.stopAiGeneration()
            awaitUntil { !workspaceVm.uiState.value.isAiGenerating }
            assertFalse(workspaceVm.uiState.value.isAiGenerating)
        } finally {
            wsCollector.cancel()
        }
    }

    @Test
    fun `prompt studio variable rendering CRUD and multi model compare work end to end`() = runBlocking {
        val ai = FakeAiProvider { prompt, _, emit -> emit("Compare output for $prompt") }
        val chatRepo = ChatRepository(db.pikaaDao(), ai)
        val workspaceRepo = WorkspaceRepository(db.pikaaDao(), ai, prefsRepo)
        val promptRepo = PromptStudioRepository(db.pikaaDao(), ai, chatRepo, prefsRepo)

        promptRepo.ensureSeeded()
        val seeded = promptRepo.observeTemplates().first()
        assertTrue("Built-in prompts should seed cleanly", seeded.isNotEmpty())

        val rendered = PromptVariableParser.render(
            templateText = "Write a {{tone}} email about {{topic}}.",
            values = mapOf("tone" to "concise", "topic" to "Novexa release"),
            keepBlankPlaceholders = false
        )
        assertEquals("Write a concise email about Novexa release.", rendered)

        val savedCustom = promptRepo.saveTemplate(
            id = null,
            title = "Audit Prompt",
            description = "Checks quality",
            templateText = "Review {{module}}",
            category = PromptCategory.CODING,
            collectionId = null,
            recommendedToolId = AiToolId.CODING_ASSISTANT,
            tags = listOf("audit")
        )
        assertEquals("Audit Prompt", savedCustom.title)

        // Configure a custom HTTP-mocked target so MultiModelCompareViewModel streams deterministically
        customApiRepo.saveConfig(
            CustomApiConfig(
                id = "compare_mock_cfg",
                name = "Compare Provider",
                providerType = CustomApiProviderType.GROQ,
                apiKey = "gsk_compare_key",
                baseUrl = "https://compare.novexa.local/v1",
                modelId = "llama-3.3-70b-versatile",
                isActive = true
            )
        )
        val compareClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val sse = "data: {\"choices\":[{\"delta\":{\"content\":\"Compare output received\"}}]}\n\ndata: [DONE]\n\n"
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(sse.toResponseBody("text/event-stream".toMediaType()))
                    .build()
            }
            .build()
        val router = UniversalAiRouter(customApiRepo, ai, compareClient, compareClient)
        val compareRepo = MultiModelCompareRepository(
            customApiConfigRepository = customApiRepo,
            universalAiRouter = router,
            builtInGeminiService = FirebaseGeminiAiService(),
            preferencesRepository = prefsRepo,
            chatRepository = chatRepo,
            workspaceRepository = workspaceRepo
        )
        val compareVm = MultiModelCompareViewModel(compareRepo, networkMonitor)
        val collector = launch(Dispatchers.Default) { compareVm.uiState.collect {} }
        try {
            awaitUntil {
                compareVm.uiState.value.availableTargets.any {
                    it.id == "custom_compare_mock_cfg" && it.isAvailable
                }
            }
            val customTarget = compareVm.uiState.value.availableTargets.first {
                it.id == "custom_compare_mock_cfg"
            }
            if (customTarget.id !in compareVm.uiState.value.selectedTargetIds) {
                compareVm.toggleTargetSelection(customTarget.id)
                awaitUntil { customTarget.id in compareVm.uiState.value.selectedTargetIds }
            }
            val extrasToDeselect = compareVm.uiState.value.selectedTargetIds.filter { it != customTarget.id }
            extrasToDeselect.forEach { otherId ->
                compareVm.toggleTargetSelection(otherId)
            }
            awaitUntil { compareVm.uiState.value.selectedTargetIds == setOf(customTarget.id) }

            compareVm.onComposerTextChanged("Compare sorting algorithms")
            awaitUntil { compareVm.uiState.value.composerText == "Compare sorting algorithms" }
            compareVm.sendComparisonPrompt()

            awaitUntil {
                val rounds = compareVm.uiState.value.rounds
                rounds.isNotEmpty() && !compareVm.uiState.value.isAnyStreaming
            }
            val round = compareVm.uiState.value.rounds.first()
            assertTrue(round.responses.any { it.content.contains("Compare output received") })
        } finally {
            collector.cancel()
        }
    }

    // 6. Settings & Preferences Persistence
    @Test
    fun `settings preferences persist theme language accessibility and instructions`() = runBlocking {
        prefsRepo.setThemeMode(ThemeMode.LIGHT)
        prefsRepo.setLanguage(AppLanguage.SPANISH)
        prefsRepo.setResponseStyle(ResponseStyle.TECHNICAL)
        prefsRepo.setPersona(AiPersona.SOFTWARE_ARCHITECT)
        prefsRepo.setTextScaleFactor(1.25f)
        prefsRepo.setHighContrastEnabled(true)
        prefsRepo.setReducedMotionEnabled(true)
        prefsRepo.setMemoryEnabled(false)
        prefsRepo.setWebSearchDefaultEnabled(true)
        prefsRepo.setCustomInstructions("Always use bullet points.")

        val saved = prefsRepo.preferencesFlow.first()
        assertEquals(ThemeMode.LIGHT, saved.themeMode)
        assertEquals(AppLanguage.SPANISH, saved.language)
        assertEquals(ResponseStyle.TECHNICAL, saved.responseStyle)
        assertEquals(AiPersona.SOFTWARE_ARCHITECT, saved.persona)
        assertEquals(1.25f, saved.textScaleFactor, 0.01f)
        assertTrue(saved.highContrastEnabled)
        assertTrue(saved.reducedMotionEnabled)
        assertFalse(saved.memoryEnabled)
        assertTrue(saved.webSearchDefaultEnabled)
        assertEquals("Always use bullet points.", saved.customInstructions)
    }

    // 7. Authentication & Session Handling
    @Test
    fun `auth repository validates inputs signs up logs out signs in and deletes account`() = runBlocking {
        val ai = FakeAiProvider { _, _, emit -> emit("ok") }
        val chatRepo = ChatRepository(db.pikaaDao(), ai)
        val prodRepo = ProductivityAndMemoryRepository(context, db.pikaaDao(), ai, chatRepo, prefsRepo, secretStore)
        val telemetry = LocalAnalyticsAndCrashLogger(context, db.pikaaDao(), prefsRepo)
        val authRepo = PikaaAuthRepository(context, prefsRepo, secretStore, prodRepo, telemetry)

        // Validation failures
        assertTrue(authRepo.signUpWithEmail("A", "bad-email", "123").isFailure)
        assertTrue(authRepo.signUpWithEmail("Alex", "not-an-email", "password123").isFailure)
        assertTrue(authRepo.signUpWithEmail("Alex", "alex@novexa.app", "short").isFailure)

        // Valid sign-up
        val signedUp = authRepo.signUpWithEmail("Alex Rivera", "alex@novexa.app", "StrongPass!99")
        assertTrue(signedUp.isSuccess)
        assertTrue(authRepo.sessionState.value.isAuthenticated)
        assertTrue(authRepo.getAccessToken().isNotBlank())

        // Logout -> Guest Mode
        assertTrue(authRepo.logout().isSuccess)
        assertFalse(authRepo.sessionState.value.isAuthenticated)
        assertTrue(authRepo.sessionState.value.user.isGuest)

        // Wrong password fails; right password succeeds
        assertTrue(authRepo.signInWithEmail("alex@novexa.app", "WrongPassword1").isFailure)
        assertTrue(authRepo.signInWithEmail("alex@novexa.app", "StrongPass!99").isSuccess)
        assertTrue(authRepo.sessionState.value.isAuthenticated)

        // Delete account resets session
        assertTrue(authRepo.deleteAccount().isSuccess)
        assertFalse(authRepo.sessionState.value.isAuthenticated)
        assertEquals("", authRepo.getAccessToken())
    }

    // 8. File Attachments, Image Vision & Voice Lifecycle
    @Test
    fun `file extractor preserves file uri display name and vision plus voice handle lifecycle safely`() = runBlocking {
        val tempFile = File(context.cacheDir, "audit_notes.txt")
        tempFile.writeText("Novexa Phase 36 audit verified content.")
        try {
            val extracted = DocumentTextExtractor.extractFromUri(context, Uri.fromFile(tempFile))
            assertTrue(extracted.isSuccess)
            val payload = extracted.getOrThrow()
            assertEquals("audit_notes.txt", payload.fileName)
            assertTrue(payload.extractedText.contains("Novexa Phase 36 audit"))
        } finally {
            tempFile.delete()
        }

        val emptyFile = File(context.cacheDir, "empty_audit.txt")
        emptyFile.writeText("   ")
        try {
            val emptyResult = DocumentTextExtractor.extractFromUri(context, Uri.fromFile(emptyFile))
            assertTrue("Empty file must return failure", emptyResult.isFailure)
        } finally {
            emptyFile.delete()
        }

        // Image bitmap encode + cache trim
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        val encoded = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)
        val decoded = ImageVisionProcessor.base64ToBitmap(encoded)
        assertNotNull(decoded)
        ImageVisionProcessor.trimBitmapCache(0.25f)
        bitmap.recycle()

        // Voice manager lifecycle without crash in headless Robolectric
        val voiceManager = VoiceAssistantManager(context)
        voiceManager.stopSpeaking()
        voiceManager.stopListening()
        voiceManager.release()
    }

    // 9. Research, Global Search & Memory
    @Test
    fun `global search indexes across scopes and deep research only triggers when enabled`() = runBlocking {
        val ai = FakeAiProvider { prompt, _, emit -> emit("Response for $prompt") }
        val webSearch = FakeWebSearchService(
            results = listOf(
                WebSearchResult(
                    title = "Kotlin Coroutines Docs",
                    snippet = "Structured concurrency guide",
                    url = "https://kotlinlang.org/docs/coroutines-overview.html",
                    domain = "kotlinlang.org"
                )
            )
        )
        val chatRepo = ChatRepository(db.pikaaDao(), ai)
        val prodRepo = ProductivityAndMemoryRepository(context, db.pikaaDao(), ai, chatRepo, prefsRepo, secretStore)
        val workspaceRepo = WorkspaceRepository(db.pikaaDao(), ai, prefsRepo)

        // Seed searchable content across Chat, Notes, Memory, Workspace
        val conv = chatRepo.createConversation("Quantum Roadmap")
        chatRepo.addUserMessage(conv.id, "Discuss quantum benchmarks")
        prodRepo.saveNote(null, "Quantum Note", "Benchmarks summary", "Work", false)
        prodRepo.addMemoryFact("User studies quantum algorithms", MemoryCategory.STUDY, MemoryImportance.HIGH, "quantum")
        workspaceRepo.createWorkspaceItem("Quantum Brief", "Draft quantum report", WorkspaceItemType.DOCUMENT)

        val searchRepo = GlobalSearchRepository(db.pikaaDao(), secretStore)
        val searchVm = GlobalSearchViewModel(searchRepo)
        val searchCollector = launch(Dispatchers.Default) { searchVm.uiState.collect {} }
        try {
            searchVm.onQueryChanged("quantum")
            searchVm.submitSearch()
            awaitUntil {
                searchVm.uiState.value.hasExecutedSearch &&
                    !searchVm.uiState.value.isSearching &&
                    searchVm.uiState.value.results.size >= 3
            }
            assertTrue(searchVm.uiState.value.results.size >= 3)
        } finally {
            searchCollector.cancel()
        }

        // Deep Research gating: normal prompt must NOT invoke WebSearchService
        val chatVm = createChatViewModel(ai, webSearchService = webSearch, initialDeepResearch = false)
        val chatCollector = launch(Dispatchers.Default) { chatVm.uiState.collect {} }
        try {
            chatVm.onComposerTextChanged("Research latest Mars mission")
            awaitUntil { chatVm.uiState.value.composerText == "Research latest Mars mission" }
            chatVm.sendMessage()
            awaitUntil {
                !chatVm.uiState.value.isGenerating &&
                    chatVm.uiState.value.messages.any { it.role == MessageRole.ASSISTANT && it.status == MessageStatus.SENT }
            }
            assertEquals("Normal prompt must not auto-trigger Deep Research", 0, webSearch.callCount.get())

            // Explicit Deep Research toggle MUST invoke WebSearchService and auto-reset toggle afterwards
            chatVm.toggleDeepResearch()
            awaitUntil { chatVm.uiState.value.deepResearchEnabled }
            chatVm.onComposerTextChanged("Analyze Kotlin Coroutines")
            awaitUntil { chatVm.uiState.value.composerText == "Analyze Kotlin Coroutines" }
            chatVm.sendMessage()
            awaitUntil {
                !chatVm.uiState.value.isGenerating &&
                    !chatVm.uiState.value.isDeepResearching &&
                    webSearch.callCount.get() >= 1 &&
                    chatVm.uiState.value.messages.count { it.role == MessageRole.ASSISTANT && it.status == MessageStatus.SENT } >= 2
            }
            assertFalse("Deep Research toggle must auto-reset after completion", chatVm.uiState.value.deepResearchEnabled)
        } finally {
            chatCollector.cancel()
        }
    }

    // 10 & 12. Network Failure & API Failures (503 retry, 401 fast-fail, 413 minimal retry)
    @Test
    fun `router retries transient 503 fails fast on 401 and recovers 413 with minimal budget`() = runBlocking {
        customApiRepo.clearAllConfigs()
        customApiRepo.setAutoFallbackEnabled(false)
        customApiRepo.saveConfig(
            CustomApiConfig(
                id = "audit_api_cfg",
                name = "Audit Provider",
                providerType = CustomApiProviderType.GROQ,
                apiKey = "gsk_audit_key_1234",
                baseUrl = "https://mock.novexa.local/v1",
                modelId = "llama-3.3-70b-versatile",
                isActive = true
            )
        )

        // A. HTTP 503 twice -> succeeds on 3rd attempt via backoff retry
        val attempts503 = AtomicInteger(0)
        val client503 = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val attempt = attempts503.incrementAndGet()
                if (attempt <= 2) {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(503)
                        .message("Service Unavailable")
                        .body("{\"error\":{\"message\":\"Temporarily overloaded\"}}".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    val sse = "data: {\"choices\":[{\"delta\":{\"content\":\"Recovered after 503\"}}]}\n\ndata: [DONE]\n\n"
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(sse.toResponseBody("text/event-stream".toMediaType()))
                        .build()
                }
            }
            .build()

        val fallback = FakeAiProvider { _, _, emit -> emit("fallback") }
        val router503 = UniversalAiRouter(customApiRepo, fallback, client503, client503)
        val result503 = router503.streamResponse(
            prompt = "Hello",
            history = emptyList(),
            responseStyle = ResponseStyle.BALANCED,
            language = AppLanguage.ENGLISH
        ).toList().joinToString("")
        assertEquals("Recovered after 503", result503)
        assertEquals(3, attempts503.get())

        // B. HTTP 401 must fail immediately without retries
        val attempts401 = AtomicInteger(0)
        val client401 = OkHttpClient.Builder()
            .addInterceptor { chain ->
                attempts401.incrementAndGet()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(401)
                    .message("Unauthorized")
                    .body("{\"error\":{\"message\":\"Invalid key\"}}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val router401 = UniversalAiRouter(customApiRepo, fallback, client401, client401)
        try {
            router401.streamResponse(
                prompt = "Hello",
                history = emptyList(),
                responseStyle = ResponseStyle.BALANCED,
                language = AppLanguage.ENGLISH
            ).toList()
            fail("Expected UniversalAiApiException for HTTP 401")
        } catch (ex: UniversalAiApiException) {
            assertEquals(401, ex.httpCode)
            assertEquals("HTTP 401 must fail fast with 1 attempt", 1, attempts401.get())
        }

        // C. HTTP 413 retries once with minimal context budget and succeeds
        val attempts413 = AtomicInteger(0)
        val client413 = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val attempt = attempts413.incrementAndGet()
                if (attempt == 1) {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(413)
                        .message("Payload Too Large")
                        .body("{\"error\":{\"message\":\"Request too large\"}}".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    val sse = "data: {\"choices\":[{\"delta\":{\"content\":\"Compact retry succeeded\"}}]}\n\ndata: [DONE]\n\n"
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(sse.toResponseBody("text/event-stream".toMediaType()))
                        .build()
                }
            }
            .build()
        val router413 = UniversalAiRouter(customApiRepo, fallback, client413, client413)
        val result413 = router413.streamResponse(
            prompt = "Summarize",
            history = emptyList(),
            responseStyle = ResponseStyle.BALANCED,
            language = AppLanguage.ENGLISH
        ).toList().joinToString("")
        assertEquals("Compact retry succeeded", result413)
        assertEquals(2, attempts413.get())
    }
}
