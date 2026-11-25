package com.example.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.HumeiraFloatingDock
import com.example.ui.theme.HumeiraButtonText
import com.example.ui.theme.HumeiraInputHint
import com.example.ui.theme.HumeiraInputText
import com.example.ui.theme.HumeiraPrimaryText
import com.example.ui.theme.HumeiraPurpleBorder
import com.example.ui.theme.HumeiraPurpleLight
import com.example.ui.theme.HumeiraPurpleNeon
import com.example.ui.theme.HumeiraTextDim
import com.example.ui.theme.HumeiraTextSecondary
import com.example.ui.theme.PikaaTheme
import com.example.ui.theme.VdpaiAccentText
import com.example.ui.theme.VdpaiInsetSurface
import com.example.ui.theme.VdpaiOnlineGreen
import com.example.ui.theme.VdpaiRoyalBlue
import com.example.ui.theme.ambientGlassBackground
import com.example.ui.theme.futuristicPurpleGlass
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

data class HaniyaMemoryEntry(
    val id: String,
    val title: String,
    val category: String,
    val detail: String,
    val icon: ImageVector,
    val accentColor: Color,
    var isEnabled: Boolean = true
)

/**
 * Dedicated Memory Screen for HANIYA AI
 * - Glowing 3D wireframe brain animation with synaptic pulses and neural node network
 * - Manage Memory button & modal
 * - Glass memory cards (Web Developer, Fitness Enthusiast, Dark Mode Preference, etc.)
 * - Add/Toggle/Delete capabilities
 */
