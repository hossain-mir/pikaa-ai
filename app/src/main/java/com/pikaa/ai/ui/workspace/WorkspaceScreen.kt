package com.pikaa.ai.ui.workspace

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.data.assistant.AndroidAssistantExecutor
import com.pikaa.ai.domain.model.AutosaveStatus
import com.pikaa.ai.domain.model.WorkspaceAiAction
import com.pikaa.ai.domain.model.WorkspaceFolder
import com.pikaa.ai.domain.model.WorkspaceItem
import com.pikaa.ai.domain.model.WorkspaceItemType
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.MarkdownMessageContent
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleLiveStatus
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AutosaveGreen = Color(0xFF22C55E)

@Composable
fun WorkspaceScreen(
    viewModel: WorkspaceViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showNewItemDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var deletingItem by remember { mutableStateOf<WorkspaceItem?>(null) }
    var deletingFolder by remember { mutableStateOf<WorkspaceFolder?>(null) }
    var pendingExportText by remember { mutableStateOf("") }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/*")
    ) { uri ->
        if (uri != null && pendingExportText.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(pendingExportText.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    withContext(Dispatchers.Main) {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Workspace item exported to device.")
                    }
                }
            }
        }
    }

    // Intercept system back when an item is open on compact handheld layout
    BackHandler(enabled = uiState.activeItemId != null) {
        viewModel.closeEditor()
    }

    fun exportActiveItem(asMarkdown: Boolean) {
        val (fileName, content) = viewModel.buildActiveItemExport(asMarkdown = asMarkdown)
        pendingExportText = content
        createDocumentLauncher.launch(fileName)
    }

    fun shareActiveItem(asMarkdown: Boolean) {
        val (fileName, content) = viewModel.buildActiveItemExport(asMarkdown = asMarkdown)
        AndroidAssistantExecutor.shareTextAsFile(
            context = context,
            content = content,
            filePrefix = fileName.substringBeforeLast('.')
        )
    }

    fun copyActiveItemToClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(
            ClipData.newPlainText(uiState.editorTitle.ifBlank { "Novexa Workspace" }, uiState.editorContent)
        )
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("Copied workspace content to clipboard.")
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .testTag("workspace_screen")
    ) {
        val isExpandedLayout = maxWidth >= 760.dp

        if (isExpandedLayout) {
            // Canonical List-Detail split view for tablets / foldables
            Row(modifier = Modifier.fillMaxSize()) {
                WorkspaceBrowserPane(
                    uiState = uiState,
                    onBack = onNavigateBack,
                    onSelectFolder = viewModel::selectFolder,
                    onSelectTypeFilter = viewModel::selectTypeFilter,
                    onSearchQueryChanged = viewModel::onSearchQueryChanged,
                    onOpenItem = viewModel::openWorkspaceItem,
                    onTogglePin = viewModel::toggleListItemPinned,
                    onToggleFavorite = viewModel::toggleListItemFavorite,
                    onDeleteItem = { deletingItem = it },
                    onDeleteFolder = { deletingFolder = it },
                    onNewFolderClick = { showNewFolderDialog = true },
                    onNewItemClick = { showNewItemDialog = true },
                    modifier = Modifier
                        .width(340.dp)
                        .fillMaxHeight()
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    if (uiState.activeItemId != null) {
                        WorkspaceEditorPane(
                            uiState = uiState,
                            showBackButton = false,
                            onCloseEditor = viewModel::closeEditor,
                            onTitleChange = viewModel::onEditorTitleChanged,
                            onContentChange = viewModel::onEditorContentChanged,
                            onItemTypeChange = viewModel::onEditorItemTypeChanged,
                            onFolderChange = viewModel::onEditorFolderChanged,
                            onLanguageTagChange = viewModel::onEditorLanguageTagChanged,
                            onTogglePin = viewModel::toggleActiveItemPinned,
                            onToggleFavorite = viewModel::toggleActiveItemFavorite,
                            onAiPromptChange = viewModel::onAiPromptChanged,
                            onSubmitAiInstruction = viewModel::submitCustomAiInstruction,
                            onQuickAiAction = viewModel::triggerQuickAiAction,
                            onStopAi = viewModel::stopAiGeneration,
                            onUndoAi = viewModel::undoLastAiRevision,
                            onDismissAiBanner = viewModel::dismissAiMessages,
                            onCopy = ::copyActiveItemToClipboard,
                            onExportMarkdown = { exportActiveItem(true) },
                            onExportText = { exportActiveItem(false) },
                            onShareFile = { shareActiveItem(true) }
                        )
                    } else {
                        WorkspaceEmptyDetailPlaceholder(
                            onNewItemClick = { showNewItemDialog = true }
                        )
                    }
                }
            }
        } else {
            // Compact mobile view: switches cleanly between Browser and full-screen Liquid Glass Editor
            if (uiState.activeItemId == null) {
                WorkspaceBrowserPane(
                    uiState = uiState,
                    onBack = onNavigateBack,
                    onSelectFolder = viewModel::selectFolder,
                    onSelectTypeFilter = viewModel::selectTypeFilter,
                    onSearchQueryChanged = viewModel::onSearchQueryChanged,
                    onOpenItem = viewModel::openWorkspaceItem,
                    onTogglePin = viewModel::toggleListItemPinned,
                    onToggleFavorite = viewModel::toggleListItemFavorite,
                    onDeleteItem = { deletingItem = it },
                    onDeleteFolder = { deletingFolder = it },
                    onNewFolderClick = { showNewFolderDialog = true },
                    onNewItemClick = { showNewItemDialog = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                WorkspaceEditorPane(
                    uiState = uiState,
                    showBackButton = true,
                    onCloseEditor = viewModel::closeEditor,
                    onTitleChange = viewModel::onEditorTitleChanged,
                    onContentChange = viewModel::onEditorContentChanged,
                    onItemTypeChange = viewModel::onEditorItemTypeChanged,
                    onFolderChange = viewModel::onEditorFolderChanged,
                    onLanguageTagChange = viewModel::onEditorLanguageTagChanged,
                    onTogglePin = viewModel::toggleActiveItemPinned,
                    onToggleFavorite = viewModel::toggleActiveItemFavorite,
                    onAiPromptChange = viewModel::onAiPromptChanged,
                    onSubmitAiInstruction = viewModel::submitCustomAiInstruction,
                    onQuickAiAction = viewModel::triggerQuickAiAction,
                    onStopAi = viewModel::stopAiGeneration,
                    onUndoAi = viewModel::undoLastAiRevision,
                    onDismissAiBanner = viewModel::dismissAiMessages,
                    onCopy = ::copyActiveItemToClipboard,
                    onExportMarkdown = { exportActiveItem(true) },
                    onExportText = { exportActiveItem(false) },
                    onShareFile = { shareActiveItem(true) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    if (showNewItemDialog) {
        CreateWorkspaceItemDialog(
            folders = uiState.folders,
            initialFolderId = uiState.selectedFolderId,
            onDismiss = { showNewItemDialog = false },
            onCreate = { title, type, folderId, tag, aiPrompt ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showNewItemDialog = false
                viewModel.createAndOpenItem(
                    title = title,
                    itemType = type,
                    folderId = folderId,
                    languageOrTag = tag,
                    initialAiPrompt = aiPrompt
                )
            }
        )
    }

    if (showNewFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showNewFolderDialog = false },
            onCreate = { name, desc ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showNewFolderDialog = false
                viewModel.createFolder(name = name, description = desc)
            }
        )
    }

    deletingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete workspace item?") },
            text = {
                Text("\"${item.title}\" (${item.itemType.displayName}) will be permanently removed from this device.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteWorkspaceItem(item.id)
                        deletingItem = null
                    },
                    modifier = Modifier.testTag("workspace_confirm_delete_item")
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    deletingFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { deletingFolder = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete project folder?") },
            text = {
                Text("Folder \"${folder.name}\" will be removed. Items inside it will be kept safely in All Projects.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteFolder(folder.id)
                        deletingFolder = null
                    },
                    modifier = Modifier.testTag("workspace_confirm_delete_folder")
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingFolder = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun WorkspaceBrowserPane(
    uiState: WorkspaceUiState,
    onBack: () -> Unit,
    onSelectFolder: (String?) -> Unit,
    onSelectTypeFilter: (WorkspaceItemType?) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onOpenItem: (WorkspaceItem) -> Unit,
    onTogglePin: (WorkspaceItem) -> Unit,
    onToggleFavorite: (WorkspaceItem) -> Unit,
    onDeleteItem: (WorkspaceItem) -> Unit,
    onDeleteFolder: (WorkspaceFolder) -> Unit,
    onNewFolderClick: () -> Unit,
    onNewItemClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassCard(
                    shape = CircleShape,
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("workspace_back_button")
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Column {
                    Text(
                        text = stringResource(R.string.workspace_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.accessibleHeading()
                    )
                    Text(
                        text = "${uiState.allItems.size} items · ${uiState.folders.size} project folders",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentCyan
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassCard(
                    shape = CircleShape,
                    onClick = onNewFolderClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("workspace_new_folder_button")
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.CreateNewFolder,
                            contentDescription = stringResource(R.string.workspace_new_folder_action),
                            tint = glass.accentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                LiquidGlassCard(
                    shape = CircleShape,
                    accentBorder = true,
                    onClick = onNewItemClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("workspace_new_item_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(primary, glass.accentCyan)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.workspace_new_item_action),
                            tint = glass.userBubbleText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Search Bar
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchQueryChanged,
            placeholder = { Text(stringResource(R.string.workspace_search_placeholder)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = glass.accentCyan
                )
            },
            trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { onSearchQueryChanged("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = glass.subtleText
                        )
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("workspace_search_input")
        )

        // Organized Project Folders Strip
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.workspace_folders_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentCyan,
                    modifier = Modifier.accessibleHeading()
                )
                if (uiState.selectedFolderId != null) {
                    uiState.folders.firstOrNull { it.id == uiState.selectedFolderId }?.let { activeFolder ->
                        Text(
                            text = "Delete \"${activeFolder.name}\"",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onDeleteFolder(activeFolder) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("workspace_delete_active_folder")
                        )
                    }
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                item {
                    FolderFilterChip(
                        name = "All Projects",
                        count = uiState.allItems.size,
                        selected = uiState.selectedFolderId == null,
                        onClick = { onSelectFolder(null) },
                        testTag = "workspace_folder_all"
                    )
                }
                items(uiState.folders, key = { it.id }) { folder ->
                    val count = uiState.allItems.count { it.folderId == folder.id }
                    FolderFilterChip(
                        name = folder.name,
                        count = count,
                        selected = uiState.selectedFolderId == folder.id,
                        onClick = { onSelectFolder(folder.id) },
                        testTag = "workspace_folder_${folder.id}"
                    )
                }
            }
        }

        // Content Type Filter Chips (Document, Note, Code, Draft, Summary)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            item {
                val allSelected = uiState.selectedTypeFilter == null
                TypeFilterPill(
                    label = "All Types",
                    selected = allSelected,
                    onClick = { onSelectTypeFilter(null) },
                    testTag = "workspace_type_all"
                )
            }
            items(WorkspaceItemType.entries, key = { it.name }) { type ->
                TypeFilterPill(
                    label = type.displayName,
                    selected = uiState.selectedTypeFilter == type,
                    onClick = { onSelectTypeFilter(type) },
                    testTag = "workspace_type_${type.name.lowercase()}"
                )
            }
        }

        // Workspace Items Feed
        if (uiState.filteredItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassCard(
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 24.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.workspace_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.workspace_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                        Button(
                            onClick = onNewItemClick,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primary,
                                contentColor = glass.userBubbleText
                            ),
                            modifier = Modifier.testTag("workspace_empty_create_button")
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.workspace_new_item_action))
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("workspace_items_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(uiState.filteredItems, key = { it.id }) { item ->
                    val folderName = uiState.folders.firstOrNull { it.id == item.folderId }?.name
                    WorkspaceItemCard(
                        item = item,
                        folderName = folderName,
                        isSelected = item.id == uiState.activeItemId,
                        onClick = { onOpenItem(item) },
                        onTogglePin = { onTogglePin(item) },
                        onToggleFavorite = { onToggleFavorite(item) },
                        onDelete = { onDeleteItem(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkspaceItemCard(
    item: WorkspaceItem,
    folderName: String?,
    isSelected: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val timeStr = remember(item.updatedAt) {
        com.pikaa.ai.ui.components.FastDateFormatter.format("MMM d, HH:mm", item.updatedAt)
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        accentBorder = isSelected || item.isPinned,
        onClick = onClick,
        contentPadding = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workspace_item_card_${item.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    WorkspaceTypeBadge(itemType = item.itemType)
                    if (!folderName.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(glass.codeSurface)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = folderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.subtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (item.languageOrTag.isNotBlank()) {
                        Text(
                            text = item.languageOrTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .accessibleFocusRing(CircleShape)
                    ) {
                        Icon(
                            imageVector = if (item.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (item.isPinned) "Unpin item" else "Pin item",
                            tint = if (item.isPinned) glass.accentCyan else glass.subtleText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .accessibleFocusRing(CircleShape)
                    ) {
                        Icon(
                            imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (item.isFavorite) "Remove from favorites" else "Favorite item",
                            tint = if (item.isFavorite) Color(0xFFFBBF24) else glass.subtleText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .accessibleFocusRing(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete item",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = item.content.ifBlank { "Empty ${item.itemType.displayName.lowercase()} — tap to edit or ask AI to write." },
                style = if (item.itemType == WorkspaceItemType.CODE) {
                    MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                } else {
                    MaterialTheme.typography.bodySmall
                },
                color = glass.subtleText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.wordCount} words · ${item.charCount} chars · Rev #${item.revisionCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText
                )
                Text(
                    text = timeStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentCyan
                )
            }
        }
    }
}

@Composable
private fun WorkspaceEditorPane(
    uiState: WorkspaceUiState,
    showBackButton: Boolean,
    onCloseEditor: () -> Unit,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onItemTypeChange: (WorkspaceItemType) -> Unit,
    onFolderChange: (String?) -> Unit,
    onLanguageTagChange: (String) -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAiPromptChange: (String) -> Unit,
    onSubmitAiInstruction: (Boolean) -> Unit,
    onQuickAiAction: (WorkspaceAiAction) -> Unit,
    onStopAi: () -> Unit,
    onUndoAi: () -> Unit,
    onDismissAiBanner: () -> Unit,
    onCopy: () -> Unit,
    onExportMarkdown: () -> Unit,
    onExportText: () -> Unit,
    onShareFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    var isPreviewMode by remember(uiState.activeItemId) { mutableStateOf(false) }
    var showFolderDropdown by remember { mutableStateOf(false) }
    var showTypeDropdown by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }

    val activeFolderName = uiState.folders.firstOrNull { it.id == uiState.editorFolderId }?.name ?: "Unassigned"

    Column(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("workspace_editor_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Editor Top Bar with Autosave Badge, Preview Toggle, Undo, and Export/Share Menu
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (showBackButton) {
                    LiquidGlassCard(
                        shape = CircleShape,
                        onClick = onCloseEditor,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("workspace_editor_back_button")
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Autosave Pill
                val autosaveShape = RoundedCornerShape(50)
                val autosaveTint = when (uiState.autosaveStatus) {
                    AutosaveStatus.SAVED, AutosaveStatus.IDLE -> AutosaveGreen
                    AutosaveStatus.SAVING, AutosaveStatus.TYPING -> glass.accentCyan
                }
                Row(
                    modifier = Modifier
                        .clip(autosaveShape)
                        .background(autosaveTint.copy(alpha = 0.14f))
                        .border(BorderStroke(1.dp, autosaveTint.copy(alpha = 0.5f)), autosaveShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("workspace_autosave_badge"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudDone,
                        contentDescription = null,
                        tint = autosaveTint,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${uiState.autosaveStatus.displayLabel} · Rev #${uiState.editorRevisionCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = autosaveTint
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (uiState.previousContentSnapshot != null && !uiState.isAiGenerating) {
                    IconButton(
                        onClick = onUndoAi,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("workspace_undo_ai_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Undo,
                            contentDescription = "Undo AI revision",
                            tint = glass.accentCyan
                        )
                    }
                }

                // Edit / Rendered Preview Toggle
                LiquidGlassCard(
                    shape = RoundedCornerShape(14.dp),
                    accentBorder = isPreviewMode,
                    onClick = { isPreviewMode = !isPreviewMode },
                    contentPadding = 10.dp,
                    modifier = Modifier.testTag("workspace_toggle_preview_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isPreviewMode) Icons.Outlined.EditNote else Icons.Outlined.Visibility,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isPreviewMode) "Edit" else "Preview",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("workspace_copy_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Copy content",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { showExportMenu = true },
                        modifier = Modifier.testTag("workspace_export_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.IosShare,
                            contentDescription = "Export or share",
                            tint = glass.accentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showExportMenu,
                        onDismissRequest = { showExportMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Export Markdown (.md)") },
                            leadingIcon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                onExportMarkdown()
                            },
                            modifier = Modifier.testTag("workspace_export_md")
                        )
                        DropdownMenuItem(
                            text = { Text("Export Plain Text (.txt)") },
                            leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                onExportText()
                            },
                            modifier = Modifier.testTag("workspace_export_txt")
                        )
                        DropdownMenuItem(
                            text = { Text("Share File via Share Sheet") },
                            leadingIcon = { Icon(Icons.Outlined.IosShare, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                onShareFile()
                            },
                            modifier = Modifier.testTag("workspace_share_file")
                        )
                    }
                }
            }
        }

        // Metadata Bar: Type selector, Folder selector, Language/Tag, Pin & Favorite
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Item Type Dropdown Pill
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(primary.copy(alpha = 0.2f))
                        .border(BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.5f)), RoundedCornerShape(10.dp))
                        .clickable { showTypeDropdown = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("workspace_editor_type_selector"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = uiState.editorItemType.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.accentCyan
                    )
                }
                DropdownMenu(
                    expanded = showTypeDropdown,
                    onDismissRequest = { showTypeDropdown = false }
                ) {
                    WorkspaceItemType.entries.forEach { type ->
                        DropdownMenuItem(
                            text = { Text(type.displayName) },
                            onClick = {
                                showTypeDropdown = false
                                onItemTypeChange(type)
                            }
                        )
                    }
                }
            }

            // Project Folder Dropdown Pill
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(glass.codeSurface)
                        .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(10.dp))
                        .clickable { showFolderDropdown = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("workspace_editor_folder_selector"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = activeFolderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DropdownMenu(
                    expanded = showFolderDropdown,
                    onDismissRequest = { showFolderDropdown = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Unassigned") },
                        onClick = {
                            showFolderDropdown = false
                            onFolderChange(null)
                        }
                    )
                    uiState.folders.forEach { folder ->
                        DropdownMenuItem(
                            text = { Text(folder.name) },
                            onClick = {
                                showFolderDropdown = false
                                onFolderChange(folder.id)
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "${uiState.editorWordCount} words · ${uiState.editorCharCount} chars",
                style = MaterialTheme.typography.labelSmall,
                color = glass.subtleText
            )
        }

        // AI Status or Error Banner
        AnimatedVisibility(
            visible = uiState.aiStatusBanner != null || uiState.aiErrorMessage != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val isErr = uiState.aiErrorMessage != null
            val bannerColor = if (isErr) MaterialTheme.colorScheme.error else glass.accentCyan
            val bannerText = uiState.aiErrorMessage ?: uiState.aiStatusBanner.orEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .accessibleLiveStatus(assertive = isErr)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bannerColor.copy(alpha = 0.14f))
                    .border(BorderStroke(1.dp, bannerColor.copy(alpha = 0.45f)), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isErr) Icons.Outlined.ErrorOutline else Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = bannerColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = bannerText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismissAiBanner,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .accessibleFocusRing(CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_dismiss),
                        tint = glass.subtleText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Main Editable Title & Document/Code Canvas Card
        LiquidGlassCard(
            shape = RoundedCornerShape(22.dp),
            elevated = true,
            accentBorder = uiState.isAiGenerating,
            contentPadding = 16.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Editable Title Input
                BasicTextField(
                    value = uiState.editorTitle,
                    onValueChange = onTitleChange,
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(glass.accentCyan),
                    singleLine = true,
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (uiState.editorTitle.isEmpty()) {
                                Text(
                                    text = uiState.editorItemType.defaultTitlePrefix,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = glass.subtleText.copy(alpha = 0.6f)
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workspace_editor_title_input")
                )

                HorizontalDivider(color = glass.divider)

                // Editable Body or Rendered Markdown/Code Preview
                if (isPreviewMode) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .testTag("workspace_editor_preview_content")
                    ) {
                        val previewMarkdown = if (uiState.editorItemType == WorkspaceItemType.CODE &&
                            !uiState.editorContent.contains("```")
                        ) {
                            "```${uiState.editorLanguageOrTag.lowercase()}\n${uiState.editorContent}\n```"
                        } else {
                            uiState.editorContent.ifBlank { "_Nothing to preview yet._" }
                        }
                        MarkdownMessageContent(
                            markdown = previewMarkdown,
                            textColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    val bodyStyle = if (uiState.editorItemType == WorkspaceItemType.CODE) {
                        MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontFamily = FontFamily.Monospace
                        )
                    } else {
                        MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    BasicTextField(
                        value = uiState.editorContent,
                        onValueChange = onContentChange,
                        textStyle = bodyStyle,
                        cursorBrush = SolidColor(glass.accentCyan),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                if (uiState.editorContent.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.workspace_editor_body_placeholder),
                                        style = bodyStyle.copy(color = glass.subtleText.copy(alpha = 0.6f))
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("workspace_editor_body_input")
                    )
                }
            }
        }

        // AI Workspace Co-Creator & Revision Dock
        LiquidGlassCard(
            shape = RoundedCornerShape(20.dp),
            accentBorder = true,
            contentPadding = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("workspace_ai_dock")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "AI Co-Writer & Reviser",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = uiState.activeProviderLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentCyan
                    )
                }

                // One-Tap Quick AI Revision Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(WorkspaceAiAction.entries, key = { it.name }) { action ->
                        val chipShape = RoundedCornerShape(50)
                        Row(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(glass.codeSurface)
                                .border(BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.45f)), chipShape)
                                .clickable(enabled = !uiState.isAiGenerating) {
                                    onQuickAiAction(action)
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .testTag("workspace_ai_action_${action.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Custom AI Create / Revise Prompt Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.aiPromptText,
                        onValueChange = onAiPromptChange,
                        placeholder = {
                            Text(
                                text = if (uiState.editorContent.isBlank()) {
                                    "Ask AI to draft this ${uiState.editorItemType.displayName.lowercase()}…"
                                } else {
                                    "Ask AI to revise, translate, add examples, or refactor…"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("workspace_ai_prompt_input")
                    )

                    if (uiState.isAiGenerating) {
                        LiquidGlassCard(
                            shape = CircleShape,
                            accentBorder = true,
                            onClick = onStopAi,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("workspace_ai_stop_button")
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.dp,
                                    color = glass.accentCyan
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop AI",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = { onSubmitAiInstruction(true) },
                            enabled = uiState.aiPromptText.isNotBlank(),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primary,
                                contentColor = glass.userBubbleText
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("workspace_ai_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Run AI",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceEmptyDetailPlaceholder(
    onNewItemClick: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassCard(
            shape = RoundedCornerShape(26.dp),
            contentPadding = 28.dp,
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.EditNote,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(42.dp)
                )
                Text(
                    text = "Select or Create a Workspace Artifact",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Choose any document, note, code file, draft, or summary from the left pane, or create a new one with AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText
                )
                OutlinedButton(
                    onClick = onNewItemClick,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create Workspace Item")
                }
            }
        }
    }
}

@Composable
private fun FolderFilterChip(
    name: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(
                if (selected) {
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
                    if (selected) glass.accentCyan else glass.glassBorderTopLeft
                ),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (selected) Icons.Outlined.FolderOpen else Icons.Outlined.Folder,
            contentDescription = null,
            tint = if (selected) glass.userBubbleText else glass.accentCyan,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "$name ($count)",
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) glass.userBubbleText else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TypeFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val glass = LocalPikaaGlass.current
    val secondary = MaterialTheme.colorScheme.secondary
    val shape = RoundedCornerShape(50)

    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) glass.userBubbleText else glass.subtleText,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) secondary else glass.codeSurface)
            .border(
                BorderStroke(1.dp, if (selected) glass.accentCyan else glass.glassBorderTopLeft),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag)
    )
}

@Composable
private fun WorkspaceTypeBadge(itemType: WorkspaceItemType) {
    val glass = LocalPikaaGlass.current
    val (icon, tint) = when (itemType) {
        WorkspaceItemType.DOCUMENT -> Icons.Outlined.Description to glass.accentCyan
        WorkspaceItemType.NOTE -> Icons.Outlined.EditNote to MaterialTheme.colorScheme.primary
        WorkspaceItemType.CODE -> Icons.Rounded.Code to Color(0xFF38BDF8)
        WorkspaceItemType.DRAFT -> Icons.Outlined.AutoAwesome to MaterialTheme.colorScheme.secondary
        WorkspaceItemType.SUMMARY -> Icons.Outlined.Summarize to AutosaveGreen
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(BorderStroke(0.8.dp, tint.copy(alpha = 0.45f)), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = itemType.badgeLabel,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}

@Composable
private fun CreateWorkspaceItemDialog(
    folders: List<WorkspaceFolder>,
    initialFolderId: String?,
    onDismiss: () -> Unit,
    onCreate: (title: String, type: WorkspaceItemType, folderId: String?, tag: String, aiPrompt: String) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary

    var selectedType by remember { mutableStateOf(WorkspaceItemType.DOCUMENT) }
    var titleInput by remember { mutableStateOf("") }
    var selectedFolderId by remember { mutableStateOf(initialFolderId) }
    var tagInput by remember { mutableStateOf("Markdown") }
    var aiPromptInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "New Workspace Artifact",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "ARTIFACT TYPE",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WorkspaceItemType.entries, key = { it.name }) { type ->
                        val isSelected = selectedType == type
                        Text(
                            text = type.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) glass.userBubbleText else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (isSelected) primary else glass.codeSurface)
                                .border(
                                    BorderStroke(1.dp, if (isSelected) glass.accentCyan else glass.glassBorderTopLeft),
                                    RoundedCornerShape(50)
                                )
                                .clickable {
                                    selectedType = type
                                    tagInput = when (type) {
                                        WorkspaceItemType.CODE -> "Kotlin"
                                        WorkspaceItemType.DOCUMENT -> "Markdown"
                                        WorkspaceItemType.NOTE -> "Personal"
                                        WorkspaceItemType.DRAFT -> "Blog / Email"
                                        WorkspaceItemType.SUMMARY -> "Research"
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("create_item_type_${type.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Title") },
                    placeholder = { Text(selectedType.defaultTitlePrefix) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_item_title_input")
                )

                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    label = { Text(if (selectedType == WorkspaceItemType.CODE) "Language (e.g. Kotlin, Python, SQL)" else "Category / Tag") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_item_tag_input")
                )

                if (folders.isNotEmpty()) {
                    Text(
                        text = "PROJECT FOLDER",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentCyan
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            val noneSelected = selectedFolderId == null
                            Text(
                                text = "None",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (noneSelected) glass.userBubbleText else glass.subtleText,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (noneSelected) primary else glass.codeSurface)
                                    .clickable { selectedFolderId = null }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        items(folders, key = { it.id }) { folder ->
                            val isSelected = selectedFolderId == folder.id
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) glass.userBubbleText else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) primary else glass.codeSurface)
                                    .clickable { selectedFolderId = folder.id }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = aiPromptInput,
                    onValueChange = { aiPromptInput = it },
                    label = { Text("Optional: Ask AI to generate initial content") },
                    placeholder = { Text("e.g. Write a clean REST client in Kotlin with retry logic…") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_item_ai_prompt_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        titleInput.trim().ifEmpty { selectedType.defaultTitlePrefix },
                        selectedType,
                        selectedFolderId,
                        tagInput.trim(),
                        aiPromptInput.trim()
                    )
                },
                modifier = Modifier.testTag("create_item_confirm_button")
            ) {
                Text(if (aiPromptInput.isNotBlank()) "Create & Generate with AI" else "Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String) -> Unit
) {
    var nameInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("New Project Folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 50) nameInput = it },
                    label = { Text("Folder Name") },
                    placeholder = { Text("e.g. Mobile App Launch, Thesis Research") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_folder_name_input")
                )
                OutlinedTextField(
                    value = descInput,
                    onValueChange = { if (it.length <= 140) descInput = it },
                    label = { Text("Description (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_folder_desc_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(nameInput, descInput) },
                enabled = nameInput.isNotBlank(),
                modifier = Modifier.testTag("create_folder_confirm_button")
            ) {
                Text("Create Folder")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
