package com.pikaa.ai.ui.settings

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.core.content.ContextCompat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.LegalDocumentType
import com.pikaa.ai.domain.model.ResponseStyle
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pikaa.ai.data.assistant.NotificationAccessHelper
import com.pikaa.ai.data.voice.VoiceAssistantManager
import com.pikaa.ai.domain.model.CustomApiConfig
import com.pikaa.ai.domain.model.ThemeMode
import com.pikaa.ai.domain.model.TtsVoicePreset
import com.pikaa.ai.domain.model.VoiceInputLanguage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.TextFields
import com.pikaa.ai.ui.chat.MultilingualVoicePickerDialog
import com.pikaa.ai.ui.components.AccessibilityConfig
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.LocalAccessibilityConfig
import com.pikaa.ai.ui.components.PikaaPrismEmblem
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import com.pikaa.ai.ui.theme.PikaaAccent
import com.pikaa.ai.ui.theme.PikaaBackgroundDark
import com.pikaa.ai.ui.theme.PikaaBackgroundLight
import com.pikaa.ai.ui.theme.PikaaPrimary
import com.pikaa.ai.ui.theme.PikaaPrimaryLight
import com.pikaa.ai.ui.theme.PikaaSurfaceDark
import com.pikaa.ai.ui.theme.PikaaSurfaceLight
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenProfile: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenLegal: (LegalDocumentType) -> Unit,
    onOpenFeedback: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenPrivacyAbout: () -> Unit,
    onOpenMemoryHub: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenBackupRestore: () -> Unit = {},
    bottomNavOverlayPadding: Dp,
    modifier: Modifier = Modifier
) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val intelligentNotifPrefs by viewModel.intelligentNotificationPrefs.collectAsStateWithLifecycle()
    val unreadNotifCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val memoryFacts by viewModel.memoryFacts.collectAsStateWithLifecycle()
    val dailyUsage by viewModel.dailyUsage.collectAsStateWithLifecycle()
    val authSession by viewModel.authSession.collectAsStateWithLifecycle()
    val customApiConfigs by viewModel.customApiConfigs.collectAsStateWithLifecycle()
    val autoFallbackEnabled by viewModel.autoFallbackEnabled.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var notifPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted
    }
    var notifListenerAccessGranted by remember {
        mutableStateOf(NotificationAccessHelper.isNotificationAccessGranted(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifPermissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                notifListenerAccessGranted = NotificationAccessHelper.isNotificationAccessGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    val clearedMessage = stringResource(R.string.settings_clear_history_done)
    val apiKeySavedMessage = stringResource(R.string.settings_api_key_saved_snackbar)
    val apiKeyClearedMessage = stringResource(R.string.settings_api_key_cleared_snackbar)
    val groqKeySavedMessage = stringResource(R.string.settings_groq_key_saved_snackbar)
    val groqKeyClearedMessage = stringResource(R.string.settings_groq_key_cleared_snackbar)
    val instructionsSavedMessage = stringResource(R.string.settings_custom_instructions_saved_snackbar)
    val instructionsClearedMessage = stringResource(R.string.settings_custom_instructions_cleared_snackbar)
    val apiSavedMessage = stringResource(R.string.api_saved_snackbar)
    val apiDeletedMessage = stringResource(R.string.api_deleted_snackbar)
    val apiBuiltInLabel = stringResource(R.string.api_provider_builtin_name)

    val voiceManager = remember { VoiceAssistantManager(context) }
    DisposableEffect(Unit) {
        onDispose { voiceManager.release() }
    }
    val availableSystemVoices by voiceManager.availableVoices.collectAsStateWithLifecycle()
    val vadStatus by voiceManager.vadStatus.collectAsStateWithLifecycle()
    val voicesForSelectedLanguage = remember(availableSystemVoices, preferences.voiceInputLanguage) {
        voiceManager.voicesForLanguage(preferences.voiceInputLanguage)
    }
    val activeVoiceSubtitle = remember(
        preferences.selectedTtsVoiceName,
        voicesForSelectedLanguage,
        preferences.ttsVoicePreset
    ) {
        voicesForSelectedLanguage
            .firstOrNull { it.voiceName == preferences.selectedTtsVoiceName }
            ?.displayLabel
            ?: "${preferences.ttsVoicePreset.displayName} — ${preferences.ttsVoicePreset.description}"
    }

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showVoiceLanguageDialog by remember { mutableStateOf(false) }
    var showTtsVoiceDialog by remember { mutableStateOf(false) }
    var showStyleDialog by remember { mutableStateOf(false) }
    var showPersonaDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showApiProviderSheet by remember { mutableStateOf(false) }
    var editingApiConfig by remember { mutableStateOf<CustomApiConfig?>(null) }
    var deletingApiConfig by remember { mutableStateOf<CustomApiConfig?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("settings_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = bottomNavOverlayPadding + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.accessibleHeading()
                    )
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.subtleText
                    )
                }
            }

            // Phase 6: Account Profile, Guest Mode, Data Export & Personal Memory
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(text = stringResource(R.string.settings_section_account))
                    ProfileSummarySettingsCard(
                        preferences = preferences,
                        onClick = onOpenProfile
                    )
                    if (!authSession.isAuthenticated) {
                        SettingsActionCard(
                            icon = Icons.Outlined.PersonOutline,
                            title = stringResource(R.string.settings_sign_in_title),
                            subtitle = stringResource(R.string.settings_sign_in_subtitle),
                            onClick = onOpenAuth,
                            modifier = Modifier.testTag("settings_auth_row")
                        )
                    }
                    SettingsActionCard(
                        icon = Icons.Outlined.Backup,
                        title = stringResource(R.string.settings_backup_restore_title),
                        subtitle = stringResource(R.string.settings_backup_restore_subtitle),
                        onClick = onOpenBackupRestore,
                        modifier = Modifier.testTag("settings_backup_restore_row")
                    )
                    PersonalMemorySettingsCard(
                        memoryEnabled = preferences.memoryEnabled,
                        memoryRequireApproval = preferences.memoryRequireApproval,
                        memoryCrossChatContextEnabled = preferences.memoryCrossChatContextEnabled,
                        memoryEncryptAtRest = preferences.memoryEncryptAtRest,
                        memoryFacts = memoryFacts,
                        onToggleMemory = { enabled ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setMemoryEnabled(enabled)
                        },
                        onToggleRequireApproval = { enabled ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setMemoryRequireApproval(enabled)
                        },
                        onToggleCrossChatContext = { enabled ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setMemoryCrossChatContextEnabled(enabled)
                        },
                        onToggleEncryptAtRest = { enabled ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setMemoryEncryptAtRest(enabled)
                        },
                        onAddFact = { fact, category, importance, tags ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.addMemoryFact(fact, category, importance, tags)
                        },
                        onEditFact = { factId, updatedContent, category, importance, tags ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.updateMemoryFact(factId, updatedContent, category, importance, tags)
                        },
                        onCycleImportance = { fact ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val nextImportance = when (fact.importance) {
                                com.pikaa.ai.domain.model.MemoryImportance.LOW -> com.pikaa.ai.domain.model.MemoryImportance.NORMAL
                                com.pikaa.ai.domain.model.MemoryImportance.NORMAL -> com.pikaa.ai.domain.model.MemoryImportance.HIGH
                                com.pikaa.ai.domain.model.MemoryImportance.HIGH -> com.pikaa.ai.domain.model.MemoryImportance.CRITICAL
                                com.pikaa.ai.domain.model.MemoryImportance.CRITICAL -> com.pikaa.ai.domain.model.MemoryImportance.LOW
                            }
                            viewModel.updateMemoryImportance(fact.id, nextImportance)
                        },
                        onDeleteFact = { factId ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.deleteMemoryFact(factId)
                        },
                        onClearAllFacts = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.clearAllMemoryFacts()
                        },
                        onDisableAndWipeAll = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.disableMemoryAndWipeAll()
                        },
                        onOpenMemoryHub = onOpenMemoryHub
                    )
                }
            }

            // Appearance Section: Dark Mode & Light Mode with Visual Swatches
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(text = stringResource(R.string.settings_section_appearance))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ThemeOptionCard(
                            title = stringResource(R.string.settings_theme_dark),
                            description = stringResource(R.string.settings_theme_dark_desc),
                            icon = Icons.Outlined.DarkMode,
                            previewBg = PikaaBackgroundDark,
                            previewCard = PikaaSurfaceDark,
                            previewAccent = PikaaPrimary,
                            selected = preferences.themeMode == ThemeMode.DARK,
                            onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_theme_dark_card")
                        )
                        ThemeOptionCard(
                            title = stringResource(R.string.settings_theme_light),
                            description = stringResource(R.string.settings_theme_light_desc),
                            icon = Icons.Outlined.LightMode,
                            previewBg = PikaaBackgroundLight,
                            previewCard = PikaaSurfaceLight,
                            previewAccent = PikaaPrimaryLight,
                            selected = preferences.themeMode == ThemeMode.LIGHT,
                            onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_theme_light_card")
                        )
                    }
                }
            }

            // Phase 32: Accessibility Controls (Text Size, High Contrast, Reduced Motion, Keyboard)
            item {
                val accessibilityConfig = LocalAccessibilityConfig.current
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(text = stringResource(R.string.settings_section_accessibility))
                    AccessibilitySettingsCard(
                        textScaleFactor = preferences.textScaleFactor,
                        highContrastEnabled = preferences.highContrastEnabled,
                        reducedMotionEnabled = preferences.reducedMotionEnabled,
                        systemReducedMotionActive = accessibilityConfig.systemReducedMotion,
                        onTextScaleChange = { scale ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setTextScaleFactor(scale)
                        },
                        onHighContrastChange = { enabled ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setHighContrastEnabled(enabled)
                        },
                        onReducedMotionChange = { enabled ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setReducedMotionEnabled(enabled)
                        }
                    )
                }
            }

            // Language Selection Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(text = stringResource(R.string.settings_section_preferences))
                    SettingsActionCard(
                        icon = Icons.Outlined.Language,
                        title = stringResource(R.string.settings_language_title),
                        subtitle = "${preferences.language.displayName} · ${preferences.language.nativeLabel}",
                        onClick = { showLanguageDialog = true },
                        modifier = Modifier.testTag("settings_language_row")
                    )
                }
            }

            // AI Voice Assistant & TextToSpeech (TTS) Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(text = stringResource(R.string.settings_section_voice))

                    SettingsActionCard(
                        icon = Icons.Outlined.Mic,
                        title = stringResource(R.string.settings_voice_input_lang_title),
                        subtitle = "${preferences.voiceInputLanguage.displayName} · ${preferences.voiceInputLanguage.nativeLabel} (${preferences.voiceInputLanguage.localeTag})",
                        onClick = { showVoiceLanguageDialog = true },
                        modifier = Modifier.testTag("settings_voice_input_language_row")
                    )

                    SettingsActionCard(
                        icon = Icons.Outlined.RecordVoiceOver,
                        title = stringResource(R.string.settings_tts_voice_title),
                        subtitle = activeVoiceSubtitle,
                        onClick = { showTtsVoiceDialog = true },
                        modifier = Modifier.testTag("settings_tts_voice_row")
                    )

                    TtsSpeakingSpeedCard(
                        currentRate = preferences.ttsSpeechRate,
                        autoSpeakEnabled = preferences.autoSpeakResponses,
                        streamingPlaybackEnabled = preferences.streamingVoicePlaybackEnabled,
                        continuousConversationEnabled = preferences.continuousVoiceConversation,
                        vadEnabled = preferences.vadEnabled,
                        vadBargeInEnabled = preferences.vadBargeInEnabled,
                        hardwareAecAvailable = vadStatus.hardwareAecAvailable,
                        onRateChange = { rate ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setTtsSpeechRate(rate)
                        },
                        onAutoSpeakChange = viewModel::setAutoSpeakResponses,
                        onStreamingPlaybackChange = viewModel::setStreamingVoicePlaybackEnabled,
                        onContinuousConversationChange = viewModel::setContinuousVoiceConversation,
                        onVadEnabledChange = viewModel::setVadEnabled,
                        onVadBargeInChange = viewModel::setVadBargeInEnabled
                    )
                }
            }

            // AI Persona & Custom Instructions Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(text = stringResource(R.string.settings_section_persona))
                    SettingsActionCard(
                        icon = Icons.Outlined.PersonOutline,
                        title = stringResource(R.string.settings_persona_title),
                        subtitle = "${preferences.persona.displayName} — ${preferences.persona.subtitle}",
                        onClick = { showPersonaDialog = true },
                        modifier = Modifier.testTag("settings_persona_row")
                    )
                    CustomInstructionsCard(
                        savedInstructions = preferences.customInstructions,
                        onSaveInstructions = { text ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setCustomInstructions(text)
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    if (text.isBlank()) instructionsClearedMessage else instructionsSavedMessage
                                )
                            }
                        }
                    )
                }
            }

            // Chat Preferences Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(text = stringResource(R.string.settings_section_chat_prefs))

                    SettingsActionCard(
                        icon = Icons.Outlined.Tune,
                        title = stringResource(R.string.settings_response_style_title),
                        subtitle = "${preferences.responseStyle.displayName} — ${preferences.responseStyle.description}",
                        onClick = { showStyleDialog = true },
                        modifier = Modifier.testTag("settings_response_style_row")
                    )

                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_markdown_title),
                                subtitle = stringResource(R.string.settings_markdown_desc),
                                checked = preferences.markdownEnabled,
                                onCheckedChange = viewModel::setMarkdownEnabled,
                                modifier = Modifier.testTag("settings_markdown_switch")
                            )
                            HorizontalDivider(
                                color = glass.divider,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_timestamps_title),
                                subtitle = stringResource(R.string.settings_timestamps_desc),
                                checked = preferences.showTimestamps,
                                onCheckedChange = viewModel::setShowTimestamps,
                                modifier = Modifier.testTag("settings_timestamps_switch")
                            )
                            HorizontalDivider(
                                color = glass.divider,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_send_enter_title),
                                subtitle = stringResource(R.string.settings_send_enter_desc),
                                checked = preferences.sendOnEnter,
                                onCheckedChange = viewModel::setSendOnEnter,
                                modifier = Modifier.testTag("settings_send_enter_switch")
                            )
                        }
                    }
                }
            }

            // Phase 9 & Phase 29: Opt-In Intelligent Notifications & Alerts Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(text = stringResource(R.string.settings_section_notifications))

                    val notifCenterSubtitle = buildString {
                        if (intelligentNotifPrefs.masterOptInEnabled) {
                            append("Opted in (${intelligentNotifPrefs.enabledCategoryCount} active)")
                        } else {
                            append("Opt-in disabled (zero unsolicited alerts)")
                        }
                        if (intelligentNotifPrefs.quietHoursEnabled) {
                            append(" · Quiet ${intelligentNotifPrefs.formattedQuietWindow()}")
                        }
                        if (unreadNotifCount > 0) {
                            append(" · $unreadNotifCount unread")
                        }
                    }
                    SettingsActionCard(
                        icon = Icons.Outlined.NotificationsActive,
                        title = stringResource(R.string.settings_notif_center_title),
                        subtitle = notifCenterSubtitle,
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("settings_open_notifications_center")
                    )

                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_notif_reminders_title),
                                subtitle = stringResource(R.string.settings_notif_reminders_desc),
                                checked = intelligentNotifPrefs.masterOptInEnabled && intelligentNotifPrefs.remindersEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && !notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    viewModel.setReminderNotificationsEnabled(enabled)
                                },
                                modifier = Modifier.testTag("settings_notif_reminders_switch")
                            )
                            HorizontalDivider(
                                color = glass.divider,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_notif_ai_updates_title),
                                subtitle = stringResource(R.string.settings_notif_ai_updates_desc),
                                checked = intelligentNotifPrefs.masterOptInEnabled && intelligentNotifPrefs.customAiNotificationsEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && !notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    viewModel.setAiUpdateNotificationsEnabled(enabled)
                                },
                                modifier = Modifier.testTag("settings_notif_ai_updates_switch")
                            )
                            HorizontalDivider(
                                color = glass.divider,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_notif_summary_title),
                                subtitle = stringResource(R.string.settings_notif_summary_desc),
                                checked = preferences.notificationSummaryEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setNotificationSummaryEnabled(enabled)
                                    if (enabled && !notifListenerAccessGranted) {
                                        NotificationAccessHelper.openNotificationAccessSettings(context)
                                    }
                                },
                                modifier = Modifier.testTag("settings_notif_summary_switch")
                            )
                        }
                    }

                    SettingsActionCard(
                        icon = Icons.Outlined.NotificationsActive,
                        title = stringResource(R.string.settings_notif_access_title),
                        subtitle = if (notifListenerAccessGranted) {
                            stringResource(R.string.settings_notif_access_granted)
                        } else {
                            stringResource(R.string.settings_notif_access_denied)
                        },
                        onClick = {
                            NotificationAccessHelper.openNotificationAccessSettings(context)
                        },
                        modifier = Modifier.testTag("settings_notif_access_row")
                    )

                    if (!notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        SettingsActionCard(
                            icon = Icons.Outlined.NotificationsActive,
                            title = stringResource(R.string.settings_notif_permission_prompt_title),
                            subtitle = stringResource(R.string.settings_notif_permission_prompt_desc),
                            onClick = {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            modifier = Modifier.testTag("settings_grant_notif_permission_row")
                        )
                    }
                }
            }

            // Universal Custom API Keys & Multi-Provider Manager
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(text = stringResource(R.string.settings_section_api_providers))
                    ApiProvidersManagerSection(
                        configs = customApiConfigs,
                        autoFallbackEnabled = autoFallbackEnabled,
                        isKeystoreActive = viewModel.isEncryptedVaultActive,
                        onSelectActive = { configId ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setActiveCustomApiConfig(configId)
                            val targetLabel = if (configId == null) {
                                apiBuiltInLabel
                            } else {
                                customApiConfigs.firstOrNull { it.id == configId }?.name ?: apiBuiltInLabel
                            }
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.api_switched_snackbar, targetLabel)
                                )
                            }
                        },
                        onAddClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            editingApiConfig = null
                            showApiProviderSheet = true
                        },
                        onEditClick = { cfg ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            editingApiConfig = cfg
                            showApiProviderSheet = true
                        },
                        onDeleteClick = { cfg ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            deletingApiConfig = cfg
                        },
                        onToggleAutoFallback = { enabled ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setAutoFallbackEnabled(enabled)
                        }
                    )
                }
            }

            // Custom Gemini & Groq Vision API Keys (Android Keystore Encrypted) + Permission Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(text = stringResource(R.string.settings_section_security_keys))
                    SettingsActionCard(
                        icon = Icons.Outlined.Security,
                        title = stringResource(R.string.settings_permissions_title),
                        subtitle = stringResource(R.string.settings_permissions_subtitle),
                        onClick = onOpenPermissions,
                        modifier = Modifier.testTag("settings_permissions_row")
                    )
                    GeminiApiKeyCard(
                        savedKey = preferences.customGeminiApiKey,
                        onSaveKey = { key ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setCustomGeminiApiKey(key)
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    if (key.isBlank()) apiKeyClearedMessage else apiKeySavedMessage
                                )
                            }
                        }
                    )
                    GroqVisionApiKeyCard(
                        savedKey = preferences.customGroqApiKey,
                        onSaveKey = { key ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setCustomGroqApiKey(key)
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    if (key.isBlank()) groqKeyClearedMessage else groqKeySavedMessage
                                )
                            }
                        }
                    )
                }
            }

            // Phase 9: Fair Usage, Legal, Support & Diagnostics Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(text = stringResource(R.string.settings_section_fair_usage_legal))
                    DailyUsageMeterCard(
                        usage = dailyUsage,
                        onClick = { onOpenLegal(LegalDocumentType.FAIR_USAGE) }
                    )
                    SettingsActionCard(
                        icon = Icons.Outlined.PrivacyTip,
                        title = stringResource(R.string.settings_privacy_policy_title),
                        subtitle = stringResource(R.string.settings_privacy_policy_subtitle),
                        onClick = { onOpenLegal(LegalDocumentType.PRIVACY_POLICY) },
                        modifier = Modifier.testTag("settings_privacy_row")
                    )
                    SettingsActionCard(
                        icon = Icons.Outlined.Gavel,
                        title = stringResource(R.string.settings_terms_title),
                        subtitle = stringResource(R.string.settings_terms_subtitle),
                        onClick = { onOpenLegal(LegalDocumentType.TERMS_CONDITIONS) },
                        modifier = Modifier.testTag("settings_terms_row")
                    )
                    SettingsActionCard(
                        icon = Icons.Outlined.Balance,
                        title = stringResource(R.string.settings_fair_usage_title),
                        subtitle = stringResource(R.string.settings_fair_usage_subtitle),
                        onClick = { onOpenLegal(LegalDocumentType.FAIR_USAGE) },
                        modifier = Modifier.testTag("settings_fair_usage_row")
                    )
                    SettingsActionCard(
                        icon = Icons.Outlined.Feedback,
                        title = stringResource(R.string.settings_feedback_title),
                        subtitle = stringResource(R.string.settings_feedback_subtitle),
                        onClick = onOpenFeedback,
                        modifier = Modifier.testTag("settings_feedback_row")
                    )
                    SettingsActionCard(
                        icon = Icons.Outlined.Analytics,
                        title = stringResource(R.string.settings_diagnostics_title),
                        subtitle = stringResource(R.string.settings_diagnostics_subtitle),
                        onClick = onOpenDiagnostics,
                        modifier = Modifier.testTag("settings_diagnostics_row")
                    )
                    SettingsActionCard(
                        icon = Icons.Outlined.DeleteSweep,
                        title = stringResource(R.string.settings_clear_history_title),
                        subtitle = stringResource(R.string.settings_clear_history_subtitle),
                        tintOverride = MaterialTheme.colorScheme.error,
                        onClick = { showClearHistoryDialog = true },
                        modifier = Modifier.testTag("settings_clear_history_row")
                    )
                    SettingsActionCard(
                        icon = Icons.Outlined.Info,
                        title = stringResource(R.string.settings_about_title),
                        subtitle = stringResource(R.string.settings_about_subtitle),
                        onClick = onOpenPrivacyAbout,
                        modifier = Modifier.testTag("settings_about_row")
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomNavOverlayPadding + 10.dp, start = 20.dp, end = 20.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    if (showVoiceLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showVoiceLanguageDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_voice_input_lang_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoiceInputLanguage.entries.forEach { voiceLang ->
                        val isSelected = voiceLang == preferences.voiceInputLanguage
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.setVoiceInputLanguage(voiceLang)
                                    viewModel.setSelectedTtsVoiceName("")
                                    showVoiceLanguageDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("settings_voice_lang_option_${voiceLang.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    viewModel.setVoiceInputLanguage(voiceLang)
                                    viewModel.setSelectedTtsVoiceName("")
                                    showVoiceLanguageDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "${voiceLang.displayName} (${voiceLang.nativeLabel})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Locale: ${voiceLang.localeTag}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVoiceLanguageDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showTtsVoiceDialog) {
        MultilingualVoicePickerDialog(
            selectedLanguage = preferences.voiceInputLanguage,
            selectedVoicePreset = preferences.ttsVoicePreset,
            selectedSystemVoiceName = preferences.selectedTtsVoiceName,
            availableVoices = voicesForSelectedLanguage,
            onSelectPreset = viewModel::setTtsVoicePreset,
            onSelectSystemVoice = viewModel::setSelectedTtsVoiceName,
            onPreviewVoice = { preset, sysVoice ->
                voiceManager.previewVoice(
                    language = preferences.voiceInputLanguage,
                    voicePreset = preset,
                    selectedVoiceName = sysVoice,
                    speechRate = preferences.ttsSpeechRate
                )
            },
            onDismiss = { showTtsVoiceDialog = false }
        )
    }

    if (showApiProviderSheet) {
        AddEditApiProviderSheet(
            editingConfig = editingApiConfig,
            onDismiss = {
                showApiProviderSheet = false
                editingApiConfig = null
            },
            onFetchModels = { draft -> viewModel.fetchModelsForConfig(draft) },
            onTestConnection = { draft -> viewModel.testApiConnection(draft) },
            onSave = { savedConfig ->
                viewModel.saveCustomApiConfig(savedConfig, activateImmediately = true)
                showApiProviderSheet = false
                editingApiConfig = null
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(apiSavedMessage)
                }
            }
        )
    }

    deletingApiConfig?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingApiConfig = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.api_delete_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "${target.name} (${target.modelId})\n\n${stringResource(R.string.api_delete_dialog_body)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.subtleText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCustomApiConfig(target.id)
                        deletingApiConfig = null
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(apiDeletedMessage)
                        }
                    },
                    modifier = Modifier.testTag("api_delete_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingApiConfig = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showPersonaDialog) {
        AlertDialog(
            onDismissRequest = { showPersonaDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_persona_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiPersona.entries.forEach { persona ->
                        val isSelected = persona == preferences.persona
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.setPersona(persona)
                                    showPersonaDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("settings_persona_option_${persona.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    viewModel.setPersona(persona)
                                    showPersonaDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = persona.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = persona.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPersonaDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_language_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppLanguage.entries.forEach { language ->
                        val isSelected = language == preferences.language
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.setLanguage(language)
                                    showLanguageDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("settings_language_option_${language.code}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    viewModel.setLanguage(language)
                                    showLanguageDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = language.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = language.nativeLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showStyleDialog) {
        AlertDialog(
            onDismissRequest = { showStyleDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_response_style_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ResponseStyle.entries.forEach { style ->
                        val isSelected = style == preferences.responseStyle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.setResponseStyle(style)
                                    showStyleDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("settings_style_option_${style.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    viewModel.setResponseStyle(style)
                                    showStyleDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = style.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = style.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStyleDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_clear_history_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_clear_history_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllHistory {
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(clearedMessage)
                            }
                        }
                        showClearHistoryDialog = false
                    },
                    modifier = Modifier.testTag("settings_clear_history_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_clear),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = { PikaaPrismEmblem(size = 44.dp) },
            title = {
                Text(
                    text = stringResource(R.string.settings_about_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_about_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.PrivacyTip,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.settings_privacy_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_privacy_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun TtsSpeakingSpeedCard(
    currentRate: Float,
    autoSpeakEnabled: Boolean,
    streamingPlaybackEnabled: Boolean,
    continuousConversationEnabled: Boolean,
    vadEnabled: Boolean,
    vadBargeInEnabled: Boolean,
    hardwareAecAvailable: Boolean,
    onRateChange: (Float) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onStreamingPlaybackChange: (Boolean) -> Unit,
    onContinuousConversationChange: (Boolean) -> Unit,
    onVadEnabledChange: (Boolean) -> Unit,
    onVadBargeInChange: (Boolean) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val speedPresets = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f) }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_tts_speed_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Speed,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_tts_speed_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = String.format(Locale.US, "%.2fx", currentRate),
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.accentCyan
                )
            }

            Slider(
                value = currentRate,
                onValueChange = { onRateChange(it) },
                valueRange = 0.5f..1.75f,
                steps = 4,
                colors = SliderDefaults.colors(
                    thumbColor = glass.accentCyan,
                    activeTrackColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("settings_tts_speed_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                speedPresets.forEach { preset ->
                    val selected = abs(currentRate - preset) < 0.06f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) glass.accentCyan.copy(alpha = 0.22f) else glass.glassFillBottom
                            )
                            .border(
                                BorderStroke(
                                    1.dp,
                                    if (selected) glass.accentCyan else glass.divider
                                ),
                                RoundedCornerShape(50)
                            )
                            .clickable { onRateChange(preset) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${preset}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) glass.accentCyan else glass.subtleText
                        )
                    }
                }
            }

            HorizontalDivider(color = glass.divider)

            SettingsToggleRow(
                title = stringResource(R.string.settings_auto_speak_title),
                subtitle = stringResource(R.string.settings_auto_speak_desc),
                checked = autoSpeakEnabled,
                onCheckedChange = onAutoSpeakChange,
                modifier = Modifier.testTag("settings_auto_speak_switch")
            )

            HorizontalDivider(color = glass.divider)

            SettingsToggleRow(
                title = stringResource(R.string.settings_voice_streaming_title),
                subtitle = stringResource(R.string.settings_voice_streaming_desc),
                checked = streamingPlaybackEnabled,
                onCheckedChange = onStreamingPlaybackChange,
                modifier = Modifier.testTag("settings_voice_streaming_switch")
            )

            HorizontalDivider(color = glass.divider)

            SettingsToggleRow(
                title = stringResource(R.string.settings_voice_continuous_title),
                subtitle = stringResource(R.string.settings_voice_continuous_desc),
                checked = continuousConversationEnabled,
                onCheckedChange = onContinuousConversationChange,
                modifier = Modifier.testTag("settings_voice_continuous_switch")
            )

            HorizontalDivider(color = glass.divider)

            SettingsToggleRow(
                title = stringResource(R.string.settings_voice_vad_title),
                subtitle = stringResource(R.string.settings_voice_vad_desc),
                checked = vadEnabled,
                onCheckedChange = onVadEnabledChange,
                modifier = Modifier.testTag("settings_voice_vad_switch")
            )

            HorizontalDivider(color = glass.divider)

            SettingsToggleRow(
                title = stringResource(R.string.settings_voice_barge_in_title),
                subtitle = if (hardwareAecAvailable) {
                    stringResource(R.string.settings_voice_barge_in_desc)
                } else {
                    stringResource(R.string.voice_barge_in_unavailable_note)
                },
                checked = vadBargeInEnabled && vadEnabled,
                onCheckedChange = onVadBargeInChange,
                modifier = Modifier.testTag("settings_voice_barge_in_switch")
            )
        }
    }
}

@Composable
private fun CustomInstructionsCard(
    savedInstructions: String,
    onSaveInstructions: (String) -> Unit
) {
    val glass = LocalPikaaGlass.current
    var draft by remember(savedInstructions) { mutableStateOf(savedInstructions) }
    val hasSaved = savedInstructions.isNotBlank()
    val hasChanges = draft.trim() != savedInstructions.trim()

    LaunchedEffect(savedInstructions) {
        if (draft != savedInstructions) {
            draft = savedInstructions
        }
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        accentBorder = hasSaved,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_custom_instructions_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.settings_custom_instructions_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = stringResource(R.string.settings_custom_instructions_desc),
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText
            )
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 600) draft = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.settings_custom_instructions_placeholder),
                        color = glass.subtleText
                    )
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_custom_instructions_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasSaved || draft.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            draft = ""
                            onSaveInstructions("")
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, glass.divider),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_custom_instructions_clear_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_clear_key),
                            color = glass.subtleText
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Button(
                    onClick = { onSaveInstructions(draft.trim()) },
                    enabled = draft.isNotBlank() && hasChanges,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_custom_instructions_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

@Composable
private fun AccessibilitySettingsCard(
    textScaleFactor: Float,
    highContrastEnabled: Boolean,
    reducedMotionEnabled: Boolean,
    systemReducedMotionActive: Boolean,
    onTextScaleChange: (Float) -> Unit,
    onHighContrastChange: (Boolean) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val presets = AccessibilityConfig.TEXT_SCALE_PRESETS
    val percent = (textScaleFactor * 100f).toInt()

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_accessibility_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TextFields,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.settings_text_size_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_text_size_subtitle, percent),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }
                if (abs(textScaleFactor - 1.0f) > 0.02f) {
                    TextButton(
                        onClick = { onTextScaleChange(1.0f) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_text_size_reset_button")
                    ) {
                        Text(
                            text = stringResource(R.string.settings_text_size_reset),
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.accentCyan
                        )
                    }
                }
            }

            Slider(
                value = textScaleFactor,
                onValueChange = onTextScaleChange,
                valueRange = AccessibilityConfig.MIN_TEXT_SCALE..AccessibilityConfig.MAX_TEXT_SCALE,
                steps = 12,
                colors = SliderDefaults.colors(
                    thumbColor = glass.accentCyan,
                    activeTrackColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = "Text size scale, $percent percent"
                    }
                    .testTag("settings_text_size_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { preset ->
                    val presetPercent = (preset * 100f).toInt()
                    val selected = abs(textScaleFactor - preset) < 0.04f
                    val chipShape = RoundedCornerShape(14.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(chipShape)
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                } else {
                                    glass.codeSurface
                                }
                            )
                            .border(
                                BorderStroke(
                                    1.dp,
                                    if (selected) glass.accentCyan else glass.glassBorderTopLeft
                                ),
                                chipShape
                            )
                            .accessibleFocusRing(shape = chipShape)
                            .accessibleSelectable(
                                selected = selected,
                                label = "Text size $presetPercent percent",
                                itemRole = Role.RadioButton
                            )
                            .clickable(role = Role.RadioButton) { onTextScaleChange(preset) }
                            .padding(vertical = 8.dp)
                            .testTag("settings_text_scale_$presetPercent"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$presetPercent%",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else glass.subtleText
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.codeSurface)
                    .border(BorderStroke(1.dp, glass.divider), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_text_size_preview),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HorizontalDivider(color = glass.divider)

            SettingsToggleRow(
                title = stringResource(R.string.settings_high_contrast_title),
                subtitle = stringResource(R.string.settings_high_contrast_subtitle),
                checked = highContrastEnabled,
                onCheckedChange = onHighContrastChange,
                modifier = Modifier.testTag("settings_high_contrast_toggle")
            )

            HorizontalDivider(color = glass.divider)

            val reducedSubtitle = if (systemReducedMotionActive) {
                "${stringResource(R.string.settings_reduced_motion_subtitle)} ${stringResource(R.string.settings_reduced_motion_system_note)}"
            } else {
                stringResource(R.string.settings_reduced_motion_subtitle)
            }
            SettingsToggleRow(
                title = stringResource(R.string.settings_reduced_motion_title),
                subtitle = reducedSubtitle,
                checked = reducedMotionEnabled,
                onCheckedChange = onReducedMotionChange,
                modifier = Modifier.testTag("settings_reduced_motion_toggle")
            )

            HorizontalDivider(color = glass.divider)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Keyboard,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(18.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.settings_keyboard_shortcuts_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_keyboard_shortcuts_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = LocalPikaaGlass.current.accentCyan,
        modifier = Modifier
            .padding(start = 4.dp)
            .accessibleHeading()
    )
}

