package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.local.ChatMessageEntity
import com.example.ui.theme.LocalPikaaColors
import com.example.ui.theme.VdpaiRoyalBlue
import com.example.ui.theme.VdpaiRoyalBlueDeep
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Premium VDPAI Chat Message Bubble Item
 * - User messages: Right-aligned vivid royal-blue bubble with white text, inline timestamp, circular user avatar on right
 * - AI messages: Left-aligned soft cool-gray bubble with navy text, inline timestamp, circular 3D robot avatar on left, compact action bar
 */
@Composable
fun MessageItem(
    message: ChatMessageEntity,
    onReplayAudio: (String) -> Unit,
    onRegenerate: () -> Unit = {},
    onDeleteMessage: (Long) -> Unit = {},
    isLatest: Boolean = false,
    isSpeakingThisMessage: Boolean = false,
    showTimestamps: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var previewImageUri by remember { mutableStateOf<String?>(null) }
    var userRating by remember { mutableStateOf<Int?>(null) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val isUser = message.sender == ChatMessageEntity.SENDER_USER
    val colors = LocalPikaaColors.current
    val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.US) }
    val timeStr = timeFormatter.format(Date(message.timestamp))

    val imageAttachments = remember(message) {
        message.getAttachments().filter { it.isImage }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 14.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            // USER MESSAGE (Right-aligned royal blue bubble + circular user avatar)
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    if (imageAttachments.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            items(imageAttachments) { item ->
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { previewImageUri = item.uri }
                                ) {
                                    AsyncImage(
                                        model = item.uri,
                                        contentDescription = "User upload",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }

                    val userBubbleShape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 6.dp,
                        bottomStart = 20.dp,
                        bottomEnd = 20.dp
                    )
                    Column(
                        modifier = Modifier
                            .widthIn(max = 278.dp)
                            .shadow(
                                elevation = 6.dp,
                                shape = userBubbleShape,
                                ambientColor = Color(0x300D6EFD),
                                spotColor = Color(0x300D6EFD)
                            )
                            .clip(userBubbleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(VdpaiRoyalBlue, Color(0xFF1674FF))
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 11.dp)
                    ) {
                        Text(
                            text = message.message,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            lineHeight = 21.sp
                        )
                        if (showTimestamps) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = timeStr,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 10.5.sp,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Circular blue user avatar
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (colors.isDark) Color(0xFF1E3A8A) else Color(0xFFD6E6FF))
                        .border(1.dp, if (colors.isDark) Color(0xFF3B82F6) else Color(0xFFBCD5FF), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "User Avatar",
                        tint = if (colors.isDark) Color(0xFF93C5FD) else VdpaiRoyalBlueDeep,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            // AI MESSAGE (Left-aligned 3D robot avatar + soft cool-gray rounded bubble)
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.Start,
                modifier = Modifier.fillMaxWidth()
            ) {
                VdpaiRobotAvatar(
                    size = 34.dp,
                    modifier = Modifier.padding(top = 2.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.Start,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    val aiBubbleShape = RoundedCornerShape(
                        topStart = 6.dp,
                        topEnd = 20.dp,
                        bottomStart = 20.dp,
                        bottomEnd = 20.dp
                    )
                    Column(
                        modifier = Modifier
                            .widthIn(max = 286.dp)
                            .clip(aiBubbleShape)
                            .background(colors.bubblePikaa)
                            .border(
                                width = 1.dp,
                                color = if (colors.isDark) colors.border else Color(0xFFE5EAF3),
                                shape = aiBubbleShape
                            )
                            .padding(horizontal = 15.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = message.message,
                            color = colors.primaryText,
                            fontSize = 14.5.sp,
                            lineHeight = 21.5.sp
                        )

                        if (showTimestamps) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = timeStr,
                                color = colors.hintText,
                                fontSize = 10.5.sp
                            )
                        }
                    }

                    // Compact Subtle Action Bar (Copy, Like, Dislike, On-Demand TTS, Share, More)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(top = 2.dp, start = 2.dp)
                    ) {
                        val iconTint = colors.hintText

                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("VDPAI Response", message.message)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy message",
                                tint = iconTint,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                userRating = if (userRating == 1) null else 1
                                Toast.makeText(context, if (userRating == 1) "Feedback saved" else "Feedback removed", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = if (userRating == 1) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = "Good response",
                                tint = if (userRating == 1) colors.blue else iconTint,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                userRating = if (userRating == -1) null else -1
                                Toast.makeText(context, if (userRating == -1) "Feedback saved" else "Feedback removed", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = if (userRating == -1) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                                contentDescription = "Bad response",
                                tint = if (userRating == -1) Color(0xFFEF4444) else iconTint,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        // On-Demand Speaker / Stop TTS Button
                        IconButton(
                            onClick = { onReplayAudio(message.message) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeakingThisMessage) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isSpeakingThisMessage) "Stop reading" else "Read aloud",
                                tint = if (isSpeakingThisMessage) colors.blue else iconTint,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, message.message)
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share VDPAI response"))
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share",
                                tint = iconTint,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "More options",
                                    tint = iconTint,
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                if (isLatest) {
                                    DropdownMenuItem(
                                        text = { Text("Regenerate") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = "Regenerate",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onRegenerate()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Delete", color = Color(0xFFEF4444)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete",
                                            tint = Color(0xFFEF4444),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        onDeleteMessage(message.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Full-screen Image Preview Dialog
    if (previewImageUri != null) {
        Dialog(onDismissRequest = { previewImageUri = null }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = previewImageUri,
                    contentDescription = "Full image preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                )
                IconButton(
                    onClick = { previewImageUri = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close preview",
                        tint = Color.White
                    )
                }
            }
        }
    }
}
