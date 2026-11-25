package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SecurePreferences
import com.example.ui.theme.LocalPikaaColors
import com.example.ui.theme.VdpaiDisplayFont

/**
 * Unified Premium VDPAI Top Header Bar
 * Matches the reference design:
 * [ ← / Menu ]  [ 3D Robot Avatar ]  VDPAI / • Online    [ 🔊 ] [ ↻ ]
 */
@Composable
fun PikaaHeader(
    isListening: Boolean = false,
    isSpeaking: Boolean = false,
    currentLanguage: String = SecurePreferences.LANG_BANGLISH,
    activeModelName: String = "GPT-OSS 120B",
    isVoiceMuted: Boolean = false,
    showBackArrow: Boolean = true,
    onToggleVoiceMute: (() -> Unit)? = null,
    onToggleLanguage: () -> Unit = {},
    onStopSpeaking: () -> Unit = {},
    onClearChat: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenPlugins: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onNewChat: () -> Unit = {},
    onOpenDashboard: () -> Unit = {},
    onOpenDrawer: (() -> Unit)? = null,
    onShareChat: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalPikaaColors.current
    val statusText = when {
        isListening -> "Listening..."
        isSpeaking -> "Speaking..."
        else -> "Online"
    }
    val statusColor = when {
        isListening -> colors.blue
        isSpeaking -> colors.blue
        else -> colors.onlineGreen
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Back / Menu + Robot Avatar + VDPAI • Online
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (showBackArrow) {
                            if (onOpenDrawer != null) onOpenDrawer() else onOpenDashboard()
                        } else {
                            onOpenDrawer?.invoke() ?: onOpenDashboard()
                        }
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("header_menu_button")
                ) {
                    Icon(
                        imageVector = if (showBackArrow) Icons.AutoMirrored.Filled.ArrowBack else Icons.Default.Menu,
                        contentDescription = if (showBackArrow) "Back or Menu" else "Open Menu",
                        tint = colors.iconColor,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(onClick = onOpenDashboard)
                ) {
                    VdpaiRobotAvatar(size = 40.dp)

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Text(
                            text = "VDPAI",
                            color = colors.primaryText,
                            fontFamily = VdpaiDisplayFont,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 1.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = statusText,
                                color = statusColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Right: Speaker toggle & Refresh / New Chat
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = {
                        if (isSpeaking) {
                            onStopSpeaking()
                        } else {
                            onToggleVoiceMute?.invoke() ?: onStopSpeaking()
                        }
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("header_speaker_button")
                ) {
                    Icon(
                        imageVector = if (isVoiceMuted && !isSpeaking) {
                            Icons.AutoMirrored.Filled.VolumeOff
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = if (isSpeaking) "Stop Speaking" else if (isVoiceMuted) "Unmute Audio" else "Audio Ready",
                        tint = if (isSpeaking) colors.blue else colors.iconColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = onNewChat,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("header_new_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddComment,
                        contentDescription = "New Chat",
                        tint = colors.iconColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
