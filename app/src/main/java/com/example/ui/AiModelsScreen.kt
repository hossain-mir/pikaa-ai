package com.example.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AiModelConfig
import com.example.data.local.SecurePreferences
import com.example.ui.theme.HumeiraPurpleNeon
import com.example.ui.theme.LocalPikaaColors
import com.example.ui.theme.ambientGlassBackground
import com.example.ui.theme.futuristicPurpleGlass
import kotlinx.coroutines.launch

@Composable
fun AiModelsScreen(
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pikaaColors = LocalPikaaColors.current
    val securePrefs = viewModel.securePreferences
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var modelsList by remember { mutableStateOf(securePrefs.getAllModels()) }
    var showAddDialog by remember { mutableStateOf(false) }

    var newProviderId by remember { mutableStateOf(SecurePreferences.PROVIDER_GROQ) }
    var newModelId by remember { mutableStateOf("") }
    var newDisplayName by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .ambientGlassBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .futuristicPurpleGlass(
                        shape = RoundedCornerShape(22.dp),
                        borderWidth = 1.2.dp,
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
                                .background(pikaaColors.surface)
                                .border(1.dp, pikaaColors.border, CircleShape)
                                .clickable(onClick = onNavigateBack)
                                .testTag("ai_models_back_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = pikaaColors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = "AI Models Configuration",
                                color = pikaaColors.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Select central default model for chat requests",
                                color = pikaaColors.textDim,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HumeiraPurpleNeon,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Model",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Custom", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(modelsList) { model ->
                val isSelected = model.isDefault

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isSelected) pikaaColors.insetSurface else pikaaColors.surface)
                        .border(
                            1.2.dp,
                            if (isSelected) HumeiraPurpleNeon else pikaaColors.border,
                            RoundedCornerShape(18.dp)
                        )
                        .clickable {
                            securePrefs.setActiveModelAndProvider(model.providerId, model.modelId)
                            modelsList = securePrefs.getAllModels()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Active model set to ${model.displayName}")
                            }
                        }
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    securePrefs.setActiveModelAndProvider(model.providerId, model.modelId)
                                    modelsList = securePrefs.getAllModels()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Active model set to ${model.displayName}")
                                    }
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = HumeiraPurpleNeon,
                                    unselectedColor = pikaaColors.textDim
                                )
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = model.displayName,
                                        color = pikaaColors.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    if (isSelected) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = HumeiraPurpleNeon,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = "Provider: ${model.providerId.uppercase()} • ID: ${model.modelId}",
                                    color = pikaaColors.textDim,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = pikaaColors.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = null,
                        tint = HumeiraPurpleNeon
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add Custom Model Entry",
                        color = pikaaColors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = newProviderId,
                        onValueChange = { newProviderId = it },
                        label = { Text("Provider ID (e.g. groq, openai, custom)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = HumeiraPurpleNeon,
                            unfocusedBorderColor = pikaaColors.border,
                            focusedTextColor = pikaaColors.textPrimary,
                            unfocusedTextColor = pikaaColors.textPrimary,
                            focusedLabelColor = pikaaColors.accentText,
                            unfocusedLabelColor = pikaaColors.textSecondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = newModelId,
                        onValueChange = { newModelId = it },
                        label = { Text("Model ID (e.g. openai/gpt-oss-120b)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = HumeiraPurpleNeon,
                            unfocusedBorderColor = pikaaColors.border,
                            focusedTextColor = pikaaColors.textPrimary,
                            unfocusedTextColor = pikaaColors.textPrimary,
                            focusedLabelColor = pikaaColors.accentText,
                            unfocusedLabelColor = pikaaColors.textSecondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = newDisplayName,
                        onValueChange = { newDisplayName = it },
                        label = { Text("Display Name (e.g. GPT OSS 120B)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = HumeiraPurpleNeon,
                            unfocusedBorderColor = pikaaColors.border,
                            focusedTextColor = pikaaColors.textPrimary,
                            unfocusedTextColor = pikaaColors.textPrimary,
                            focusedLabelColor = pikaaColors.accentText,
                            unfocusedLabelColor = pikaaColors.textSecondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newModelId.isNotBlank()) {
                            securePrefs.addCustomModel(newProviderId, newModelId, newDisplayName)
                            modelsList = securePrefs.getAllModels()
                            showAddDialog = false
                            newModelId = ""
                            newDisplayName = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HumeiraPurpleNeon,
                        contentColor = Color.White
                    )
                ) {
                    Text("Add Model", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel", color = pikaaColors.textDim)
                }
            }
        )
    }
}
