package com.pikaa.ai.ui.chat

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.pikaa.ai.domain.model.AssistantActionResult
import com.pikaa.ai.domain.model.PendingMemoryProposal
import com.pikaa.ai.domain.model.RetrievedMemoryContext
import com.pikaa.ai.domain.model.WebSearchResult
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.settings.memoryImportanceColor
import com.pikaa.ai.ui.theme.LocalPikaaGlass

@Composable
internal fun ChatFeatureToggleStrip(
    webSearchEnabled: Boolean,
    isSearchingWeb: Boolean,
    deepResearchEnabled: Boolean,
    isDeepResearching: Boolean,
    memoryEnabled: Boolean,
    memoryCount: Int,
    onToggleWebSearch: () -> Unit,
    onToggleDeepResearch: () -> Unit,
    onOpenMemoryHub: () -> Unit = {},
    onInsertAssistantSample: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            val shape = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(shape)
                    .background(
                        if (webSearchEnabled) {
                            Brush.linearGradient(
                                listOf(primary.copy(alpha = 0.88f), glass.accentCyan.copy(alpha = 0.78f))
                            )
                        } else {
                            Brush.verticalGradient(listOf(glass.glassFillTop, glass.glassFillBottom))
                        }
                    )
                    .border(
                        BorderStroke(
                            1.dp,
                            if (webSearchEnabled) glass.accentCyan else glass.glassBorderTopLeft
                        ),
                        shape
                    )
                    .clickable(onClick = onToggleWebSearch)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("chat_web_search_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isSearchingWeb) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = glass.userBubbleText
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = stringResource(R.string.cd_toggle_web_search),
                        tint = if (webSearchEnabled) glass.userBubbleText else glass.accentCyan,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = if (isSearchingWeb) {
                        stringResource(R.string.chat_web_searching_label)
                    } else if (webSearchEnabled) {
                        stringResource(R.string.chat_web_search_on)
                    } else {
                        stringResource(R.string.chat_web_search_off)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (webSearchEnabled) glass.userBubbleText else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        item {
            val shape = RoundedCornerShape(50)
            val secondary = MaterialTheme.colorScheme.secondary
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(shape)
                    .background(
                        if (deepResearchEnabled) {
                            Brush.linearGradient(
                                listOf(secondary.copy(alpha = 0.90f), primary.copy(alpha = 0.85f))
                            )
                        } else {
                            Brush.verticalGradient(listOf(glass.glassFillTop, glass.glassFillBottom))
                        }
                    )
                    .border(
                        BorderStroke(
                            1.dp,
                            if (deepResearchEnabled) secondary else glass.glassBorderTopLeft
                        ),
                        shape
                    )
                    .clickable(onClick = onToggleDeepResearch)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("chat_deep_research_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isDeepResearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = glass.userBubbleText
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.TravelExplore,
                        contentDescription = stringResource(R.string.cd_toggle_deep_research),
                        tint = if (deepResearchEnabled) glass.userBubbleText else secondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = if (isDeepResearching) {
                        stringResource(R.string.chat_deep_researching_label)
                    } else if (deepResearchEnabled) {
                        stringResource(R.string.chat_deep_research_on)
                    } else {
                        stringResource(R.string.chat_deep_research_off)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (deepResearchEnabled) glass.userBubbleText else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        item {
            val shape = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(shape)
                    .background(if (memoryEnabled) glass.badgePendingBg else glass.codeSurface)
                    .border(
                        BorderStroke(
                            1.dp,
                            if (memoryEnabled) glass.accentCyan.copy(alpha = 0.35f) else glass.divider
                        ),
                        shape
                    )
                    .clickable(onClick = onOpenMemoryHub)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("chat_memory_status_badge"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Psychology,
                    contentDescription = stringResource(R.string.memory_hub_title),
                    tint = if (memoryEnabled) glass.accentCyan else glass.subtleText,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (memoryEnabled) "Memory ($memoryCount)" else "Memory Off",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (memoryEnabled) glass.accentCyan else glass.subtleText
                )
            }
        }

        val quickActions = listOf(
            "Battery" to "Check battery status",
            "Navigate" to "Navigate to nearest coffee shop",
            "Share File" to "Share file",
            "Notifications" to "Summarize my notifications",
            "Flashlight" to "Toggle flashlight",
            "Set Alarm" to "Set alarm for 7:00 am",
            "Wi-Fi" to "Open Wi-Fi settings",
            "Volume +" to "Volume up"
        )
        items(quickActions, key = { it.first }) { (label, command) ->
            val shape = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(glass.codeSurface)
                    .border(BorderStroke(1.dp, glass.glassBorderTopLeft), shape)
                    .clickable { onInsertAssistantSample(command) }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("chat_assistant_quick_${label.lowercase().replace(" ", "_")}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.subtleText
                )
            }
        }
    }
}

@Composable
internal fun WebSourceLinkChipsRow(
    sources: List<WebSearchResult>,
    modifier: Modifier = Modifier
) {
    if (sources.isEmpty()) return
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(R.string.chat_web_sources_label).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = glass.accentCyan
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sources, key = { it.url }) { source ->
                val chipShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(chipShape)
                        .background(glass.codeSurface)
                        .border(BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.42f)), chipShape)
                        .clickable {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(source.url)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("web_source_chip_${source.domain}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = source.title.take(26),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = stringResource(R.string.cd_open_source_link),
                        tint = glass.subtleText,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun AssistantActionFeedbackBanner(
    result: AssistantActionResult,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val accent = if (result.succeeded) Color(0xFF22C55E) else MaterialTheme.colorScheme.error
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = 0.14f))
            .border(BorderStroke(1.dp, accent.copy(alpha = 0.48f)), shape)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            .testTag("chat_assistant_action_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (result.succeeded) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${result.type.label} · ${result.title}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = result.summary,
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_dismiss_banner),
                tint = glass.subtleText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
internal fun PendingMemoryApprovalBanner(
    proposal: PendingMemoryProposal,
    onApprove: () -> Unit,
    onEdit: () -> Unit,
    onCycleImportance: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val impColor = memoryImportanceColor(proposal.importance)

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        elevated = true,
        accentBorder = true,
        contentPadding = 14.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("chat_memory_approval_banner")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Psychology,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.chat_memory_proposal_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_memory_proposal_dismiss")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_dismiss_banner),
                        tint = glass.subtleText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(glass.badgePendingBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = proposal.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentCyan
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(impColor.copy(alpha = 0.16f))
                        .border(BorderStroke(1.dp, impColor.copy(alpha = 0.45f)), RoundedCornerShape(50))
                        .clickable(onClick = onCycleImportance)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("chat_memory_proposal_importance")
                ) {
                    Text(
                        text = proposal.importance.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = impColor
                    )
                }
                Text(
                    text = proposal.reason,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "\"${proposal.content}\"",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onApprove,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_memory_proposal_approve")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(stringResource(R.string.chat_memory_approve_action))
                }
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_memory_proposal_edit")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(stringResource(R.string.chat_action_edit))
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.chat_action_dismiss),
                        color = glass.subtleText
                    )
                }
            }
        }
    }
}

