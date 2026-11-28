package com.pikaa.ai.ui.productivity

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.semantics.Role
import com.pikaa.ai.domain.model.ProductivityTab
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.LocalAccessibilityConfig
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch

private data class PendingReminderDraft(
    val title: String,
    val message: String,
    val delayMinutes: Int
)

@Composable
fun ProductivityScreen(
    viewModel: ProductivityViewModel,
    onNavigateBack: () -> Unit,
    onOpenChat: (conversationId: String) -> Unit,
    onOpenNotifications: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val copiedMsg = stringResource(R.string.chat_copied_snackbar)
    val reminderScheduledMsg = stringResource(R.string.prod_reminder_scheduled_snackbar)
    val notifDeniedMsg = stringResource(R.string.prod_reminder_permission_denied_snackbar)
    var pendingReminder by remember { mutableStateOf<PendingReminderDraft?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val draft = pendingReminder
        pendingReminder = null
        if (draft != null) {
            viewModel.scheduleReminder(draft.title, draft.message, draft.delayMinutes) {
                scope.launch {
                    snackbarHostState.showSnackbar(if (granted) reminderScheduledMsg else notifDeniedMsg)
                }
            }
        }
    }

    fun requestAndScheduleReminder(title: String, message: String, delayMinutes: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingReminder = PendingReminderDraft(title, message, delayMinutes)
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.scheduleReminder(title, message, delayMinutes) {
            scope.launch {
                snackbarHostState.showSnackbar(reminderScheduledMsg)
            }
        }
    }

    val deadlineAlertMsg = stringResource(R.string.prod_task_deadline_alert_snackbar)
    val studyAlertMsg = stringResource(R.string.prod_study_event_alert_snackbar)

    fun scheduleTodoDeadline(todo: com.pikaa.ai.domain.model.TodoItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.scheduleTaskDeadlineAlert(todo) {
            scope.launch { snackbarHostState.showSnackbar(deadlineAlertMsg) }
        }
    }

    fun schedulePlannerStudyAlert(event: com.pikaa.ai.domain.model.PlannerEvent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.scheduleStudyEventAlert(event) {
            scope.launch { snackbarHostState.showSnackbar(studyAlertMsg) }
        }
    }

    fun copyToClipboard(text: String) {
        if (text.isBlank()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Novexa", text))
        scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("productivity_screen"),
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
                            .testTag("productivity_back_button")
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
                            text = stringResource(R.string.prod_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.accessibleHeading()
                        )
                        Text(
                            text = stringResource(R.string.prod_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    LiquidGlassCard(
                        shape = CircleShape,
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("productivity_notifications_button")
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = stringResource(R.string.cd_open_notifications),
                                tint = glass.accentCyan,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                // 5-Tab Liquid Glass Bar
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ProductivityTab.entries, key = { it.name }) { tab ->
                        val selected = tab == uiState.selectedTab
                        val badgeSuffix = when (tab) {
                            ProductivityTab.TODOS -> if (uiState.activeTodoCount > 0) " (${uiState.activeTodoCount})" else ""
                            ProductivityTab.REMINDERS -> if (uiState.activeReminderCount > 0) " (${uiState.activeReminderCount})" else ""
                            else -> ""
                        }
                        val pillShape = RoundedCornerShape(16.dp)
                        Row(
                            modifier = Modifier
                                .accessibleSelectable(
                                    selected = selected,
                                    label = "${tab.label}$badgeSuffix",
                                    itemRole = Role.Tab
                                )
                                .accessibleFocusRing(pillShape)
                                .clip(pillShape)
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
                                    pillShape
                                )
                                .clickable(role = Role.Tab) { viewModel.selectTab(tab) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("prod_tab_${tab.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = productivityTabIcon(tab),
                                contentDescription = null,
                                tint = if (selected) glass.userBubbleText else glass.accentCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${tab.label}$badgeSuffix",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) glass.userBubbleText else MaterialTheme.colorScheme.onSurface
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
                    label = "productivity_tab_transition",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        ProductivityTab.NOTES -> NotesTabContent(
                            notes = uiState.notes,
                            onSaveNote = viewModel::saveNote,
                            onTogglePin = viewModel::toggleNotePinned,
                            onDeleteNote = viewModel::deleteNote
                        )

                        ProductivityTab.TODOS -> TodoTabContent(
                            uiState = uiState,
                            onAddTodo = viewModel::addTodo,
                            onToggleTodo = viewModel::toggleTodo,
                            onScheduleTodoAlert = ::scheduleTodoDeadline,
                            onDeleteTodo = viewModel::deleteTodo
                        )

                        ProductivityTab.PLANNER -> PlannerTabContent(
                            uiState = uiState,
                            onSelectDate = viewModel::selectDateKey,
                            onAddEvent = viewModel::addPlannerEvent,
                            onScheduleEventAlert = ::schedulePlannerStudyAlert,
                            onDeleteEvent = viewModel::deletePlannerEvent
                        )

                        ProductivityTab.REMINDERS -> RemindersTabContent(
                            reminders = uiState.reminders,
                            onScheduleReminder = ::requestAndScheduleReminder,
                            onDeleteReminder = viewModel::deleteReminder,
                            onOpenNotificationsCenter = onOpenNotifications
                        )

                        ProductivityTab.TEMPLATES -> TemplatesTabContent(
                            uiState = uiState,
                            onSelectTemplate = viewModel::selectTemplate,
                            onSelectTone = viewModel::selectTemplateTone,
                            onInputChanged = viewModel::onTemplateInputChanged,
                            onUseSample = viewModel::useTemplateSample,
                            onGenerate = viewModel::generateTemplateDraft,
                            onStop = viewModel::stopTemplateStreaming,
                            onCopyText = ::copyToClipboard,
                            onContinueInChat = { viewModel.continueTemplateInChat(onOpenChat) }
                        )
                    }
                }
            }
        }
    }
}

private fun productivityTabIcon(tab: ProductivityTab): ImageVector = when (tab) {
    ProductivityTab.NOTES -> Icons.Outlined.EditNote
    ProductivityTab.TODOS -> Icons.Outlined.CheckBox
    ProductivityTab.PLANNER -> Icons.Outlined.CalendarMonth
    ProductivityTab.REMINDERS -> Icons.Outlined.NotificationsActive
    ProductivityTab.TEMPLATES -> Icons.Outlined.Email
}
