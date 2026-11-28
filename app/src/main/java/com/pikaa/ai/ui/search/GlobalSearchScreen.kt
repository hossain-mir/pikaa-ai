package com.pikaa.ai.ui.search

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.GlobalSearchResult
import com.pikaa.ai.domain.model.GlobalSearchScope
import com.pikaa.ai.domain.model.GlobalSearchSortOrder
import com.pikaa.ai.domain.model.RecentSearchItem
import com.pikaa.ai.domain.model.SearchDateRangePreset
import androidx.compose.ui.semantics.Role
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleLiveStatus
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun GlobalSearchScreen(
    viewModel: GlobalSearchViewModel,
    onNavigateBack: () -> Unit,
    onOpenResult: (GlobalSearchResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusRequester = remember { FocusRequester() }
    val copiedMsg = stringResource(R.string.chat_copied_snackbar)

    var showCustomDateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshIndexStats()
        runCatching { focusRequester.requestFocus() }
    }

    fun copyText(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Novexa Search", text))
        scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("global_search_screen"),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .imePadding()
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 740.dp)
            ) {
                // Top Liquid Glass Search Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassCard(
                        shape = CircleShape,
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("global_search_back_button")
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        elevated = true,
                        accentBorder = uiState.query.isNotBlank() || uiState.hasActiveFilter,
                        contentPadding = 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (uiState.query.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.search_global_placeholder),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = glass.subtleText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = uiState.query,
                                    onValueChange = viewModel::onQueryChanged,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(glass.accentCyan),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = {
                                            viewModel.submitSearch()
                                            keyboard?.hide()
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .testTag("global_search_input")
                                )
                            }
                            if (uiState.isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = glass.accentCyan
                                )
                            } else if (uiState.query.isNotEmpty()) {
                                IconButton(
                                    onClick = viewModel::clearQuery,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .accessibleFocusRing(CircleShape)
                                        .testTag("global_search_clear_button")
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

                // Scope Filter Bar (All + 7 local stores with live match counts)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        GlobalSearchChoicePill(
                            label = stringResource(R.string.search_scope_all),
                            selected = uiState.selectedScope == null,
                            countBadge = if (uiState.hasExecutedSearch) uiState.totalMatchesAcrossScopes else null,
                            onClick = { viewModel.selectScope(null) },
                            testTag = "search_scope_all"
                        )
                    }
                    items(GlobalSearchScope.entries, key = { it.name }) { searchScope ->
                        GlobalSearchChoicePill(
                            label = searchScope.shortLabel,
                            selected = uiState.selectedScope == searchScope,
                            icon = scopeIcon(searchScope),
                            accentOverride = scopeAccentColor(searchScope),
                            countBadge = if (uiState.hasExecutedSearch) {
                                uiState.countsByScope[searchScope] ?: 0
                            } else {
                                null
                            },
                            onClick = {
                                viewModel.selectScope(
                                    if (uiState.selectedScope == searchScope) null else searchScope
                                )
                            },
                            testTag = "search_scope_${searchScope.name.lowercase()}"
                        )
                    }
                }

                // Date Range & Sort Bar
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(SearchDateRangePreset.entries, key = { it.name }) { preset ->
                        val isCustom = preset == SearchDateRangePreset.CUSTOM
                        val selected = uiState.dateRangePreset == preset
                        val customStart = uiState.customStartMillis
                        val customEnd = uiState.customEndMillis
                        val label = if (isCustom && selected && customStart != null) {
                            val s = com.pikaa.ai.ui.components.FastDateFormatter.format("MMM d", customStart)
                            val e = com.pikaa.ai.ui.components.FastDateFormatter.format(
                                "MMM d",
                                customEnd ?: System.currentTimeMillis()
                            )
                            "$s – $e"
                        } else {
                            preset.label
                        }
                        GlobalSearchChoicePill(
                            label = label,
                            selected = selected,
                            icon = if (isCustom) Icons.Outlined.CalendarMonth else null,
                            onClick = {
                                if (isCustom) {
                                    showCustomDateDialog = true
                                } else {
                                    viewModel.selectDateRangePreset(preset)
                                }
                            },
                            testTag = "search_date_${preset.name.lowercase()}"
                        )
                    }
                }

                // Results Summary & Sort Row
                AnimatedVisibility(visible = uiState.isShowingResults) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (uiState.isSearching) {
                                stringResource(R.string.search_searching_status)
                            } else {
                                stringResource(
                                    R.string.search_results_meta,
                                    uiState.results.size,
                                    uiState.elapsedMillis
                                )
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.subtleText,
                            modifier = Modifier.accessibleLiveStatus()
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (uiState.hasActiveFilter) {
                                TextButton(
                                    onClick = viewModel::resetAllFilters,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("search_reset_filters_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.search_reset_filters),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.accentCyan
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .accessibleFocusRing(RoundedCornerShape(12.dp))
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(glass.badgePendingBg)
                                    .clickable(role = Role.Button) {
                                        val entries = GlobalSearchSortOrder.entries
                                        val next = entries[(uiState.sortOrder.ordinal + 1) % entries.size]
                                        viewModel.selectSortOrder(next)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("search_sort_cycle_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = stringResource(R.string.cd_cycle_sort),
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = uiState.sortOrder.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentCyan
                                )
                            }
                        }
                    }
                }

                // Main Content: Discovery State OR Live Highlighted Search Results
                if (!uiState.isShowingResults) {
                    SearchDiscoveryContent(
                        uiState = uiState,
                        onSelectRecent = {
                            viewModel.applyRecentSearch(it)
                            keyboard?.hide()
                        },
                        onDeleteRecent = viewModel::deleteRecentSearch,
                        onClearRecent = viewModel::clearRecentSearches,
                        onBrowseScope = { targetScope ->
                            viewModel.selectScope(targetScope)
                            keyboard?.hide()
                        }
                    )
                } else {
                    SearchResultsList(
                        uiState = uiState,
                        onResultClick = { result ->
                            viewModel.recordCurrentQueryAsRecent()
                            keyboard?.hide()
                            if (result.conversationId != null &&
                                (result.scope == GlobalSearchScope.CONVERSATIONS || result.scope == GlobalSearchScope.MESSAGES)
                            ) {
                                onOpenResult(result)
                            } else {
                                viewModel.openResultPreview(result)
                            }
                        },
                        onPreviewClick = { result ->
                            keyboard?.hide()
                            viewModel.openResultPreview(result)
                        },
                        onResetFilters = viewModel::resetAllFilters
                    )
                }
            }
        }
    }

    if (showCustomDateDialog) {
        CustomDateRangeDialog(
            initialStartMillis = uiState.customStartMillis,
            initialEndMillis = uiState.customEndMillis,
            onDismiss = { showCustomDateDialog = false },
            onApply = { start, end ->
                viewModel.setCustomDateRange(start, end)
                showCustomDateDialog = false
            }
        )
    }

    uiState.previewResult?.let { preview ->
        SearchResultPreviewDialog(
            result = preview,
            query = uiState.query,
            onDismiss = viewModel::dismissResultPreview,
            onCopyContent = ::copyText,
            onOpenDestination = { res ->
                viewModel.dismissResultPreview()
                onOpenResult(res)
            }
        )
    }
}

