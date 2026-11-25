package com.example.ui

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SecurePreferences
import com.example.ui.components.GlassThemeToggle
import com.example.ui.components.HumeiraFloatingDock
import com.example.ui.components.WaterDropIconButton
import com.example.ui.theme.*

@Composable
fun ProfileScreen(
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAuth: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToDashboard: () -> Unit = onNavigateBack,
    onNavigateToChat: () -> Unit = onNavigateBack,
    onNavigateToHistory: () -> Unit = {},
    onNavigateToPlugins: () -> Unit = {},
    onNavigateToApiKeys: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val userProfile by viewModel.userProfile.collectAsState()
    val messageCount by viewModel.messageCount.collectAsState()
    val currentLang by viewModel.conversationLanguage.collectAsState()
    val currentTheme by viewModel.appTheme.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showEditDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }

    // Edit form states
    var editName by remember(userProfile.name) { mutableStateOf(userProfile.name) }
    var editUsername by remember(userProfile.username) { mutableStateOf(userProfile.username) }
    var editEmail by remember(userProfile.email) { mutableStateOf(userProfile.email) }
    var editPhone by remember(userProfile.phone) { mutableStateOf(userProfile.phone) }
    var editSalutation by remember(userProfile.salutation) { mutableStateOf(userProfile.salutation) }
    var editAge by remember(userProfile.age) { mutableStateOf(if (userProfile.age > 0) userProfile.age.toString() else "") }
    var editGender by remember(userProfile.gender) { mutableStateOf(userProfile.gender) }

    // Change password form states
    var currentPasswordInput by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }
    var confirmNewPasswordInput by remember { mutableStateOf("") }
    var passwordChangeError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .ambientGlassBackground()
            .statusBarsPadding()
            .imePadding(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            HumeiraFloatingDock(
                activeTab = "profile",
                onDashboardClick = onNavigateToDashboard,
                onChatClick = onNavigateToChat,
                onToolsClick = onNavigateToPlugins,
                onHistoryClick = onNavigateToHistory,
                onSettingsClick = onNavigateToSettings,
                onProfileClick = {}
            )
        },
        topBar = {
            // VDPAI Elevated Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .futuristicPurpleGlass(
                        shape = RoundedCornerShape(22.dp),
                        borderWidth = 1.dp,
                        glowAccent = HumeiraPurpleNeon
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(HumeiraPurpleLight.copy(alpha = 0.14f))
                                .border(1.dp, HumeiraPurpleBorder, CircleShape)
                                .clickable(onClick = onNavigateBack)
                                .testTag("profile_back_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = HumeiraPurpleNeon,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = "Profile",
                                color = HumeiraPrimaryText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Account & Preferences",
                                color = HumeiraTextDim,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    // Quick Edit Profile Icon in Glass Button
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(HumeiraPurpleLight.copy(alpha = 0.18f))
                            .border(1.dp, HumeiraPurpleBorder, CircleShape)
                            .clickable { showEditDialog = true }
                            .testTag("btn_open_edit_profile"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Profile",
                            tint = HumeiraPurpleNeon,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Card: Avatar & User Identity in Purple Glass
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .futuristicPurpleGlass(
                        shape = RoundedCornerShape(22.dp),
                        borderWidth = 1.2.dp,
                        glowAccent = HumeiraPurpleNeon
                    )
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Futuristic Purple Glass Avatar Circle with User Initials
                    val initials = userProfile.name.split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .map { it.first().uppercase() }
                        .joinToString("")
                        .ifBlank { "H" }

                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(VdpaiRoyalBlue, VdpaiRoyalBlueDeep)
                                )
                            )
                            .border(1.5.dp, VdpaiRoyalBlue, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            color = HumeiraButtonText,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = userProfile.name,
                        color = HumeiraPrimaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    if (userProfile.username.isNotBlank()) {
                        Text(
                            text = "@${userProfile.username}",
                            color = HumeiraPurpleNeon,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(HumeiraPurpleLight.copy(alpha = 0.15f))
                                .border(0.8.dp, HumeiraPurpleBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Salutation: ${userProfile.salutation}",
                                color = HumeiraPurpleNeon,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(HumeiraOnlineGreen.copy(alpha = 0.15f))
                                .border(0.8.dp, HumeiraOnlineGreen.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Verified Member",
                                color = HumeiraOnlineGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Contact & Account Details Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .futuristicPurpleGlass(
                        shape = RoundedCornerShape(20.dp),
                        borderWidth = 1.dp,
                        glowAccent = HumeiraPurpleNeon
                    )
                    .padding(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "ACCOUNT CREDENTIALS",
                        color = HumeiraPurpleNeon,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    ProfileInfoRow(
                        icon = Icons.Default.Email,
                        label = "Email Address",
                        value = userProfile.email
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    val countryObj = com.example.data.CountryHelper.findByDialCode(userProfile.countryCode) ?: com.example.data.CountryHelper.DEFAULT_COUNTRY
                    val formattedPhoneDisplay = "${countryObj.flagEmoji} ${userProfile.countryCode} ${userProfile.phone}"

                    ProfileInfoRow(
                        icon = Icons.Default.Phone,
                        label = "Mobile Number (Verified)",
                        value = formattedPhoneDisplay
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ProfileInfoRow(
                        icon = Icons.Default.Person,
                        label = "Gender",
                        value = userProfile.gender.ifBlank { "Not specified" }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ProfileInfoRow(
                        icon = Icons.Default.Info,
                        label = "Age",
                        value = if (userProfile.age > 0) "${userProfile.age} years" else "Not specified"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ProfileInfoRow(
                        icon = Icons.Default.Star,
                        label = "Addressing Title",
                        value = userProfile.salutation.ifBlank { "Neutral (No Title)" }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ProfileInfoRow(
                        icon = Icons.Default.MilitaryTech,
                        label = "Member Since",
                        value = userProfile.memberSince
                    )
                }
            }

            // Stats & AI Ecosystem Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .futuristicPurpleGlass(
                        shape = RoundedCornerShape(20.dp),
                        borderWidth = 1.dp,
                        glowAccent = HumeiraPurpleNeon
                    )
                    .padding(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "AI ECOSYSTEM & PREFERENCES",
                        color = HumeiraPurpleNeon,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Total Messages
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(HumeiraPurpleGlassBg)
                                .border(1.dp, HumeiraPurpleBorder, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Column {
                                Icon(
                                    imageVector = Icons.Default.ChatBubbleOutline,
                                    contentDescription = "Messages",
                                    tint = HumeiraPurpleNeon,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "$messageCount",
                                    color = HumeiraPrimaryText,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Messages Exchanged",
                                    color = HumeiraTextDim,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        // Active AI Provider
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(HumeiraPurpleGlassBg)
                                .border(1.dp, HumeiraPurpleBorder, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Column {
                                Icon(
                                    imageVector = Icons.Default.Psychology,
                                    contentDescription = "Provider",
                                    tint = HumeiraPurpleNeon,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = viewModel.securePreferences.activeProvider.uppercase(),
                                    color = HumeiraPrimaryText,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Active AI Engine",
                                    color = HumeiraTextDim,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Active Language Pill
                    val langItem = SecurePreferences.SUPPORTED_WORLD_LANGUAGES.find { it.code == currentLang }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(HumeiraPurpleGlassBg)
                            .border(1.dp, HumeiraPurpleBorder, RoundedCornerShape(14.dp))
                            .clickable { showLanguageDialog = true }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = langItem?.flag ?: "🌐", fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Language: ${langItem?.displayName ?: "Banglish"} (${langItem?.nativeName ?: ""})",
                                    color = HumeiraPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Tap to switch world language",
                                    color = HumeiraTextDim,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Language",
                            tint = HumeiraPurpleNeon,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Active Theme Pill
                    val themeTitle = if (currentTheme == SecurePreferences.THEME_LIGHT) "Light Theme" else "Dark Theme"
                    val themeIcon = if (currentTheme == SecurePreferences.THEME_LIGHT) Icons.Default.LightMode else Icons.Default.DarkMode

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(HumeiraPurpleGlassBg)
                            .border(1.dp, HumeiraPurpleBorder, RoundedCornerShape(14.dp))
                            .clickable { showThemeDialog = true }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = themeIcon,
                                contentDescription = themeTitle,
                                tint = HumeiraPurpleNeon,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Theme: $themeTitle",
                                    color = HumeiraPrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Tap to switch Light / Dark / System Default",
                                    color = PikaaTextDim,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Theme",
                            tint = PikaaCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Account Actions
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .futuristicPurpleGlass(
                        shape = RoundedCornerShape(20.dp),
                        borderWidth = 1.dp,
                        glowAccent = HumeiraPurpleNeon
                    )
                    .padding(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ACCOUNT ACTIONS",
                        color = VdpaiAccentText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    // Quick Shortcut: Add / Manage API Keys
                    val savedKeysCount = viewModel.securePreferences.getConfiguredKeysCount()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(HumeiraPurpleGlassBg)
                            .border(1.dp, HumeiraPurpleBorder, RoundedCornerShape(14.dp))
                            .clickable(onClick = onNavigateToApiKeys)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("profile_action_api_keys"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = "Add API Keys",
                                    tint = VdpaiAccentText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Add & Manage API Keys",
                                        color = HumeiraPrimaryText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (savedKeysCount > 0) {
                                            "$savedKeysCount key${if (savedKeysCount == 1) "" else "s"} saved privately on device"
                                        } else {
                                            "Groq, OpenAI, Gemini, Claude, ElevenLabs & Custom"
                                        },
                                        color = HumeiraTextDim,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                        }
                    }

                    // Edit Profile Button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(HumeiraPurpleGlassBg)
                            .border(1.dp, HumeiraPurpleBorder, RoundedCornerShape(14.dp))
                            .clickable { showEditDialog = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("profile_action_edit"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Profile",
                                tint = HumeiraPurpleNeon,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Edit Profile Information",
                                color = HumeiraPrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Change Password Button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(HumeiraPurpleGlassBg)
                            .border(1.dp, HumeiraPurpleBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                currentPasswordInput = ""
                                newPasswordInput = ""
                                confirmNewPasswordInput = ""
                                passwordChangeError = null
                                showChangePasswordDialog = true
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("profile_action_change_password"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Change Password",
                                tint = HumeiraPurpleNeon,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Change Account Password",
                                color = HumeiraPrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Switch Account
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(HumeiraPurpleGlassBg)
                            .border(1.dp, HumeiraPurpleBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                viewModel.logout()
                                onNavigateToAuth()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("profile_action_switch"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.SwitchAccount,
                                contentDescription = "Switch Account",
                                tint = HumeiraPurpleNeon,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Switch Account / Login with another ID",
                                color = HumeiraPrimaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Log Out
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x25FF5252))
                            .border(1.dp, Color(0x60FF5252), RoundedCornerShape(14.dp))
                            .clickable {
                                viewModel.logout()
                                onNavigateToAuth()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("profile_action_logout"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Logout",
                                tint = Color(0xFFFF6E6E),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Log Out of VDPAI",
                                color = Color(0xFFEF4444),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }

    // Edit Profile Dialog (Modern Purple Glass styling)
    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = HumeiraCardDark,
            title = {
                Text(
                    text = "Edit Profile Information",
                    color = HumeiraPrimaryText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        colors = profileDialogTextFieldColors()
                    )

                    OutlinedTextField(
                        value = editUsername,
                        onValueChange = { editUsername = it },
                        label = { Text("Username") },
                        placeholder = { Text("e.g. john_doe") },
                        singleLine = true,
                        colors = profileDialogTextFieldColors()
                    )

                    OutlinedTextField(
                        value = editEmail,
                        onValueChange = { editEmail = it },
                        label = { Text("Email Address") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = profileDialogTextFieldColors()
                    )

                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it },
                        label = { Text("Mobile Number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        colors = profileDialogTextFieldColors()
                    )

                    OutlinedTextField(
                        value = editAge,
                        onValueChange = { if (it.length <= 3 && it.all { c -> c.isDigit() }) editAge = it },
                        label = { Text("Age (Years)") },
                        placeholder = { Text("e.g. 25") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = profileDialogTextFieldColors()
                    )

                    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Text(
                            text = "Gender",
                            color = HumeiraPurpleNeon,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Male", "Female", "Prefer not to say").forEach { g ->
                                val isSelected = editGender.equals(g, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) VdpaiRoyalBlue
                                            else VdpaiInsetSurface
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) VdpaiRoyalBlue else HumeiraPurpleBorder,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            editGender = g
                                            when (g.lowercase()) {
                                                "male" -> editSalutation = "Sir"
                                                "female" -> editSalutation = "Miss"
                                                "prefer not to say" -> editSalutation = ""
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (g == "Prefer not to say") "Neutral" else g,
                                        color = if (isSelected) Color.White else HumeiraPrimaryText,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editSalutation,
                        onValueChange = { editSalutation = it },
                        label = { Text("Preferred Title / Salutation") },
                        placeholder = { Text("e.g. Sir, Miss, Dr. or leave blank") },
                        singleLine = true,
                        colors = profileDialogTextFieldColors()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsedAge = editAge.toIntOrNull() ?: userProfile.age
                        viewModel.updateProfile(
                            name = editName,
                            email = editEmail,
                            phone = editPhone,
                            salutation = editSalutation,
                            username = editUsername,
                            age = parsedAge,
                            gender = editGender
                        )
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdpaiRoyalBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text("Save Changes", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel", color = PikaaTextDim)
                }
            }
        )
    }

    // Change Password Dialog
    if (showChangePasswordDialog) {
        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            containerColor = HumeiraCardDark,
            title = {
                Text(
                    text = "Change Password",
                    color = HumeiraPrimaryText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (passwordChangeError != null) {
                        Text(
                            text = passwordChangeError ?: "",
                            color = Color(0xFFFF5252),
                            fontSize = 12.sp
                        )
                    }

                    OutlinedTextField(
                        value = currentPasswordInput,
                        onValueChange = { currentPasswordInput = it },
                        label = { Text("Current Password") },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        colors = profileDialogTextFieldColors()
                    )

                    OutlinedTextField(
                        value = newPasswordInput,
                        onValueChange = { newPasswordInput = it },
                        label = { Text("New Password (min 6 chars)") },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        colors = profileDialogTextFieldColors()
                    )

                    OutlinedTextField(
                        value = confirmNewPasswordInput,
                        onValueChange = { confirmNewPasswordInput = it },
                        label = { Text("Confirm New Password") },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        colors = profileDialogTextFieldColors()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (currentPasswordInput.isBlank()) {
                            passwordChangeError = "Current password cannot be empty"
                            return@Button
                        }
                        if (newPasswordInput.length < 6) {
                            passwordChangeError = "New password must be at least 6 characters"
                            return@Button
                        }
                        if (newPasswordInput != confirmNewPasswordInput) {
                            passwordChangeError = "Passwords do not match"
                            return@Button
                        }
                        val result = viewModel.changePassword(currentPasswordInput, newPasswordInput)
                        if (result.isSuccess) {
                            showChangePasswordDialog = false
                            passwordChangeError = null
                        } else {
                            passwordChangeError = result.exceptionOrNull()?.message ?: "Failed to change password"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdpaiRoyalBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text("Update Password", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) {
                    Text("Cancel", color = PikaaTextDim)
                }
            }
        )
    }

    // World Language Selector Dialog
    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = HumeiraCardDark,
            title = {
                Text(
                    text = "Select World Language",
                    color = HumeiraPrimaryText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SecurePreferences.SUPPORTED_WORLD_LANGUAGES.forEach { lang ->
                        val isSelected = lang.code == currentLang
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .waterGlassButton(
                                    shape = RoundedCornerShape(12.dp),
                                    accentColor = PikaaCyan,
                                    isSelected = isSelected
                                )
                                .clickable {
                                    viewModel.setConversationLanguage(lang.code)
                                    showLanguageDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(text = lang.flag, fontSize = 18.sp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = lang.displayName,
                                            color = if (isSelected) PikaaCyan else PikaaTextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                        Text(
                                            text = lang.nativeName,
                                            color = PikaaTextDim,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = PikaaCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text("Close", color = PikaaCyan)
                }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = HumeiraCardDark,
            title = {
                Text(
                    text = "Choose App Theme",
                    color = HumeiraPurpleNeon,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlassThemeToggle(
                        currentTheme = currentTheme,
                        onThemeSelected = { mode ->
                            viewModel.setAppTheme(mode)
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Done", color = PikaaCyan, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun ProfileInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(HumeiraPurpleLight.copy(alpha = 0.16f))
                .border(0.8.dp, HumeiraPurpleBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = HumeiraPurpleNeon,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column {
            Text(
                text = label,
                color = HumeiraTextDim,
                fontSize = 10.sp
            )
            Text(
                text = value,
                color = HumeiraPrimaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun profileDialogTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = HumeiraPurpleNeon,
    unfocusedBorderColor = HumeiraPurpleBorder,
    focusedLabelColor = HumeiraPurpleNeon,
    unfocusedLabelColor = HumeiraTextDim,
    cursorColor = HumeiraPurpleNeon,
    focusedTextColor = HumeiraInputText,
    unfocusedTextColor = HumeiraInputText
)
