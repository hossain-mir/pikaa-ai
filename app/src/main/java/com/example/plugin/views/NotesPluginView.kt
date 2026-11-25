package com.example.plugin.views

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.plugin.PluginDataManager
import com.example.ui.theme.PikaaCyan
import com.example.ui.theme.PikaaTextDim
import com.example.ui.theme.PikaaTextPrimary
import com.example.ui.theme.PikaaTextSecondary
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.waterDropCapsule

@Composable
fun NotesPluginView(
    pluginDataManager: PluginDataManager,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val notes by pluginDataManager.notesFlow.collectAsState()
    var isAddingNote by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var contentInput by remember { mutableStateOf("") }
    var selectedColorHex by remember { mutableLongStateOf(0xFF00E676) }

    val colorPalette = listOf(
        0xFF00E676, // Mint Green
        0xFF00E5FF, // Cyan
        0xFFFFB300, // Amber
        0xFFB388FF, // Purple
        0xFFFF5252  // Coral
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        // Header with Add Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sticky Notes & Memos (${notes.size})",
                color = PikaaTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            Box(
                modifier = Modifier
                    .waterDropCapsule(accentColor = Color(0xFF00E676))
                    .clickable { isAddingNote = !isAddingNote }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isAddingNote) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = null,
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isAddingNote) "Cancel" else "New Memo",
                        color = Color(0xFF00E676),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Note Creation Form
        AnimatedVisibility(visible = isAddingNote) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(16.dp), tintColor = Color(selectedColorHex))
                    .padding(14.dp)
            ) {
                Column {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        placeholder = { Text("Memo Title (e.g. Project Idea)", color = PikaaTextDim) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PikaaTextPrimary,
                            unfocusedTextColor = PikaaTextPrimary,
                            focusedBorderColor = Color(selectedColorHex),
                            unfocusedBorderColor = Color.White.copy(0.2f)
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = contentInput,
                        onValueChange = { contentInput = it },
                        placeholder = { Text("Write your thoughts or memo content...", color = PikaaTextDim) },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PikaaTextPrimary,
                            unfocusedTextColor = PikaaTextPrimary,
                            focusedBorderColor = Color(selectedColorHex),
                            unfocusedBorderColor = Color.White.copy(0.2f)
                        )
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Color Selector
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            colorPalette.forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .clickable { selectedColorHex = hex }
                                )
                            }
                        }

                        // Save Note Button
                        Box(
                            modifier = Modifier
                                .waterDropCapsule(accentColor = Color(selectedColorHex))
                                .clickable {
                                    if (titleInput.isNotBlank() || contentInput.isNotBlank()) {
                                        pluginDataManager.addOrUpdateNote(
                                            title = titleInput,
                                            content = contentInput,
                                            colorHex = selectedColorHex
                                        )
                                        titleInput = ""
                                        contentInput = ""
                                        isAddingNote = false
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("Save Memo", color = Color(selectedColorHex), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Notes List
        if (notes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No memos saved yet. Tap 'New Memo' above!", color = PikaaTextDim, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    val noteColor = Color(note.colorHex)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(
                                shape = RoundedCornerShape(14.dp),
                                borderWidth = 1.dp,
                                tintColor = noteColor
                            )
                            .padding(12.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (note.isPinned) {
                                        Icon(
                                            imageVector = Icons.Default.PushPin,
                                            contentDescription = "Pinned",
                                            tint = noteColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = note.title,
                                        color = PikaaTextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.PushPin,
                                        contentDescription = "Toggle Pin",
                                        tint = if (note.isPinned) noteColor else PikaaTextDim,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { pluginDataManager.togglePinNote(note.id) }
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = Color(0xFFFF5252),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { pluginDataManager.deleteNote(note.id) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = note.content,
                                color = PikaaTextSecondary,
                                fontSize = 12.sp,
                                maxLines = 3
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(note.formattedDate, color = PikaaTextDim, fontSize = 10.sp)

                                // Send to Humeira Chat
                                Box(
                                    modifier = Modifier
                                        .waterDropCapsule(accentColor = noteColor)
                                        .clickable {
                                            onSendToChat("📝 [Notes Plugin] Note: \"${note.title}\"\n${note.content}")
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = null,
                                            tint = noteColor,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Send to Chat", color = noteColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
