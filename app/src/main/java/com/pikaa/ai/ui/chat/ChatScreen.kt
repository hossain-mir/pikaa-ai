package com.pikaa.ai.ui.chat

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.data.vision.ImageVisionProcessor
import com.pikaa.ai.data.voice.VoiceAssistantManager
import com.pikaa.ai.domain.model.ChatMessage
import com.pikaa.ai.domain.model.CustomApiConfig
import com.pikaa.ai.domain.model.DeepResearchProgress
import com.pikaa.ai.domain.model.MessageRole
import com.pikaa.ai.domain.model.MessageStatus
import com.pikaa.ai.domain.model.PendingMemoryProposal
import com.pikaa.ai.domain.model.PromptLibraryItem
import com.pikaa.ai.domain.model.RetrievedMemoryContext
import com.pikaa.ai.domain.model.SuggestedPrompt
import com.pikaa.ai.domain.model.VoiceAssistantPhase
import com.pikaa.ai.domain.model.WebSearchResult
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.LocalAccessibilityConfig
import com.pikaa.ai.ui.components.MarkdownMessageContent
import com.pikaa.ai.ui.components.PikaaPrismEmblem
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleLiveStatus
import com.pikaa.ai.ui.components.composerKeyboardShortcuts
import com.pikaa.ai.ui.settings.MemoryEditorDialog
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PendingVoiceAction {
    DICTATE_TO_COMPOSER,
    HANDS_FREE_OVERLAY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit,
    onStartNewChat: () -> Unit,
    onOpenImageStudio: () -> Unit = {},
    onOpenApiSettings: () -> Unit = {},
    onOpenMultiModelCompare: () -> Unit = {},
    onOpenPromptStudio: () -> Unit = {},
    onOpenWorkspace: () -> Unit = {},
    onOpenMemoryHub: () -> Unit = {},
    openVoiceOnLaunch: Boolean = false,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val copiedMessage = stringResource(R.string.chat_copied_snackbar)
    val copiedCodeMessage = stringResource(R.string.chat_code_copied_snackbar)
    val exportedMessage = stringResource(R.string.chat_exported_snackbar)
    val micPermissionDeniedMessage = stringResource(R.string.voice_permission_denied_snackbar)
    val cameraPermissionDeniedMessage = stringResource(R.string.vision_camera_permission_denied_snackbar)
    val ocrSuccessMessage = stringResource(R.string.vision_ocr_extracted_snackbar)

    val voiceManager = remember { VoiceAssistantManager(context) }
    DisposableEffect(Unit) {
        onDispose {
            voiceManager.release()
        }
    }

    val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
    val isSpeaking by voiceManager.isSpeaking.collectAsStateWithLifecycle()
    val isVoicePaused by voiceManager.isPaused.collectAsStateWithLifecycle()
    val audioLevel by voiceManager.audioLevel.collectAsStateWithLifecycle()
    val partialTranscript by voiceManager.partialTranscript.collectAsStateWithLifecycle()
    val voiceError by voiceManager.voiceError.collectAsStateWithLifecycle()
    val availableSystemVoices by voiceManager.availableVoices.collectAsStateWithLifecycle()
    val vadStatus by voiceManager.vadStatus.collectAsStateWithLifecycle()
    val speechProgress by voiceManager.speechProgress.collectAsStateWithLifecycle()
    val hasReplayableAudio by voiceManager.hasReplayableAudio.collectAsStateWithLifecycle()

    var showHandsFreeOverlay by remember { mutableStateOf(false) }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var activeStreamingSpeechMessageId by remember { mutableStateOf<String?>(null) }
    var shouldStreamSpeakGeneration by remember { mutableStateOf(false) }
    var pendingVoiceAction by remember { mutableStateOf(PendingVoiceAction.DICTATE_TO_COMPOSER) }

    var showRenameDialog by rememberSaveable { mutableStateOf(false) }
    var renameInput by rememberSaveable { mutableStateOf("") }

    var editingUserMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editMessageInput by rememberSaveable { mutableStateOf("") }

    var showPromptLibrarySheet by rememberSaveable { mutableStateOf(false) }
    var showVisionStudioSheet by rememberSaveable { mutableStateOf(false) }
    var editingMemoryProposal by remember { mutableStateOf<PendingMemoryProposal?>(null) }
    var pendingExportContent by remember { mutableStateOf("") }

    val availableVoicesForActiveLanguage = remember(
        availableSystemVoices,
        uiState.preferences.voiceInputLanguage
    ) {
        voiceManager.voicesForLanguage(uiState.preferences.voiceInputLanguage)
    }

    fun speakTextWithPreferences(
        text: String,
        messageId: String? = null,
        onPlaybackCompleted: (() -> Unit)? = null
    ) {
        val prefs = uiState.preferences
        speakingMessageId = messageId
        voiceManager.speak(
            rawMarkdownText = text,
            language = prefs.voiceInputLanguage,
            voicePreset = prefs.ttsVoicePreset,
            speechRate = prefs.ttsSpeechRate,
            selectedVoiceName = prefs.selectedTtsVoiceName,
            onCompleted = {
                if (speakingMessageId == messageId) {
                    speakingMessageId = null
                }
                onPlaybackCompleted?.invoke()
            }
        )
    }

    fun startHandsFreeListeningTurn() {
        voiceManager.refreshCapabilities()
        voiceManager.startListening(
            language = uiState.preferences.voiceInputLanguage,
            onFinalResult = { spokenQuery ->
                val prefsSnapshot = uiState.preferences
                val useStreamingPlayback = prefsSnapshot.streamingVoicePlaybackEnabled
                shouldStreamSpeakGeneration = useStreamingPlayback
                viewModel.sendVoiceQuery(
                    spokenText = spokenQuery,
                    onResponseCompleted = { aiReply ->
                        if (!useStreamingPlayback && (showHandsFreeOverlay || prefsSnapshot.autoSpeakResponses)) {
                            speakTextWithPreferences(
                                text = aiReply,
                                onPlaybackCompleted = {
                                    if (showHandsFreeOverlay && uiState.preferences.continuousVoiceConversation) {
                                        coroutineScope.launch {
                                            delay(350L)
                                            if (
                                                showHandsFreeOverlay &&
                                                !voiceManager.isListening.value &&
                                                !voiceManager.isSpeaking.value &&
                                                !voiceManager.isPaused.value &&
                                                !viewModel.uiState.value.isGenerating
                                            ) {
                                                startHandsFreeListeningTurn()
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                )
            }
        )
    }

    fun startComposerDictation() {
        voiceManager.startListening(
            language = uiState.preferences.voiceInputLanguage,
            onFinalResult = { recognized ->
                val existing = uiState.composerText.trim()
                val combined = if (existing.isEmpty()) recognized else "$existing $recognized"
                viewModel.onComposerTextChanged(combined)
            }
        )
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (pendingVoiceAction) {
                PendingVoiceAction.HANDS_FREE_OVERLAY -> {
                    showHandsFreeOverlay = true
                    startHandsFreeListeningTurn()
                }
                PendingVoiceAction.DICTATE_TO_COMPOSER -> {
                    startComposerDictation()
                }
            }
        } else {
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(micPermissionDeniedMessage)
            }
        }
    }

    fun ensureAudioPermissionAndRun(action: PendingVoiceAction) {
        pendingVoiceAction = action
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            when (action) {
                PendingVoiceAction.HANDS_FREE_OVERLAY -> {
                    showHandsFreeOverlay = true
                    startHandsFreeListeningTurn()
                }
                PendingVoiceAction.DICTATE_TO_COMPOSER -> {
                    if (isListening) {
                        voiceManager.stopListening()
                    } else {
                        startComposerDictation()
                    }
                }
            }
        } else {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    var consumedVoiceLaunch by remember(openVoiceOnLaunch) { mutableStateOf(false) }
    LaunchedEffect(openVoiceOnLaunch) {
        if (openVoiceOnLaunch && !consumedVoiceLaunch) {
            consumedVoiceLaunch = true
            ensureAudioPermissionAndRun(PendingVoiceAction.HANDS_FREE_OVERLAY)
        }
    }

    // Incremental Streaming Response Voice Playback (speaks completed sentences immediately while AI streams)
    val latestAssistantMsg = uiState.messages.lastOrNull { it.role == MessageRole.ASSISTANT }
    LaunchedEffect(
        latestAssistantMsg?.id,
        latestAssistantMsg?.content,
        latestAssistantMsg?.status,
        uiState.isGenerating,
        showHandsFreeOverlay,
        uiState.preferences.autoSpeakResponses,
        uiState.preferences.streamingVoicePlaybackEnabled
    ) {
        val prefs = uiState.preferences
        val shouldSpeakStream = (showHandsFreeOverlay && shouldStreamSpeakGeneration) ||
            (prefs.autoSpeakResponses && prefs.streamingVoicePlaybackEnabled)

        if (uiState.isGenerating && latestAssistantMsg != null && shouldSpeakStream && prefs.streamingVoicePlaybackEnabled) {
            if (activeStreamingSpeechMessageId != latestAssistantMsg.id) {
                activeStreamingSpeechMessageId = latestAssistantMsg.id
                speakingMessageId = latestAssistantMsg.id
                voiceManager.beginStreamingSpeech(
                    language = prefs.voiceInputLanguage,
                    voicePreset = prefs.ttsVoicePreset,
                    selectedVoiceName = prefs.selectedTtsVoiceName,
                    speechRate = prefs.ttsSpeechRate,
                    onCompleted = {
                        if (speakingMessageId == latestAssistantMsg.id) {
                            speakingMessageId = null
                        }
                        if (showHandsFreeOverlay && uiState.preferences.continuousVoiceConversation) {
                            coroutineScope.launch {
                                delay(350L)
                                if (
                                    showHandsFreeOverlay &&
                                    !voiceManager.isListening.value &&
                                    !voiceManager.isSpeaking.value &&
                                    !voiceManager.isPaused.value &&
                                    !viewModel.uiState.value.isGenerating
                                ) {
                                    startHandsFreeListeningTurn()
                                }
                            }
                        }
                    }
                )
            }
            if (latestAssistantMsg.content.isNotBlank()) {
                voiceManager.updateStreamingText(latestAssistantMsg.content)
            }
        } else if (!uiState.isGenerating && activeStreamingSpeechMessageId != null) {
            val completedMsg = uiState.messages.firstOrNull { it.id == activeStreamingSpeechMessageId }
            voiceManager.completeStreamingInput(completedMsg?.content.orEmpty())
            activeStreamingSpeechMessageId = null
            shouldStreamSpeakGeneration = false
        }
    }

    // Hardware-AEC Voice Activity Detection (VAD) for natural speech barge-in while AI speaks
    LaunchedEffect(
        showHandsFreeOverlay,
        isSpeaking,
        isVoicePaused,
        uiState.preferences.vadEnabled,
        uiState.preferences.vadBargeInEnabled,
        uiState.preferences.vadSensitivity,
        vadStatus.hardwareAecAvailable
    ) {
        val shouldWatchBargeIn = showHandsFreeOverlay &&
            isSpeaking &&
            !isVoicePaused &&
            uiState.preferences.vadEnabled &&
            uiState.preferences.vadBargeInEnabled &&
            vadStatus.hardwareAecAvailable

        if (shouldWatchBargeIn) {
            voiceManager.startBargeInWatchIfSupported(
                enabled = true,
                sensitivity = uiState.preferences.vadSensitivity
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                speakingMessageId = null
                activeStreamingSpeechMessageId = null
                shouldStreamSpeakGeneration = false
                startHandsFreeListeningTurn()
            }
        } else {
            voiceManager.stopBargeInWatch()
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val encoded = ImageVisionProcessor.uriToBase64Jpeg(context, uri)
                if (!encoded.isNullOrBlank()) {
                    viewModel.onAttachImageBase64(encoded)
                }
            }
        }
    }

    // Camera capture preview + runtime CAMERA permission
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val encoded = ImageVisionProcessor.bitmapToBase64Jpeg(bitmap)
            viewModel.onAttachImageBase64(encoded)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraCaptureLauncher.launch(null)
        } else {
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(cameraPermissionDeniedMessage)
            }
        }
    }

    fun launchCameraCapture() {
        val hasCamPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCamPerm) {
            cameraCaptureLauncher.launch(null)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null && pendingExportContent.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(pendingExportContent.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(exportedMessage)
                }
            }
        }
    }

    fun shareTranscript(asMarkdown: Boolean) {
        val transcript = viewModel.buildConversationTranscript(asMarkdown = asMarkdown)
        if (transcript.isBlank()) return
        val title = uiState.conversation?.title ?: "Novexa Chat"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = if (asMarkdown) "text/markdown" else "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, transcript)
        }
        context.startActivity(Intent.createChooser(sendIntent, title))
    }

    fun exportTranscriptToFile(asMarkdown: Boolean) {
        val transcript = viewModel.buildConversationTranscript(asMarkdown = asMarkdown)
        if (transcript.isBlank()) return
        pendingExportContent = transcript
        val rawTitle = (uiState.conversation?.title ?: "novexa_chat")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "novexa_chat" }
        val ext = if (asMarkdown) "md" else "txt"
        exportDocumentLauncher.launch("$rawTitle.$ext")
    }

    // Smart auto-scroll
    var autoScrollEnabled by remember { mutableStateOf(true) }
    val isAtBottom by remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            if (totalItems == 0) {
                true
            } else {
                !listState.canScrollForward
            }
        }
    }

    LaunchedEffect(listState.isScrollInProgress, isAtBottom) {
        if (listState.isScrollInProgress && !isAtBottom) {
            autoScrollEnabled = false
        } else if (isAtBottom) {
            autoScrollEnabled = true
        }
    }

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty() && autoScrollEnabled) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val lastMessageLength = uiState.messages.lastOrNull()?.content?.length ?: 0
    LaunchedEffect(lastMessageLength, uiState.isGenerating) {
        if (uiState.messages.isNotEmpty() && uiState.isGenerating && autoScrollEnabled) {
            val lastIndex = uiState.messages.lastIndex
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull { it.index == lastIndex }
            if (lastVisible != null) {
                val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).coerceAtLeast(1)
                val safeOffset = (lastVisible.size - viewportHeight).coerceAtLeast(0)
                listState.scrollToItem(index = lastIndex, scrollOffset = safeOffset)
            } else {
                listState.scrollToItem(index = lastIndex, scrollOffset = 0)
            }
        }
    }

    fun copyToClipboard(text: String, feedbackText: String = copiedMessage) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Novexa", text))
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(feedbackText)
        }
    }

    val showScrollToBottom by remember(uiState.messages.size) {
        derivedStateOf { uiState.messages.isNotEmpty() && !isAtBottom }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
            // Top Glass Header with Model/API Switcher, Voice Mode, Share / Export Menu & New Chat
            ChatTopBar(
                title = uiState.conversation?.title ?: stringResource(R.string.chat_untitled),
                responseStyleLabel = "${uiState.preferences.persona.displayName} · ${uiState.preferences.responseStyle.displayName}",
                providerLabel = uiState.providerDisplayName,
                savedApiConfigs = uiState.savedApiConfigs,
                activeApiConfigId = uiState.activeApiConfig?.id,
                hasMessages = uiState.messages.isNotEmpty(),
                isVoiceActive = showHandsFreeOverlay || isSpeaking,
                onBack = onNavigateBack,
                onRenameClick = {
                    renameInput = uiState.conversation?.title.orEmpty()
                    showRenameDialog = true
                },
                onSelectApiConfig = { configId ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.selectApiConfig(configId)
                    val targetName = if (configId == null) {
                        context.getString(R.string.api_provider_builtin_name)
                    } else {
                        uiState.savedApiConfigs.firstOrNull { it.id == configId }?.shortDisplayLabel
                            ?: context.getString(R.string.api_provider_builtin_name)
                    }
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.api_switched_snackbar, targetName)
                        )
                    }
                },
                onManageApiSettings = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenApiSettings()
                },
                onOpenMultiModelCompare = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenMultiModelCompare()
                },
                onOpenVoiceAssistant = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ensureAudioPermissionAndRun(PendingVoiceAction.HANDS_FREE_OVERLAY)
                },
                onShareChat = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    shareTranscript(asMarkdown = false)
                },
                onExportMarkdown = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    exportTranscriptToFile(asMarkdown = true)
                },
                onExportText = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    exportTranscriptToFile(asMarkdown = false)
                },
                onNewChatClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    voiceManager.stopSpeaking()
                    onStartNewChat()
                }
            )

            // Non-intrusive Offline / Network Error Banner
            val showBanner = uiState.isOffline || uiState.networkErrorBanner != null
            AnimatedVisibility(
                visible = showBanner,
                enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
            ) {
                NetworkStatusBanner(
                    isOffline = uiState.isOffline,
                    errorMessage = uiState.networkErrorBanner,
                    canRetry = uiState.retryableMessageId != null && !uiState.isGenerating,
                    onRetry = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        autoScrollEnabled = true
                        viewModel.retryLastFailed()
                    },
                    onDismiss = viewModel::dismissErrorBanner,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Message Feed or Empty Chat State
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (uiState.messages.isEmpty()) {
                    ChatEmptyState(
                        starterPrompts = uiState.starterPrompts,
                        onSelectStarter = { starter ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            autoScrollEnabled = true
                            viewModel.sendStarterPrompt(starter.promptText)
                        },
                        onOpenPromptLibrary = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showPromptLibrarySheet = true
                        },
                        onOpenVisionStudio = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showVisionStudioSheet = true
                        },
                        onOpenVoiceAssistant = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            ensureAudioPermissionAndRun(PendingVoiceAction.HANDS_FREE_OVERLAY)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("chat_message_list"),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val latestAssistantMessageId = uiState.messages
                            .lastOrNull { it.role == MessageRole.ASSISTANT && it.status == MessageStatus.SENT }
                            ?.id
                        items(uiState.messages, key = { it.id }) { message ->
                            when (message.role) {
                                MessageRole.USER -> UserMessageBubble(
                                    message = message,
                                    markdownEnabled = uiState.preferences.markdownEnabled,
                                    showTimestamp = uiState.preferences.showTimestamps,
                                    canEdit = !uiState.isGenerating,
                                    onCopy = { copyToClipboard(message.content) },
                                    onEdit = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        editingUserMessage = message
                                        editMessageInput = message.content
                                    },
                                    modifier = Modifier.animateItem()
                                )

                                MessageRole.ASSISTANT -> AssistantResponseBubble(
                                    message = message,
                                    webSources = uiState.messageSources[message.id].orEmpty(),
                                    researchProgress = uiState.researchProgressByMessage[message.id],
                                    recalledMemory = uiState.recalledMemoryByMessage[message.id],
                                    followUpSuggestions = if (message.id == latestAssistantMessageId) {
                                        uiState.followUpSuggestions[message.id].orEmpty()
                                    } else {
                                        emptyList()
                                    },
                                    markdownEnabled = uiState.preferences.markdownEnabled,
                                    showTimestamp = uiState.preferences.showTimestamps,
                                    isAnyGenerating = uiState.isGenerating,
                                    isSpeakingThisMessage = isSpeaking && speakingMessageId == message.id,
                                    onCopy = { copyToClipboard(message.content) },
                                    onCopyCode = { code -> copyToClipboard(code, copiedCodeMessage) },
                                    onToggleSpeak = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (isSpeaking && speakingMessageId == message.id) {
                                            voiceManager.stopSpeaking()
                                            speakingMessageId = null
                                        } else {
                                            speakTextWithPreferences(message.content, messageId = message.id)
                                        }
                                    },
                                    onRegenerate = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        autoScrollEnabled = true
                                        viewModel.regenerateResponse(message.id)
                                    },
                                    onStop = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.stopGeneration()
                                    },
                                    onToggleResearchExpanded = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.toggleResearchCardExpanded(message.id)
                                    },
                                    onSelectFollowUp = { followUp ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        autoScrollEnabled = true
                                        viewModel.sendFollowUpQuestion(
                                            question = followUp,
                                            onResponseCompleted = { reply ->
                                                if (uiState.preferences.autoSpeakResponses && !uiState.preferences.streamingVoicePlaybackEnabled) {
                                                    speakTextWithPreferences(reply)
                                                }
                                            }
                                        )
                                    },
                                    onSaveToWorkspace = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.saveMessageToWorkspace(message.content) { savedTitle ->
                                            coroutineScope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = context.getString(R.string.chat_saved_to_workspace_snackbar, savedTitle),
                                                    actionLabel = context.getString(R.string.chat_open_workspace_action)
                                                )
                                                if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                                    onOpenWorkspace()
                                                }
                                            }
                                        }
                                    },
                                    onOpenMemoryHub = onOpenMemoryHub,
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                }

                // Floating Liquid Glass "Scroll to bottom" button
                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollToBottom,
                    enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.85f),
                    exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.85f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp)
                ) {
                    ScrollToBottomGlassButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            autoScrollEnabled = true
                            coroutineScope.launch {
                                if (uiState.messages.isNotEmpty()) {
                                    listState.animateScrollToItem(uiState.messages.lastIndex)
                                }
                            }
                        }
                    )
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Attached Image Preview Bar (Vision Q&A, ML Kit OCR, and Image Editing)
            val attachedBase64 = uiState.attachedImageBase64
            AnimatedVisibility(
                visible = !attachedBase64.isNullOrBlank(),
                enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
            ) {
                if (!attachedBase64.isNullOrBlank()) {
                    AttachedImagePreviewBar(
                        imageBase64 = attachedBase64,
                        isExtractingOcr = uiState.isExtractingOcr,
                        onRemove = viewModel::onRemoveAttachedImage,
                        onExtractOcr = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.extractOcrFromAttachedImage(
                                onOcrCompleted = {
                                    coroutineScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        snackbarHostState.showSnackbar(ocrSuccessMessage)
                                    }
                                },
                                onOcrFailed = { msg ->
                                    coroutineScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            )
                        },
                        onApplyVisionPreset = { preset ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.applyVisionPreset(preset)
                        },
                        onOpenImageEditStudio = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showVisionStudioSheet = true
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            // Android Assistant Action Execution Feedback Banner
            val lastAssistantAction = uiState.lastAssistantAction
            AnimatedVisibility(
                visible = lastAssistantAction != null,
                enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
            ) {
                if (lastAssistantAction != null) {
                    AssistantActionFeedbackBanner(
                        result = lastAssistantAction,
                        onDismiss = viewModel::dismissAssistantAction,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            // User-Approved Long-Term AI Memory Proposal Card
            val pendingMemoryProposal = uiState.pendingMemoryProposal
            AnimatedVisibility(
                visible = pendingMemoryProposal != null,
                enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
            ) {
                if (pendingMemoryProposal != null) {
                    PendingMemoryApprovalBanner(
                        proposal = pendingMemoryProposal,
                        onApprove = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.approvePendingMemoryProposal()
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar("Saved to AI Memory Vault.")
                            }
                        },
                        onEdit = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            editingMemoryProposal = pendingMemoryProposal
                        },
                        onCycleImportance = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.cyclePendingMemoryProposalImportance()
                        },
                        onDismiss = {
                            viewModel.dismissPendingMemoryProposal()
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            // Web Search, Deep Research, Active Personal Memory Indicator & Assistant Quick Chips
            ChatFeatureToggleStrip(
                webSearchEnabled = uiState.webSearchEnabled,
                isSearchingWeb = uiState.isSearchingWeb,
                deepResearchEnabled = uiState.deepResearchEnabled,
                isDeepResearching = uiState.isDeepResearching,
                memoryEnabled = uiState.preferences.memoryEnabled,
                memoryCount = uiState.memoryFactsCount,
                onToggleWebSearch = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.toggleWebSearch()
                },
                onToggleDeepResearch = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.toggleDeepResearch()
                },
                onOpenMemoryHub = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenMemoryHub()
                },
                onInsertAssistantSample = { command ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onComposerTextChanged(command)
                    viewModel.executeAssistantActionOrSend(
                        context = context,
                        onResponseCompleted = { reply ->
                            if (uiState.preferences.autoSpeakResponses && !uiState.preferences.streamingVoicePlaybackEnabled) {
                                speakTextWithPreferences(reply)
                            }
                        }
                    )
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )

            // Bottom Glass Composer with Prompt Library, Vision/Camera Studio, Voice Mic & Send
            ChatComposerBar(
                text = uiState.composerText,
                hasAttachedImage = !uiState.attachedImageBase64.isNullOrBlank(),
                isGenerating = uiState.isGenerating,
                isListeningVoice = isListening && !showHandsFreeOverlay,
                partialVoiceText = if (!showHandsFreeOverlay) partialTranscript else "",
                sendOnEnter = uiState.preferences.sendOnEnter,
                onTextChange = viewModel::onComposerTextChanged,
                onOpenPromptLibrary = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showPromptLibrarySheet = true
                },
                onOpenVisionStudio = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showVisionStudioSheet = true
                },
                onVoiceDictateClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ensureAudioPermissionAndRun(PendingVoiceAction.DICTATE_TO_COMPOSER)
                },
                onSend = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    autoScrollEnabled = true
                    viewModel.executeAssistantActionOrSend(
                        context = context,
                        onResponseCompleted = { reply ->
                            if (uiState.preferences.autoSpeakResponses && !uiState.preferences.streamingVoicePlaybackEnabled) {
                                speakTextWithPreferences(reply)
                            }
                        }
                    )
                },
                onStop = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.stopGeneration()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        // Full-Screen Liquid Glass Hands-free Voice Conversation Overlay
        AnimatedVisibility(
            visible = showHandsFreeOverlay,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180))
        ) {
            BackHandler {
                voiceManager.stopBargeInWatch()
                voiceManager.cancelListening()
                voiceManager.stopSpeaking()
                activeStreamingSpeechMessageId = null
                shouldStreamSpeakGeneration = false
                speakingMessageId = null
                showHandsFreeOverlay = false
            }

            val voicePhase = when {
                isVoicePaused -> VoiceAssistantPhase.PAUSED
                isSpeaking -> VoiceAssistantPhase.SPEAKING
                uiState.isGenerating -> VoiceAssistantPhase.THINKING
                isListening -> VoiceAssistantPhase.LISTENING
                voiceError != null -> VoiceAssistantPhase.ERROR
                else -> VoiceAssistantPhase.IDLE
            }
            val latestAiReply = uiState.messages
                .lastOrNull { it.role == MessageRole.ASSISTANT }
                ?.content
                .orEmpty()

            HandsFreeVoiceConversationOverlay(
                phase = voicePhase,
                selectedLanguage = uiState.preferences.voiceInputLanguage,
                selectedVoicePreset = uiState.preferences.ttsVoicePreset,
                selectedSystemVoiceName = uiState.preferences.selectedTtsVoiceName,
                availableVoicesForLanguage = availableVoicesForActiveLanguage,
                speechRate = uiState.preferences.ttsSpeechRate,
                continuousConversation = uiState.preferences.continuousVoiceConversation,
                streamingPlaybackEnabled = uiState.preferences.streamingVoicePlaybackEnabled,
                vadBargeInEnabled = uiState.preferences.vadBargeInEnabled,
                vadStatus = vadStatus,
                speechProgress = speechProgress,
                hasReplayableAudio = hasReplayableAudio,
                audioLevel = audioLevel,
                partialTranscript = partialTranscript,
                latestAssistantText = latestAiReply,
                errorMessage = voiceError,
                onSelectLanguage = { newLang ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.setVoiceInputLanguage(newLang)
                    viewModel.setSelectedTtsVoiceName("")
                    if (isListening) {
                        voiceManager.cancelListening()
                    }
                },
                onSelectVoicePreset = { preset ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.setTtsVoicePreset(preset)
                },
                onSelectSystemVoiceName = { voiceName ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.setSelectedTtsVoiceName(voiceName)
                },
                onPreviewVoice = { lang, preset, sysVoice ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    voiceManager.previewVoice(
                        language = lang,
                        voicePreset = preset,
                        selectedVoiceName = sysVoice,
                        speechRate = uiState.preferences.ttsSpeechRate
                    )
                },
                onChangeSpeechRate = { newRate ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.setTtsSpeechRate(newRate)
                    voiceManager.setLiveSpeechRate(newRate)
                },
                onToggleContinuousConversation = { enabled ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.setContinuousVoiceConversation(enabled)
                },
                onToggleStreamingPlayback = { enabled ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.setStreamingVoicePlaybackEnabled(enabled)
                },
                onToggleVadBargeIn = { enabled ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.setVadBargeInEnabled(enabled)
                },
                onPauseSpeaking = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    voiceManager.pauseSpeaking()
                },
                onResumeSpeaking = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    voiceManager.resumeSpeaking()
                },
                onSkipChunk = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    voiceManager.skipToNextChunk()
                },
                onReplayLast = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    voiceManager.replayLast(
                        language = uiState.preferences.voiceInputLanguage,
                        voicePreset = uiState.preferences.ttsVoicePreset,
                        selectedVoiceName = uiState.preferences.selectedTtsVoiceName,
                        speechRate = uiState.preferences.ttsSpeechRate
                    )
                },
                onOrbTapped = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    when (voicePhase) {
                        VoiceAssistantPhase.SPEAKING, VoiceAssistantPhase.PAUSED -> {
                            // Tap to interrupt AI while speaking/paused and immediately listen
                            voiceManager.stopSpeaking()
                            activeStreamingSpeechMessageId = null
                            shouldStreamSpeakGeneration = false
                            speakingMessageId = null
                            startHandsFreeListeningTurn()
                        }
                        VoiceAssistantPhase.THINKING -> {
                            shouldStreamSpeakGeneration = false
                            activeStreamingSpeechMessageId = null
                            viewModel.stopGeneration()
                            voiceManager.stopSpeaking()
                        }
                        VoiceAssistantPhase.LISTENING -> {
                            voiceManager.stopListening()
                        }
                        VoiceAssistantPhase.IDLE, VoiceAssistantPhase.ERROR -> {
                            voiceManager.clearVoiceError()
                            startHandsFreeListeningTurn()
                        }
                    }
                },
                onClose = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    voiceManager.stopBargeInWatch()
                    voiceManager.cancelListening()
                    voiceManager.stopSpeaking()
                    activeStreamingSpeechMessageId = null
                    shouldStreamSpeakGeneration = false
                    speakingMessageId = null
                    showHandsFreeOverlay = false
                }
            )
        }
    }

    val proposalToEdit = editingMemoryProposal
    if (proposalToEdit != null) {
        MemoryEditorDialog(
            dialogTitle = stringResource(R.string.chat_memory_proposal_title),
            initialContent = proposalToEdit.content,
            initialCategory = proposalToEdit.category,
            initialImportance = proposalToEdit.importance,
            initialTags = proposalToEdit.tags,
            onDismiss = { editingMemoryProposal = null },
            onSave = { content, category, importance, tags ->
                viewModel.approvePendingMemoryProposal(
                    customContent = content,
                    customCategory = category,
                    customImportance = importance,
                    customTags = tags
                )
                editingMemoryProposal = null
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Edited and saved to AI Memory Vault.")
                }
            }
        )
    }

    if (showPromptLibrarySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPromptLibrarySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            PromptLibraryBottomSheetContent(
                items = uiState.promptLibrary,
                onSelectPrompt = { item ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.applyPromptTemplate(item)
                    showPromptLibrarySheet = false
                },
                onOpenPromptStudio = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showPromptLibrarySheet = false
                    onOpenPromptStudio()
                }
            )
        }
    }

    if (showVisionStudioSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showVisionStudioSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            VisionAndImageStudioSheetContent(
                hasAttachedImage = !uiState.attachedImageBase64.isNullOrBlank(),
                onPickPhoto = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showVisionStudioSheet = false
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onTakeCameraPhoto = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showVisionStudioSheet = false
                    launchCameraCapture()
                },
                onSubmitImageGeneration = { prompt, editAttached ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showVisionStudioSheet = false
                    autoScrollEnabled = true
                    viewModel.submitImageGenerationPrompt(
                        prompt = prompt,
                        editAttachedImage = editAttached
                    )
                },
                onOpenFullImageStudio = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showVisionStudioSheet = false
                    onOpenImageStudio()
                }
            )
        }
    }

    editingUserMessage?.let { targetMsg ->
        AlertDialog(
            onDismissRequest = { editingUserMessage = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.chat_edit_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                OutlinedTextField(
                    value = editMessageInput,
                    onValueChange = { editMessageInput = it },
                    label = { Text(stringResource(R.string.chat_edit_dialog_label)) },
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_edit_message_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        autoScrollEnabled = true
                        viewModel.editUserMessage(targetMsg.id, editMessageInput)
                        editingUserMessage = null
                    },
                    enabled = editMessageInput.isNotBlank(),
                    modifier = Modifier.testTag("chat_edit_message_save_button")
                ) {
                    Text(stringResource(R.string.chat_edit_save_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingUserMessage = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.history_rename_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { if (it.length <= 64) renameInput = it },
                    label = { Text(stringResource(R.string.history_rename_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_rename_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameCurrentConversation(renameInput)
                        showRenameDialog = false
                    },
                    enabled = renameInput.isNotBlank(),
                    modifier = Modifier.testTag("chat_rename_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun PromptLibraryBottomSheetContent(
    items: List<PromptLibraryItem>,
    onSelectPrompt: (PromptLibraryItem) -> Unit,
    onOpenPromptStudio: () -> Unit = {}
) {
    val glass = LocalPikaaGlass.current
    val categories = remember(items) {
        listOf("All") + items.map { it.category }.distinct()
    }
    var selectedCategory by remember { mutableStateOf("All") }
    val filteredItems = remember(items, selectedCategory) {
        if (selectedCategory == "All") items else items.filter { it.category == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
            .testTag("prompt_library_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.chat_prompt_library_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.chat_prompt_library_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
            }
            TextButton(
                onClick = onOpenPromptStudio,
                modifier = Modifier.testTag("chat_open_prompt_studio_button")
            ) {
                Text(
                    text = stringResource(R.string.tools_open_prompt_studio),
                    color = glass.accentCyan
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(categories, key = { it }) { category ->
                val selected = category == selectedCategory
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (selected) glass.accentCyan.copy(alpha = 0.22f) else glass.glassFillBottom
                        )
                        .border(
                            BorderStroke(
                                1.dp,
                                if (selected) glass.accentCyan.copy(alpha = 0.65f) else glass.divider
                            ),
                            RoundedCornerShape(50)
                        )
                        .clickable { selectedCategory = category }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) glass.accentCyan else glass.subtleText
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            filteredItems.forEach { item ->
                LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    onClick = { onSelectPrompt(item) },
                    contentPadding = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prompt_library_item_${item.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(glass.badgePendingBg)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = item.category.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentCyan
                                )
                            }
                        }
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkStatusBanner(
    isOffline: Boolean,
    errorMessage: String?,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val errorColor = MaterialTheme.colorScheme.error
    val bannerTint = if (isOffline) MaterialTheme.colorScheme.secondary else errorColor
    val shape = RoundedCornerShape(16.dp)
    val bannerText = when {
        isOffline -> stringResource(R.string.chat_offline_banner)
        !errorMessage.isNullOrBlank() -> errorMessage
        else -> stringResource(R.string.chat_network_error_banner)
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        bannerTint.copy(alpha = 0.16f),
                        glass.glassStrongFillBottom
                    )
                )
            )
            .border(
                BorderStroke(1.dp, bannerTint.copy(alpha = 0.42f)),
                shape
            )
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            .accessibleLiveStatus(assertive = !isOffline)
            .testTag("chat_network_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isOffline) Icons.Outlined.WifiOff else Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = bannerTint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = bannerText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (canRetry) {
            TextButton(
                onClick = onRetry,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("chat_banner_retry_button")
            ) {
                Text(
                    text = stringResource(R.string.chat_action_retry),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan
                )
            }
        }
        if (!isOffline) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .accessibleFocusRing(CircleShape)
                    .testTag("chat_banner_dismiss_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_dismiss_banner),
                    tint = glass.subtleText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ScrollToBottomGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = CircleShape,
        elevated = true,
        accentBorder = true,
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .testTag("chat_scroll_to_bottom_button")
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.cd_scroll_to_bottom),
                tint = glass.accentCyan,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun ChatTopBar(
    title: String,
    responseStyleLabel: String,
    providerLabel: String,
    savedApiConfigs: List<CustomApiConfig>,
    activeApiConfigId: String?,
    hasMessages: Boolean,
    isVoiceActive: Boolean,
    onBack: () -> Unit,
    onRenameClick: () -> Unit,
    onSelectApiConfig: (String?) -> Unit,
    onManageApiSettings: () -> Unit,
    onOpenMultiModelCompare: () -> Unit,
    onOpenVoiceAssistant: () -> Unit,
    onShareChat: () -> Unit,
    onExportMarkdown: () -> Unit,
    onExportText: () -> Unit,
    onNewChatClick: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    var showShareMenu by remember { mutableStateOf(false) }
    var showModelSwitcherMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LiquidGlassCard(
            shape = CircleShape,
            onClick = onBack,
            modifier = Modifier
                .testTag("chat_back_button")
                .size(48.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .accessibleFocusRing(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onRenameClick)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .accessibleHeading()
                )
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(R.string.cd_rename_chat),
                    tint = glass.subtleText,
                    modifier = Modifier.size(13.dp)
                )
            }

            // One-tap Model & Custom API Provider Switcher Pill
            Box {
                val pillShape = RoundedCornerShape(50)
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(
                            if (activeApiConfigId != null) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                            } else {
                                glass.codeSurface
                            }
                        )
                        .border(
                            BorderStroke(
                                1.dp,
                                if (activeApiConfigId != null) glass.accentCyan.copy(alpha = 0.65f) else glass.glassBorderTopLeft
                            ),
                            pillShape
                        )
                        .accessibleFocusRing(pillShape)
                        .clickable(role = Role.Button) { showModelSwitcherMenu = true }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("chat_model_switcher_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (activeApiConfigId != null) Icons.Outlined.Hub else Icons.Outlined.AutoAwesome,
                        contentDescription = stringResource(R.string.cd_switch_ai_model),
                        tint = glass.accentCyan,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = providerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(14.dp)
                    )
                }

                DropdownMenu(
                    expanded = showModelSwitcherMenu,
                    onDismissRequest = { showModelSwitcherMenu = false },
                    modifier = Modifier.testTag("chat_model_switcher_menu")
                ) {
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = stringResource(R.string.api_provider_builtin_name),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = responseStyleLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.subtleText
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = glass.accentCyan
                            )
                        },
                        trailingIcon = if (activeApiConfigId == null) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = glass.accentCyan
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            showModelSwitcherMenu = false
                            onSelectApiConfig(null)
                        },
                        modifier = Modifier.testTag("chat_switcher_builtin_default")
                    )

                    savedApiConfigs.forEach { cfg ->
                        val isSelected = cfg.id == activeApiConfigId
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = "${cfg.name} (${cfg.providerType.shortChipLabel})",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = cfg.modelId,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.accentCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = if (isSelected) glass.accentCyan else MaterialTheme.colorScheme.secondary
                                )
                            },
                            trailingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = glass.accentCyan
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = {
                                showModelSwitcherMenu = false
                                onSelectApiConfig(cfg.id)
                            },
                            modifier = Modifier.testTag("chat_switcher_option_${cfg.id}")
                        )
                    }

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.chat_model_switcher_compare),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CompareArrows,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        },
                        onClick = {
                            showModelSwitcherMenu = false
                            onOpenMultiModelCompare()
                        },
                        modifier = Modifier.testTag("chat_switcher_compare_models")
                    )

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.chat_model_switcher_manage),
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.accentCyan
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
                                tint = glass.accentCyan
                            )
                        },
                        onClick = {
                            showModelSwitcherMenu = false
                            onManageApiSettings()
                        },
                        modifier = Modifier.testTag("chat_switcher_manage_api_keys")
                    )
                }
            }
        }

        // Hands-free Voice Conversation Orb Button
        LiquidGlassCard(
            shape = CircleShape,
            accentBorder = isVoiceActive,
            onClick = onOpenVoiceAssistant,
            modifier = Modifier
                .testTag("chat_hands_free_voice_button")
                .size(48.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = stringResource(R.string.cd_hands_free_voice),
                    tint = if (isVoiceActive) glass.accentCyan else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (hasMessages) {
            Box {
                LiquidGlassCard(
                    shape = CircleShape,
                    onClick = { showShareMenu = true },
                    modifier = Modifier
                        .testTag("chat_share_export_button")
                        .size(48.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.IosShare,
                            contentDescription = stringResource(R.string.cd_share_chat),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showShareMenu,
                    onDismissRequest = { showShareMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.chat_action_share)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.IosShare,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            showShareMenu = false
                            onShareChat()
                        },
                        modifier = Modifier.testTag("chat_menu_share")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.chat_action_export_md)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            showShareMenu = false
                            onExportMarkdown()
                        },
                        modifier = Modifier.testTag("chat_menu_export_md")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.chat_action_export_txt)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            showShareMenu = false
                            onExportText()
                        },
                        modifier = Modifier.testTag("chat_menu_export_txt")
                    )
                }
            }
        }

        LiquidGlassCard(
            shape = CircleShape,
            onClick = onNewChatClick,
            modifier = Modifier
                .testTag("chat_new_chat_button")
                .size(48.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_new_chat),
                    tint = glass.accentCyan
                )
            }
        }
    }
}

