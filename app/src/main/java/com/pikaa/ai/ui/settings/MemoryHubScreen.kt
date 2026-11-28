package com.pikaa.ai.ui.settings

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.MemoryCategory
import com.pikaa.ai.domain.model.MemoryFact
import com.pikaa.ai.domain.model.MemoryImportance
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.hub.HubChoicePill
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemoryHubScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val memoryFacts by viewModel.memoryFacts.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val glass = LocalPikaaGlass.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var selectedImportance by remember { mutableStateOf<MemoryImportance?>(null) }

    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var editingFact by remember { mutableStateOf<MemoryFact?>(null) }
    var showWipeDialog by rememberSaveable { mutableStateOf(false) }
    var showPrivacyControls by rememberSaveable { mutableStateOf(true) }

    val filteredFacts = remember(memoryFacts, searchQuery, selectedCategory, selectedImportance) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        memoryFacts.filter { fact ->
            val matchesCategory = selectedCategory == null || fact.category == selectedCategory
            val matchesImportance = selectedImportance == null || fact.importance == selectedImportance
            val matchesQuery = q.isEmpty() ||
                fact.content.lowercase(Locale.ROOT).contains(q) ||
                fact.tags.lowercase(Locale.ROOT).contains(q) ||
                fact.category.label.lowercase(Locale.ROOT).contains(q)
            matchesCategory && matchesImportance && matchesQuery
        }
    }

    val encryptedCount = remember(memoryFacts) { memoryFacts.count { it.isEncrypted } }

    fun showToast(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .testTag("memory_hub_screen")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidGlassCard(
                            shape = CircleShape,
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .testTag("memory_hub_back_button")
                                .size(48.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.memory_hub_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (preferences.memoryEnabled) {
                                    "${memoryFacts.size} saved · $encryptedCount AES-256 encrypted"
                                } else {
                                    stringResource(R.string.memory_hub_disabled_subtitle)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (preferences.memoryEnabled) glass.accentCyan else glass.subtleText
                            )
                        }

                        if (preferences.memoryEnabled) {
                            LiquidGlassCard(
                                shape = CircleShape,
                                accentBorder = true,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showCreateDialog = true
                                },
                                modifier = Modifier
                                    .testTag("memory_hub_add_button")
                                    .size(48.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.memory_add_new_action),
                                        tint = glass.accentCyan
                                    )
                                }
                            }
                        }
                    }
                }

                // Master Memory Switch Card (allows disabling memory completely)
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        elevated = preferences.memoryEnabled,
                        accentBorder = preferences.memoryEnabled,
                        contentPadding = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_hub_master_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (preferences.memoryEnabled) {
                                                Brush.linearGradient(
                                                    listOf(MaterialTheme.colorScheme.primary, glass.accentCyan)
                                                )
                                            } else {
                                                Brush.verticalGradient(listOf(glass.codeSurface, glass.codeSurface))
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Psychology,
                                        contentDescription = null,
                                        tint = if (preferences.memoryEnabled) glass.userBubbleText else glass.subtleText,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.memory_master_toggle_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (preferences.memoryEnabled) {
                                            stringResource(R.string.memory_master_enabled_desc)
                                        } else {
                                            stringResource(R.string.memory_master_disabled_desc)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.subtleText
                                    )
                                }
                                Switch(
                                    checked = preferences.memoryEnabled,
                                    onCheckedChange = { enabled ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setMemoryEnabled(enabled)
                                        showToast(
                                            if (enabled) "AI Long-Term Memory enabled."
                                            else "AI Memory disabled completely. No memories will be read or sent."
                                        )
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = glass.accentCyan),
                                    modifier = Modifier.testTag("memory_hub_master_switch")
                                )
                            }
                        }
                    }
                }

                // Privacy Controls Card
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_hub_privacy_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showPrivacyControls = !showPrivacyControls },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Shield,
                                        contentDescription = null,
                                        tint = glass.accentCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.memory_privacy_controls_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (viewModel.isEncryptedVaultActive) {
                                                "Android Keystore AES-256-GCM Active"
                                            } else {
                                                "Local Room Storage"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.accentCyan
                                        )
                                    }
                                }
                                Text(
                                    text = if (showPrivacyControls) "Hide" else "Show",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.accentCyan
                                )
                            }

                            AnimatedVisibility(visible = showPrivacyControls) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HorizontalDivider(color = glass.divider)

                                    MemoryPrivacySwitchRow(
                                        title = stringResource(R.string.memory_privacy_approval_title),
                                        subtitle = stringResource(R.string.memory_privacy_approval_desc),
                                        checked = preferences.memoryRequireApproval,
                                        enabled = preferences.memoryEnabled,
                                        onCheckedChange = viewModel::setMemoryRequireApproval,
                                        testTag = "memory_privacy_approval_switch"
                                    )

                                    HorizontalDivider(color = glass.divider)

                                    MemoryPrivacySwitchRow(
                                        title = stringResource(R.string.memory_privacy_cross_chat_title),
                                        subtitle = stringResource(R.string.memory_privacy_cross_chat_desc),
                                        checked = preferences.memoryCrossChatContextEnabled,
                                        enabled = preferences.memoryEnabled,
                                        onCheckedChange = viewModel::setMemoryCrossChatContextEnabled,
                                        testTag = "memory_privacy_cross_chat_switch"
                                    )

                                    HorizontalDivider(color = glass.divider)

                                    MemoryPrivacySwitchRow(
                                        title = stringResource(R.string.memory_privacy_encrypt_title),
                                        subtitle = stringResource(R.string.memory_privacy_encrypt_desc),
                                        checked = preferences.memoryEncryptAtRest,
                                        enabled = true,
                                        onCheckedChange = { encrypt ->
                                            viewModel.setMemoryEncryptAtRest(encrypt)
                                            showToast(
                                                if (encrypt) "Memories encrypted with Android Keystore AES-256-GCM."
                                                else "Encryption at rest turned off for local memories."
                                            )
                                        },
                                        testTag = "memory_privacy_encrypt_switch"
                                    )

                                    if (memoryFacts.isNotEmpty() || preferences.memoryEnabled) {
                                        HorizontalDivider(color = glass.divider)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            OutlinedButton(
                                                onClick = { showWipeDialog = true },
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("memory_disable_wipe_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Delete,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = stringResource(R.string.memory_disable_wipe_action),
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Search & Filters (always inspectable even when memory is disabled, or add when enabled)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.memory_search_placeholder)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = glass.accentCyan
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_clear_search)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("memory_hub_search_input")
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                HubChoicePill(
                                    label = "All Types",
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategory = null },
                                    testTag = "memory_filter_cat_all"
                                )
                            }
                            items(MemoryCategory.entries, key = { it.name }) { cat ->
                                HubChoicePill(
                                    label = cat.label,
                                    selected = selectedCategory == cat,
                                    onClick = {
                                        selectedCategory = if (selectedCategory == cat) null else cat
                                    },
                                    testTag = "memory_filter_cat_${cat.name.lowercase()}"
                                )
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                HubChoicePill(
                                    label = "All Importance",
                                    selected = selectedImportance == null,
                                    onClick = { selectedImportance = null },
                                    testTag = "memory_filter_imp_all"
                                )
                            }
                            items(MemoryImportance.entries, key = { it.name }) { imp ->
                                HubChoicePill(
                                    label = imp.label,
                                    selected = selectedImportance == imp,
                                    onClick = {
                                        selectedImportance = if (selectedImportance == imp) null else imp
                                    },
                                    testTag = "memory_filter_imp_${imp.name.lowercase()}"
                                )
                            }
                        }
                    }
                }

                // Memories List or Empty State
                if (filteredFacts.isEmpty()) {
                    item {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(22.dp),
                            contentPadding = 20.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (memoryFacts.isEmpty()) {
                                        stringResource(R.string.memory_hub_empty_title)
                                    } else {
                                        "No matching memories"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (memoryFacts.isEmpty()) {
                                        stringResource(R.string.memory_hub_empty_subtitle)
                                    } else {
                                        "Try clearing your search query or importance/category filters."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                                if (preferences.memoryEnabled && memoryFacts.isEmpty()) {
                                    Button(
                                        onClick = { showCreateDialog = true },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.memory_add_new_action))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredFacts, key = { it.id }) { fact ->
                        MemoryFactCard(
                            fact = fact,
                            memoryEnabled = preferences.memoryEnabled,
                            onEdit = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                editingFact = fact
                            },
                            onDelete = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.deleteMemoryFact(fact.id)
                                showToast("Memory deleted.")
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        MemoryEditorDialog(
            dialogTitle = stringResource(R.string.memory_add_new_action),
            initialContent = "",
            initialCategory = MemoryCategory.PREFERENCE,
            initialImportance = MemoryImportance.HIGH,
            initialTags = "",
            onDismiss = { showCreateDialog = false },
            onSave = { content, category, importance, tags ->
                viewModel.addMemoryFact(
                    content = content,
                    category = category,
                    importance = importance,
                    tags = tags
                )
                showCreateDialog = false
                showToast("Memory saved to encrypted vault.")
            }
        )
    }

    val factToEdit = editingFact
    if (factToEdit != null) {
        MemoryEditorDialog(
            dialogTitle = stringResource(R.string.memory_edit_title),
            initialContent = factToEdit.content,
            initialCategory = factToEdit.category,
            initialImportance = factToEdit.importance,
            initialTags = factToEdit.tags,
            onDismiss = { editingFact = null },
            onSave = { content, category, importance, tags ->
                viewModel.updateMemoryFact(
                    factId = factToEdit.id,
                    newContent = content,
                    category = category,
                    importance = importance,
                    tags = tags
                )
                editingFact = null
                showToast("Memory updated.")
            }
        )
    }

    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            title = { Text(stringResource(R.string.memory_disable_wipe_dialog_title)) },
            text = { Text(stringResource(R.string.memory_disable_wipe_dialog_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.disableMemoryAndWipeAll()
                        showWipeDialog = false
                        showToast("AI Memory disabled and all memories permanently wiped.")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.memory_disable_wipe_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun MemoryPrivacySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val glass = LocalPikaaGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else glass.subtleText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = glass.accentCyan)
        )
    }
}

@Composable
private fun MemoryFactCard(
    fact: MemoryFact,
    memoryEnabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val importanceColor = memoryImportanceColor(fact.importance)
    val dateStr = remember(fact.updatedAt) {
        com.pikaa.ai.ui.components.FastDateFormatter.format("MMM d, HH:mm", fact.updatedAt)
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        accentBorder = fact.importance == MemoryImportance.CRITICAL && memoryEnabled,
        contentPadding = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_hub_card_${fact.id}")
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
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(importanceColor.copy(alpha = 0.16f))
                            .border(BorderStroke(1.dp, importanceColor.copy(alpha = 0.45f)), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = fact.importance.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = importanceColor
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(glass.badgePendingBg)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = fact.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentCyan
                        )
                    }
                    if (fact.isEncrypted) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Encrypted with Android Keystore",
                            tint = glass.accentCyan,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("memory_edit_${fact.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.chat_action_edit),
                            tint = glass.accentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("memory_delete_${fact.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = glass.subtleText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = fact.content,
                style = MaterialTheme.typography.bodyLarge,
                color = if (memoryEnabled) MaterialTheme.colorScheme.onSurface else glass.subtleText
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (fact.tags.isNotBlank()) "Tags: ${fact.tags}" else "No tags",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (memoryEnabled) "Updated $dateStr" else "Paused · $dateStr",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText
                )
            }
        }
    }
}

