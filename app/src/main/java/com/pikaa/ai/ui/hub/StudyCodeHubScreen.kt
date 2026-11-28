package com.pikaa.ai.ui.hub

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.semantics.Role
import com.pikaa.ai.domain.model.StudyHubTab
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.LocalAccessibilityConfig
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleLiveStatus
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch

@Composable
fun StudyCodeHubScreen(
    viewModel: StudyCodeHubViewModel,
    onNavigateBack: () -> Unit,
    onOpenChat: (conversationId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val copiedMessage = stringResource(R.string.chat_copied_snackbar)
    val deletedFileMessage = stringResource(R.string.hub_files_deleted_snackbar)

    fun copyToClipboard(text: String) {
        if (text.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Novexa", text))
        scope.launch {
            snackbarHostState.showSnackbar(copiedMessage)
        }
    }

    // Zero-permission Android Storage Access Framework document picker for PDF & TXT files
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importDocumentUri(
                context = context,
                uri = uri,
                onImported = { saved ->
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.hub_files_imported_snackbar, saved.fileName)
                        )
                    }
                },
                onError = { err ->
                    scope.launch {
                        snackbarHostState.showSnackbar(err)
                    }
                }
            )
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("study_code_hub_screen"),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .imePadding()
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                // Liquid Glass Top App Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassCard(
                        shape = CircleShape,
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("hub_back_button")
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.hub_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.accessibleHeading()
                        )
                        Text(
                            text = stringResource(R.string.hub_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Offline status banner
                AnimatedVisibility(visible = uiState.isOffline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .accessibleLiveStatus(assertive = true)
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                            .border(
                                BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.hub_offline_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                // Segmented 4-Tab Liquid Glass Switcher
                HubTabBar(
                    selectedTab = uiState.selectedTab,
                    savedFilesCount = uiState.savedFiles.size,
                    onSelectTab = { tab ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectTab(tab)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )

                // Tab Content
                val reducedMotion = LocalAccessibilityConfig.current.effectiveReducedMotion
                AnimatedContent(
                    targetState = uiState.selectedTab,
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "study_hub_tab_transition",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        StudyHubTab.STUDY -> StudyModesTabContent(
                            uiState = uiState,
                            onSelectMode = viewModel::selectStudyMode,
                            onInputChanged = viewModel::onStudyInputChanged,
                            onUseSample = viewModel::useStudySamplePrompt,
                            onRun = viewModel::runStudyAssistant,
                            onStop = viewModel::stopStudyStreaming,
                            onCopyText = ::copyToClipboard,
                            onContinueInChat = { viewModel.continueStudyInChat(onOpenChat) }
                        )

                        StudyHubTab.CODE -> CodingAssistantTabContent(
                            uiState = uiState,
                            onSelectLanguage = viewModel::selectCodingLanguage,
                            onSelectAction = viewModel::selectCodingAction,
                            onInputChanged = viewModel::onCodingInputChanged,
                            onUseSample = viewModel::useCodingSamplePrompt,
                            onRun = viewModel::runCodingAssistant,
                            onStop = viewModel::stopCodingStreaming,
                            onCopyText = ::copyToClipboard,
                            onContinueInChat = { viewModel.continueCodeInChat(onOpenChat) }
                        )

                        StudyHubTab.QUIZ -> InteractiveQuizTabContent(
                            uiState = uiState,
                            onTopicChanged = viewModel::onQuizTopicChanged,
                            onSelectDifficulty = viewModel::selectQuizDifficulty,
                            onSelectQuestionCount = viewModel::selectQuizQuestionCount,
                            onSelectSourceFile = viewModel::selectQuizSourceFile,
                            onGenerateQuiz = viewModel::generateQuiz,
                            onSelectOption = viewModel::selectQuizOption,
                            onRetakeQuiz = viewModel::retakeCurrentQuiz,
                            onResetQuiz = viewModel::resetQuiz
                        )

                        StudyHubTab.FILES -> FilesAndPdfTabContent(
                            uiState = uiState,
                            onUploadClick = {
                                openDocumentLauncher.launch(
                                    arrayOf("application/pdf", "text/plain", "text/markdown")
                                )
                            },
                            onSelectFile = viewModel::selectSavedFile,
                            onDeleteFile = { fileId ->
                                viewModel.deleteSavedFile(fileId)
                                scope.launch {
                                    snackbarHostState.showSnackbar(deletedFileMessage)
                                }
                            },
                            onQuestionChanged = viewModel::onFileQuestionChanged,
                            onSummarizeFile = viewModel::summarizeSelectedFile,
                            onAskQuestion = viewModel::askSelectedFileQuestion,
                            onStopAi = viewModel::stopFileAiStreaming,
                            onGenerateQuizFromFile = viewModel::launchQuizFromSelectedFile,
                            onOpenInChat = { viewModel.openSelectedFileInChat(onOpenChat) },
                            onCopyText = ::copyToClipboard
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HubTabBar(
    selectedTab: StudyHubTab,
    savedFilesCount: Int,
    onSelectTab: (StudyHubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val barShape = RoundedCornerShape(22.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(barShape)
            .background(glass.navBarFill)
            .border(BorderStroke(1.dp, glass.glassBorderTopLeft), barShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        StudyHubTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val pillShape = RoundedCornerShape(18.dp)
            val labelText = if (tab == StudyHubTab.FILES && savedFilesCount > 0) {
                "Files ($savedFilesCount)"
            } else {
                tab.label
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .accessibleSelectable(
                        selected = selected,
                        label = labelText,
                        itemRole = Role.Tab
                    )
                    .accessibleFocusRing(pillShape)
                    .clip(pillShape)
                    .background(
                        if (selected) {
                            Brush.linearGradient(
                                listOf(
                                    primary.copy(alpha = 0.88f),
                                    glass.accentCyan.copy(alpha = 0.72f)
                                )
                            )
                        } else {
                            Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                        }
                    )
                    .clickable(role = Role.Tab) { onSelectTab(tab) }
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .testTag("hub_tab_${tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = hubTabIcon(tab),
                    contentDescription = null,
                    tint = if (selected) glass.userBubbleText else glass.subtleText,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) glass.userBubbleText else glass.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun hubTabIcon(tab: StudyHubTab): ImageVector = when (tab) {
    StudyHubTab.STUDY -> Icons.Outlined.School
    StudyHubTab.CODE -> Icons.Rounded.Code
    StudyHubTab.QUIZ -> Icons.Outlined.Quiz
    StudyHubTab.FILES -> Icons.Outlined.Description
}
