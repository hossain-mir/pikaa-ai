package com.example.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SecurePreferences
import com.example.ui.components.HumeiraFloatingDock
import com.example.ui.theme.LocalPikaaColors
import com.example.ui.theme.VdpaiRoyalBlue
import com.example.ui.theme.VdpaiSoftBlueTint
import com.example.ui.theme.ambientGlassBackground

/**
 * Clean, Simple, Professional Control & Settings Screen for VDPAI
 * Consolidates all AI, Voice, Search, Image, Attachment, Chat Behavior,
 * and Account configurations in clean, organized Material 3 sections.
 */
@Composable
fun SettingsScreen(
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToProfile: () -> Unit = {},
    onNavigateToAuth: () -> Unit = {},
    onNavigateToPlugins: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = onNavigateBack,
    onNavigateToChat: () -> Unit = onNavigateBack,
    onNavigateToHistory: () -> Unit = {},
    onNavigateToApiKeys: () -> Unit = {},
    onNavigateToAiModels: () -> Unit = {},
    onNavigateToAdminPortal: () -> Unit = {},
    onNavigateToMemory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val securePreferences = viewModel.securePreferences
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentTheme by viewModel.appTheme.collectAsStateWithLifecycle()
    val currentUserRole by viewModel.currentUserRole.collectAsStateWithLifecycle()
    val currentLanguage by viewModel.conversationLanguage.collectAsState()

    var showVoiceDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showResponseStyleDialog by remember { mutableStateOf(false) }
    var showImageStyleDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var showSharedChatsDialog by remember { mutableStateOf(false) }
    var voiceIdInput by remember { mutableStateOf(securePreferences.elevenLabsVoiceId) }

    // Toggle states for fast local UI update
    var isVoiceOutputEnabled by remember { mutableStateOf(securePreferences.isVoiceOutputEnabled) }
    var isAutoSpeakEnabled by remember { mutableStateOf(securePreferences.isAutoSpeakEnabled) }
    var isWebSearchEnabled by remember { mutableStateOf(securePreferences.isWebSearchEnabled) }
    var isImageGenEnabled by remember { mutableStateOf(securePreferences.isImageGenEnabled) }
    var isFileAttachmentsEnabled by remember { mutableStateOf(securePreferences.isFileAttachmentsEnabled) }
    var isNotificationsEnabled by remember { mutableStateOf(securePreferences.isNotificationsEnabled) }
    var autoScrollEnabled by remember { mutableStateOf(securePreferences.autoScroll) }
    var enterToSendEnabled by remember { mutableStateOf(securePreferences.enterToSend) }
    var showTimestampsEnabled by remember { mutableStateOf(securePreferences.showTimestamps) }

    val palette = LocalPikaaColors.current
    val isDark = palette.isDark
    val cardBg = palette.surface
    val cardBorder = palette.border
    val textColor = palette.textPrimary
    val subTextColor = palette.textSecondary
    val iconColor = palette.textDim
    val accentBlue = VdpaiRoyalBlue
    val selectedRowBg = if (isDark) Color(0xFF1E293B) else VdpaiSoftBlueTint

    val userName = securePreferences.userFullName.ifBlank { "VDPAI User" }
    val userEmail = securePreferences.userEmail.ifBlank { "user@vdpai.app" }

    androidx.activity.compose.BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .ambientGlassBackground()
            .statusBarsPadding(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            HumeiraFloatingDock(
                activeTab = "control",
                onDashboardClick = onNavigateToDashboard,
                onChatClick = onNavigateToChat,
                onToolsClick = onNavigateToPlugins,
                onHistoryClick = onNavigateToHistory,
                onSettingsClick = {},
                onProfileClick = onNavigateToProfile
            )
        },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = textColor
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = "Control",
                    color = textColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Profile Card at Top
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                        .clickable(onClick = onNavigateToProfile)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(VdpaiRoyalBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = userName.take(1).uppercase(),
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userName,
                            color = textColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = userEmail,
                            color = subTextColor,
                            fontSize = 13.sp
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Edit Profile",
                        tint = iconColor
                    )
                }
            }

            // General & Language
            item {
                SettingsSectionContainer(title = "General & Appearance", cardBg = cardBg, cardBorder = cardBorder) {
                    SettingsRowItem(
                        icon = Icons.Default.Palette,
                        title = "Appearance & Theme",
                        subtitle = if (currentTheme == SecurePreferences.THEME_DARK) "Dark Mode (Midnight Navy)" else "Light Mode (VDPAI Ice)",
                        onClick = { showThemeDialog = true }
                    )

                    SettingsDivider(cardBorder)

                    val currentLangObj = SecurePreferences.SUPPORTED_WORLD_LANGUAGES.firstOrNull { it.code == currentLanguage }
                    SettingsRowItem(
                        icon = Icons.Default.Language,
                        title = "Conversation Language",
                        subtitle = "${currentLangObj?.flag ?: "🌐"} ${currentLangObj?.displayName ?: "Banglish"}",
                        onClick = { showLanguageDialog = true }
                    )
                }
            }

            // AI Provider & Intelligence
            item {
                SettingsSectionContainer(title = "AI Intelligence & Model", cardBg = cardBg, cardBorder = cardBorder) {
                    SettingsRowItem(
                        icon = Icons.Default.Psychology,
                        title = "AI Model",
                        subtitle = "${securePreferences.getDisplayModelName()} (${securePreferences.activeProvider.uppercase()})",
                        onClick = onNavigateToAiModels
                    )

                    SettingsDivider(cardBorder)

                    SettingsRowItem(
                        icon = Icons.Default.SmartToy,
                        title = "AI Provider",
                        subtitle = when (securePreferences.activeProvider.lowercase()) {
                            SecurePreferences.PROVIDER_OPENAI -> "OpenAI Official Gateway"
                            SecurePreferences.PROVIDER_OPENROUTER -> "OpenRouter Neural Hub"
                            SecurePreferences.PROVIDER_GEMINI -> "Google Gemini AI"
                            SecurePreferences.PROVIDER_ANTHROPIC -> "Anthropic Claude"
                            else -> "Groq Ultra-Fast Engine"
                        },
                        onClick = onNavigateToAiModels
                    )

                    SettingsDivider(cardBorder)

                    SettingsRowItem(
                        icon = Icons.Default.Memory,
                        title = "Personalization & Memory",
                        subtitle = "Context memory & tailored persona",
                        onClick = onNavigateToMemory
                    )
                }
            }

            // Voice & Speech (ElevenLabs)
            item {
                SettingsSectionContainer(title = "Voice & Speech (ElevenLabs)", cardBg = cardBg, cardBorder = cardBorder) {
                    SettingsSwitchRowItem(
                        icon = Icons.Default.RecordVoiceOver,
                        title = "Voice Audio Output",
                        subtitle = if (isVoiceOutputEnabled) "Sound enabled" else "Muted",
                        checked = isVoiceOutputEnabled,
                        onCheckedChange = {
                            isVoiceOutputEnabled = it
                            securePreferences.isVoiceOutputEnabled = it
                        }
                    )

                    SettingsDivider(cardBorder)

                    // Autoplay control: MUST NOT automatically speak by default
                    SettingsSwitchRowItem(
                        icon = Icons.Default.VolumeUp,
                        title = "Auto-Speak AI Responses",
                        subtitle = if (isAutoSpeakEnabled) "Autoplays audio after message" else "Audio plays only when speaker icon is tapped",
                        checked = isAutoSpeakEnabled,
                        onCheckedChange = {
                            isAutoSpeakEnabled = it
                            securePreferences.isAutoSpeakEnabled = it
                        }
                    )

                    SettingsDivider(cardBorder)

                    SettingsRowItem(
                        icon = Icons.Default.Tune,
                        title = "ElevenLabs Voice ID",
                        subtitle = securePreferences.elevenLabsVoiceId.ifBlank { "Default Natural Voice" },
                        onClick = { showVoiceDialog = true }
                    )

                    SettingsDivider(cardBorder)

                    SettingsRowItem(
                        icon = Icons.Default.VolumeUp,
                        title = "Test Voice Output",
                        subtitle = "Play sample ElevenLabs speech",
                        onClick = {
                            viewModel.speakText("Hello! I am VDPAI, your personal intelligent assistant.")
                            Toast.makeText(context, "Playing sample voice...", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }

            // AI Capabilities & Tools Settings
            item {
                SettingsSectionContainer(title = "Capabilities & Tool Settings", cardBg = cardBg, cardBorder = cardBorder) {
                    SettingsSwitchRowItem(
                        icon = Icons.Default.Search,
                        title = "Web Search Augmentation",
                        subtitle = if (isWebSearchEnabled) "Retrieves live real-time web context" else "Disabled",
                        checked = isWebSearchEnabled,
                        onCheckedChange = {
                            isWebSearchEnabled = it
                            securePreferences.isWebSearchEnabled = it
                        }
                    )

                    SettingsDivider(cardBorder)

                    SettingsSwitchRowItem(
                        icon = Icons.Default.Image,
                        title = "Image Studio Generation",
                        subtitle = if (isImageGenEnabled) "Style: ${securePreferences.imageGenStyle}" else "Disabled",
                        checked = isImageGenEnabled,
                        onCheckedChange = {
                            isImageGenEnabled = it
                            securePreferences.isImageGenEnabled = it
                        }
                    )

                    if (isImageGenEnabled) {
                        SettingsDivider(cardBorder)

                        SettingsRowItem(
                            icon = Icons.Default.Palette,
                            title = "Image Generation Style",
                            subtitle = securePreferences.imageGenStyle,
                            onClick = { showImageStyleDialog = true }
                        )
                    }

                    SettingsDivider(cardBorder)

                    SettingsSwitchRowItem(
                        icon = Icons.Default.AttachFile,
                        title = "File & Document Analysis",
                        subtitle = if (isFileAttachmentsEnabled) "OCR, PDF and photo understanding enabled" else "Disabled",
                        checked = isFileAttachmentsEnabled,
                        onCheckedChange = {
                            isFileAttachmentsEnabled = it
                            securePreferences.isFileAttachmentsEnabled = it
                        }
                    )
                }
            }

            // Chat Experience & Behavior
            item {
                SettingsSectionContainer(title = "Chat Experience & Behavior", cardBg = cardBg, cardBorder = cardBorder) {
                    SettingsRowItem(
                        icon = Icons.Default.Tune,
                        title = "AI Response Style",
                        subtitle = securePreferences.responseStyle,
                        onClick = { showResponseStyleDialog = true }
                    )

                    SettingsDivider(cardBorder)

                    SettingsSwitchRowItem(
                        icon = Icons.Default.Psychology,
                        title = "Auto-Scroll to Latest Message",
                        subtitle = if (autoScrollEnabled) "Automatically follow message stream" else "Manual scroll",
                        checked = autoScrollEnabled,
                        onCheckedChange = {
                            autoScrollEnabled = it
                            securePreferences.autoScroll = it
                        }
                    )

                    SettingsDivider(cardBorder)

                    SettingsSwitchRowItem(
                        icon = Icons.Default.SmartToy,
                        title = "Enter Key Sends Message",
                        subtitle = if (enterToSendEnabled) "Pressing Enter sends immediately" else "Enter creates a new line",
                        checked = enterToSendEnabled,
                        onCheckedChange = {
                            enterToSendEnabled = it
                            securePreferences.enterToSend = it
                        }
                    )

                    SettingsDivider(cardBorder)

                    SettingsSwitchRowItem(
                        icon = Icons.Default.Tune,
                        title = "Show Message Timestamps",
                        subtitle = if (showTimestampsEnabled) "Timestamps visible under bubbles" else "Hidden",
                        checked = showTimestampsEnabled,
                        onCheckedChange = {
                            showTimestampsEnabled = it
                            securePreferences.showTimestamps = it
                        }
                    )
                }
            }

            // Notifications
            item {
                SettingsSectionContainer(title = "Notifications & Alerts", cardBg = cardBg, cardBorder = cardBorder) {
                    SettingsSwitchRowItem(
                        icon = Icons.Default.Notifications,
                        title = "Assistant Notifications",
                        subtitle = if (isNotificationsEnabled) "Receive background alerts & reminders" else "Muted",
                        checked = isNotificationsEnabled,
                        onCheckedChange = {
                            isNotificationsEnabled = it
                            securePreferences.isNotificationsEnabled = it
                        }
                    )
                }
            }

            // Security, API Keys & Admin
            item {
                SettingsSectionContainer(title = "Security & Admin Configuration", cardBg = cardBg, cardBorder = cardBorder) {
                    SettingsRowItem(
                        icon = Icons.Default.Person,
                        title = "User Profile & Salutation",
                        subtitle = "Name, gender, salutation & age",
                        onClick = onNavigateToProfile
                    )

                    SettingsDivider(cardBorder)

                    val savedKeysCount = securePreferences.getConfiguredKeysCount()
                    SettingsRowItem(
                        icon = Icons.Default.Key,
                        title = "Add & Manage API Keys",
                        subtitle = if (savedKeysCount > 0) {
                            "$savedKeysCount key${if (savedKeysCount == 1) "" else "s"} saved • Tap to add or manage"
                        } else {
                            "Add Groq, OpenAI, Gemini, Claude, ElevenLabs & Custom keys"
                        },
                        onClick = onNavigateToApiKeys
                    )

                    if (currentUserRole.role == com.example.data.remote.UserRole.ADMIN || currentUserRole.role == com.example.data.remote.UserRole.OWNER) {
                        SettingsDivider(cardBorder)

                        SettingsRowItem(
                            icon = Icons.Default.AdminPanelSettings,
                            title = "Admin Portal",
                            subtitle = "User directory & system control",
                            onClick = onNavigateToAdminPortal
                        )
                    }
                }
            }

            // Data & Shared Chats
            item {
                SettingsSectionContainer(title = "Data, Privacy & Shared Chats", cardBg = cardBg, cardBorder = cardBorder) {
                    SettingsRowItem(
                        icon = Icons.Default.Share,
                        title = "Shared Chat Links",
                        subtitle = "Manage created shared conversation links",
                        onClick = { showSharedChatsDialog = true }
                    )

                    SettingsDivider(cardBorder)

                    SettingsRowItem(
                        icon = Icons.Default.DeleteSweep,
                        title = "Clear Conversation History",
                        subtitle = "Delete all stored local chats",
                        onClick = { showClearDataDialog = true }
                    )

                    SettingsDivider(cardBorder)

                    SettingsRowItem(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        title = "Log Out",
                        subtitle = "Sign out from this device",
                        onClick = { showLogoutDialog = true }
                    )
                }
            }

            // About Footer
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "VDPAI v3.2.0",
                        color = subTextColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Your Personal AI Assistant — Smarter. Faster. More Helpful.",
                        color = subTextColor.copy(alpha = 0.8f),
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    // Voice Dialog (ElevenLabs Voice ID)
    if (showVoiceDialog) {
        AlertDialog(
            onDismissRequest = { showVoiceDialog = false },
            containerColor = cardBg,
            title = { Text("Configure ElevenLabs Voice", color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter ElevenLabs Voice ID for speech responses:", color = subTextColor, fontSize = 13.sp)
                    OutlinedTextField(
                        value = voiceIdInput,
                        onValueChange = { voiceIdInput = it },
                        singleLine = true,
                        placeholder = { Text("e.g. 21m00Tcm4TlvDq8ikWAM", color = subTextColor) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = textColor,
                            unfocusedTextColor = textColor
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Tip: You can add your own ElevenLabs API key privately under Control > Add & Manage API Keys.",
                        color = subTextColor,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    securePreferences.elevenLabsVoiceId = voiceIdInput.trim()
                    showVoiceDialog = false
                    Toast.makeText(context, "Voice ID saved", Toast.LENGTH_SHORT).show()
                }) {
                    Text("Save", color = accentBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showVoiceDialog = false }) {
                    Text("Cancel", color = subTextColor)
                }
            }
        )
    }

    // Theme Dialog
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = cardBg,
            title = { Text("Select Theme", color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val isLightSelected = currentTheme != SecurePreferences.THEME_DARK
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isLightSelected) selectedRowBg else Color.Transparent)
                            .clickable {
                                viewModel.setAppTheme(SecurePreferences.THEME_LIGHT)
                                showThemeDialog = false
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Palette, contentDescription = "Light", tint = accentBlue)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Light Mode (VDPAI Ice)", color = textColor, fontSize = 14.sp, fontWeight = if (isLightSelected) FontWeight.SemiBold else FontWeight.Normal)
                        }
                        if (isLightSelected) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = "Selected", tint = accentBlue, modifier = Modifier.size(18.dp))
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (!isLightSelected) selectedRowBg else Color.Transparent)
                            .clickable {
                                viewModel.setAppTheme(SecurePreferences.THEME_DARK)
                                showThemeDialog = false
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.DarkMode, contentDescription = "Dark", tint = accentBlue)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Dark Mode (Midnight Navy)", color = textColor, fontSize = 14.sp, fontWeight = if (!isLightSelected) FontWeight.SemiBold else FontWeight.Normal)
                        }
                        if (!isLightSelected) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = "Selected", tint = accentBlue, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Close", color = accentBlue)
                }
            }
        )
    }

    // Language Selector Dialog
    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = cardBg,
            title = {
                Text(
                    text = "Select Conversation Language",
                    color = textColor,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SecurePreferences.SUPPORTED_WORLD_LANGUAGES.forEach { lang ->
                        val isSelected = lang.code == currentLanguage
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) selectedRowBg else Color.Transparent)
                                .clickable {
                                    viewModel.setConversationLanguage(lang.code)
                                    showLanguageDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = lang.flag, fontSize = 18.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = lang.displayName,
                                        color = if (isSelected) accentBlue else textColor,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Text(
                                        text = lang.nativeName,
                                        color = subTextColor,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = Color(0xFF3B82F6),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text("Close", color = accentBlue, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Response Style Dialog
    if (showResponseStyleDialog) {
        val styles = listOf("Balanced", "Concise", "Creative", "Formal")
        AlertDialog(
            onDismissRequest = { showResponseStyleDialog = false },
            containerColor = cardBg,
            title = { Text("Select Response Style", color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    styles.forEach { style ->
                        val isSelected = securePreferences.responseStyle == style
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) selectedRowBg else Color.Transparent)
                                .clickable {
                                    securePreferences.responseStyle = style
                                    showResponseStyleDialog = false
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = style, color = textColor, fontSize = 14.sp)
                            if (isSelected) {
                                Icon(imageVector = Icons.Default.Check, contentDescription = "Selected", tint = accentBlue, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showResponseStyleDialog = false }) {
                    Text("Cancel", color = subTextColor)
                }
            }
        )
    }

    // Image Style Dialog
    if (showImageStyleDialog) {
        val styles = listOf("Photorealistic", "Digital Art", "Anime / Manga", "Cinematic", "Cyberpunk", "Minimalist")
        AlertDialog(
            onDismissRequest = { showImageStyleDialog = false },
            containerColor = cardBg,
            title = { Text("Image Generation Style", color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    styles.forEach { style ->
                        val isSelected = securePreferences.imageGenStyle == style
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) selectedRowBg else Color.Transparent)
                                .clickable {
                                    securePreferences.imageGenStyle = style
                                    showImageStyleDialog = false
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = style, color = textColor, fontSize = 14.sp)
                            if (isSelected) {
                                Icon(imageVector = Icons.Default.Check, contentDescription = "Selected", tint = accentBlue, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showImageStyleDialog = false }) {
                    Text("Cancel", color = subTextColor)
                }
            }
        )
    }

    // Shared Chats Dialog
    if (showSharedChatsDialog) {
        val sharedChats by viewModel.activeSharedChats.collectAsState()
        AlertDialog(
            onDismissRequest = { showSharedChatsDialog = false },
            containerColor = cardBg,
            title = { Text("Shared Conversations", color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                if (sharedChats.isEmpty()) {
                    Text("No conversation links currently shared.", color = subTextColor, fontSize = 13.sp)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sharedChats.forEach { sc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(selectedRowBg)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = sc.title, color = textColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(text = "Shared link • Active", color = subTextColor, fontSize = 11.sp)
                                }
                                TextButton(onClick = {
                                    viewModel.revokeSharedChat(sc.shareId)
                                    Toast.makeText(context, "Link revoked", Toast.LENGTH_SHORT).show()
                                }) {
                                    Text("Revoke", color = Color(0xFFEF4444), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSharedChatsDialog = false }) {
                    Text("Close", color = accentBlue)
                }
            }
        )
    }

    // Logout Dialog
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = cardBg,
            title = { Text("Log Out", color = textColor) },
            text = { Text("Are you sure you want to log out?", color = subTextColor) },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    viewModel.logout()
                    onNavigateToAuth()
                }) {
                    Text("Log Out", color = Color(0xFFEF4444))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = subTextColor)
                }
            }
        )
    }

    // Clear Data Dialog
    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            containerColor = cardBg,
            title = { Text("Clear All History", color = textColor) },
            text = { Text("This will permanently delete all stored local conversations. Continue?", color = subTextColor) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearChat()
                    showClearDataDialog = false
                    Toast.makeText(context, "History cleared", Toast.LENGTH_SHORT).show()
                }) {
                    Text("Clear All", color = Color(0xFFEF4444))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text("Cancel", color = subTextColor)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionContainer(
    title: String,
    cardBg: Color,
    cardBorder: Color,
    content: @Composable () -> Unit
) {
    val isDark = LocalPikaaColors.current.isDark
    val subTextColor = if (isDark) Color(0xFF8E8EA0) else Color(0xFF64748B)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            color = subTextColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    val palette = LocalPikaaColors.current
    val textColor = palette.textPrimary
    val subTextColor = palette.textSecondary
    val iconColor = palette.textDim

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = VdpaiRoyalBlue,
                modifier = Modifier.size(20.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = title,
                    color = textColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = subTextColor,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open",
            tint = iconColor,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SettingsSwitchRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalPikaaColors.current
    val textColor = palette.textPrimary
    val subTextColor = palette.textSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = VdpaiRoyalBlue,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    color = textColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = subTextColor,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = VdpaiRoyalBlue
            )
        )
    }
}

@Composable
private fun SettingsDivider(borderColor: Color) {
    HorizontalDivider(
        color = borderColor,
        thickness = 1.dp,
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}
