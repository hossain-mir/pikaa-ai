package com.example.plugin.views

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.plugin.PluginDataManager
import com.example.ui.theme.PikaaTextDim
import com.example.ui.theme.PikaaTextPrimary
import com.example.ui.theme.PikaaTextSecondary
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.waterDropCapsule

@Composable
fun HabitTrackerPluginView(
    pluginDataManager: PluginDataManager,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tasks by pluginDataManager.tasksFlow.collectAsState()
    var isAddingTask by remember { mutableStateOf(false) }
    var taskTitleInput by remember { mutableStateOf("") }
    var taskPriority by remember { mutableStateOf("Medium") }
    var filterMode by remember { mutableIntStateOf(0) } // 0 = All, 1 = Pending, 2 = Completed

    val accentColor = Color(0xFFFF4081)

    val completedCount = tasks.count { it.isCompleted }
    val totalCount = tasks.size
    val progress = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f

    val filteredTasks = when (filterMode) {
        1 -> tasks.filter { !it.isCompleted }
        2 -> tasks.filter { it.isCompleted }
        else -> tasks
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        // Progress Summary Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(16.dp),
                    borderWidth = 1.2.dp,
                    tintColor = accentColor
                )
                .padding(14.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Today's Progress", color = PikaaTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("$completedCount / $totalCount Done", color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = accentColor,
                    trackColor = Color.White.copy(alpha = 0.1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Filter Pills & Add Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("All", "Pending", "Done").forEachIndexed { idx, label ->
                    val isSel = filterMode == idx
                    Box(
                        modifier = Modifier
                            .waterDropCapsule(accentColor = if (isSel) accentColor else Color.White.copy(0.2f))
                            .clickable { filterMode = idx }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(label, color = if (isSel) accentColor else PikaaTextDim, fontSize = 11.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .waterDropCapsule(accentColor = accentColor)
                    .clickable { isAddingTask = !isAddingTask }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isAddingTask) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isAddingTask) "Close" else "Add Task", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Add Task Inline Input
        AnimatedVisibility(visible = isAddingTask) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = taskTitleInput,
                        onValueChange = { taskTitleInput = it },
                        placeholder = { Text("Task description...", color = PikaaTextDim) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PikaaTextPrimary,
                            unfocusedTextColor = PikaaTextPrimary,
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = Color.White.copy(0.2f)
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .waterDropCapsule(accentColor = accentColor)
                            .clickable {
                                if (taskTitleInput.isNotBlank()) {
                                    pluginDataManager.addTask(taskTitleInput, taskPriority)
                                    taskTitleInput = ""
                                    isAddingTask = false
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text("Save", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Tasks List
        if (filteredTasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No tasks found in this view.", color = PikaaTextDim, fontSize = 12.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredTasks, key = { it.id }) { task ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(
                                shape = RoundedCornerShape(12.dp),
                                borderWidth = 1.dp,
                                tintColor = if (task.isCompleted) Color(0xFF00E676) else accentColor
                            )
                            .clickable { pluginDataManager.toggleTask(task.id) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (task.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (task.isCompleted) Color(0xFF00E676) else PikaaTextDim,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = task.title,
                                    color = if (task.isCompleted) PikaaTextDim else PikaaTextPrimary,
                                    fontSize = 13.sp,
                                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                )
                            }

                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Delete",
                                tint = PikaaTextDim,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { pluginDataManager.deleteTask(task.id) }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Action Buttons Row: Clear Completed & Send to Chat
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .waterDropCapsule(accentColor = Color.White.copy(0.2f))
                    .clickable { pluginDataManager.clearCompletedTasks() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.DeleteSweep, contentDescription = null, tint = PikaaTextDim, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear Done", color = PikaaTextDim, fontSize = 11.sp)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1.4f)
                    .waterDropCapsule(accentColor = accentColor)
                    .clickable {
                        val pendingTitles = tasks.filter { !it.isCompleted }.take(3).joinToString(", ") { it.title }
                        val summary = "🎯 [Tasks Plugin] Progress: $completedCount/$totalCount tasks done (${"%.0f".format(progress * 100)}%). Pending: ${if (pendingTitles.isNotBlank()) pendingTitles else "All completed!"}"
                        onSendToChat(summary)
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Summary to Chat", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
