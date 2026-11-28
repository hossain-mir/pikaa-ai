package com.pikaa.ai.ui.settings

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.CrashReportItem
import com.pikaa.ai.domain.model.FeedbackCategory
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    settingsViewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val summary by settingsViewModel.usageSummary.collectAsStateWithLifecycle()
    val crashReports by settingsViewModel.crashReports.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showClearDialog by remember { mutableStateOf(false) }

    val clearedMsg = stringResource(R.string.diagnostics_cleared_snackbar)
    val testLoggedMsg = stringResource(R.string.diagnostics_test_logged_snackbar)

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("diagnostics_screen"),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                .testTag("diagnostics_back_button")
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
                                text = stringResource(R.string.diagnostics_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.diagnostics_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText
                            )
                        }
                    }
                }

                // Opt-in toggle & encrypted vault status
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        elevated = true,
                        accentBorder = true,
                        contentPadding = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.diagnostics_analytics_toggle_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.diagnostics_analytics_toggle_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.subtleText
                                    )
                                }
                                Switch(
                                    checked = prefs.analyticsEnabled,
                                    onCheckedChange = settingsViewModel::setAnalyticsEnabled,
                                    colors = SwitchDefaults.colors(checkedThumbColor = glass.accentCyan),
                                    modifier = Modifier.testTag("diagnostics_analytics_switch")
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = Color(0xFF34D399),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (settingsViewModel.isEncryptedVaultActive) {
                                        stringResource(R.string.diagnostics_vault_active)
                                    } else {
                                        stringResource(R.string.diagnostics_vault_fallback)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.subtleText
                                )
                            }
                        }
                    }
                }

                // Usage Metrics Grid
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        elevated = true,
                        contentPadding = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = stringResource(R.string.diagnostics_usage_header),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MetricTile(
                                    label = stringResource(R.string.diagnostics_metric_messages),
                                    value = summary.messagesSent.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                MetricTile(
                                    label = stringResource(R.string.diagnostics_metric_images),
                                    value = summary.imagesGenerated.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                MetricTile(
                                    label = stringResource(R.string.diagnostics_metric_research),
                                    value = summary.deepResearchRuns.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MetricTile(
                                    label = stringResource(R.string.diagnostics_metric_events),
                                    value = summary.totalEvents.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                MetricTile(
                                    label = stringResource(R.string.diagnostics_metric_crashes),
                                    value = summary.crashCount.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Actions: Share Diagnostics, Test Log, Clear Logs
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                settingsViewModel.buildDiagnosticsReport { report ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Novexa Diagnostics Report")
                                        putExtra(Intent.EXTRA_TEXT, report)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Diagnostics Report"))
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("diagnostics_share_button")
                        ) {
                            Icon(Icons.Outlined.IosShare, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.diagnostics_share_action))
                        }

                        OutlinedButton(
                            onClick = {
                                settingsViewModel.recordTestDiagnosticLog()
                                scope.launch { snackbarHostState.showSnackbar(testLoggedMsg) }
                            },
                            border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("diagnostics_test_log_button")
                        ) {
                            Icon(Icons.Outlined.BugReport, contentDescription = null, tint = glass.accentCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.diagnostics_test_action), color = glass.accentCyan)
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.diagnostics_crash_logs_header, crashReports.size),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (crashReports.isNotEmpty() || summary.totalEvents > 0) {
                            TextButton(
                                onClick = { showClearDialog = true },
                                modifier = Modifier.testTag("diagnostics_clear_button")
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.diagnostics_clear_action), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                if (crashReports.isEmpty()) {
                    item {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = 16.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.diagnostics_no_crashes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.subtleText
                            )
                        }
                    }
                } else {
                    items(crashReports, key = { it.id }) { report ->
                        CrashReportCard(report = report)
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.diagnostics_clear_dialog_title)) },
            text = { Text(stringResource(R.string.diagnostics_clear_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        settingsViewModel.clearDiagnostics {
                            scope.launch { snackbarHostState.showSnackbar(clearedMsg) }
                        }
                    },
                    modifier = Modifier.testTag("diagnostics_confirm_clear_button")
                ) {
                    Text(stringResource(R.string.diagnostics_clear_action), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(glass.codeSurface)
            .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = glass.accentCyan
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = glass.subtleText
        )
    }
}

@Composable
private fun CrashReportCard(report: CrashReportItem) {
    val glass = LocalPikaaGlass.current
    var expanded by remember(report.id) { mutableStateOf(false) }
    val timeText = remember(report.createdAt) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(report.createdAt))
    }
    val tagColor = if (report.isFatal) MaterialTheme.colorScheme.error else Color(0xFFF59E0B)

    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        onClick = { expanded = !expanded },
        contentPadding = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = report.exceptionType,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${if (report.isFatal) "FATAL" else "NON-FATAL"} · $timeText",
                    style = MaterialTheme.typography.labelSmall,
                    color = tagColor
                )
            }
            Text(
                text = report.message.ifBlank { "No message" },
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText
            )
            if (expanded && report.stackTrace.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(glass.codeSurface)
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = report.stackTrace.take(1500),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = glass.subtleText
                    )
                }
            }
        }
    }
}

