package com.example.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ConversationEntity
import com.example.ui.components.HumeiraFloatingDock
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit,
    onConversationSelected: () -> Unit,
    onNavigateToDashboard: () -> Unit = onNavigateBack,
    onNavigateToChat: () -> Unit = onConversationSelected,
    onNavigateToPlugins: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val conversations by viewModel.conversations.collectAsState()
    val activeConversationId by viewModel.currentConversationId.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var conversationToRename by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var conversationToDelete by remember { mutableStateOf<ConversationEntity?>(null) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    val filteredConversations = remember(conversations, searchQuery) {
        if (searchQuery.isBlank()) conversations
        else conversations.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .ambientGlassBackground()
            .statusBarsPadding()
            .imePadding(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            HumeiraFloatingDock(
                activeTab = "tasks",
                onDashboardClick = onNavigateToDashboard,
                onChatClick = onNavigateToChat,
                onToolsClick = onNavigateToPlugins,
                onHistoryClick = {},
                onSettingsClick = onNavigateToSettings,
                onProfileClick = onNavigateToProfile
            )
        },
        topBar = {
            // VDPAI Elevated Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .futuristicPurpleGlass(
                        shape = RoundedCornerShape(22.dp),
                        borderWidth = 1.dp,
                        glowAccent = HumeiraPurpleNeon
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
                                .background(HumeiraPurpleLight.copy(alpha = 0.14f))
                                .border(1.dp, HumeiraPurpleBorder, CircleShape)
                                .clickable(onClick = onNavigateBack)
                                .testTag("history_back_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = HumeiraPurpleNeon,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {
                            Text(
                                text = "Tasks & History",
                                color = HumeiraPrimaryText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${conversations.size} saved conversations",
                                color = HumeiraTextDim,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // New Chat Button
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(HumeiraPurpleDeep, HumeiraPurpleGlow)
                                    )
                                )
                                .border(1.dp, HumeiraPurpleNeon, CircleShape)
                                .clickable {
                                    onNavigateToChat()
                                }
                                .testTag("history_new_chat_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "New Chat",
                                tint = HumeiraButtonText,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Clear All Button
                        if (conversations.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(HumeiraListeningPulse.copy(alpha = 0.2f))
                                .border(1.dp, HumeiraListeningPulse.copy(alpha = 0.6f), CircleShape)
                                .clickable { showDeleteAllDialog = true }
                                .testTag("history_delete_all_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteForever,
                                    contentDescription = "Delete All",
                                    tint = HumeiraListeningPulse,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            // Modern Rounded Glass Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search conversations...", color = HumeiraTextDim) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = HumeiraPurpleNeon,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = HumeiraTextDim,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .testTag("conversation_search_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VdpaiRoyalBlue,
                    unfocusedBorderColor = LocalPikaaColors.current.border,
                    focusedContainerColor = LocalPikaaColors.current.surface,
                    unfocusedContainerColor = LocalPikaaColors.current.surface,
                    cursorColor = VdpaiRoyalBlue,
                    focusedTextColor = HumeiraInputText,
                    unfocusedTextColor = HumeiraInputText
                )
            )

            // Conversation List or Empty State
            if (filteredConversations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(CircleShape)
                                .background(HumeiraPurpleLight.copy(alpha = 0.18f))
                                .border(1.2.dp, HumeiraPurpleBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (searchQuery.isEmpty()) Icons.Default.ChatBubbleOutline else Icons.Default.Search,
                                contentDescription = null,
                                tint = HumeiraPurpleNeon,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = if (searchQuery.isEmpty()) "No Conversations Yet" else "No matching conversations",
                            color = HumeiraPrimaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = if (searchQuery.isEmpty()) "Start a new conversation with VDPAI" else "Try searching for another keyword",
                            color = HumeiraTextDim,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(top = 4.dp, bottom = 22.dp)
                        )

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(HumeiraPurpleDeep, HumeiraPurpleGlow)
                                    )
                                )
                                .border(1.dp, HumeiraPurpleNeon, RoundedCornerShape(16.dp))
                                .clickable {
                                    onNavigateToChat()
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                                .testTag("btn_start_new_chat_empty"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    tint = HumeiraButtonText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Start New Chat",
                                    color = HumeiraButtonText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("conversation_history_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredConversations, key = { it.id }) { conv ->
                        val isActive = conv.id == activeConversationId
                        val dateFormatter = remember { SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault()) }
                        val formattedDate = remember(conv.updatedAt) { dateFormatter.format(Date(conv.updatedAt)) }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .futuristicPurpleGlass(
                                    shape = RoundedCornerShape(18.dp),
                                    borderWidth = if (isActive) 1.5.dp else 1.dp,
                                    glowAccent = if (isActive) HumeiraPurpleNeon else HumeiraPurpleBorder
                                )
                                .clickable {
                                    viewModel.selectConversation(conv.id)
                                    onConversationSelected()
                                }
                                .padding(14.dp)
                                .testTag("conversation_item_${conv.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isActive) HumeiraPurpleLight.copy(alpha = 0.32f)
                                                else HumeiraPurpleDark.copy(alpha = 0.5f)
                                            )
                                            .border(
                                                1.dp,
                                                if (isActive) HumeiraPurpleNeon else HumeiraPurpleBorder,
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Chat,
                                            contentDescription = null,
                                            tint = if (isActive) HumeiraPurpleNeon else HumeiraTextDim,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = conv.title,
                                                color = if (isActive) HumeiraPurpleNeon else HumeiraPrimaryText,
                                                fontSize = 14.5.sp,
                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isActive) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(HumeiraPurpleLight.copy(alpha = 0.28f))
                                                        .border(0.8.dp, HumeiraPurpleNeon.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "ACTIVE",
                                                        color = HumeiraPurpleNeon,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(3.dp))

                                        Text(
                                            text = formattedDate,
                                            color = HumeiraTextDim,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    // Rename
                                    IconButton(
                                        onClick = {
                                            conversationToRename = conv
                                            renameInput = conv.title
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Rename",
                                            tint = HumeiraTextDim,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    // Delete
                                    IconButton(
                                        onClick = { conversationToDelete = conv },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = Color(0xFFFF6E6E),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Rename Dialog
    conversationToRename?.let { conv ->
        AlertDialog(
            onDismissRequest = { conversationToRename = null },
            title = {
                Text(text = "Rename Conversation", color = HumeiraPrimaryText, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Conversation Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HumeiraPurpleNeon,
                        unfocusedBorderColor = HumeiraPurpleBorder,
                        focusedLabelColor = HumeiraPurpleNeon,
                        unfocusedLabelColor = HumeiraTextDim,
                        cursorColor = HumeiraPurpleNeon,
                        focusedTextColor = HumeiraInputText,
                        unfocusedTextColor = HumeiraInputText
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameInput.isNotBlank()) {
                            viewModel.renameConversation(conv.id, renameInput)
                        }
                        conversationToRename = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdpaiRoyalBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { conversationToRename = null }) {
                    Text("Cancel", color = HumeiraTextDim)
                }
            },
            containerColor = HumeiraCardDark
        )
    }

    // Delete Single Conversation Dialog
    conversationToDelete?.let { conv ->
        AlertDialog(
            onDismissRequest = { conversationToDelete = null },
            title = {
                Text(text = "Delete Conversation?", color = Color(0xFFFF5252), fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Are you sure you want to delete \"${conv.title}\"? This action cannot be undone.",
                    color = HumeiraTextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteConversation(conv.id)
                        conversationToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (PikaaTheme.colors.isDark) Color(0xFFFF5252) else Color(0xFFFEE2E2)
                    )
                ) {
                    Text(
                        "Delete",
                        color = if (PikaaTheme.colors.isDark) HumeiraButtonText else Color(0xFFDC2626),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { conversationToDelete = null }) {
                    Text("Cancel", color = HumeiraTextDim)
                }
            },
            containerColor = HumeiraCardDark
        )
    }

    // Delete All Conversations Dialog
    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = {
                Text(text = "Clear All Conversations?", color = Color(0xFFFF5252), fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "This will permanently delete all chat conversations and message history from this device.",
                    color = HumeiraTextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAllConversations()
                        showDeleteAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (PikaaTheme.colors.isDark) Color(0xFFFF5252) else Color(0xFFFEE2E2)
                    )
                ) {
                    Text(
                        "Clear All",
                        color = if (PikaaTheme.colors.isDark) HumeiraButtonText else Color(0xFFDC2626),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text("Cancel", color = HumeiraTextDim)
                }
            },
            containerColor = HumeiraCardDark
        )
    }
}
