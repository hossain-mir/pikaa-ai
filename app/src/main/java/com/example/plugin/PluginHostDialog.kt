package com.example.plugin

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.plugin.views.CalculatorPluginView
import com.example.plugin.views.DeviceToolsPluginView
import com.example.plugin.views.HabitTrackerPluginView
import com.example.plugin.views.ImageGeneratorPluginView
import com.example.plugin.views.NotesPluginView
import com.example.plugin.views.QrStudioPluginView
import com.example.plugin.views.TimerPluginView
import com.example.plugin.views.TranslatorPluginView
import com.example.plugin.views.WeatherPluginView
import com.example.plugin.views.WebSearchPluginView
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PluginHostSheet(
    plugin: PluginApp,
    pluginDataManager: PluginDataManager,
    onDismiss: () -> Unit,
    onSendToChat: (String) -> Unit,
    onSpeak: (String) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HumeiraCardDark,
        contentColor = HumeiraPrimaryText,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Plugin Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(HumeiraPurpleDeep.copy(alpha = 0.35f))
                            .border(1.dp, HumeiraPurpleNeon.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = plugin.icon,
                            contentDescription = plugin.title,
                            tint = HumeiraPurpleNeon,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = plugin.title,
                                color = HumeiraPrimaryText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (plugin.badge != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(HumeiraPurpleLight.copy(alpha = 0.2f))
                                        .border(0.8.dp, HumeiraPurpleBorder, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = plugin.badge,
                                        color = HumeiraPurpleNeon,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Text(
                            text = plugin.description,
                            color = HumeiraTextDim,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }

                // Close button
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(HumeiraPurpleLight.copy(alpha = 0.18f))
                        .border(1.dp, HumeiraPurpleBorder, CircleShape)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = HumeiraPurpleNeon,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Sub-plugin content
            when (plugin.id) {
                PluginRegistry.ID_AI_PDF -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "AI PDF & Document Analyzer",
                            color = HumeiraPrimaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Upload any research paper, report, or contract. HANIYA AI will extract key metrics, summarize findings, and answer questions directly from the document.",
                            color = HumeiraTextSecondary,
                            fontSize = 13.5.sp
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x2500E5FF))
                                .border(1.dp, Color(0x6000E5FF), RoundedCornerShape(16.dp))
                                .clickable {
                                    onSendToChat("Please analyze this document, summarize the main points, and extract key action items:")
                                    onDismiss()
                                }
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Launch AI Document Analysis",
                                color = Color(0xFF00E5FF),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                PluginRegistry.ID_CODE_COPILOT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Code Copilot Programming Partner",
                            color = HumeiraPrimaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ask HANIYA AI to write code, review architecture, debug stack traces, optimize performance, or write tests in any language.",
                            color = HumeiraTextSecondary,
                            fontSize = 13.5.sp
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x250EA5E9))
                                .border(1.dp, Color(0x600EA5E9), RoundedCornerShape(16.dp))
                                .clickable {
                                    onSendToChat("Act as an expert software architect and help me build:")
                                    onDismiss()
                                }
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Start Code Copilot Session",
                                color = Color(0xFF38BDF8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                PluginRegistry.ID_CREATIVE_WRITER -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Creative Writer & Copywriter",
                            color = HumeiraPrimaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Generate compelling essays, storytelling, high-converting copy, marketing campaigns, and polished executive communication.",
                            color = HumeiraTextSecondary,
                            fontSize = 13.5.sp
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x250284C7))
                                .border(1.dp, Color(0x600284C7), RoundedCornerShape(16.dp))
                                .clickable {
                                    onSendToChat("Write a compelling, professional piece about:")
                                    onDismiss()
                                }
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Launch Creative Writer",
                                color = Color(0xFF00E5FF),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                PluginRegistry.ID_IMAGE_GEN -> {
                    ImageGeneratorPluginView(
                        onSendToChat = {
                            onSendToChat(it)
                            onDismiss()
                        }
                    )
                }
                PluginRegistry.ID_CALCULATOR -> {
                    CalculatorPluginView(
                        onSendToChat = {
                            onSendToChat(it)
                            onDismiss()
                        }
                    )
                }
                PluginRegistry.ID_WEATHER -> {
                    WeatherPluginView(
                        pluginDataManager = pluginDataManager,
                        onSendToChat = {
                            onSendToChat(it)
                            onDismiss()
                        }
                    )
                }
                PluginRegistry.ID_NOTES -> {
                    NotesPluginView(
                        pluginDataManager = pluginDataManager,
                        onSendToChat = {
                            onSendToChat(it)
                            onDismiss()
                        }
                    )
                }
                PluginRegistry.ID_TIMER -> {
                    TimerPluginView(
                        onSendToChat = {
                            onSendToChat(it)
                            onDismiss()
                        }
                    )
                }
                PluginRegistry.ID_TRANSLATOR -> {
                    TranslatorPluginView(
                        onSendToChat = {
                            onSendToChat(it)
                            onDismiss()
                        },
                        onSpeak = onSpeak
                    )
                }
                PluginRegistry.ID_QR_STUDIO -> {
                    QrStudioPluginView(
                        onSendToChat = {
                            onSendToChat(it)
                            onDismiss()
                        }
                    )
                }
                PluginRegistry.ID_DEVICE_TOOLS -> {
                    DeviceToolsPluginView(
                        onSendToChat = {
                            onSendToChat(it)
                            onDismiss()
                        }
                    )
                }
                PluginRegistry.ID_HABITS -> {
                    HabitTrackerPluginView(
                        pluginDataManager = pluginDataManager,
                        onSendToChat = {
                            onSendToChat(it)
                            onDismiss()
                        }
                    )
                }
                PluginRegistry.ID_WEB_SEARCH -> {
                    WebSearchPluginView(
                        onSendToChat = {
                            onSendToChat(it)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}
