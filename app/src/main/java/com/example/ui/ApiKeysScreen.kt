package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AiProviderConfig
import com.example.data.local.SecurePreferences
import com.example.ui.theme.PikaaTheme
import com.example.ui.theme.VdpaiOnlineGreen
import com.example.ui.theme.VdpaiRoyalBlue
import com.example.ui.theme.ambientGlassBackground
import com.example.ui.theme.futuristicPurpleGlass
import kotlinx.coroutines.launch

private data class QuickProviderOption(
    val id: String,
    val shortLabel: String,
    val keyHint: String
)

private val QUICK_PROVIDER_OPTIONS = listOf(
    QuickProviderOption(SecurePreferences.PROVIDER_GROQ, "Groq", "gsk_..."),
    QuickProviderOption(SecurePreferences.PROVIDER_OPENAI, "OpenAI", "sk-..."),
    QuickProviderOption(SecurePreferences.PROVIDER_GEMINI, "Gemini", "AIza..."),
    QuickProviderOption(SecurePreferences.PROVIDER_ANTHROPIC, "Claude", "sk-ant-..."),
    QuickProviderOption(SecurePreferences.PROVIDER_OPENROUTER, "OpenRouter", "sk-or-..."),
    QuickProviderOption(SecurePreferences.PROVIDER_ELEVENLABS, "ElevenLabs", "ElevenLabs API key"),
    QuickProviderOption(SecurePreferences.PROVIDER_CUSTOM, "Custom", "Custom server API key")
)

/**
 * VDPAI API Keys & Provider Vault Screen.
 * Allows any signed-in user to privately add, update, test, and remove API keys on-device
 * for all supported AI providers, ElevenLabs Voice AI, and Custom OpenAI-compatible servers.
 */
