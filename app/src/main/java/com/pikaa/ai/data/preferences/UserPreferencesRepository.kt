package com.pikaa.ai.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.domain.model.AiPersona
import com.pikaa.ai.domain.model.AppLanguage
import com.pikaa.ai.domain.model.AuthProviderType
import com.pikaa.ai.domain.model.BackupSettingsPayload
import com.pikaa.ai.domain.model.DailyUsageSnapshot
import com.pikaa.ai.domain.model.IntelligentNotificationCategory
import com.pikaa.ai.domain.model.IntelligentNotificationPreferences
import com.pikaa.ai.domain.model.QuietHoursBehavior
import com.pikaa.ai.domain.model.ResponseStyle
import com.pikaa.ai.domain.model.ThemeMode
import com.pikaa.ai.domain.model.TtsVoicePreset
import com.pikaa.ai.domain.model.UserPreferences
import com.pikaa.ai.domain.model.VoiceInputLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.pikaaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pikaa_ai_preferences"
)

class UserPreferencesRepository(
    private val context: Context,
    private val secretStore: EncryptedSecretStore = EncryptedSecretStore(context)
) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val RESPONSE_STYLE = stringPreferencesKey("response_style")
        val AI_PERSONA = stringPreferencesKey("ai_persona")
        val CUSTOM_INSTRUCTIONS = stringPreferencesKey("custom_instructions")
        val MARKDOWN_ENABLED = booleanPreferencesKey("markdown_enabled")
        val SHOW_TIMESTAMPS = booleanPreferencesKey("show_timestamps")
        val SEND_ON_ENTER = booleanPreferencesKey("send_on_enter")
        // Legacy keys retained solely for automatic one-way migration into Android Keystore vault
        val LEGACY_CUSTOM_GEMINI_API_KEY = stringPreferencesKey("custom_gemini_api_key")
        val LEGACY_CUSTOM_GROQ_API_KEY = stringPreferencesKey("custom_groq_api_key")
        val VOICE_INPUT_LANGUAGE = stringPreferencesKey("voice_input_language")
        val TTS_VOICE_PRESET = stringPreferencesKey("tts_voice_preset")
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val AUTO_SPEAK_RESPONSES = booleanPreferencesKey("auto_speak_responses")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val PROFILE_EMAIL = stringPreferencesKey("profile_email")
        val PROFILE_BIO = stringPreferencesKey("profile_bio")
        val WEB_SEARCH_DEFAULT = booleanPreferencesKey("web_search_default")

        // Phase 9 keys
        val AUTH_PROVIDER = stringPreferencesKey("auth_provider")
        val AUTH_UID = stringPreferencesKey("auth_uid")
        val REMINDER_NOTIFICATIONS_ENABLED = booleanPreferencesKey("reminder_notifications_enabled")
        val AI_UPDATE_NOTIFICATIONS_ENABLED = booleanPreferencesKey("ai_update_notifications_enabled")
        val NOTIFICATION_SUMMARY_ENABLED = booleanPreferencesKey("notification_summary_enabled")
        val ANALYTICS_ENABLED = booleanPreferencesKey("analytics_enabled")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
        val DAILY_USAGE_DATE_KEY = stringPreferencesKey("daily_usage_date_key")
        val DAILY_USAGE_COUNT = intPreferencesKey("daily_usage_count")
        val TOTAL_MESSAGES_COUNT = intPreferencesKey("total_messages_count")

        // Phase 24 keys
        val MEMORY_REQUIRE_APPROVAL = booleanPreferencesKey("memory_require_approval")
        val MEMORY_CROSS_CHAT_CONTEXT = booleanPreferencesKey("memory_cross_chat_context")
        val MEMORY_ENCRYPT_AT_REST = booleanPreferencesKey("memory_encrypt_at_rest")

        // Phase 28 voice conversation keys
        val SELECTED_TTS_VOICE_NAME = stringPreferencesKey("selected_tts_voice_name")
        val CONTINUOUS_VOICE_CONVERSATION = booleanPreferencesKey("continuous_voice_conversation")
        val VAD_ENABLED = booleanPreferencesKey("vad_enabled")
        val VAD_BARGE_IN_ENABLED = booleanPreferencesKey("vad_barge_in_enabled")
        val VAD_SENSITIVITY = floatPreferencesKey("vad_sensitivity")
        val STREAMING_VOICE_PLAYBACK_ENABLED = booleanPreferencesKey("streaming_voice_playback_enabled")

        // Phase 29 opt-in intelligent notifications & quiet hours keys (strictly opt-in defaults = false)
        val NOTIF_MASTER_OPT_IN = booleanPreferencesKey("notif_master_opt_in")
        val NOTIF_REMINDERS_OPT_IN = booleanPreferencesKey("notif_reminders_opt_in")
        val NOTIF_STUDY_SCHEDULES_OPT_IN = booleanPreferencesKey("notif_study_schedules_opt_in")
        val NOTIF_TASK_DEADLINES_OPT_IN = booleanPreferencesKey("notif_task_deadlines_opt_in")
        val NOTIF_RESEARCH_UPDATES_OPT_IN = booleanPreferencesKey("notif_research_updates_opt_in")
        val NOTIF_CUSTOM_AI_OPT_IN = booleanPreferencesKey("notif_custom_ai_opt_in")
        val NOTIF_QUIET_HOURS_ENABLED = booleanPreferencesKey("notif_quiet_hours_enabled")
        val NOTIF_QUIET_START_HOUR = intPreferencesKey("notif_quiet_start_hour")
        val NOTIF_QUIET_START_MINUTE = intPreferencesKey("notif_quiet_start_minute")
        val NOTIF_QUIET_END_HOUR = intPreferencesKey("notif_quiet_end_hour")
        val NOTIF_QUIET_END_MINUTE = intPreferencesKey("notif_quiet_end_minute")
        val NOTIF_QUIET_BEHAVIOR = stringPreferencesKey("notif_quiet_behavior")

        // Phase 32 accessibility keys
        val ACCESSIBILITY_TEXT_SCALE = floatPreferencesKey("accessibility_text_scale")
        val ACCESSIBILITY_HIGH_CONTRAST = booleanPreferencesKey("accessibility_high_contrast")
        val ACCESSIBILITY_REDUCED_MOTION = booleanPreferencesKey("accessibility_reduced_motion")
    }

    val isEncryptedStorageActive: Boolean
        get() = secretStore.isHardwareKeystoreActive

    private val rawDataFlow: Flow<Preferences> = context.pikaaDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }

    val preferencesFlow: Flow<UserPreferences> = combine(
        rawDataFlow,
        secretStore.vaultVersion
    ) { prefs, _ ->
        val theme = when (prefs[Keys.THEME_MODE]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            else -> ThemeMode.DARK
        }
        val appLang = AppLanguage.fromCode(prefs[Keys.LANGUAGE_CODE])
        val voiceLangTag = prefs[Keys.VOICE_INPUT_LANGUAGE]
        val voiceLang = if (voiceLangTag != null) {
            VoiceInputLanguage.fromTag(voiceLangTag)
        } else {
            VoiceInputLanguage.fromAppLanguage(appLang)
        }

        // Read sensitive API keys from hardware-backed Android Keystore vault (fallback to legacy if pre-migration)
        val encryptedGemini = secretStore.getSecret(EncryptedSecretStore.KEY_CUSTOM_GEMINI_API)
            .ifBlank { prefs[Keys.LEGACY_CUSTOM_GEMINI_API_KEY].orEmpty() }
        val encryptedGroq = secretStore.getSecret(EncryptedSecretStore.KEY_CUSTOM_GROQ_API)
            .ifBlank { prefs[Keys.LEGACY_CUSTOM_GROQ_API_KEY].orEmpty() }

        val isGuest = prefs[Keys.IS_GUEST_MODE] ?: true
        val provider = if (isGuest) {
            AuthProviderType.GUEST
        } else {
            AuthProviderType.fromName(prefs[Keys.AUTH_PROVIDER]).takeIf { it != AuthProviderType.GUEST }
                ?: AuthProviderType.EMAIL
        }

        UserPreferences(
            themeMode = theme,
            language = appLang,
            responseStyle = ResponseStyle.fromName(prefs[Keys.RESPONSE_STYLE]),
            persona = AiPersona.fromName(prefs[Keys.AI_PERSONA]),
            customInstructions = prefs[Keys.CUSTOM_INSTRUCTIONS].orEmpty(),
            markdownEnabled = prefs[Keys.MARKDOWN_ENABLED] ?: true,
            showTimestamps = prefs[Keys.SHOW_TIMESTAMPS] ?: true,
            sendOnEnter = prefs[Keys.SEND_ON_ENTER] ?: true,
            customGeminiApiKey = encryptedGemini,
            customGroqApiKey = encryptedGroq,
            voiceInputLanguage = voiceLang,
            ttsVoicePreset = TtsVoicePreset.fromName(prefs[Keys.TTS_VOICE_PRESET]),
            ttsSpeechRate = (prefs[Keys.TTS_SPEECH_RATE] ?: 1.0f).coerceIn(0.5f, 2.0f),
            autoSpeakResponses = prefs[Keys.AUTO_SPEAK_RESPONSES] ?: false,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: false,
            isGuestMode = isGuest,
            profileName = prefs[Keys.PROFILE_NAME]?.takeIf { it.isNotBlank() } ?: "Guest Explorer",
            profileEmail = prefs[Keys.PROFILE_EMAIL].orEmpty(),
            profileBio = prefs[Keys.PROFILE_BIO].orEmpty(),
            webSearchDefaultEnabled = prefs[Keys.WEB_SEARCH_DEFAULT] ?: false,
            authProvider = provider,
            reminderNotificationsEnabled = prefs[Keys.REMINDER_NOTIFICATIONS_ENABLED] ?: true,
            aiUpdateNotificationsEnabled = prefs[Keys.AI_UPDATE_NOTIFICATIONS_ENABLED] ?: true,
            notificationSummaryEnabled = prefs[Keys.NOTIFICATION_SUMMARY_ENABLED] ?: false,
            analyticsEnabled = prefs[Keys.ANALYTICS_ENABLED] ?: true,
            lastSyncedAt = prefs[Keys.LAST_SYNCED_AT] ?: 0L,
            memoryRequireApproval = prefs[Keys.MEMORY_REQUIRE_APPROVAL] ?: true,
            memoryCrossChatContextEnabled = prefs[Keys.MEMORY_CROSS_CHAT_CONTEXT] ?: true,
            memoryEncryptAtRest = prefs[Keys.MEMORY_ENCRYPT_AT_REST] ?: true,
            selectedTtsVoiceName = prefs[Keys.SELECTED_TTS_VOICE_NAME].orEmpty(),
            continuousVoiceConversation = prefs[Keys.CONTINUOUS_VOICE_CONVERSATION] ?: true,
            vadEnabled = prefs[Keys.VAD_ENABLED] ?: true,
            vadBargeInEnabled = prefs[Keys.VAD_BARGE_IN_ENABLED] ?: true,
            vadSensitivity = (prefs[Keys.VAD_SENSITIVITY] ?: 0.55f).coerceIn(0.2f, 0.9f),
            streamingVoicePlaybackEnabled = prefs[Keys.STREAMING_VOICE_PLAYBACK_ENABLED] ?: true,
            textScaleFactor = (prefs[Keys.ACCESSIBILITY_TEXT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.50f),
            highContrastEnabled = prefs[Keys.ACCESSIBILITY_HIGH_CONTRAST] ?: false,
            reducedMotionEnabled = prefs[Keys.ACCESSIBILITY_REDUCED_MOTION] ?: false
        )
    }

    val dailyUsageFlow: Flow<DailyUsageSnapshot> = rawDataFlow.map { prefs ->
        val today = currentDateKey()
        val storedDate = prefs[Keys.DAILY_USAGE_DATE_KEY].orEmpty()
        val usedToday = if (storedDate == today) (prefs[Keys.DAILY_USAGE_COUNT] ?: 0) else 0
        val isGuest = prefs[Keys.IS_GUEST_MODE] ?: true
        val limit = if (isGuest) GUEST_DAILY_MESSAGE_LIMIT else SIGNED_IN_DAILY_MESSAGE_LIMIT
        DailyUsageSnapshot(
            dateKey = today,
            messagesUsedToday = usedToday,
            dailyLimit = limit,
            totalMessagesAllTime = prefs[Keys.TOTAL_MESSAGES_COUNT] ?: 0,
            isGuestTier = isGuest
        )
    }

    val intelligentNotificationPrefsFlow: Flow<IntelligentNotificationPreferences> = rawDataFlow.map { prefs ->
        IntelligentNotificationPreferences(
            masterOptInEnabled = prefs[Keys.NOTIF_MASTER_OPT_IN] ?: false,
            remindersEnabled = prefs[Keys.NOTIF_REMINDERS_OPT_IN] ?: false,
            studySchedulesEnabled = prefs[Keys.NOTIF_STUDY_SCHEDULES_OPT_IN] ?: false,
            taskDeadlinesEnabled = prefs[Keys.NOTIF_TASK_DEADLINES_OPT_IN] ?: false,
            researchUpdatesEnabled = prefs[Keys.NOTIF_RESEARCH_UPDATES_OPT_IN] ?: false,
            customAiNotificationsEnabled = prefs[Keys.NOTIF_CUSTOM_AI_OPT_IN] ?: false,
            quietHoursEnabled = prefs[Keys.NOTIF_QUIET_HOURS_ENABLED] ?: false,
            quietHoursStartHour = (prefs[Keys.NOTIF_QUIET_START_HOUR] ?: 22).coerceIn(0, 23),
            quietHoursStartMinute = (prefs[Keys.NOTIF_QUIET_START_MINUTE] ?: 0).coerceIn(0, 59),
            quietHoursEndHour = (prefs[Keys.NOTIF_QUIET_END_HOUR] ?: 7).coerceIn(0, 23),
            quietHoursEndMinute = (prefs[Keys.NOTIF_QUIET_END_MINUTE] ?: 0).coerceIn(0, 59),
            quietHoursBehavior = QuietHoursBehavior.fromName(prefs[Keys.NOTIF_QUIET_BEHAVIOR])
        )
    }

    suspend fun getIntelligentNotificationPrefsOnce(): IntelligentNotificationPreferences =
        intelligentNotificationPrefsFlow.first()

    /**
     * Migrates any pre-Phase-9 plain-text API keys out of DataStore into the
     * Android Keystore AES-256-GCM encrypted vault, then wipes the plain-text keys.
     */
    suspend fun migrateLegacyPlaintextSecretsIfNeeded() {
        context.pikaaDataStore.edit { prefs ->
            val legacyGemini = prefs[Keys.LEGACY_CUSTOM_GEMINI_API_KEY]
            if (!legacyGemini.isNullOrBlank()) {
                if (secretStore.getSecret(EncryptedSecretStore.KEY_CUSTOM_GEMINI_API).isBlank()) {
                    secretStore.putSecret(EncryptedSecretStore.KEY_CUSTOM_GEMINI_API, legacyGemini.trim())
                }
                prefs.remove(Keys.LEGACY_CUSTOM_GEMINI_API_KEY)
            }
            val legacyGroq = prefs[Keys.LEGACY_CUSTOM_GROQ_API_KEY]
            if (!legacyGroq.isNullOrBlank()) {
                if (secretStore.getSecret(EncryptedSecretStore.KEY_CUSTOM_GROQ_API).isBlank()) {
                    secretStore.putSecret(EncryptedSecretStore.KEY_CUSTOM_GROQ_API, legacyGroq.trim())
                }
                prefs.remove(Keys.LEGACY_CUSTOM_GROQ_API_KEY)
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_CODE] = language.code
            prefs[Keys.VOICE_INPUT_LANGUAGE] = VoiceInputLanguage.fromAppLanguage(language).localeTag
        }
    }

    suspend fun setResponseStyle(style: ResponseStyle) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.RESPONSE_STYLE] = style.name
        }
    }

    suspend fun setPersona(persona: AiPersona) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.AI_PERSONA] = persona.name
        }
    }

    suspend fun setCustomInstructions(instructions: String) {
        val sanitized = instructions.trim().take(600)
        context.pikaaDataStore.edit { prefs ->
            if (sanitized.isEmpty()) {
                prefs.remove(Keys.CUSTOM_INSTRUCTIONS)
            } else {
                prefs[Keys.CUSTOM_INSTRUCTIONS] = sanitized
            }
        }
    }

    suspend fun setMarkdownEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.MARKDOWN_ENABLED] = enabled
        }
    }

    suspend fun setShowTimestamps(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.SHOW_TIMESTAMPS] = enabled
        }
    }

    suspend fun setSendOnEnter(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.SEND_ON_ENTER] = enabled
        }
    }

    suspend fun setVoiceInputLanguage(language: VoiceInputLanguage) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.VOICE_INPUT_LANGUAGE] = language.localeTag
        }
    }

    suspend fun setTtsVoicePreset(preset: TtsVoicePreset) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.TTS_VOICE_PRESET] = preset.name
        }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.TTS_SPEECH_RATE] = rate.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun setAutoSpeakResponses(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.AUTO_SPEAK_RESPONSES] = enabled
        }
    }

    suspend fun setSelectedTtsVoiceName(voiceName: String) {
        context.pikaaDataStore.edit { prefs ->
            val sanitized = voiceName.trim()
            if (sanitized.isEmpty()) {
                prefs.remove(Keys.SELECTED_TTS_VOICE_NAME)
            } else {
                prefs[Keys.SELECTED_TTS_VOICE_NAME] = sanitized
            }
        }
    }

    suspend fun setContinuousVoiceConversation(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.CONTINUOUS_VOICE_CONVERSATION] = enabled
        }
    }

    suspend fun setVadEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.VAD_ENABLED] = enabled
        }
    }

    suspend fun setVadBargeInEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.VAD_BARGE_IN_ENABLED] = enabled
        }
    }

    suspend fun setVadSensitivity(sensitivity: Float) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.VAD_SENSITIVITY] = sensitivity.coerceIn(0.2f, 0.9f)
        }
    }

    suspend fun setStreamingVoicePlaybackEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.STREAMING_VOICE_PLAYBACK_ENABLED] = enabled
        }
    }

    suspend fun getCustomGeminiApiKey(): String {
        migrateLegacyPlaintextSecretsIfNeeded()
        return secretStore.getSecret(EncryptedSecretStore.KEY_CUSTOM_GEMINI_API).trim()
    }

    suspend fun setCustomGeminiApiKey(apiKey: String) {
        val sanitized = apiKey.trim()
        secretStore.putSecret(EncryptedSecretStore.KEY_CUSTOM_GEMINI_API, sanitized.ifEmpty { null })
        context.pikaaDataStore.edit { prefs ->
            prefs.remove(Keys.LEGACY_CUSTOM_GEMINI_API_KEY)
        }
    }

    suspend fun getCustomGroqApiKey(): String {
        migrateLegacyPlaintextSecretsIfNeeded()
        return secretStore.getSecret(EncryptedSecretStore.KEY_CUSTOM_GROQ_API).trim()
    }

    suspend fun setCustomGroqApiKey(apiKey: String) {
        val sanitized = apiKey.trim()
        secretStore.putSecret(EncryptedSecretStore.KEY_CUSTOM_GROQ_API, sanitized.ifEmpty { null })
        context.pikaaDataStore.edit { prefs ->
            prefs.remove(Keys.LEGACY_CUSTOM_GROQ_API_KEY)
        }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.MEMORY_ENABLED] = enabled
        }
    }

    suspend fun setMemoryRequireApproval(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.MEMORY_REQUIRE_APPROVAL] = enabled
        }
    }

    suspend fun setMemoryCrossChatContextEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.MEMORY_CROSS_CHAT_CONTEXT] = enabled
        }
    }

    suspend fun setMemoryEncryptAtRest(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.MEMORY_ENCRYPT_AT_REST] = enabled
        }
    }

    suspend fun setWebSearchDefaultEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.WEB_SEARCH_DEFAULT] = enabled
        }
    }

    suspend fun setReminderNotificationsEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.REMINDER_NOTIFICATIONS_ENABLED] = enabled
            prefs[Keys.NOTIF_REMINDERS_OPT_IN] = enabled
            if (enabled) {
                prefs[Keys.NOTIF_MASTER_OPT_IN] = true
            }
        }
    }

    suspend fun isReminderNotificationsEnabled(): Boolean {
        val prefs = rawDataFlow.first()
        val explicitOptIn = prefs[Keys.NOTIF_MASTER_OPT_IN]
        return if (explicitOptIn != null) {
            explicitOptIn && (prefs[Keys.NOTIF_REMINDERS_OPT_IN] ?: false)
        } else {
            prefs[Keys.REMINDER_NOTIFICATIONS_ENABLED] ?: false
        }
    }

    suspend fun setAiUpdateNotificationsEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.AI_UPDATE_NOTIFICATIONS_ENABLED] = enabled
            prefs[Keys.NOTIF_CUSTOM_AI_OPT_IN] = enabled
            if (enabled) {
                prefs[Keys.NOTIF_MASTER_OPT_IN] = true
            }
        }
    }

    suspend fun setIntelligentNotificationsMasterOptIn(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.NOTIF_MASTER_OPT_IN] = enabled
            if (!enabled) {
                prefs[Keys.REMINDER_NOTIFICATIONS_ENABLED] = false
                prefs[Keys.AI_UPDATE_NOTIFICATIONS_ENABLED] = false
            }
        }
    }

    suspend fun setNotificationCategoryOptIn(
        category: IntelligentNotificationCategory,
        enabled: Boolean
    ) {
        context.pikaaDataStore.edit { prefs ->
            when (category) {
                IntelligentNotificationCategory.REMINDER -> {
                    prefs[Keys.NOTIF_REMINDERS_OPT_IN] = enabled
                    prefs[Keys.REMINDER_NOTIFICATIONS_ENABLED] = enabled
                }
                IntelligentNotificationCategory.STUDY_SCHEDULE -> {
                    prefs[Keys.NOTIF_STUDY_SCHEDULES_OPT_IN] = enabled
                }
                IntelligentNotificationCategory.TASK_DEADLINE -> {
                    prefs[Keys.NOTIF_TASK_DEADLINES_OPT_IN] = enabled
                }
                IntelligentNotificationCategory.RESEARCH_UPDATE -> {
                    prefs[Keys.NOTIF_RESEARCH_UPDATES_OPT_IN] = enabled
                }
                IntelligentNotificationCategory.CUSTOM_AI -> {
                    prefs[Keys.NOTIF_CUSTOM_AI_OPT_IN] = enabled
                    prefs[Keys.AI_UPDATE_NOTIFICATIONS_ENABLED] = enabled
                }
            }
            if (enabled) {
                prefs[Keys.NOTIF_MASTER_OPT_IN] = true
            }
        }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.NOTIF_QUIET_HOURS_ENABLED] = enabled
        }
    }

    suspend fun setQuietHoursWindow(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.NOTIF_QUIET_START_HOUR] = startHour.coerceIn(0, 23)
            prefs[Keys.NOTIF_QUIET_START_MINUTE] = startMinute.coerceIn(0, 59)
            prefs[Keys.NOTIF_QUIET_END_HOUR] = endHour.coerceIn(0, 23)
            prefs[Keys.NOTIF_QUIET_END_MINUTE] = endMinute.coerceIn(0, 59)
        }
    }

    suspend fun setQuietHoursBehavior(behavior: QuietHoursBehavior) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.NOTIF_QUIET_BEHAVIOR] = behavior.name
        }
    }

    suspend fun setNotificationSummaryEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_SUMMARY_ENABLED] = enabled
        }
    }

    suspend fun setAnalyticsEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.ANALYTICS_ENABLED] = enabled
        }
    }

    suspend fun isAnalyticsEnabled(): Boolean =
        rawDataFlow.first()[Keys.ANALYTICS_ENABLED] ?: true

    suspend fun setLastSyncedAt(timestampMillis: Long) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNCED_AT] = timestampMillis
        }
    }

    suspend fun recordDailyMessageUsage() {
        val today = currentDateKey()
        context.pikaaDataStore.edit { prefs ->
            val storedDate = prefs[Keys.DAILY_USAGE_DATE_KEY].orEmpty()
            val nextDaily = if (storedDate == today) {
                (prefs[Keys.DAILY_USAGE_COUNT] ?: 0) + 1
            } else {
                1
            }
            prefs[Keys.DAILY_USAGE_DATE_KEY] = today
            prefs[Keys.DAILY_USAGE_COUNT] = nextDaily
            prefs[Keys.TOTAL_MESSAGES_COUNT] = (prefs[Keys.TOTAL_MESSAGES_COUNT] ?: 0) + 1
        }
    }

    suspend fun getAuthUid(): String =
        rawDataFlow.first()[Keys.AUTH_UID].orEmpty().ifBlank { "guest_local" }

    suspend fun updateAuthSessionProfile(
        uid: String,
        provider: AuthProviderType,
        isGuestMode: Boolean,
        name: String,
        email: String
    ) {
        val cleanName = name.trim().take(48).ifBlank { if (isGuestMode) "Guest Explorer" else "Novexa User" }
        val cleanEmail = email.trim().take(80)
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.AUTH_UID] = uid.ifBlank { "guest_local" }
            prefs[Keys.AUTH_PROVIDER] = provider.name
            prefs[Keys.IS_GUEST_MODE] = isGuestMode
            prefs[Keys.PROFILE_NAME] = cleanName
            if (cleanEmail.isEmpty()) prefs.remove(Keys.PROFILE_EMAIL) else prefs[Keys.PROFILE_EMAIL] = cleanEmail
        }
    }

    suspend fun updateUserProfile(
        isGuestMode: Boolean,
        name: String,
        email: String,
        bio: String
    ) {
        val cleanName = name.trim().take(48).ifBlank { if (isGuestMode) "Guest Explorer" else "Novexa User" }
        val cleanEmail = email.trim().take(80)
        val cleanBio = bio.trim().take(240)
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.IS_GUEST_MODE] = isGuestMode
            if (isGuestMode) {
                prefs[Keys.AUTH_PROVIDER] = AuthProviderType.GUEST.name
            }
            prefs[Keys.PROFILE_NAME] = cleanName
            if (cleanEmail.isEmpty()) prefs.remove(Keys.PROFILE_EMAIL) else prefs[Keys.PROFILE_EMAIL] = cleanEmail
            if (cleanBio.isEmpty()) prefs.remove(Keys.PROFILE_BIO) else prefs[Keys.PROFILE_BIO] = cleanBio
        }
    }

    suspend fun setTextScaleFactor(scale: Float) {
        val clamped = scale.coerceIn(0.85f, 1.50f)
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.ACCESSIBILITY_TEXT_SCALE] = clamped
        }
    }

    suspend fun setHighContrastEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.ACCESSIBILITY_HIGH_CONTRAST] = enabled
        }
    }

    suspend fun setReducedMotionEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.ACCESSIBILITY_REDUCED_MOTION] = enabled
        }
    }

    /**
     * Exports all user-controlled non-secret preferences for backup.
     * Strictly excludes API keys, auth tokens, account UIDs, and credentials.
     */
    suspend fun exportBackupSettings(): BackupSettingsPayload {
        val prefs = preferencesFlow.first()
        val notif = intelligentNotificationPrefsFlow.first()
        return BackupSettingsPayload(
            themeMode = prefs.themeMode.name,
            languageCode = prefs.language.code,
            responseStyle = prefs.responseStyle.name,
            persona = prefs.persona.name,
            customInstructions = prefs.customInstructions,
            markdownEnabled = prefs.markdownEnabled,
            showTimestamps = prefs.showTimestamps,
            sendOnEnter = prefs.sendOnEnter,
            voiceInputLanguageTag = prefs.voiceInputLanguage.localeTag,
            ttsVoicePreset = prefs.ttsVoicePreset.name,
            ttsSpeechRate = prefs.ttsSpeechRate,
            autoSpeakResponses = prefs.autoSpeakResponses,
            selectedTtsVoiceName = prefs.selectedTtsVoiceName,
            continuousVoiceConversation = prefs.continuousVoiceConversation,
            vadEnabled = prefs.vadEnabled,
            vadBargeInEnabled = prefs.vadBargeInEnabled,
            vadSensitivity = prefs.vadSensitivity,
            streamingVoicePlaybackEnabled = prefs.streamingVoicePlaybackEnabled,
            memoryEnabled = prefs.memoryEnabled,
            memoryRequireApproval = prefs.memoryRequireApproval,
            memoryCrossChatContextEnabled = prefs.memoryCrossChatContextEnabled,
            memoryEncryptAtRest = prefs.memoryEncryptAtRest,
            webSearchDefaultEnabled = prefs.webSearchDefaultEnabled,
            profileName = prefs.profileName,
            profileBio = prefs.profileBio,
            analyticsEnabled = prefs.analyticsEnabled,
            notifMasterOptIn = notif.masterOptInEnabled,
            notifRemindersOptIn = notif.remindersEnabled,
            notifStudySchedulesOptIn = notif.studySchedulesEnabled,
            notifTaskDeadlinesOptIn = notif.taskDeadlinesEnabled,
            notifResearchUpdatesOptIn = notif.researchUpdatesEnabled,
            notifCustomAiOptIn = notif.customAiNotificationsEnabled,
            notifQuietHoursEnabled = notif.quietHoursEnabled,
            notifQuietStartHour = notif.quietHoursStartHour,
            notifQuietStartMinute = notif.quietHoursStartMinute,
            notifQuietEndHour = notif.quietHoursEndHour,
            notifQuietEndMinute = notif.quietHoursEndMinute,
            notifQuietBehavior = notif.quietHoursBehavior.name,
            textScaleFactor = prefs.textScaleFactor,
            highContrastEnabled = prefs.highContrastEnabled,
            reducedMotionEnabled = prefs.reducedMotionEnabled
        )
    }

    /**
     * Atomically applies validated non-secret preferences from a backup archive.
     * Never modifies API keys, encrypted secrets, or active auth session credentials.
     */
    suspend fun restoreBackupSettings(payload: BackupSettingsPayload) {
        val validTheme = if (payload.themeMode == ThemeMode.LIGHT.name) ThemeMode.LIGHT else ThemeMode.DARK
        val validLang = AppLanguage.fromCode(payload.languageCode)
        val validStyle = ResponseStyle.fromName(payload.responseStyle)
        val validPersona = AiPersona.fromName(payload.persona)
        val validVoiceLang = VoiceInputLanguage.fromTag(payload.voiceInputLanguageTag)
        val validTtsPreset = TtsVoicePreset.fromName(payload.ttsVoicePreset)
        val validQuietBehavior = QuietHoursBehavior.fromName(payload.notifQuietBehavior)
        val cleanInstructions = payload.customInstructions.trim().take(600)
        val cleanTtsVoice = payload.selectedTtsVoiceName.trim().take(120)
        val cleanName = payload.profileName.trim().take(48)
        val cleanBio = payload.profileBio.trim().take(240)

        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = validTheme.name
            prefs[Keys.LANGUAGE_CODE] = validLang.code
            prefs[Keys.RESPONSE_STYLE] = validStyle.name
            prefs[Keys.AI_PERSONA] = validPersona.name
            if (cleanInstructions.isEmpty()) {
                prefs.remove(Keys.CUSTOM_INSTRUCTIONS)
            } else {
                prefs[Keys.CUSTOM_INSTRUCTIONS] = cleanInstructions
            }
            prefs[Keys.MARKDOWN_ENABLED] = payload.markdownEnabled
            prefs[Keys.SHOW_TIMESTAMPS] = payload.showTimestamps
            prefs[Keys.SEND_ON_ENTER] = payload.sendOnEnter
            prefs[Keys.VOICE_INPUT_LANGUAGE] = validVoiceLang.localeTag
            prefs[Keys.TTS_VOICE_PRESET] = validTtsPreset.name
            prefs[Keys.TTS_SPEECH_RATE] = payload.ttsSpeechRate.coerceIn(0.5f, 2.0f)
            prefs[Keys.AUTO_SPEAK_RESPONSES] = payload.autoSpeakResponses
            if (cleanTtsVoice.isEmpty()) {
                prefs.remove(Keys.SELECTED_TTS_VOICE_NAME)
            } else {
                prefs[Keys.SELECTED_TTS_VOICE_NAME] = cleanTtsVoice
            }
            prefs[Keys.CONTINUOUS_VOICE_CONVERSATION] = payload.continuousVoiceConversation
            prefs[Keys.VAD_ENABLED] = payload.vadEnabled
            prefs[Keys.VAD_BARGE_IN_ENABLED] = payload.vadBargeInEnabled
            prefs[Keys.VAD_SENSITIVITY] = payload.vadSensitivity.coerceIn(0.2f, 0.9f)
            prefs[Keys.STREAMING_VOICE_PLAYBACK_ENABLED] = payload.streamingVoicePlaybackEnabled
            prefs[Keys.MEMORY_ENABLED] = payload.memoryEnabled
            prefs[Keys.MEMORY_REQUIRE_APPROVAL] = payload.memoryRequireApproval
            prefs[Keys.MEMORY_CROSS_CHAT_CONTEXT] = payload.memoryCrossChatContextEnabled
            prefs[Keys.MEMORY_ENCRYPT_AT_REST] = payload.memoryEncryptAtRest
            prefs[Keys.WEB_SEARCH_DEFAULT] = payload.webSearchDefaultEnabled
            if (cleanName.isNotEmpty()) {
                prefs[Keys.PROFILE_NAME] = cleanName
            }
            if (cleanBio.isEmpty()) {
                prefs.remove(Keys.PROFILE_BIO)
            } else {
                prefs[Keys.PROFILE_BIO] = cleanBio
            }
            prefs[Keys.ANALYTICS_ENABLED] = payload.analyticsEnabled
            prefs[Keys.NOTIF_MASTER_OPT_IN] = payload.notifMasterOptIn
            prefs[Keys.NOTIF_REMINDERS_OPT_IN] = payload.notifRemindersOptIn
            prefs[Keys.REMINDER_NOTIFICATIONS_ENABLED] = payload.notifMasterOptIn && payload.notifRemindersOptIn
            prefs[Keys.NOTIF_STUDY_SCHEDULES_OPT_IN] = payload.notifStudySchedulesOptIn
            prefs[Keys.NOTIF_TASK_DEADLINES_OPT_IN] = payload.notifTaskDeadlinesOptIn
            prefs[Keys.NOTIF_RESEARCH_UPDATES_OPT_IN] = payload.notifResearchUpdatesOptIn
            prefs[Keys.NOTIF_CUSTOM_AI_OPT_IN] = payload.notifCustomAiOptIn
            prefs[Keys.AI_UPDATE_NOTIFICATIONS_ENABLED] = payload.notifMasterOptIn && payload.notifCustomAiOptIn
            prefs[Keys.NOTIF_QUIET_HOURS_ENABLED] = payload.notifQuietHoursEnabled
            prefs[Keys.NOTIF_QUIET_START_HOUR] = payload.notifQuietStartHour.coerceIn(0, 23)
            prefs[Keys.NOTIF_QUIET_START_MINUTE] = payload.notifQuietStartMinute.coerceIn(0, 59)
            prefs[Keys.NOTIF_QUIET_END_HOUR] = payload.notifQuietEndHour.coerceIn(0, 23)
            prefs[Keys.NOTIF_QUIET_END_MINUTE] = payload.notifQuietEndMinute.coerceIn(0, 59)
            prefs[Keys.NOTIF_QUIET_BEHAVIOR] = validQuietBehavior.name
            prefs[Keys.ACCESSIBILITY_TEXT_SCALE] = payload.textScaleFactor.coerceIn(0.85f, 1.50f)
            prefs[Keys.ACCESSIBILITY_HIGH_CONTRAST] = payload.highContrastEnabled
            prefs[Keys.ACCESSIBILITY_REDUCED_MOTION] = payload.reducedMotionEnabled
        }
    }

    suspend fun resetAllPreferences() {
        secretStore.clearAllSecrets()
        context.pikaaDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun currentDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    companion object {
        const val GUEST_DAILY_MESSAGE_LIMIT = 50
        const val SIGNED_IN_DAILY_MESSAGE_LIMIT = 150
    }
}