@Composable
internal fun RecalledMemoryContextPill(
    recalled: RetrievedMemoryContext,
    onOpenMemoryHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (recalled.totalRecalledCount <= 0) return
    val glass = LocalPikaaGlass.current
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glass.codeSurface)
            .border(BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.28f)), shape)
            .clickable { expanded = !expanded }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("chat_recalled_memory_pill"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Psychology,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = buildString {
                        if (recalled.matchedFacts.isNotEmpty()) {
                            append("${recalled.matchedFacts.size} memories")
                        }
                        if (recalled.matchedConversationSnippets.isNotEmpty()) {
                            if (recalled.matchedFacts.isNotEmpty()) append(" · ")
                            append("${recalled.matchedConversationSnippets.size} past chat contexts")
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = glass.subtleText,
                modifier = Modifier.size(16.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                recalled.matchedFacts.take(5).forEach { fact ->
                    val impColor = memoryImportanceColor(fact.importance)
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "[${fact.importance.label}]",
                            style = MaterialTheme.typography.labelSmall,
                            color = impColor
                        )
                        Text(
                            text = fact.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                recalled.matchedConversationSnippets.forEach { snippet ->
                    Text(
                        text = "• $snippet",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = stringResource(R.string.memory_hub_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.accentCyan,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenMemoryHub)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