@Composable
fun ApiKeysScreen(
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val securePrefs = viewModel.securePreferences
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val palette = PikaaTheme.colors

    var refreshTrigger by remember { mutableIntStateOf(0) }
    val providers = remember(refreshTrigger) { securePrefs.getAllProviders() }
    var activeProvider by remember(refreshTrigger) { mutableStateOf(securePrefs.activeProvider) }
    val configuredCount = remember(refreshTrigger) { securePrefs.getConfiguredKeysCount() }

    // Quick "+ Add API Key" form state
    var quickSelectedProvider by remember { mutableStateOf(SecurePreferences.PROVIDER_GROQ) }
    var quickKeyInput by remember { mutableStateOf("") }
    var quickKeyVisible by remember { mutableStateOf(false) }
    var quickCustomUrl by remember { mutableStateOf(securePrefs.customBaseUrl) }
    var quickCustomModel by remember { mutableStateOf(securePrefs.customModel) }
    var quickElevenVoiceId by remember { mutableStateOf(securePrefs.elevenLabsVoiceId) }

    // Per-provider inline editing state
    val providerKeyDrafts = remember {
        mutableStateMapOf<String, String>().apply {
            securePrefs.getAllProviders().forEach { put(it.id, it.apiKey) }
        }
    }
    val providerKeyVisibility = remember { mutableStateMapOf<String, Boolean>() }
    var voiceIdInput by remember { mutableStateOf(securePrefs.elevenLabsVoiceId) }
    var customBaseUrlInput by remember { mutableStateOf(securePrefs.customBaseUrl) }
    var customModelInput by remember { mutableStateOf(securePrefs.customModel) }

    val successGreen = if (palette.isDark) Color(0xFF22C55E) else VdpaiOnlineGreen
    val dangerRed = if (palette.isDark) Color(0xFFF87171) else Color(0xFFDC2626)

    BackHandler {
        onNavigateBack()
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VdpaiRoyalBlue,
        unfocusedBorderColor = palette.border,
        focusedContainerColor = palette.insetSurface,
        unfocusedContainerColor = palette.insetSurface,
        focusedTextColor = palette.inputText,
        unfocusedTextColor = palette.inputText,
        focusedLabelColor = palette.accentText,
        unfocusedLabelColor = palette.secondaryText,
        focusedPlaceholderColor = palette.inputHint,
        unfocusedPlaceholderColor = palette.inputHint,
        cursorColor = VdpaiRoyalBlue
    )

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .ambientGlassBackground()
            .statusBarsPadding()
            .imePadding(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .futuristicPurpleGlass(
                        shape = RoundedCornerShape(22.dp),
                        borderWidth = 1.dp,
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
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.insetSurface)
                                .border(1.dp, palette.border, CircleShape)
                                .clickable(onClick = onNavigateBack)
                                .testTag("api_keys_back_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = palette.accentText,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = "API Keys",
                                color = palette.primaryText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (configuredCount > 0) {
                                    "$configuredCount key${if (configuredCount == 1) "" else "s"} saved privately on device"
                                } else {
                                    "Add AI, ElevenLabs, or Custom keys"
                                },
                                color = palette.secondaryText,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(VdpaiRoyalBlue.copy(alpha = if (palette.isDark) 0.22f else 0.12f))
                            .border(1.dp, VdpaiRoyalBlue.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Stored privately",
                                tint = palette.accentText,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "PRIVATE",
                                color = palette.accentText,
                                fontSize = 10.sp,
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
                .padding(innerPadding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp)
        ) {
            // Quick "+ Add API Key" Card
            item {
                val selectedOpt = QUICK_PROVIDER_OPTIONS.firstOrNull { it.id == quickSelectedProvider }
                    ?: QUICK_PROVIDER_OPTIONS.first()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .futuristicPurpleGlass(
                            shape = RoundedCornerShape(20.dp),
                            borderWidth = 1.2.dp,
                            glowAccent = VdpaiRoyalBlue
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(VdpaiRoyalBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = "Add API Key",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Add API Key",
                                    color = palette.primaryText,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Stored privately on your device. Auto-detects key prefix.",
                                    color = palette.secondaryText,
                                    fontSize = 11.5.sp
                                )
                            }
                        }

                        // Provider Selector Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QUICK_PROVIDER_OPTIONS.forEach { opt ->
                                val isSelected = quickSelectedProvider == opt.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) VdpaiRoyalBlue else palette.insetSurface)
                                        .border(
                                            1.dp,
                                            if (isSelected) VdpaiRoyalBlue else palette.border,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { quickSelectedProvider = opt.id }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("quick_provider_chip_${opt.id}")
                                ) {
                                    Text(
                                        text = opt.shortLabel,
                                        color = if (isSelected) Color.White else palette.primaryText,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        // Masked API Key Field
                        OutlinedTextField(
                            value = quickKeyInput,
                            onValueChange = { typed ->
                                quickKeyInput = typed
                                val detected = SecurePreferences.detectProviderFromKey(typed)
                                if (detected != null) {
                                    quickSelectedProvider = detected
                                }
                            },
                            label = { Text("${selectedOpt.shortLabel} API Key") },
                            placeholder = { Text(selectedOpt.keyHint) },
                            singleLine = true,
                            visualTransformation = if (quickKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { quickKeyVisible = !quickKeyVisible },
                                    modifier = Modifier.testTag("quick_key_visibility_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (quickKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (quickKeyVisible) "Hide API key" else "Show API key",
                                        tint = palette.secondaryText
                                    )
                                }
                            },
                            colors = textFieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_add_api_key_input")
                        )

                        // Extra fields for Custom Endpoint
                        if (quickSelectedProvider == SecurePreferences.PROVIDER_CUSTOM) {
                            OutlinedTextField(
                                value = quickCustomUrl,
                                onValueChange = { quickCustomUrl = it },
                                label = { Text("Custom Base URL") },
                                placeholder = { Text("https://your-server.com/v1/") },
                                singleLine = true,
                                colors = textFieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quick_custom_url_input")
                            )
                            OutlinedTextField(
                                value = quickCustomModel,
                                onValueChange = { quickCustomModel = it },
                                label = { Text("Custom Model ID") },
                                placeholder = { Text("e.g. llama-3.3-70b or gpt-4o-mini") },
                                singleLine = true,
                                colors = textFieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quick_custom_model_input")
                            )
                        }

                        // Optional Voice ID for ElevenLabs
                        if (quickSelectedProvider == SecurePreferences.PROVIDER_ELEVENLABS) {
                            OutlinedTextField(
                                value = quickElevenVoiceId,
                                onValueChange = { quickElevenVoiceId = it },
                                label = { Text("Voice ID (Optional)") },
                                placeholder = { Text("e.g. pNInz6obpgDQGcFmaJgB") },
                                singleLine = true,
                                colors = textFieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quick_elevenlabs_voice_input")
                            )
                        }

                        Button(
                            onClick = {
                                val cleaned = SecurePreferences.sanitizeKey(quickKeyInput)
                                if (cleaned.isBlank()) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Please enter an API key first.")
                                    }
                                    return@Button
                                }

                                securePrefs.updateProviderKey(quickSelectedProvider, cleaned, isEnabled = true)
                                providerKeyDrafts[quickSelectedProvider] = cleaned

                                if (quickSelectedProvider == SecurePreferences.PROVIDER_CUSTOM) {
                                    if (quickCustomUrl.isNotBlank()) {
                                        securePrefs.customBaseUrl = quickCustomUrl.trim()
                                        customBaseUrlInput = quickCustomUrl.trim()
                                    }
                                    if (quickCustomModel.isNotBlank()) {
                                        securePrefs.customModel = quickCustomModel.trim()
                                        customModelInput = quickCustomModel.trim()
                                    }
                                } else if (quickSelectedProvider == SecurePreferences.PROVIDER_ELEVENLABS) {
                                    if (quickElevenVoiceId.isNotBlank()) {
                                        securePrefs.elevenLabsVoiceId = quickElevenVoiceId.trim()
                                        voiceIdInput = quickElevenVoiceId.trim()
                                    }
                                }

                                // Automatically activate newly added AI chat provider
                                if (quickSelectedProvider != SecurePreferences.PROVIDER_ELEVENLABS) {
                                    securePrefs.activeProvider = quickSelectedProvider
                                    activeProvider = quickSelectedProvider
                                }

                                quickKeyInput = ""
                                quickKeyVisible = false
                                refreshTrigger++

                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("${selectedOpt.shortLabel} API key saved privately on device.")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VdpaiRoyalBlue,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_quick_add_save_key")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add & Save ${selectedOpt.shortLabel} Key",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Section Title
            item {
                Text(
                    text = "CONFIGURED PROVIDERS",
                    color = palette.accentText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }

            // Provider Cards
            items(providers, key = { it.id }) { provider ->
                ProviderKeyCard(
                    provider = provider,
                    isActiveChatProvider = activeProvider == provider.id && provider.id != SecurePreferences.PROVIDER_ELEVENLABS,
                    draftKey = providerKeyDrafts[provider.id] ?: provider.apiKey,
                    isKeyVisible = providerKeyVisibility[provider.id] == true,
                    onDraftChange = { providerKeyDrafts[provider.id] = it },
                    onToggleKeyVisibility = {
                        providerKeyVisibility[provider.id] = !(providerKeyVisibility[provider.id] == true)
                    },
                    onToggleEnabled = { enabled ->
                        securePrefs.setProviderEnabled(provider.id, enabled)
                        refreshTrigger++
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                "${provider.name} ${if (enabled) "enabled" else "paused"}."
                            )
                        }
                    },
                    onSetActive = {
                        securePrefs.activeProvider = provider.id
                        securePrefs.setProviderEnabled(provider.id, true)
                        activeProvider = provider.id
                        refreshTrigger++
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Active AI engine switched to ${provider.name}.")
                        }
                    },
                    onSaveKey = {
                        val cleaned = SecurePreferences.sanitizeKey(providerKeyDrafts[provider.id] ?: "")
                        securePrefs.updateProviderKey(provider.id, cleaned, isEnabled = true)
                        providerKeyDrafts[provider.id] = cleaned
                        if (provider.id == SecurePreferences.PROVIDER_ELEVENLABS) {
                            securePrefs.elevenLabsVoiceId = voiceIdInput.trim()
                        } else if (provider.id == SecurePreferences.PROVIDER_CUSTOM) {
                            securePrefs.customBaseUrl = customBaseUrlInput.trim()
                            securePrefs.customModel = customModelInput.trim()
                        }
                        refreshTrigger++
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("${provider.name} settings saved.")
                        }
                    },
                    onRemoveKey = {
                        securePrefs.updateProviderKey(provider.id, "", isEnabled = provider.id == SecurePreferences.PROVIDER_GROQ)
                        providerKeyDrafts[provider.id] = ""
                        if (activeProvider == provider.id && provider.id != SecurePreferences.PROVIDER_GROQ) {
                            securePrefs.activeProvider = SecurePreferences.PROVIDER_GROQ
                            activeProvider = SecurePreferences.PROVIDER_GROQ
                        }
                        refreshTrigger++
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("${provider.name} key removed.")
                        }
                    },
                    voiceIdInput = voiceIdInput,
                    onVoiceIdChange = { voiceIdInput = it },
                    onTestVoice = {
                        securePrefs.elevenLabsVoiceId = voiceIdInput.trim()
                        val keyToUse = SecurePreferences.sanitizeKey(providerKeyDrafts[SecurePreferences.PROVIDER_ELEVENLABS] ?: "")
                        if (keyToUse.isNotBlank()) {
                            securePrefs.elevenLabsApiKey = keyToUse
                        }
                        viewModel.speakText("Hello! VDPAI voice synthesis is active.")
                        Toast.makeText(context, "Playing test voice...", Toast.LENGTH_SHORT).show()
                    },
                    customBaseUrlInput = customBaseUrlInput,
                    onCustomBaseUrlChange = { customBaseUrlInput = it },
                    customModelInput = customModelInput,
                    onCustomModelChange = { customModelInput = it },
                    textFieldColors = textFieldColors,
                    successGreen = successGreen,
                    dangerRed = dangerRed
                )
            }
        }
    }
}

