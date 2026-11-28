package com.pikaa.ai.ui.search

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.pikaa.ai.domain.model.GlobalSearchResult
import com.pikaa.ai.domain.model.GlobalSearchScope
import com.pikaa.ai.domain.model.SearchHighlightUtil
import androidx.compose.ui.semantics.Role
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun scopeIcon(scope: GlobalSearchScope): ImageVector = when (scope) {
    GlobalSearchScope.CONVERSATIONS -> Icons.Outlined.ChatBubbleOutline
    GlobalSearchScope.MESSAGES -> Icons.Outlined.Forum
    GlobalSearchScope.FILES -> Icons.Outlined.Description
    GlobalSearchScope.NOTES -> Icons.Outlined.EditNote
    GlobalSearchScope.MEMORIES -> Icons.Outlined.Psychology
    GlobalSearchScope.WORKSPACE -> Icons.Outlined.FolderOpen
    GlobalSearchScope.SAVED_RESEARCH -> Icons.Rounded.TravelExplore
}

internal fun scopeAccentColor(scope: GlobalSearchScope): Color = when (scope) {
    GlobalSearchScope.CONVERSATIONS -> Color(0xFF56C8FF)
    GlobalSearchScope.MESSAGES -> Color(0xFF7B8BFF)
    GlobalSearchScope.FILES -> Color(0xFFF59E0B)
    GlobalSearchScope.NOTES -> Color(0xFF22C55E)
    GlobalSearchScope.MEMORIES -> Color(0xFFC084FC)
    GlobalSearchScope.WORKSPACE -> Color(0xFF38BDF8)
    GlobalSearchScope.SAVED_RESEARCH -> Color(0xFFFF6B8A)
}

@Composable
internal fun HighlightedSearchText(
    text: String,
    query: String,
    style: TextStyle,
    color: Color,
    maxLines: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val highlightBg = glass.accentCyan.copy(alpha = 0.24f)
    val highlightFg = glass.accentCyan

    val annotated = remember(text, query, highlightBg, highlightFg) {
        val tokens = SearchHighlightUtil.tokenizeQuery(query)
        if (tokens.isEmpty() || text.isEmpty()) {
            buildAnnotatedString { append(text) }
        } else {
            val lower = text.lowercase(Locale.getDefault())
            val spans = mutableListOf<IntRange>()
            tokens.forEach { rawToken ->
                val token = rawToken.lowercase(Locale.getDefault())
                var idx = lower.indexOf(token)
                while (idx >= 0) {
                    spans.add(idx until (idx + token.length))
                    idx = lower.indexOf(token, idx + token.length)
                }
            }
            buildAnnotatedString {
                append(text)
                spans.forEach { range ->
                    if (range.first >= 0 && range.last < text.length) {
                        addStyle(
                            style = SpanStyle(
                                background = highlightBg,
                                color = highlightFg,
                                fontWeight = FontWeight.Bold
                            ),
                            start = range.first,
                            end = range.last + 1
                        )
                    }
                }
            }
        }
    }

    Text(
        text = annotated,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
internal fun GlobalSearchChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    icon: ImageVector? = null,
    countBadge: Int? = null,
    accentOverride: Color? = null,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val activeAccent = accentOverride ?: glass.accentCyan
    val shape = RoundedCornerShape(14.dp)

    val semanticLabel = if (countBadge != null) "$label, $countBadge matches" else label
    Row(
        modifier = modifier
            .accessibleSelectable(selected = selected, label = semanticLabel, itemRole = Role.Tab)
            .accessibleFocusRing(shape)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                            activeAccent.copy(alpha = 0.78f)
                        )
                    )
                } else {
                    Brush.verticalGradient(listOf(glass.glassFillTop, glass.glassFillBottom))
                }
            )
            .border(
                BorderStroke(
                    1.dp,
                    if (selected) activeAccent.copy(alpha = 0.85f) else glass.glassBorderTopLeft
                ),
                shape
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) glass.userBubbleText else activeAccent,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) glass.userBubbleText else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        if (countBadge != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (selected) Color.White.copy(alpha = 0.22f) else glass.badgePendingBg
                    )
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = countBadge.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) glass.userBubbleText else activeAccent
                )
            }
        }
    }
}

