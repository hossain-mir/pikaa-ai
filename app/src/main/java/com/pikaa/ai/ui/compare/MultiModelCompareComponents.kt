package com.pikaa.ai.ui.compare

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.pikaa.ai.domain.model.CompareModelResponse
import com.pikaa.ai.domain.model.CompareModelTarget
import com.pikaa.ai.domain.model.CompareSlotStatus
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.MarkdownMessageContent
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import java.util.Locale

@Composable
fun CompareResponseCard(
    roundId: String,
    response: CompareModelResponse,
    onSelectPreferred: () -> Unit,
    onCopy: (String) -> Unit,
    onRetry: () -> Unit,
    onStop: () -> Unit,
    onSaveToWorkspace: () -> Unit,
    onContinueInChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val accent = remember(response.target.accentHex) { parseCompareAccent(response.target.accentHex) }
    var copiedLocal by remember(response.content) { mutableStateOf(false) }

    val cardShape = RoundedCornerShape(22.dp)
    val preferredHighlight = response.isPreferred

    LiquidGlassCard(
        shape = cardShape,
        elevated = preferredHighlight,
        accentBorder = preferredHighlight,
        contentPadding = 0.dp,
        modifier = modifier
            .then(
                if (preferredHighlight) {
                    Modifier.border(
                        BorderStroke(
                            1.5.dp,
                            Brush.linearGradient(
                                listOf(glass.accentCyan, accent, MaterialTheme.colorScheme.primary)
                            )
                        ),
                        cardShape
                    )
                } else {
                    Modifier
                }
            )
            .testTag("compare_card_${roundId}_${response.target.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle top accent refraction strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(
                            if (preferredHighlight) {
                                listOf(glass.accentCyan, accent, MaterialTheme.colorScheme.primary)
                            } else {
                                listOf(accent.copy(alpha = 0.7f), accent.copy(alpha = 0.15f))
                            }
                        )
                    )
            )

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Model Header & Live Status Indicator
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
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    when (response.status) {
                                        CompareSlotStatus.ERROR -> MaterialTheme.colorScheme.error
                                        CompareSlotStatus.STREAMING -> glass.accentCyan
                                        CompareSlotStatus.COMPLETED -> accent
                                        else -> glass.subtleText
                                    }
                                )
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = response.target.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accent.copy(alpha = 0.16f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = response.target.providerBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        maxLines = 1
                                    )
                                }
                            }
                            Text(
                                text = response.target.modelId,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.subtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Live status badge or Winner badge
                    when {
                        response.status == CompareSlotStatus.STREAMING -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = glass.accentCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                IconButton(
                                    onClick = onStop,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("compare_stop_${response.target.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = stringResource(R.string.cd_compare_stop_model),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        preferredHighlight -> {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(glass.accentCyan.copy(alpha = 0.22f))
                                    .border(1.dp, glass.accentCyan.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.compare_preferred_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = glass.accentCyan
                                )
                            }
                        }

                        response.status == CompareSlotStatus.COMPLETED -> {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Performance Telemetry Chips (TTFT, Total Time, Words)
                if (response.firstTokenLatencyMs != null || response.totalDurationMs != null || response.wordCount > 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        response.firstTokenLatencyMs?.let { ttft ->
                            MetricPill(label = "TTFT ${formatDurationShort(ttft)}")
                        }
                        response.totalDurationMs?.let { total ->
                            MetricPill(label = formatDurationShort(total))
                        }
                        if (response.wordCount > 0) {
                            MetricPill(label = "${response.wordCount} words")
                        }
                    }
                }

                HorizontalDivider(color = glass.glassBorderBottomRight.copy(alpha = 0.45f))

                // Body: Streaming/Completed Markdown OR Waiting indicator OR Graceful Error Box
                when {
                    response.status == CompareSlotStatus.ERROR && response.content.isBlank() -> {
                        CompareErrorPanel(
                            message = response.errorMessage
                                ?: stringResource(R.string.compare_generic_model_error),
                            onRetry = onRetry,
                            targetId = response.target.id
                        )
                    }

                    response.status == CompareSlotStatus.STREAMING && response.content.isBlank() -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.compare_waiting_first_token),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText
                            )
                        }
                    }

                    else -> {
                        MarkdownMessageContent(
                            markdown = response.content,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            onCopyCode = onCopy
                        )
                        if (response.status == CompareSlotStatus.ERROR && !response.errorMessage.isNullOrBlank()) {
                            CompareErrorPanel(
                                message = response.errorMessage,
                                onRetry = onRetry,
                                targetId = response.target.id
                            )
                        } else if (response.status == CompareSlotStatus.STOPPED) {
                            Text(
                                text = stringResource(R.string.compare_stopped_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.subtleText
                            )
                        }
                    }
                }

                // Bottom Action Bar (Prefer, Copy, Retry, Save, Continue in Chat)
                if (response.status != CompareSlotStatus.STREAMING) {
                    HorizontalDivider(color = glass.glassBorderBottomRight.copy(alpha = 0.35f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (response.content.isNotBlank()) {
                                val prefShape = RoundedCornerShape(12.dp)
                                Row(
                                    modifier = Modifier
                                        .testTag("compare_prefer_${response.target.id}")
                                        .minimumInteractiveComponentSize()
                                        .clip(prefShape)
                                        .background(
                                            if (preferredHighlight) glass.accentCyan.copy(alpha = 0.24f)
                                            else glass.glassFillTop
                                        )
                                        .border(
                                            1.dp,
                                            if (preferredHighlight) glass.accentCyan.copy(alpha = 0.7f)
                                            else glass.glassBorderTopLeft,
                                            prefShape
                                        )
                                        .clickable(role = Role.Button, onClick = onSelectPreferred)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (preferredHighlight) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                        contentDescription = null,
                                        tint = if (preferredHighlight) glass.accentCyan else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (preferredHighlight) {
                                            stringResource(R.string.compare_preferred_action_selected)
                                        } else {
                                            stringResource(R.string.compare_prefer_action)
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (preferredHighlight) glass.accentCyan else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            IconButton(
                                onClick = onRetry,
                                modifier = Modifier
                                    .testTag("compare_retry_${response.target.id}")
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cd_compare_retry_model),
                                    tint = glass.subtleText,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        if (response.content.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        onCopy(response.content)
                                        copiedLocal = true
                                    },
                                    modifier = Modifier
                                        .testTag("compare_copy_${response.target.id}")
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (copiedLocal) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                                        contentDescription = stringResource(R.string.cd_compare_copy_response),
                                        tint = if (copiedLocal) glass.accentCyan else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onSaveToWorkspace,
                                    modifier = Modifier
                                        .testTag("compare_save_ws_${response.target.id}")
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkAdd,
                                        contentDescription = stringResource(R.string.cd_save_to_workspace),
                                        tint = accent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onContinueInChat,
                                    modifier = Modifier
                                        .testTag("compare_continue_chat_${response.target.id}")
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                                        contentDescription = stringResource(R.string.cd_compare_continue_in_chat),
                                        tint = glass.accentCyan,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareErrorPanel(
    message: String,
    onRetry: () -> Unit,
    targetId: String
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f))
            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        OutlinedButton(
            onClick = onRetry,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("compare_error_retry_$targetId")
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.compare_retry_model_action),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MetricPill(label: String) {
    val glass = LocalPikaaGlass.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(glass.glassFillTop)
            .border(1.dp, glass.glassBorderBottomRight.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = glass.subtleText
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectionBottomSheet(
    availableTargets: List<CompareModelTarget>,
    selectedTargetIds: Set<String>,
    onToggleTarget: (String) -> Unit,
    onManageApiProviders: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("compare_model_picker_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.compare_picker_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.compare_picker_subtitle, selectedTargetIds.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("compare_picker_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_tool_runner),
                        tint = glass.subtleText
                    )
                }
            }

            availableTargets.forEach { target ->
                val isSelected = target.id in selectedTargetIds
                val accent = remember(target.accentHex) { parseCompareAccent(target.accentHex) }
                val rowShape = RoundedCornerShape(18.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compare_picker_option_${target.id}")
                        .minimumInteractiveComponentSize()
                        .clip(rowShape)
                        .background(
                            if (isSelected) accent.copy(alpha = 0.16f) else glass.glassFillBottom
                        )
                        .border(
                            BorderStroke(
                                1.dp,
                                if (isSelected) accent.copy(alpha = 0.7f) else glass.glassBorderTopLeft
                            ),
                            rowShape
                        )
                        .clickable(role = Role.Checkbox) { onToggleTarget(target.id) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(accent.copy(alpha = 0.2f))
                                .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = target.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "· ${target.providerBadge}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                            Text(
                                text = target.availabilityWarning ?: target.modelId,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (target.availabilityWarning != null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    glass.subtleText
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) accent else Color.Transparent)
                            .border(
                                1.5.dp,
                                if (isSelected) accent else glass.subtleText.copy(alpha = 0.5f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onManageApiProviders()
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("compare_picker_manage_apis")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.compare_picker_manage_apis),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(0.75f)
                        .minimumInteractiveComponentSize()
                        .testTag("compare_picker_done")
                ) {
                    Text(text = stringResource(R.string.compare_picker_done))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

internal fun parseCompareAccent(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }
        .getOrElse { Color(0xFF56C8FF) }

private fun formatDurationShort(millis: Long): String =
    if (millis < 1000L) "${millis}ms" else String.format(Locale.US, "%.1fs", millis / 1000f)
