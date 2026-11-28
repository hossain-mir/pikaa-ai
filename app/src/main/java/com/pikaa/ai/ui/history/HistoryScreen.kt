package com.pikaa.ai.ui.history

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
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.ChatCategory
import com.pikaa.ai.domain.model.Conversation
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onOpenChat: (conversationId: String) -> Unit,
    onStartNewChat: () -> Unit,
    onOpenGlobalSearch: () -> Unit = {},
    bottomNavOverlayPadding: Dp,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val deletedMsg = stringResource(R.string.history_deleted_snackbar)
    val renamedMsg = stringResource(R.string.history_renamed_snackbar)
    val pinnedMsg = stringResource(R.string.history_pinned_snackbar)
    val unpinnedMsg = stringResource(R.string.history_unpinned_snackbar)
    val favoritedMsg = stringResource(R.string.history_favorited_snackbar)
    val unfavoritedMsg = stringResource(R.string.history_unfavorited_snackbar)
    val tagUpdatedMsg = stringResource(R.string.history_tag_updated_snackbar)

    var renameTarget by remember { mutableStateOf<Conversation?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Conversation?>(null) }
    var categoryTarget by remember { mutableStateOf<Conversation?>(null) }

    fun showFeedback(msg: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("history_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Header with saved badge and quick New Chat button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.history_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.accessibleHeading()
                        )
                        if (uiState.conversations.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(glass.badgePendingBg)
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.history_count_badge, uiState.conversations.size),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.badgePendingText
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.history_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.subtleText
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassCard(
                        shape = CircleShape,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenGlobalSearch()
                        },
                        modifier = Modifier
                            .testTag("history_global_search_button")
                            .size(48.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.cd_open_global_search),
                                tint = glass.accentCyan,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    LiquidGlassCard(
                        shape = CircleShape,
                        accentBorder = true,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onStartNewChat()
                        },
                        modifier = Modifier
                            .testTag("history_new_chat_button")
                            .size(48.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_new_chat),
                                tint = glass.accentCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Liquid Glass Search Field
            HistorySearchField(
                query = uiState.searchQuery,
                onQueryChange = viewModel::onSearchQueryChanged
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Filter Tabs: All / Pinned / Favorites + Category Tag Pills
            HistoryFilterBar(
                selectedTab = uiState.selectedTab,
                selectedCategory = uiState.selectedCategory,
                onSelectTab = { tab ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onSelectFilterTab(tab)
                },
                onSelectCategory = { category ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onSelectCategory(category)
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            val hasActiveFilters = uiState.searchQuery.isNotBlank() ||
                uiState.selectedTab != HistoryFilterTab.ALL ||
                uiState.selectedCategory != null

            if (uiState.conversations.isEmpty()) {
                LiquidGlassCard(
                    elevated = true,
                    contentPadding = 26.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(glass.badgePendingBg)
                                .border(
                                    BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.35f)),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (!hasActiveFilters) {
                                    Icons.Outlined.ChatBubbleOutline
                                } else {
                                    Icons.Outlined.Search
                                },
                                contentDescription = null,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = if (!hasActiveFilters) {
                                stringResource(R.string.history_empty_title)
                            } else {
                                stringResource(R.string.history_no_results_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (!hasActiveFilters) {
                                stringResource(R.string.history_empty_subtitle)
                            } else {
                                stringResource(R.string.history_no_results_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText,
                            textAlign = TextAlign.Center
                        )

                        if (!hasActiveFilters) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LiquidGlassCard(
                                shape = RoundedCornerShape(18.dp),
                                accentBorder = true,
                                onClick = onStartNewChat,
                                contentPadding = 12.dp,
                                modifier = Modifier.testTag("history_empty_new_chat_cta")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = glass.accentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.history_empty_cta),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("history_conversation_list"),
                    contentPadding = PaddingValues(bottom = bottomNavOverlayPadding + 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.conversations, key = { it.id }) { conversation ->
                        HistoryConversationCard(
                            conversation = conversation,
                            onClick = { onOpenChat(conversation.id) },
                            onTogglePin = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val nextPinned = !conversation.isPinned
                                viewModel.togglePinned(conversation)
                                showFeedback(if (nextPinned) pinnedMsg else unpinnedMsg)
                            },
                            onToggleFavorite = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val nextFav = !conversation.isFavorite
                                viewModel.toggleFavorite(conversation)
                                showFeedback(if (nextFav) favoritedMsg else unfavoritedMsg)
                            },
                            onChangeCategory = {
                                categoryTarget = conversation
                            },
                            onRename = {
                                renameTarget = conversation
                                renameInput = conversation.title
                            },
                            onDelete = { deleteTarget = conversation },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomNavOverlayPadding + 10.dp, start = 20.dp, end = 20.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.history_rename_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { if (it.length <= 64) renameInput = it },
                    label = { Text(stringResource(R.string.history_rename_label)) },
                    singleLine = true,
                    supportingText = { Text("${renameInput.length}/64") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_rename_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameConversation(target.id, renameInput)
                        renameTarget = null
                        showFeedback(renamedMsg)
                    },
                    enabled = renameInput.isNotBlank(),
                    modifier = Modifier.testTag("history_rename_confirm_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    categoryTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { categoryTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.history_category_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ChatCategory.entries.forEach { category ->
                        val isSelected = category == target.category
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.setConversationCategory(target.id, category)
                                    categoryTarget = null
                                    showFeedback(tagUpdatedMsg)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("history_category_option_${category.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    viewModel.setConversationCategory(target.id, category)
                                    categoryTarget = null
                                    showFeedback(tagUpdatedMsg)
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = category.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { categoryTarget = null }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.history_delete_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.history_delete_message, target.title),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteConversation(target.id)
                        deleteTarget = null
                        showFeedback(deletedMsg)
                    },
                    modifier = Modifier.testTag("history_delete_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun HistoryFilterBar(
    selectedTab: HistoryFilterTab,
    selectedCategory: ChatCategory?,
    onSelectTab: (HistoryFilterTab) -> Unit,
    onSelectCategory: (ChatCategory?) -> Unit
) {
    val glass = LocalPikaaGlass.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(HistoryFilterTab.entries, key = { it.name }) { tab ->
                val selected = tab == selectedTab
                FilterChipPill(
                    label = tab.label,
                    selected = selected,
                    accentColor = glass.accentCyan,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.testTag("history_filter_tab_${tab.name.lowercase()}")
                )
            }

            items(ChatCategory.entries, key = { it.name }) { category ->
                val selected = category == selectedCategory
                FilterChipPill(
                    label = "#${category.displayName}",
                    selected = selected,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = { onSelectCategory(category) },
                    modifier = Modifier.testTag("history_filter_tag_${category.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .accessibleSelectable(selected = selected, label = label, itemRole = Role.Tab)
            .accessibleFocusRing(shape)
            .clip(shape)
            .background(
                if (selected) accentColor.copy(alpha = 0.22f) else glass.glassFillBottom
            )
            .border(
                BorderStroke(
                    1.dp,
                    if (selected) accentColor.copy(alpha = 0.65f) else glass.divider
                ),
                shape
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) accentColor else glass.subtleText
        )
    }
}

@Composable
private fun HistorySearchField(
    query: String,
    onQueryChange: (String) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(22.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(glass.glassFillTop, glass.glassFillBottom))
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(listOf(glass.glassBorderTopLeft, glass.glassBorderBottomRight))
                ),
                shape
            )
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = glass.subtleText,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.history_search_placeholder),
                    style = MaterialTheme.typography.bodyLarge,
                    color = glass.subtleText
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(glass.accentCyan),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .accessibleFocusRing(CircleShape)
                    .testTag("history_search_clear_button")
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

@Composable
private fun HistoryConversationCard(
    conversation: Conversation,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onChangeCategory: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val formattedDate = remember(conversation.updatedAt) {
        formatRelativeTimestamp(conversation.updatedAt)
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        accentBorder = conversation.isPinned,
        onClick = onClick,
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_item_${conversation.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (conversation.isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = conversation.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = conversation.previewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .accessibleFocusRing(CircleShape)
                        .semantics {
                            stateDescription = if (conversation.isPinned) "Pinned" else "Not pinned"
                        }
                        .testTag("history_pin_button_${conversation.id}")
                ) {
                    Icon(
                        imageVector = if (conversation.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(R.string.cd_pin_chat),
                        tint = if (conversation.isPinned) glass.accentCyan else glass.subtleText,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .accessibleFocusRing(CircleShape)
                        .semantics {
                            stateDescription = if (conversation.isFavorite) "Favorited" else "Not favorited"
                        }
                        .testTag("history_favorite_button_${conversation.id}")
                ) {
                    Icon(
                        imageVector = if (conversation.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                        contentDescription = stringResource(R.string.cd_favorite_chat),
                        tint = if (conversation.isFavorite) MaterialTheme.colorScheme.secondary else glass.subtleText,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onRename,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .accessibleFocusRing(CircleShape)
                        .testTag("history_rename_button_${conversation.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.cd_rename_chat),
                        tint = glass.accentCyan,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .accessibleFocusRing(CircleShape)
                        .testTag("history_delete_button_${conversation.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_chat),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .accessibleFocusRing(RoundedCornerShape(50))
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                            .border(
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                RoundedCornerShape(50)
                            )
                            .clickable(role = Role.Button, onClick = onChangeCategory)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("history_tag_chip_${conversation.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Label,
                            contentDescription = stringResource(R.string.cd_tag_chat),
                            tint = glass.accentCyan,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = conversation.category.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentCyan
                        )
                    }

                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.subtleText
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(glass.badgePendingBg)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${conversation.messageCount} msg${if (conversation.messageCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.badgePendingText
                    )
                }
            }
        }
    }
}

private fun formatRelativeTimestamp(timestamp: Long): String {
    val diffMs = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> com.pikaa.ai.ui.components.FastDateFormatter.format("'Today' · HH:mm", timestamp)
        hours < 48 -> com.pikaa.ai.ui.components.FastDateFormatter.format("'Yesterday' · HH:mm", timestamp)
        else -> com.pikaa.ai.ui.components.FastDateFormatter.format("MMM d · HH:mm", timestamp)
    }
}
