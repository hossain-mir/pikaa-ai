package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.local.AttachmentItem
import com.example.ui.theme.LocalPikaaColors

/**
 * Clean, Simple, Professional Composer / Input Bar
 * - Dark gray pill background (#1E1F24)
 * - Subtle border (#2E3038)
 * - Left: "+" attachment button
 * - Center: Clean text input
 * - Right: Mic / Voice button and Send button
 */
@Composable
fun CommandInputBar(
    text: String,
    onTextChanged: (String) -> Unit,
    onSend: () -> Unit,
    isListening: Boolean,
    onMicClick: () -> Unit,
    isThinking: Boolean = false,
    onStopGeneration: () -> Unit = {},
    attachments: List<AttachmentItem> = emptyList(),
    onAttachImages: (List<Uri>) -> Unit = {},
    onAttachFiles: (List<Uri>) -> Unit = {},
    onRemoveAttachment: (String) -> Unit = {},
    onRetryAttachment: (String) -> Unit = {},
    onPreviewImage: (AttachmentItem) -> Unit = {},
    placeholder: String = "Write your message...",
    // Backward compatibility helpers
    attachedImageUri: String? = null,
    onAttachImage: (Uri) -> Unit = {},
    onRemoveAttachedImage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalPikaaColors.current
    val isDark = colors.isDark
    val composerBg = if (isDark) Color(0xFF151E36) else Color(0xFFF3F6FC)
    val outerBg = if (isDark) Color(0xFF10182C) else Color(0xFFFFFFFF)
    val borderColor = if (isDark) Color(0xFF223052) else Color(0xFFDCE6F7)
    val textColor = colors.primaryText
    val hintColor = colors.inputHint
    val iconColor = colors.iconColor
    val accentBlue = colors.blue

    val effectiveAttachments = remember(attachments, attachedImageUri) {
        if (attachments.isNotEmpty()) {
            attachments
        } else if (!attachedImageUri.isNullOrBlank()) {
            listOf(
                AttachmentItem(
                    uri = attachedImageUri,
                    name = "Image Attachment",
                    mimeType = "image/jpeg",
                    isImage = true,
                    uploadProgress = 1.0f,
                    isUploading = false
                )
            )
        } else {
            emptyList()
        }
    }

    val canSend = text.isNotBlank() || effectiveAttachments.isNotEmpty()
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var dialogPreviewItem by remember { mutableStateOf<AttachmentItem?>(null) }

    // Multi-photo picker
    val multiplePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            onAttachImages(uris)
            if (uris.size == 1) {
                onAttachImage(uris.first())
            }
        }
    }

    // Document file picker
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            onAttachFiles(uris)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        // Attachments Preview Row
        AnimatedVisibility(
            visible = effectiveAttachments.isNotEmpty(),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut()
        ) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("attached_items_preview_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(effectiveAttachments, key = { it.id }) { item ->
                    CleanAttachmentCard(
                        item = item,
                        onRemove = {
                            if (attachments.isNotEmpty()) {
                                onRemoveAttachment(item.id)
                            } else {
                                onRemoveAttachedImage()
                            }
                        },
                        onRetry = { onRetryAttachment(item.id) },
                        onTap = {
                            if (item.isImage) {
                                dialogPreviewItem = item
                                onPreviewImage(item)
                            }
                        }
                    )
                }
            }
        }

        // Main VDPAI Frosted Pill Composer Bar
        val outerPillShape = RoundedCornerShape(30.dp)
        val innerPillShape = RoundedCornerShape(24.dp)
        val shadowCol = if (isDark) Color(0x44000000) else Color(0x1C0D6EFD)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (isDark) 6.dp else 12.dp,
                    shape = outerPillShape,
                    ambientColor = shadowCol,
                    spotColor = shadowCol
                )
                .clip(outerPillShape)
                .background(outerBg)
                .border(1.dp, borderColor, outerPillShape)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isListening) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(innerPillShape)
                        .background(composerBg)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                    )
                    Text(
                        text = "Listening...",
                        color = textColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onMicClick,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                        .testTag("stop_listening_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = "Stop Listening",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                // Inner soft pill containing paperclip + input + mic
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp, max = 128.dp)
                        .clip(innerPillShape)
                        .background(composerBg)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Paperclip Attachment Button on Left
                    Box {
                        IconButton(
                            onClick = { showAttachmentMenu = true },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("attachment_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AttachFile,
                                contentDescription = "Add attachment",
                                tint = iconColor,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showAttachmentMenu,
                            onDismissRequest = { showAttachmentMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Photos & Images") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AddPhotoAlternate,
                                        contentDescription = "Photos",
                                        tint = accentBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showAttachmentMenu = false
                                    try {
                                        multiplePhotoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    } catch (_: Exception) {}
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Documents & Files") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AttachFile,
                                        contentDescription = "Files",
                                        tint = accentBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showAttachmentMenu = false
                                    try {
                                        filePickerLauncher.launch(arrayOf("*/*"))
                                    } catch (_: Exception) {}
                                }
                            )
                        }
                    }

                    // Center Text Input
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (text.isEmpty()) {
                            Text(
                                text = if (isThinking) "VDPAI is thinking..." else placeholder,
                                color = hintColor,
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        BasicTextField(
                            value = text,
                            onValueChange = onTextChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("command_input_field"),
                            textStyle = TextStyle(
                                color = textColor,
                                fontSize = 14.5.sp
                            ),
                            cursorBrush = SolidColor(accentBlue),
                            singleLine = false,
                            maxLines = 5,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
                        )
                    }

                    // Microphone Button on Right of inner pill
                    IconButton(
                        onClick = onMicClick,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("mic_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice Input",
                            tint = iconColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Vivid Royal Blue Paper-Plane Send (or Stop while generating) Button
                if (isThinking) {
                    IconButton(
                        onClick = onStopGeneration,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .testTag("stop_generation_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop Generation",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = { if (canSend) onSend() },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (canSend) accentBlue else Color.Transparent)
                            .testTag("send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send Message",
                            tint = if (canSend) Color.White else accentBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }

    // Full-screen / Dialog Image Preview
    if (dialogPreviewItem != null) {
        Dialog(onDismissRequest = { dialogPreviewItem = null }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDark) Color(0xFF18191E) else Color(0xFFFFFFFF))
                    .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dialogPreviewItem?.name ?: "Image Preview",
                            color = textColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        IconButton(
                            onClick = { dialogPreviewItem = null },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close preview",
                                tint = iconColor
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black)
                    ) {
                        AsyncImage(
                            model = dialogPreviewItem?.uri,
                            contentDescription = "Expanded preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanAttachmentCard(
    item: AttachmentItem,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
    onTap: () -> Unit
) {
    val isDark = LocalPikaaColors.current.isDark
    val cardBg = if (isDark) Color(0xFF21232B) else Color(0xFFE2E8F0)
    val borderColor = if (isDark) Color(0xFF2E3038) else Color(0xFFCBD5E1)
    val textColor = if (isDark) Color(0xFFFFFFFF) else Color(0xFF0F172A)
    val hintColor = if (isDark) Color(0xFF8E8EA0) else Color(0xFF64748B)

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onTap)
            .padding(4.dp)
    ) {
        if (item.isImage) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = item.uri,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                if (item.isUploading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            progress = { item.uploadProgress },
                            modifier = Modifier.size(18.dp),
                            color = Color(0xFF3B82F6),
                            strokeWidth = 2.dp
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .widthIn(max = 160.dp)
                    .height(48.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = "File",
                    tint = Color(0xFF3B82F6),
                    modifier = Modifier.size(20.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        color = textColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.formattedSize.ifBlank { item.fileExtension },
                        color = hintColor,
                        fontSize = 9.sp
                    )
                }
            }
        }

        // Remove button
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(16.dp)
                .clip(CircleShape)
                .background(Color(0xFF333333))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove",
                tint = Color.White,
                modifier = Modifier.size(10.dp)
            )
        }
    }
}