@Composable
private fun ProviderKeyCard(
    provider: AiProviderConfig,
    isActiveChatProvider: Boolean,
    draftKey: String,
    isKeyVisible: Boolean,
    onDraftChange: (String) -> Unit,
    onToggleKeyVisibility: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSetActive: () -> Unit,
    onSaveKey: () -> Unit,
    onRemoveKey: () -> Unit,
    voiceIdInput: String,
    onVoiceIdChange: (String) -> Unit,
    onTestVoice: () -> Unit,
    customBaseUrlInput: String,
    onCustomBaseUrlChange: (String) -> Unit,
    customModelInput: String,
    onCustomModelChange: (String) -> Unit,
    textFieldColors: androidx.compose.material3.TextFieldColors,
    successGreen: Color,
    dangerRed: Color
) {
    val palette = PikaaTheme.colors
    val hasSavedKey = provider.apiKey.isNotBlank()
    val isVoiceProvider = provider.id == SecurePreferences.PROVIDER_ELEVENLABS
    val isCustomProvider = provider.id == SecurePreferences.PROVIDER_CUSTOM

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .futuristicPurpleGlass(
                shape = RoundedCornerShape(18.dp),
                borderWidth = if (isActiveChatProvider) 1.4.dp else 1.dp,
                glowAccent = if (isActiveChatProvider) VdpaiRoyalBlue else palette.border
            )
            .padding(14.dp)
            .testTag("provider_card_${provider.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header Row: Name, Status Badge, Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = provider.name,
                            color = palette.primaryText,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        )

                        if (isActiveChatProvider) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(VdpaiRoyalBlue)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Text(
                        text = provider.description,
                        color = palette.secondaryText,
                        fontSize = 11.5.sp
                    )
                }

                Switch(
                    checked = provider.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = VdpaiRoyalBlue,
                        uncheckedThumbColor = palette.secondaryText,
                        uncheckedTrackColor = palette.insetSurface,
                        uncheckedBorderColor = palette.border
                    ),
                    modifier = Modifier.testTag("switch_provider_${provider.id}")
                )
            }

            // Status Pill + "Use Provider" action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (hasSavedKey) successGreen.copy(alpha = if (palette.isDark) 0.18f else 0.12f)
                            else palette.insetSurface
                        )
                        .border(
                            0.8.dp,
                            if (hasSavedKey) successGreen.copy(alpha = 0.5f) else palette.border,
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (hasSavedKey) {
                            "Key Saved (${maskPreview(provider.apiKey)})"
                        } else if (provider.id == SecurePreferences.PROVIDER_GROQ) {
                            "Using Default Gateway"
                        } else {
                            "No Key Added"
                        },
                        color = if (hasSavedKey) successGreen else palette.secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (!isVoiceProvider && !isActiveChatProvider) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(VdpaiRoyalBlue.copy(alpha = if (palette.isDark) 0.22f else 0.12f))
                            .border(1.dp, VdpaiRoyalBlue.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .clickable(onClick = onSetActive)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("btn_activate_${provider.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = palette.accentText,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Set Active",
                                color = palette.accentText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Masked Key Field
            OutlinedTextField(
                value = draftKey,
                onValueChange = onDraftChange,
                label = { Text("${provider.name} API Key") },
                placeholder = { Text("Paste API key...") },
                singleLine = true,
                visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = onToggleKeyVisibility) {
                        Icon(
                            imageVector = if (isKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (isKeyVisible) "Hide key" else "Show key",
                            tint = palette.secondaryText
                        )
                    }
                },
                colors = textFieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_key_${provider.id}")
            )

            // Extra inputs for ElevenLabs
            if (isVoiceProvider) {
                OutlinedTextField(
                    value = voiceIdInput,
                    onValueChange = onVoiceIdChange,
                    label = { Text("ElevenLabs Voice ID") },
                    placeholder = { Text("pNInz6obpgDQGcFmaJgB") },
                    singleLine = true,
                    colors = textFieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_elevenlabs_voice_id")
                )
            }

            // Extra inputs for Custom Endpoint
            if (isCustomProvider) {
                OutlinedTextField(
                    value = customBaseUrlInput,
                    onValueChange = onCustomBaseUrlChange,
                    label = { Text("Custom Server Base URL") },
                    placeholder = { Text("https://your-endpoint.com/v1/") },
                    singleLine = true,
                    colors = textFieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_custom_base_url")
                )
                OutlinedTextField(
                    value = customModelInput,
                    onValueChange = onCustomModelChange,
                    label = { Text("Custom Model ID") },
                    placeholder = { Text("e.g. gpt-4o-mini or custom-llm") },
                    singleLine = true,
                    colors = textFieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_custom_model_id")
                )
            }

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveKey,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdpaiRoyalBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("btn_save_key_${provider.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }

                if (isVoiceProvider) {
                    OutlinedButton(
                        onClick = onTestVoice,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, VdpaiRoyalBlue),
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("btn_test_elevenlabs_voice")
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = "Test Voice",
                            tint = palette.accentText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Test", color = palette.accentText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (hasSavedKey) {
                    OutlinedButton(
                        onClick = onRemoveKey,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, dangerRed.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("btn_remove_key_${provider.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove key",
                            tint = dangerRed,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun maskPreview(key: String): String {
    val trimmed = key.trim()
    if (trimmed.length <= 8) return "••••"
    return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
}
