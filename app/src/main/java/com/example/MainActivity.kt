package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.AuthScreen
import com.example.ui.ChatScreen
import com.example.ui.ChatViewModel
import com.example.ui.DashboardScreen
import com.example.ui.HistoryScreen
import com.example.ui.OnboardingScreen
import com.example.ui.PluginsScreen
import com.example.ui.ProfileScreen
import com.example.ui.SettingsScreen
import com.example.ui.ApiKeysScreen
import com.example.ui.AiModelsScreen
import com.example.ui.AdminPortalScreen
import com.example.ui.MemoryScreen
import com.example.ui.SharedChatViewerScreen
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.compose.runtime.LaunchedEffect
import android.content.Intent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import android.net.Uri
import com.example.data.remote.RemoteConfigManager
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.data.local.SecurePreferences
import com.example.ui.SplashScreen
import com.example.ui.theme.LocalPikaaColors
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val chatViewModel: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val appTheme by chatViewModel.appTheme.collectAsState()
            val isDark = appTheme == SecurePreferences.THEME_DARK
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val insetsController = WindowCompat.getInsetsController(window, view)
                    insetsController.isAppearanceLightStatusBars = !isDark
                    insetsController.isAppearanceLightNavigationBars = !isDark
                }
            }
            MyApplicationTheme(themeMode = appTheme) {
                HumeiraApp(chatViewModel = chatViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        chatViewModel.handleSharedIncoming(intent)
        intent.data?.let { uri ->
            val paramId = uri.getQueryParameter("id")
            val pathId = uri.lastPathSegment
            val shareId = if (!paramId.isNullOrEmpty()) paramId else if (!pathId.isNullOrEmpty() && pathId != "share") pathId else null
            if (!shareId.isNullOrEmpty()) {
                chatViewModel.pendingSharedChatId.value = shareId
            }
        }
    }
}

@Composable
fun PikaaApp(
    chatViewModel: ChatViewModel,
    modifier: Modifier = Modifier
) {
    HumeiraApp(chatViewModel = chatViewModel, modifier = modifier)
}

