package com.pikaa.ai.ui.settings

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.pikaa.ai.domain.model.MemoryCategory
import com.pikaa.ai.domain.model.MemoryFact
import com.pikaa.ai.domain.model.MemoryImportance
import com.pikaa.ai.domain.model.UserPreferences
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.hub.HubChoicePill
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import java.util.Locale

@Composable
internal fun ProfileSummarySettingsCard(
    preferences: UserPreferences,
    onClick: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        accentBorder = true,
        onClick = onClick,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_profile_summary_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(MaterialTheme.colorScheme.primary, glass.accentCyan)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = preferences.profileInitials,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = glass.userBubbleText
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = preferences.profileName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (preferences.isGuestMode) {
                        stringResource(R.string.profile_guest_badge)
                    } else {
                        preferences.profileEmail.ifBlank { stringResource(R.string.profile_local_account_badge) }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan
                )
                Text(
                    text = stringResource(R.string.settings_profile_row_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = glass.subtleText
            )
        }
    }
}

@Composable
internal fun PersonalMemorySettingsCard(
    memoryEnabled: Boolean,
    memoryRequireApproval: Boolean = true,
    memoryCrossChatContextEnabled: Boolean = true,
    memoryEncryptAtRest: Boolean = true,
    memoryFacts: List<MemoryFact>,
    onToggleMemory: (Boolean) -> Unit,
    onToggleRequireApproval: (Boolean) -> Unit = {},
    onToggleCrossChatContext: (Boolean) -> Unit = {},
    onToggleEncryptAtRest: (Boolean) -> Unit = {},
    onAddFact: (String, MemoryCategory, MemoryImportance, String) -> Unit,
    onEditFact: (String, String, MemoryCategory, MemoryImportance, String) -> Unit = { _, _, _, _, _ -> },
    onCycleImportance: (MemoryFact) -> Unit = {},
    onDeleteFact: (String) -> Unit,
    onClearAllFacts: () -> Unit,
    onDisableAndWipeAll: () -> Unit = {},
    onOpenMemoryHub: () -> Unit = {}
) {
    val glass = LocalPikaaGlass.current
    var draftFact by remember { mutableStateOf("") }
    var draftTags by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MemoryCategory.PREFERENCE) }
    var selectedImportance by remember { mutableStateOf(MemoryImportance.NORMAL) }

    var searchQuery by remember { mutableStateOf("") }
    var filterCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var filterImportance by remember { mutableStateOf<MemoryImportance?>(null) }
    var showPrivacyControls by remember { mutableStateOf(false) }
    var editingFact by remember { mutableStateOf<MemoryFact?>(null) }
    var showWipeConfirmDialog by remember { mutableStateOf(false) }

    val filteredFacts = remember(memoryFacts, searchQuery, filterCategory, filterImportance) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        memoryFacts.filter { fact ->
            val catMatch = filterCategory == null || fact.category == filterCategory
            val impMatch = filterImportance == null || fact.importance == filterImportance
            val textMatch = q.isEmpty() ||
                fact.content.lowercase(Locale.ROOT).contains(q) ||
                fact.tags.lowercase(Locale.ROOT).contains(q) ||
                fact.category.label.lowercase(Locale.ROOT).contains(q)
            catMatch && impMatch && textMatch
        }
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = memoryEnabled,
        accentBorder = memoryEnabled,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_personal_memory_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Psychology,
                        contentDescription = null,
                        tint = if (memoryEnabled) glass.accentCyan else glass.subtleText,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_memory_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (memoryEnabled) glass.badgePendingBg else glass.codeSurface
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (memoryEnabled) "${memoryFacts.size} active" else "DISABLED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (memoryEnabled) glass.accentCyan else glass.subtleText
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.settings_memory_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }
                Switch(
                    checked = memoryEnabled,
                    onCheckedChange = onToggleMemory,
                    colors = SwitchDefaults.colors(checkedThumbColor = glass.accentCyan),
                    modifier = Modifier.testTag("settings_memory_toggle_switch")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.codeSurface)
                    .border(BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.35f)), RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenMemoryHub)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("settings_open_memory_hub_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.memory_open_vault_action),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${memoryFacts.size} stored · Search, filter importance & manage privacy",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.subtleText
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = glass.accentCyan
                )
            }

            if (!memoryEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(glass.codeSurface)
                        .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "AI Memory is Completely Disabled",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "No personal facts or past conversation contexts are retrieved, proposed, or sent to any AI provider.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                    if (memoryFacts.isNotEmpty()) {
                        TextButton(
                            onClick = { showWipeConfirmDialog = true },
                            modifier = Modifier.testTag("settings_memory_wipe_when_disabled_button")
                        ) {
                            Text(
                                text = "Wipe (${memoryFacts.size})",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = memoryEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = glass.divider)

                    // Privacy & Retrieval Controls Header Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.codeSurface)
                            .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(14.dp))
                            .clickable { showPrivacyControls = !showPrivacyControls }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("settings_memory_privacy_controls_toggle"),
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
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Memory Privacy, Encryption & Retrieval Controls",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = buildString {
                                        append(if (memoryRequireApproval) "User Approval On" else "Auto-Save")
                                        append(" · ")
                                        append(if (memoryCrossChatContextEnabled) "Cross-Chat Recall On" else "Facts Only")
                                        append(" · ")
                                        append(if (memoryEncryptAtRest) "AES-256 Encrypted" else "Local DB")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentCyan
                                )
                            }
                        }
                        Text(
                            text = if (showPrivacyControls) "Hide" else "Configure",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.accentCyan
                        )
                    }

                    AnimatedVisibility(visible = showPrivacyControls) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(glass.codeSurface)
                                .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MemoryPrivacyToggleRow(
                                title = "User-Approved Memory Creation",
                                subtitle = "Ask for your approval in Chat before saving detected personal memories",
                                checked = memoryRequireApproval,
                                onCheckedChange = onToggleRequireApproval,
                                testTag = "settings_memory_require_approval_switch"
                            )
                            HorizontalDivider(color = glass.divider)
                            MemoryPrivacyToggleRow(
                                title = "Conversation Context Retrieval",
                                subtitle = "Retrieve relevant context from past conversations alongside long-term memories",
                                checked = memoryCrossChatContextEnabled,
                                onCheckedChange = onToggleCrossChatContext,
                                testTag = "settings_memory_cross_chat_switch"
                            )
                            HorizontalDivider(color = glass.divider)
                            MemoryPrivacyToggleRow(
                                title = "Android Keystore AES-256-GCM Encryption",
                                subtitle = "Encrypt long-term memory content at rest inside the local Room database",
                                checked = memoryEncryptAtRest,
                                onCheckedChange = onToggleEncryptAtRest,
                                testTag = "settings_memory_encrypt_switch"
                            )
                            HorizontalDivider(color = glass.divider)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = { showWipeConfirmDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                    modifier = Modifier.testTag("settings_memory_disable_and_wipe_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Disable Memory & Wipe All",
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }

                    // Add New Long-Term Memory Composer
                    Text(
                        text = "ADD NEW LONG-TERM MEMORY",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentCyan
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MemoryCategory.entries, key = { it.name }) { cat ->
                            HubChoicePill(
                                label = cat.label,
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                testTag = "memory_cat_${cat.name.lowercase()}"
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Importance:",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.subtleText
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(MemoryImportance.entries, key = { it.name }) { imp ->
                                HubChoicePill(
                                    label = imp.label,
                                    selected = selectedImportance == imp,
                                    onClick = { selectedImportance = imp },
                                    testTag = "memory_imp_${imp.name.lowercase()}"
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draftFact,
                        onValueChange = { if (it.length <= 360) draftFact = it },
                        placeholder = { Text(stringResource(R.string.settings_memory_input_hint)) },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_memory_input")
                    )

                    OutlinedTextField(
                        value = draftTags,
                        onValueChange = { if (it.length <= 120) draftTags = it },
                        placeholder = { Text("Optional searchable tags (e.g., kotlin, android, exam)…") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_memory_tags_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                onAddFact(draftFact, selectedCategory, selectedImportance, draftTags)
                                draftFact = ""
                                draftTags = ""
                            },
                            enabled = draftFact.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_memory_add_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.settings_memory_add_action))
                        }

                        if (memoryFacts.isNotEmpty()) {
                            TextButton(
                                onClick = onClearAllFacts,
                                modifier = Modifier.testTag("settings_memory_clear_all_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.action_clear),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    // Searchable & Filterable Long-Term Memory Vault
                    if (memoryFacts.isNotEmpty()) {
                        HorizontalDivider(color = glass.divider)

                        Text(
                            text = "SEARCHABLE LONG-TERM MEMORIES (${filteredFacts.size}/${memoryFacts.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentCyan
                        )

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search memories by keyword, tag, or category…") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = glass.accentCyan
                                )
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.cd_clear_search)
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_memory_search_input")
                        )

                        // Filter by Category & Importance
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                HubChoicePill(
                                    label = "All Categories",
                                    selected = filterCategory == null,
                                    onClick = { filterCategory = null },
                                    testTag = "memory_filter_cat_all"
                                )
                            }
                            items(MemoryCategory.entries, key = { "fcat_${it.name}" }) { cat ->
                                HubChoicePill(
                                    label = cat.label,
                                    selected = filterCategory == cat,
                                    onClick = {
                                        filterCategory = if (filterCategory == cat) null else cat
                                    },
                                    testTag = "memory_filter_cat_${cat.name.lowercase()}"
                                )
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                HubChoicePill(
                                    label = "Any Importance",
                                    selected = filterImportance == null,
                                    onClick = { filterImportance = null },
                                    testTag = "memory_filter_imp_all"
                                )
                            }
                            items(MemoryImportance.entries, key = { "fimp_${it.name}" }) { imp ->
                                HubChoicePill(
                                    label = imp.label,
                                    selected = filterImportance == imp,
                                    onClick = {
                                        filterImportance = if (filterImportance == imp) null else imp
                                    },
                                    testTag = "memory_filter_imp_${imp.name.lowercase()}"
                                )
                            }
                        }
                    }

                    if (memoryFacts.isEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_memory_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    } else if (filteredFacts.isEmpty()) {
                        Text(
                            text = "No memories match your current search or filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filteredFacts.forEach { fact ->
                                val itemShape = RoundedCornerShape(14.dp)
                                val impColor = importanceAccentColor(fact.importance, glass.accentCyan)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(itemShape)
                                        .background(glass.codeSurface)
                                        .border(BorderStroke(1.dp, glass.glassBorderTopLeft), itemShape)
                                        .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
                                        .testTag("memory_fact_row_${fact.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = fact.category.label.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = glass.accentCyan
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(impColor.copy(alpha = 0.16f))
                                                    .border(
                                                        BorderStroke(1.dp, impColor.copy(alpha = 0.45f)),
                                                        RoundedCornerShape(50)
                                                    )
                                                    .clickable { onCycleImportance(fact) }
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                                    .testTag("memory_importance_badge_${fact.id}")
                                            ) {
                                                Text(
                                                    text = fact.importance.label.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = impColor
                                                )
                                            }
                                            if (fact.isEncrypted) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Lock,
                                                    contentDescription = "Encrypted with Android Keystore",
                                                    tint = glass.accentCyan,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = fact.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (fact.tags.isNotBlank()) {
                                            Text(
                                                text = "Tags: ${fact.tags}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = glass.subtleText
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { editingFact = fact },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("edit_memory_fact_${fact.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = stringResource(R.string.chat_action_edit),
                                                tint = glass.accentCyan,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteFact(fact.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("delete_memory_fact_${fact.id}")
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
                            }
                        }
                    }
                }
            }
        }
    }

    val currentEditing = editingFact
    if (currentEditing != null) {
        EditMemoryFactDialog(
            fact = currentEditing,
            onDismiss = { editingFact = null },
            onSave = { updatedContent, updatedCat, updatedImp, updatedTags ->
                onEditFact(currentEditing.id, updatedContent, updatedCat, updatedImp, updatedTags)
                editingFact = null
            }
        )
    }

    if (showWipeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showWipeConfirmDialog = false },
            title = { Text("Disable Memory & Wipe Vault?") },
            text = {
                Text("This turns off AI Memory completely and permanently deletes all stored long-term memories from the encrypted local database.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWipeConfirmDialog = false
                        onDisableAndWipeAll()
                    },
                    modifier = Modifier.testTag("confirm_disable_and_wipe_memory_button")
                ) {
                    Text(
                        text = "Disable & Wipe All",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirmDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun MemoryPrivacyToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val glass = LocalPikaaGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = glass.accentCyan)
        )
    }
}

