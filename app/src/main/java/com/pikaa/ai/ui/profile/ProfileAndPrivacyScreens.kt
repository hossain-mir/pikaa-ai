package com.pikaa.ai.ui.profile

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.SyncStatus
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.PikaaPrismEmblem
import com.pikaa.ai.ui.settings.DailyUsageMeterCard
import com.pikaa.ai.ui.settings.SettingsViewModel
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UserProfileScreen(
    settingsViewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenPrivacyAbout: () -> Unit,
    onOpenBackupRestore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val prefs by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val memoryFacts by settingsViewModel.memoryFacts.collectAsStateWithLifecycle()
    val authSession by settingsViewModel.authSession.collectAsStateWithLifecycle()
    val syncState by settingsViewModel.syncState.collectAsStateWithLifecycle()
    val dailyUsage by settingsViewModel.dailyUsage.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var nameDraft by remember(prefs.profileName) { mutableStateOf(prefs.profileName) }
    var emailDraft by remember(prefs.profileEmail) { mutableStateOf(prefs.profileEmail) }
    var bioDraft by remember(prefs.profileBio) { mutableStateOf(prefs.profileBio) }
    var pendingJsonExport by remember { mutableStateOf("") }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    val profileSavedMsg = stringResource(R.string.profile_saved_snackbar)
    val exportDoneMsg = stringResource(R.string.profile_export_done_snackbar)
    val accountResetMsg = stringResource(R.string.profile_reset_done_snackbar)
    val loggedOutMsg = stringResource(R.string.profile_logged_out_snackbar)

    LaunchedEffect(prefs.profileName, prefs.profileEmail, prefs.profileBio) {
        nameDraft = prefs.profileName
        emailDraft = prefs.profileEmail
        bioDraft = prefs.profileBio
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && pendingJsonExport.isNotBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingJsonExport.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                scope.launch { snackbarHostState.showSnackbar(exportDoneMsg) }
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("user_profile_screen"),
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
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
                                .testTag("profile_back_button")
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
                                text = stringResource(R.string.profile_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.profile_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText
                            )
                        }
                    }
                }

                // Avatar + Auth Provider + Sign In / Logout Card
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(26.dp),
                        elevated = true,
                        accentBorder = true,
                        contentPadding = 18.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(MaterialTheme.colorScheme.primary, glass.accentCyan)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = prefs.profileInitials,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = glass.userBubbleText
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prefs.profileName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (authSession.isAuthenticated) {
                                            "${authSession.user.provider.displayName} · ${prefs.profileEmail}"
                                        } else {
                                            stringResource(R.string.profile_guest_badge)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.accentCyan
                                    )
                                    Text(
                                        text = "Personal Memory: ${if (prefs.memoryEnabled) "${memoryFacts.size} active facts" else "Off (Opt-in)"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.subtleText
                                    )
                                }
                            }

                            if (!authSession.isAuthenticated) {
                                Button(
                                    onClick = onOpenAuth,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("profile_sign_in_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.profile_sign_in_or_create))
                                }
                            } else {
                                OutlinedTextField(
                                    value = nameDraft,
                                    onValueChange = { if (it.length <= 48) nameDraft = it },
                                    label = { Text(stringResource(R.string.profile_name_label)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_name_input")
                                )
                                OutlinedTextField(
                                    value = emailDraft,
                                    onValueChange = { if (it.length <= 80) emailDraft = it },
                                    label = { Text(stringResource(R.string.profile_email_label)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_email_input")
                                )
                                OutlinedTextField(
                                    value = bioDraft,
                                    onValueChange = { if (it.length <= 240) bioDraft = it },
                                    label = { Text(stringResource(R.string.profile_bio_label)) },
                                    maxLines = 3,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_bio_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            settingsViewModel.updateUserProfile(
                                                isGuestMode = false,
                                                name = nameDraft,
                                                email = emailDraft,
                                                bio = bioDraft
                                            )
                                            scope.launch { snackbarHostState.showSnackbar(profileSavedMsg) }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("profile_save_button")
                                    ) {
                                        Text(stringResource(R.string.profile_save_action))
                                    }

                                    OutlinedButton(
                                        onClick = { showLogoutDialog = true },
                                        border = BorderStroke(1.dp, glass.glassBorderTopLeft),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("profile_logout_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.profile_logout_action))
                                    }
                                }
                            }
                        }
                    }
                }

                // Cloud Sync Card (SyncRepository)
                item {
                    val lastSyncTimestamp = maxOf(syncState.lastSyncedAt, prefs.lastSyncedAt)
                    val lastSyncLabel = remember(lastSyncTimestamp) {
                        if (lastSyncTimestamp > 0L) {
                            "Last synced: ${SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(lastSyncTimestamp))}"
                        } else {
                            "Not synced yet"
                        }
                    }

                    LiquidGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        elevated = true,
                        contentPadding = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_cloud_sync_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudSync,
                                        contentDescription = null,
                                        tint = glass.accentCyan,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.profile_cloud_sync_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = lastSyncLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.accentCyan
                                        )
                                    }
                                }

                                Text(
                                    text = syncState.status.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (syncState.status == SyncStatus.SYNCED) Color(0xFF34D399) else glass.subtleText
                                )
                            }

                            Text(
                                text = syncState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText
                            )

                            OutlinedButton(
                                onClick = {
                                    if (!authSession.isAuthenticated) {
                                        onOpenAuth()
                                    } else {
                                        settingsViewModel.syncNow { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    }
                                },
                                enabled = syncState.status != SyncStatus.SYNCING,
                                border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_sync_now_button")
                            ) {
                                if (syncState.status == SyncStatus.SYNCING) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = glass.accentCyan
                                    )
                                } else {
                                    Text(
                                        text = if (authSession.isAuthenticated) {
                                            stringResource(R.string.profile_sync_now_action)
                                        } else {
                                            stringResource(R.string.profile_sign_in_to_sync)
                                        },
                                        color = glass.accentCyan
                                    )
                                }
                            }
                        }
                    }
                }

                // Daily Usage Snapshot Card
                item {
                    DailyUsageMeterCard(
                        usage = dailyUsage,
                        onClick = onOpenPrivacyAbout
                    )
                }

                // Full Data Export (JSON) Card
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        elevated = true,
                        contentPadding = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(R.string.profile_data_control_header),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.profile_export_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText
                            )
                            Button(
                                onClick = onOpenBackupRestore,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_open_backup_center_button")
                            ) {
                                Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.profile_open_backup_center_action))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        settingsViewModel.exportFullUserDataJson { json ->
                                            pendingJsonExport = json
                                            saveJsonLauncher.launch("novexa_full_backup.json")
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("profile_export_json_button")
                                ) {
                                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.profile_export_json_action))
                                }
                                OutlinedButton(
                                    onClick = {
                                        settingsViewModel.exportFullUserDataJson { json ->
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/json"
                                                putExtra(Intent.EXTRA_SUBJECT, "Novexa Full Data Export")
                                                putExtra(Intent.EXTRA_TEXT, json)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share Novexa JSON Export"))
                                        }
                                    },
                                    border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("profile_share_json_button")
                                ) {
                                    Icon(Icons.Outlined.IosShare, contentDescription = null, tint = glass.accentCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.profile_share_json_action), color = glass.accentCyan)
                                }
                            }
                        }
                    }
                }

                // Legal & Delete Account Controls
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = onOpenPrivacyAbout,
                            border = BorderStroke(1.dp, glass.glassBorderTopLeft),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("profile_open_privacy_about_button")
                        ) {
                            Icon(Icons.Outlined.PrivacyTip, contentDescription = null, tint = glass.accentCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.profile_open_privacy_about),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Button(
                            onClick = { showDeleteAllDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("profile_delete_all_data_button")
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.profile_delete_all_action))
                        }
                    }
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.profile_logout_dialog_title)) },
            text = { Text(stringResource(R.string.profile_logout_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        settingsViewModel.logout {
                            scope.launch { snackbarHostState.showSnackbar(loggedOutMsg) }
                        }
                    },
                    modifier = Modifier.testTag("profile_confirm_logout_button")
                ) {
                    Text(stringResource(R.string.profile_logout_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.profile_delete_all_dialog_title)) },
            text = { Text(stringResource(R.string.profile_delete_all_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAllDialog = false
                        settingsViewModel.deleteAllDataAndResetAccount {
                            scope.launch { snackbarHostState.showSnackbar(accountResetMsg) }
                        }
                    },
                    modifier = Modifier.testTag("profile_confirm_delete_all_button")
                ) {
                    Text(stringResource(R.string.profile_delete_all_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
fun PrivacyPolicyAndAboutScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("privacy_about_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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
                            .testTag("privacy_about_back_button")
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
                            text = stringResource(R.string.privacy_about_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.privacy_about_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }
            }

            item {
                LiquidGlassCard(
                    shape = RoundedCornerShape(26.dp),
                    elevated = true,
                    accentBorder = true,
                    contentPadding = 18.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        PikaaPrismEmblem(size = 48.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Version 1.0 · Complete Liquid Glass AI Workspace",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.accentCyan
                            )
                            Text(
                                text = stringResource(R.string.privacy_about_intro),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText
                            )
                        }
                    }
                }
            }

            item {
                PolicyDetailCard(
                    icon = Icons.Outlined.Lock,
                    title = stringResource(R.string.privacy_section_keystore_title),
                    body = stringResource(R.string.privacy_section_keystore_body)
                )
            }
            item {
                PolicyDetailCard(
                    icon = Icons.Outlined.PersonOutline,
                    title = stringResource(R.string.privacy_section_memory_title),
                    body = stringResource(R.string.privacy_section_memory_body)
                )
            }
            item {
                PolicyDetailCard(
                    icon = Icons.Outlined.Shield,
                    title = stringResource(R.string.privacy_section_permissions_title),
                    body = stringResource(R.string.privacy_section_permissions_body)
                )
            }
            item {
                PolicyDetailCard(
                    icon = Icons.Outlined.Info,
                    title = stringResource(R.string.privacy_section_ai_web_title),
                    body = stringResource(R.string.privacy_section_ai_web_body)
                )
            }
        }
    }
}

@Composable
private fun PolicyDetailCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        contentPadding = 16.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = glass.subtleText
            )
        }
    }
}
