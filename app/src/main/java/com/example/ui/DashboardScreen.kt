package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.HaniyaDrawerContent
import com.example.ui.components.HumeiraFloatingDock
import com.example.ui.components.PikaaHeader
import com.example.ui.theme.LocalPikaaColors
import com.example.ui.theme.VdpaiDisplayFont
import com.example.ui.theme.VdpaiRoyalBlue
import kotlinx.coroutines.launch

private enum class VdpaiHomeCategory(val label: String) {
    TOOLS("Tools"),
    AI("AI"),
    UTILITY("Utility"),
    MORE("More")
}

private data class VdpaiToolCardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val prompt: String? = null,
    val specialRoute: String? = null
)

/**
 * Premium VDPAI Tools Home Screen
 * Matches the reference middle screen:
 * - Top Bar: [←] [3D Robot] VDPAI • Online [🔊] [↻]
 * - Segmented Pill Category Tabs: Tools | AI | Utility | More
 * - Elevated Ice-White Action Cards with Circular Blue Icon Badges & Chevrons
 * - Info Hint Pill Banner
 * - 5-Tab Bottom Navigation Bar: Home | Chat | Tasks | Control | Profile
 */
@Composable
fun DashboardScreen(
    viewModel: ChatViewModel,
    onNavigateToChat: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToPlugins: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onStartNewChat: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onLaunchPlugin: (String) -> Unit,
    onNavigateToMemory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val userProfile by viewModel.userProfile.collectAsState()
    val conversations by viewModel.conversations.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val currentConversationId by viewModel.currentConversationId.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var selectedCategory by remember { mutableStateOf(VdpaiHomeCategory.TOOLS) }
    var isVoiceMuted by remember { mutableStateOf(!viewModel.securePreferences.isVoiceOutputEnabled) }

    val colors = LocalPikaaColors.current

    val toolsByCategory = remember {
        mapOf(
            VdpaiHomeCategory.TOOLS to listOf(
                VdpaiToolCardItem(
                    id = "explain",
                    title = "Explain",
                    subtitle = "Explain quantum physics",
                    icon = Icons.Default.Science,
                    prompt = "Explain quantum physics in simple, clear terms with an everyday analogy."
                ),
                VdpaiToolCardItem(
                    id = "write",
                    title = "Write",
                    subtitle = "Write a tweet about AI",
                    icon = Icons.Default.Create,
                    prompt = "Write an engaging, punchy tweet about how AI is transforming everyday productivity."
                ),
                VdpaiToolCardItem(
                    id = "translate",
                    title = "Translate",
                    subtitle = "Translate to Bengali",
                    icon = Icons.Default.Translate,
                    prompt = "Translate the following into natural, fluent Bengali: Hello! How can I help you achieve your goals today?"
                ),
                VdpaiToolCardItem(
                    id = "brainstorm",
                    title = "Brainstorm",
                    subtitle = "Get creative ideas",
                    icon = Icons.Default.Lightbulb,
                    prompt = "Brainstorm 5 creative, high-impact project ideas for an AI productivity app."
                ),
                VdpaiToolCardItem(
                    id = "summarize",
                    title = "Summarize",
                    subtitle = "Summarize long text",
                    icon = Icons.Default.Description,
                    prompt = "Summarize the key concepts of artificial intelligence and machine learning in 5 concise bullet points."
                ),
                VdpaiToolCardItem(
                    id = "generate_image",
                    title = "Generate Image",
                    subtitle = "Create an image",
                    icon = Icons.Default.Image,
                    prompt = "Generate image of a futuristic minimalist white and royal blue smart workspace at sunrise"
                )
            ),
            VdpaiHomeCategory.AI to listOf(
                VdpaiToolCardItem(
                    id = "code_copilot",
                    title = "Code Assistant",
                    subtitle = "Write, refactor & debug code",
                    icon = Icons.Default.Code,
                    prompt = "Help me write clean, idiomatic code and explain best practices. What language should we start with?"
                ),
                VdpaiToolCardItem(
                    id = "deep_research",
                    title = "Deep Research",
                    subtitle = "Analyze complex topics deeply",
                    icon = Icons.Default.Search,
                    prompt = "Provide a structured deep-dive overview of the latest breakthroughs in generative AI."
                ),
                VdpaiToolCardItem(
                    id = "study_tutor",
                    title = "Study Tutor",
                    subtitle = "Step-by-step concept coaching",
                    icon = Icons.Default.School,
                    prompt = "Act as my personal tutor and teach me a topic step by step with quick quiz questions."
                ),
                VdpaiToolCardItem(
                    id = "email_writer",
                    title = "Email Writer",
                    subtitle = "Draft clear professional emails",
                    icon = Icons.Default.Email,
                    prompt = "Draft a polite, concise follow-up email after a client project kickoff meeting."
                ),
                VdpaiToolCardItem(
                    id = "interview_coach",
                    title = "Interview Coach",
                    subtitle = "Practice technical & career Q&A",
                    icon = Icons.Default.WorkOutline,
                    prompt = "Run a mock interview with me and give constructive feedback after each answer."
                )
            ),
            VdpaiHomeCategory.UTILITY to listOf(
                VdpaiToolCardItem(
                    id = "grammar_check",
                    title = "Grammar Polish",
                    subtitle = "Improve tone, clarity & grammar",
                    icon = Icons.Default.Spellcheck,
                    prompt = "I will share a paragraph—please proofread it for grammar, tone, and clarity."
                ),
                VdpaiToolCardItem(
                    id = "daily_planner",
                    title = "Daily Planner",
                    subtitle = "Organize today's top priorities",
                    icon = Icons.Default.CalendarToday,
                    prompt = "Help me structure a productive daily schedule with focused deep-work blocks and breaks."
                ),
                VdpaiToolCardItem(
                    id = "math_solver",
                    title = "Math Solver",
                    subtitle = "Solve equations step by step",
                    icon = Icons.Default.Functions,
                    prompt = "Show me step-by-step how to solve quadratic equations with a clear worked example."
                ),
                VdpaiToolCardItem(
                    id = "quick_recipes",
                    title = "Quick Recipes",
                    subtitle = "Fast meal ideas from ingredients",
                    icon = Icons.Default.Restaurant,
                    prompt = "Suggest 3 healthy, delicious 20-minute dinner ideas with simple ingredients."
                ),
                VdpaiToolCardItem(
                    id = "smart_ideas",
                    title = "Decision Helper",
                    subtitle = "Compare pros & cons objectively",
                    icon = Icons.Default.AutoAwesome,
                    prompt = "Help me weigh the pros and cons of an important decision using a clear structured matrix."
                )
            ),
            VdpaiHomeCategory.MORE to listOf(
                VdpaiToolCardItem(
                    id = "voice_chat",
                    title = "Voice Chat",
                    subtitle = "Talk directly with VDPAI",
                    icon = Icons.Default.Mic,
                    specialRoute = "voice_chat"
                ),
                VdpaiToolCardItem(
                    id = "ai_plugins",
                    title = "AI Extensions Hub",
                    subtitle = "Explore all interactive plugins",
                    icon = Icons.Default.Extension,
                    specialRoute = "plugins"
                ),
                VdpaiToolCardItem(
                    id = "memory_hub",
                    title = "Neural Memory",
                    subtitle = "Manage saved preferences & context",
                    icon = Icons.Default.Memory,
                    specialRoute = "memory"
                ),
                VdpaiToolCardItem(
                    id = "chat_history",
                    title = "Saved Conversations",
                    subtitle = "Resume or search past sessions",
                    icon = Icons.Default.History,
                    specialRoute = "history"
                ),
                VdpaiToolCardItem(
                    id = "ai_models",
                    title = "AI Engine & Control",
                    subtitle = "Switch models, voice & theme",
                    icon = Icons.Default.Psychology,
                    specialRoute = "settings"
                )
            )
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color.Transparent,
                drawerContentColor = Color.Unspecified
            ) {
                HaniyaDrawerContent(
                    conversations = conversations,
                    activeConversationId = currentConversationId,
                    userName = userProfile.name,
                    userEmail = userProfile.email,
                    onNewChat = {
                        onStartNewChat()
                    },
                    onSelectConversation = { id ->
                        onSelectConversation(id)
                    },
                    onDeleteConversation = { id ->
                        viewModel.deleteConversation(id)
                    },
                    onNavigateToPlugins = onNavigateToPlugins,
                    onNavigateToHistory = onNavigateToHistory,
                    onNavigateToMemory = onNavigateToMemory,
                    onNavigateToSettings = onNavigateToSettings,
                    onNavigateToProfile = onNavigateToProfile,
                    onCloseDrawer = {
                        coroutineScope.launch { drawerState.close() }
                    }
                )
            }
        }
    ) {
        Scaffold(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(colors.background, colors.backgroundSecondary)
                    )
                )
                .statusBarsPadding(),
            containerColor = Color.Transparent,
            topBar = {
                PikaaHeader(
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    activeModelName = viewModel.securePreferences.getDisplayModelName(),
                    isVoiceMuted = isVoiceMuted,
                    showBackArrow = false,
                    onToggleVoiceMute = {
                        val nextMuted = !isVoiceMuted
                        isVoiceMuted = nextMuted
                        viewModel.securePreferences.isVoiceOutputEnabled = !nextMuted
                        if (nextMuted) viewModel.stopSpeaking()
                    },
                    onStopSpeaking = { viewModel.stopSpeaking() },
                    onClearChat = { viewModel.clearChat() },
                    onOpenSettings = onNavigateToSettings,
                    onOpenProfile = onNavigateToProfile,
                    onOpenPlugins = onNavigateToPlugins,
                    onOpenHistory = onNavigateToHistory,
                    onNewChat = onStartNewChat,
                    onOpenDashboard = {
                        coroutineScope.launch { drawerState.open() }
                    },
                    onOpenDrawer = {
                        coroutineScope.launch { drawerState.open() }
                    }
                )
            },
            bottomBar = {
                HumeiraFloatingDock(
                    activeTab = "home",
                    onDashboardClick = {},
                    onChatClick = onNavigateToChat,
                    onToolsClick = onNavigateToPlugins,
                    onHistoryClick = onNavigateToHistory,
                    onSettingsClick = onNavigateToSettings,
                    onProfileClick = onNavigateToProfile
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // Segmented Category Pill Track: Tools | AI | Utility | More
                VdpaiCategorySegmentedBar(
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Elevated Tool Cards List
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "home_tools_list",
                    modifier = Modifier.weight(1f)
                ) { category ->
                    val itemsList = toolsByCategory[category].orEmpty()
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_tools_lazy_column"),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(itemsList, key = { it.id }) { tool ->
                            VdpaiToolCard(
                                item = tool,
                                onClick = {
                                    when (tool.specialRoute) {
                                        "voice_chat" -> {
                                            onNavigateToChat()
                                            viewModel.startListening()
                                        }
                                        "plugins" -> onNavigateToPlugins()
                                        "memory" -> onNavigateToMemory()
                                        "history" -> onNavigateToHistory()
                                        "settings" -> onNavigateToSettings()
                                        else -> {
                                            val p = tool.prompt.orEmpty()
                                            if (p.isNotBlank()) {
                                                onLaunchPlugin(p)
                                            } else {
                                                onNavigateToChat()
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        // Bottom Info Pill Banner
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            VdpaiInfoHintBanner(
                                onClick = onNavigateToChat
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VdpaiCategorySegmentedBar(
    selectedCategory: VdpaiHomeCategory,
    onSelectCategory: (VdpaiHomeCategory) -> Unit
) {
    val colors = LocalPikaaColors.current
    val trackBg = if (colors.isDark) Color(0xFF131D36) else Color(0xFFEDF3FC)
    val trackShape = RoundedCornerShape(26.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(trackBg)
            .border(1.dp, colors.border, trackShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VdpaiHomeCategory.entries.forEach { category ->
            val isSelected = category == selectedCategory
            val pillShape = RoundedCornerShape(22.dp)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .then(
                        if (isSelected) {
                            Modifier.shadow(
                                elevation = 6.dp,
                                shape = pillShape,
                                ambientColor = Color(0x380D6EFD),
                                spotColor = Color(0x380D6EFD)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clip(pillShape)
                    .background(if (isSelected) VdpaiRoyalBlue else Color.Transparent)
                    .clickable { onSelectCategory(category) }
                    .testTag("home_category_${category.label.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = category.label,
                    color = if (isSelected) Color.White else colors.primaryText.copy(alpha = 0.78f),
                    fontFamily = VdpaiDisplayFont,
                    fontSize = 13.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun VdpaiToolCard(
    item: VdpaiToolCardItem,
    onClick: () -> Unit
) {
    val colors = LocalPikaaColors.current
    val cardShape = RoundedCornerShape(22.dp)
    val shadowCol = if (colors.isDark) Color(0x33000000) else Color(0x1A0D6EFD)
    val iconCircleBg = if (colors.isDark) Color(0xFF1C2C52) else Color(0xFFEAF2FF)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 4.dp else 10.dp,
                shape = cardShape,
                ambientColor = shadowCol,
                spotColor = shadowCol
            )
            .clip(cardShape)
            .background(colors.card)
            .border(1.dp, colors.border, cardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("home_tool_${item.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Soft Blue Circular Icon Container
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(iconCircleBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = VdpaiRoyalBlue,
                modifier = Modifier.size(23.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = colors.primaryText,
                fontFamily = VdpaiDisplayFont,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.subtitle,
                color = colors.secondaryText,
                fontSize = 13.sp,
                maxLines = 1
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open ${item.title}",
            tint = colors.primaryText.copy(alpha = 0.7f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun VdpaiInfoHintBanner(
    onClick: () -> Unit
) {
    val colors = LocalPikaaColors.current
    val bannerBg = if (colors.isDark) Color(0xFF141F3A) else Color(0xFFEDF4FF)
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bannerBg)
            .border(1.dp, colors.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = "Tip",
            tint = VdpaiRoyalBlue,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Tap any tool to get started\nor ask anything in chat.",
            color = colors.primaryText.copy(alpha = 0.85f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 18.sp
        )
    }
}
