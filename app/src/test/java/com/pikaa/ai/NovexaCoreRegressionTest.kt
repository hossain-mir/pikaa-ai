package com.pikaa.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pikaa.ai.data.ai.AiProvider
import com.pikaa.ai.data.ai.ContextBudget
import com.pikaa.ai.data.ai.FollowUpAndResearchService
import com.pikaa.ai.data.ai.UniversalAiApiException
import com.pikaa.ai.data.ai.UniversalAiRouter
import com.pikaa.ai.data.ai.normalizeContextMessages
import com.pikaa.ai.data.ai.trimPromptText
import com.pikaa.ai.data.local.PikaaDatabase
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.repository.ChatRepository
import com.pikaa.ai.data.repository.GlobalSearchRepository
import com.pikaa.ai.data.repository.ProductivityAndMemoryRepository
import com.pikaa.ai.data.search.WebSearchService
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.data.vision.ImageGenerationClient
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.CustomApiConfig
import com.pikaa.ai.domain.model.CustomApiProviderType
import com.pikaa.ai.domain.model.GlobalSearchScope
import com.pikaa.ai.domain.model.GlobalSearchSortOrder
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.MessageStatus
import com.pikaa.ai.domain.model.ResearchStepStatus
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.ThemeMode
import com.pikaa.ai.domain.model.WebSearchResponse
import com.pikaa.ai.domain.model.WebSearchResult
import com.pikaa.ai.navigation.PikaaRoute
import com.pikaa.ai.ui.chat.ChatViewModel
import com.pikaa.ai.ui.components.TopLevelTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NovexaCoreRegressionTest {

    private lateinit var context: Context
    private lateinit var db: PikaaDatabase
    private lateinit var secretStore: EncryptedSecretStore
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var customApiRepo: CustomApiConfigRepository
    private lateinit var networkMonitor: NetworkMonitor

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        setOnline(true)
        db = Room.inMemoryDatabaseBuilder(context, PikaaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        secretStore = EncryptedSecretStore(context)
        prefsRepo = UserPreferencesRepository(context, secretStore)
        customApiRepo = CustomApiConfigRepository(context, secretStore)
        networkMonitor = NetworkMonitor(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun setOnline(online: Boolean) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val shadowCm = Shadows.shadowOf(cm)
        val activeNetwork = cm.activeNetwork
        if (activeNetwork != null) {
            if (online) {
                val caps = ShadowNetworkCapabilities.newInstance()
                val shadowCaps = Shadows.shadowOf(caps)
                shadowCaps.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                shadowCaps.addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                shadowCm.setNetworkCapabilities(activeNetwork, caps)
            } else {
                shadowCm.setNetworkCapabilities(activeNetwork, null)
            }
        }
    }

    private suspend fun awaitUntil(timeoutMs: Long = 5_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(25))
            if (predicate()) return
            Thread.sleep(20L)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition was not satisfied within ${timeoutMs}ms", predicate())
    }

    private class FakeAiProvider(
        var handler: suspend (prompt: String, history: List<ChatMessage>, emit: suspend (String) -> Unit) -> Unit
    ) : AiProvider {
        override val providerId: String = "fake_test_ai"
        override val displayName: String = "Novexa Test AI"
        val capturedPrompts = mutableListOf<String>()

        override fun streamResponse(
            prompt: String,
            history: List<ChatMessage>,
            responseStyle: ResponseStyle,
            language: AppLanguage,
            persona: AiPersona,
            customInstructions: String,
            attachedImageBase64: String?
        ): Flow<String> = flow {
            capturedPrompts.add(prompt)
            handler(prompt, history) { chunk -> emit(chunk) }
        }.flowOn(Dispatchers.IO)
    }

    private class FakeWebSearchService(
        var resultsProvider: (String) -> List<WebSearchResult> = { emptyList() }
    ) : WebSearchService {
        override val providerName: String = "Test Search"
        val queries = mutableListOf<String>()

        override suspend fun search(query: String, maxResults: Int): Result<WebSearchResponse> {
            queries.add(query)
            return Result.success(
                WebSearchResponse(
                    query = query,
                    results = resultsProvider(query).take(maxResults),
                    providerName = providerName
                )
            )
        }
    }

    private fun createChatViewModel(
        aiProvider: AiProvider,
        webSearchService: WebSearchService = FakeWebSearchService(),
        initialConversationId: String? = null,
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
            initialConversationId = initialConversationId,
            autoTriggerResponse = false,
            initialDeepResearch = initialDeepResearch
        )
    }

    @Test
    fun `chat response streams reliably persists in Room and stays visible after reopening conversation`() = runBlocking {
        val ai = FakeAiProvider { _, _, emit ->
            emit("Quantum computing uses ")
            delay(40L)
            emit("qubits that can exist in superposition.")
        }
        val vm1 = createChatViewModel(ai)
        val collector1 = launch(Dispatchers.Default) { vm1.uiState.collect {} }
        try {
            vm1.onComposerTextChanged("Explain quantum computing briefly")
            vm1.sendMessage()

            awaitUntil {
                val state = vm1.uiState.value
                !state.isGenerating &&
                    state.messages.any {
                        it.role == MessageRole.ASSISTANT &&
                            it.status == MessageStatus.SENT &&
                            it.content.contains("superposition")
                    }
            }

            val savedConvId = vm1.uiState.value.conversation?.id
            assertNotNull(savedConvId)
            val persisted = db.pikaaDao().observeMessagesForConversation(savedConvId!!).first()
            assertEquals(2, persisted.size)
            assertEquals("SENT", persisted[1].status)
            assertTrue(persisted[1].content.contains("qubits"))

            // Reopen conversation in a brand-new ViewModel (simulating tab switch or app restart)
            val vm2 = createChatViewModel(ai, initialConversationId = savedConvId)
            val collector2 = launch(Dispatchers.Default) { vm2.uiState.collect {} }
            try {
                awaitUntil { vm2.uiState.value.messages.size == 2 }
                val reopenedMessages = vm2.uiState.value.messages
                assertEquals("Explain quantum computing briefly", reopenedMessages[0].content)
                assertEquals(
                    "Quantum computing uses qubits that can exist in superposition.",
                    reopenedMessages[1].content
                )
                assertEquals(MessageStatus.SENT, reopenedMessages[1].status)
                assertFalse(vm2.uiState.value.isGenerating)
                assertFalse(vm2.uiState.value.deepResearchEnabled)
            } finally {
                collector2.cancel()
            }
        } finally {
            collector1.cancel()
        }
    }

    @Test
    fun `coding prompt streams fenced code cleanly and exports Novexa transcript`() = runBlocking {
        val kotlinCode = "Here is a binary search in Kotlin:\n```kotlin\nfun binarySearch(a: IntArray, target: Int): Int = a.binarySearch(target)\n```"
        val ai = FakeAiProvider { _, _, emit ->
            emit(kotlinCode.substring(0, 35))
            delay(30L)
            emit(kotlinCode.substring(35))
        }
        val vm = createChatViewModel(ai)
        val collector = launch(Dispatchers.Default) { vm.uiState.collect {} }
        try {
            vm.onComposerTextChanged("Write binary search in Kotlin")
            vm.sendMessage()

            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.messages.any { it.role == MessageRole.ASSISTANT && it.status == MessageStatus.SENT }
            }

            val assistantMsg = vm.uiState.value.messages.last { it.role == MessageRole.ASSISTANT }
            assertEquals(kotlinCode, assistantMsg.content)

            val markdownExport = vm.buildConversationTranscript(asMarkdown = true)
            assertTrue(markdownExport.contains("Exported from Novexa"))
            assertTrue(markdownExport.contains("### Novexa"))
            assertFalse(markdownExport.contains("Pikaa", ignoreCase = true))
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `stop generation cancels active stream resets loading and immediately allows next message`() = runBlocking {
        val attempt = AtomicInteger(0)
        val ai = FakeAiProvider { _, _, emit ->
            if (attempt.incrementAndGet() == 1) {
                emit("Partial answer before stop...")
                delay(10_000L) // Long stream that must be cancelled immediately by Stop
                emit(" SHOULD_NOT_APPEAR")
            } else {
                emit("Second prompt answered cleanly!")
            }
        }
        val vm = createChatViewModel(ai)
        val collector = launch(Dispatchers.Default) { vm.uiState.collect {} }
        try {
            vm.onComposerTextChanged("Start a very long essay")
            vm.sendMessage()

            awaitUntil {
                vm.uiState.value.isGenerating &&
                    vm.uiState.value.messages.any {
                        it.role == MessageRole.ASSISTANT && it.content.contains("Partial answer")
                    }
            }

            vm.stopGeneration()

            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.messages.any {
                        it.role == MessageRole.ASSISTANT && it.status == MessageStatus.STOPPED
                    }
            }

            val stoppedMsg = vm.uiState.value.messages.last { it.role == MessageRole.ASSISTANT }
            assertTrue(stoppedMsg.content.contains("Partial answer"))
            assertFalse(stoppedMsg.content.contains("SHOULD_NOT_APPEAR"))

            // Immediately send a second message — must not be blocked by stuck loading flags
            vm.onComposerTextChanged("Quick follow-up question")
            vm.sendMessage()

            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.messages.any {
                        it.role == MessageRole.ASSISTANT &&
                            it.status == MessageStatus.SENT &&
                            it.content == "Second prompt answered cleanly!"
                    }
            }
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `context budget trims oversized history strips old images and keeps strict alternation`() {
        val oversizedHistory = (1..20).flatMap { turn ->
            listOf(
                ChatMessage(
                    id = "u_$turn",
                    conversationId = "c1",
                    role = MessageRole.USER,
                    content = "User turn $turn " + "x".repeat(5_000),
                    status = MessageStatus.SENT,
                    timestamp = turn * 1000L,
                    attachedImageBase64 = "FAKE_OLD_BASE64_IMAGE_$turn"
                ),
                ChatMessage(
                    id = "a_$turn",
                    conversationId = "c1",
                    role = MessageRole.ASSISTANT,
                    content = "Assistant turn $turn " + "y".repeat(5_000),
                    status = MessageStatus.SENT,
                    timestamp = turn * 1000L + 500L
                )
            )
        }

        val compact = normalizeContextMessages(oversizedHistory, ContextBudget.COMPACT)
        assertTrue(compact.isNotEmpty())
        assertTrue(compact.size <= ContextBudget.COMPACT.maxMessages)
        assertEquals(MessageRole.USER, compact.first().role)
        assertEquals(MessageRole.ASSISTANT, compact.last().role)

        val totalChars = compact.sumOf { it.content.length }
        assertTrue(
            "Total chars ($totalChars) exceeded compact budget (${ContextBudget.COMPACT.maxTotalHistoryChars})",
            totalChars <= ContextBudget.COMPACT.maxTotalHistoryChars
        )
        compact.forEach { msg ->
            assertTrue(msg.content.length <= ContextBudget.COMPACT.maxSingleMessageChars)
            assertNull("Old base64 image must be stripped from history turns", msg.attachedImageBase64)
        }
        for (i in 1 until compact.size) {
            assertTrue(compact[i].role != compact[i - 1].role)
        }

        val hugePrompt = "HEAD_" + "a".repeat(25_000) + "_TAIL"
        val trimmed = trimPromptText(hugePrompt, maxChars = 4_000)
        assertTrue(trimmed.length <= 4_000)
        assertTrue(trimmed.startsWith("HEAD_"))
        assertTrue(trimmed.endsWith("_TAIL"))
    }

    @Test
    fun `UniversalAiRouter automatically retries HTTP 413 with minimal context and succeeds`() = runBlocking {
        customApiRepo.saveConfig(
            CustomApiConfig(
                id = "test_groq_413",
                name = "Test Groq",
                providerType = CustomApiProviderType.GROQ,
                apiKey = "gsk_test_key_1234567890",
                baseUrl = "https://mock.novexa.local/v1",
                modelId = "llama-3.3-70b-versatile",
                isActive = true
            )
        )

        val requestCount = AtomicInteger(0)
        val requestBodyLengths = mutableListOf<Long>()
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val bodyLen = req.body?.contentLength() ?: 0L
                requestBodyLengths.add(bodyLen)
                val attempt = requestCount.incrementAndGet()
                if (attempt == 1) {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(413)
                        .message("Payload Too Large")
                        .body("""{"error":{"message":"Request too large"}}""".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    val sseBody = "data: {\"choices\":[{\"delta\":{\"content\":\"Recovered after 413 trim!\"}}]}\n\ndata: [DONE]\n\n"
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(sseBody.toResponseBody("text/event-stream".toMediaType()))
                        .build()
                }
            }
            .build()

        val fallback = FakeAiProvider { _, _, emit -> emit("Fallback should not be needed") }
        val router = UniversalAiRouter(
            configRepository = customApiRepo,
            fallbackProvider = fallback,
            streamClient = mockClient,
            probeClient = mockClient
        )

        val largeHistory = (1..10).flatMap { idx ->
            listOf(
                ChatMessage("u$idx", "c", MessageRole.USER, "Turn $idx " + "z".repeat(1200), MessageStatus.SENT, idx * 10L),
                ChatMessage("a$idx", "c", MessageRole.ASSISTANT, "Reply $idx " + "w".repeat(1200), MessageStatus.SENT, idx * 10L + 5L)
            )
        }

        val chunks = router.streamResponse(
            prompt = "Summarize everything briefly",
            history = largeHistory,
            responseStyle = ResponseStyle.BALANCED,
            language = AppLanguage.ENGLISH
        ).toList()

        assertEquals(2, requestCount.get())
        assertTrue(
            "Retry payload (${requestBodyLengths[1]}) should be smaller than initial payload (${requestBodyLengths[0]})",
            requestBodyLengths[1] < requestBodyLengths[0]
        )
        assertEquals("Recovered after 413 trim!", chunks.joinToString(""))

        // Clean up active custom config so other tests stay isolated
        customApiRepo.deleteConfig("test_groq_413")
    }

    @Test
    fun `persistent HTTP 413 error surfaces clear banner with working Retry`() = runBlocking {
        val calls = AtomicInteger(0)
        val ai = FakeAiProvider { _, _, emit ->
            if (calls.incrementAndGet() == 1) {
                throw UniversalAiApiException(
                    httpCode = 413,
                    isFallbackEligible = true,
                    userFriendlyMessage = "Your request exceeded the model's context size limit (HTTP 413). Tap Retry to send with trimmed context."
                )
            } else {
                emit("Retry succeeded with trimmed context.")
            }
        }
        val vm = createChatViewModel(ai)
        val collector = launch(Dispatchers.Default) { vm.uiState.collect {} }
        try {
            vm.onComposerTextChanged("Analyze this huge document")
            vm.sendMessage()

            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.networkErrorBanner != null &&
                    vm.uiState.value.retryableMessageId != null
            }

            assertTrue(vm.uiState.value.networkErrorBanner!!.contains("413"))
            val failedMsg = vm.uiState.value.messages.last { it.role == MessageRole.ASSISTANT }
            assertEquals(MessageStatus.ERROR, failedMsg.status)

            vm.retryLastFailed()

            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.networkErrorBanner == null &&
                    vm.uiState.value.messages.any {
                        it.role == MessageRole.ASSISTANT &&
                            it.status == MessageStatus.SENT &&
                            it.content == "Retry succeeded with trimmed context."
                    }
            }
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `normal prompts never trigger Deep Research and explicit Deep Research resets after completion`() = runBlocking {
        val search = FakeWebSearchService { query ->
            listOf(
                WebSearchResult(
                    title = "Verified Result for $query",
                    url = "https://example.org/verified",
                    snippet = "Verified snippet text.",
                    domain = "example.org"
                )
            )
        }
        val ai = FakeAiProvider { _, _, emit ->
            emit("## Executive Summary\nClean response.")
        }
        val vm = createChatViewModel(ai, webSearchService = search)
        val collector = launch(Dispatchers.Default) { vm.uiState.collect {} }
        try {
            // 1. Normal prompt must NOT activate Deep Research
            assertFalse(vm.uiState.value.deepResearchEnabled)
            vm.onComposerTextChanged("What is the capital of France?")
            vm.sendMessage()

            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.messages.any { it.role == MessageRole.ASSISTANT && it.status == MessageStatus.SENT }
            }
            assertTrue(vm.uiState.value.researchProgressByMessage.isEmpty())
            assertTrue(search.queries.isEmpty())
            assertFalse(vm.uiState.value.isDeepResearching)

            // 2. Explicitly enable Deep Research
            vm.toggleDeepResearch()
            assertTrue(vm.uiState.value.deepResearchEnabled)
            vm.onComposerTextChanged("Compare solid-state and lithium-ion batteries")
            vm.sendMessage()

            awaitUntil(timeoutMs = 15_000L) {
                !vm.uiState.value.isGenerating &&
                    !vm.uiState.value.isDeepResearching &&
                    vm.uiState.value.researchProgressByMessage.values.any { it.isComplete }
            }

            // Deep Research must auto-reset to false after completion so the next prompt is normal
            assertFalse(vm.uiState.value.deepResearchEnabled)
            val progress = vm.uiState.value.researchProgressByMessage.values.first()
            assertTrue(progress.isComplete)
            assertTrue(progress.sourcesFoundCount > 0)
            assertTrue(progress.steps.all { it.status == ResearchStepStatus.COMPLETED })
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `deep research enforces anti-fabrication when no sources exist and cancels cleanly on Stop`() = runBlocking {
        val emptySearch = FakeWebSearchService { emptyList() }
        val ai = FakeAiProvider { _, _, emit ->
            emit("Answering conservatively without fabricated citations.")
        }
        val vm = createChatViewModel(ai, webSearchService = emptySearch)
        val collector = launch(Dispatchers.Default) { vm.uiState.collect {} }
        try {
            vm.toggleDeepResearch()
            vm.onComposerTextChanged("Obscure zero-result query xyz123")
            vm.sendMessage()

            awaitUntil(timeoutMs = 15_000L) {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.researchProgressByMessage.values.any { it.isComplete }
            }

            val lastPromptSentToAi = ai.capturedPrompts.last()
            assertTrue(lastPromptSentToAi.contains("NO LIVE WEB SOURCES WERE RETRIEVED"))
            assertTrue(lastPromptSentToAi.contains("NEVER fabricate URLs"))
            assertTrue(vm.uiState.value.messageSources.isEmpty())

            // Now test stopping during Deep Research streaming
            val slowAi = FakeAiProvider { _, _, emit ->
                emit("Starting deep report...")
                delay(10_000L)
                emit("Should not finish")
            }
            val vmStop = createChatViewModel(slowAi, webSearchService = emptySearch, initialDeepResearch = true)
            val collector2 = launch(Dispatchers.Default) { vmStop.uiState.collect {} }
            try {
                vmStop.onComposerTextChanged("Research topic to cancel")
                vmStop.sendMessage()

                awaitUntil(timeoutMs = 15_000L) {
                    vmStop.uiState.value.isGenerating &&
                        vmStop.uiState.value.researchProgressByMessage.isNotEmpty() &&
                        vmStop.uiState.value.messages.any {
                            it.role == MessageRole.ASSISTANT && it.content.contains("Starting deep report")
                        }
                }

                vmStop.stopGeneration()

                awaitUntil {
                    !vmStop.uiState.value.isGenerating &&
                        !vmStop.uiState.value.isDeepResearching &&
                        vmStop.uiState.value.researchProgressByMessage.values.all { it.isComplete }
                }

                val stoppedProgress = vmStop.uiState.value.researchProgressByMessage.values.first()
                assertTrue(stoppedProgress.isComplete)
                assertTrue(stoppedProgress.steps.any { it.status == ResearchStepStatus.FAILED })
            } finally {
                collector2.cancel()
            }
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `offline send shows clear offline error resets loading and recovers after reconnecting`() = runBlocking {
        val ai = FakeAiProvider { _, _, emit -> emit("Online reply received.") }
        val vm = createChatViewModel(ai)
        val collector = launch(Dispatchers.Default) { vm.uiState.collect {} }
        try {
            setOnline(false)
            vm.onComposerTextChanged("Hello while offline")
            vm.sendMessage()

            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.networkErrorBanner != null &&
                    vm.uiState.value.retryableMessageId != null
            }

            assertTrue(vm.uiState.value.networkErrorBanner!!.contains("internet", ignoreCase = true))

            setOnline(true)
            vm.retryLastFailed()

            awaitUntil {
                !vm.uiState.value.isGenerating &&
                    vm.uiState.value.messages.any {
                        it.role == MessageRole.ASSISTANT &&
                            it.status == MessageStatus.SENT &&
                            it.content == "Online reply received."
                    }
            }
        } finally {
            setOnline(true)
            collector.cancel()
        }
    }

    @Test
    fun `navigation tabs global search routes and settings preferences work reliably`() = runBlocking {
        // 1. Verify all 4 top-level tabs exist with unique valid routes & test tags
        val tabs = TopLevelTab.entries
        assertEquals(4, tabs.size)
        assertEquals(
            listOf(PikaaRoute.HOME, PikaaRoute.TOOLS_HUB, PikaaRoute.HISTORY, PikaaRoute.SETTINGS),
            tabs.map { it.route }
        )
        assertEquals(4, tabs.map { it.testTag }.toSet().size)

        // 2. Verify GlobalSearch saved research items never auto-trigger deepResearch=true
        val now = System.currentTimeMillis()
        db.pikaaDao().upsertConversation(
            com.pikaa.ai.data.local.ConversationEntity(
                id = "conv_research_1",
                title = "Solar Energy Research",
                previewText = "Deep analysis of solar cells",
                createdAt = now,
                updatedAt = now,
                messageCount = 2,
                isPinned = false,
                isFavorite = false,
                category = "RESEARCH"
            )
        )
        val globalSearchRepo = GlobalSearchRepository(db.pikaaDao(), secretStore)
        val searchResponse = globalSearchRepo.search(
            query = "Solar",
            selectedScope = GlobalSearchScope.SAVED_RESEARCH,
            startMillis = 0L,
            endMillis = Long.MAX_VALUE,
            sortOrder = GlobalSearchSortOrder.RELEVANCE
        )
        assertTrue(searchResponse.results.isNotEmpty())
        searchResponse.results.forEach { item ->
            assertFalse(
                "Opening saved research from search must NOT auto-activate Deep Research",
                item.targetRoute.contains("deepResearch=true")
            )
        }

        // 3. Verify Settings preferences persist reliably
        prefsRepo.setThemeMode(ThemeMode.DARK)
        prefsRepo.setResponseStyle(ResponseStyle.TECHNICAL)
        val updated = prefsRepo.preferencesFlow.first()
        assertEquals(ThemeMode.DARK, updated.themeMode)
        assertEquals(ResponseStyle.TECHNICAL, updated.responseStyle)
    }
}