@Composable
internal fun MemoryEditorDialog(
    dialogTitle: String,
    initialContent: String,
    initialCategory: MemoryCategory,
    initialImportance: MemoryImportance,
    initialTags: String,
    onDismiss: () -> Unit,
    onSave: (content: String, category: MemoryCategory, importance: MemoryImportance, tags: String) -> Unit
) {
    val glass = LocalPikaaGlass.current
    var content by remember { mutableStateOf(initialContent) }
    var category by remember { mutableStateOf(initialCategory) }
    var importance by remember { mutableStateOf(initialImportance) }
    var tags by remember { mutableStateOf(initialTags) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= 360) content = it },
                    label = { Text("Memory fact or preference") },
                    placeholder = { Text("e.g., I prefer Jetpack Compose with clean MVVM architecture") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_dialog_content_input")
                )

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MemoryCategory.entries, key = { it.name }) { cat ->
                        HubChoicePill(
                            label = cat.label,
                            selected = category == cat,
                            onClick = { category = cat },
                            testTag = "memory_dialog_cat_${cat.name.lowercase()}"
                        )
                    }
                }

                Text(
                    text = "Importance",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MemoryImportance.entries, key = { it.name }) { imp ->
                        HubChoicePill(
                            label = imp.label,
                            selected = importance == imp,
                            onClick = { importance = imp },
                            testTag = "memory_dialog_imp_${imp.name.lowercase()}"
                        )
                    }
                }

                OutlinedTextField(
                    value = tags,
                    onValueChange = { if (it.length <= 120) tags = it },
                    label = { Text("Tags (optional, comma-separated)") },
                    placeholder = { Text("kotlin, coding, android") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_dialog_tags_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(content.trim(), category, importance, tags.trim()) },
                enabled = content.isNotBlank(),
                modifier = Modifier.testTag("memory_dialog_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

internal fun memoryImportanceColor(importance: MemoryImportance): Color = when (importance) {
    MemoryImportance.CRITICAL -> Color(0xFFF472B6)
    MemoryImportance.HIGH -> Color(0xFF56C8FF)
    MemoryImportance.NORMAL -> Color(0xFF7C83FF)
    MemoryImportance.LOW -> Color(0xFF94A3B8)
}
