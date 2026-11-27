package com.pikaa.ai.ui.hub

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.pikaa.ai.domain.model.CodingAction
import com.pikaa.ai.domain.model.CodingLanguage
import com.pikaa.ai.domain.model.StudyMode
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.MarkdownMessageContent
import com.pikaa.ai.ui.theme.JetBrainsMonoFontFamily
import com.pikaa.ai.ui.theme.LocalPikaaGlass

@Composable
internal fun StudyModesTabContent(
    uiState: StudyCodeHubUiState,
    onSelectMode: (StudyMode) -> Unit,
    onInputChanged: (String) -> Unit,
    onUseSample: () -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onCopyText: (String) -> Unit,
    onContinueInChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current
    val activeMode = uiState.selectedStudyMode

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("hub_study_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Section header + horizontal Study Mode selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.hub_study_select_mode),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(StudyMode.entries, key = { it.name }) { mode ->
                        val selected = mode == activeMode
                        StudyModeCard(
                            mode = mode,
                            selected = selected,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMode(mode)
                            }
                        )
                    }
                }
            }
        }

        // Input Workspace Card
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                accentBorder = true,
                contentPadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeMode.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = activeMode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText
                            )
                        }

                        TextButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUseSample()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("study_use_sample_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.hub_use_sample),
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.accentCyan
                            )
                        }
                    }

                    HubGlassInputField(
                        value = uiState.studyInput,
                        onValueChange = onInputChanged,
                        placeholder = activeMode.inputHint,
                        monospace = false,
                        minLines = 3,
                        testTag = "study_prompt_input"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.isStudyStreaming) {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onStop()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("study_stop_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.cd_stop_generation),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.chat_action_stop))
                            }
                        } else {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRun()
                                },
                                enabled = uiState.studyInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = glass.userBubbleText
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("study_run_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.hub_study_run_action))
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onContinueInChat()
                            },
                            border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("study_continue_chat_button")
                        ) {
                            Text(
                                text = stringResource(R.string.hub_continue_in_chat),
                                color = glass.accentCyan,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = uiState.studyError != null) {
                        uiState.studyError?.let { errorMsg ->
                            HubErrorBanner(message = errorMsg)
                        }
                    }
                }
            }
        }

        // Streaming Markdown AI Output Card
        if (uiState.studyOutput.isNotBlank() || uiState.isStudyStreaming) {
            item {
                HubStreamingMarkdownCard(
                    title = "${stringResource(R.string.hub_study_output_title)} · ${activeMode.shortBadge}",
                    content = uiState.studyOutput,
                    isStreaming = uiState.isStudyStreaming,
                    onCopyFull = { onCopyText(uiState.studyOutput) },
                    onCopyCode = onCopyText,
                    testTag = "study_output_card"
                )
            }
        }
    }
}

@Composable
internal fun CodingAssistantTabContent(
    uiState: StudyCodeHubUiState,
    onSelectLanguage: (CodingLanguage) -> Unit,
    onSelectAction: (CodingAction) -> Unit,
    onInputChanged: (String) -> Unit,
    onUseSample: () -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onCopyText: (String) -> Unit,
    onContinueInChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("hub_code_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Language & Action Selectors
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                contentPadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.hub_code_language_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.subtleText
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CodingLanguage.entries, key = { it.name }) { lang ->
                                HubChoicePill(
                                    label = lang.displayName,
                                    selected = lang == uiState.selectedCodingLanguage,
                                    icon = Icons.Rounded.Code,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectLanguage(lang)
                                    },
                                    testTag = "code_lang_${lang.name.lowercase()}"
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.hub_code_action_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.subtleText
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CodingAction.entries, key = { it.name }) { action ->
                                HubChoicePill(
                                    label = action.displayName,
                                    selected = action == uiState.selectedCodingAction,
                                    icon = codingActionIcon(action),
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectAction(action)
                                    },
                                    testTag = "code_action_${action.name.lowercase()}"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Code / Prompt Input Card
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                accentBorder = true,
                contentPadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${uiState.selectedCodingLanguage.displayName} · ${uiState.selectedCodingAction.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUseSample()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("code_use_sample_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.hub_use_sample),
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.accentCyan
                            )
                        }
                    }

                    HubGlassInputField(
                        value = uiState.codingInput,
                        onValueChange = onInputChanged,
                        placeholder = uiState.selectedCodingAction.inputHint,
                        monospace = true,
                        minLines = 4,
                        testTag = "code_prompt_input"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.isCodingStreaming) {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onStop()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("code_stop_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.cd_stop_generation),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.chat_action_stop))
                            }
                        } else {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRun()
                                },
                                enabled = uiState.codingInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = glass.userBubbleText
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("code_run_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Code,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.hub_code_run_action))
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onContinueInChat()
                            },
                            border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("code_continue_chat_button")
                        ) {
                            Text(
                                text = stringResource(R.string.hub_continue_in_chat),
                                color = glass.accentCyan,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    AnimatedVisibility(visible = uiState.codingError != null) {
                        uiState.codingError?.let { errorMsg ->
                            HubErrorBanner(message = errorMsg)
                        }
                    }
                }
            }
        }

        // Streaming Code Output with CodeBlockCard Copy Support
        if (uiState.codingOutput.isNotBlank() || uiState.isCodingStreaming) {
            item {
                HubStreamingMarkdownCard(
                    title = "${stringResource(R.string.hub_code_output_title)} · ${uiState.selectedCodingLanguage.displayName}",
                    content = uiState.codingOutput,
                    isStreaming = uiState.isCodingStreaming,
                    onCopyFull = { onCopyText(uiState.codingOutput) },
                    onCopyCode = onCopyText,
                    testTag = "code_output_card"
                )
            }
        }
    }
}

