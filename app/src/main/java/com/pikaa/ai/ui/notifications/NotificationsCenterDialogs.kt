package com.pikaa.ai.ui.notifications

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.pikaa.ai.domain.model.IntelligentNotificationCategory
import com.pikaa.ai.domain.model.NotificationRepeatCadence
import com.pikaa.ai.domain.model.SmartNotificationRule
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class TimingPreset(
    val id: String,
    val label: String,
    val computeTriggerMillis: () -> Long
)

private fun buildTimingPresets(): List<TimingPreset> = listOf(
    TimingPreset("5m", "In 5m") { System.currentTimeMillis() + 5 * 60_000L },
    TimingPreset("15m", "In 15m") { System.currentTimeMillis() + 15 * 60_000L },
    TimingPreset("1h", "In 1 hour") { System.currentTimeMillis() + 60 * 60_000L },
    TimingPreset("3h", "In 3 hours") { System.currentTimeMillis() + 180 * 60_000L },
    TimingPreset("tonight", "Tonight 20:00") {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= System.currentTimeMillis() + 60_000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        cal.timeInMillis
    },
    TimingPreset("tomorrow", "Tomorrow 08:00") {
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
)

@Composable
internal fun CreateSmartNotificationDialog(
    editingRule: SmartNotificationRule? = null,
    initialCategory: IntelligentNotificationCategory = IntelligentNotificationCategory.STUDY_SCHEDULE,
    onDismiss: () -> Unit,
    onSave: (
        existingRuleId: String?,
        category: IntelligentNotificationCategory,
        title: String,
        message: String,
        aiPrompt: String,
        scheduledAtMillis: Long,
        repeatCadence: NotificationRepeatCadence
    ) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val presets = remember { buildTimingPresets() }
    var category by remember(editingRule, initialCategory) {
        mutableStateOf(editingRule?.category ?: initialCategory)
    }
    var title by remember(editingRule) { mutableStateOf(editingRule?.title.orEmpty()) }
    var message by remember(editingRule) { mutableStateOf(editingRule?.message.orEmpty()) }
    var aiPrompt by remember(editingRule) { mutableStateOf(editingRule?.aiPrompt.orEmpty()) }
    var repeatCadence by remember(editingRule) {
        mutableStateOf(editingRule?.repeatCadence ?: NotificationRepeatCadence.ONCE)
    }
    var selectedPresetId by remember { mutableStateOf("15m") }
    var scheduledAtMillis by remember(editingRule) {
        mutableLongStateOf(
            editingRule?.scheduledAtMillis?.takeIf { it > System.currentTimeMillis() }
                ?: (System.currentTimeMillis() + 15 * 60_000L)
        )
    }

    val timeFormat = remember { SimpleDateFormat("EEE, MMM d · HH:mm", Locale.getDefault()) }
    val showAiPromptField = category == IntelligentNotificationCategory.CUSTOM_AI ||
        category == IntelligentNotificationCategory.RESEARCH_UPDATE

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            shape = RoundedCornerShape(28.dp),
            elevated = true,
            accentBorder = true,
            contentPadding = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(max = 680.dp)
                .testTag("create_smart_notification_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = if (editingRule == null) {
                                stringResource(R.string.notif_dialog_create_title)
                            } else {
                                stringResource(R.string.notif_dialog_edit_title)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("notif_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_cancel),
                            tint = glass.subtleText
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.notif_dialog_opt_in_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText
                )

                Text(
                    text = stringResource(R.string.notif_dialog_category_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(IntelligentNotificationCategory.entries, key = { it.name }) { cat ->
                        NotifChoiceChip(
                            label = cat.badgeLabel,
                            selected = category == cat,
                            onClick = { category = cat },
                            testTag = "notif_dialog_cat_${cat.name.lowercase()}"
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.notif_dialog_title_label)) },
                    placeholder = {
                        Text(
                            when (category) {
                                IntelligentNotificationCategory.REMINDER -> "e.g., Submit project notes"
                                IntelligentNotificationCategory.STUDY_SCHEDULE -> "e.g., Linear Algebra 45m Focus"
                                IntelligentNotificationCategory.TASK_DEADLINE -> "e.g., Finish Q4 report draft"
                                IntelligentNotificationCategory.RESEARCH_UPDATE -> "e.g., Quantum Computing Paper Digest"
                                IntelligentNotificationCategory.CUSTOM_AI -> "e.g., Morning Focus & Motivation Brief"
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notif_dialog_title_input")
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(stringResource(R.string.notif_dialog_message_label)) },
                    placeholder = { Text(stringResource(R.string.notif_dialog_message_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notif_dialog_message_input")
                )

                if (showAiPromptField) {
                    OutlinedTextField(
                        value = aiPrompt,
                        onValueChange = { aiPrompt = it },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(stringResource(R.string.notif_dialog_ai_prompt_label))
                            }
                        },
                        placeholder = { Text(stringResource(R.string.notif_dialog_ai_prompt_hint)) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notif_dialog_ai_prompt_input")
                    )
                }

                Text(
                    text = stringResource(R.string.notif_dialog_when_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presets, key = { it.id }) { preset ->
                        NotifChoiceChip(
                            label = preset.label,
                            selected = selectedPresetId == preset.id,
                            onClick = {
                                selectedPresetId = preset.id
                                scheduledAtMillis = preset.computeTriggerMillis()
                            },
                            testTag = "notif_preset_${preset.id}"
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = glass.badgePendingBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Scheduled: ${timeFormat.format(Date(scheduledAtMillis))}",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.accentCyan
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    selectedPresetId = "custom"
                                    val candidate = scheduledAtMillis - 15 * 60_000L
                                    scheduledAtMillis = candidate.coerceAtLeast(System.currentTimeMillis() + 60_000L)
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "15 minutes earlier", tint = glass.accentCyan)
                            }
                            IconButton(
                                onClick = {
                                    selectedPresetId = "custom"
                                    scheduledAtMillis += 15 * 60_000L
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "15 minutes later", tint = glass.accentCyan)
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.notif_dialog_repeat_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(NotificationRepeatCadence.entries, key = { it.name }) { cadence ->
                        NotifChoiceChip(
                            label = cadence.shortLabel,
                            selected = repeatCadence == cadence,
                            onClick = { repeatCadence = cadence },
                            testTag = "notif_cadence_${cadence.name.lowercase()}"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            onSave(
                                editingRule?.id,
                                category,
                                title,
                                message,
                                aiPrompt,
                                scheduledAtMillis,
                                repeatCadence
                            )
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("notif_dialog_save_button")
                    ) {
                        Text(stringResource(R.string.notif_dialog_save_action))
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuietHoursTimePickerDialog(
    initialStartHour: Int,
    initialStartMinute: Int,
    initialEndHour: Int,
    initialEndMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) -> Unit
) {
    val glass = LocalPikaaGlass.current
    var startHour by remember { mutableIntStateOf(initialStartHour.coerceIn(0, 23)) }
    var startMinute by remember { mutableIntStateOf(initialStartMinute.coerceIn(0, 59)) }
    var endHour by remember { mutableIntStateOf(initialEndHour.coerceIn(0, 23)) }
    var endMinute by remember { mutableIntStateOf(initialEndMinute.coerceIn(0, 59)) }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            shape = RoundedCornerShape(26.dp),
            elevated = true,
            accentBorder = true,
            contentPadding = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quiet_hours_dialog")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bedtime,
                        contentDescription = null,
                        tint = glass.accentCyan
                    )
                    Text(
                        text = stringResource(R.string.notif_quiet_window_dialog_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Quick Presets
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        NotifChoiceChip(
                            label = "22:00 – 07:00",
                            selected = startHour == 22 && startMinute == 0 && endHour == 7 && endMinute == 0,
                            onClick = { startHour = 22; startMinute = 0; endHour = 7; endMinute = 0 },
                            testTag = "quiet_preset_night"
                        )
                    }
                    item {
                        NotifChoiceChip(
                            label = "23:00 – 08:00",
                            selected = startHour == 23 && startMinute == 0 && endHour == 8 && endMinute == 0,
                            onClick = { startHour = 23; startMinute = 0; endHour = 8; endMinute = 0 },
                            testTag = "quiet_preset_late"
                        )
                    }
                    item {
                        NotifChoiceChip(
                            label = "09:00 – 17:00",
                            selected = startHour == 9 && startMinute == 0 && endHour == 17 && endMinute == 0,
                            onClick = { startHour = 9; startMinute = 0; endHour = 17; endMinute = 0 },
                            testTag = "quiet_preset_work"
                        )
                    }
                }

                HourStepperRow(
                    label = stringResource(R.string.notif_quiet_start_label),
                    hour = startHour,
                    minute = startMinute,
                    onDecrementHour = { startHour = (startHour + 23) % 24 },
                    onIncrementHour = { startHour = (startHour + 1) % 24 },
                    onToggleHalfHour = { startMinute = if (startMinute == 0) 30 else 0 }
                )

                HourStepperRow(
                    label = stringResource(R.string.notif_quiet_end_label),
                    hour = endHour,
                    minute = endMinute,
                    onDecrementHour = { endHour = (endHour + 23) % 24 },
                    onIncrementHour = { endHour = (endHour + 1) % 24 },
                    onToggleHalfHour = { endMinute = if (endMinute == 0) 30 else 0 }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = { onConfirm(startHour, startMinute, endHour, endMinute) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quiet_hours_save_button")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun HourStepperRow(
    label: String,
    hour: Int,
    minute: Int,
    onDecrementHour: () -> Unit,
    onIncrementHour: () -> Unit,
    onToggleHalfHour: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onDecrementHour,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease hour", tint = glass.accentCyan)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(glass.badgePendingBg)
                    .clickable(onClick = onToggleHalfHour)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%02d:%02d", hour, minute),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.accentCyan
                )
            }
            IconButton(
                onClick = onIncrementHour,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase hour", tint = glass.accentCyan)
            }
        }
    }
}

@Composable
internal fun NotifChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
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
                    if (selected) glass.accentCyan.copy(alpha = 0.8f) else glass.glassBorderTopLeft
                ),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) glass.userBubbleText else MaterialTheme.colorScheme.onSurface
        )
    }
}