@Composable
private fun ThemeOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    previewBg: Color,
    previewCard: Color,
    previewAccent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = selected,
        accentBorder = selected,
        onClick = onClick,
        contentPadding = 14.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics(mergeDescendants = true) {
                this.selected = selected
                this.stateDescription = if (selected) "Selected" else "Not selected"
            }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(previewBg)
                    .border(BorderStroke(1.dp, glass.divider), RoundedCornerShape(14.dp))
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(18.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(previewCard)
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 24.dp, height = 18.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(previewAccent)
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(PikaaAccent)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else glass.subtleText,
                    modifier = Modifier.size(20.dp)
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val rowShape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(rowShape)
            .accessibleFocusRing(shape = rowShape)
            .semantics(mergeDescendants = true) {
                this.stateDescription = if (checked) "On" else "Off"
            }
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

@Composable
private fun SettingsActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tintOverride: Color? = null
) {
    val glass = LocalPikaaGlass.current
    val accentTint = tintOverride ?: MaterialTheme.colorScheme.primary
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        onClick = onClick,
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentTint.copy(alpha = 0.16f))
                    .border(
                        BorderStroke(1.dp, glass.glassBorderTopLeft),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = glass.subtleText
            )
        }
    }
}

@Composable
private fun GeminiApiKeyCard(
    savedKey: String,
    onSaveKey: (String) -> Unit
) {
    ApiKeyConfigCard(
        title = stringResource(R.string.settings_api_key_title),
        description = stringResource(R.string.settings_api_key_desc),
        placeholder = stringResource(R.string.settings_api_key_placeholder),
        savedBadge = stringResource(R.string.settings_api_key_saved_badge),
        defaultBadge = stringResource(R.string.settings_api_key_default_badge),
        savedKey = savedKey,
        onSaveKey = onSaveKey,
        cardTag = "settings_api_key_card",
        inputTag = "settings_api_key_input",
        saveButtonTag = "settings_api_key_save_button",
        clearButtonTag = "settings_api_key_clear_button"
    )
}

