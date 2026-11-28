package com.pikaa.ai.ui.compare

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.CompareLayoutMode
import com.pikaa.ai.domain.model.CompareStarterPrompt
import com.pikaa.ai.domain.model.ComparisonRound
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleLiveStatus
import com.pikaa.ai.ui.components.composerKeyboardShortcuts
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch

@Composable
fun MultiModelCompareScreen(
    viewModel: MultiModelCompareViewModel,
    onNavigateBack: () -> Unit,
    onOpenChat: (conversationId: String) -> Unit,
    onOpenApiSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val copiedLabel = stringResource(R.string.chat_copied_snackbar)

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusBanner()
    }

    LaunchedEffect(uiState.rounds.size) {
        if (uiState.rounds.isNotEmpty()) {
            listState.animateScrollToItem(uiState.rounds.lastIndex)
        }
    }

    fun copyToClipboard(text: String) {
        if (text.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Novexa Compare", text))
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(copiedLabel)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("multi_model_compare_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top Glass Header
            CompareTopBar(
                selectedCount = uiState.selectedTargets.size,
                layoutMode = uiState.layoutMode,
                hasRounds = uiState.rounds.isNotEmpty(),
                onBack = onNavigateBack,
                onOpenModelPicker = viewModel::openModelPicker,
                onToggleLayout = viewModel::toggleLayoutMode,
                onClearSession = viewModel::clearSession
            )

            // Active Models Ribbon (1-tap to open model picker)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(uiState.selectedTargets, key = { it.id }) { target ->
                    val accent = remember(target.accentHex) { parseCompareAccent(target.accentHex) }
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .testTag("compare_selected_pill_${target.id}")
                            .minimumInteractiveComponentSize()
                            .accessibleFocusRing(shape)
                            .clip(shape)
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent.copy(alpha = 0.5f), shape)
                            .clickable(role = Role.Button, onClick = viewModel::openModelPicker)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = target.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
                item(key = "configure_models_chip") {
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .testTag("compare_configure_models_chip")
                            .minimumInteractiveComponentSize()
                            .accessibleFocusRing(shape)
                            .clip(shape)
                            .background(glass.glassFillTop)
                            .border(1.dp, glass.glassBorderTopLeft, shape)
                            .clickable(role = Role.Button, onClick = viewModel::openModelPicker)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.compare_configure_models),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentCyan
                        )
                    }
                }
            }

            if (uiState.isOffline) {
                LiquidGlassCard(
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .accessibleLiveStatus(assertive = true)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.compare_offline_banner),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Comparison Feed or Empty State
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val availableWidth = maxWidth
                val cardWidth = if (availableWidth >= 720.dp) {
                    ((availableWidth - 48.dp) / uiState.selectedTargets.size.coerceIn(2, 3))
                        .coerceAtLeast(300.dp)
                } else {
                    (availableWidth * 0.86f).coerceIn(280.dp, 420.dp)
                }

                if (uiState.rounds.isEmpty()) {
                    CompareEmptyState(
                        selectedCount = uiState.selectedTargets.size,
                        starterPrompts = uiState.starterPrompts,
                        onSelectStarter = { starter ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.sendComparisonPrompt(starter.prompt)
                        },
                        onOpenModelPicker = viewModel::openModelPicker
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 10.dp,
                            bottom = 18.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        items(uiState.rounds, key = { it.id }) { round ->
                            ComparisonRoundSection(
                                round = round,
                                layoutMode = uiState.layoutMode,
                                sideBySideCardWidth = cardWidth,
                                onSelectPreferred = { targetId ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectPreferredResponse(round.id, targetId)
                                },
                                onCopy = ::copyToClipboard,
                                onRetry = { targetId ->
                                    viewModel.retrySingleModel(round.id, targetId)
                                },
                                onStop = { targetId ->
                                    viewModel.stopSingleModel(round.id, targetId)
                                },
                                onSaveToWorkspace = { targetId ->
                                    viewModel.saveResponseToWorkspace(round.id, targetId)
                                },
                                onContinueInChat = { targetId ->
                                    viewModel.continueInChat(round.id, targetId, onOpenChat)
                                }
                            )
                        }
                    }
                }
            }

            // Bottom Floating Liquid Glass Composer
            CompareBottomComposer(
                value = uiState.composerText,
                selectedCount = uiState.selectedTargets.size,
                isAnyStreaming = uiState.isAnyStreaming,
                onValueChange = viewModel::onComposerTextChanged,
                onSend = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.sendComparisonPrompt()
                },
                onStopAll = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.stopAllStreaming()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = glass.glassStrongFillTop,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    if (uiState.showModelPickerSheet) {
        ModelSelectionBottomSheet(
            availableTargets = uiState.availableTargets,
            selectedTargetIds = uiState.selectedTargetIds,
            onToggleTarget = viewModel::toggleTargetSelection,
            onManageApiProviders = onOpenApiSettings,
            onDismiss = viewModel::closeModelPicker
        )
    }
}

