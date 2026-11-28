package com.pikaa.ai.ui.tools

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.AiToolCategory
import com.pikaa.ai.domain.model.AiToolId
import com.pikaa.ai.domain.model.AiToolReuseTarget
import com.pikaa.ai.domain.model.AiToolSpec
import com.pikaa.ai.domain.model.ProductivityTab
import com.pikaa.ai.domain.model.StudyHubTab
import com.pikaa.ai.domain.model.ToolHistoryEntry
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleLiveStatus
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiToolsHubScreen(
    viewModel: AiToolsHubViewModel,
    onOpenChat: (conversationId: String?, autoCheck: Boolean, deepResearch: Boolean) -> Unit,
    onOpenPromptStudio: () -> Unit = {},
    onOpenStudyHub: (StudyHubTab) -> Unit,
    onOpenProductivity: (ProductivityTab) -> Unit,
    onOpenWorkspace: () -> Unit,
    onOpenImageStudio: () -> Unit,
    bottomNavOverlayPadding: Dp,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusBanner) {
        if (uiState.statusBanner != null) {
            delay(3200L)
            viewModel.clearStatusBanner()
        }
    }

    fun handleReuseTarget(tool: AiToolSpec, target: AiToolReuseTarget) {
        viewModel.closeToolRunner()
        when (target) {
            is AiToolReuseTarget.StudyHub -> {
                viewModel.recordReusedModuleLaunch(tool, target.buttonLabel)
                onOpenStudyHub(target.tab)
            }
            is AiToolReuseTarget.Productivity -> {
                viewModel.recordReusedModuleLaunch(tool, target.buttonLabel)
                onOpenProductivity(target.tab)
            }
            is AiToolReuseTarget.Workspace -> {
                viewModel.recordReusedModuleLaunch(tool, target.buttonLabel)
                onOpenWorkspace()
            }
            is AiToolReuseTarget.ImageStudio -> {
                viewModel.recordReusedModuleLaunch(tool, target.buttonLabel)
                onOpenImageStudio()
            }
            is AiToolReuseTarget.DeepResearchChat -> {
                viewModel.recordReusedModuleLaunch(tool, target.buttonLabel)
                onOpenChat(null, false, true)
            }
            AiToolReuseTarget.None -> Unit
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("ai_tools_hub_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val gridColumns = if (maxWidth >= 640.dp) 3 else 2

            LazyColumn(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = 820.dp),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 14.dp,
                    bottom = bottomNavOverlayPadding + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Widgets,
                                    contentDescription = null,
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = stringResource(R.string.tools_hub_title),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.accessibleHeading()
                                )
                            }
                            Text(
                                text = stringResource(R.string.tools_hub_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText
                            )
                        }

                        // Prompt Studio Quick Access
                        LiquidGlassCard(
                            shape = RoundedCornerShape(14.dp),
                            accentBorder = true,
                            onClick = onOpenPromptStudio,
                            contentPadding = 10.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tools_open_prompt_studio_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = stringResource(R.string.cd_open_prompt_studio),
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.tools_open_prompt_studio),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentCyan,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Status banner
                if (!uiState.statusBanner.isNullOrBlank()) {
                    item {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(14.dp),
                            accentBorder = true,
                            contentPadding = 12.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .accessibleLiveStatus()
                        ) {
                            Text(
                                text = uiState.statusBanner.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.accentCyan
                            )
                        }
                    }
                }

                // Section Switcher: All 10 AI Tools vs Tool History
                item {
                    ToolsSectionToggleBar(
                        selected = uiState.selectedSection,
                        historyCount = uiState.allHistory.size,
                        onSelect = viewModel::selectSection
                    )
                }

                // Search Bar
                item {
                    ToolsGlassSearchBar(
                        query = uiState.searchQuery,
                        onQueryChanged = viewModel::onSearchQueryChanged
                    )
                }

                if (uiState.selectedSection == ToolsHubSectionTab.TOOLS) {
                    // Category Filter Chips
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            items(AiToolCategory.entries, key = { it.name }) { category ->
                                val selected = category == uiState.selectedCategory
                                val chipShape = RoundedCornerShape(14.dp)
                                Box(
                                    modifier = Modifier
                                        .testTag("tools_cat_${category.name.lowercase()}")
                                        .accessibleSelectable(
                                            selected = selected,
                                            label = category.label,
                                            itemRole = Role.Tab
                                        )
                                        .accessibleFocusRing(chipShape)
                                        .clip(chipShape)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                            else glass.glassFillTop
                                        )
                                        .border(
                                            BorderStroke(
                                                1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                                else glass.glassBorderTopLeft
                                            ),
                                            chipShape
                                        )
                                        .clickable(role = Role.Tab) { viewModel.selectCategory(category) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = category.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else glass.subtleText
                                    )
                                }
                            }
                        }
                    }

                    // Responsive Quick-Access Cards Grid (All 10 Tools)
                    val rows = uiState.filteredTools.chunked(gridColumns)
                    if (rows.isEmpty()) {
                        item {
                            LiquidGlassCard(
                                contentPadding = 20.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.tools_hub_empty_search),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.subtleText
                                )
                            }
                        }
                    } else {
                        items(rows, key = { row -> row.joinToString("_") { it.id.name } }) { rowTools ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowTools.forEach { spec ->
                                    AiToolQuickCard(
                                        spec = spec,
                                        onClick = { viewModel.openToolRunner(spec) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(gridColumns - rowTools.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        // Quick-Launch Curated Tool Prompts Carousel
                        item {
                            Column(
                                modifier = Modifier.padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.tools_hub_featured_prompts_header),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.subtleText
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(end = 4.dp)
                                ) {
                                    val featured = uiState.filteredTools.mapNotNull { spec ->
                                        spec.presets.firstOrNull()?.let { preset -> spec to preset }
                                    }
                                    items(
                                        items = featured,
                                        key = { (spec, preset) -> "${spec.id.name}_${preset.id}" }
                                    ) { (spec, preset) ->
                                        val accent = remember(spec.accentHex) { parseToolAccentColor(spec.accentHex) }
                                        LiquidGlassCard(
                                            shape = RoundedCornerShape(16.dp),
                                            onClick = { viewModel.openToolWithPreset(spec, preset) },
                                            contentPadding = 12.dp,
                                            modifier = Modifier
                                                .width(196.dp)
                                                .minimumInteractiveComponentSize()
                                                .testTag("featured_prompt_${spec.id.name.lowercase()}")
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = toolIconFor(spec.id),
                                                        contentDescription = null,
                                                        tint = accent,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Text(
                                                        text = spec.title,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = accent,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = preset.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Compact Recent Tool History Preview at bottom of Tools tab
                    if (uiState.allHistory.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = glass.accentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.tools_hub_recent_history),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                TextButton(
                                    onClick = { viewModel.selectSection(ToolsHubSectionTab.HISTORY) },
                                    modifier = Modifier
                                        .testTag("tools_see_all_history_button")
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_see_all),
                                        color = glass.accentCyan
                                    )
                                }
                            }
                        }

                        items(uiState.allHistory.take(3), key = { "preview_${it.id}" }) { entry ->
                            ToolHistoryCard(
                                entry = entry,
                                onReopen = {
                                    if (!entry.conversationId.isNullOrBlank()) {
                                        onOpenChat(entry.conversationId, false, false)
                                    } else {
                                        viewModel.openFromHistory(entry)
                                    }
                                },
                                onDelete = { viewModel.deleteHistoryEntry(entry.id) }
                            )
                        }
                    }
                } else {
                    // Dedicated Tool History Tab
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.tools_hub_history_count_label,
                                    uiState.filteredHistory.size
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.subtleText
                            )
                            if (uiState.allHistory.isNotEmpty()) {
                                TextButton(
                                    onClick = { showClearHistoryDialog = true },
                                    modifier = Modifier
                                        .testTag("tools_clear_history_button")
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = stringResource(R.string.tools_hub_clear_history),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    // Filter history by specific tool
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            item(key = "filter_all") {
                                HistoryToolFilterChip(
                                    label = stringResource(R.string.tools_hub_filter_all),
                                    selected = uiState.historyToolFilter == null,
                                    onClick = { viewModel.selectHistoryToolFilter(null) }
                                )
                            }
                            items(AiToolId.entries, key = { "hist_filter_${it.name}" }) { toolId ->
                                HistoryToolFilterChip(
                                    label = toolId.displayName,
                                    selected = uiState.historyToolFilter == toolId,
                                    onClick = { viewModel.selectHistoryToolFilter(toolId) }
                                )
                            }
                        }
                    }

                    if (uiState.filteredHistory.isEmpty()) {
                        item {
                            LiquidGlassCard(
                                contentPadding = 22.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        text = stringResource(R.string.tools_hub_history_empty_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.tools_hub_history_empty_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.subtleText
                                    )
                                }
                            }
                        }
                    } else {
                        items(uiState.filteredHistory, key = { it.id }) { entry ->
                            ToolHistoryCard(
                                entry = entry,
                                onReopen = {
                                    if (!entry.conversationId.isNullOrBlank()) {
                                        onOpenChat(entry.conversationId, false, false)
                                    } else {
                                        viewModel.openFromHistory(entry)
                                    }
                                },
                                onDelete = { viewModel.deleteHistoryEntry(entry.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Active Tool Runner Modal Sheet
    val runner = uiState.activeRunner
    if (runner != null) {
        AiToolRunnerSheet(
            runner = runner,
            activeProviderLabel = uiState.activeProviderLabel,
            onDismiss = viewModel::closeToolRunner,
            onSelectOption = viewModel::onRunnerOptionSelected,
            onInputChanged = viewModel::onRunnerInputChanged,
            onApplyPreset = viewModel::applyPromptPreset,
            onRunInline = viewModel::runInlineTool,
            onStopInline = viewModel::stopInlineTool,
            onLaunchInChat = {
                viewModel.launchToolInChat { convId, autoCheck, deepResearch ->
                    onOpenChat(convId, autoCheck, deepResearch)
                }
            },
            onSaveToWorkspace = viewModel::saveInlineOutputToWorkspace,
            onTriggerReuseTarget = { target -> handleReuseTarget(runner.tool, target) }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(text = stringResource(R.string.tools_hub_clear_history_title)) },
            text = { Text(text = stringResource(R.string.tools_hub_clear_history_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        viewModel.clearAllHistory()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.tools_hub_clear_history),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun ToolsSectionToggleBar(
    selected: ToolsHubSectionTab,
    historyCount: Int,
    onSelect: (ToolsHubSectionTab) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(18.dp)

    LiquidGlassCard(
        shape = shape,
        contentPadding = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolsHubSectionTab.entries.forEach { tab ->
                val isSelected = tab == selected
                val label = if (tab == ToolsHubSectionTab.HISTORY && historyCount > 0) {
                    "${tab.label} ($historyCount)"
                } else {
                    tab.label
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tools_section_${tab.name.lowercase()}")
                        .accessibleSelectable(
                            selected = isSelected,
                            label = label,
                            itemRole = Role.Tab
                        )
                        .accessibleFocusRing(RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) glass.navActivePill else Color.Transparent
                        )
                        .clickable(role = Role.Tab) { onSelect(tab) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else glass.subtleText
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolsGlassSearchBar(
    query: String,
    onQueryChanged: (String) -> Unit
) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        contentPadding = 12.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = glass.subtleText,
                modifier = Modifier.size(20.dp)
            )
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.tools_hub_search_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.subtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChanged,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(glass.accentCyan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tools_hub_search_input")
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChanged("") },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tools_hub_search_clear")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_clear_search),
                        tint = glass.subtleText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiToolQuickCard(
    spec: AiToolSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val accent = remember(spec.accentHex) { parseToolAccentColor(spec.accentHex) }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        accentBorder = spec.primaryReuseTarget !is AiToolReuseTarget.None,
        onClick = onClick,
        contentPadding = 14.dp,
        modifier = modifier
            .height(166.dp)
            .testTag("tool_card_${spec.id.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.12f))
                            )
                        )
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = toolIconFor(spec.id),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = spec.badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = spec.shortSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.tools_hub_prompt_count, spec.presets.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = glass.subtleText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun HistoryToolFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .testTag("tools_history_filter_${label.lowercase().replace(" ", "_")}")
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(if (selected) glass.accentCyan.copy(alpha = 0.22f) else glass.glassFillTop)
            .border(
                BorderStroke(
                    1.dp,
                    if (selected) glass.accentCyan.copy(alpha = 0.65f) else glass.glassBorderTopLeft
                ),
                shape
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.onSurface else glass.subtleText
        )
    }
}

@Composable
private fun ToolHistoryCard(
    entry: ToolHistoryEntry,
    onReopen: () -> Unit,
    onDelete: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val spec = remember(entry.toolId) { com.pikaa.ai.domain.model.AiToolCatalog.byId(entry.toolId) }
    val accent = remember(spec.accentHex) { parseToolAccentColor(spec.accentHex) }
    val timeLabel = remember(entry.createdAt) {
        com.pikaa.ai.ui.components.FastDateFormatter.format("MMM d · h:mm a", entry.createdAt)
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        onClick = onReopen,
        contentPadding = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tool_history_item_${entry.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = toolIconFor(entry.toolId),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.toolId.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent
                    )
                    if (entry.optionUsed.isNotBlank()) {
                        Text(
                            text = "· ${entry.optionUsed}",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.outputPreview.isNotBlank()) {
                    Text(
                        text = entry.outputPreview.replace("\n", " "),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.subtleText.copy(alpha = 0.8f)
                    )
                    if (!entry.conversationId.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Chat,
                                contentDescription = null,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = stringResource(R.string.tools_hub_reopen_chat),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentCyan
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .testTag("tool_history_delete_${entry.id}")
                    .minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_tool_history),
                    tint = glass.subtleText,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

internal fun toolIconFor(toolId: AiToolId): ImageVector = when (toolId) {
    AiToolId.TRANSLATOR -> Icons.Rounded.Translate
    AiToolId.SUMMARIZER -> Icons.Rounded.Summarize
    AiToolId.WRITING_ASSISTANT -> Icons.Rounded.EditNote
    AiToolId.MATH_SOLVER -> Icons.Rounded.Calculate
    AiToolId.GRAMMAR_CHECKER -> Icons.Rounded.Spellcheck
    AiToolId.PDF_ASSISTANT -> Icons.Rounded.PictureAsPdf
    AiToolId.IMAGE_AI -> Icons.Rounded.AutoFixHigh
    AiToolId.CODING_ASSISTANT -> Icons.Rounded.Code
    AiToolId.QUIZ_GENERATOR -> Icons.Rounded.Quiz
    AiToolId.RESEARCH_ASSISTANT -> Icons.Rounded.TravelExplore
}

internal fun parseToolAccentColor(hex: String): Color {
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }
        .getOrElse { Color(0xFF56C8FF) }
}