@Composable
private fun EditMemoryFactDialog(
    fact: MemoryFact,
    onDismiss: () -> Unit,
    onSave: (String, MemoryCategory, MemoryImportance, String) -> Unit
) {
    var content by remember(fact.id) { mutableStateOf(fact.content) }
    var category by remember(fact.id) { mutableStateOf(fact.category) }
    var importance by remember(fact.id) { mutableStateOf(fact.importance) }
    var tags by remember(fact.id) { mutableStateOf(fact.tags) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Long-Term Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalPikaaGlass.current.accentCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MemoryCategory.entries, key = { "edit_cat_${it.name}" }) { cat ->
                        HubChoicePill(
                            label = cat.label,
                            selected = category == cat,
                            onClick = { category = cat },
                            testTag = "edit_memory_cat_${cat.name.lowercase()}"
                        )
                    }
                }
                Text(
                    text = "Importance",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalPikaaGlass.current.accentCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MemoryImportance.entries, key = { "edit_imp_${it.name}" }) { imp ->
                        HubChoicePill(
                            label = imp.label,
                            selected = importance == imp,
                            onClick = { importance = imp },
                            testTag = "edit_memory_imp_${imp.name.lowercase()}"
                        )
                    }
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= 360) content = it },
                    label = { Text("Memory Content") },
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_memory_content_input")
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { if (it.length <= 120) tags = it },
                    label = { Text("Searchable Tags") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_memory_tags_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (content.isNotBlank()) {
                        onSave(content.trim(), category, importance, tags.trim())
                    }
                },
                enabled = content.isNotBlank(),
                modifier = Modifier.testTag("edit_memory_save_button")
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

@Composable
private fun importanceAccentColor(importance: MemoryImportance, defaultCyan: Color): Color {
    return when (importance) {
        MemoryImportance.CRITICAL -> Color(0xFFFF6B8B)
        MemoryImportance.HIGH -> Color(0xFFA78BFA)
        MemoryImportance.NORMAL -> defaultCyan
        MemoryImportance.LOW -> Color(0xFF94A3B8)
    }
}