@Composable
fun HumeiraApp(
    chatViewModel: ChatViewModel,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val isLoggedIn by chatViewModel.isLoggedIn.collectAsState()
    val isProfileCompleted by chatViewModel.isProfileCompleted.collectAsState()
    val pendingShareId by chatViewModel.pendingSharedChatId.collectAsState()

    val startDestination = remember {
        val prefs = chatViewModel.securePreferences
        when {
            prefs.isUserLoggedIn -> {
                if (!prefs.hasSeenWelcome) {
                    prefs.hasSeenWelcome = true
                }
                if (prefs.isProfileCompleted) "dashboard" else "onboarding"
            }
            prefs.hasSeenWelcome -> "auth"
            else -> "splash"
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        if (navController.currentDestination?.route != route) {
            navController.navigate(route) {
                popUpTo("dashboard") {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val openExistingChat: () -> Unit = {
        if (navController.currentDestination?.route != "chat") {
            navController.navigate("chat") {
                popUpTo("dashboard") {
                    saveState = false
                }
                launchSingleTop = true
                restoreState = false
            }
        }
    }

    val openFreshChat: () -> Unit = {
        chatViewModel.prepareFreshChat(showNotice = false)
        openExistingChat()
    }

    LaunchedEffect(pendingShareId) {
        pendingShareId?.let { sId ->
            navController.navigate("shared_chat/$sId")
            chatViewModel.pendingSharedChatId.value = null
        }
    }

    val context = LocalContext.current
    val remoteConfig by RemoteConfigManager.getInstance().configState.collectAsState()
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showMaintenanceOverlay by remember { mutableStateOf(false) }

    LaunchedEffect(remoteConfig) {
        if (remoteConfig.maintenanceMode) {
            showMaintenanceOverlay = true
        } else {
            showMaintenanceOverlay = false
            // Version check logic
            val currentVersion = "3.2.0" // Standard version for audit
            if (remoteConfig.latestVersion > currentVersion) {
                showUpdateDialog = true
            }
        }
    }

    if (showUpdateDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            title = { Text("Update Available") },
            text = { Text(remoteConfig.updateMessage) },
            confirmButton = {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(remoteConfig.updateUrl))
                    context.startActivity(intent)
                    showUpdateDialog = false
                }) {
                    Text("Update Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateDialog = false }) {
                    Text("Later")
                }
            }
        )
    }

    if (showMaintenanceOverlay) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Maintenance Mode") },
            text = { Text(remoteConfig.maintenanceMessage) },
            confirmButton = {
                TextButton(onClick = { 
                    (context as? android.app.Activity)?.finish()
                }) {
                    Text("Exit")
                }
            }
        )
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
            .fillMaxSize()
            .background(LocalPikaaColors.current.background),
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(350))
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(280))
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(320))
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(280))
        }
    ) {
        // First-launch VDPAI Welcome Screen (shown once, skipped after Continue)
        composable("splash") {
            SplashScreen(
                isLoggedIn = isLoggedIn,
                onNavigateNext = { loggedIn ->
                    chatViewModel.markWelcomeSeen()
                    if (navController.currentDestination?.route == "splash") {
                        if (loggedIn) {
                            if (isProfileCompleted) {
                                navController.navigate("dashboard") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            } else {
                                navController.navigate("onboarding") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            }
                        } else {
                            navController.navigate("auth") {
                                popUpTo("splash") { inclusive = true }
                            }
                        }
                    }
                }
            )
        }

        // Login & Account Creation Screen
        composable("auth") {
            AuthScreen(
                viewModel = chatViewModel,
                onLoginSuccess = {
                    if (chatViewModel.securePreferences.isProfileCompleted) {
                        navController.navigate("dashboard") {
                            popUpTo("auth") { inclusive = true }
                        }
                    } else {
                        navController.navigate("onboarding") {
                            popUpTo("auth") { inclusive = true }
                        }
                    }
                }
            )
        }

        // First-Time Age & Gender Onboarding Screen
        composable("onboarding") {
            OnboardingScreen(
                viewModel = chatViewModel,
                onOnboardingCompleted = {
                    navController.navigate("dashboard") {
                        popUpTo("onboarding") { inclusive = true }
                    }
                }
            )
        }

        // VDPAI Tools Home Dashboard
        composable("dashboard") {
            DashboardScreen(
                viewModel = chatViewModel,
                onNavigateToChat = { openFreshChat() },
                onNavigateToHistory = { navigateToTab("history") },
                onNavigateToPlugins = { navigateToTab("plugins") },
                onNavigateToSettings = { navigateToTab("settings") },
                onNavigateToProfile = { navigateToTab("profile") },
                onStartNewChat = { openFreshChat() },
                onSelectConversation = { convoId ->
                    chatViewModel.selectConversation(convoId)
                    openExistingChat()
                },
                onLaunchPlugin = { prompt ->
                    chatViewModel.startFreshChatAndSend(prompt)
                    openExistingChat()
                },
                onNavigateToMemory = { navController.navigate("memory") }
            )
        }

        // Main AI Assistant Chat Interface
        composable("chat") {
            ChatScreen(
                viewModel = chatViewModel,
                onNavigateToSettings = { navigateToTab("settings") },
                onNavigateToProfile = { navigateToTab("profile") },
                onNavigateToPlugins = { navigateToTab("plugins") },
                onNavigateToHistory = { navigateToTab("history") },
                onNavigateToDashboard = { navigateToTab("dashboard") }
            )
        }

        // Tasks & Conversation History Hub
        composable("history") {
            HistoryScreen(
                viewModel = chatViewModel,
                onNavigateBack = { navigateToTab("dashboard") },
                onConversationSelected = { openExistingChat() },
                onNavigateToDashboard = { navigateToTab("dashboard") },
                onNavigateToChat = { openFreshChat() },
                onNavigateToPlugins = { navigateToTab("plugins") },
                onNavigateToSettings = { navigateToTab("settings") },
                onNavigateToProfile = { navigateToTab("profile") }
            )
        }

        // Dedicated User Profile Screen
        composable("profile") {
            ProfileScreen(
                viewModel = chatViewModel,
                onNavigateBack = { navigateToTab("dashboard") },
                onNavigateToAuth = {
                    navController.navigate("auth") {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateToSettings = { navigateToTab("settings") },
                onNavigateToDashboard = { navigateToTab("dashboard") },
                onNavigateToChat = { openFreshChat() },
                onNavigateToHistory = { navigateToTab("history") },
                onNavigateToPlugins = { navigateToTab("plugins") },
                onNavigateToApiKeys = { navController.navigate("api_keys") }
            )
        }

        // Control & Settings Screen
        composable("settings") {
            SettingsScreen(
                viewModel = chatViewModel,
                onNavigateBack = { navigateToTab("dashboard") },
                onNavigateToProfile = { navigateToTab("profile") },
                onNavigateToAuth = {
                    navController.navigate("auth") {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateToPlugins = { navigateToTab("plugins") },
                onNavigateToDashboard = { navigateToTab("dashboard") },
                onNavigateToChat = { openFreshChat() },
                onNavigateToHistory = { navigateToTab("history") },
                onNavigateToApiKeys = { navController.navigate("api_keys") },
                onNavigateToAiModels = { navController.navigate("ai_models") },
                onNavigateToAdminPortal = { navController.navigate("admin_portal") },
                onNavigateToMemory = { navController.navigate("memory") }
            )
        }

        // Dedicated Developer & Super Admin Portal Screen (Mr. Hossain)
        composable("admin_portal") {
            AdminPortalScreen(
                viewModel = chatViewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToApiKeys = { navController.navigate("api_keys") },
                onNavigateToAiModels = { navController.navigate("ai_models") }
            )
        }

        // Dedicated API Keys Management Screen
        composable("api_keys") {
            ApiKeysScreen(
                viewModel = chatViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Dedicated AI Models Configuration Screen
        composable("ai_models") {
            AiModelsScreen(
                viewModel = chatViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Dedicated Explore AI Tools & Modular Extensions Hub
        composable("plugins") {
            PluginsScreen(
                onNavigateBack = { navController.popBackStack() },
                onLaunchPluginInChat = { prompt ->
                    chatViewModel.startFreshChatAndSend(prompt)
                    openExistingChat()
                },
                onSpeak = { text -> chatViewModel.speakText(text) },
                onNavigateToDashboard = { navigateToTab("dashboard") },
                onNavigateToChat = { openFreshChat() },
                onNavigateToHistory = { navigateToTab("history") },
                onNavigateToSettings = { navigateToTab("settings") },
                onNavigateToMemory = { navController.navigate("memory") }
            )
        }

        // Dedicated Memory Screen for VDPAI
        composable("memory") {
            MemoryScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToDashboard = { navigateToTab("dashboard") },
                onNavigateToChat = { openFreshChat() },
                onNavigateToTools = { navigateToTab("plugins") },
                onNavigateToHistory = { navigateToTab("history") },
                onNavigateToSettings = { navigateToTab("settings") }
            )
        }

        // Shared Chat Viewer Screen
        composable(
            route = "shared_chat/{shareId}",
            arguments = listOf(navArgument("shareId") { type = NavType.StringType })
        ) { backStackEntry ->
            val shareId = backStackEntry.arguments?.getString("shareId") ?: ""
            SharedChatViewerScreen(
                shareId = shareId,
                viewModel = chatViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
