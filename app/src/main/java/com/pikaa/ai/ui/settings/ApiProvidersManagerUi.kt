package com.pikaa.ai.ui.settings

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.pikaa.ai.domain.model.ApiConnectionTestResult
import com.pikaa.ai.domain.model.ApiModelsFetchResult
import com.pikaa.ai.domain.model.CustomApiConfig
import com.pikaa.ai.domain.model.CustomApiProviderType
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch
import java.util.UUID

private val ConnectedGreen = Color(0xFF22C55E)

/**
 * Liquid Glass "API Keys & Providers" manager section rendered inside SettingsScreen.
 * Supports unlimited saved API profiles, active status badges, Auto-Fallback toggle,
 * and one-tap switching (including switching back to Built-in Pikaa AI).
 */
@Composable
internal fun ApiProvidersManagerSection(
    configs: List<CustomApiConfig>,
    autoFallbackEnabled: Boolean,
    isKeystoreActive: Boolean,
    onSelectActive: (String?) -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (CustomApiConfig) -> Unit,
    onDeleteClick: (CustomApiConfig) -> Unit,
    onToggleAutoFallback: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val hasActiveCustom = configs.any { it.isActive }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_api_providers_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + "+ Add Custom API" button
        LiquidGlassCard(
            shape = RoundedCornerShape(22.dp),
            contentPadding = 16.dp,
            accentBorder = hasActiveCustom,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(primary.copy(alpha = 0.28f), glass.accentCyan.copy(alpha = 0.24f))
                                )
                            )
                            .border(
                                BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.45f)),
                                RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Hub,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.api_providers_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isKeystoreActive) {
                                stringResource(R.string.api_providers_subtitle_encrypted)
                            } else {
                                stringResource(R.string.api_providers_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }

                // Active Built-in Default Card (lets user switch back to Built-in Pikaa AI in 1 tap)
                val defaultShape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(defaultShape)
                        .background(
                            if (!hasActiveCustom) {
                                primary.copy(alpha = 0.16f)
                            } else {
                                glass.codeSurface
                            }
                        )
                        .border(
                            BorderStroke(
                                1.dp,
                                if (!hasActiveCustom) glass.accentCyan.copy(alpha = 0.65f) else glass.glassBorderTopLeft
                            ),
                            defaultShape
                        )
                        .clickable { onSelectActive(null) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("api_provider_default_builtin"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = if (!hasActiveCustom) glass.accentCyan else glass.subtleText,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.api_provider_builtin_name),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.api_provider_builtin_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.subtleText
                        )
                    }
                    if (!hasActiveCustom) {
                        ActiveStatusPill()
                    }
                }

                // Saved Custom API Profiles List
                if (configs.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        configs.forEach { config ->
                            SavedApiConfigCard(
                                config = config,
                                onActivate = { onSelectActive(config.id) },
                                onEdit = { onEditClick(config) },
                                onDelete = { onDeleteClick(config) }
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.api_providers_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }

                // Auto-Fallback Toggle
                HorizontalDivider(color = glass.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.api_providers_autofallback_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.api_providers_autofallback_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                    Switch(
                        checked = autoFallbackEnabled,
                        onCheckedChange = onToggleAutoFallback,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = glass.userBubbleText,
                            checkedTrackColor = primary
                        ),
                        modifier = Modifier.testTag("settings_api_autofallback_switch")
                    )
                }

                // Primary "+ Add Custom API" button
                Button(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primary,
                        contentColor = glass.userBubbleText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_add_custom_api_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.api_providers_add_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedApiConfigCard(
    config: CustomApiConfig,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (config.isActive) {
                    Brush.linearGradient(
                        listOf(primary.copy(alpha = 0.22f), glass.accentCyan.copy(alpha = 0.12f))
                    )
                } else {
                    Brush.verticalGradient(listOf(glass.codeSurface, glass.codeSurface))
                }
            )
            .border(
                BorderStroke(
                    width = if (config.isActive) 1.3.dp else 1.dp,
                    color = if (config.isActive) glass.accentCyan.copy(alpha = 0.72f) else glass.glassBorderTopLeft
                ),
                shape
            )
            .clickable(onClick = onActivate)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("api_provider_card_${config.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = null,
                tint = if (config.isActive) glass.accentCyan else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = config.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    ProviderTypeBadge(label = config.providerType.shortChipLabel)
                }
                Text(
                    text = config.modelId.ifBlank { "No model set" },
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (config.isActive) {
                ActiveStatusPill()
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (config.apiKey.isNotBlank()) {
                    "Key: ••••••${config.apiKey.takeLast(4)}"
                } else {
                    "No API key (local/open endpoint)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = glass.subtleText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("api_provider_edit_${config.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.cd_edit_api_provider),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("api_provider_delete_${config.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_api_provider),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveStatusPill() {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(ConnectedGreen.copy(alpha = 0.18f))
            .border(BorderStroke(1.dp, ConnectedGreen.copy(alpha = 0.6f)), shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(ConnectedGreen)
        )
        Text(
            text = stringResource(R.string.api_provider_active_badge),
            style = MaterialTheme.typography.labelSmall,
            color = ConnectedGreen
        )
    }
}

@Composable
private fun ProviderTypeBadge(label: String) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(8.dp)
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f))
            .border(BorderStroke(0.8.dp, glass.glassBorderTopLeft), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/**
 * Liquid Glass ModalBottomSheet to Add or Edit a [CustomApiConfig] profile.
 * Includes preset chips, Base URL, masked API key with show/hide + Paste,
 * Model ID + "Fetch Models" (`GET {baseUrl}/models`), and "Test Connection".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddEditApiProviderSheet(
    editingConfig: CustomApiConfig?,
    onDismiss: () -> Unit,
    onFetchModels: suspend (CustomApiConfig) -> ApiModelsFetchResult,
    onTestConnection: suspend (CustomApiConfig) -> ApiConnectionTestResult,
    onSave: (CustomApiConfig) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedPreset by remember(editingConfig) {
        mutableStateOf(editingConfig?.providerType ?: CustomApiProviderType.GROQ)
    }
    var nameInput by remember(editingConfig) {
        mutableStateOf(editingConfig?.name ?: "My ${CustomApiProviderType.GROQ.displayName}")
    }
    var baseUrlInput by remember(editingConfig) {
        mutableStateOf(editingConfig?.baseUrl ?: CustomApiProviderType.GROQ.defaultBaseUrl)
    }
    var apiKeyInput by remember(editingConfig) {
        mutableStateOf(editingConfig?.apiKey ?: "")
    }
    var modelIdInput by remember(editingConfig) {
        mutableStateOf(editingConfig?.modelId ?: CustomApiProviderType.GROQ.defaultModelId)
    }
    var showApiKey by remember { mutableStateOf(false) }

    var isFetchingModels by remember { mutableStateOf(false) }
    var fetchedModels by remember(editingConfig) {
        mutableStateOf<List<String>>(emptyList())
    }
    var modelsFetchFeedback by remember { mutableStateOf<String?>(null) }

    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<ApiConnectionTestResult?>(null) }

    fun buildDraftConfig(): CustomApiConfig = CustomApiConfig(
        id = editingConfig?.id ?: UUID.randomUUID().toString(),
        name = nameInput.trim().ifEmpty { selectedPreset.displayName },
        providerType = selectedPreset,
        baseUrl = baseUrlInput.trim().trimEnd('/'),
        apiKey = apiKeyInput.trim(),
        modelId = modelIdInput.trim().ifEmpty { selectedPreset.defaultModelId },
        isActive = editingConfig?.isActive ?: true
    )

    val canSave = baseUrlInput.trim().startsWith("http://", ignoreCase = true) ||
        baseUrlInput.trim().startsWith("https://", ignoreCase = true)
    val isSaveReady = canSave && modelIdInput.trim().isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
                .testTag("add_edit_api_provider_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editingConfig == null) {
                            stringResource(R.string.api_sheet_add_title)
                        } else {
                            stringResource(R.string.api_sheet_edit_title)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.api_sheet_subtitle),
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
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = glass.subtleText
                    )
                }
            }

            // Quick Preset Chips
            Text(
                text = stringResource(R.string.api_sheet_presets_label),
                style = MaterialTheme.typography.labelMedium,
                color = glass.accentCyan
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(CustomApiProviderType.entries, key = { it.name }) { preset ->
                    val isSelected = selectedPreset == preset
                    val chipShape = RoundedCornerShape(50)
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(chipShape)
                            .background(
                                if (isSelected) {
                                    Brush.linearGradient(
                                        listOf(primary.copy(alpha = 0.9f), glass.accentCyan.copy(alpha = 0.8f))
                                    )
                                } else {
                                    Brush.verticalGradient(listOf(glass.codeSurface, glass.codeSurface))
                                }
                            )
                            .border(
                                BorderStroke(
                                    1.dp,
                                    if (isSelected) glass.accentCyan else glass.glassBorderTopLeft
                                ),
                                chipShape
                            )
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedPreset = preset
                                if (editingConfig == null || nameInput.isBlank() || nameInput.startsWith("My ")) {
                                    nameInput = if (preset == CustomApiProviderType.CUSTOM_OPENAI_COMPATIBLE) {
                                        "Custom API"
                                    } else {
                                        "My ${preset.displayName}"
                                    }
                                }
                                baseUrlInput = preset.defaultBaseUrl
                                if (preset.defaultModelId.isNotBlank()) {
                                    modelIdInput = preset.defaultModelId
                                } else if (preset == CustomApiProviderType.CUSTOM_OPENAI_COMPATIBLE) {
                                    modelIdInput = ""
                                }
                                fetchedModels = emptyList()
                                modelsFetchFeedback = null
                                testResult = null
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("api_preset_chip_${preset.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = preset.shortChipLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) glass.userBubbleText else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Provider Name
            OutlinedTextField(
                value = nameInput,
                onValueChange = { if (it.length <= 48) nameInput = it },
                label = { Text(stringResource(R.string.api_field_name_label)) },
                placeholder = { Text(stringResource(R.string.api_field_name_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_sheet_name_input")
            )

            // Base URL (auto-filled on preset tap, editable)
            OutlinedTextField(
                value = baseUrlInput,
                onValueChange = {
                    baseUrlInput = it
                    testResult = null
                },
                label = { Text(stringResource(R.string.api_field_base_url_label)) },
                placeholder = { Text("https://api.example.com/v1") },
                singleLine = true,
                supportingText = {
                    Text(
                        text = if (selectedPreset == CustomApiProviderType.GEMINI) {
                            stringResource(R.string.api_field_gemini_url_hint)
                        } else {
                            stringResource(R.string.api_field_openai_url_hint)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.subtleText
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_sheet_base_url_input")
            )

            // API Key (masked with Show/Hide + Paste button)
            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = {
                    apiKeyInput = it
                    testResult = null
                },
                label = { Text(stringResource(R.string.api_field_key_label)) },
                placeholder = { Text("sk-... / gsk_... / AIza...") },
                singleLine = true,
                visualTransformation = if (showApiKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val pasted = clipboard?.primaryClip
                                    ?.takeIf { it.itemCount > 0 }
                                    ?.getItemAt(0)
                                    ?.coerceToText(context)
                                    ?.toString()
                                    ?.trim()
                                    .orEmpty()
                                if (pasted.isNotEmpty()) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    apiKeyInput = pasted
                                    testResult = null
                                }
                            },
                            modifier = Modifier.testTag("api_sheet_paste_key_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentPaste,
                                contentDescription = stringResource(R.string.cd_paste_api_key),
                                tint = glass.accentCyan,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = { showApiKey = !showApiKey },
                            modifier = Modifier.testTag("api_sheet_toggle_key_visibility")
                        ) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = stringResource(R.string.cd_toggle_api_key_visibility),
                                tint = glass.subtleText,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_sheet_key_input")
            )

            // Model ID + Fetch Models button
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = modelIdInput,
                        onValueChange = {
                            modelIdInput = it
                            testResult = null
                        },
                        label = { Text(stringResource(R.string.api_field_model_label)) },
                        placeholder = { Text("llama-3.3-70b-versatile") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("api_sheet_model_input")
                    )
                    OutlinedButton(
                        onClick = {
                            if (isFetchingModels) return@OutlinedButton
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isFetchingModels = true
                            modelsFetchFeedback = null
                            scope.launch {
                                val res = onFetchModels(buildDraftConfig())
                                isFetchingModels = false
                                if (res.success && res.models.isNotEmpty()) {
                                    fetchedModels = res.models
                                    modelsFetchFeedback = res.message
                                    if (modelIdInput.isBlank()) {
                                        modelIdInput = res.models.first()
                                    }
                                } else {
                                    modelsFetchFeedback = res.message
                                }
                            }
                        },
                        enabled = !isFetchingModels && canSave,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("api_sheet_fetch_models_button")
                    ) {
                        if (isFetchingModels) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = glass.accentCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.api_fetch_models_button),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                modelsFetchFeedback?.let { feedback ->
                    Text(
                        text = feedback,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (fetchedModels.isNotEmpty()) glass.accentCyan else MaterialTheme.colorScheme.error
                    )
                }

                // Selectable model chips (from live /models fetch or built-in preset suggestions)
                val modelOptions = remember(fetchedModels, selectedPreset) {
                    if (fetchedModels.isNotEmpty()) fetchedModels else selectedPreset.suggestedModels
                }
                if (modelOptions.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(modelOptions.take(25), key = { it }) { model ->
                            val selected = modelIdInput.trim().equals(model, ignoreCase = true)
                            val chipShape = RoundedCornerShape(12.dp)
                            Text(
                                text = model,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) glass.userBubbleText else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(chipShape)
                                    .background(if (selected) primary else glass.codeSurface)
                                    .border(
                                        BorderStroke(
                                            1.dp,
                                            if (selected) glass.accentCyan else glass.glassBorderTopLeft
                                        ),
                                        chipShape
                                    )
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        modelIdInput = model
                                        testResult = null
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("api_model_chip_$model")
                            )
                        }
                    }
                }
            }

            // Test Connection Result Banner
            AnimatedVisibility(visible = testResult != null) {
                testResult?.let { res ->
                    val accent = if (res.success) ConnectedGreen else MaterialTheme.colorScheme.error
                    val bannerShape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(bannerShape)
                            .background(accent.copy(alpha = 0.14f))
                            .border(BorderStroke(1.dp, accent.copy(alpha = 0.55f)), bannerShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("api_sheet_test_result_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (res.success) Icons.Rounded.CheckCircle else Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = res.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Action Buttons: Test Connection + Save Profile
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (isTesting) return@OutlinedButton
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isTesting = true
                        testResult = null
                        scope.launch {
                            val result = onTestConnection(buildDraftConfig())
                            isTesting = false
                            testResult = result
                        }
                    },
                    enabled = !isTesting && isSaveReady,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("api_sheet_test_connection_button")
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.api_testing_button))
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.CloudDone,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.api_test_connection_button))
                    }
                }

                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSave(buildDraftConfig())
                    },
                    enabled = isSaveReady,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primary,
                        contentColor = glass.userBubbleText
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("api_sheet_save_button")
                ) {
                    Text(
                        text = if (editingConfig == null) {
                            stringResource(R.string.api_save_and_activate_button)
                        } else {
                            stringResource(R.string.action_save)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
