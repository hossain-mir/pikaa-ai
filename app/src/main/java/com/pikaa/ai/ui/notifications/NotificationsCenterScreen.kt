package com.pikaa.ai.ui.notifications

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.data.notifications.IntelligentNotificationScheduler
import com.pikaa.ai.domain.model.IntelligentNotificationCategory
import com.pikaa.ai.domain.model.NotificationDeliveryStatus
import com.pikaa.ai.domain.model.NotificationHistoryItem
import com.pikaa.ai.domain.model.ProductivityTab
import com.pikaa.ai.domain.model.QuietHoursBehavior
import com.pikaa.ai.domain.model.QuietHoursEvaluator
import com.pikaa.ai.domain.model.SmartNotificationRule
import com.pikaa.ai.domain.model.StudyHubTab
import com.pikaa.ai.navigation.PikaaRoute
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.semantics.Role
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.LocalAccessibilityConfig
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StatusDeliveredColor = Color(0xFF22C55E)
private val StatusDeferredColor = Color(0xFFF59E0B)
private val StatusWarningColor = Color(0xFFFF6B8A)

@Composable
fun NotificationsCenterScreen(
    viewModel: NotificationsCenterViewModel,
    onNavigateBack: () -> Unit,
    onOpenTargetRoute: (String) -> Unit,
    onOpenProductivity: (ProductivityTab) -> Unit,
    onOpenStudyHub: (StudyHubTab) -> Unit,
    onOpenWorkspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<SmartNotificationRule?>(null) }
    var dialogInitialCategory by remember { mutableStateOf(IntelligentNotificationCategory.STUDY_SCHEDULE) }
    var showQuietHoursDialog by remember { mutableStateOf(false) }

    val savedMsg = stringResource(R.string.notif_rule_saved_snackbar)
    val permissionGrantedMsg = stringResource(R.string.notif_permission_granted_snackbar)
    val permissionDeniedMsg = stringResource(R.string.notif_permission_denied_snackbar)
    val testSentMsg = stringResource(R.string.notif_test_sent_snackbar)
    val testBlockedMsg = stringResource(R.string.notif_test_blocked_snackbar)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissionStatus()
        scope.launch {
            snackbarHostState.showSnackbar(if (granted) permissionGrantedMsg else permissionDeniedMsg)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun requestAndroidPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.hasNotificationPermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("notifications_center_screen"),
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
                    .widthIn(max = 720.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassCard(
                        shape = CircleShape,
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("notifications_back_button")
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
                            text = stringResource(R.string.notif_center_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.accessibleHeading()
                        )
                        Text(
                            text = stringResource(R.string.notif_center_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    LiquidGlassCard(
                        shape = RoundedCornerShape(16.dp),
                        accentBorder = true,
                        onClick = {
                            editingRule = null
                            dialogInitialCategory = uiState.selectedCategoryFilter
                                ?: IntelligentNotificationCategory.STUDY_SCHEDULE
                            showCreateDialog = true
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .testTag("notif_new_alert_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.notif_new_alert_action),
                                tint = glass.accentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.notif_new_alert_short),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // 3-Tab Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationsCenterTab.entries.forEach { tab ->
                        val selected = uiState.selectedTab == tab
                        val badge = when (tab) {
                            NotificationsCenterTab.SCHEDULES -> if (uiState.activeRuleCount > 0) " (${uiState.activeRuleCount})" else ""
                            NotificationsCenterTab.HISTORY -> if (uiState.unreadCount > 0) " (${uiState.unreadCount})" else ""
                            NotificationsCenterTab.PREFERENCES -> ""
                        }
                        val shape = RoundedCornerShape(16.dp)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .accessibleSelectable(
                                    selected = selected,
                                    label = "${tab.label}$badge",
                                    itemRole = Role.Tab
                                )
                                .accessibleFocusRing(shape)
                                .clip(shape)
                                .background(
                                    if (selected) {
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                                                glass.accentCyan.copy(alpha = 0.78f)
                                            )
                                        )
                                    } else {
                                        Brush.verticalGradient(listOf(glass.glassFillTop, glass.glassFillBottom))
                                    }
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        if (selected) glass.accentCyan.copy(alpha = 0.75f) else glass.glassBorderTopLeft
                                    ),
                                    shape
                                )
                                .clickable(role = Role.Tab) { viewModel.selectTab(tab) }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("notif_tab_${tab.name.lowercase()}"),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (tab) {
                                    NotificationsCenterTab.SCHEDULES -> Icons.Outlined.Schedule
                                    NotificationsCenterTab.PREFERENCES -> Icons.Outlined.Tune
                                    NotificationsCenterTab.HISTORY -> Icons.Outlined.History
                                },
                                contentDescription = null,
                                tint = if (selected) glass.userBubbleText else glass.accentCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${tab.label}$badge",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) glass.userBubbleText else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Tab Body
                val reducedMotion = LocalAccessibilityConfig.current.effectiveReducedMotion
                AnimatedContent(
                    targetState = uiState.selectedTab,
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "notifications_tab_transition",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        NotificationsCenterTab.SCHEDULES -> SchedulesTabContent(
                            uiState = uiState,
                            onSelectCategoryFilter = viewModel::selectCategoryFilter,
                            onToggleMasterOptIn = { enabled ->
                                if (enabled) requestAndroidPermissionIfNeeded()
                                viewModel.setMasterOptIn(enabled)
                            },
                            onRequestPermission = ::requestAndroidPermissionIfNeeded,
                            onOpenSystemSettings = {
                                runCatching {
                                    context.startActivity(
                                        IntelligentNotificationScheduler.createAppNotificationSettingsIntent(context)
                                    )
                                }
                            },
                            onCreateRule = { cat ->
                                editingRule = null
                                dialogInitialCategory = cat
                                showCreateDialog = true
                            },
                            onEditRule = { rule ->
                                editingRule = rule
                                showCreateDialog = true
                            },
                            onToggleRule = { rule, enabled ->
                                if (enabled) requestAndroidPermissionIfNeeded()
                                viewModel.toggleRuleEnabled(rule, enabled)
                            },
                            onDeleteRule = viewModel::deleteRule,
                            onQuickScheduleTodo = { todo ->
                                requestAndroidPermissionIfNeeded()
                                viewModel.quickScheduleTodoDeadline(todo) { ok ->
                                    if (ok) scope.launch { snackbarHostState.showSnackbar(savedMsg) }
                                }
                            },
                            onQuickScheduleEvent = { event ->
                                requestAndroidPermissionIfNeeded()
                                viewModel.quickScheduleStudyEvent(event) { ok ->
                                    if (ok) scope.launch { snackbarHostState.showSnackbar(savedMsg) }
                                }
                            },
                            onQuickScheduleDoc = { doc ->
                                requestAndroidPermissionIfNeeded()
                                viewModel.quickScheduleResearchUpdate(doc) { ok ->
                                    if (ok) scope.launch { snackbarHostState.showSnackbar(savedMsg) }
                                }
                            },
                            onOpenProductivity = onOpenProductivity,
                            onOpenStudyHub = onOpenStudyHub,
                            onOpenWorkspace = onOpenWorkspace
                        )

                        NotificationsCenterTab.PREFERENCES -> PreferencesTabContent(
                            uiState = uiState,
                            onToggleMasterOptIn = { enabled ->
                                if (enabled) requestAndroidPermissionIfNeeded()
                                viewModel.setMasterOptIn(enabled)
                            },
                            onToggleCategoryOptIn = { cat, enabled ->
                                if (enabled) requestAndroidPermissionIfNeeded()
                                viewModel.setCategoryOptIn(cat, enabled)
                            },
                            onToggleQuietHours = viewModel::setQuietHoursEnabled,
                            onEditQuietWindow = { showQuietHoursDialog = true },
                            onSelectQuietBehavior = viewModel::setQuietHoursBehavior,
                            onRequestPermission = ::requestAndroidPermissionIfNeeded,
                            onOpenSystemSettings = {
                                runCatching {
                                    context.startActivity(
                                        IntelligentNotificationScheduler.createAppNotificationSettingsIntent(context)
                                    )
                                }
                            },
                            onSendTestNotification = {
                                if (!uiState.hasNotificationPermission) {
                                    requestAndroidPermissionIfNeeded()
                                } else {
                                    viewModel.sendTestNotification { posted ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (posted) testSentMsg else testBlockedMsg
                                            )
                                        }
                                    }
                                }
                            }
                        )

                        NotificationsCenterTab.HISTORY -> HistoryTabContent(
                            uiState = uiState,
                            onSelectCategoryFilter = viewModel::selectCategoryFilter,
                            onMarkAllRead = viewModel::markAllHistoryRead,
                            onClearHistory = viewModel::clearHistory,
                            onClickItem = { item ->
                                viewModel.markHistoryRead(item.id)
                                val route = item.actionTargetRoute
                                if (!route.isNullOrBlank() && route != PikaaRoute.NOTIFICATIONS_CENTER) {
                                    onOpenTargetRoute(route)
                                }
                            },
                            onDeleteItem = viewModel::deleteHistoryItem
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateSmartNotificationDialog(
            editingRule = editingRule,
            initialCategory = dialogInitialCategory,
            onDismiss = {
                showCreateDialog = false
                editingRule = null
            },
            onSave = { id, cat, title, msg, aiPrompt, triggerAt, cadence ->
                requestAndroidPermissionIfNeeded()
                viewModel.saveRule(
                    existingRuleId = id,
                    category = cat,
                    title = title,
                    message = msg,
                    aiPrompt = aiPrompt,
                    scheduledAtMillis = triggerAt,
                    repeatCadence = cadence
                ) { ok ->
                    if (ok) {
                        scope.launch { snackbarHostState.showSnackbar(savedMsg) }
                    }
                }
                showCreateDialog = false
                editingRule = null
            }
        )
    }

    if (showQuietHoursDialog) {
        QuietHoursTimePickerDialog(
            initialStartHour = uiState.preferences.quietHoursStartHour,
            initialStartMinute = uiState.preferences.quietHoursStartMinute,
            initialEndHour = uiState.preferences.quietHoursEndHour,
            initialEndMinute = uiState.preferences.quietHoursEndMinute,
            onDismiss = { showQuietHoursDialog = false },
            onConfirm = { sh, sm, eh, em ->
                viewModel.setQuietHoursWindow(sh, sm, eh, em)
                showQuietHoursDialog = false
            }
        )
    }
}

@Composable
private fun OptInAndPermissionBanner(
    uiState: NotificationsCenterUiState,
    onToggleMasterOptIn: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val prefs = uiState.preferences
    val quietNow = QuietHoursEvaluator.isWithinQuietHours(prefs)

    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        accentBorder = prefs.masterOptInEnabled,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notif_opt_in_banner")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        imageVector = if (prefs.masterOptInEnabled) {
                            Icons.Outlined.NotificationsActive
                        } else {
                            Icons.Outlined.NotificationsOff
                        },
                        contentDescription = null,
                        tint = if (prefs.masterOptInEnabled) glass.accentCyan else glass.subtleText,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.notif_master_opt_in_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (prefs.masterOptInEnabled) {
                                stringResource(R.string.notif_master_opt_in_on_desc, prefs.enabledCategoryCount)
                            } else {
                                stringResource(R.string.notif_master_opt_in_off_desc)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }
                Switch(
                    checked = prefs.masterOptInEnabled,
                    onCheckedChange = onToggleMasterOptIn,
                    modifier = Modifier.testTag("notif_master_opt_in_switch")
                )
            }

            if (quietNow) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(StatusDeferredColor.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bedtime,
                        contentDescription = null,
                        tint = StatusDeferredColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.notif_quiet_now_banner, prefs.formattedQuietWindow()),
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusDeferredColor
                    )
                }
            }

            if (!uiState.areSystemNotificationsEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StatusWarningColor.copy(alpha = 0.14f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.notif_permission_needed_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = StatusWarningColor
                        )
                        Text(
                            text = stringResource(R.string.notif_permission_needed_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (!uiState.hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                onRequestPermission()
                            } else {
                                onOpenSystemSettings()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("notif_grant_permission_button")
                    ) {
                        Text(
                            text = if (!uiState.hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                stringResource(R.string.notif_grant_action)
                            } else {
                                stringResource(R.string.notif_open_settings_action)
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SchedulesTabContent(
    uiState: NotificationsCenterUiState,
    onSelectCategoryFilter: (IntelligentNotificationCategory?) -> Unit,
    onToggleMasterOptIn: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onCreateRule: (IntelligentNotificationCategory) -> Unit,
    onEditRule: (SmartNotificationRule) -> Unit,
    onToggleRule: (SmartNotificationRule, Boolean) -> Unit,
    onDeleteRule: (SmartNotificationRule) -> Unit,
    onQuickScheduleTodo: (com.pikaa.ai.domain.model.TodoItem) -> Unit,
    onQuickScheduleEvent: (com.pikaa.ai.domain.model.PlannerEvent) -> Unit,
    onQuickScheduleDoc: (com.pikaa.ai.domain.model.WorkspaceItem) -> Unit,
    onOpenProductivity: (ProductivityTab) -> Unit,
    onOpenStudyHub: (StudyHubTab) -> Unit,
    onOpenWorkspace: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val dateFormat = remember { SimpleDateFormat("EEE, MMM d · HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("notif_schedules_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OptInAndPermissionBanner(
                uiState = uiState,
                onToggleMasterOptIn = onToggleMasterOptIn,
                onRequestPermission = onRequestPermission,
                onOpenSystemSettings = onOpenSystemSettings
            )
        }

        // Category Filter Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    NotifChoiceChip(
                        label = stringResource(R.string.notif_filter_all),
                        selected = uiState.selectedCategoryFilter == null,
                        onClick = { onSelectCategoryFilter(null) },
                        testTag = "notif_filter_all"
                    )
                }
                items(IntelligentNotificationCategory.entries, key = { it.name }) { cat ->
                    NotifChoiceChip(
                        label = cat.badgeLabel,
                        selected = uiState.selectedCategoryFilter == cat,
                        onClick = { onSelectCategoryFilter(cat) },
                        testTag = "notif_filter_${cat.name.lowercase()}"
                    )
                }
            }
        }

        // Quick Integrate from Existing Productivity Tools
        if (uiState.activeTodos.isNotEmpty() || uiState.plannerEvents.isNotEmpty() || uiState.workspaceDocs.isNotEmpty()) {
            item {
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.notif_quick_link_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.notif_quick_link_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.activeTodos.take(4), key = { "todo_${it.id}" }) { todo ->
                                QuickLinkChip(
                                    icon = Icons.Outlined.CheckBox,
                                    label = "Task: ${todo.title}",
                                    onClick = { onQuickScheduleTodo(todo) },
                                    testTag = "notif_quick_todo_${todo.id}"
                                )
                            }
                            items(uiState.plannerEvents.take(4), key = { "evt_${it.id}" }) { evt ->
                                QuickLinkChip(
                                    icon = Icons.Outlined.CalendarMonth,
                                    label = "Study: ${evt.title}",
                                    onClick = { onQuickScheduleEvent(evt) },
                                    testTag = "notif_quick_event_${evt.id}"
                                )
                            }
                            items(uiState.workspaceDocs.take(4), key = { "doc_${it.id}" }) { doc ->
                                QuickLinkChip(
                                    icon = Icons.Outlined.Description,
                                    label = "Research: ${doc.title}",
                                    onClick = { onQuickScheduleDoc(doc) },
                                    testTag = "notif_quick_doc_${doc.id}"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Scheduled Smart Notification Rules
        if (uiState.filteredRules.isEmpty()) {
            item {
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = 20.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = stringResource(R.string.notif_empty_rules_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.notif_empty_rules_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                onCreateRule(
                                    uiState.selectedCategoryFilter
                                        ?: IntelligentNotificationCategory.STUDY_SCHEDULE
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("notif_empty_create_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.notif_new_alert_action))
                        }
                    }
                }
            }
        } else {
            items(uiState.filteredRules, key = { it.id }) { rule ->
                val categoryEnabled = uiState.preferences.isCategoryEnabled(rule.category)
                LiquidGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    elevated = rule.isEnabled && categoryEnabled,
                    accentBorder = rule.isEnabled && categoryEnabled,
                    onClick = { onEditRule(rule) },
                    contentPadding = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notif_rule_card_${rule.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = categoryIcon(rule.category),
                                contentDescription = rule.category.displayName,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${rule.category.badgeLabel} · ${rule.repeatCadence.shortLabel} · ${dateFormat.format(Date(rule.scheduledAtMillis))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentCyan
                                )
                            }
                            Switch(
                                checked = rule.isEnabled,
                                onCheckedChange = { onToggleRule(rule, it) },
                                modifier = Modifier.testTag("notif_rule_toggle_${rule.id}")
                            )
                        }
                        if (rule.message.isNotBlank()) {
                            Text(
                                text = rule.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (rule.aiPrompt.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "AI Briefing Prompt: ${rule.aiPrompt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!categoryEnabled && rule.isEnabled) {
                                Text(
                                    text = stringResource(R.string.notif_rule_paused_opt_out),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusDeferredColor
                                )
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                            IconButton(
                                onClick = { onDeleteRule(rule) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("notif_rule_delete_${rule.id}")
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

        // Direct Links to Integrated Tools
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                contentPadding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.notif_connected_tools_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.subtleText
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            QuickLinkChip(
                                icon = Icons.Outlined.CheckBox,
                                label = "To-Do Tasks",
                                onClick = { onOpenProductivity(ProductivityTab.TODOS) },
                                testTag = "notif_goto_todos"
                            )
                        }
                        item {
                            QuickLinkChip(
                                icon = Icons.Outlined.CalendarMonth,
                                label = "Daily Planner",
                                onClick = { onOpenProductivity(ProductivityTab.PLANNER) },
                                testTag = "notif_goto_planner"
                            )
                        }
                        item {
                            QuickLinkChip(
                                icon = Icons.Outlined.NotificationsActive,
                                label = "Reminders",
                                onClick = { onOpenProductivity(ProductivityTab.REMINDERS) },
                                testTag = "notif_goto_reminders"
                            )
                        }
                        item {
                            QuickLinkChip(
                                icon = Icons.Outlined.School,
                                label = "Study Hub",
                                onClick = { onOpenStudyHub(StudyHubTab.STUDY) },
                                testTag = "notif_goto_study"
                            )
                        }
                        item {
                            QuickLinkChip(
                                icon = Icons.Outlined.Description,
                                label = "Saved Research",
                                onClick = onOpenWorkspace,
                                testTag = "notif_goto_workspace"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreferencesTabContent(
    uiState: NotificationsCenterUiState,
    onToggleMasterOptIn: (Boolean) -> Unit,
    onToggleCategoryOptIn: (IntelligentNotificationCategory, Boolean) -> Unit,
    onToggleQuietHours: (Boolean) -> Unit,
    onEditQuietWindow: () -> Unit,
    onSelectQuietBehavior: (QuietHoursBehavior) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onSendTestNotification: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val prefs = uiState.preferences

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("notif_preferences_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OptInAndPermissionBanner(
                uiState = uiState,
                onToggleMasterOptIn = onToggleMasterOptIn,
                onRequestPermission = onRequestPermission,
                onOpenSystemSettings = onOpenSystemSettings
            )
        }

        // Per-Category Opt-In Controls
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                contentPadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.notif_categories_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.notif_categories_section_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                    IntelligentNotificationCategory.entries.forEachIndexed { index, category ->
                        if (index > 0) {
                            HorizontalDivider(color = glass.divider)
                        }
                        val checked = when (category) {
                            IntelligentNotificationCategory.REMINDER -> prefs.remindersEnabled
                            IntelligentNotificationCategory.STUDY_SCHEDULE -> prefs.studySchedulesEnabled
                            IntelligentNotificationCategory.TASK_DEADLINE -> prefs.taskDeadlinesEnabled
                            IntelligentNotificationCategory.RESEARCH_UPDATE -> prefs.researchUpdatesEnabled
                            IntelligentNotificationCategory.CUSTOM_AI -> prefs.customAiNotificationsEnabled
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = categoryIcon(category),
                                contentDescription = null,
                                tint = if (checked && prefs.masterOptInEnabled) glass.accentCyan else glass.subtleText,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = category.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = category.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                            Switch(
                                checked = checked,
                                enabled = prefs.masterOptInEnabled,
                                onCheckedChange = { onToggleCategoryOptIn(category, it) },
                                modifier = Modifier.testTag("notif_cat_switch_${category.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Quiet Hours Card
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                accentBorder = prefs.quietHoursEnabled,
                contentPadding = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notif_quiet_hours_card")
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
                                imageVector = Icons.Outlined.Bedtime,
                                contentDescription = null,
                                tint = if (prefs.quietHoursEnabled) glass.accentCyan else glass.subtleText,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.notif_quiet_hours_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.notif_quiet_hours_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                        }
                        Switch(
                            checked = prefs.quietHoursEnabled,
                            onCheckedChange = onToggleQuietHours,
                            modifier = Modifier.testTag("notif_quiet_hours_switch")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.badgePendingBg)
                            .clickable(onClick = onEditQuietWindow)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("notif_quiet_window_button"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.notif_quiet_window_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.subtleText
                            )
                            Text(
                                text = prefs.formattedQuietWindow(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.accentCyan
                            )
                        }
                        Text(
                            text = stringResource(R.string.notif_edit_hours_action),
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.accentCyan
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.notif_quiet_behavior_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.subtleText
                        )
                        QuietHoursBehavior.entries.forEach { behavior ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectQuietBehavior(behavior) }
                                    .padding(vertical = 4.dp)
                                    .testTag("notif_quiet_behavior_${behavior.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = prefs.quietHoursBehavior == behavior,
                                    onClick = { onSelectQuietBehavior(behavior) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = behavior.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = behavior.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.subtleText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // System Settings & Test Notification Card
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                contentPadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.notif_diagnostics_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.notif_diagnostics_section_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenSystemSettings,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("notif_system_settings_button")
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.notif_android_settings_short),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onSendTestNotification,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("notif_send_test_button")
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.notif_send_test_action),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTabContent(
    uiState: NotificationsCenterUiState,
    onSelectCategoryFilter: (IntelligentNotificationCategory?) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearHistory: () -> Unit,
    onClickItem: (NotificationHistoryItem) -> Unit,
    onDeleteItem: (String) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val timeFmt = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("notif_history_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    NotifChoiceChip(
                        label = stringResource(R.string.notif_filter_all),
                        selected = uiState.selectedCategoryFilter == null,
                        onClick = { onSelectCategoryFilter(null) },
                        testTag = "notif_hist_filter_all"
                    )
                }
                items(IntelligentNotificationCategory.entries, key = { it.name }) { cat ->
                    NotifChoiceChip(
                        label = cat.badgeLabel,
                        selected = uiState.selectedCategoryFilter == cat,
                        onClick = { onSelectCategoryFilter(cat) },
                        testTag = "notif_hist_filter_${cat.name.lowercase()}"
                    )
                }
            }
        }

        if (uiState.history.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onMarkAllRead,
                        enabled = uiState.unreadCount > 0,
                        modifier = Modifier.testTag("notif_mark_all_read_button")
                    ) {
                        Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.notif_mark_all_read))
                    }
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier.testTag("notif_clear_history_button")
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.notif_clear_history))
                    }
                }
            }
        }

        if (uiState.filteredHistory.isEmpty()) {
            item {
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = 20.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = glass.subtleText,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = stringResource(R.string.notif_history_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.notif_history_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }
            }
        } else {
            items(uiState.filteredHistory, key = { it.id }) { item ->
                val statusColor = when (item.status) {
                    NotificationDeliveryStatus.DELIVERED,
                    NotificationDeliveryStatus.PREVIEW_SENT -> StatusDeliveredColor
                    NotificationDeliveryStatus.DEFERRED_QUIET_HOURS,
                    NotificationDeliveryStatus.SILENCED_QUIET_HOURS -> StatusDeferredColor
                    NotificationDeliveryStatus.PERMISSION_BLOCKED,
                    NotificationDeliveryStatus.SKIPPED_OPT_OUT -> StatusWarningColor
                }
                LiquidGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    elevated = !item.isRead,
                    accentBorder = !item.isRead,
                    onClick = { onClickItem(item) },
                    contentPadding = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notif_history_card_${item.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!item.isRead) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(glass.accentCyan)
                                )
                            }
                            Icon(
                                imageVector = categoryIcon(item.category),
                                contentDescription = item.category.displayName,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = if (item.isRead) FontWeight.Medium else FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeleteItem(item.id) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .accessibleFocusRing(CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = glass.subtleText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = item.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(statusColor.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = item.status.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor
                                    )
                                }
                                Text(
                                    text = "${item.category.badgeLabel} · ${timeFmt.format(Date(item.createdAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.subtleText
                                )
                            }
                            if (!item.actionTargetRoute.isNullOrBlank() && item.actionTargetRoute != PikaaRoute.NOTIFICATIONS_CENTER) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = stringResource(R.string.notif_open_linked_tool),
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickLinkChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .accessibleFocusRing(shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(glass.glassFillTop, glass.glassFillBottom)))
            .border(BorderStroke(1.dp, glass.glassBorderTopLeft), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = glass.accentCyan,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 180.dp)
        )
    }
}

private fun categoryIcon(category: IntelligentNotificationCategory): ImageVector = when (category) {
    IntelligentNotificationCategory.REMINDER -> Icons.Outlined.NotificationsActive
    IntelligentNotificationCategory.STUDY_SCHEDULE -> Icons.Outlined.School
    IntelligentNotificationCategory.TASK_DEADLINE -> Icons.Outlined.CheckBox
    IntelligentNotificationCategory.RESEARCH_UPDATE -> Icons.Rounded.TravelExplore
    IntelligentNotificationCategory.CUSTOM_AI -> Icons.Outlined.AutoAwesome
}