@Composable
private fun GroqVisionApiKeyCard(
    savedKey: String,
    onSaveKey: (String) -> Unit
) {
    ApiKeyConfigCard(
        title = stringResource(R.string.settings_groq_key_title),
        description = stringResource(R.string.settings_groq_key_desc),
        placeholder = stringResource(R.string.settings_groq_key_placeholder),
        savedBadge = stringResource(R.string.settings_groq_key_saved_badge),
        defaultBadge = stringResource(R.string.settings_groq_key_default_badge),
        savedKey = savedKey,
        onSaveKey = onSaveKey,
        cardTag = "settings_groq_key_card",
        inputTag = "settings_groq_key_input",
        saveButtonTag = "settings_groq_key_save_button",
        clearButtonTag = "settings_groq_key_clear_button"
    )
}

@Composable
private fun ApiKeyConfigCard(
    title: String,
    description: String,
    placeholder: String,
    savedBadge: String,
    defaultBadge: String,
    savedKey: String,
    onSaveKey: (String) -> Unit,
    cardTag: String,
    inputTag: String,
    saveButtonTag: String,
    clearButtonTag: String
) {
    val glass = LocalPikaaGlass.current
    var draftKey by remember(savedKey) { mutableStateOf(savedKey) }
    var keyVisible by remember { mutableStateOf(false) }
    val hasSavedKey = savedKey.isNotBlank()
    val hasUnsavedChanges = draftKey.trim() != savedKey.trim()

    LaunchedEffect(savedKey) {
        if (draftKey != savedKey) {
            draftKey = savedKey
        }
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        accentBorder = hasSavedKey,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTag)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .border(
                            BorderStroke(1.dp, glass.glassBorderTopLeft),
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (hasSavedKey) savedBadge else defaultBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasSavedKey) glass.accentCyan else glass.subtleText
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText
            )

            OutlinedTextField(
                value = draftKey,
                onValueChange = { draftKey = it },
                placeholder = {
                    Text(
                        text = placeholder,
                        color = glass.subtleText
                    )
                },
                singleLine = true,
                visualTransformation = if (keyVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(
                        onClick = { keyVisible = !keyVisible },
                        modifier = Modifier.testTag("${inputTag}_toggle_visibility")
                    ) {
                        Icon(
                            imageVector = if (keyVisible) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = stringResource(R.string.cd_toggle_api_key_visibility),
                            tint = glass.subtleText
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(inputTag)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasSavedKey || draftKey.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            draftKey = ""
                            onSaveKey("")
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, glass.divider),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag(clearButtonTag)
                    ) {
                        Text(
                            text = stringResource(R.string.action_clear_key),
                            color = glass.subtleText
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }

                Button(
                    onClick = { onSaveKey(draftKey.trim()) },
                    enabled = draftKey.isNotBlank() && hasUnsavedChanges,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(saveButtonTag)
                ) {
                    Text(text = stringResource(R.string.action_save))
                }
            }
        }
    }
}