@Composable
private fun SearchDiscoveryContent(
    uiState: GlobalSearchUiState,
    onSelectRecent: (RecentSearchItem) -> Unit,
    onDeleteRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onBrowseScope: (GlobalSearchScope) -> Unit
) {
    val glass = LocalPikaaGlass.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("global_search_discovery"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Recent Searches Section
        if (uiState.recentSearches.isNotEmpty()) {
            item {
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    elevated = true,
                    contentPadding = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.History,
                                    contentDescription = null,
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.search_recent_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.accessibleHeading()
                                )
                            }
                            TextButton(
                                onClick = onClearRecent,
                                modifier = Modifier.testTag("search_clear_recent_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.search_clear_recent),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.subtleText
                                )
                            }
                        }

                        uiState.recentSearches.forEach { recent ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectRecent(recent) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("recent_search_${recent.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NorthWest,
                                    contentDescription = null,
                                    tint = glass.subtleText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = recent.query,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            recent.scopeHint?.let { append("${it.shortLabel} · ") }
                                            append("${recent.resultCount} matches")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.subtleText
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteRecent(recent.id) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .accessibleFocusRing(CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = glass.subtleText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Local Knowledge Base Overview (All 7 searchable stores)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.search_browse_stores_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.accessibleHeading()
                    )
                    Text(
                        text = stringResource(
                            R.string.search_indexed_total_badge,
                            uiState.indexStats.totalIndexedItems
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentCyan
                    )
                }

                val rows = GlobalSearchScope.entries.chunked(2)
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { targetScope ->
                            val accent = scopeAccentColor(targetScope)
                            val count = uiState.indexStats.countFor(targetScope)
                            LiquidGlassCard(
                                shape = RoundedCornerShape(20.dp),
                                onClick = { onBrowseScope(targetScope) },
                                contentPadding = 14.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("search_store_card_${targetScope.name.lowercase()}")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(accent.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = scopeIcon(targetScope),
                                                contentDescription = targetScope.displayName,
                                                tint = accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = accent
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = targetScope.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = targetScope.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.subtleText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Fast Local Search Privacy Tip
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                contentPadding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.search_privacy_local_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultsList(
    uiState: GlobalSearchUiState,
    onResultClick: (GlobalSearchResult) -> Unit,
    onPreviewClick: (GlobalSearchResult) -> Unit,
    onResetFilters: () -> Unit
) {
    val glass = LocalPikaaGlass.current

    if (!uiState.isSearching && uiState.results.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                contentPadding = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("global_search_empty_state")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = glass.subtleText,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = stringResource(R.string.search_no_results_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.search_no_results_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                    if (uiState.hasActiveFilter) {
                        TextButton(onClick = onResetFilters) {
                            Text(stringResource(R.string.search_reset_filters))
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("global_search_results_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(uiState.results, key = { it.id }) { result ->
            val accent = scopeAccentColor(result.scope)
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                elevated = true,
                onClick = { onResultClick(result) },
                contentPadding = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_result_${result.id}")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = scopeIcon(result.scope),
                                contentDescription = result.scope.displayName,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            HighlightedSearchText(
                                text = result.title,
                                query = uiState.query,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = "${result.scope.shortLabel} · ${result.subtitleOrMeta}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onPreviewClick(result) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .accessibleFocusRing(CircleShape)
                                .testTag("search_preview_btn_${result.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Visibility,
                                contentDescription = stringResource(R.string.cd_preview_result),
                                tint = glass.subtleText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (result.snippet.isNotBlank()) {
                        HighlightedSearchText(
                            text = result.snippet,
                            query = uiState.query,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText,
                            maxLines = 3
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            result.badges.take(3).forEach { badge ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(accent.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent
                                    )
                                }
                            }
                        }
                        Text(
                            text = formatRelativeSearchTime(result.timestampMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.subtleText
                        )
                    }
                }
            }
        }
    }
}

private fun formatRelativeSearchTime(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    val diffMs = (System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L)
    val mins = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return when {
        mins < 1 -> "Just now"
        mins < 60 -> "${mins}m ago"
        hours < 24 -> "${hours}h ago"
        days < 7 -> "${days}d ago"
        else -> com.pikaa.ai.ui.components.FastDateFormatter.format("MMM d, yyyy", timestampMillis)
    }
}
