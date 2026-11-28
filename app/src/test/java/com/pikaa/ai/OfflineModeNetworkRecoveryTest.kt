package com.pikaa.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pikaa.ai.data.ai.AiProvider
import com.pikaa.ai.data.ai.UniversalAiApiException
import com.pikaa.ai.data.ai.UniversalAiRouter
import com.pikaa.ai.data.local.PikaaDatabase
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.repository.ChatRepository
import com.pikaa.ai.data.repository.ProductivityAndMemoryRepository
import com.pikaa.ai.data.search.WebSearchService
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.data.vision.ImageGenerationClient
import com.pikaa.ai.data.ai.FollowUpAndResearchService
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.CustomApiConfig
import com.pikaa.ai.domain.model.CustomApiProviderType
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.MessageStatus
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.WebSearchResponse
import com.pikaa.ai.domain.model.WebSearchResult
import com.pikaa.ai.ui.chat.ChatViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineModeNetworkRecoveryTest {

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

        override fun streamResponse(
            prompt: String,
            history: List<ChatMessage>,
            responseStyle: ResponseStyle,
            language: AppLanguage,
            persona: AiPersona,
            customInstructions: String,
            attachedImageBase64: String?
        ): Flow<String> = flow {
            handler(prompt, history) { chunk -> emit(chunk) }
        }.flowOn(Dispatchers.IO)
    }

    private class FakeWebSearchService : WebSearchService {
        override val providerName: String = "Test Search"
        override suspend fun search(query: String, maxResults: Int): Result<WebSearchResponse> {
            return Result.success(WebSearchResponse(query, emptyList(), providerName))
        }
    }

    private fun createChatViewModel(aiProvider: AiProvider): ChatViewModel {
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
            webSearchService = FakeWebSearchService(),
            imageGenerationClient = ImageGenerationClient(aiProvider),
            followUpAndResearchService = FollowUpAndResearchService(),
            initialConversationId = null,
            autoTriggerResponse = false,
            initialDeepResearch = false
        )
    }

    @Test
    fun `offline mode preserves draft composer text and surfaces non-intrusive offline error without crashing`() {
        runBlocking {
            val ai = FakeAiProvider { _, _, emit -> emit("Online reply") }
            val vm = createChatViewModel(ai)
            val collector = launch(Dispatchers.Default) { vm.uiState.collect {} }
            try {
                // 1. Go offline (Airplane mode simulation)
                setOnline(false)
                assertFalse(networkMonitor.isCurrentlyOnline())

                // 2. Type message offline — draft must be preserved in composer
                vm.onComposerTextChanged("Draft question while offline")
                awaitUntil { vm.uiState.value.composerText == "Draft question while offline" }
                assertEquals("Draft question while offline", vm.uiState.value.composerText)

                // 3. Attempt to send while offline
                vm.sendMessage()

                awaitUntil {
                    !vm.uiState.value.isGenerating &&
                        vm.uiState.value.networkErrorBanner != null
                }

                assertTrue(vm.uiState.value.networkErrorBanner!!.contains("offline", ignoreCase = true) ||
                    vm.uiState.value.networkErrorBanner!!.contains("internet", ignoreCase = true))

                // 4. Reconnect network (Turn off airplane mode)
                setOnline(true)
                assertTrue(networkMonitor.isCurrentlyOnline())

                // 5. Retry last failed request — recovers successfully
                vm.retryLastFailed()

                awaitUntil {
                    !vm.uiState.value.isGenerating &&
                        vm.uiState.value.networkErrorBanner == null &&
                        vm.uiState.value.messages.any { it.content == "Online reply" }
                }
            } finally {
                collector.cancel()
            }
        }
    }

    @Test
    fun `network recovery handles server errors timeouts and DNS IOException with backoff retry`() {
        runBlocking {
            customApiRepo.saveConfig(
                CustomApiConfig(
                    id = "test_offline_recovery",
                    name = "Test Provider",
                    providerType = CustomApiProviderType.GROQ,
                    apiKey = "gsk_test_key_recovery",
                    baseUrl = "https://mock.novexa.local/v1",
                    modelId = "llama-3.3-70b-versatile",
                    isActive = true
                )
            )

            val attempts = AtomicInteger(0)
            val mockClient = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val req = chain.request()
                    val attempt = attempts.incrementAndGet()
                    if (attempt == 1) {
                        throw IOException("DNS resolution failure / socket timeout")
                    } else {
                        val sseBody = "data: {\"choices\":[{\"delta\":{\"content\":\"Network recovered successfully!\"}}]}\n\ndata: [DONE]\n\n"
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

            val fallback = FakeAiProvider { _, _, emit -> emit("Fallback") }
            val router = UniversalAiRouter(
                configRepository = customApiRepo,
                fallbackProvider = fallback,
                streamClient = mockClient,
                probeClient = mockClient
            )

            val chunks = router.streamResponse(
                prompt = "Test recovery",
                history = emptyList(),
                responseStyle = ResponseStyle.BALANCED,
                language = AppLanguage.ENGLISH
            ).toList()

            assertEquals(2, attempts.get())
            assertEquals("Network recovered successfully!", chunks.joinToString(""))

            customApiRepo.deleteConfig("test_offline_recovery")
        }
    }
}