@Composable
internal fun CustomDateRangeDialog(
    initialStartMillis: Long?,
    initialEndMillis: Long?,
    onDismiss: () -> Unit,
    onApply: (startMillis: Long, endMillis: Long) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val dayMs = 24L * 60L * 60L * 1000L
    val now = remember { System.currentTimeMillis() }
    val initialDaysBackStart = remember(initialStartMillis) {
        if (initialStartMillis == null || initialStartMillis <= 0L) 14
        else ((now - initialStartMillis) / dayMs).toInt().coerceIn(1, 365)
    }
    val initialDaysBackEnd = remember(initialEndMillis) {
        if (initialEndMillis == null || initialEndMillis >= now) 0
        else ((now - initialEndMillis) / dayMs).toInt().coerceIn(0, 364)
    }

    var startDaysAgo by remember { mutableIntStateOf(initialDaysBackStart) }
    var endDaysAgo by remember { mutableIntStateOf(initialDaysBackEnd.coerceAtMost(startDaysAgo)) }
    val dateFmt = remember { SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()) }

    val resolvedStart = remember(startDaysAgo) {
        Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -startDaysAgo)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val resolvedEnd = remember(endDaysAgo) {
        Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -endDaysAgo)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            shape = RoundedCornerShape(26.dp),
            elevated = true,
            accentBorder = true,
            contentPadding = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("global_search_custom_date_dialog")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = glass.accentCyan
                    )
                    Text(
                        text = stringResource(R.string.search_custom_date_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        GlobalSearchChoicePill(
                            label = "Past 3d",
                            selected = startDaysAgo == 3 && endDaysAgo == 0,
                            onClick = { startDaysAgo = 3; endDaysAgo = 0 },
                            testTag = "date_preset_3d"
                        )
                    }
                    item {
                        GlobalSearchChoicePill(
                            label = "Past 14d",
                            selected = startDaysAgo == 14 && endDaysAgo == 0,
                            onClick = { startDaysAgo = 14; endDaysAgo = 0 },
                            testTag = "date_preset_14d"
                        )
                    }
                    item {
                        GlobalSearchChoicePill(
                            label = "Past 60d",
                            selected = startDaysAgo == 60 && endDaysAgo == 0,
                            onClick = { startDaysAgo = 60; endDaysAgo = 0 },
                            testTag = "date_preset_60d"
                        )
                    }
                    item {
                        GlobalSearchChoicePill(
                            label = "Past 180d",
                            selected = startDaysAgo == 180 && endDaysAgo == 0,
                            onClick = { startDaysAgo = 180; endDaysAgo = 0 },
                            testTag = "date_preset_180d"
                        )
                    }
                }

                DateOffsetRow(
                    label = stringResource(R.string.search_date_from_label),
                    formattedDate = dateFmt.format(Date(resolvedStart)),
                    onEarlier = { startDaysAgo = (startDaysAgo + 1).coerceAtMost(365) },
                    onLater = {
                        startDaysAgo = (startDaysAgo - 1).coerceAtLeast(endDaysAgo)
                    }
                )

                DateOffsetRow(
                    label = stringResource(R.string.search_date_to_label),
                    formattedDate = dateFmt.format(Date(resolvedEnd)),
                    onEarlier = {
                        endDaysAgo = (endDaysAgo + 1).coerceAtMost(startDaysAgo)
                    },
                    onLater = { endDaysAgo = (endDaysAgo - 1).coerceAtLeast(0) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = { onApply(resolvedStart, resolvedEnd) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("custom_date_apply_button")
                    ) {
                        Text(stringResource(R.string.search_apply_date_action))
                    }
                }
            }
        }
    }
}

@Composable
private fun DateOffsetRow(
    label: String,
    formattedDate: String,
    onEarlier: () -> Unit,
    onLater: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = glass.subtleText
            )
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onEarlier,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "One day earlier", tint = glass.accentCyan)
            }
            IconButton(
                onClick = onLater,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "One day later", tint = glass.accentCyan)
            }
        }
    }
}

@Composable
internal fun SearchResultPreviewDialog(
    result: GlobalSearchResult,
    query: String,
    onDismiss: () -> Unit,
    onCopyContent: (String) -> Unit,
    onOpenDestination: (GlobalSearchResult) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val accent = scopeAccentColor(result.scope)
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            shape = RoundedCornerShape(28.dp),
            elevated = true,
            accentBorder = true,
            contentPadding = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(max = 640.dp)
                .testTag("search_result_preview_dialog")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = scopeIcon(result.scope),
                            contentDescription = result.scope.displayName,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = result.scope.displayName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        HighlightedSearchText(
                            text = result.title,
                            query = query,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("search_preview_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_cancel),
                            tint = glass.subtleText
                        )
                    }
                }

                Text(
                    text = "${result.subtitleOrMeta} · ${dateFmt.format(Date(result.timestampMillis))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 96.dp, max = 340.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(glass.badgePendingBg.copy(alpha = 0.55f))
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    HighlightedSearchText(
                        text = result.fullContent.ifBlank { result.snippet },
                        query = query,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onCopyContent(result.fullContent.ifBlank { result.snippet }) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("search_preview_copy")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.search_copy_action))
                    }
                    Button(
                        onClick = { onOpenDestination(result) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("search_preview_open")
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.search_open_source_action))
                    }
                }
            }
        }
    }
}
