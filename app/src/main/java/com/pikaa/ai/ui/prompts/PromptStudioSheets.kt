package com.pikaa.ai.ui.prompts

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.pikaa.ai.domain.model.AiToolId
import com.pikaa.ai.domain.model.PromptCategory
import com.pikaa.ai.domain.model.PromptCollection
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.theme.JetBrainsMonoFontFamily
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import com.pikaa.ai.ui.tools.toolIconFor

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PromptPreviewAndLaunchSheet(
    state: PromptPreviewState,
    activeProviderLabel: String,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onVariableChanged: (key: String, value: String) -> Unit,
    onSelectTool: (AiToolId?) -> Unit,
    onOptimize: () -> Unit,
    onSaveOptimized: () -> Unit,
    onRunInChat: () -> Unit,
    onPrefillChat: () -> Unit,
    onLaunchInTool: (AiToolId) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var copiedNotice by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
                .testTag("prompt_preview_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = state.template.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = state.template.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preview_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (state.template.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = stringResource(R.string.cd_toggle_prompt_favorite),
                            tint = if (state.template.isFavorite) Color(0xFFFBBF24) else glass.subtleText
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preview_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_prompt),
                            tint = glass.accentCyan
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preview_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_prompt_preview)
                        )
                    }
                }
            }

            // Dynamic Variable Inputs
            if (state.variables.isNotEmpty()) {
                LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.prompt_preview_variables_header, state.variables.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentCyan
                        )
                        state.variables.forEach { variable ->
                            OutlinedTextField(
                                value = state.variableValues[variable.key].orEmpty(),
                                onValueChange = { onVariableChanged(variable.key, it) },
                                label = { Text(variable.label) },
                                placeholder = { Text(variable.placeholder) },
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("prompt_var_input_${variable.key}")
                            )
                        }
                    }
                }
            }

            // Live Rendered Preview
            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                accentBorder = true,
                contentPadding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.prompt_preview_live_header),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentCyan
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    copyToClipboard(context, state.renderedPrompt)
                                    copiedNotice = true
                                },
                                modifier = Modifier.testTag("preview_copy_button")
                            ) {
                                Icon(
                                    imageVector = if (copiedNotice) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (copiedNotice) stringResource(R.string.prompt_copied_label)
                                    else stringResource(R.string.chat_action_copy),
                                    color = glass.accentCyan
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.codeSurface)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = state.renderedPrompt,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // AI Prompt Optimization Panel
            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                contentPadding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.prompt_optimizer_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = activeProviderLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.subtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onOptimize,
                            enabled = !state.isOptimizing,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("preview_optimize_button")
                        ) {
                            if (state.isOptimizing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.prompt_optimizing_status))
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.prompt_optimize_action))
                            }
                        }
                    }

                    if (!state.optimizeError.isNullOrBlank()) {
                        Text(
                            text = state.optimizeError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (!state.optimizedSuggestion.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.codeSurface)
                                .border(BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.45f)), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = state.optimizedSuggestion,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (!state.isOptimizing) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Button(
                                    onClick = onSaveOptimized,
                                    modifier = Modifier.testTag("preview_save_optimized_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Save,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.prompt_save_optimized_action))
                                }
                            }
                        }
                    }
                }
            }

            // Launch Into Chat Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRunInChat,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("preview_run_in_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.prompt_launch_run_chat),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onPrefillChat,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("preview_prefill_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.prompt_launch_prefill_chat),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Launch Directly into any AI Tool
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.prompt_launch_in_tool_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(AiToolId.entries, key = { it.name }) { toolId ->
                        val selected = state.selectedToolId == toolId
                        val chipShape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(chipShape)
                                .background(
                                    if (selected) glass.accentCyan.copy(alpha = 0.20f)
                                    else glass.glassFillTop
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        if (selected) glass.accentCyan.copy(alpha = 0.65f) else glass.glassBorderTopLeft
                                    ),
                                    chipShape
                                )
                                .clickable(role = Role.RadioButton) { onSelectTool(toolId) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("preview_tool_chip_${toolId.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = toolIconFor(toolId),
                                contentDescription = null,
                                tint = if (selected) glass.accentCyan else glass.subtleText,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = toolId.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else glass.subtleText
                            )
                        }
                    }
                }

                val targetTool = state.selectedToolId
                if (targetTool != null) {
                    OutlinedButton(
                        onClick = { onLaunchInTool(targetTool) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("preview_launch_tool_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RocketLaunch,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.prompt_launch_selected_tool, targetTool.displayName),
                            color = glass.accentCyan
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PromptEditorSheet(
    state: PromptEditorState,
    collections: List<PromptCollection>,
    onUpdate: ((PromptEditorState) -> PromptEditorState) -> Unit,
    onInsertVariable: (String) -> Unit,
    onOptimizeDraft: () -> Unit,
    onApplyOptimized: () -> Unit,
    onDismissOptimized: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val quickVars = listOf("topic", "tone", "audience", "language", "context", "code", "format")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
                .testTag("prompt_editor_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (state.editingId == null) {
                        stringResource(R.string.prompt_editor_create_title)
                    } else {
                        stringResource(R.string.prompt_editor_edit_title)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_cancel)
                    )
                }
            }

            OutlinedTextField(
                value = state.title,
                onValueChange = { next -> onUpdate { it.copy(title = next) } },
                label = { Text(stringResource(R.string.prompt_editor_title_label)) },
                placeholder = { Text(stringResource(R.string.prompt_editor_title_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prompt_editor_title_input")
            )

            OutlinedTextField(
                value = state.description,
                onValueChange = { next -> onUpdate { it.copy(description = next) } },
                label = { Text(stringResource(R.string.prompt_editor_desc_label)) },
                placeholder = { Text(stringResource(R.string.prompt_editor_desc_hint)) },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prompt_editor_desc_input")
            )

            // Category Selection
            Text(
                text = stringResource(R.string.prompt_editor_category_label),
                style = MaterialTheme.typography.labelSmall,
                color = glass.subtleText
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PromptCategory.editableEntries, key = { it.name }) { cat ->
                    val selected = state.category == cat
                    EditorChip(
                        label = cat.label,
                        selected = selected,
                        onClick = { onUpdate { it.copy(category = cat) } },
                        testTag = "editor_cat_${cat.name.lowercase()}"
                    )
                }
            }

            // Collection Selection
            Text(
                text = stringResource(R.string.prompt_editor_collection_label),
                style = MaterialTheme.typography.labelSmall,
                color = glass.subtleText
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "col_none") {
                    EditorChip(
                        label = stringResource(R.string.prompt_editor_no_collection),
                        selected = state.collectionId == null,
                        onClick = { onUpdate { it.copy(collectionId = null) } },
                        testTag = "editor_col_none"
                    )
                }
                items(collections, key = { it.id }) { col ->
                    EditorChip(
                        label = col.name,
                        selected = state.collectionId == col.id,
                        onClick = { onUpdate { it.copy(collectionId = col.id) } },
                        testTag = "editor_col_${col.id}"
                    )
                }
            }

            // Insert Variable Helper Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.prompt_editor_insert_vars_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.subtleText
                    )
                    if (state.detectedVariables.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.prompt_studio_vars_badge, state.detectedVariables.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentCyan
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickVars.forEach { varKey ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(glass.badgePendingBg)
                                .clickable { onInsertVariable(varKey) }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .testTag("editor_insert_var_$varKey")
                        ) {
                            Text(
                                text = "+ {{$varKey}}",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentCyan
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.templateText,
                onValueChange = { next -> onUpdate { it.copy(templateText = next) } },
                label = { Text(stringResource(R.string.prompt_editor_body_label)) },
                placeholder = { Text(stringResource(R.string.prompt_editor_body_hint)) },
                minLines = 5,
                maxLines = 10,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prompt_editor_body_input")
            )

            // AI Optimize Draft Row + Streaming Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.prompt_editor_ai_helper_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onOptimizeDraft,
                    enabled = !state.isOptimizing,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("editor_optimize_button")
                ) {
                    if (state.isOptimizing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.prompt_optimizing_status))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.prompt_optimize_action))
                    }
                }
            }

            if (!state.optimizeError.isNullOrBlank()) {
                Text(
                    text = state.optimizeError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (!state.optimizedDraft.isNullOrBlank()) {
                LiquidGlassCard(
                    shape = RoundedCornerShape(16.dp),
                    accentBorder = true,
                    contentPadding = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.prompt_editor_optimized_preview_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentCyan
                        )
                        Text(
                            text = state.optimizedDraft,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!state.isOptimizing) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = onDismissOptimized) {
                                    Text(stringResource(R.string.prompt_editor_discard_opt))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = onApplyOptimized,
                                    modifier = Modifier.testTag("editor_apply_optimized_button")
                                ) {
                                    Text(stringResource(R.string.prompt_editor_apply_opt))
                                }
                            }
                        }
                    }
                }
            }

            // Recommended Target Tool
            Text(
                text = stringResource(R.string.prompt_editor_tool_label),
                style = MaterialTheme.typography.labelSmall,
                color = glass.subtleText
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "tool_chat_default") {
                    EditorChip(
                        label = "Novexa Chat",
                        selected = state.recommendedToolId == null,
                        onClick = { onUpdate { it.copy(recommendedToolId = null) } },
                        testTag = "editor_tool_chat"
                    )
                }
                items(AiToolId.entries, key = { it.name }) { toolId ->
                    EditorChip(
                        label = toolId.displayName,
                        selected = state.recommendedToolId == toolId,
                        onClick = { onUpdate { it.copy(recommendedToolId = toolId) } },
                        testTag = "editor_tool_${toolId.name.lowercase()}"
                    )
                }
            }

            OutlinedTextField(
                value = state.tagsText,
                onValueChange = { next -> onUpdate { it.copy(tagsText = next) } },
                label = { Text(stringResource(R.string.prompt_editor_tags_label)) },
                placeholder = { Text(stringResource(R.string.prompt_editor_tags_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prompt_editor_tags_input")
            )

            if (!state.validationError.isNullOrBlank()) {
                Text(
                    text = state.validationError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("prompt_editor_save_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.prompt_editor_save_action))
            }
        }
    }
}

@Composable
private fun EditorChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .testTag(testTag)
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f) else glass.glassFillTop)
            .border(
                BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else glass.glassBorderTopLeft
                ),
                shape
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.onSurface else glass.subtleText
        )
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Prompt Studio", text))
}
