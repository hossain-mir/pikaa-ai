package com.pikaa.ai

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pikaa.ai.domain.model.AiToolId
import com.pikaa.ai.domain.model.LegalDocumentType
import com.pikaa.ai.domain.model.ProductivityTab
import com.pikaa.ai.domain.model.StudyHubTab
import com.pikaa.ai.domain.model.ThemeMode
import com.pikaa.ai.navigation.PikaaLaunchRequest
import com.pikaa.ai.navigation.PikaaRoute
import com.pikaa.ai.ui.auth.AuthScreen
import com.pikaa.ai.ui.backup.BackupRestoreScreen
import com.pikaa.ai.ui.backup.BackupRestoreViewModel
import com.pikaa.ai.ui.chat.ChatScreen
import com.pikaa.ai.ui.chat.ChatViewModel
import com.pikaa.ai.ui.compare.MultiModelCompareScreen
import com.pikaa.ai.ui.compare.MultiModelCompareViewModel
import com.pikaa.ai.ui.components.FloatingGlassNavBar
import com.pikaa.ai.ui.components.GlassNavRail
import com.pikaa.ai.ui.components.LiquidGlassBackdrop
import com.pikaa.ai.ui.components.LocalAccessibilityConfig
import com.pikaa.ai.ui.components.TopLevelTab
import com.pikaa.ai.ui.components.accessibleTraversalGroup
import com.pikaa.ai.ui.components.appKeyboardShortcuts
import com.pikaa.ai.ui.history.HistoryScreen
import com.pikaa.ai.ui.history.HistoryViewModel
import com.pikaa.ai.ui.home.HomeScreen
import com.pikaa.ai.ui.home.HomeViewModel
import com.pikaa.ai.ui.hub.StudyCodeHubScreen
import com.pikaa.ai.ui.hub.StudyCodeHubViewModel
import com.pikaa.ai.ui.image.ImageStudioScreen
import com.pikaa.ai.ui.image.ImageStudioViewModel
import com.pikaa.ai.ui.notifications.NotificationsCenterScreen
import com.pikaa.ai.ui.notifications.NotificationsCenterViewModel
import com.pikaa.ai.ui.productivity.ProductivityScreen
import com.pikaa.ai.ui.productivity.ProductivityViewModel
import com.pikaa.ai.ui.profile.PrivacyPolicyAndAboutScreen
import com.pikaa.ai.ui.profile.UserProfileScreen
import com.pikaa.ai.ui.prompts.PromptStudioScreen
import com.pikaa.ai.ui.prompts.PromptStudioViewModel
import com.pikaa.ai.ui.search.GlobalSearchScreen
import com.pikaa.ai.ui.search.GlobalSearchViewModel
import com.pikaa.ai.ui.settings.DiagnosticsScreen
import com.pikaa.ai.ui.settings.LegalAndFairUsageScreen
import com.pikaa.ai.ui.settings.MemoryHubScreen
import com.pikaa.ai.ui.settings.PermissionControlsScreen
import com.pikaa.ai.ui.settings.SendFeedbackScreen
import com.pikaa.ai.ui.settings.SettingsScreen
import com.pikaa.ai.ui.settings.SettingsViewModel
import com.pikaa.ai.ui.splash.SplashScreen
import com.pikaa.ai.ui.theme.PikaaTheme
import com.pikaa.ai.ui.tools.AiToolsHubScreen
import com.pikaa.ai.ui.tools.AiToolsHubViewModel
import com.pikaa.ai.ui.workspace.WorkspaceScreen
import com.pikaa.ai.ui.workspace.WorkspaceViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private val TOP_LEVEL_ROUTES = setOf(
    PikaaRoute.HOME,
    PikaaRoute.TOOLS_HUB,
    PikaaRoute.HISTORY,
    PikaaRoute.SETTINGS
)

