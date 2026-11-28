package com.pikaa.ai.ui.backup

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.pikaa.ai.domain.model.BackupArchiveSummary
import com.pikaa.ai.domain.model.BackupCategory
import com.pikaa.ai.domain.model.BackupEncryptionMode
import com.pikaa.ai.domain.model.BackupExportSummary
import com.pikaa.ai.domain.model.BackupProgressState
import com.pikaa.ai.domain.model.BackupRestoreReport
import com.pikaa.ai.domain.model.DuplicateHandlingPolicy
import com.pikaa.ai.domain.model.PassphraseStrength
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleLiveStatus
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun iconForBackupCategory(category: BackupCategory): ImageVector = when (category) {
    BackupCategory.CHATS -> Icons.Outlined.ChatBubbleOutline
    BackupCategory.SETTINGS -> Icons.Outlined.Settings
    BackupCategory.NOTES -> Icons.Outlined.Description
    BackupCategory.TASKS -> Icons.Outlined.TaskAlt
    BackupCategory.PROMPTS -> Icons.Outlined.AutoAwesome
    BackupCategory.MEMORIES -> Icons.Outlined.Psychology
    BackupCategory.WORKSPACE -> Icons.Outlined.FolderOpen
}

@Composable
internal fun BackupPrivacyShieldBanner(modifier: Modifier = Modifier) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        accentBorder = true,
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("backup_privacy_shield_card")
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(glass.accentCyan.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.backup_privacy_banner_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.accessibleHeading()
                )
                Text(
                    text = stringResource(R.string.backup_privacy_banner_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText
                )
            }
        }
    }
}