@Composable
private fun ChatEmptyState(
    starterPrompts: List<SuggestedPrompt>,
    onSelectStarter: (SuggestedPrompt) -> Unit,
    onOpenPromptLibrary: () -> Unit,
    onOpenVisionStudio: () -> Unit,
    onOpenVoiceAssistant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(listOf(glass.glassStrongFillTop, glass.glassFillBottom))
                )
                .border(
                    BorderStroke(
                        1.dp,
                        Brush.linearGradient(
                            listOf(
                                glass.accentCyan.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                glass.glassBorderBottomRight
                            )
                        )
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            PikaaPrismEmblem(size = 52.dp)
        }

        Text(
            text = stringResource(R.string.chat_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Text(
            text = stringResource(R.string.chat_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = glass.subtleText,
            textAlign = TextAlign.Center
        )

        // Quick Action Pills: Prompt Library, Vision & Camera, Hands-Free Voice
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(50),
                accentBorder = true,
                onClick = onOpenPromptLibrary,
                contentPadding = 10.dp,
                modifier = Modifier.testTag("chat_empty_prompt_library_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.chat_prompt_library_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            LiquidGlassCard(
                shape = RoundedCornerShape(50),
                accentBorder = true,
                onClick = onOpenVisionStudio,
                contentPadding = 10.dp,
                modifier = Modifier.testTag("chat_empty_vision_studio_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.vision_quick_pill),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            LiquidGlassCard(
                shape = RoundedCornerShape(50),
                accentBorder = true,
                onClick = onOpenVoiceAssistant,
                contentPadding = 10.dp,
                modifier = Modifier.testTag("chat_empty_voice_assistant_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.voice_quick_pill),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (starterPrompts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.chat_empty_starters_label).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentCyan
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                starterPrompts.take(3).forEach { starter ->
                    LiquidGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        onClick = { onSelectStarter(starter) },
                        contentPadding = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_starter_${starter.id}")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = starter.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = starter.promptText.replace("**", "").replace("`", ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserMessageBubble(
    message: ChatMessage,
    markdownEnabled: Boolean,
    showTimestamp: Boolean,
    canEdit: Boolean,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(
        topStart = 22.dp,
        topEnd = 22.dp,
        bottomStart = 22.dp,
        bottomEnd = 6.dp
    )
    val timeLabel = remember(message.timestamp) { formatClockTime(message.timestamp) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(glass.userBubbleStart, glass.userBubbleEnd)
                    )
                )
                .border(
                    BorderStroke(1.dp, glass.glassBorderTopLeft),
                    shape
                )
                .clickable(onClick = onCopy)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!message.attachedImageBase64.isNullOrBlank()) {
                Base64MessageImageCard(imageBase64 = message.attachedImageBase64)
            }
            if (markdownEnabled) {
                MarkdownMessageContent(
                    markdown = message.content,
                    textColor = glass.userBubbleText
                )
            } else {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = glass.userBubbleText
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showTimestamp) {
                Text(
                    text = "${stringResource(R.string.chat_sender_user)} · $timeLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText,
                    modifier = Modifier.padding(end = 2.dp)
                )
            }
            MessageActionChip(
                icon = Icons.Outlined.Edit,
                label = stringResource(R.string.chat_action_edit),
                contentDescription = stringResource(R.string.cd_edit_message),
                enabled = canEdit,
                onClick = onEdit,
                modifier = Modifier.testTag("chat_edit_button_${message.id}")
            )
            MessageActionChip(
                icon = Icons.Outlined.ContentCopy,
                label = stringResource(R.string.chat_action_copy),
                contentDescription = stringResource(R.string.cd_copy_message),
                onClick = onCopy,
                modifier = Modifier.testTag("chat_user_copy_button_${message.id}")
            )
        }
    }
}

@Composable
private fun AssistantResponseBubble(
    message: ChatMessage,
    webSources: List<WebSearchResult>,
    researchProgress: DeepResearchProgress?,
    recalledMemory: RetrievedMemoryContext?,
    followUpSuggestions: List<String>,
    markdownEnabled: Boolean,
    showTimestamp: Boolean,
    isAnyGenerating: Boolean,
    isSpeakingThisMessage: Boolean,
    onCopy: () -> Unit,
    onCopyCode: (String) -> Unit,
    onToggleSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    onStop: () -> Unit,
    onToggleResearchExpanded: () -> Unit,
    onSelectFollowUp: (String) -> Unit,
    onSaveToWorkspace: () -> Unit = {},
    onOpenMemoryHub: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(
        topStart = 6.dp,
        topEnd = 22.dp,
        bottomStart = 22.dp,
        bottomEnd = 22.dp
    )
    val timeLabel = remember(message.timestamp) { formatClockTime(message.timestamp) }
    val isActiveStream = message.status == MessageStatus.GENERATING || message.status == MessageStatus.STREAMING

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(34.dp)
                .clip(CircleShape)
                .background(glass.glassStrongFillTop)
                .border(BorderStroke(1.dp, glass.glassBorderTopLeft), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            PikaaPrismEmblem(size = 22.dp)
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (researchProgress != null) {
                DeepResearchProgressCard(
                    progress = researchProgress,
                    onToggleExpanded = onToggleResearchExpanded
                )
            }

            LiquidGlassCard(
                shape = shape,
                elevated = true,
                accentBorder = isActiveStream || isSpeakingThisMessage,
                contentPadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                when (message.status) {
                    MessageStatus.GENERATING -> {
                        GeneratingIndicatorContent(onStop = onStop)
                    }

                    MessageStatus.STREAMING -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            StreamingLiveBadge()
                            if (markdownEnabled) {
                                MarkdownMessageContent(
                                    markdown = message.content,
                                    textColor = MaterialTheme.colorScheme.onSurface,
                                    onCopyCode = onCopyCode
                                )
                            } else {
                                Text(
                                    text = message.content,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    MessageStatus.STOPPED -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPillBadge(label = stringResource(R.string.chat_action_stop))
                            if (!message.attachedImageBase64.isNullOrBlank()) {
                                Base64MessageImageCard(imageBase64 = message.attachedImageBase64)
                            }
                            if (markdownEnabled) {
                                MarkdownMessageContent(
                                    markdown = message.content.ifBlank { stringResource(R.string.chat_stopped_label) },
                                    textColor = MaterialTheme.colorScheme.onSurface,
                                    onCopyCode = onCopyCode
                                )
                            } else {
                                Text(
                                    text = message.content.ifBlank { stringResource(R.string.chat_stopped_label) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.subtleText
                                )
                            }
                        }
                    }

                    MessageStatus.ERROR -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                StatusPillBadge(
                                    label = stringResource(R.string.chat_error_badge),
                                    bgOverride = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                    textOverride = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                text = message.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    MessageStatus.SENT -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!message.attachedImageBase64.isNullOrBlank()) {
                                Base64MessageImageCard(imageBase64 = message.attachedImageBase64)
                            }
                            if (markdownEnabled) {
                                MarkdownMessageContent(
                                    markdown = message.content,
                                    textColor = MaterialTheme.colorScheme.onSurface,
                                    onCopyCode = onCopyCode
                                )
                            } else {
                                Text(
                                    text = message.content,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (webSources.isNotEmpty()) {
                                WebSourceLinkChipsRow(sources = webSources)
                            }
                            if (recalledMemory != null && recalledMemory.totalRecalledCount > 0) {
                                RecalledMemoryContextPill(
                                    recalled = recalledMemory,
                                    onOpenMemoryHub = onOpenMemoryHub
                                )
                            }
                        }
                    }
                }
            }

            if (!isActiveStream) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MessageActionChip(
                            icon = if (isSpeakingThisMessage) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            label = if (isSpeakingThisMessage) {
                                stringResource(R.string.chat_action_stop_speaking)
                            } else {
                                stringResource(R.string.chat_action_speak)
                            },
                            contentDescription = stringResource(R.string.cd_speak_message),
                            onClick = onToggleSpeak,
                            modifier = Modifier.testTag("chat_speak_button_${message.id}")
                        )
                        MessageActionChip(
                            icon = Icons.Outlined.ContentCopy,
                            label = stringResource(R.string.chat_action_copy),
                            contentDescription = stringResource(R.string.cd_copy_message),
                            onClick = onCopy,
                            modifier = Modifier.testTag("chat_copy_button_${message.id}")
                        )
                        MessageActionChip(
                            icon = Icons.Rounded.Refresh,
                            label = if (message.status == MessageStatus.ERROR) {
                                stringResource(R.string.chat_action_retry)
                            } else {
                                stringResource(R.string.chat_action_regenerate)
                            },
                            contentDescription = stringResource(R.string.cd_regenerate_response),
                            enabled = !isAnyGenerating,
                            onClick = onRegenerate,
                            modifier = Modifier.testTag("chat_regenerate_button_${message.id}")
                        )
                        if (message.status == MessageStatus.SENT && message.content.isNotBlank()) {
                            MessageActionChip(
                                icon = Icons.Outlined.Description,
                                label = stringResource(R.string.chat_action_save_workspace),
                                contentDescription = stringResource(R.string.cd_save_to_workspace),
                                onClick = onSaveToWorkspace,
                                modifier = Modifier.testTag("chat_save_workspace_button_${message.id}")
                            )
                        }
                    }

                    if (showTimestamp) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.subtleText,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }

                if (followUpSuggestions.isNotEmpty() && message.status == MessageStatus.SENT) {
                    FollowUpQuestionChipsSection(
                        suggestions = followUpSuggestions,
                        enabled = !isAnyGenerating,
                        onSelectSuggestion = onSelectFollowUp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamingLiveBadge() {
    val glass = LocalPikaaGlass.current
    val reducedMotion = LocalAccessibilityConfig.current.effectiveReducedMotion
    val pulse = if (reducedMotion) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "streaming_pulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse),
            label = "pulse_alpha"
        ).value
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(glass.badgePendingBg)
            .border(BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.4f)), RoundedCornerShape(50))
            .accessibleLiveStatus(assertive = false)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .alpha(pulse)
                .clip(CircleShape)
                .background(glass.accentCyan)
        )
        Text(
            text = stringResource(R.string.chat_streaming_badge).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = glass.badgePendingText
        )
    }
}

@Composable
private fun StatusPillBadge(
    label: String,
    bgOverride: Color? = null,
    textOverride: Color? = null
) {
    val glass = LocalPikaaGlass.current
    val bg = bgOverride ?: glass.badgePendingBg
    val fg = textOverride ?: glass.badgePendingText
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(
                BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
                RoundedCornerShape(50)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@Composable
private fun GeneratingIndicatorContent(onStop: () -> Unit) {
    val glass = LocalPikaaGlass.current
    val reducedMotion = LocalAccessibilityConfig.current.effectiveReducedMotion
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val dot1: Float
    val dot2: Float
    val dot3: Float
    val barPulse: Float
    if (reducedMotion) {
        dot1 = 0.9f
        dot2 = 0.9f
        dot3 = 0.9f
        barPulse = 0.78f
    } else {
        val transition = rememberInfiniteTransition(label = "pikaa_loading_shimmer")
        dot1 = transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(550, easing = LinearEasing), RepeatMode.Reverse),
            label = "dot1"
        ).value
        dot2 = transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(550, delayMillis = 160, easing = LinearEasing),
                RepeatMode.Reverse
            ),
            label = "dot2"
        ).value
        dot3 = transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(550, delayMillis = 320, easing = LinearEasing),
                RepeatMode.Reverse
            ),
            label = "dot3"
        ).value
        barPulse = transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.92f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
            label = "bar_pulse"
        ).value
    }

    Column(
        modifier = Modifier.accessibleLiveStatus(assertive = false),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(dot1, dot2, dot3).forEachIndexed { idx, alpha ->
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(alpha)
                        .clip(CircleShape)
                        .background(
                            when (idx) {
                                0 -> primary
                                1 -> secondary
                                else -> glass.accentCyan
                            }
                        )
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.chat_loading_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(6.dp)
                .alpha(barPulse)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            primary.copy(alpha = 0.45f),
                            glass.accentCyan.copy(alpha = 0.75f),
                            secondary.copy(alpha = 0.35f)
                        )
                    )
                )
        )

        MessageActionChip(
            icon = Icons.Rounded.Stop,
            label = stringResource(R.string.chat_action_stop),
            contentDescription = stringResource(R.string.cd_stop_generation),
            onClick = onStop,
            modifier = Modifier.testTag("chat_inline_stop_button")
        )
    }
}

@Composable
private fun MessageActionChip(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(glass.glassFillBottom)
            .border(BorderStroke(1.dp, glass.divider), shape)
            .accessibleFocusRing(shape = shape)
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
            }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) glass.subtleText else glass.subtleText.copy(alpha = 0.4f),
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) glass.subtleText else glass.subtleText.copy(alpha = 0.4f)
        )
    }
}

@Composable
private fun ChatComposerBar(
    text: String,
    hasAttachedImage: Boolean,
    isGenerating: Boolean,
    isListeningVoice: Boolean,
    partialVoiceText: String,
    sendOnEnter: Boolean,
    onTextChange: (String) -> Unit,
    onOpenPromptLibrary: () -> Unit,
    onOpenVisionStudio: () -> Unit,
    onVoiceDictateClick: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(28.dp)
    val canSend = (text.isNotBlank() || hasAttachedImage) && !isGenerating

    Row(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(glass.glassStrongFillTop, glass.glassStrongFillBottom)
                )
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            if (isListeningVoice) glass.accentCyan else glass.accentCyan.copy(alpha = 0.42f),
                            glass.glassBorderTopLeft,
                            glass.glassBorderBottomRight
                        )
                    )
                ),
                shape
            )
            .padding(start = 4.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        IconButton(
            onClick = onOpenPromptLibrary,
            modifier = Modifier
                .testTag("chat_prompt_library_button")
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .accessibleFocusRing(CircleShape)
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = stringResource(R.string.cd_prompt_library),
                tint = glass.accentCyan,
                modifier = Modifier.size(20.dp)
            )
        }

        IconButton(
            onClick = onOpenVisionStudio,
            modifier = Modifier
                .testTag("chat_vision_studio_button")
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .accessibleFocusRing(CircleShape)
        ) {
            Icon(
                imageVector = Icons.Outlined.AddPhotoAlternate,
                contentDescription = stringResource(R.string.cd_vision_studio),
                tint = if (hasAttachedImage) glass.accentCyan else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(21.dp)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 12.dp, horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (text.isEmpty() && partialVoiceText.isBlank()) {
                Text(
                    text = stringResource(
                        if (isListeningVoice) {
                            R.string.voice_status_listening
                        } else if (hasAttachedImage) {
                            R.string.vision_composer_placeholder
                        } else {
                            R.string.chat_composer_placeholder
                        }
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isListeningVoice) glass.accentCyan else glass.subtleText
                )
            } else if (text.isEmpty() && partialVoiceText.isNotBlank()) {
                Text(
                    text = partialVoiceText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = glass.accentCyan
                )
            }
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(glass.accentCyan),
                maxLines = 5,
                keyboardOptions = KeyboardOptions(
                    imeAction = if (sendOnEnter) ImeAction.Send else ImeAction.Default
                ),
                keyboardActions = KeyboardActions(
                    onSend = { if (sendOnEnter && canSend) onSend() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .composerKeyboardShortcuts(
                        sendOnEnter = sendOnEnter,
                        canSend = canSend,
                        isGenerating = isGenerating,
                        onSend = onSend,
                        onStop = onStop
                    )
                    .testTag("chat_composer_input")
            )
        }

        // Voice Input (STT) Microphone Button
        IconButton(
            onClick = onVoiceDictateClick,
            modifier = Modifier
                .testTag("chat_voice_input_button")
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .accessibleFocusRing(CircleShape)
                .background(
                    if (isListeningVoice) glass.accentCyan.copy(alpha = 0.22f) else Color.Transparent
                )
        ) {
            Icon(
                imageVector = if (isListeningVoice) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                contentDescription = stringResource(R.string.cd_voice_input),
                tint = if (isListeningVoice) glass.accentCyan else glass.subtleText,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(4.dp))

        AnimatedContent(
            targetState = isGenerating,
            label = "composer_action_toggle"
        ) { generating ->
            if (generating) {
                IconButton(
                    onClick = onStop,
                    modifier = Modifier
                        .testTag("chat_stop_button")
                        .size(48.dp)
                        .clip(CircleShape)
                        .accessibleFocusRing(CircleShape)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.88f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = stringResource(R.string.cd_stop_generation),
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onSend,
                    enabled = canSend,
                    modifier = Modifier
                        .testTag("chat_send_button")
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) {
                                Brush.linearGradient(listOf(primary, glass.accentCyan))
                            } else {
                                Brush.linearGradient(
                                    listOf(
                                        primary.copy(alpha = 0.22f),
                                        primary.copy(alpha = 0.22f)
                                    )
                                )
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_send_message),
                        tint = if (canSend) glass.userBubbleText else glass.subtleText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun formatClockTime(timestamp: Long): String =
    com.pikaa.ai.ui.components.FastDateFormatter.format("HH:mm", timestamp)
