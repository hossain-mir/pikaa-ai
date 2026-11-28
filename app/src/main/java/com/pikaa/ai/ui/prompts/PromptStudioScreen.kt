package com.pikaa.ai.ui.prompts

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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.AiToolId
import com.pikaa.ai.domain.model.PromptCategory
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleLiveStatus
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.delay

@Composable
fun PromptStudioScreen(
    viewModel: PromptStudioViewModel,
    onNavigateBack: () -> Unit,
    onRunInChat: (conversationId: String) -> Unit,
    onPrefillChat: (renderedPrompt: String) -> Unit,
    onLaunchInTool: (toolId: AiToolId, renderedPrompt: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val collectionsById = remember(uiState.collections) {
        uiState.collections.associateBy { it.id }
    }

    LaunchedEffect(uiState.statusBanner) {
        if (uiState.statusBanner != null) {
            delay(3200L)
            viewModel.clearStatusBanner()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("prompt_studio_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val gridColumns = if (maxWidth >= 680.dp) 2 else 1

            LazyColumn(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = 880.dp),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 12.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Glass Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassCard(
                            shape = CircleShape,
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .testTag("prompt_studio_back_button")
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_prompt_studio_back),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = stringResource(R.string.prompt_studio_title),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.accessibleHeading()
                                )
                            }
                            Text(
                                text = stringResource(
                                    R.string.prompt_studio_subtitle,
                                    uiState.allTemplates.size,
                                    uiState.collections.size
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // New Custom Prompt CTA
                        val pillShape = RoundedCornerShape(16.dp)
                        Row(
                            modifier = Modifier
                                .testTag("prompt_studio_new_prompt_button")
                                .minimumInteractiveComponentSize()
                                .accessibleFocusRing(pillShape)
                                .clip(pillShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            glass.accentCyan
                                        )
                                    )
                                )
                                .clickable(role = Role.Button) { viewModel.openNewPromptEditor() }
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = glass.userBubbleText,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = stringResource(R.string.prompt_studio_new_action),
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.userBubbleText
                            )
                        }
                    }
                }

                // Status Banner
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

                // Search Bar
                item {
                    PromptGlassSearchBar(
                        query = uiState.searchQuery,
                        onQueryChanged = viewModel::onSearchQueryChanged
                    )
                }

                // Favorites + Categories Filter Strip
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        item(key = "filter_favorites") {
                            val favSelected = uiState.favoritesOnly
                            val chipShape = RoundedCornerShape(14.dp)
                            Row(
                                modifier = Modifier
                                    .testTag("prompt_filter_favorites")
                                    .accessibleSelectable(
                                        selected = favSelected,
                                        label = stringResource(R.string.prompt_studio_favorites_chip, uiState.favoriteCount),
                                        itemRole = Role.Checkbox
                                    )
                                    .accessibleFocusRing(chipShape)
                                    .clip(chipShape)
                                    .background(
                                        if (favSelected) Color(0xFFFBBF24).copy(alpha = 0.22f)
                                        else glass.glassFillTop
                                    )
                                    .border(
                                        BorderStroke(
                                            1.dp,
                                            if (favSelected) Color(0xFFFBBF24).copy(alpha = 0.72f)
                                            else glass.glassBorderTopLeft
                                        ),
                                        chipShape
                                    )
                                    .clickable(role = Role.Checkbox) { viewModel.toggleFavoritesFilter() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (favSelected) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = null,
                                    tint = if (favSelected) Color(0xFFFBBF24) else glass.subtleText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.prompt_studio_favorites_chip, uiState.favoriteCount),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (favSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (favSelected) MaterialTheme.colorScheme.onSurface else glass.subtleText
                                )
                            }
                        }

                        items(PromptCategory.entries, key = { it.name }) { category ->
                            val selected = category == uiState.selectedCategory
                            val chipShape = RoundedCornerShape(14.dp)
                            Box(
                                modifier = Modifier
                                    .testTag("prompt_cat_${category.name.lowercase()}")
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

                // Reusable Collections Section
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.prompt_studio_collections_header),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.subtleText,
                                modifier = Modifier.accessibleHeading()
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (uiState.selectedCollectionId != null) {
                                    TextButton(
                                        onClick = { viewModel.selectCollection(null) },
                                        modifier = Modifier.testTag("prompt_clear_collection_filter")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.prompt_studio_all_collections),
                                            color = glass.accentCyan
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = viewModel::openNewCollectionDialog,
                                    modifier = Modifier.testTag("prompt_new_collection_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CreateNewFolder,
                                        contentDescription = null,
                                        tint = glass.accentCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.prompt_studio_new_collection),
                                        color = glass.accentCyan
                                    )
                                }
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            items(uiState.collections, key = { it.id }) { collection ->
                                PromptCollectionCard(
                                    collection = collection,
                                    promptCount = uiState.collectionCounts[collection.id] ?: 0,
                                    selected = uiState.selectedCollectionId == collection.id,
                                    onClick = { viewModel.selectCollection(collection.id) },
                                    onEdit = { viewModel.openEditCollectionDialog(collection) },
                                    onDelete = { viewModel.deleteCollection(collection) }
                                )
                            }
                        }
                    }
                }

                // Templates Section Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(
                                R.string.prompt_studio_templates_count,
                                uiState.filteredTemplates.size
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.accessibleHeading()
                        )
                        if (uiState.searchQuery.isNotBlank() ||
                            uiState.selectedCategory != PromptCategory.ALL ||
                            uiState.selectedCollectionId != null ||
                            uiState.favoritesOnly
                        ) {
                            TextButton(
                                onClick = viewModel::clearFilters,
                                modifier = Modifier.testTag("prompt_reset_filters_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.prompt_studio_reset_filters),
                                    color = glass.accentCyan
                                )
                            }
                        }
                    }
                }

                // Templates List / Adaptive Grid
                if (uiState.filteredTemplates.isEmpty()) {
                    item {
                        LiquidGlassCard(
                            contentPadding = 22.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = stringResource(R.string.prompt_studio_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.prompt_studio_empty_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = viewModel::clearFilters) {
                                        Text(stringResource(R.string.prompt_studio_reset_filters))
                                    }
                                    Button(onClick = { viewModel.openNewPromptEditor() }) {
                                        Text(stringResource(R.string.prompt_studio_create_custom_cta))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val rows = uiState.filteredTemplates.chunked(gridColumns)
                    items(rows, key = { row -> row.joinToString("_") { it.id } }) { rowTemplates ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowTemplates.forEach { template ->
                                val colName = template.collectionId?.let { collectionsById[it]?.name }
                                PromptTemplateCard(
                                    template = template,
                                    collectionName = colName,
                                    onOpenPreview = { viewModel.openPreview(template) },
                                    onToggleFavorite = { viewModel.toggleFavorite(template) },
                                    onEdit = { viewModel.openEditPromptEditor(template) },
                                    onDuplicate = { viewModel.duplicateTemplate(template) },
                                    onDelete = { viewModel.deleteTemplate(template) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(gridColumns - rowTemplates.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    // Live Variable Filler, Preview, Optimizer & Launch Sheet
    val preview = uiState.previewState
    if (preview != null) {
        PromptPreviewAndLaunchSheet(
            state = preview,
            activeProviderLabel = uiState.activeProviderLabel,
            onDismiss = viewModel::closePreview,
            onToggleFavorite = { viewModel.toggleFavorite(preview.template) },
            onEdit = { viewModel.openEditPromptEditor(preview.template) },
            onVariableChanged = viewModel::onPreviewVariableChanged,
            onSelectTool = viewModel::onPreviewTargetToolSelected,
            onOptimize = viewModel::optimizePreviewPrompt,
            onSaveOptimized = viewModel::saveOptimizedPreviewAsTemplate,
            onRunInChat = {
                viewModel.launchPreviewInChat(
                    autoSend = true,
                    onRunInChat = onRunInChat,
                    onPrefillChat = onPrefillChat
                )
            },
            onPrefillChat = {
                viewModel.launchPreviewInChat(
                    autoSend = false,
                    onRunInChat = onRunInChat,
                    onPrefillChat = onPrefillChat
                )
            },
            onLaunchInTool = { toolId ->
                viewModel.launchPreviewInTool(toolId, onLaunchInTool)
            }
        )
    }

    // Custom Prompt Creator & Editor Sheet
    val editor = uiState.editorState
    if (editor != null) {
        PromptEditorSheet(
            state = editor,
            collections = uiState.collections,
            onUpdate = viewModel::updateEditor,
            onInsertVariable = viewModel::insertVariableSnippet,
            onOptimizeDraft = viewModel::optimizeEditorDraft,
            onApplyOptimized = viewModel::applyOptimizedEditorDraft,
            onDismissOptimized = viewModel::dismissOptimizedEditorDraft,
            onSave = viewModel::savePromptFromEditor,
            onDismiss = viewModel::closePromptEditor
        )
    }

    // Collection Creator / Editor Dialog
    val colEditor = uiState.collectionEditorState
    if (colEditor != null) {
        PromptCollectionDialog(
            state = colEditor,
            onUpdate = viewModel::updateCollectionEditor,
            onDismiss = viewModel::closeCollectionDialog,
            onSave = viewModel::saveCollectionFromEditor
        )
    }
}

@Composable
private fun PromptGlassSearchBar(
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
                        text = stringResource(R.string.prompt_studio_search_placeholder),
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
                        .testTag("prompt_studio_search_input")
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChanged("") },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("prompt_studio_search_clear")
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
