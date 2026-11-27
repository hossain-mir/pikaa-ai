package com.pikaa.ai.ui.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.pikaa.ai.domain.model.AiToolReuseTarget
import com.pikaa.ai.domain.model.ToolPromptPreset
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.MarkdownMessageContent
import com.pikaa.ai.ui.theme.LocalPikaaGlass

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiToolRunnerSheet(
    runner: ActiveToolRunnerState,
    activeProviderLabel: String,
    onDismiss: () -> Unit,
    onSelectOption: (String) -> Unit,
    onInputChanged: (String) -> Unit,
    onApplyPreset: (ToolPromptPreset) -> Unit,
    onRunInline: () -> Unit,
    onStopInline: () -> Unit,
    onLaunchInChat: () -> Unit,
    onSaveToWorkspace: () -> Unit,
    onTriggerReuseTarget: (AiToolReuseTarget) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val accent = remember(runner.tool.accentHex) { parseToolAccentColor(runner.tool.accentHex) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var copiedOutput by remember(runner.outputText) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glass.backgroundBase.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 44.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(glass.subtleText.copy(alpha = 0.45f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("tool_runner_sheet_${runner.tool.id.name.lowercase()}"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.12f))
                                )
                            )
                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = toolIconFor(runner.tool.id),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = runner.tool.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeProviderLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .testTag("tool_runner_close_button")
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_tool_runner),
                        tint = glass.subtleText
                    )
                }
            }

            Text(
                text = runner.tool.shortSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = glass.subtleText
            )

            // Direct reuse cards for existing native features (zero duplication!)
            if (runner.tool.primaryReuseTarget !is AiToolReuseTarget.None ||
                runner.tool.secondaryReuseTarget !is AiToolReuseTarget.None
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (runner.tool.primaryReuseTarget !is AiToolReuseTarget.None) {
                        ReuseFeaturePillButton(
                            target = runner.tool.primaryReuseTarget,
                            accent = accent,
                            onClick = { onTriggerReuseTarget(runner.tool.primaryReuseTarget) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_reuse_primary_button")
                        )
                    }
                    if (runner.tool.secondaryReuseTarget !is AiToolReuseTarget.None) {
                        ReuseFeaturePillButton(
                            target = runner.tool.secondaryReuseTarget,
                            accent = glass.accentCyan,
                            onClick = { onTriggerReuseTarget(runner.tool.secondaryReuseTarget) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_reuse_secondary_button")
                        )
                    }
                }
            }

            // Tool-specific mode / language / style selector chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = runner.tool.optionGroupLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(runner.tool.options, key = { it }) { option ->
                        val selected = option == runner.selectedOption
                        val chipShape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .testTag("tool_option_${option.lowercase().replace(" ", "_")}")
                                .minimumInteractiveComponentSize()
                                .clip(chipShape)
                                .background(
                                    if (selected) accent.copy(alpha = 0.24f) else glass.glassFillTop
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        if (selected) accent.copy(alpha = 0.72f) else glass.glassBorderTopLeft
                                    ),
                                    chipShape
                                )
                                .clickable(role = Role.RadioButton) { onSelectOption(option) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onSurface else glass.subtleText
                            )
                        }
                    }
                }
            }

            // Curated Tool-Specific Prompt Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.tools_hub_prompts_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(runner.tool.presets, key = { it.id }) { preset ->
                        LiquidGlassCard(
                            shape = RoundedCornerShape(16.dp),
                            onClick = { onApplyPreset(preset) },
                            contentPadding = 12.dp,
                            modifier = Modifier
                                .testTag("tool_preset_${preset.id}")
                                .minimumInteractiveComponentSize()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = preset.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent
                                    )
                                }
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Input TextField
            OutlinedTextField(
                value = runner.inputText,
                onValueChange = onInputChanged,
                placeholder = {
                    Text(
                        text = runner.tool.inputHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.subtleText
                    )
                },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent.copy(alpha = 0.75f),
                    unfocusedBorderColor = glass.glassBorderTopLeft,
                    focusedContainerColor = glass.glassFillBottom,
                    unfocusedContainerColor = glass.glassFillBottom,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tool_runner_input")
            )

            // Error banner if any
            if (!runner.errorMessage.isNullOrBlank()) {
                LiquidGlassCard(
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = runner.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Action Buttons: Run Inline / Stop + Launch in Chat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (runner.isRunning) {
                    Button(
                        onClick = onStopInline,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("tool_runner_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.tools_hub_stop_action))
                    }
                } else {
                    Button(
                        onClick = onRunInline,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("tool_runner_run_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.tools_hub_run_instant))
                    }
                }

                OutlinedButton(
                    onClick = onLaunchInChat,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("tool_runner_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (runner.tool.useDeepResearchInChat) {
                            stringResource(R.string.tools_hub_run_deep_research)
                        } else {
                            stringResource(R.string.tools_hub_continue_in_chat)
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Streaming / Completed Markdown Output Card
            if (runner.isRunning || runner.outputText.isNotBlank()) {
                LiquidGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    elevated = true,
                    accentBorder = true,
                    contentPadding = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_runner_output_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (runner.isRunning) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = if (runner.isRunning) {
                                        stringResource(R.string.tools_hub_streaming_status)
                                    } else {
                                        stringResource(R.string.tools_hub_result_ready)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accent
                                )
                            }

                            if (!runner.isRunning && runner.outputText.isNotBlank()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = {
                                            copyPlainText(context, runner.tool.title, runner.outputText)
                                            copiedOutput = true
                                        },
                                        modifier = Modifier
                                            .testTag("tool_runner_copy_button")
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = if (copiedOutput) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                            contentDescription = stringResource(R.string.cd_copy_tool_output),
                                            tint = if (copiedOutput) glass.accentCyan else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = onSaveToWorkspace,
                                        modifier = Modifier
                                            .testTag("tool_runner_save_workspace_button")
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BookmarkAdd,
                                            contentDescription = stringResource(R.string.cd_save_tool_workspace),
                                            tint = accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (runner.outputText.isNotBlank()) {
                            MarkdownMessageContent(
                                markdown = runner.outputText,
                                textColor = MaterialTheme.colorScheme.onSurface,
                                onCopyCode = { code ->
                                    copyPlainText(context, "${runner.tool.title} Code", code)
                                }
                            )
                        }

                        if (!runner.savedWorkspaceTitle.isNullOrBlank()) {
                            Text(
                                text = stringResource(
                                    R.string.chat_saved_to_workspace_snackbar,
                                    runner.savedWorkspaceTitle
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.accentCyan
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ReuseFeaturePillButton(
    target: AiToolReuseTarget,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = when (target) {
        is AiToolReuseTarget.StudyHub -> target.buttonLabel
        is AiToolReuseTarget.Productivity -> target.buttonLabel
        is AiToolReuseTarget.Workspace -> target.buttonLabel
        is AiToolReuseTarget.ImageStudio -> target.buttonLabel
        is AiToolReuseTarget.DeepResearchChat -> target.buttonLabel
        AiToolReuseTarget.None -> ""
    }
    if (label.isBlank()) return

    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(accent.copy(alpha = 0.16f))
            .border(BorderStroke(1.dp, accent.copy(alpha = 0.50f)), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(15.dp)
        )
    }
}

private fun copyPlainText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}
