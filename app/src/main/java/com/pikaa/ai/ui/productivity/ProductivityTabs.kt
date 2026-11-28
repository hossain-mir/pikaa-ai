package com.pikaa.ai.ui.productivity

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.pikaa.ai.domain.model.LocalReminder
import com.pikaa.ai.domain.model.NoteItem
import com.pikaa.ai.domain.model.TodoPriority
import com.pikaa.ai.domain.model.WritingTemplateType
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.hub.HubChoicePill
import com.pikaa.ai.ui.hub.HubErrorBanner
import com.pikaa.ai.ui.hub.HubGlassInputField
import com.pikaa.ai.ui.hub.HubStreamingMarkdownCard
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val PriorityHighColor = Color(0xFFFF6B8A)
private val PriorityMediumColor = Color(0xFF56C8FF)
private val PriorityLowColor = Color(0xFF22C55E)

@Composable
internal fun NotesTabContent(
    notes: List<NoteItem>,
    onSaveNote: (id: String?, title: String, body: String, category: String) -> Unit,
    onTogglePin: (NoteItem) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current
    var editingId by remember { mutableStateOf<String?>(null) }
    var titleInput by remember { mutableStateOf("") }
    var bodyInput by remember { mutableStateOf("") }
    var categoryInput by remember { mutableStateOf("Personal") }
    val categories = listOf("Personal", "Work", "Study", "Ideas")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("productivity_notes_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                accentBorder = true,
                contentPadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (editingId == null) stringResource(R.string.prod_notes_new_header) else stringResource(R.string.prod_notes_edit_header),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HubGlassInputField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        placeholder = stringResource(R.string.prod_notes_title_hint),
                        monospace = false,
                        minLines = 1,
                        testTag = "note_title_input"
                    )
                    HubGlassInputField(
                        value = bodyInput,
                        onValueChange = { bodyInput = it },
                        placeholder = stringResource(R.string.prod_notes_body_hint),
                        monospace = false,
                        minLines = 3,
                        testTag = "note_body_input"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories, key = { it }) { cat ->
                            HubChoicePill(
                                label = cat,
                                selected = categoryInput == cat,
                                onClick = { categoryInput = cat },
                                testTag = "note_cat_${cat.lowercase()}"
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSaveNote(editingId, titleInput, bodyInput, categoryInput)
                                editingId = null
                                titleInput = ""
                                bodyInput = ""
                            },
                            enabled = titleInput.isNotBlank() || bodyInput.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("note_save_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (editingId == null) stringResource(R.string.prod_notes_save) else stringResource(R.string.action_save))
                        }
                        if (editingId != null) {
                            OutlinedButton(
                                onClick = {
                                    editingId = null
                                    titleInput = ""
                                    bodyInput = ""
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    }
                }
            }
        }

        if (notes.isEmpty()) {
            item {
                ProductivityEmptyCard(
                    title = stringResource(R.string.prod_notes_empty_title),
                    subtitle = stringResource(R.string.prod_notes_empty_subtitle)
                )
            }
        } else {
            items(notes, key = { it.id }) { note ->
                LiquidGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    elevated = note.isPinned,
                    accentBorder = note.isPinned,
                    onClick = {
                        editingId = note.id
                        titleInput = note.title
                        bodyInput = note.body
                        categoryInput = note.category
                    },
                    contentPadding = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_card_${note.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(glass.badgePendingBg)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = note.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.accentCyan
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { onTogglePin(note) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (note.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = stringResource(R.string.cd_pin_chat),
                                        tint = if (note.isPinned) glass.accentCyan else glass.subtleText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteNote(note.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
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
                        if (note.body.isNotBlank()) {
                            Text(
                                text = note.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.subtleText,
                                maxLines = 4,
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
internal fun TodoTabContent(
    uiState: ProductivityUiState,
    onAddTodo: (title: String, notes: String, priority: TodoPriority) -> Unit,
    onToggleTodo: (com.pikaa.ai.domain.model.TodoItem) -> Unit,
    onScheduleTodoAlert: (com.pikaa.ai.domain.model.TodoItem) -> Unit = {},
    onDeleteTodo: (String) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current
    var title by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(TodoPriority.MEDIUM) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("productivity_todos_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                accentBorder = true,
                contentPadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.prod_todo_add_header),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HubGlassInputField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = stringResource(R.string.prod_todo_input_hint),
                        monospace = false,
                        minLines = 1,
                        testTag = "todo_title_input"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TodoPriority.entries.forEach { p ->
                            HubChoicePill(
                                label = p.label,
                                selected = priority == p,
                                onClick = { priority = p },
                                testTag = "todo_priority_${p.name.lowercase()}"
                            )
                        }
                    }
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAddTodo(title, "", priority)
                            title = ""
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("todo_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.prod_todo_add_action))
                    }
                }
            }
        }

        if (uiState.todos.isEmpty()) {
            item {
                ProductivityEmptyCard(
                    title = stringResource(R.string.prod_todo_empty_title),
                    subtitle = stringResource(R.string.prod_todo_empty_subtitle)
                )
            }
        } else {
            items(uiState.todos, key = { it.id }) { item ->
                val badgeColor = when (item.priority) {
                    TodoPriority.HIGH -> PriorityHighColor
                    TodoPriority.MEDIUM -> PriorityMediumColor
                    TodoPriority.LOW -> PriorityLowColor
                }
                LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    elevated = !item.isCompleted,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleTodo(item)
                    },
                    contentPadding = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("todo_card_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (item.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (item.isCompleted) PriorityLowColor else glass.accentCyan,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (item.isCompleted) glass.subtleText else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.priority.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor
                            )
                        }
                        if (!item.isCompleted) {
                            IconButton(
                                onClick = { onScheduleTodoAlert(item) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("todo_alert_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = stringResource(R.string.cd_schedule_deadline_alert),
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDeleteTodo(item.id) },
                            modifier = Modifier.minimumInteractiveComponentSize()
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

@Composable
internal fun PlannerTabContent(
    uiState: ProductivityUiState,
    onSelectDate: (String) -> Unit,
    onAddEvent: (title: String, startTime: String, endTime: String, notes: String) -> Unit,
    onScheduleEventAlert: (com.pikaa.ai.domain.model.PlannerEvent) -> Unit = {},
    onDeleteEvent: (String) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current
    var title by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("09:00") }
    var endTime by remember { mutableStateOf("10:00") }
    var notes by remember { mutableStateOf("") }

    val dateOptions = remember {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE d", Locale.getDefault())
        (0..4).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            val key = keyFmt.format(cal.time)
            val label = when (offset) {
                0 -> "Today"
                1 -> "Tomorrow"
                else -> labelFmt.format(cal.time)
            }
            key to label
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("productivity_planner_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dateOptions, key = { it.first }) { (key, label) ->
                    HubChoicePill(
                        label = label,
                        selected = uiState.selectedDateKey == key,
                        icon = Icons.Outlined.CalendarMonth,
                        onClick = { onSelectDate(key) },
                        testTag = "planner_day_$key"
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.prod_planner_add_header),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HubGlassInputField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = stringResource(R.string.prod_planner_title_hint),
                        monospace = false,
                        minLines = 1,
                        testTag = "planner_title_input"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HubGlassInputField(
                            value = startTime,
                            onValueChange = { startTime = it },
                            placeholder = "09:00",
                            monospace = true,
                            minLines = 1,
                            testTag = "planner_start_input",
                            modifier = Modifier.weight(1f)
                        )
                        HubGlassInputField(
                            value = endTime,
                            onValueChange = { endTime = it },
                            placeholder = "10:00",
                            monospace = true,
                            minLines = 1,
                            testTag = "planner_end_input",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HubGlassInputField(
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = stringResource(R.string.prod_planner_notes_hint),
                        monospace = false,
                        minLines = 2,
                        testTag = "planner_notes_input"
                    )
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAddEvent(title, startTime, endTime, notes)
                            title = ""
                            notes = ""
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("planner_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.prod_planner_add_action))
                    }
                }
            }
        }

        val dayEvents = uiState.eventsForSelectedDate
        if (dayEvents.isEmpty()) {
            item {
                ProductivityEmptyCard(
                    title = stringResource(R.string.prod_planner_empty_title),
                    subtitle = stringResource(R.string.prod_planner_empty_subtitle)
                )
            }
        } else {
            items(dayEvents, key = { it.id }) { event ->
                LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    elevated = true,
                    contentPadding = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.badgePendingBg)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "${event.startTime}\n${event.endTime}",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentCyan
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (event.notes.isNotBlank()) {
                                Text(
                                    text = event.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                        }
                        IconButton(
                            onClick = { onScheduleEventAlert(event) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("planner_alert_${event.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = stringResource(R.string.cd_schedule_study_alert),
                                tint = glass.accentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteEvent(event.id) },
                            modifier = Modifier.minimumInteractiveComponentSize()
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

@Composable
internal fun RemindersTabContent(
    reminders: List<LocalReminder>,
    onScheduleReminder: (title: String, message: String, delayMinutes: Int) -> Unit,
    onDeleteReminder: (LocalReminder) -> Unit,
    onOpenNotificationsCenter: () -> Unit = {}
) {
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var selectedDelayMinutes by remember { mutableIntStateOf(15) }
    val delayPresets = listOf(1 to "1m", 5 to "5m", 15 to "15m", 30 to "30m", 60 to "1h", 180 to "3h")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("productivity_reminders_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                accentBorder = true,
                onClick = onOpenNotificationsCenter,
                contentPadding = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reminders_open_smart_center_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.prod_smart_notif_banner_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.prod_smart_notif_banner_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.cd_open_notifications),
                        tint = glass.accentCyan,
                        modifier = Modifier.size(18.dp)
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.prod_reminder_add_header),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    HubGlassInputField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = stringResource(R.string.prod_reminder_title_hint),
                        monospace = false,
                        minLines = 1,
                        testTag = "reminder_title_input"
                    )
                    HubGlassInputField(
                        value = message,
                        onValueChange = { message = it },
                        placeholder = stringResource(R.string.prod_reminder_msg_hint),
                        monospace = false,
                        minLines = 2,
                        testTag = "reminder_message_input"
                    )
                    Text(
                        text = stringResource(R.string.prod_reminder_delay_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.subtleText
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(delayPresets, key = { it.first }) { (mins, label) ->
                            HubChoicePill(
                                label = "In $label",
                                selected = selectedDelayMinutes == mins,
                                onClick = { selectedDelayMinutes = mins },
                                testTag = "reminder_delay_$mins"
                            )
                        }
                    }
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onScheduleReminder(title, message, selectedDelayMinutes)
                            title = ""
                            message = ""
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reminder_schedule_button")
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.prod_reminder_schedule_action))
                    }
                }
            }
        }

        if (reminders.isEmpty()) {
            item {
                ProductivityEmptyCard(
                    title = stringResource(R.string.prod_reminder_empty_title),
                    subtitle = stringResource(R.string.prod_reminder_empty_subtitle)
                )
            }
        } else {
            items(reminders, key = { it.id }) { reminder ->
                val timeLabel = remember(reminder.triggerAtMillis) {
                    SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()).format(Date(reminder.triggerAtMillis))
                }
                LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    elevated = reminder.isActive,
                    accentBorder = reminder.isActive,
                    contentPadding = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_card_${reminder.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(glass.badgePendingBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = if (reminder.isActive) glass.accentCyan else glass.subtleText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = reminder.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${if (reminder.isActive) "Scheduled" else "Completed"} · $timeLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (reminder.isActive) glass.accentCyan else glass.subtleText
                            )
                            if (reminder.message.isNotBlank()) {
                                Text(
                                    text = reminder.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDeleteReminder(reminder) },
                            modifier = Modifier.minimumInteractiveComponentSize()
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

@Composable
internal fun TemplatesTabContent(
    uiState: ProductivityUiState,
    onSelectTemplate: (WritingTemplateType) -> Unit,
    onSelectTone: (String) -> Unit,
    onInputChanged: (String) -> Unit,
    onUseSample: () -> Unit,
    onGenerate: () -> Unit,
    onStop: () -> Unit,
    onCopyText: (String) -> Unit,
    onContinueInChat: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current
    val tones = listOf("Professional", "Warm & Friendly", "Persuasive", "Concise", "Formal")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("productivity_templates_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(WritingTemplateType.entries, key = { it.name }) { template ->
                    val selected = template == uiState.selectedTemplate
                    LiquidGlassCard(
                        shape = RoundedCornerShape(20.dp),
                        elevated = selected,
                        accentBorder = selected,
                        onClick = { onSelectTemplate(template) },
                        contentPadding = 14.dp,
                        modifier = Modifier
                            .width(184.dp)
                            .testTag("template_card_${template.name.lowercase()}")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Email,
                                    contentDescription = null,
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = template.badge.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentCyan
                                )
                            }
                            Text(
                                text = template.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = template.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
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
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.selectedTemplate.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = onUseSample,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = glass.accentCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.hub_use_sample), color = glass.accentCyan)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(tones, key = { it }) { tone ->
                            HubChoicePill(
                                label = tone,
                                selected = uiState.templateTone == tone,
                                onClick = { onSelectTone(tone) },
                                testTag = "template_tone_${tone.lowercase().replace(" ", "_")}"
                            )
                        }
                    }

                    HubGlassInputField(
                        value = uiState.templateInput,
                        onValueChange = onInputChanged,
                        placeholder = uiState.selectedTemplate.inputHint,
                        monospace = false,
                        minLines = 3,
                        testTag = "template_brief_input"
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (uiState.isTemplateStreaming) {
                            Button(
                                onClick = onStop,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.chat_action_stop))
                            }
                        } else {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onGenerate()
                                },
                                enabled = uiState.templateInput.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("template_generate_button")
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.prod_template_generate_action))
                            }
                        }

                        OutlinedButton(
                            onClick = onContinueInChat,
                            border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(stringResource(R.string.hub_continue_in_chat), color = glass.accentCyan)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = glass.accentCyan, modifier = Modifier.size(16.dp))
                        }
                    }

                    AnimatedVisibility(visible = uiState.templateError != null) {
                        uiState.templateError?.let { HubErrorBanner(message = it) }
                    }
                }
            }
        }

        if (uiState.templateOutput.isNotBlank() || uiState.isTemplateStreaming) {
            item {
                HubStreamingMarkdownCard(
                    title = "${uiState.selectedTemplate.title} · ${uiState.templateTone}",
                    content = uiState.templateOutput,
                    isStreaming = uiState.isTemplateStreaming,
                    onCopyFull = { onCopyText(uiState.templateOutput) },
                    onCopyCode = onCopyText,
                    testTag = "template_output_card"
                )
            }
        }
    }
}

@Composable
private fun ProductivityEmptyCard(title: String, subtitle: String) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        contentPadding = 20.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText
            )
        }
    }
}
