package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.ChatMessageEntity
import com.example.ui.components.CommandInputBar
import com.example.ui.components.HaniyaDrawerContent
import com.example.ui.components.HumeiraFloatingDock
import com.example.ui.components.MessageItem
import com.example.ui.components.PikaaHeader
import com.example.ui.components.VdpaiRobotAvatar
import com.example.ui.theme.LocalPikaaColors
import com.example.ui.theme.VdpaiDisplayFont
import com.example.ui.theme.VdpaiRoyalBlue
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToProfile: () -> Unit = {},
    onNavigateToPlugins: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = {},
    onNavigateToMemory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val messages by viewModel.messages.collectAsState()
    val conversations by viewModel.conversations.collectAsState()
    val currentConversationId by viewModel.currentConversationId.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val isThinking by viewModel.isThinking.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val currentlySpeakingId by viewModel.currentlySpeakingMessageId.collectAsState()
    val inputText by viewModel.inputText.collectAsState()
    val attachedImageUri by viewModel.attachedImageUri.collectAsState()
    val attachedAttachments by viewModel.attachedAttachments.collectAsState()
    val statusNotice by viewModel.statusNotice.collectAsState()
    val currentLanguage by viewModel.conversationLanguage.collectAsState()

    var isVoiceMuted by remember { mutableStateOf(!viewModel.securePreferences.isVoiceOutputEnabled) }
    val isImeVisible = WindowInsets.isImeVisible

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.startListening()
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Microphone permission is required for voice control.")
            }
        }
    }

    androidx.activity.compose.BackHandler {
        if (drawerState.isOpen) {
            coroutineScope.launch { drawerState.close() }
        } else {
            onNavigateToDashboard()
        }
    }

    LaunchedEffect(statusNotice) {
        statusNotice?.let { notice ->
            snackbarHostState.showSnackbar(notice)
            viewModel.dismissNotice()
        }
    }

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty() && viewModel.securePreferences.autoScroll) {
            try {
                listState.animateScrollToItem(messages.size - 1)
            } catch (_: Exception) {}
        }
    }

    val colors = LocalPikaaColors.current
    val showTimestamps = viewModel.securePreferences.showTimestamps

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
                        viewModel.prepareFreshChat(showNotice = true)
                    },
                    onSelectConversation = { id ->
                        viewModel.selectConversation(id)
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
                .statusBarsPadding()
                .imePadding(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                PikaaHeader(
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    currentLanguage = currentLanguage,
                    activeModelName = viewModel.securePreferences.getDisplayModelName(),
                    isVoiceMuted = isVoiceMuted,
                    showBackArrow = true,
                    onToggleVoiceMute = {
                        val nextMuted = !isVoiceMuted
                        isVoiceMuted = nextMuted
                        viewModel.securePreferences.isVoiceOutputEnabled = !nextMuted
                        if (nextMuted) viewModel.stopSpeaking()
                    },
                    onToggleLanguage = onNavigateToSettings,
                    onStopSpeaking = { viewModel.stopSpeaking() },
                    onClearChat = { viewModel.clearChat() },
                    onOpenSettings = onNavigateToSettings,
                    onOpenProfile = onNavigateToProfile,
                    onOpenPlugins = onNavigateToPlugins,
                    onOpenHistory = onNavigateToHistory,
                    onNewChat = { viewModel.prepareFreshChat(showNotice = true) },
                    onOpenDashboard = onNavigateToDashboard,
                    onOpenDrawer = { onNavigateToDashboard() },
                    onShareChat = { viewModel.shareCurrentChat(context) }
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Transparent)
                        .then(if (isImeVisible) Modifier.navigationBarsPadding() else Modifier)
                ) {
                    CommandInputBar(
                        text = inputText,
                        onTextChanged = { viewModel.onInputTextChanged(it) },
                        onSend = { viewModel.sendCurrentInput() },
                        isListening = isListening,
                        isThinking = isThinking,
                        onStopGeneration = { viewModel.stopGeneration() },
                        attachments = attachedAttachments,
                        onAttachImages = { uris ->
                            viewModel.attachImages(uris.map { it.toString() })
                        },
                        onAttachFiles = { uris ->
                            viewModel.attachFiles(uris)
                        },
                        onRemoveAttachment = { id ->
                            viewModel.removeAttachment(id)
                        },
                        onRetryAttachment = { id ->
                            viewModel.retryAttachment(id)
                        },
                        onPreviewImage = { item ->
                            viewModel.openAttachmentPreview(item)
                        },
                        placeholder = "Write your message...",
                        attachedImageUri = attachedImageUri,
                        onAttachImage = { uri ->
                            viewModel.attachImage(uri.toString())
                        },
                        onRemoveAttachedImage = {
                            viewModel.removeAttachedImage()
                        },
                        onMicClick = {
                            if (isListening) {
                                viewModel.stopListening()
                            } else {
                                val permissionCheck = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                )
                                if (permissionCheck == PackageManager.PERMISSION_GRANTED) {
                                    viewModel.startListening()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                    )

                    AnimatedVisibility(visible = !isImeVisible) {
                        HumeiraFloatingDock(
                            activeTab = "chat",
                            onDashboardClick = onNavigateToDashboard,
                            onChatClick = {},
                            onToolsClick = onNavigateToPlugins,
                            onHistoryClick = onNavigateToHistory,
                            onSettingsClick = onNavigateToSettings,
                            onProfileClick = onNavigateToProfile
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (messages.isEmpty()) {
                    CleanEmptyChatState(
                        onSuggestionClick = { prompt ->
                            viewModel.sendMessage(prompt)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val lastMessage = messages.lastOrNull()
                    val showFollowUp = !isThinking && lastMessage != null && lastMessage.sender != ChatMessageEntity.SENDER_USER

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("chat_messages_list"),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 14.dp)
                    ) {
                        val lastId = lastMessage?.id
                        items(messages, key = { it.id }) { msg ->
                            MessageItem(
                                message = msg,
                                onReplayAudio = { text -> viewModel.toggleSpeakMessage(msg.id, text) },
                                onRegenerate = { viewModel.regenerateLastResponse() },
                                onDeleteMessage = { id -> viewModel.deleteMessage(id) },
                                isLatest = (msg.id == lastId),
                                isSpeakingThisMessage = (currentlySpeakingId == msg.id && isSpeaking),
                                showTimestamps = showTimestamps
                            )
                        }

                        if (showFollowUp) {
                            item(key = "follow_up_chips") {
                                FollowUpSuggestionsRow(
                                    suggestions = listOf(
                                        "So explain to me more",
                                        "Give me an example",
                                        "Summarize in 3 points"
                                    ),
                                    onChipClick = { prompt ->
                                        viewModel.sendMessage(prompt)
                                    }
                                )
                            }
                        }

                        if (isThinking) {
                            item {
                                CleanThinkingIndicator(
                                    onStopGeneration = { viewModel.stopGeneration() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowUpSuggestionsRow(
    suggestions: List<String>,
    onChipClick: (String) -> Unit
) {
    val colors = LocalPikaaColors.current
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
    ) {
        items(suggestions) { label ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.pillBg)
                    .clickable { onChipClick(label) }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("follow_up_chip_${label.take(10).lowercase().replace(" ", "_")}")
            ) {
                Text(
                    text = label,
                    color = colors.pillText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun CleanEmptyChatState(
    onSuggestionClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPikaaColors.current
    val sampleSuggestions = listOf(
        "Hello VDPAI, how are you today?",
        "What is the best programming language?",
        "Explain quantum physics simply",
        "Help me brainstorm creative project ideas"
    )

    Column(
        modifier = modifier
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        VdpaiRobotAvatar(size = 76.dp)

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "VDPAI",
            color = colors.primaryText,
            fontFamily = VdpaiDisplayFont,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "How can I help you today?",
            color = colors.secondaryText,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            sampleSuggestions.forEach { suggestion ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .clickable { onSuggestionClick(suggestion) }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = suggestion,
                        color = colors.primaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun CleanThinkingIndicator(
    onStopGeneration: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPikaaColors.current

    Row(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        VdpaiRobotAvatar(size = 30.dp)

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(colors.bubblePikaa)
                .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                color = VdpaiRoyalBlue,
                strokeWidth = 2.dp
            )

            Text(
                text = "VDPAI is thinking...",
                color = colors.secondaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.width(4.dp))

            Text(
                text = "Stop",
                color = Color(0xFFEF4444),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onStopGeneration)
            )
        }
    }
}