@Composable
private fun StudyModeCard(
    mode: StudyMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        elevated = selected,
        accentBorder = selected,
        onClick = onClick,
        contentPadding = 14.dp,
        modifier = Modifier
            .width(176.dp)
            .testTag("study_mode_${mode.name.lowercase()}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) {
                                Brush.linearGradient(listOf(primary, glass.accentCyan))
                            } else {
                                Brush.linearGradient(
                                    listOf(primary.copy(alpha = 0.16f), primary.copy(alpha = 0.16f))
                                )
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = studyModeIcon(mode),
                        contentDescription = null,
                        tint = if (selected) glass.userBubbleText else glass.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = mode.shortBadge.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) glass.accentCyan else glass.subtleText
                )
            }
            Text(
                text = mode.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun HubChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    icon: ImageVector? = null
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(
                if (selected) {
                    Brush.linearGradient(listOf(primary.copy(alpha = 0.90f), glass.accentCyan.copy(alpha = 0.78f)))
                } else {
                    Brush.verticalGradient(listOf(glass.glassFillTop, glass.glassFillBottom))
                }
            )
            .border(
                BorderStroke(
                    width = 1.dp,
                    color = if (selected) glass.accentCyan.copy(alpha = 0.7f) else glass.glassBorderTopLeft
                ),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) glass.userBubbleText else glass.accentCyan,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) glass.userBubbleText else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun HubGlassInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    monospace: Boolean,
    minLines: Int,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(16.dp)
    val baseStyle = if (monospace) {
        MaterialTheme.typography.bodyMedium.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    } else {
        MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurface
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = (minLines * 26).dp)
            .clip(shape)
            .background(glass.codeSurface)
            .border(BorderStroke(1.dp, glass.glassBorderTopLeft), shape)
            .padding(14.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = baseStyle.copy(color = glass.subtleText)
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = baseStyle,
            cursorBrush = SolidColor(glass.accentCyan),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
internal fun HubStreamingMarkdownCard(
    title: String,
    content: String,
    isStreaming: Boolean,
    onCopyFull: () -> Unit,
    onCopyCode: (String) -> Unit,
    testTag: String
) {
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current

    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        accentBorder = isStreaming,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isStreaming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = glass.accentCyan
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.accentCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (content.isNotBlank() && !isStreaming) {
                    TextButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCopyFull()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_message),
                            tint = glass.subtleText,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.hub_copy_answer),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.subtleText
                        )
                    }
                }
            }

            if (content.isBlank() && isStreaming) {
                Text(
                    text = stringResource(R.string.chat_loading_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.subtleText
                )
            } else {
                MarkdownMessageContent(
                    markdown = content,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onCopyCode = onCopyCode
                )
            }
        }
    }
}

@Composable
internal fun HubErrorBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

private fun studyModeIcon(mode: StudyMode): ImageVector = when (mode) {
    StudyMode.HOMEWORK_MATH -> Icons.Outlined.Calculate
    StudyMode.SCIENCE_TUTOR -> Icons.Outlined.Science
    StudyMode.ENGLISH_GRAMMAR -> Icons.Outlined.Book
    StudyMode.ESSAY_WRITING -> Icons.Outlined.Create
    StudyMode.NOTES_EXAM_PREP -> Icons.Outlined.EditNote
}

private fun codingActionIcon(action: CodingAction): ImageVector = when (action) {
    CodingAction.GENERATE -> Icons.Outlined.AutoAwesome
    CodingAction.EXPLAIN -> Icons.Rounded.Description
    CodingAction.DEBUG -> Icons.Rounded.BugReport
    CodingAction.FIX -> Icons.Rounded.Build
}
