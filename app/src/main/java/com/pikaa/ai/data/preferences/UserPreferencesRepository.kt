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
import com.pikaa.ai.domain.model.DailyUsageSnapshot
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
            streamingVoicePlaybackEnabled = prefs[Keys.STREAMING_VOICE_PLAYBACK_ENABLED] ?: true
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
        }
    }

    suspend fun isReminderNotificationsEnabled(): Boolean =
        rawDataFlow.first()[Keys.REMINDER_NOTIFICATIONS_ENABLED] ?: true

    suspend fun setAiUpdateNotificationsEnabled(enabled: Boolean) {
        context.pikaaDataStore.edit { prefs ->
            prefs[Keys.AI_UPDATE_NOTIFICATIONS_ENABLED] = enabled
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
        val cleanName = name.trim().take(48).ifBlank { if (isGuestMode) "Guest Explorer" else "Pikaa User" }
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
        val cleanName = name.trim().take(48).ifBlank { if (isGuestMode) "Guest Explorer" else "Pikaa User" }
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
