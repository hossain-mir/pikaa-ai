package com.example.ui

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import com.example.plugin.PluginApp
import com.example.plugin.PluginCategory
import com.example.plugin.PluginDataManager
import com.example.plugin.PluginHostSheet
import com.example.plugin.PluginRegistry
import com.example.ui.components.HumeiraFloatingDock
import com.example.ui.theme.*

/**
 * Explore AI Tools Screen for HANIYA AI
 * Features:
 * - Top Futuristic Glass Cards: AI PDF, Code Copilot, Creative Writer, More AI Tools
 * - Neural Memory Quick Link
 * - Categorized AI Tools & Extensions
 * - Search filter & instant activation
 */
@Composable
fun PluginsScreen(
    onNavigateBack: () -> Unit,
    onLaunchPluginInChat: (String) -> Unit,
    onSpeak: (String) -> Unit = {},
    onNavigateToDashboard: () -> Unit = onNavigateBack,
    onNavigateToChat: () -> Unit = onNavigateBack,
    onNavigateToHistory: () -> Unit = onNavigateBack,
    onNavigateToSettings: () -> Unit = onNavigateBack,
    onNavigateToMemory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pluginDataManager = remember { PluginDataManager.getInstance(context) }

    var selectedCategory by remember { mutableStateOf(PluginCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var activeModalPlugin by remember { mutableStateOf<PluginApp?>(null) }

    var pluginStates by remember {
        mutableStateOf(
            PluginRegistry.ALL_PLUGINS.associate { it.id to pluginDataManager.isPluginEnabled(it.id) }
        )
    }

    val filteredPlugins = remember(selectedCategory, searchQuery, pluginStates) {
        PluginRegistry.ALL_PLUGINS.filter { plugin ->
            val matchesCat = selectedCategory == PluginCategory.ALL || plugin.category == selectedCategory
            val matchesQuery = searchQuery.isBlank() ||
                    plugin.title.contains(searchQuery, ignoreCase = true) ||
                    plugin.description.contains(searchQuery, ignoreCase = true) ||
                    plugin.keywords.any { it.contains(searchQuery, ignoreCase = true) }
            matchesCat && matchesQuery
        }
    }

    val activeCount = pluginStates.values.count { it }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .ambientGlassBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
        containerColor = Color.Transparent,
        topBar = {
            // Modern VDPAI Glass Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .futuristicPurpleGlass(
                        shape = RoundedCornerShape(22.dp),
                        borderWidth = 1.2.dp,
                        glowAccent = VdpaiRoyalBlue
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(VdpaiInsetSurface)
                                .border(1.dp, HumeiraPurpleBorder, CircleShape)
                                .clickable { onNavigateBack() }
                                .testTag("plugins_back_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = VdpaiAccentText,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "EXPLORE AI TOOLS",
                                    color = HumeiraPrimaryText,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.1.sp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(VdpaiInsetSurface)
                                        .border(0.8.dp, VdpaiRoyalBlue.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "$activeCount Active",
                                        color = VdpaiAccentText,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = "Smart AI Capabilities for VDPAI",
                                color = HumeiraTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Direct Memory Link in header
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(VdpaiInsetSurface)
                            .border(1.dp, HumeiraPurpleBorder, CircleShape)
                            .clickable { onNavigateToMemory() }
                            .testTag("plugins_memory_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = "Neural Memory",
                            tint = VdpaiAccentText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item { Spacer(modifier = Modifier.height(2.dp)) }

            // ====================================================
            // FEATURED FUTURISTIC GLASS CARDS: AI PDF, Code Copilot, Creative Writer, More AI Tools
            // ====================================================
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "FEATURED AI CAPABILITIES",
                        color = VdpaiAccentText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // AI PDF Card
                        ExploreFeaturedCard(
                            title = "AI PDF",
                            subtitle = "Smart Doc Analysis",
                            icon = Icons.Default.Description,
                            accentColor = VdpaiRoyalBlue,
                            onClick = {
                                val plugin = PluginRegistry.getPluginById(PluginRegistry.ID_AI_PDF)
                                if (plugin != null) activeModalPlugin = plugin
                                else onLaunchPluginInChat("Analyze and summarize this document:")
                            },
                            modifier = Modifier.weight(1f)
                        )

                        // Code Copilot Card
                        ExploreFeaturedCard(
                            title = "Code Copilot",
                            subtitle = "Architect & Debug",
                            icon = Icons.Default.Build,
                            accentColor = Color(0xFF0284C7),
                            onClick = {
                                val plugin = PluginRegistry.getPluginById(PluginRegistry.ID_CODE_COPILOT)
                                if (plugin != null) activeModalPlugin = plugin
                                else onLaunchPluginInChat("Act as Code Copilot and review my code:")
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Creative Writer Card
                        ExploreFeaturedCard(
                            title = "Creative Writer",
                            subtitle = "Stories & Essays",
                            icon = Icons.Default.AutoAwesome,
                            accentColor = Color(0xFF0EA5E9),
                            onClick = {
                                val plugin = PluginRegistry.getPluginById(PluginRegistry.ID_CREATIVE_WRITER)
                                if (plugin != null) activeModalPlugin = plugin
                                else onLaunchPluginInChat("Help me write a creative piece about:")
                            },
                            modifier = Modifier.weight(1f)
                        )

                        // More AI Tools Card
                        ExploreFeaturedCard(
                            title = "More AI Tools",
                            subtitle = "Vision, Voice & QR",
                            icon = Icons.Default.Extension,
                            accentColor = Color(0xFF0284C7),
                            onClick = {
                                selectedCategory = PluginCategory.ALL
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Neural Memory Banner Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .futuristicPurpleGlass(
                            shape = RoundedCornerShape(18.dp),
                            borderWidth = 1.1.dp,
                            glowAccent = VdpaiRoyalBlue
                        )
                        .clickable { onNavigateToMemory() }
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(VdpaiInsetSurface)
                                    .border(1.2.dp, VdpaiRoyalBlue.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Psychology,
                                    contentDescription = null,
                                    tint = VdpaiAccentText,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Column {
                                Text(
                                    text = "VDPAI Memory",
                                    color = HumeiraPrimaryText,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "3D Wireframe Brain & Neural Persona Recall",
                                    color = HumeiraTextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = VdpaiAccentText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Search Filter Box
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Search AI tools (e.g. PDF, copilot, writer, math)...",
                            color = HumeiraTextDim,
                            fontSize = 12.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = VdpaiAccentText,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = HumeiraInputText,
                        unfocusedTextColor = HumeiraInputText,
                        focusedBorderColor = VdpaiRoyalBlue,
                        unfocusedBorderColor = HumeiraPurpleBorder,
                        cursorColor = VdpaiRoyalBlue,
                        focusedContainerColor = HumeiraSurfaceGlass,
                        unfocusedContainerColor = HumeiraSurfaceGlass
                    )
                )
            }

            // Category Tabs Row
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(PluginCategory.values()) { cat ->
                        val isSel = cat == selectedCategory
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) VdpaiRoyalBlue else VdpaiInsetSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (isSel) VdpaiRoyalBlue else HumeiraPurpleBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.displayName,
                                color = if (isSel) Color.White else HumeiraPrimaryText,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Plugin Cards List
            items(filteredPlugins, key = { it.id }) { plugin ->
                val isEnabled = pluginStates[plugin.id] ?: true

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .futuristicPurpleGlass(
                            shape = RoundedCornerShape(18.dp),
                            borderWidth = 1.dp,
                            glowAccent = if (isEnabled) plugin.accentColor.copy(alpha = 0.5f) else Color.Transparent
                        )
                        .padding(14.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Plugin Icon in Circular Glass Avatar
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isEnabled) VdpaiInsetSurface
                                            else VdpaiInsetSurface.copy(alpha = 0.6f)
                                        )
                                        .border(
                                            1.dp,
                                            if (isEnabled) VdpaiRoyalBlue.copy(alpha = 0.4f) else HumeiraPurpleBorder,
                                            RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = plugin.icon,
                                        contentDescription = plugin.title,
                                        tint = if (isEnabled) VdpaiAccentText else HumeiraTextDim,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = plugin.title,
                                            color = HumeiraCardText,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (plugin.badge != null && isEnabled) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(VdpaiInsetSurface)
                                                    .border(0.8.dp, VdpaiRoyalBlue.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = plugin.badge,
                                                    color = VdpaiAccentText,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = plugin.category.displayName,
                                        color = if (isEnabled) VdpaiAccentText else HumeiraTextDim,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            // Toggle Switch
                            Switch(
                                checked = isEnabled,
                                onCheckedChange = { checked ->
                                    pluginDataManager.setPluginEnabled(plugin.id, checked)
                                    pluginStates = pluginStates.toMutableMap().apply { put(plugin.id, checked) }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = VdpaiRoyalBlue,
                                    checkedBorderColor = VdpaiRoyalBlue,
                                    uncheckedThumbColor = PikaaTheme.colors.secondaryText,
                                    uncheckedTrackColor = VdpaiInsetSurface,
                                    uncheckedBorderColor = HumeiraPurpleBorder
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = plugin.description,
                            color = HumeiraTextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Bottom Buttons: "Open App" & "Ask AI"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isEnabled) VdpaiRoyalBlue else VdpaiInsetSurface)
                                    .border(
                                        1.dp,
                                        if (isEnabled) VdpaiRoyalBlue else HumeiraPurpleBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable(enabled = isEnabled) {
                                        activeModalPlugin = plugin
                                    }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = if (isEnabled) Color.White else HumeiraTextDim,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Open App",
                                        color = if (isEnabled) Color.White else HumeiraTextDim,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            val sampleKeyword = plugin.keywords.firstOrNull() ?: "open"
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(VdpaiInsetSurface)
                                    .border(1.dp, HumeiraPurpleBorder, RoundedCornerShape(10.dp))
                                    .clickable(enabled = isEnabled) {
                                        onLaunchPluginInChat("Tell me what ${plugin.title} can do, and open it.")
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Ask AI: \"$sampleKeyword\"",
                                    color = if (isEnabled) VdpaiAccentText else HumeiraTextDim,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Interactive Plugin Bottom Sheet Dialog
    activeModalPlugin?.let { plugin ->
        PluginHostSheet(
            plugin = plugin,
            pluginDataManager = pluginDataManager,
            onDismiss = { activeModalPlugin = null },
            onSendToChat = { chatMessage ->
                activeModalPlugin = null
                onLaunchPluginInChat(chatMessage)
            },
            onSpeak = onSpeak
        )
    }
}

@Composable
private fun ExploreFeaturedCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(84.dp)
            .futuristicPurpleGlass(
                shape = RoundedCornerShape(16.dp),
                borderWidth = 1.dp,
                glowAccent = accentColor.copy(alpha = 0.5f)
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.2f))
                        .border(1.dp, accentColor.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = accentColor.copy(alpha = 0.7f),
                    modifier = Modifier.size(13.dp)
                )
            }

            Column {
                Text(
                    text = title,
                    color = HumeiraPrimaryText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = subtitle,
                    color = HumeiraTextDim,
                    fontSize = 10.5.sp
                )
            }
        }
    }
}
