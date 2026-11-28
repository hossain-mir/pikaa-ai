package com.pikaa.ai.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.BackupCategory
import com.pikaa.ai.domain.model.BackupEncryptionMode
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupRestoreScreen(
    viewModel: BackupRestoreViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showUnlockPassphrase by remember { mutableStateOf(false) }

    // Zero-permission Android Storage Access Framework launchers
    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportToUri(context.contentResolver, uri)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectImportUri(context.contentResolver, uri)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("backup_restore_screen"),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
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
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .accessibleFocusRing(shape = CircleShape)
                                .testTag("backup_back_button")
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
                                text = stringResource(R.string.backup_screen_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.accessibleHeading()
                            )
                            Text(
                                text = stringResource(R.string.backup_screen_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText
                            )
                        }
                    }
                }

                // Privacy Guarantee Shield
                item {
                    BackupPrivacyShieldBanner()
                }

                // Segmented Mode Switcher (Create Backup / Restore Backup)
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BackupTabButton(
                                label = stringResource(R.string.backup_tab_export),
                                icon = Icons.Outlined.Backup,
                                selected = uiState.activeTab == BackupCenterTab.EXPORT,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectTab(BackupCenterTab.EXPORT)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_tab_export")
                            )
                            BackupTabButton(
                                label = stringResource(R.string.backup_tab_restore),
                                icon = Icons.Outlined.Restore,
                                selected = uiState.activeTab == BackupCenterTab.RESTORE,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectTab(BackupCenterTab.RESTORE)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_tab_restore")
                            )
                        }
                    }
                }

                // Progress indicator
                uiState.progress?.let { progressState ->
                    item {
                        BackupProgressCard(progress = progressState)
                    }
                }

                // Error or status banner
                uiState.errorMessage?.let { errorMsg ->
                    item {
                        BackupFeedbackBanner(
                            message = errorMsg,
                            isError = true,
                            onDismiss = viewModel::clearFeedback
                        )
                    }
                }
                uiState.statusBanner?.let { statusMsg ->
                    item {
                        BackupFeedbackBanner(
                            message = statusMsg,
                            isError = false,
                            onDismiss = viewModel::clearFeedback
                        )
                    }
                }

                if (uiState.activeTab == BackupCenterTab.EXPORT) {
                    // Category Selector with live local counts
                    item {
                        BackupCategorySelectionCard(
                            title = stringResource(R.string.backup_export_categories_title),
                            subtitle = stringResource(
                                R.string.backup_export_categories_subtitle,
                                uiState.selectedExportCategories.size,
                                BackupCategory.entries.size
                            ),
                            categories = BackupCategory.entries,
                            selectedCategories = uiState.selectedExportCategories,
                            detailForCategory = { uiState.inventory.subtitleFor(it) },
                            onToggleCategory = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleExportCategory(it)
                            },
                            onSelectAll = viewModel::selectAllExportCategories,
                            tagPrefix = "export"
                        )
                    }

                    // Encryption mode & passphrase card
                    item {
                        BackupEncryptionConfigCard(
                            encryptionMode = uiState.encryptionMode,
                            passphrase = uiState.exportPassphrase,
                            confirmPassphrase = uiState.exportConfirmPassphrase,
                            strength = uiState.exportPassphraseStrength,
                            hasEncryptedMemories = uiState.inventory.encryptedMemoriesCount > 0,
                            onModeChange = viewModel::setEncryptionMode,
                            onPassphraseChange = viewModel::updateExportPassphrase,
                            onConfirmPassphraseChange = viewModel::updateExportConfirmPassphrase
                        )
                    }

                    // Primary Export CTA
                    item {
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                createBackupLauncher.launch(viewModel.suggestedExportFileName())
                            },
                            enabled = uiState.canStartExport,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .accessibleFocusRing(shape = RoundedCornerShape(18.dp))
                                .testTag("backup_start_export_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.encryptionMode == BackupEncryptionMode.ENCRYPTED_AES_GCM) {
                                    Icons.Outlined.Lock
                                } else {
                                    Icons.Outlined.Backup
                                },
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (uiState.encryptionMode == BackupEncryptionMode.ENCRYPTED_AES_GCM) {
                                    stringResource(R.string.backup_export_encrypted_cta)
                                } else {
                                    stringResource(R.string.backup_export_standard_cta)
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }

                    uiState.lastExportSummary?.let { summary ->
                        item {
                            BackupExportSummaryCard(summary = summary)
                        }
                    }
                } else {
                    // RESTORE TAB
                    item {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(24.dp),
                            elevated = true,
                            contentPadding = 16.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = stringResource(R.string.backup_restore_pick_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.accessibleHeading()
                                )
                                Text(
                                    text = stringResource(R.string.backup_restore_pick_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            openBackupLauncher.launch(
                                                arrayOf("application/json", "application/octet-stream", "*/*")
                                            )
                                        },
                                        enabled = !uiState.isBusy,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .accessibleFocusRing(shape = RoundedCornerShape(16.dp))
                                            .testTag("backup_choose_file_button")
                                    ) {
                                        Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.backup_choose_file_cta))
                                    }
                                    if (uiState.lockedEnvelope != null || uiState.inspectedSummary != null) {
                                        OutlinedButton(
                                            onClick = viewModel::resetImportSelection,
                                            enabled = !uiState.isBusy,
                                            border = BorderStroke(1.dp, glass.glassBorderTopLeft),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .height(50.dp)
                                                .testTag("backup_clear_file_button")
                                        ) {
                                            Text(stringResource(R.string.action_clear))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Step 2A: Passphrase unlock card for encrypted backups
                    uiState.lockedEnvelope?.let { locked ->
                        item {
                            val lockedDate = remember(locked.exportedAtMillis) {
                                if (locked.exportedAtMillis > 0L) {
                                    SimpleDateFormat("MMM dd, yyyy · HH:mm", Locale.getDefault())
                                        .format(Date(locked.exportedAtMillis))
                                } else {
                                    "Encrypted archive"
                                }
                            }
                            LiquidGlassCard(
                                shape = RoundedCornerShape(24.dp),
                                elevated = true,
                                accentBorder = true,
                                contentPadding = 16.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("backup_unlock_card")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = glass.accentCyan,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.backup_unlock_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.accessibleHeading()
                                        )
                                    }
                                    Text(
                                        text = "${uiState.selectedFileName ?: "Encrypted backup"} · ${formatBytesLabel(locked.fileSizeBytes)} · $lockedDate",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.subtleText
                                    )
                                    OutlinedTextField(
                                        value = uiState.unlockPassphrase,
                                        onValueChange = viewModel::updateUnlockPassphrase,
                                        label = { Text(stringResource(R.string.backup_unlock_passphrase_label)) },
                                        singleLine = true,
                                        leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { showUnlockPassphrase = !showUnlockPassphrase },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    imageVector = if (showUnlockPassphrase) {
                                                        Icons.Outlined.VisibilityOff
                                                    } else {
                                                        Icons.Outlined.Visibility
                                                    },
                                                    contentDescription = stringResource(
                                                        if (showUnlockPassphrase) R.string.backup_hide_passphrase else R.string.backup_show_passphrase
                                                    )
                                                )
                                            }
                                        },
                                        visualTransformation = if (showUnlockPassphrase) {
                                            VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("backup_unlock_passphrase_input")
                                    )
                                    Button(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.unlockSelectedBackup()
                                        },
                                        enabled = !uiState.isBusy && uiState.unlockPassphrase.isNotEmpty(),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("backup_unlock_button")
                                    ) {
                                        Text(stringResource(R.string.backup_unlock_cta))
                                    }
                                }
                            }
                        }
                    }

                    // Step 2B: Verified Backup Preview & Selective Restore Controls
                    uiState.inspectedSummary?.let { summary ->
                        item {
                            VerifiedBackupMetadataCard(
                                fileName = uiState.selectedFileName,
                                summary = summary
                            )
                        }

                        item {
                            val availableList = BackupCategory.entries.filter { it in summary.availableCategories }
                            BackupCategorySelectionCard(
                                title = stringResource(R.string.backup_selective_restore_title),
                                subtitle = stringResource(
                                    R.string.backup_selective_restore_subtitle,
                                    uiState.selectedRestoreCategories.size,
                                    availableList.size
                                ),
                                categories = availableList,
                                selectedCategories = uiState.selectedRestoreCategories,
                                detailForCategory = { summary.detailFor(it) },
                                onToggleCategory = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleRestoreCategory(it)
                                },
                                onSelectAll = viewModel::selectAllRestoreCategories,
                                tagPrefix = "restore"
                            )
                        }

                        item {
                            DuplicatePolicySelectorCard(
                                selectedPolicy = uiState.duplicatePolicy,
                                onSelectPolicy = viewModel::setDuplicatePolicy
                            )
                        }

                        item {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.executeSelectiveRestore()
                                },
                                enabled = uiState.canStartRestore,
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .accessibleFocusRing(shape = RoundedCornerShape(18.dp))
                                    .testTag("backup_execute_restore_button")
                            ) {
                                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(
                                        R.string.backup_execute_restore_cta,
                                        uiState.selectedRestoreCategories.size
                                    ),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }

                    // Restore Report
                    uiState.lastRestoreReport?.let { report ->
                        item {
                            BackupRestoreReportCard(report = report)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val bgColor = if (selected) glass.accentCyan.copy(alpha = 0.18f) else Color.Transparent
    val borderColor = if (selected) glass.accentCyan.copy(alpha = 0.65f) else Color.Transparent
    val contentColor = if (selected) glass.accentCyan else glass.subtleText

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .accessibleFocusRing(shape = RoundedCornerShape(14.dp))
            .accessibleSelectable(selected = selected, label = label, itemRole = Role.Tab)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.onSurface else glass.subtleText
        )
    }
}