@Composable
internal fun BackupCategorySelectionCard(
    title: String,
    subtitle: String,
    categories: List<BackupCategory>,
    selectedCategories: Set<BackupCategory>,
    detailForCategory: (BackupCategory) -> String,
    onToggleCategory: (BackupCategory) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val allSelected = categories.isNotEmpty() && selectedCategories.containsAll(categories)

    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        contentPadding = 16.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.accessibleHeading()
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
                TextButton(
                    onClick = { onSelectAll(!allSelected) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}_toggle_all_button")
                ) {
                    Text(
                        text = if (allSelected) {
                            stringResource(R.string.backup_deselect_all)
                        } else {
                            stringResource(R.string.backup_select_all)
                        },
                        color = glass.accentCyan
                    )
                }
            }

            HorizontalDivider(color = glass.divider)

            categories.forEachIndexed { index, category ->
                val isChecked = category in selectedCategories
                val detail = detailForCategory(category)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .accessibleFocusRing(shape = RoundedCornerShape(14.dp))
                        .accessibleSelectable(
                            selected = isChecked,
                            label = "${category.displayName}. $detail",
                            itemRole = Role.Checkbox
                        )
                        .clickable { onToggleCategory(category) }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("${tagPrefix}_category_${category.key}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isChecked) glass.accentCyan.copy(alpha = 0.16f)
                                else glass.glassFillTop
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconForBackupCategory(category),
                            contentDescription = null,
                            tint = if (isChecked) glass.accentCyan else glass.subtleText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = category.displayName,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                    Checkbox(
                        checked = isChecked,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = glass.accentCyan,
                            checkmarkColor = Color.Black
                        )
                    )
                }
                if (index < categories.lastIndex) {
                    HorizontalDivider(
                        color = glass.divider.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun BackupEncryptionConfigCard(
    encryptionMode: BackupEncryptionMode,
    passphrase: String,
    confirmPassphrase: String,
    strength: PassphraseStrength,
    hasEncryptedMemories: Boolean,
    onModeChange: (BackupEncryptionMode) -> Unit,
    onPassphraseChange: (String) -> Unit,
    onConfirmPassphraseChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    var showPassphrase by remember { mutableStateOf(false) }

    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        contentPadding = 16.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.EnhancedEncryption,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.backup_encryption_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.accessibleHeading()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EncryptionModeChip(
                    title = stringResource(R.string.backup_mode_encrypted),
                    subtitle = stringResource(R.string.backup_mode_encrypted_sub),
                    icon = Icons.Outlined.Lock,
                    selected = encryptionMode == BackupEncryptionMode.ENCRYPTED_AES_GCM,
                    onClick = { onModeChange(BackupEncryptionMode.ENCRYPTED_AES_GCM) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("backup_mode_encrypted_chip")
                )
                EncryptionModeChip(
                    title = stringResource(R.string.backup_mode_standard),
                    subtitle = stringResource(R.string.backup_mode_standard_sub),
                    icon = Icons.Outlined.LockOpen,
                    selected = encryptionMode == BackupEncryptionMode.STANDARD_JSON,
                    onClick = { onModeChange(BackupEncryptionMode.STANDARD_JSON) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("backup_mode_standard_chip")
                )
            }

            if (encryptionMode == BackupEncryptionMode.ENCRYPTED_AES_GCM) {
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = onPassphraseChange,
                    label = { Text(stringResource(R.string.backup_passphrase_label)) },
                    placeholder = { Text(stringResource(R.string.backup_passphrase_hint)) },
                    singleLine = true,
                    visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                    leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = { showPassphrase = !showPassphrase },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("backup_passphrase_visibility_toggle")
                        ) {
                            Icon(
                                imageVector = if (showPassphrase) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = stringResource(
                                    if (showPassphrase) R.string.backup_hide_passphrase else R.string.backup_show_passphrase
                                )
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_export_passphrase_input")
                )

                val strengthColor = when (strength) {
                    PassphraseStrength.STRONG -> Color(0xFF34D399)
                    PassphraseStrength.MEDIUM -> glass.accentCyan
                    PassphraseStrength.WEAK -> Color(0xFFFBBF24)
                    PassphraseStrength.TOO_SHORT -> MaterialTheme.colorScheme.error
                    PassphraseStrength.EMPTY -> glass.subtleText
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { strength.progress },
                        color = strengthColor,
                        trackColor = glass.divider,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = strength.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = strengthColor
                    )
                }

                val mismatch = confirmPassphrase.isNotEmpty() && passphrase != confirmPassphrase
                OutlinedTextField(
                    value = confirmPassphrase,
                    onValueChange = onConfirmPassphraseChange,
                    label = { Text(stringResource(R.string.backup_confirm_passphrase_label)) },
                    singleLine = true,
                    isError = mismatch,
                    supportingText = if (mismatch) {
                        { Text(stringResource(R.string.backup_passphrase_mismatch)) }
                    } else null,
                    visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_export_confirm_passphrase_input")
                )

                Text(
                    text = stringResource(R.string.backup_passphrase_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFFBBF24).copy(alpha = 0.12f))
                        .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (hasEncryptedMemories) {
                            stringResource(R.string.backup_standard_json_warning_with_memories)
                        } else {
                            stringResource(R.string.backup_standard_json_warning)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun EncryptionModeChip(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val borderColor = if (selected) glass.accentCyan else glass.glassBorderTopLeft
    val bgColor = if (selected) glass.accentCyan.copy(alpha = 0.14f) else glass.glassFillTop

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .accessibleFocusRing(shape = RoundedCornerShape(16.dp))
            .accessibleSelectable(selected = selected, label = "$title. $subtitle", itemRole = Role.RadioButton)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) glass.accentCyan else glass.subtleText,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = glass.subtleText
        )
    }
}

@Composable
internal fun BackupProgressCard(
    progress: BackupProgressState,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        elevated = true,
        accentBorder = true,
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .accessibleLiveStatus()
            .testTag("backup_progress_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = progress.stageLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${(progress.fraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan
                )
            }
            LinearProgressIndicator(
                progress = { progress.fraction.coerceIn(0f, 1f) },
                color = glass.accentCyan,
                trackColor = glass.divider,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            if (progress.detail.isNotBlank()) {
                Text(
                    text = progress.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText
                )
            }
        }
    }
}

@Composable
internal fun BackupFeedbackBanner(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (isError) MaterialTheme.colorScheme.error else Color(0xFF34D399)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(BorderStroke(1.dp, accent.copy(alpha = 0.55f)), RoundedCornerShape(18.dp))
            .accessibleLiveStatus(assertive = isError)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(if (isError) "backup_error_banner" else "backup_status_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Text(stringResource(R.string.cd_dismiss), color = accent)
        }
    }
}

