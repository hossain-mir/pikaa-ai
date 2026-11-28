package com.pikaa.ai

import android.content.Context
import com.example.BuildConfig
import com.pikaa.ai.data.ai.AiProvider
import com.pikaa.ai.data.ai.AiProviderRouter
import com.pikaa.ai.data.ai.CustomBackendProvider
import com.pikaa.ai.data.ai.FirebaseGeminiAiService
import com.pikaa.ai.data.ai.FollowUpAndResearchService
import com.pikaa.ai.data.ai.UniversalAiRouter
import com.pikaa.ai.data.auth.AuthRepository
import com.pikaa.ai.data.auth.PikaaAuthRepository
import com.pikaa.ai.data.backup.BackupRestoreManager
import com.pikaa.ai.data.local.PikaaDatabase
import com.pikaa.ai.data.network.NetworkMonitor
import com.pikaa.ai.data.preferences.CustomApiConfigRepository
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.repository.AiToolsHubRepository
import com.pikaa.ai.data.repository.ChatRepository
import com.pikaa.ai.data.repository.GlobalSearchRepository
import com.pikaa.ai.data.repository.IntelligentNotificationsRepository
import com.pikaa.ai.data.repository.MultiModelCompareRepository
import com.pikaa.ai.data.repository.ProductivityAndMemoryRepository
import com.pikaa.ai.data.repository.PromptStudioRepository
import com.pikaa.ai.data.repository.StudyHubRepository
import com.pikaa.ai.data.repository.WorkspaceRepository
import com.pikaa.ai.data.search.LiveWebSearchService
import com.pikaa.ai.data.search.WebSearchService
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.data.sync.PikaaSyncRepository
import com.pikaa.ai.data.sync.SyncRepository
import com.pikaa.ai.data.telemetry.AnalyticsAndCrashLogger
import com.pikaa.ai.data.telemetry.LocalAnalyticsAndCrashLogger
import com.pikaa.ai.data.vision.ImageGenerationClient

class PikaaContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: PikaaDatabase by lazy {
        PikaaDatabase.getInstance(appContext)
    }

    val networkMonitor: NetworkMonitor by lazy {
        NetworkMonitor(appContext)
    }

    val encryptedSecretStore: EncryptedSecretStore by lazy {
        EncryptedSecretStore(appContext)
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(
            context = appContext,
            secretStore = encryptedSecretStore
        )
    }

    val customApiConfigRepository: CustomApiConfigRepository by lazy {
        CustomApiConfigRepository(
            context = appContext,
            secretStore = encryptedSecretStore
        )
    }

    val analyticsAndCrashLogger: AnalyticsAndCrashLogger by lazy {
        LocalAnalyticsAndCrashLogger(
            context = appContext,
            dao = database.pikaaDao(),
            preferencesRepository = userPreferencesRepository
        )
    }

    val customBackendProvider: CustomBackendProvider by lazy {
        CustomBackendProvider(
            baseUrl = BuildConfig.BACKEND_BASE_URL,
            accessTokenProvider = {
                encryptedSecretStore.getSecret(EncryptedSecretStore.KEY_AUTH_ACCESS_TOKEN)
            }
        )
    }

    val builtInGeminiService: FirebaseGeminiAiService by lazy {
        FirebaseGeminiAiService()
    }

    private val defaultAiProviderRouter: AiProvider by lazy {
        AiProviderRouter(
            preferencesRepository = userPreferencesRepository,
            defaultProviderFactory = { builtInGeminiService },
            customBackendFactory = { customBackendProvider }
        )
    }

    val universalAiRouter: UniversalAiRouter by lazy {
        UniversalAiRouter(
            configRepository = customApiConfigRepository,
            fallbackProvider = defaultAiProviderRouter
        )
    }

    val aiProvider: AiProvider
        get() = universalAiRouter

    val webSearchService: WebSearchService by lazy {
        LiveWebSearchService(customBackendProvider = customBackendProvider)
    }

    val imageGenerationClient: ImageGenerationClient by lazy {
        ImageGenerationClient(
            aiProvider = aiProvider,
            customBackendProvider = customBackendProvider
        )
    }

    val followUpAndResearchService: FollowUpAndResearchService by lazy {
        FollowUpAndResearchService()
    }

    val chatRepository: ChatRepository by lazy {
        ChatRepository(
            dao = database.pikaaDao(),
            aiProvider = aiProvider
        )
    }

    val studyHubRepository: StudyHubRepository by lazy {
        StudyHubRepository(
            dao = database.pikaaDao(),
            aiProvider = aiProvider,
            chatRepository = chatRepository
        )
    }

    val productivityAndMemoryRepository: ProductivityAndMemoryRepository by lazy {
        ProductivityAndMemoryRepository(
            appContext = appContext,
            dao = database.pikaaDao(),
            aiProvider = aiProvider,
            chatRepository = chatRepository,
            preferencesRepository = userPreferencesRepository,
            secretStore = encryptedSecretStore
        )
    }

    val workspaceRepository: WorkspaceRepository by lazy {
        WorkspaceRepository(
            dao = database.pikaaDao(),
            aiProvider = aiProvider,
            preferencesRepository = userPreferencesRepository
        )
    }

    val aiToolsHubRepository: AiToolsHubRepository by lazy {
        AiToolsHubRepository(
            dao = database.pikaaDao(),
            aiProvider = aiProvider,
            chatRepository = chatRepository,
            workspaceRepository = workspaceRepository,
            preferencesRepository = userPreferencesRepository
        )
    }

    val multiModelCompareRepository: MultiModelCompareRepository by lazy {
        MultiModelCompareRepository(
            customApiConfigRepository = customApiConfigRepository,
            universalAiRouter = universalAiRouter,
            builtInGeminiService = builtInGeminiService,
            preferencesRepository = userPreferencesRepository,
            chatRepository = chatRepository,
            workspaceRepository = workspaceRepository
        )
    }

    val promptStudioRepository: PromptStudioRepository by lazy {
        PromptStudioRepository(
            dao = database.pikaaDao(),
            aiProvider = aiProvider,
            chatRepository = chatRepository,
            preferencesRepository = userPreferencesRepository
        )
    }

    val intelligentNotificationsRepository: IntelligentNotificationsRepository by lazy {
        IntelligentNotificationsRepository(
            appContext = appContext,
            dao = database.pikaaDao(),
            preferencesRepository = userPreferencesRepository
        )
    }

    val globalSearchRepository: GlobalSearchRepository by lazy {
        GlobalSearchRepository(
            dao = database.pikaaDao(),
            secretStore = encryptedSecretStore
        )
    }

    val authRepository: AuthRepository by lazy {
        PikaaAuthRepository(
            context = appContext,
            preferencesRepository = userPreferencesRepository,
            secretStore = encryptedSecretStore,
            productivityAndMemoryRepository = productivityAndMemoryRepository,
            telemetry = analyticsAndCrashLogger
        )
    }

    val syncRepository: SyncRepository by lazy {
        PikaaSyncRepository(
            authRepository = authRepository,
            dao = database.pikaaDao(),
            preferencesRepository = userPreferencesRepository,
            productivityAndMemoryRepository = productivityAndMemoryRepository,
            networkMonitor = networkMonitor,
            telemetry = analyticsAndCrashLogger,
            customBackendProvider = customBackendProvider
        )
    }

    val backupRestoreManager: BackupRestoreManager by lazy {
        BackupRestoreManager(
            database = database,
            preferencesRepository = userPreferencesRepository,
            secretStore = encryptedSecretStore
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: PikaaContainer? = null

        fun getInstance(context: Context): PikaaContainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PikaaContainer(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }
}