@Composable
fun SendFeedbackScreen(
    settingsViewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedCategory by rememberSaveable { mutableStateOf(FeedbackCategory.FEATURE_REQUEST) }
    var rating by rememberSaveable { mutableIntStateOf(5) }
    var subject by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf("") }
    var includeDiagnostics by rememberSaveable { mutableStateOf(true) }

    val sentSnackbar = stringResource(R.string.feedback_sent_snackbar)
    val emptyError = stringResource(R.string.feedback_empty_error)

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("send_feedback_screen"),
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
                                .testTag("feedback_back_button")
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
                                text = stringResource(R.string.feedback_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.feedback_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText
                            )
                        }
                    }
                }

                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        elevated = true,
                        accentBorder = true,
                        contentPadding = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                text = stringResource(R.string.feedback_category_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FeedbackCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = cat == selectedCategory,
                                        onClick = { selectedCategory = cat },
                                        label = { Text(cat.label) },
                                        modifier = Modifier.testTag("feedback_cat_${cat.name.lowercase()}")
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.feedback_rating_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                (1..5).forEach { star ->
                                    IconButton(
                                        onClick = { rating = star },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("feedback_star_$star")
                                    ) {
                                        Icon(
                                            imageVector = if (star <= rating) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                            contentDescription = "Rate $star out of 5",
                                            tint = if (star <= rating) Color(0xFFFBBF24) else glass.subtleText,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = subject,
                                onValueChange = { if (it.length <= 100) subject = it },
                                label = { Text(stringResource(R.string.feedback_subject_label)) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("feedback_subject_input")
                            )

                            OutlinedTextField(
                                value = details,
                                onValueChange = { if (it.length <= 1500) details = it },
                                label = { Text(stringResource(R.string.feedback_details_label)) },
                                minLines = 4,
                                maxLines = 7,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("feedback_details_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(glass.codeSurface)
                                    .clickable { includeDiagnostics = !includeDiagnostics }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.feedback_attach_diagnostics_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.feedback_attach_diagnostics_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.subtleText
                                    )
                                }
                                Switch(
                                    checked = includeDiagnostics,
                                    onCheckedChange = { includeDiagnostics = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = glass.accentCyan),
                                    modifier = Modifier.testTag("feedback_diagnostics_switch")
                                )
                            }

                            Button(
                                onClick = {
                                    val cleanDetails = details.trim()
                                    if (cleanDetails.isEmpty()) {
                                        scope.launch { snackbarHostState.showSnackbar(emptyError) }
                                        return@Button
                                    }
                                    settingsViewModel.recordFeedbackEvent(selectedCategory, rating)
                                    val emailSubject = "[Novexa · ${selectedCategory.label}] ${subject.trim().ifBlank { "User Feedback" }}"

                                    fun dispatchFeedback(diagAppendix: String) {
                                        val body = buildString {
                                            appendLine("Category: ${selectedCategory.label}")
                                            appendLine("Rating: $rating / 5")
                                            appendLine()
                                            appendLine(cleanDetails)
                                            if (diagAppendix.isNotBlank()) {
                                                appendLine()
                                                appendLine(diagAppendix)
                                            }
                                        }
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, emailSubject)
                                            putExtra(Intent.EXTRA_TEXT, body)
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(shareIntent, "Send Novexa Feedback"))
                                        }
                                        subject = ""
                                        details = ""
                                        scope.launch { snackbarHostState.showSnackbar(sentSnackbar) }
                                    }

                                    if (includeDiagnostics) {
                                        settingsViewModel.buildDiagnosticsReport { report ->
                                            dispatchFeedback(report)
                                        }
                                    } else {
                                        dispatchFeedback("")
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("feedback_submit_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.feedback_submit_action))
                            }
                        }
                    }
                }
            }
        }
    }
}