@Composable
internal fun BackupExportSummaryCard(
    summary: BackupExportSummary,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val dateLabel = remember(summary.exportedAtMillis) {
        SimpleDateFormat("MMM dd, yyyy · HH:mm", Locale.getDefault()).format(Date(summary.exportedAtMillis))
    }
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        accentBorder = true,
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("backup_export_summary_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.backup_export_success_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "${summary.fileName} · ${formatBytesLabel(summary.bytesWritten)} · $dateLabel",
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText
            )
            Text(
                text = buildString {
                    append(if (summary.isEncrypted) "AES-256-GCM Encrypted" else "Standard JSON")
                    if (summary.checksumShort.isNotBlank()) {
                        append(" · SHA-256 ${summary.checksumShort}…")
                    }
                },
                style = MaterialTheme.typography.labelMedium,
                color = glass.accentCyan
            )
            summary.warnings.forEach { warning ->
                Text(
                    text = "• $warning",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFBBF24)
                )
            }
        }
    }
}

@Composable
internal fun VerifiedBackupMetadataCard(
    fileName: String?,
    summary: BackupArchiveSummary,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val dateLabel = remember(summary.exportedAtMillis) {
        if (summary.exportedAtMillis > 0L) {
            SimpleDateFormat("MMM dd, yyyy · HH:mm", Locale.getDefault()).format(Date(summary.exportedAtMillis))
        } else {
            "Unknown date"
        }
    }
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        accentBorder = true,
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("backup_verified_metadata_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.backup_verified_archive_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.accessibleHeading()
                )
            }
            Text(
                text = "${fileName ?: "Backup file"} · ${formatBytesLabel(summary.fileSizeBytes)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${summary.appName} v${summary.schemaVersion} · $dateLabel · ${
                    if (summary.isEncrypted) "AES-256-GCM Verified" else "SHA-256 Verified JSON"
                }",
                style = MaterialTheme.typography.labelMedium,
                color = glass.accentCyan
            )
            summary.warnings.forEach { warning ->
                Text(
                    text = "• $warning",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFBBF24)
                )
            }
        }
    }
}

@Composable
internal fun DuplicatePolicySelectorCard(
    selectedPolicy: DuplicateHandlingPolicy,
    onSelectPolicy: (DuplicateHandlingPolicy) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        contentPadding = 16.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.backup_duplicate_policy_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.accessibleHeading()
            )
            DuplicateHandlingPolicy.entries.forEach { policy ->
                val isSelected = policy == selectedPolicy
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .accessibleFocusRing(shape = RoundedCornerShape(14.dp))
                        .accessibleSelectable(
                            selected = isSelected,
                            label = "${policy.displayName}. ${policy.description}",
                            itemRole = Role.RadioButton
                        )
                        .clickable { onSelectPolicy(policy) }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .testTag("backup_duplicate_policy_${policy.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RadioButton(selected = isSelected, onClick = null)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = policy.displayName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = policy.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BackupRestoreReportCard(
    report: BackupRestoreReport,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        accentBorder = true,
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("backup_restore_report_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.backup_restore_report_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.accessibleHeading()
                )
            }
            Text(
                text = "Restored ${report.totalRestored} · Updated ${report.totalUpdated} · Skipped ${report.totalSkippedDuplicates} duplicates",
                style = MaterialTheme.typography.labelLarge,
                color = glass.accentCyan
            )
            HorizontalDivider(color = glass.divider)
            report.perCategory.forEach { (category, stats) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = iconForBackupCategory(category),
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = category.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = buildString {
                            append("+${stats.restored}")
                            if (stats.updated > 0) append(" · ${stats.updated} upd")
                            if (stats.skippedDuplicates > 0) append(" · ${stats.skippedDuplicates} dup")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.subtleText
                    )
                }
            }
            if (report.warnings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                report.warnings.forEach { warning ->
                    Text(
                        text = "• $warning",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFBBF24)
                    )
                }
            }
        }
    }
}

internal fun formatBytesLabel(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