@Composable
fun MemoryScreen(
    onNavigateBack: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToTools: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val memoryList = remember {
        mutableStateListOf(
            HaniyaMemoryEntry(
                id = "mem_dev",
                title = "Web Developer",
                category = "DEVELOPER PERSONA",
                detail = "Prefers Kotlin Jetpack Compose for Android and modern TypeScript/React. Always format code with clean architecture, strict typing, and production-grade patterns.",
                icon = Icons.Default.Code,
                accentColor = VdpaiRoyalBlue,
                isEnabled = true
            ),
            HaniyaMemoryEntry(
                id = "mem_fitness",
                title = "Fitness Enthusiast",
                category = "LIFESTYLE & HEALTH",
                detail = "Prioritizes high-protein nutritional plans and morning strength workout splits. Tailor fitness advice to progressive overload.",
                icon = Icons.Default.FitnessCenter,
                accentColor = Color(0xFF0284C7),
                isEnabled = true
            ),
            HaniyaMemoryEntry(
                id = "mem_darkmode",
                title = "Theme Preference",
                category = "UI & VISUAL STYLE",
                detail = "Adapts responses and code snippets cleanly for both crisp Light Mode and Midnight Dark Mode themes.",
                icon = Icons.Default.DarkMode,
                accentColor = Color(0xFF2563EB),
                isEnabled = true
            )
        )
    }

    var showManageDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var isMemoryGlobalEnabled by remember { mutableStateOf(true) }

    var newTitle by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("") }
    var newDetail by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .ambientGlassBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
        containerColor = Color.Transparent,
        topBar = {
            // Header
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(VdpaiInsetSurface)
                                .border(1.dp, HumeiraPurpleBorder, CircleShape)
                                .clickable { onNavigateBack() }
                                .testTag("memory_back_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = VdpaiAccentText,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "VDPAI MEMORY",
                                    color = HumeiraPrimaryText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(VdpaiOnlineGreen)
                                )
                            }
                            Text(
                                text = "Long-Term Neural Recall & Preferences",
                                color = VdpaiAccentText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Manage Memory Quick Action
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(VdpaiInsetSurface)
                            .border(1.dp, VdpaiRoyalBlue.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable { showManageDialog = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("manage_memory_quick_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = VdpaiAccentText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Manage",
                                color = VdpaiAccentText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. HERO SECTION: GLOWING 3D WIREFRAME BRAIN
            item {
                Glowing3DWireframeBrainHero(
                    activeMemoriesCount = memoryList.count { it.isEnabled },
                    isGlobalActive = isMemoryGlobalEnabled,
                    onManageClick = { showManageDialog = true }
                )
            }

            // 2. SECTION HEADER
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "STORED PREFERENCES",
                            color = VdpaiAccentText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "VDPAI adapts responses automatically to these memories.",
                            color = HumeiraTextDim,
                            fontSize = 11.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(VdpaiRoyalBlue)
                            .clickable { showAddDialog = true }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("add_memory_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Memory",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Add Memory",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 3. GLASS MEMORY CARDS
            items(memoryList, key = { it.id }) { memory ->
                GlassMemoryCard(
                    entry = memory,
                    onToggle = { isChecked ->
                        val idx = memoryList.indexOfFirst { it.id == memory.id }
                        if (idx != -1) {
                            memoryList[idx] = memory.copy(isEnabled = isChecked)
                        }
                    },
                    onDelete = {
                        memoryList.removeIf { it.id == memory.id }
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }

    // MANAGE MEMORY DIALOG
    if (showManageDialog) {
        val dialogPalette = PikaaTheme.colors
        AlertDialog(
            onDismissRequest = { showManageDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Psychology, contentDescription = null, tint = VdpaiRoyalBlue)
                    Text(
                        text = "Manage VDPAI Memory",
                        color = dialogPalette.primaryText,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Control how VDPAI learns and retains personal instructions across conversations.",
                        color = dialogPalette.secondaryText,
                        fontSize = 13.sp
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(dialogPalette.insetSurface)
                            .border(1.dp, dialogPalette.border, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Neural Memory Retention",
                                color = dialogPalette.primaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isMemoryGlobalEnabled) "Active • Learning allowed" else "Paused • Using defaults",
                                color = dialogPalette.secondaryText,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = isMemoryGlobalEnabled,
                            onCheckedChange = { isMemoryGlobalEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = VdpaiRoyalBlue,
                                uncheckedThumbColor = dialogPalette.secondaryText,
                                uncheckedTrackColor = dialogPalette.surface,
                                uncheckedBorderColor = dialogPalette.border
                            )
                        )
                    }

                    Button(
                        onClick = {
                            memoryList.clear()
                            showManageDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Clear All Stored Memories", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showManageDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = VdpaiRoyalBlue),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = dialogPalette.surface
        )
    }

    // ADD MEMORY DIALOG
    if (showAddDialog) {
        val dialogPalette = PikaaTheme.colors
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = dialogPalette.inputText,
            unfocusedTextColor = dialogPalette.inputText,
            focusedBorderColor = VdpaiRoyalBlue,
            unfocusedBorderColor = dialogPalette.border,
            focusedLabelColor = dialogPalette.accentText,
            unfocusedLabelColor = dialogPalette.secondaryText,
            cursorColor = VdpaiRoyalBlue
        )
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = {
                Text(
                    text = "Add Memory Item",
                    color = dialogPalette.primaryText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Title (e.g. Photography Lover)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = { Text("Category (e.g. Hobbies)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = newDetail,
                        onValueChange = { newDetail = it },
                        label = { Text("What should VDPAI remember?") },
                        maxLines = 4,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitle.isNotBlank() && newDetail.isNotBlank()) {
                            memoryList.add(
                                HaniyaMemoryEntry(
                                    id = "mem_${UUID.randomUUID().toString().take(6)}",
                                    title = newTitle.trim(),
                                    category = newCategory.ifBlank { "GENERAL PREFERENCE" }.trim().uppercase(),
                                    detail = newDetail.trim(),
                                    icon = Icons.Default.Memory,
                                    accentColor = VdpaiRoyalBlue,
                                    isEnabled = true
                                )
                            )
                            newTitle = ""
                            newCategory = ""
                            newDetail = ""
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VdpaiRoyalBlue),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel", color = dialogPalette.secondaryText)
                }
            },
            containerColor = dialogPalette.surface
        )
    }
}

/**
 * Hero Card: Glowing 3D Wireframe Brain with Synaptic Pulses and Dynamic Neurons
 */
@Composable
private fun Glowing3DWireframeBrainHero(
    activeMemoriesCount: Int,
    isGlobalActive: Boolean,
    onManageClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "brain_pulse")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_phase"
    )

    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .futuristicPurpleGlass(
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.2.dp,
                glowAccent = Color(0xFF00E5FF)
            )
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Glowing 3D Wireframe Brain Canvas
            Box(
                modifier = Modifier
                    .size(160.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f
                    val cy = h / 2f

                    // Soft background glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0x3500E5FF),
                                Color(0x180284C7),
                                Color(0x0C7C3AED),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = w * 0.55f
                        ),
                        radius = w * 0.55f,
                        center = Offset(cx, cy)
                    )

                    // 3D Wireframe Brain Latitude Arcs (Left and Right Hemispheres)
                    val hemisphereSpacing = 6f
                    val leftCx = cx - hemisphereSpacing
                    val rightCx = cx + hemisphereSpacing

                    // Draw Wireframe Ribs
                    for (i in -4..4) {
                        val factor = i / 5f
                        val yOffset = factor * 42f
                        val rx = (52f * (1f - (factor * factor * 0.6f))) * breathingScale
                        val ry = 18f * (1f - (factor * factor * 0.3f))

                        // Left Hemisphere Arcs
                        drawArc(
                            color = Color(0xFF00E5FF).copy(alpha = 0.35f + 0.15f * sin(pulsePhase + i)),
                            startAngle = 100f,
                            sweepAngle = 160f,
                            useCenter = false,
                            topLeft = Offset(leftCx - rx, cy + yOffset - ry),
                            size = androidx.compose.ui.geometry.Size(rx * 2, ry * 2),
                            style = Stroke(width = 1.3f.dp.toPx())
                        )

                        // Right Hemisphere Arcs
                        drawArc(
                            color = Color(0xFF38BDF8).copy(alpha = 0.35f + 0.15f * cos(pulsePhase + i)),
                            startAngle = 280f,
                            sweepAngle = 160f,
                            useCenter = false,
                            topLeft = Offset(rightCx - rx, cy + yOffset - ry),
                            size = androidx.compose.ui.geometry.Size(rx * 2, ry * 2),
                            style = Stroke(width = 1.3f.dp.toPx())
                        )
                    }

                    // Outer Hemisphere Silhouette
                    val leftPath = Path().apply {
                        moveTo(leftCx, cy - 50f)
                        cubicTo(leftCx - 58f, cy - 45f, leftCx - 64f, cy + 10f, leftCx - 40f, cy + 42f)
                        cubicTo(leftCx - 25f, cy + 50f, leftCx - 8f, cy + 45f, leftCx, cy + 38f)
                    }
                    val rightPath = Path().apply {
                        moveTo(rightCx, cy - 50f)
                        cubicTo(rightCx + 58f, cy - 45f, rightCx + 64f, cy + 10f, rightCx + 40f, cy + 42f)
                        cubicTo(rightCx + 25f, cy + 50f, rightCx + 8f, cy + 45f, rightCx, cy + 38f)
                    }

                    drawPath(leftPath, Color(0xFF00E5FF).copy(alpha = 0.7f), style = Stroke(width = 2.dp.toPx()))
                    drawPath(rightPath, Color(0xFF38BDF8).copy(alpha = 0.7f), style = Stroke(width = 2.dp.toPx()))

                    // Neural Nodes & Synaptic Connections
                    val nodes = listOf(
                        Offset(cx - 36f, cy - 24f),
                        Offset(cx - 20f, cy - 38f),
                        Offset(cx - 42f, cy + 10f),
                        Offset(cx - 18f, cy + 24f),
                        Offset(cx + 36f, cy - 24f),
                        Offset(cx + 20f, cy - 38f),
                        Offset(cx + 42f, cy + 10f),
                        Offset(cx + 18f, cy + 24f),
                        Offset(cx, cy - 14f),
                        Offset(cx, cy + 12f)
                    )

                    // Draw Axon Lines
                    for (j in 0 until nodes.size - 1) {
                        drawLine(
                            color = Color(0xFF0284C7).copy(alpha = 0.35f),
                            start = nodes[j],
                            end = nodes[j + 1],
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Pulsing Synaptic Node Sparks
                    nodes.forEachIndexed { index, node ->
                        val nodePulse = (sin(pulsePhase + index * 0.8f) + 1f) / 2f
                        val nodeRadius = (3.5f + nodePulse * 2.5f).dp.toPx()

                        // Outer halo
                        drawCircle(
                            color = Color(0xFF00E5FF).copy(alpha = 0.25f + nodePulse * 0.4f),
                            radius = nodeRadius * 2f,
                            center = node
                        )
                        // Core dot
                        drawCircle(
                            color = Color.White,
                            radius = nodeRadius * 0.8f,
                            center = node
                        )
                    }
                }
            }

            // Status Badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(VdpaiInsetSurface)
                    .border(1.dp, VdpaiRoyalBlue.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(VdpaiOnlineGreen)
                    )
                    Text(
                        text = if (isGlobalActive) "NEURAL RECALL ACTIVE • $activeMemoriesCount PREFERENCES" else "NEURAL RECALL PAUSED",
                        color = VdpaiAccentText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
            }

            Text(
                text = "VDPAI dynamically injects these personal context guidelines into every generative prompt for tailored responses.",
                color = HumeiraTextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            // Manage Memory Primary Button
            Button(
                onClick = onManageClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VdpaiRoyalBlue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(44.dp)
                    .testTag("manage_memory_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Manage Memory",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

/**
 * Futuristic Glass Memory Card
 */
@Composable
private fun GlassMemoryCard(
    entry: HaniyaMemoryEntry,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .futuristicPurpleGlass(
                shape = RoundedCornerShape(20.dp),
                borderWidth = 1.dp,
                glowAccent = entry.accentColor.copy(alpha = 0.45f)
            )
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(entry.accentColor.copy(alpha = 0.18f))
                            .border(1.dp, entry.accentColor.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = entry.title,
                            tint = entry.accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(entry.accentColor.copy(alpha = 0.15f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = entry.category,
                                color = entry.accentColor,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        Text(
                            text = entry.title,
                            color = HumeiraPrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Switch(
                        checked = entry.isEnabled,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = VdpaiRoyalBlue,
                            uncheckedThumbColor = PikaaTheme.colors.secondaryText,
                            uncheckedTrackColor = VdpaiInsetSurface,
                            uncheckedBorderColor = HumeiraPurpleBorder
                        ),
                        modifier = Modifier.testTag("switch_${entry.id}")
                    )

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Memory",
                            tint = Color(0xFFEF4444).copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Text(
                text = entry.detail,
                color = HumeiraTextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.5.sp
            )
        }
    }
}