@Composable
private fun CompareTopBar(
    selectedCount: Int,
    layoutMode: CompareLayoutMode,
    hasRounds: Boolean,
    onBack: () -> Unit,
    onOpenModelPicker: () -> Unit,
    onToggleLayout: () -> Unit,
    onClearSession: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidGlassCard(
                shape = CircleShape,
                onClick = onBack,
                modifier = Modifier
                    .testTag("compare_back_button")
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_compare_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = stringResource(R.string.compare_screen_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.accessibleHeading()
                )
                Text(
                    text = stringResource(R.string.compare_screen_subtitle, selectedCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentCyan,
                    maxLines = 1
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onToggleLayout,
                modifier = Modifier
                    .testTag("compare_layout_toggle")
                    .minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (layoutMode == CompareLayoutMode.SIDE_BY_SIDE) {
                        Icons.Rounded.ViewAgenda
                    } else {
                        Icons.Rounded.ViewColumn
                    },
                    contentDescription = stringResource(R.string.cd_compare_toggle_layout),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            IconButton(
                onClick = onOpenModelPicker,
                modifier = Modifier
                    .testTag("compare_open_picker_button")
                    .minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = stringResource(R.string.cd_compare_select_models),
                    tint = glass.accentCyan
                )
            }

            if (hasRounds) {
                IconButton(
                    onClick = onClearSession,
                    modifier = Modifier
                        .testTag("compare_clear_session_button")
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = stringResource(R.string.cd_compare_clear_session),
                        tint = glass.subtleText
                    )
                }
            }
        }
    }
}

@Composable
private fun ComparisonRoundSection(
    round: ComparisonRound,
    layoutMode: CompareLayoutMode,
    sideBySideCardWidth: androidx.compose.ui.unit.Dp,
    onSelectPreferred: (String) -> Unit,
    onCopy: (String) -> Unit,
    onRetry: (String) -> Unit,
    onStop: (String) -> Unit,
    onSaveToWorkspace: (String) -> Unit,
    onContinueInChat: (String) -> Unit
) {
    val glass = LocalPikaaGlass.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // User Prompt Bubble
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f)
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = round.prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.userBubbleText
                )
            }
        }

        // Responses in Side-by-Side Horizontal Carousel OR Stacked Vertical Layout
        if (layoutMode == CompareLayoutMode.SIDE_BY_SIDE && round.responses.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 8.dp)
            ) {
                items(round.responses, key = { "${round.id}_${it.target.id}" }) { slot ->
                    CompareResponseCard(
                        roundId = round.id,
                        response = slot,
                        onSelectPreferred = { onSelectPreferred(slot.target.id) },
                        onCopy = onCopy,
                        onRetry = { onRetry(slot.target.id) },
                        onStop = { onStop(slot.target.id) },
                        onSaveToWorkspace = { onSaveToWorkspace(slot.target.id) },
                        onContinueInChat = { onContinueInChat(slot.target.id) },
                        modifier = Modifier.width(sideBySideCardWidth)
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                round.responses.forEach { slot ->
                    CompareResponseCard(
                        roundId = round.id,
                        response = slot,
                        onSelectPreferred = { onSelectPreferred(slot.target.id) },
                        onCopy = onCopy,
                        onRetry = { onRetry(slot.target.id) },
                        onStop = { onStop(slot.target.id) },
                        onSaveToWorkspace = { onSaveToWorkspace(slot.target.id) },
                        onContinueInChat = { onContinueInChat(slot.target.id) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun CompareEmptyState(
    selectedCount: Int,
    starterPrompts: List<CompareStarterPrompt>,
    onSelectStarter: (CompareStarterPrompt) -> Unit,
    onOpenModelPicker: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(26.dp),
                elevated = true,
                accentBorder = true,
                contentPadding = 20.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        glass.accentCyan,
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CompareArrows,
                            contentDescription = null,
                            tint = glass.userBubbleText,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.compare_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.compare_empty_subtitle, selectedCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.subtleText
                    )
                    Row(
                        modifier = Modifier
                            .testTag("compare_empty_configure_button")
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.accentCyan.copy(alpha = 0.18f))
                            .border(1.dp, glass.accentCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button, onClick = onOpenModelPicker)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.compare_empty_pick_models),
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.accentCyan
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.compare_starters_header),
                style = MaterialTheme.typography.labelSmall,
                color = glass.subtleText,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(starterPrompts, key = { it.id }) { starter ->
            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                onClick = { onSelectStarter(starter) },
                contentPadding = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("compare_starter_${starter.id}")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = starter.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentCyan
                        )
                    }
                    Text(
                        text = starter.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = starter.prompt,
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

@Composable
private fun CompareBottomComposer(
    value: String,
    selectedCount: Int,
    isAnyStreaming: Boolean,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onStopAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val canSend = value.trim().isNotEmpty()

    LiquidGlassCard(
        shape = RoundedCornerShape(26.dp),
        elevated = true,
        accentBorder = true,
        contentPadding = 8.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, top = 10.dp, bottom = 10.dp)
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = stringResource(R.string.compare_composer_placeholder, selectedCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.subtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    maxLines = 5,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(glass.accentCyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .composerKeyboardShortcuts(
                            sendOnEnter = false,
                            canSend = canSend,
                            isGenerating = isAnyStreaming,
                            onSend = onSend,
                            onStop = onStopAll
                        )
                        .testTag("compare_composer_input")
                )
            }

            if (isAnyStreaming) {
                Box(
                    modifier = Modifier
                        .testTag("compare_stop_all_button")
                        .minimumInteractiveComponentSize()
                        .accessibleFocusRing(CircleShape)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .clickable(role = Role.Button, onClick = onStopAll),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = stringResource(R.string.cd_compare_stop_all),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .testTag("compare_send_button")
                        .minimumInteractiveComponentSize()
                        .accessibleFocusRing(CircleShape)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) {
                                Brush.linearGradient(
                                    listOf(glass.accentCyan, MaterialTheme.colorScheme.primary)
                                )
                            } else {
                                Brush.linearGradient(
                                    listOf(glass.glassFillTop, glass.glassFillBottom)
                                )
                            }
                        )
                        .clickable(enabled = canSend, role = Role.Button, onClick = onSend),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_compare_send),
                        tint = if (canSend) glass.userBubbleText else glass.subtleText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