@Composable
fun PikaaApp(
    container: PikaaContainer,
    launchRequestFlow: StateFlow<PikaaLaunchRequest?> = MutableStateFlow(null),
    onLaunchRequestHandled: () -> Unit = {},
    onDarkThemeChanged: (Boolean) -> Unit = {}
) {
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(
            preferencesRepository = container.userPreferencesRepository,
            customApiConfigRepository = container.customApiConfigRepository,
            universalAiRouter = container.universalAiRouter,
            chatRepository = container.chatRepository,
            productivityAndMemoryRepository = container.productivityAndMemoryRepository,
            intelligentNotificationsRepository = container.intelligentNotificationsRepository,
            authRepository = container.authRepository,
            syncRepository = container.syncRepository,
            analyticsAndCrashLogger = container.analyticsAndCrashLogger
        )
    )
    val aiToolsHubViewModel: AiToolsHubViewModel = viewModel(
        factory = AiToolsHubViewModel.factory(
            repository = container.aiToolsHubRepository,
            customApiConfigRepository = container.customApiConfigRepository,
            networkMonitor = container.networkMonitor
        )
    )
    val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val isDark = preferences.themeMode == ThemeMode.DARK

    LaunchedEffect(isDark) {
        onDarkThemeChanged(isDark)
    }

    PikaaTheme(
        darkTheme = isDark,
        textScaleFactor = preferences.textScaleFactor,
        highContrast = preferences.highContrastEnabled,
        reducedMotion = preferences.reducedMotionEnabled
    ) {
        val accessibility = LocalAccessibilityConfig.current
        val reducedMotion = accessibility.effectiveReducedMotion
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        val showTopLevelNav = currentRoute in TOP_LEVEL_ROUTES

        fun navigateToTab(tab: TopLevelTab) {
            if (currentRoute == tab.route) return
            if (tab == TopLevelTab.HOME) {
                val poppedToHome = navController.popBackStack(PikaaRoute.HOME, inclusive = false)
                if (!poppedToHome) {
                    navController.navigate(PikaaRoute.HOME) {
                        popUpTo(navController.graph.id) {
                            inclusive = false
                        }
                        launchSingleTop = true
                    }
                }
            } else {
                navController.navigate(tab.route) {
                    popUpTo(PikaaRoute.HOME) {
                        inclusive = false
                        saveState = false
                    }
                    launchSingleTop = true
                    restoreState = false
                }
            }
        }

        fun navigateBackSafely() {
            if (!navController.popBackStack()) {
                navigateToTab(TopLevelTab.HOME)
            }
        }

        fun openChatScreen(
            conversationId: String? = null,
            autoCheck: Boolean = false,
            openVoice: Boolean = false,
            deepResearch: Boolean = false,
            initialDraft: String? = null
        ) {
            navController.navigate(
                PikaaRoute.chatRoute(
                    conversationId = conversationId,
                    autoCheck = autoCheck,
                    openVoice = openVoice,
                    deepResearch = deepResearch,
                    initialDraft = initialDraft
                )
            )
        }

        val pendingLaunchRequest by launchRequestFlow.collectAsStateWithLifecycle()
        LaunchedEffect(pendingLaunchRequest) {
            val request = pendingLaunchRequest ?: return@LaunchedEffect
            if (navController.currentDestination?.route == PikaaRoute.SPLASH) {
                navController.navigate(PikaaRoute.HOME) {
                    popUpTo(PikaaRoute.SPLASH) { inclusive = true }
                    launchSingleTop = true
                }
            }
            when (request.action) {
                PikaaRoute.SHORTCUT_NEW_CHAT -> {
                    openChatScreen(conversationId = null, autoCheck = false, openVoice = false)
                }
                PikaaRoute.SHORTCUT_VOICE_ASSISTANT -> {
                    openChatScreen(conversationId = null, autoCheck = false, openVoice = true)
                }
                PikaaRoute.SHORTCUT_STUDY_HELPER -> {
                    navController.navigate(PikaaRoute.studyHubRoute(StudyHubTab.STUDY)) {
                        launchSingleTop = true
                    }
                }
                PikaaRoute.ACTION_OPEN_NOTIFICATIONS -> {
                    val safeTarget = request.targetRoute
                        ?.takeIf { PikaaRoute.isSafeNotificationTargetRoute(it) }
                        ?: PikaaRoute.NOTIFICATIONS_CENTER
                    val navigated = runCatching {
                        navController.navigate(safeTarget) {
                            launchSingleTop = true
                        }
                    }
                    if (navigated.isFailure) {
                        navController.navigate(PikaaRoute.NOTIFICATIONS_CENTER) {
                            launchSingleTop = true
                        }
                    }
                }
            }
            onLaunchRequestHandled()
        }

        LiquidGlassBackdrop(animateAura = !reducedMotion) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .appKeyboardShortcuts(
                        canNavigateBack = currentRoute != null && currentRoute !in TOP_LEVEL_ROUTES && currentRoute != PikaaRoute.SPLASH,
                        onSelectTab = ::navigateToTab,
                        onNewChat = { openChatScreen() },
                        onOpenSearch = {
                            navController.navigate(PikaaRoute.GLOBAL_SEARCH) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateBack = ::navigateBackSafely
                    )
            ) {
                val useRail = maxWidth >= 600.dp
                val systemNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val bottomOverlayClearance = if (useRail) systemNavBottom + 16.dp else systemNavBottom + 96.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail && showTopLevelNav) {
                        GlassNavRail(
                            currentRoute = currentRoute,
                            onSelectTab = ::navigateToTab,
                            modifier = Modifier.accessibleTraversalGroup(index = 0f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = PikaaRoute.SPLASH,
                            modifier = Modifier.accessibleTraversalGroup(index = if (useRail) 1f else 0f),
                            enterTransition = {
                                if (reducedMotion) EnterTransition.None else fadeIn(animationSpec = tween(220))
                            },
                            exitTransition = {
                                if (reducedMotion) ExitTransition.None else fadeOut(animationSpec = tween(180))
                            }
                        ) {
                            composable(PikaaRoute.SPLASH) {
                                var navigatedToHome by remember { mutableStateOf(false) }
                                SplashScreen(
                                    onFinished = {
                                        if (!navigatedToHome &&
                                            navController.currentDestination?.route == PikaaRoute.SPLASH
                                        ) {
                                            navigatedToHome = true
                                            navController.navigate(PikaaRoute.HOME) {
                                                popUpTo(PikaaRoute.SPLASH) { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }
                                    }
                                )
                            }

                            composable(PikaaRoute.HOME) {
                                val homeViewModel: HomeViewModel = viewModel(
                                    factory = HomeViewModel.factory(
                                        chatRepository = container.chatRepository,
                                        notificationsRepository = container.intelligentNotificationsRepository
                                    )
                                )
                                HomeScreen(
                                    viewModel = homeViewModel,
                                    onOpenChat = { conversationId, autoCheck ->
                                        openChatScreen(
                                            conversationId = conversationId.takeIf { it.isNotBlank() },
                                            autoCheck = autoCheck
                                        )
                                    },
                                    onOpenToolsHub = { initialTool: AiToolId? ->
                                        if (initialTool != null) {
                                            aiToolsHubViewModel.openToolById(initialTool)
                                        }
                                        navigateToTab(TopLevelTab.TOOLS)
                                    },
                                    onOpenMultiModelCompare = {
                                        navController.navigate(PikaaRoute.MULTI_MODEL_COMPARE)
                                    },
                                    onOpenPromptStudio = {
                                        navController.navigate(PikaaRoute.PROMPT_STUDIO)
                                    },
                                    onOpenWorkspace = {
                                        navController.navigate(PikaaRoute.WORKSPACE)
                                    },
                                    onOpenStudyHub = { tab ->
                                        navController.navigate(PikaaRoute.studyHubRoute(tab))
                                    },
                                    onOpenProductivity = { tab ->
                                        navController.navigate(PikaaRoute.productivityRoute(tab))
                                    },
                                    onOpenImageStudio = {
                                        navController.navigate(PikaaRoute.IMAGE_STUDIO)
                                    },
                                    onOpenProfile = {
                                        navController.navigate(PikaaRoute.PROFILE)
                                    },
                                    onOpenNotifications = {
                                        navController.navigate(PikaaRoute.NOTIFICATIONS_CENTER)
                                    },
                                    onOpenGlobalSearch = {
                                        navController.navigate(PikaaRoute.GLOBAL_SEARCH)
                                    },
                                    onOpenHistory = { navigateToTab(TopLevelTab.HISTORY) },
                                    onOpenSettings = { navigateToTab(TopLevelTab.SETTINGS) },
                                    bottomNavOverlayPadding = bottomOverlayClearance
                                )
                            }

                            composable(PikaaRoute.TOOLS_HUB) {
                                AiToolsHubScreen(
                                    viewModel = aiToolsHubViewModel,
                                    onOpenChat = { conversationId, autoCheck, deepResearch ->
                                        openChatScreen(
                                            conversationId = conversationId,
                                            autoCheck = autoCheck,
                                            deepResearch = deepResearch
                                        )
                                    },
                                    onOpenPromptStudio = {
                                        navController.navigate(PikaaRoute.PROMPT_STUDIO)
                                    },
                                    onOpenStudyHub = { tab ->
                                        navController.navigate(PikaaRoute.studyHubRoute(tab))
                                    },
                                    onOpenProductivity = { tab ->
                                        navController.navigate(PikaaRoute.productivityRoute(tab))
                                    },
                                    onOpenWorkspace = {
                                        navController.navigate(PikaaRoute.WORKSPACE)
                                    },
                                    onOpenImageStudio = {
                                        navController.navigate(PikaaRoute.IMAGE_STUDIO)
                                    },
                                    bottomNavOverlayPadding = bottomOverlayClearance
                                )
                            }

                            composable(
                                route = PikaaRoute.STUDY_HUB_PATTERN,
                                arguments = listOf(
                                    navArgument(PikaaRoute.ARG_HUB_TAB) {
                                        type = NavType.StringType
                                        defaultValue = StudyHubTab.STUDY.name
                                    }
                                )
                            ) { entry ->
                                val tabName = entry.arguments?.getString(PikaaRoute.ARG_HUB_TAB)
                                val initialTab = StudyHubTab.entries.firstOrNull { it.name == tabName }
                                    ?: StudyHubTab.STUDY
                                val hubViewModel: StudyCodeHubViewModel = viewModel(
                                    key = "study_hub_${entry.id}_${initialTab.name}",
                                    factory = StudyCodeHubViewModel.factory(
                                        studyHubRepository = container.studyHubRepository,
                                        preferencesRepository = container.userPreferencesRepository,
                                        networkMonitor = container.networkMonitor,
                                        initialTab = initialTab
                                    )
                                )
                                StudyCodeHubScreen(
                                    viewModel = hubViewModel,
                                    onNavigateBack = ::navigateBackSafely,
                                    onOpenChat = { conversationId ->
                                        openChatScreen(conversationId = conversationId, autoCheck = true)
                                    }
                                )
                            }

                            composable(
                                route = PikaaRoute.CHAT_PATTERN,
                                arguments = listOf(
                                    navArgument(PikaaRoute.ARG_CONVERSATION_ID) {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                    navArgument(PikaaRoute.ARG_AUTO_CHECK) {
                                        type = NavType.BoolType
                                        defaultValue = false
                                    },
                                    navArgument(PikaaRoute.ARG_OPEN_VOICE) {
                                        type = NavType.BoolType
                                        defaultValue = false
                                    },
                                    navArgument(PikaaRoute.ARG_DEEP_RESEARCH) {
                                        type = NavType.BoolType
                                        defaultValue = false
                                    },
                                    navArgument(PikaaRoute.ARG_INITIAL_DRAFT) {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    }
                                )
                            ) { entry ->
                                val conversationId = entry.arguments
                                    ?.getString(PikaaRoute.ARG_CONVERSATION_ID)
                                    ?.takeIf { it.isNotBlank() }
                                val autoCheck = entry.arguments
                                    ?.getBoolean(PikaaRoute.ARG_AUTO_CHECK)
                                    ?: false
                                val openVoice = entry.arguments
                                    ?.getBoolean(PikaaRoute.ARG_OPEN_VOICE)
                                    ?: false
                                val deepResearch = entry.arguments
                                    ?.getBoolean(PikaaRoute.ARG_DEEP_RESEARCH)
                                    ?: false
                                val initialDraft = entry.arguments
                                    ?.getString(PikaaRoute.ARG_INITIAL_DRAFT)
                                    ?.takeIf { it.isNotBlank() }

                                val chatViewModel: ChatViewModel = viewModel(
                                    key = "chat_${entry.id}_${conversationId ?: "new"}",
                                    factory = ChatViewModel.factory(
                                        chatRepository = container.chatRepository,
                                        preferencesRepository = container.userPreferencesRepository,
                                        customApiConfigRepository = container.customApiConfigRepository,
                                        networkMonitor = container.networkMonitor,
                                        productivityAndMemoryRepository = container.productivityAndMemoryRepository,
                                        webSearchService = container.webSearchService,
                                        imageGenerationClient = container.imageGenerationClient,
                                        followUpAndResearchService = container.followUpAndResearchService,
                                        analyticsAndCrashLogger = container.analyticsAndCrashLogger,
                                        workspaceRepository = container.workspaceRepository,
                                        conversationId = conversationId,
                                        autoTriggerResponse = autoCheck,
                                        initialDeepResearch = deepResearch,
                                        initialDraft = initialDraft
                                    )
                                )
                                ChatScreen(
                                    viewModel = chatViewModel,
                                    onNavigateBack = ::navigateBackSafely,
                                    onStartNewChat = {
                                        navController.navigate(
                                            PikaaRoute.chatRoute(
                                                conversationId = null,
                                                autoCheck = false
                                            )
                                        ) {
                                            popUpTo(PikaaRoute.CHAT_PATTERN) {
                                                inclusive = true
                                            }
                                        }
                                    },
                                    onOpenImageStudio = {
                                        navController.navigate(PikaaRoute.IMAGE_STUDIO)
                                    },
                                    onOpenApiSettings = {
                                        navigateToTab(TopLevelTab.SETTINGS)
                                    },
                                    onOpenMultiModelCompare = {
                                        navController.navigate(PikaaRoute.MULTI_MODEL_COMPARE)
                                    },
                                    onOpenPromptStudio = {
                                        navController.navigate(PikaaRoute.PROMPT_STUDIO)
                                    },
                                    onOpenWorkspace = {
                                        navController.navigate(PikaaRoute.WORKSPACE)
                                    },
                                    onOpenMemoryHub = {
                                        navController.navigate(PikaaRoute.MEMORY_HUB)
                                    },
                                    openVoiceOnLaunch = openVoice
                                )
                            }

                            composable(PikaaRoute.HISTORY) {
                                val historyViewModel: HistoryViewModel = viewModel(
                                    factory = HistoryViewModel.factory(container.chatRepository)
                                )
                                HistoryScreen(
                                    viewModel = historyViewModel,
                                    onOpenChat = { conversationId ->
                                        openChatScreen(conversationId = conversationId, autoCheck = false)
                                    },
                                    onStartNewChat = {
                                        openChatScreen(conversationId = null, autoCheck = false)
                                    },
                                    onOpenGlobalSearch = {
                                        navController.navigate(PikaaRoute.GLOBAL_SEARCH)
                                    },
                                    bottomNavOverlayPadding = bottomOverlayClearance
                                )
                            }

                            composable(PikaaRoute.SETTINGS) {
                                SettingsScreen(
                                    viewModel = settingsViewModel,
                                    onOpenProfile = { navController.navigate(PikaaRoute.PROFILE) },
                                    onOpenAuth = { navController.navigate(PikaaRoute.AUTH) },
                                    onOpenPermissions = { navController.navigate(PikaaRoute.PERMISSIONS) },
                                    onOpenLegal = { doc -> navController.navigate(PikaaRoute.legalRoute(doc)) },
                                    onOpenFeedback = { navController.navigate(PikaaRoute.FEEDBACK) },
                                    onOpenDiagnostics = { navController.navigate(PikaaRoute.DIAGNOSTICS) },
                                    onOpenPrivacyAbout = { navController.navigate(PikaaRoute.PRIVACY_ABOUT) },
                                    onOpenMemoryHub = { navController.navigate(PikaaRoute.MEMORY_HUB) },
                                    onOpenNotifications = { navController.navigate(PikaaRoute.NOTIFICATIONS_CENTER) },
                                    onOpenBackupRestore = { navController.navigate(PikaaRoute.BACKUP_RESTORE) },
                                    bottomNavOverlayPadding = bottomOverlayClearance
                                )
                            }

                            composable(
                                route = PikaaRoute.PRODUCTIVITY_PATTERN,
                                arguments = listOf(
                                    navArgument(PikaaRoute.ARG_PROD_TAB) {
                                        type = NavType.StringType
                                        defaultValue = ProductivityTab.NOTES.name
                                    }
                                )
                            ) { entry ->
                                val tabName = entry.arguments?.getString(PikaaRoute.ARG_PROD_TAB)
                                val initialTab = ProductivityTab.entries.firstOrNull { it.name == tabName }
                                    ?: ProductivityTab.NOTES
                                val prodViewModel: ProductivityViewModel = viewModel(
                                    key = "productivity_${entry.id}_${initialTab.name}",
                                    factory = ProductivityViewModel.factory(
                                        repository = container.productivityAndMemoryRepository,
                                        notificationsRepository = container.intelligentNotificationsRepository,
                                        preferencesRepository = container.userPreferencesRepository,
                                        networkMonitor = container.networkMonitor,
                                        initialTab = initialTab
                                    )
                                )
                                ProductivityScreen(
                                    viewModel = prodViewModel,
                                    onNavigateBack = ::navigateBackSafely,
                                    onOpenChat = { conversationId ->
                                        openChatScreen(conversationId = conversationId, autoCheck = true)
                                    },
                                    onOpenNotifications = {
                                        navController.navigate(PikaaRoute.NOTIFICATIONS_CENTER)
                                    }
                                )
                            }

                            composable(PikaaRoute.PROFILE) {
                                UserProfileScreen(
                                    settingsViewModel = settingsViewModel,
                                    onNavigateBack = ::navigateBackSafely,
                                    onOpenAuth = { navController.navigate(PikaaRoute.AUTH) },
                                    onOpenPrivacyAbout = {
                                        navController.navigate(PikaaRoute.legalRoute(LegalDocumentType.FAIR_USAGE))
                                    },
                                    onOpenBackupRestore = { navController.navigate(PikaaRoute.BACKUP_RESTORE) }
                                )
                            }

                            composable(PikaaRoute.AUTH) {
                                AuthScreen(
                                    settingsViewModel = settingsViewModel,
                                    onNavigateBack = ::navigateBackSafely,
                                    onAuthSuccess = ::navigateBackSafely
                                )
                            }

                            composable(PikaaRoute.PERMISSIONS) {
                                PermissionControlsScreen(
                                    onNavigateBack = ::navigateBackSafely
                                )
                            }

                            composable(
                                route = PikaaRoute.LEGAL_PATTERN,
                                arguments = listOf(
                                    navArgument(PikaaRoute.ARG_LEGAL_DOC) {
                                        type = NavType.StringType
                                        defaultValue = LegalDocumentType.PRIVACY_POLICY.name
                                    }
                                )
                            ) { entry ->
                                val doc = LegalDocumentType.fromName(entry.arguments?.getString(PikaaRoute.ARG_LEGAL_DOC))
                                LegalAndFairUsageScreen(
                                    settingsViewModel = settingsViewModel,
                                    initialDocument = doc,
                                    onNavigateBack = ::navigateBackSafely
                                )
                            }

                            composable(PikaaRoute.FEEDBACK) {
                                SendFeedbackScreen(
                                    settingsViewModel = settingsViewModel,
                                    onNavigateBack = ::navigateBackSafely
                                )
                            }

                            composable(PikaaRoute.DIAGNOSTICS) {
                                DiagnosticsScreen(
                                    settingsViewModel = settingsViewModel,
                                    onNavigateBack = ::navigateBackSafely
                                )
                            }

                            composable(PikaaRoute.PRIVACY_ABOUT) {
                                PrivacyPolicyAndAboutScreen(
                                    onNavigateBack = ::navigateBackSafely
                                )
                            }

                            composable(PikaaRoute.IMAGE_STUDIO) {
                                val imageStudioViewModel: ImageStudioViewModel = viewModel(
                                    factory = ImageStudioViewModel.factory(
                                        imageGenerationClient = container.imageGenerationClient,
                                        networkMonitor = container.networkMonitor,
                                        analyticsAndCrashLogger = container.analyticsAndCrashLogger
                                    )
                                )
                                ImageStudioScreen(
                                    viewModel = imageStudioViewModel,
                                    onNavigateBack = ::navigateBackSafely
                                )
                            }

                            composable(PikaaRoute.WORKSPACE) {
                                val workspaceViewModel: WorkspaceViewModel = viewModel(
                                    factory = WorkspaceViewModel.factory(
                                        workspaceRepository = container.workspaceRepository,
                                        customApiConfigRepository = container.customApiConfigRepository,
                                        networkMonitor = container.networkMonitor
                                    )
                                )
                                WorkspaceScreen(
                                    viewModel = workspaceViewModel,
                                    onNavigateBack = ::navigateBackSafely
                                )
                            }

                            composable(PikaaRoute.MEMORY_HUB) {
                                MemoryHubScreen(
                                    viewModel = settingsViewModel,
                                    onNavigateBack = ::navigateBackSafely
                                )
                            }

                            composable(PikaaRoute.MULTI_MODEL_COMPARE) {
                                val compareViewModel: MultiModelCompareViewModel = viewModel(
                                    factory = MultiModelCompareViewModel.factory(
                                        repository = container.multiModelCompareRepository,
                                        networkMonitor = container.networkMonitor
                                    )
                                )
                                MultiModelCompareScreen(
                                    viewModel = compareViewModel,
                                    onNavigateBack = ::navigateBackSafely,
                                    onOpenChat = { convId ->
                                        openChatScreen(conversationId = convId, autoCheck = false)
                                    },
                                    onOpenApiSettings = {
                                        navigateToTab(TopLevelTab.SETTINGS)
                                    }
                                )
                            }

                            composable(PikaaRoute.PROMPT_STUDIO) {
                                val promptStudioViewModel: PromptStudioViewModel = viewModel(
                                    factory = PromptStudioViewModel.factory(
                                        repository = container.promptStudioRepository,
                                        customApiConfigRepository = container.customApiConfigRepository,
                                        networkMonitor = container.networkMonitor
                                    )
                                )
                                PromptStudioScreen(
                                    viewModel = promptStudioViewModel,
                                    onNavigateBack = ::navigateBackSafely,
                                    onRunInChat = { convId ->
                                        openChatScreen(conversationId = convId, autoCheck = true)
                                    },
                                    onPrefillChat = { renderedPrompt ->
                                        openChatScreen(
                                            conversationId = null,
                                            autoCheck = false,
                                            initialDraft = renderedPrompt
                                        )
                                    },
                                    onLaunchInTool = { toolId, renderedPrompt ->
                                        aiToolsHubViewModel.openToolById(toolId, initialInput = renderedPrompt)
                                        navigateToTab(TopLevelTab.TOOLS)
                                    }
                                )
                            }

                            composable(PikaaRoute.NOTIFICATIONS_CENTER) {
                                val notifViewModel: NotificationsCenterViewModel = viewModel(
                                    factory = NotificationsCenterViewModel.factory(
                                        notificationsRepository = container.intelligentNotificationsRepository,
                                        productivityRepository = container.productivityAndMemoryRepository,
                                        workspaceRepository = container.workspaceRepository
                                    )
                                )
                                NotificationsCenterScreen(
                                    viewModel = notifViewModel,
                                    onNavigateBack = ::navigateBackSafely,
                                    onOpenTargetRoute = { route ->
                                        runCatching {
                                            navController.navigate(route) {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onOpenProductivity = { tab ->
                                        navController.navigate(PikaaRoute.productivityRoute(tab))
                                    },
                                    onOpenStudyHub = { tab ->
                                        navController.navigate(PikaaRoute.studyHubRoute(tab))
                                    },
                                    onOpenWorkspace = {
                                        navController.navigate(PikaaRoute.WORKSPACE)
                                    }
                                )
                            }

                            composable(PikaaRoute.GLOBAL_SEARCH) {
                                val searchViewModel: GlobalSearchViewModel = viewModel(
                                    factory = GlobalSearchViewModel.factory(
                                        repository = container.globalSearchRepository
                                    )
                                )
                                GlobalSearchScreen(
                                    viewModel = searchViewModel,
                                    onNavigateBack = ::navigateBackSafely,
                                    onOpenResult = { result ->
                                        when {
                                            result.conversationId != null -> {
                                                // Never auto-activate Deep Research when reopening saved chats.
                                                openChatScreen(
                                                    conversationId = result.conversationId,
                                                    autoCheck = false,
                                                    deepResearch = false
                                                )
                                            }
                                            result.targetRoute == PikaaRoute.TOOLS_HUB -> {
                                                navigateToTab(TopLevelTab.TOOLS)
                                            }
                                            else -> {
                                                runCatching {
                                                    navController.navigate(result.targetRoute) {
                                                        launchSingleTop = true
                                                    }
                                                }
                                            }
                                        }
                                    }
                                )
                            }

                            composable(PikaaRoute.BACKUP_RESTORE) {
                                val backupViewModel: BackupRestoreViewModel = viewModel(
                                    factory = BackupRestoreViewModel.factory(
                                        manager = container.backupRestoreManager
                                    )
                                )
                                BackupRestoreScreen(
                                    viewModel = backupViewModel,
                                    onNavigateBack = ::navigateBackSafely
                                )
                            }
                        }

                        if (!useRail) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showTopLevelNav,
                                enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(200)) + slideInVertically { it / 2 },
                                exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(150)) + slideOutVertically { it / 2 },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .accessibleTraversalGroup(index = 1f)
                            ) {
                                FloatingGlassNavBar(
                                    currentRoute = currentRoute,
                                    onSelectTab = ::navigateToTab
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
