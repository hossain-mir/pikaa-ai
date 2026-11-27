package com.pikaa.ai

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
import com.pikaa.ai.navigation.PikaaRoute
import com.pikaa.ai.ui.auth.AuthScreen
import com.pikaa.ai.ui.chat.ChatScreen
import com.pikaa.ai.ui.chat.ChatViewModel
import com.pikaa.ai.ui.compare.MultiModelCompareScreen
import com.pikaa.ai.ui.compare.MultiModelCompareViewModel
import com.pikaa.ai.ui.components.FloatingGlassNavBar
import com.pikaa.ai.ui.components.GlassNavRail
import com.pikaa.ai.ui.components.LiquidGlassBackdrop
import com.pikaa.ai.ui.components.TopLevelTab
import com.pikaa.ai.ui.history.HistoryScreen
import com.pikaa.ai.ui.history.HistoryViewModel
import com.pikaa.ai.ui.home.HomeScreen
import com.pikaa.ai.ui.home.HomeViewModel
import com.pikaa.ai.ui.hub.StudyCodeHubScreen
import com.pikaa.ai.ui.hub.StudyCodeHubViewModel
import com.pikaa.ai.ui.image.ImageStudioScreen
import com.pikaa.ai.ui.image.ImageStudioViewModel
import com.pikaa.ai.ui.productivity.ProductivityScreen
import com.pikaa.ai.ui.productivity.ProductivityViewModel
import com.pikaa.ai.ui.profile.PrivacyPolicyAndAboutScreen
import com.pikaa.ai.ui.profile.UserProfileScreen
import com.pikaa.ai.ui.prompts.PromptStudioScreen
import com.pikaa.ai.ui.prompts.PromptStudioViewModel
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

@Composable
fun PikaaApp(
    container: PikaaContainer,
    shortcutActionFlow: StateFlow<String?> = MutableStateFlow(null),
    onShortcutHandled: () -> Unit = {},
    onDarkThemeChanged: (Boolean) -> Unit = {}
) {
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(
            preferencesRepository = container.userPreferencesRepository,
            customApiConfigRepository = container.customApiConfigRepository,
            universalAiRouter = container.universalAiRouter,
            chatRepository = container.chatRepository,
            productivityAndMemoryRepository = container.productivityAndMemoryRepository,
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

    PikaaTheme(darkTheme = isDark) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        val topLevelRoutes = setOf(
            PikaaRoute.HOME,
            PikaaRoute.TOOLS_HUB,
            PikaaRoute.HISTORY,
            PikaaRoute.SETTINGS
        )
        val showTopLevelNav = currentRoute in topLevelRoutes

        fun navigateToTab(tab: TopLevelTab) {
            if (currentRoute == tab.route) return
            navController.navigate(tab.route) {
                popUpTo(PikaaRoute.HOME) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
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

        val pendingShortcutAction by shortcutActionFlow.collectAsStateWithLifecycle()
        LaunchedEffect(pendingShortcutAction) {
            val action = pendingShortcutAction ?: return@LaunchedEffect
            if (navController.currentDestination?.route == PikaaRoute.SPLASH) {
                navController.navigate(PikaaRoute.HOME) {
                    popUpTo(PikaaRoute.SPLASH) { inclusive = true }
                    launchSingleTop = true
                }
            }
            when (action) {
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
            }
            onShortcutHandled()
        }

        LiquidGlassBackdrop {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp
                val systemNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val bottomOverlayClearance = if (useRail) systemNavBottom + 16.dp else systemNavBottom + 96.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail && showTopLevelNav) {
                        GlassNavRail(
                            currentRoute = currentRoute,
                            onSelectTab = ::navigateToTab
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = PikaaRoute.SPLASH,
                            enterTransition = { fadeIn(animationSpec = tween(220)) },
                            exitTransition = { fadeOut(animationSpec = tween(180)) }
                        ) {
                            composable(PikaaRoute.SPLASH) {
                                SplashScreen(
                                    onFinished = {
                                        navController.navigate(PikaaRoute.HOME) {
                                            popUpTo(PikaaRoute.SPLASH) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(PikaaRoute.HOME) {
                                val homeViewModel: HomeViewModel = viewModel(
                                    factory = HomeViewModel.factory(container.chatRepository)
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
                                    onNavigateBack = { navController.popBackStack() },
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
                                    ?.let { android.net.Uri.decode(it) }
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
                                    onNavigateBack = { navController.popBackStack() },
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
                                        navController.navigate(PikaaRoute.SETTINGS) {
                                            launchSingleTop = true
                                        }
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
                                        preferencesRepository = container.userPreferencesRepository,
                                        networkMonitor = container.networkMonitor,
                                        initialTab = initialTab
                                    )
                                )
                                ProductivityScreen(
                                    viewModel = prodViewModel,
                                    onNavigateBack = { navController.popBackStack() },
                                    onOpenChat = { conversationId ->
                                        openChatScreen(conversationId = conversationId, autoCheck = true)
                                    }
                                )
                            }

                            composable(PikaaRoute.PROFILE) {
                                UserProfileScreen(
                                    settingsViewModel = settingsViewModel,
                                    onNavigateBack = { navController.popBackStack() },
                                    onOpenAuth = { navController.navigate(PikaaRoute.AUTH) },
                                    onOpenPrivacyAbout = {
                                        navController.navigate(PikaaRoute.legalRoute(LegalDocumentType.FAIR_USAGE))
                                    }
                                )
                            }

                            composable(PikaaRoute.AUTH) {
                                AuthScreen(
                                    settingsViewModel = settingsViewModel,
                                    onNavigateBack = { navController.popBackStack() },
                                    onAuthSuccess = { navController.popBackStack() }
                                )
                            }

                            composable(PikaaRoute.PERMISSIONS) {
                                PermissionControlsScreen(
                                    onNavigateBack = { navController.popBackStack() }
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
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable(PikaaRoute.FEEDBACK) {
                                SendFeedbackScreen(
                                    settingsViewModel = settingsViewModel,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable(PikaaRoute.DIAGNOSTICS) {
                                DiagnosticsScreen(
                                    settingsViewModel = settingsViewModel,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable(PikaaRoute.PRIVACY_ABOUT) {
                                PrivacyPolicyAndAboutScreen(
                                    onNavigateBack = { navController.popBackStack() }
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
                                    onNavigateBack = { navController.popBackStack() }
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
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable(PikaaRoute.MEMORY_HUB) {
                                MemoryHubScreen(
                                    viewModel = settingsViewModel,
                                    onNavigateBack = { navController.popBackStack() }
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
                                    onNavigateBack = { navController.popBackStack() },
                                    onOpenChat = { convId ->
                                        openChatScreen(conversationId = convId, autoCheck = false)
                                    },
                                    onOpenApiSettings = {
                                        navController.navigate(PikaaRoute.SETTINGS) {
                                            launchSingleTop = true
                                        }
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
                                    onNavigateBack = { navController.popBackStack() },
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
                        }

                        if (!useRail) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showTopLevelNav,
                                enter = fadeIn(tween(200)) + slideInVertically { it / 2 },
                                exit = fadeOut(tween(150)) + slideOutVertically { it / 2 },
                                modifier = Modifier.align(Alignment.BottomCenter)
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
