package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

data class WorldLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val flag: String,
    val defaultGreeting: String,
    val ttsLocaleTag: String
)

sealed class AdminAuthResult {
    object Success : AdminAuthResult()
    data class LockedOut(val remainingSeconds: Int) : AdminAuthResult()
    data class Failed(val attemptsRemaining: Int) : AdminAuthResult()
    object SetupRequired : AdminAuthResult()
}

class SecurePreferences(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    // User Authentication & Profile
    var isUserLoggedIn: Boolean
        get() = prefs.getBoolean(KEY_IS_LOGGED_IN, false) // Requires sign-in if logged out
        set(value) = prefs.edit().putBoolean(KEY_IS_LOGGED_IN, value).apply()

    // First-launch Welcome screen completion (prevents repeated "Continue" prompts)
    var hasSeenWelcome: Boolean
        get() = prefs.getBoolean(KEY_HAS_SEEN_WELCOME, false)
        set(value) = prefs.edit().putBoolean(KEY_HAS_SEEN_WELCOME, value).apply()

    var rememberMe: Boolean
        get() = prefs.getBoolean(KEY_REMEMBER_ME, false)
        set(value) = prefs.edit().putBoolean(KEY_REMEMBER_ME, value).apply()

    var savedLoginIdentifier: String
        get() = prefs.getString(KEY_SAVED_LOGIN_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SAVED_LOGIN_ID, value.trim()).apply()

    var userFullName: String
        get() = prefs.getString(KEY_USER_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_NAME, value.trim()).apply()

    var userUsername: String
        get() = prefs.getString(KEY_USER_USERNAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_USERNAME, value.trim().lowercase()).apply()

    var userEmail: String
        get() = prefs.getString(KEY_USER_EMAIL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_EMAIL, value.trim()).apply()

    var userPhone: String
        get() = prefs.getString(KEY_USER_PHONE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_PHONE, value.trim()).apply()

    var userCountryCode: String
        get() = prefs.getString(KEY_USER_COUNTRY_CODE, "+1") ?: "+1"
        set(value) = prefs.edit().putString(KEY_USER_COUNTRY_CODE, value.trim()).apply()

    var userFirebaseUid: String
        get() = prefs.getString(KEY_USER_FIREBASE_UID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_FIREBASE_UID, value.trim()).apply()

    var userGender: String
        get() = prefs.getString(KEY_USER_GENDER, "") ?: ""
        set(value) {
            val clean = value.trim()
            prefs.edit().putString(KEY_USER_GENDER, clean).apply()
            // Automatically synchronize salutation based on gender selection
            when (clean.lowercase()) {
                "male" -> userSalutation = "Sir"
                "female" -> userSalutation = "Miss"
                "prefer not to say" -> userSalutation = ""
            }
        }

    var userAge: Int
        get() = prefs.getInt(KEY_USER_AGE, 0)
        set(value) = prefs.edit().putInt(KEY_USER_AGE, value).apply()

    var isProfileCompleted: Boolean
        get() = prefs.getBoolean(KEY_IS_PROFILE_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_PROFILE_COMPLETED, value).apply()

    var userSalutation: String
        get() {
            val saved = prefs.getString(KEY_USER_SALUTATION, null)
            if (saved != null) return saved
            return when (userGender.lowercase()) {
                "male" -> "Sir"
                "female" -> "Miss"
                "prefer not to say" -> ""
                else -> "Sir"
            }
        }
        set(value) = prefs.edit().putString(KEY_USER_SALUTATION, value.trim()).apply()

    var userMemberSince: String
        get() = prefs.getString(KEY_MEMBER_SINCE, "September 2024") ?: "September 2024"
        set(value) = prefs.edit().putString(KEY_MEMBER_SINCE, value).apply()

    var userAvatarUri: String?
        get() = prefs.getString(KEY_USER_AVATAR, null)
        set(value) = prefs.edit().putString(KEY_USER_AVATAR, value).apply()

    // Password Hash (SHA-256)
    var passwordHash: String
        get() = prefs.getString(KEY_PASSWORD_HASH, "") ?: ""
        private set(value) = prefs.edit().putString(KEY_PASSWORD_HASH, value).apply()

    // Password Recovery OTP
    private var resetOtpCode: String?
        get() = prefs.getString(KEY_RESET_OTP, null)
        set(value) = prefs.edit().putString(KEY_RESET_OTP, value).apply()

    private var resetOtpEmail: String?
        get() = prefs.getString(KEY_RESET_EMAIL, null)
        set(value) = prefs.edit().putString(KEY_RESET_EMAIL, value).apply()

    private fun getBuildConfigField(fieldName: String): String {
        // SECURITY MANDATE:
        // No real Groq API key, OpenAI API key, ElevenLabs secret, or private credentials
        // may be embedded or read from BuildConfig in the client APK.
        // All provider secrets are held exclusively on the secure backend gateway.
        return ""
    }

    // Primary Groq API Key
    var groqApiKey: String
        get() {
            val saved = prefs.getString(KEY_GROQ_API_KEY, "") ?: ""
            return saved.ifBlank { getBuildConfigField("GROQ_API_KEY") }
        }
        set(value) = prefs.edit().putString(KEY_GROQ_API_KEY, sanitizeKey(value)).apply()

    var isGroqEnabled: Boolean
        get() = prefs.getBoolean(KEY_GROQ_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_GROQ_ENABLED, value).apply()

    // Backup / Secondary Groq API Key
    var backupGroqApiKey: String
        get() = prefs.getString(KEY_BACKUP_GROQ_KEY, "") ?: ""
        set(value) = prefs.edit().putString(KEY_BACKUP_GROQ_KEY, sanitizeKey(value)).apply()

    // OpenAI API Key
    var openAiApiKey: String
        get() {
            val saved = prefs.getString(KEY_OPENAI_KEY, "") ?: ""
            return saved.ifBlank { getBuildConfigField("OPENAI_API_KEY") }
        }
        set(value) = prefs.edit().putString(KEY_OPENAI_KEY, sanitizeKey(value)).apply()

    var isOpenAiEnabled: Boolean
        get() = prefs.getBoolean(KEY_OPENAI_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_OPENAI_ENABLED, value).apply()

    // OpenRouter API Key
    var openRouterApiKey: String
        get() {
            val saved = prefs.getString(KEY_OPENROUTER_KEY, "") ?: ""
            return saved.ifBlank { getBuildConfigField("OPENROUTER_KEY") }
        }
        set(value) = prefs.edit().putString(KEY_OPENROUTER_KEY, sanitizeKey(value)).apply()

    var isOpenRouterEnabled: Boolean
        get() = prefs.getBoolean(KEY_OPENROUTER_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_OPENROUTER_ENABLED, value).apply()

    // Gemini API Key
    var geminiApiKey: String
        get() {
            val saved = prefs.getString(KEY_GEMINI_KEY, "") ?: ""
            return saved.ifBlank { getBuildConfigField("GEMINI_API_KEY") }
        }
        set(value) = prefs.edit().putString(KEY_GEMINI_KEY, sanitizeKey(value)).apply()

    var isGeminiEnabled: Boolean
        get() = prefs.getBoolean(KEY_GEMINI_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_GEMINI_ENABLED, value).apply()

    // Anthropic API Key
    var anthropicApiKey: String
        get() {
            val saved = prefs.getString(KEY_ANTHROPIC_KEY, "") ?: ""
            return saved.ifBlank { getBuildConfigField("ANTHROPIC_API_KEY") }
        }
        set(value) = prefs.edit().putString(KEY_ANTHROPIC_KEY, sanitizeKey(value)).apply()

    var isAnthropicEnabled: Boolean
        get() = prefs.getBoolean(KEY_ANTHROPIC_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ANTHROPIC_ENABLED, value).apply()

    // Custom API Key
    var customApiKey: String
        get() = prefs.getString(KEY_CUSTOM_KEY, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CUSTOM_KEY, sanitizeKey(value)).apply()

    var isCustomEnabled: Boolean
        get() = prefs.getBoolean(KEY_CUSTOM_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_CUSTOM_ENABLED, value).apply()

    // App Owner & Super Admin Configuration (Mr. Hossain)
    val adminName: String = "Mr. Hossain"
    val adminRole: String = "Owner / Super Admin"

    var adminPasscodeHash: String?
        get() = prefs.getString(KEY_ADMIN_PASSCODE_HASH, DEFAULT_ADMIN_HASH) ?: DEFAULT_ADMIN_HASH
        private set(value) = prefs.edit().putString(KEY_ADMIN_PASSCODE_HASH, value).apply()

    var adminFailedAttempts: Int
        get() = prefs.getInt(KEY_ADMIN_FAILED_ATTEMPTS, 0)
        private set(value) = prefs.edit().putInt(KEY_ADMIN_FAILED_ATTEMPTS, value).apply()

    var adminLockoutUntil: Long
        get() = prefs.getLong(KEY_ADMIN_LOCKOUT_UNTIL, 0L)
        private set(value) = prefs.edit().putLong(KEY_ADMIN_LOCKOUT_UNTIL, value).apply()

    val isAdminConfigured: Boolean
        get() = !adminPasscodeHash.isNullOrBlank()

    fun getAdminLockoutRemainingSeconds(): Int {
        val now = System.currentTimeMillis()
        val lockoutUntil = adminLockoutUntil
        return if (lockoutUntil > now) {
            (((lockoutUntil - now) / 1000) + 1).toInt()
        } else {
            0
        }
    }

    private fun hashAdminPasscode(passcode: String): String {
        val salt = "HANIYA_SUPER_ADMIN_HOSSAIN_SALT_2026_"
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest((salt + passcode).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun setAdminPasscode(passcode: String): Boolean {
        val clean = passcode.trim()
        if (clean.length < 4 || clean.equals("admin123", ignoreCase = true)) return false
        adminPasscodeHash = hashAdminPasscode(clean)
        adminFailedAttempts = 0
        adminLockoutUntil = 0L
        return true
    }

    fun verifyAdminPassword(input: String): AdminAuthResult {
        if (!isAdminConfigured) {
            return AdminAuthResult.SetupRequired
        }
        val remaining = getAdminLockoutRemainingSeconds()
        if (remaining > 0) {
            return AdminAuthResult.LockedOut(remaining)
        }

        val clean = input.trim()
        val storedHash = adminPasscodeHash
        val isCorrect = !storedHash.isNullOrBlank() && hashAdminPasscode(clean) == storedHash

        return if (isCorrect) {
            adminFailedAttempts = 0
            adminLockoutUntil = 0L
            AdminAuthResult.Success
        } else {
            val failed = adminFailedAttempts + 1
            adminFailedAttempts = failed
            if (failed >= 5) {
                adminLockoutUntil = System.currentTimeMillis() + 30_000L // 30 seconds lockout
                adminFailedAttempts = 0
                AdminAuthResult.LockedOut(30)
            } else {
                AdminAuthResult.Failed(5 - failed)
            }
        }
    }

    fun changeAdminPasscode(currentPasscode: String, newPasscode: String): Boolean {
        if (!isAdminConfigured) {
            return setAdminPasscode(newPasscode)
        }
        val currentHash = hashAdminPasscode(currentPasscode.trim())
        if (currentHash != adminPasscodeHash) {
            return false
        }
        return setAdminPasscode(newPasscode)
    }

    fun resetAdminAttempts() {
        adminFailedAttempts = 0
        adminLockoutUntil = 0L
    }

    // Server & Execution Parameters
    var requestTimeoutSeconds: Int
        get() = prefs.getInt(KEY_REQUEST_TIMEOUT, 25)
        set(value) = prefs.edit().putInt(KEY_REQUEST_TIMEOUT, value.coerceIn(5, 120)).apply()

    var maxContextTokens: Int
        get() = prefs.getInt(KEY_MAX_CONTEXT_TOKENS, 4096)
        set(value) = prefs.edit().putInt(KEY_MAX_CONTEXT_TOKENS, value.coerceIn(512, 32768)).apply()

    var aiTemperature: Float
        get() = prefs.getFloat(KEY_AI_TEMPERATURE, 0.7f)
        set(value) = prefs.edit().putFloat(KEY_AI_TEMPERATURE, value.coerceIn(0.0f, 2.0f)).apply()

    var isMaintenanceMode: Boolean
        get() = prefs.getBoolean(KEY_MAINTENANCE_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_MAINTENANCE_MODE, value).apply()

    var isDiagnosticLoggingEnabled: Boolean
        get() = prefs.getBoolean(KEY_DIAGNOSTIC_LOGS, false)
        set(value) = prefs.edit().putBoolean(KEY_DIAGNOSTIC_LOGS, value).apply()

    // ElevenLabs API Key & Voice Configuration
    var elevenLabsApiKey: String
        get() {
            val saved = prefs.getString(KEY_ELEVENLABS_API_KEY, "") ?: ""
            return saved.ifBlank { getBuildConfigField("ELEVENLABS_API_KEY") }
        }
        set(value) = prefs.edit().putString(KEY_ELEVENLABS_API_KEY, sanitizeKey(value)).apply()

    var isElevenLabsEnabled: Boolean
        get() = prefs.getBoolean(KEY_ELEVENLABS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ELEVENLABS_ENABLED, value).apply()

    var isVoiceOutputEnabled: Boolean
        get() = prefs.getBoolean("key_voice_output_enabled", true)
        set(value) = prefs.edit().putBoolean("key_voice_output_enabled", value).apply()

    // Active AI Provider: "groq", "openai", "openrouter"
    var activeProvider: String
        get() = prefs.getString(KEY_ACTIVE_PROVIDER, PROVIDER_GROQ) ?: PROVIDER_GROQ
        set(value) = prefs.edit().putString(KEY_ACTIVE_PROVIDER, value).apply()

    // Conversation Language
    var conversationLanguage: String
        get() = prefs.getString(KEY_CONVERSATION_LANGUAGE, LANG_BANGLISH) ?: LANG_BANGLISH
        set(value) = prefs.edit().putString(KEY_CONVERSATION_LANGUAGE, value).apply()

    // Chat Preferences
    var enterToSend: Boolean
        get() = prefs.getBoolean(KEY_ENTER_TO_SEND, false)
        set(value) = prefs.edit().putBoolean(KEY_ENTER_TO_SEND, value).apply()

    var autoScroll: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SCROLL, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SCROLL, value).apply()

    var showTimestamps: Boolean
        get() = prefs.getBoolean(KEY_SHOW_TIMESTAMPS, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_TIMESTAMPS, value).apply()

    var responseStyle: String
        get() = prefs.getString(KEY_RESPONSE_STYLE, "Balanced") ?: "Balanced"
        set(value) = prefs.edit().putString(KEY_RESPONSE_STYLE, value).apply()

    var glassEffectEnabled: Boolean
        get() = prefs.getBoolean(KEY_GLASS_EFFECT, true)
        set(value) = prefs.edit().putBoolean(KEY_GLASS_EFFECT, value).apply()

    var animationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_ANIMATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_ANIMATIONS, value).apply()

    // Web Search, Image Gen, Attachment & Notification Preferences
    var isWebSearchEnabled: Boolean
        get() = prefs.getBoolean("key_web_search_enabled", true)
        set(value) = prefs.edit().putBoolean("key_web_search_enabled", value).apply()

    var isImageGenEnabled: Boolean
        get() = prefs.getBoolean("key_image_gen_enabled", true)
        set(value) = prefs.edit().putBoolean("key_image_gen_enabled", value).apply()

    var imageGenStyle: String
        get() = prefs.getString("key_image_gen_style", "Photorealistic") ?: "Photorealistic"
        set(value) = prefs.edit().putString("key_image_gen_style", value).apply()

    var isFileAttachmentsEnabled: Boolean
        get() = prefs.getBoolean("key_file_attachments_enabled", true)
        set(value) = prefs.edit().putBoolean("key_file_attachments_enabled", value).apply()

    var isNotificationsEnabled: Boolean
        get() = prefs.getBoolean("key_notifications_enabled", true)
        set(value) = prefs.edit().putBoolean("key_notifications_enabled", value).apply()

    // Models
    var groqModel: String
        get() {
            val stored = prefs.getString(KEY_GROQ_MODEL, AiModelRegistry.DEFAULT_GROQ_MODEL) ?: AiModelRegistry.DEFAULT_GROQ_MODEL
            return AiModelRegistry.sanitizeModel(stored, PROVIDER_GROQ)
        }
        set(value) {
            val toSave = AiModelRegistry.sanitizeModel(value, PROVIDER_GROQ)
            prefs.edit().putString(KEY_GROQ_MODEL, toSave).apply()
        }

    var openAiModel: String
        get() = AiModelRegistry.sanitizeModel(prefs.getString(KEY_OPENAI_MODEL, AiModelRegistry.DEFAULT_OPENAI_MODEL) ?: AiModelRegistry.DEFAULT_OPENAI_MODEL, PROVIDER_OPENAI)
        set(value) = prefs.edit().putString(KEY_OPENAI_MODEL, AiModelRegistry.sanitizeModel(value, PROVIDER_OPENAI)).apply()

    var openRouterModel: String
        get() = AiModelRegistry.sanitizeModel(prefs.getString(KEY_OPENROUTER_MODEL, AiModelRegistry.DEFAULT_OPENROUTER_MODEL) ?: AiModelRegistry.DEFAULT_OPENROUTER_MODEL, PROVIDER_OPENROUTER)
        set(value) = prefs.edit().putString(KEY_OPENROUTER_MODEL, AiModelRegistry.sanitizeModel(value, PROVIDER_OPENROUTER)).apply()

    var openRouterVisionModel: String
        get() = sanitizeModel(prefs.getString(KEY_OPENROUTER_VISION_MODEL, DEFAULT_OPENROUTER_VISION_MODEL) ?: DEFAULT_OPENROUTER_VISION_MODEL)
        set(value) = prefs.edit().putString(KEY_OPENROUTER_VISION_MODEL, sanitizeModel(value)).apply()

    var elevenLabsVoiceId: String
        get() = prefs.getString(KEY_ELEVENLABS_VOICE_ID, DEFAULT_VOICE_ID) ?: DEFAULT_VOICE_ID
        set(value) = prefs.edit().putString(KEY_ELEVENLABS_VOICE_ID, sanitizeKey(value)).apply()

    var geminiModel: String
        get() = sanitizeModel(prefs.getString(KEY_GEMINI_MODEL, "gemini-1.5-flash") ?: "gemini-1.5-flash")
        set(value) = prefs.edit().putString(KEY_GEMINI_MODEL, sanitizeModel(value)).apply()

    var anthropicModel: String
        get() = sanitizeModel(prefs.getString(KEY_ANTHROPIC_MODEL, "claude-3-5-sonnet-20241022") ?: "claude-3-5-sonnet-20241022")
        set(value) = prefs.edit().putString(KEY_ANTHROPIC_MODEL, sanitizeModel(value)).apply()

    var customModel: String
        get() = sanitizeModel(prefs.getString(KEY_CUSTOM_MODEL, "") ?: "")
        set(value) = prefs.edit().putString(KEY_CUSTOM_MODEL, sanitizeModel(value)).apply()

    var customBaseUrl: String
        get() {
            val saved = prefs.getString(KEY_CUSTOM_BASE_URL, DEFAULT_SECURE_BACKEND_URL) ?: DEFAULT_SECURE_BACKEND_URL
            return if (saved.contains("api.haniya.ai") || saved.isBlank()) DEFAULT_SECURE_BACKEND_URL else saved
        }
        set(value) = prefs.edit().putString(KEY_CUSTOM_BASE_URL, value.trim()).apply()

    var backendBaseUrl: String
        get() {
            val saved = prefs.getString(KEY_BACKEND_BASE_URL, DEFAULT_SECURE_BACKEND_URL) ?: DEFAULT_SECURE_BACKEND_URL
            return if (saved.contains("api.haniya.ai") || saved.isBlank()) DEFAULT_SECURE_BACKEND_URL else saved
        }
        set(value) = prefs.edit().putString(KEY_BACKEND_BASE_URL, value.trim()).apply()

    var isAutoSpeakEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SPEAK, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SPEAK, value).apply()

    // App Theme: "light" (VDPAI Ice Light Default), "dark" (VDPAI Midnight Dark)
    var appTheme: String
        get() {
            if (!prefs.getBoolean("key_vdpai_light_theme_migrated_v1", false)) {
                prefs.edit()
                    .putString(KEY_APP_THEME, THEME_LIGHT)
                    .putBoolean("key_vdpai_light_theme_migrated_v1", true)
                    .apply()
                return THEME_LIGHT
            }
            val value = prefs.getString(KEY_APP_THEME, THEME_LIGHT) ?: THEME_LIGHT
            return if (value == THEME_DARK) THEME_DARK else THEME_LIGHT
        }
        set(value) {
            prefs.edit()
                .putString(KEY_APP_THEME, value)
                .putBoolean("key_vdpai_light_theme_migrated_v1", true)
                .apply()
        }

    fun getDisplayModelName(provider: String = activeProvider): String {
        return when (provider.lowercase()) {
            PROVIDER_OPENAI -> {
                val m = openAiModel
                if (m.contains("gpt-4o-mini", ignoreCase = true)) "GPT-4o Mini"
                else if (m.contains("gpt-4o", ignoreCase = true)) "GPT-4o"
                else m.ifBlank { "GPT-4o Mini" }
            }
            PROVIDER_GEMINI -> {
                val m = geminiModel
                if (m.contains("pro", ignoreCase = true)) "Gemini 1.5 Pro"
                else "Gemini 1.5 Flash"
            }
            PROVIDER_ANTHROPIC -> "Claude 3.5 Sonnet"
            PROVIDER_OPENROUTER -> {
                val m = openRouterModel
                if (m.contains("deepseek", ignoreCase = true)) "DeepSeek R1"
                else if (m.contains("llama", ignoreCase = true)) "Llama 3.3 70B"
                else m.ifBlank { "DeepSeek R1" }
            }
            PROVIDER_CUSTOM -> {
                customModel.ifBlank { "Custom Model" }
            }
            else -> {
                val m = groqModel
                when {
                    m == DEFAULT_GROQ_MODEL || m.contains("120b", ignoreCase = true) -> "GPT-OSS 120B"
                    m == FALLBACK_GROQ_MODEL || m.contains("20b", ignoreCase = true) -> "GPT-OSS 20B"
                    else -> AiModelRegistry.getDisplayName(m)
                }
            }
        }
    }

    // =========================================================================
    // DYNAMIC PROVIDER & MODEL CONFIGURATION ARCHITECTURE
    // =========================================================================
    fun getAllProviders(): List<AiProviderConfig> {
        return listOf(
            AiProviderConfig(
                id = PROVIDER_GROQ,
                name = "Groq LPU Engine",
                apiKey = groqApiKey,
                isEnabled = isGroqEnabled,
                baseUrl = DEFAULT_GROQ_BASE_URL,
                description = "Ultra-fast LPU inference for open source LLMs"
            ),
            AiProviderConfig(
                id = PROVIDER_OPENAI,
                name = "OpenAI",
                apiKey = openAiApiKey,
                isEnabled = isOpenAiEnabled,
                baseUrl = DEFAULT_OPENAI_BASE_URL,
                description = "Industry-standard models including GPT-4o & mini"
            ),
            AiProviderConfig(
                id = PROVIDER_GEMINI,
                name = "Google Gemini",
                apiKey = geminiApiKey,
                isEnabled = isGeminiEnabled,
                baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai/",
                description = "Google multimodal AI intelligence"
            ),
            AiProviderConfig(
                id = PROVIDER_ANTHROPIC,
                name = "Anthropic Claude",
                apiKey = anthropicApiKey,
                isEnabled = isAnthropicEnabled,
                baseUrl = "https://api.anthropic.com/v1/",
                description = "Advanced reasoning & technical analysis"
            ),
            AiProviderConfig(
                id = PROVIDER_OPENROUTER,
                name = "OpenRouter AI",
                apiKey = openRouterApiKey,
                isEnabled = isOpenRouterEnabled,
                baseUrl = DEFAULT_OPENROUTER_BASE_URL,
                description = "Unified gateway to 100+ AI models"
            ),
            AiProviderConfig(
                id = PROVIDER_ELEVENLABS,
                name = "ElevenLabs Voice AI",
                apiKey = elevenLabsApiKey,
                isEnabled = true,
                baseUrl = "https://api.elevenlabs.io/v1/",
                description = "Ultra-realistic neural Text-to-Speech synthesis"
            ),
            AiProviderConfig(
                id = PROVIDER_CUSTOM,
                name = "Custom Endpoint",
                apiKey = customApiKey,
                isEnabled = isCustomEnabled,
                baseUrl = customBaseUrl,
                description = "Self-hosted or custom OpenAI-compatible server"
            )
        )
    }

    fun updateProviderKey(providerId: String, apiKey: String, isEnabled: Boolean) {
        val cleanKey = sanitizeKey(apiKey)
        when (providerId) {
            PROVIDER_GROQ -> { groqApiKey = cleanKey; isGroqEnabled = isEnabled }
            PROVIDER_OPENAI -> { openAiApiKey = cleanKey; isOpenAiEnabled = isEnabled }
            PROVIDER_GEMINI -> { geminiApiKey = cleanKey; isGeminiEnabled = isEnabled }
            PROVIDER_ANTHROPIC -> { anthropicApiKey = cleanKey; isAnthropicEnabled = isEnabled }
            PROVIDER_OPENROUTER -> { openRouterApiKey = cleanKey; isOpenRouterEnabled = isEnabled }
            PROVIDER_ELEVENLABS -> {
                elevenLabsApiKey = cleanKey
                isElevenLabsEnabled = isEnabled
            }
            PROVIDER_CUSTOM -> { customApiKey = cleanKey; isCustomEnabled = isEnabled }
        }
    }

    fun setProviderEnabled(providerId: String, isEnabled: Boolean) {
        when (providerId) {
            PROVIDER_GROQ -> isGroqEnabled = isEnabled
            PROVIDER_OPENAI -> isOpenAiEnabled = isEnabled
            PROVIDER_GEMINI -> isGeminiEnabled = isEnabled
            PROVIDER_ANTHROPIC -> isAnthropicEnabled = isEnabled
            PROVIDER_OPENROUTER -> isOpenRouterEnabled = isEnabled
            PROVIDER_ELEVENLABS -> isElevenLabsEnabled = isEnabled
            PROVIDER_CUSTOM -> isCustomEnabled = isEnabled
        }
    }

    fun getConfiguredKeysCount(): Int {
        return listOf(
            groqApiKey,
            openAiApiKey,
            geminiApiKey,
            anthropicApiKey,
            openRouterApiKey,
            elevenLabsApiKey,
            customApiKey
        ).count { it.isNotBlank() }
    }

    fun getAllModels(): List<AiModelConfig> {
        val currentActive = activeProvider
        val currentActiveModel = getModelForProvider(currentActive)

        val defaultList = AiModelRegistry.getStandardCatalog(
            activeProvider = currentActive,
            activeModelId = currentActiveModel,
            isGroqEnabled = isGroqEnabled,
            isOpenAiEnabled = isOpenAiEnabled,
            isGeminiEnabled = isGeminiEnabled,
            isAnthropicEnabled = isAnthropicEnabled,
            isOpenRouterEnabled = isOpenRouterEnabled
        ).toMutableList()

        val customModelsJson = prefs.getString(KEY_CUSTOM_MODELS_JSON, "") ?: ""
        if (customModelsJson.isNotBlank()) {
            try {
                val array = org.json.JSONArray(customModelsJson)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val pId = obj.optString("providerId", PROVIDER_CUSTOM)
                    val mId = obj.optString("modelId", "")
                    if (mId.isNotBlank() && !AiModelRegistry.isDeprecated(mId)) {
                        defaultList.add(
                            AiModelConfig(
                                id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                                providerId = pId,
                                modelId = mId,
                                displayName = obj.optString("displayName", mId),
                                isEnabled = true,
                                isDefault = currentActive == pId && currentActiveModel == mId
                            )
                        )
                    }
                }
            } catch (_: Exception) {}
        }

        return defaultList
    }

    fun setActiveModelAndProvider(providerId: String, modelId: String) {
        activeProvider = providerId
        setModelForProvider(providerId, modelId)
    }

    fun addCustomModel(providerId: String, modelId: String, displayName: String) {
        val cleanModel = sanitizeModel(modelId)
        if (cleanModel.isBlank()) return
        val currentJson = prefs.getString(KEY_CUSTOM_MODELS_JSON, "[]") ?: "[]"
        try {
            val array = org.json.JSONArray(currentJson)
            val newObj = org.json.JSONObject().apply {
                put("providerId", providerId)
                put("modelId", cleanModel)
                put("displayName", displayName.ifBlank { cleanModel })
            }
            array.put(newObj)
            prefs.edit().putString(KEY_CUSTOM_MODELS_JSON, array.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getModelForProvider(provider: String = activeProvider, hasImage: Boolean = false): String {
        return when (provider.lowercase()) {
            PROVIDER_OPENAI -> {
                if (hasImage) "gpt-4o-mini" else AiModelRegistry.sanitizeModel(openAiModel, PROVIDER_OPENAI)
            }
            PROVIDER_GEMINI -> {
                AiModelRegistry.sanitizeModel(geminiModel, PROVIDER_GEMINI)
            }
            PROVIDER_ANTHROPIC -> {
                AiModelRegistry.sanitizeModel(anthropicModel, PROVIDER_ANTHROPIC)
            }
            PROVIDER_OPENROUTER -> {
                if (hasImage) openRouterVisionModel.ifBlank { DEFAULT_OPENROUTER_VISION_MODEL }
                else AiModelRegistry.sanitizeModel(openRouterModel, PROVIDER_OPENROUTER)
            }
            PROVIDER_CUSTOM -> {
                AiModelRegistry.sanitizeModel(customModel, PROVIDER_CUSTOM)
            }
            else -> {
                val clean = AiModelRegistry.sanitizeModel(groqModel, PROVIDER_GROQ)
                if (clean != groqModel) {
                    groqModel = clean
                }
                clean
            }
        }
    }

    fun setModelForProvider(provider: String, model: String) {
        val clean = sanitizeModel(model)
        when (provider.lowercase()) {
            PROVIDER_OPENAI -> openAiModel = clean
            PROVIDER_GEMINI -> geminiModel = clean
            PROVIDER_ANTHROPIC -> anthropicModel = clean
            PROVIDER_OPENROUTER -> openRouterModel = clean
            PROVIDER_CUSTOM -> customModel = clean
            else -> groqModel = clean
        }
    }

    // Authentication & Security Helpers
    fun hashPassword(password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(password.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(password: String): Boolean {
        return hashPassword(password) == passwordHash
    }

    fun updatePassword(newPassword: String): Boolean {
        if (newPassword.length < 6) return false
        passwordHash = hashPassword(newPassword)
        return true
    }

    fun loginWithCredentials(identifier: String, password: String, remember: Boolean = true): Boolean {
        val cleanId = identifier.trim().lowercase()
        val emailMatches = userEmail.lowercase() == cleanId
        val usernameMatches = userUsername.lowercase() == cleanId
        if ((emailMatches || usernameMatches) && verifyPassword(password)) {
            isUserLoggedIn = true
            rememberMe = remember
            if (remember) {
                savedLoginIdentifier = identifier.trim()
            }
            return true
        }
        return false
    }

    fun registerUser(fullName: String, username: String, email: String, password: String): Boolean {
        if (fullName.isBlank() || username.isBlank() || email.isBlank() || password.length < 6) {
            return false
        }
        userFullName = fullName.trim()
        userUsername = username.trim().lowercase()
        userEmail = email.trim()
        passwordHash = hashPassword(password)
        isUserLoggedIn = true
        return true
    }

    fun generateResetOtp(email: String): String {
        resetOtpEmail = email.trim().lowercase()
        // Generate reproducible or 6-digit OTP
        val otp = ((100000..999999).random()).toString()
        resetOtpCode = otp
        return otp
    }

    fun verifyResetOtp(email: String, otp: String): Boolean {
        val cleanEmail = email.trim().lowercase()
        val storedEmail = resetOtpEmail?.trim()?.lowercase() ?: userEmail.lowercase()
        val validOtp = resetOtpCode?.trim()
        return (cleanEmail == storedEmail) && (!validOtp.isNullOrBlank() && otp.trim() == validOtp)
    }

    fun resetPasswordWithOtp(email: String, otp: String, newPass: String): Boolean {
        if (!verifyResetOtp(email, otp)) return false
        if (newPass.length < 6) return false
        passwordHash = hashPassword(newPass)
        resetOtpCode = null
        resetOtpEmail = null
        return true
    }

    fun loginWithEmail(email: String): Boolean {
        userEmail = email.trim()
        isUserLoggedIn = true
        return true
    }

    fun loginWithPhone(phone: String): Boolean {
        userPhone = phone.trim()
        isUserLoggedIn = true
        return true
    }

    fun createAccount(name: String, email: String, phone: String, salutation: String = "Sir"): Boolean {
        userFullName = name.trim().ifBlank { "User" }
        userEmail = email.trim().ifBlank { "user@humeira.ai" }
        userPhone = phone.trim().ifBlank { "+880 1700-000000" }
        userSalutation = salutation.trim().ifBlank { "Sir" }
        isUserLoggedIn = true
        return true
    }

    fun updateProfile(name: String, username: String, email: String, phone: String, salutation: String) {
        userFullName = name.trim()
        userUsername = username.trim().lowercase()
        userEmail = email.trim()
        userPhone = phone.trim()
        userSalutation = salutation.trim()
    }

    fun logout() {
        isUserLoggedIn = false
        userFirebaseUid = ""
        if (!rememberMe) {
            savedLoginIdentifier = ""
        }
    }

    fun clearAllKeys() {
        prefs.edit()
            .remove(KEY_GROQ_API_KEY)
            .remove(KEY_BACKUP_GROQ_KEY)
            .remove(KEY_OPENAI_KEY)
            .remove(KEY_OPENROUTER_KEY)
            .remove(KEY_ELEVENLABS_API_KEY)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "humeira_secure_vault"
        private const val KEY_IS_LOGGED_IN = "vault_is_logged_in"
        private const val KEY_USER_NAME = "vault_user_name"
        private const val KEY_USER_USERNAME = "vault_user_username"
        private const val KEY_USER_EMAIL = "vault_user_email"
        private const val KEY_USER_PHONE = "vault_user_phone"
        private const val KEY_USER_COUNTRY_CODE = "vault_user_country_code"
        private const val KEY_USER_FIREBASE_UID = "vault_user_firebase_uid"
        private const val KEY_USER_GENDER = "vault_user_gender"
        private const val KEY_USER_AGE = "vault_user_age"
        private const val KEY_IS_PROFILE_COMPLETED = "vault_is_profile_completed"
        private const val KEY_USER_SALUTATION = "vault_user_salutation"
        private const val KEY_MEMBER_SINCE = "vault_member_since"
        private const val KEY_USER_AVATAR = "vault_user_avatar"
        private const val KEY_PASSWORD_HASH = "vault_password_hash"
        private const val KEY_RESET_OTP = "vault_reset_otp"
        private const val KEY_RESET_EMAIL = "vault_reset_email"
        private const val DEFAULT_ADMIN_HASH = "198d6eefa3d4a538d9641f5ceb3348a206a48256bb5f62444c481729a57a534a"
        private const val KEY_ADMIN_PASSCODE_HASH = "vault_admin_passcode_hash"
        private const val KEY_ADMIN_FAILED_ATTEMPTS = "vault_admin_failed_attempts"
        private const val KEY_ADMIN_LOCKOUT_UNTIL = "vault_admin_lockout_until"
        private const val KEY_REQUEST_TIMEOUT = "vault_request_timeout"
        private const val KEY_MAX_CONTEXT_TOKENS = "vault_max_context_tokens"
        private const val KEY_AI_TEMPERATURE = "vault_ai_temperature"
        private const val KEY_MAINTENANCE_MODE = "vault_maintenance_mode"
        private const val KEY_DIAGNOSTIC_LOGS = "vault_diagnostic_logs"

        private const val KEY_GROQ_API_KEY = "vault_groq_key"
        private const val KEY_GROQ_ENABLED = "vault_groq_enabled"
        private const val KEY_BACKUP_GROQ_KEY = "vault_backup_groq_key"
        private const val KEY_OPENAI_KEY = "vault_openai_key"
        private const val KEY_OPENAI_ENABLED = "vault_openai_enabled"
        private const val KEY_OPENROUTER_KEY = "vault_openrouter_key"
        private const val KEY_OPENROUTER_ENABLED = "vault_openrouter_enabled"
        private const val KEY_ELEVENLABS_API_KEY = "vault_eleven_key"
        private const val KEY_ELEVENLABS_ENABLED = "vault_eleven_enabled"
        private const val KEY_ACTIVE_PROVIDER = "vault_active_provider"
        private const val KEY_CONVERSATION_LANGUAGE = "vault_convo_lang"
        private const val KEY_GROQ_MODEL = "vault_groq_model"
        private const val KEY_OPENAI_MODEL = "vault_openai_model"
        private const val KEY_OPENROUTER_MODEL = "vault_openrouter_model"
        private const val KEY_OPENROUTER_VISION_MODEL = "vault_openrouter_vision_model"
        private const val KEY_ELEVENLABS_VOICE_ID = "vault_voice_id"
        private const val KEY_CUSTOM_BASE_URL = "vault_base_url"
        private const val KEY_AUTO_SPEAK = "vault_auto_speak"
        private const val KEY_APP_THEME = "vault_app_theme"
        private const val KEY_REMEMBER_ME = "vault_remember_me"
        private const val KEY_SAVED_LOGIN_ID = "vault_saved_login_id"

        private const val KEY_ENTER_TO_SEND = "vault_enter_to_send"
        private const val KEY_AUTO_SCROLL = "vault_auto_scroll"
        private const val KEY_SHOW_TIMESTAMPS = "vault_show_timestamps"
        private const val KEY_RESPONSE_STYLE = "vault_response_style"
        private const val KEY_GLASS_EFFECT = "vault_glass_effect"
        private const val KEY_ANIMATIONS = "vault_animations"

        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        const val DEFAULT_GROQ_MODEL = AiModelRegistry.DEFAULT_GROQ_MODEL
        const val FALLBACK_GROQ_MODEL = AiModelRegistry.FALLBACK_GROQ_MODEL
        const val DEFAULT_OPENAI_MODEL = AiModelRegistry.DEFAULT_OPENAI_MODEL
        const val DEFAULT_OPENROUTER_MODEL = AiModelRegistry.DEFAULT_OPENROUTER_MODEL
        const val DEFAULT_OPENROUTER_VISION_MODEL = AiModelRegistry.DEFAULT_OPENROUTER_VISION_MODEL

        const val DEFAULT_VOICE_ID = "pNInz6obpgDQGcFmaJgB"
        const val DEFAULT_SECURE_BACKEND_URL = "https://haniya-ai-backend.onrender.com/api/v1/"
        const val DIRECT_GROQ_BASE_URL = "https://api.groq.com/openai/v1/"
        const val DEFAULT_GROQ_BASE_URL = DEFAULT_SECURE_BACKEND_URL
        const val DEFAULT_OPENAI_BASE_URL = "https://api.openai.com/v1/"
        const val DEFAULT_GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/openai/"
        const val DEFAULT_ANTHROPIC_BASE_URL = "https://api.anthropic.com/v1/"
        const val DEFAULT_OPENROUTER_BASE_URL = "https://openrouter.ai/api/v1/"
        const val DEFAULT_BASE_URL = DEFAULT_SECURE_BACKEND_URL
        private const val KEY_BACKEND_BASE_URL = "vault_backend_base_url"

        const val PROVIDER_GROQ = "groq"
        const val PROVIDER_OPENAI = "openai"
        const val PROVIDER_GEMINI = "gemini"
        const val PROVIDER_ANTHROPIC = "anthropic"
        const val PROVIDER_OPENROUTER = "openrouter"
        const val PROVIDER_ELEVENLABS = "elevenlabs"
        const val PROVIDER_CUSTOM = "custom"

        private const val KEY_GEMINI_KEY = "vault_gemini_key"
        private const val KEY_GEMINI_ENABLED = "vault_gemini_enabled"
        private const val KEY_GEMINI_MODEL = "vault_gemini_model"
        private const val KEY_ANTHROPIC_KEY = "vault_anthropic_key"
        private const val KEY_ANTHROPIC_ENABLED = "vault_anthropic_enabled"
        private const val KEY_ANTHROPIC_MODEL = "vault_anthropic_model"
        private const val KEY_CUSTOM_KEY = "vault_custom_key"
        private const val KEY_CUSTOM_ENABLED = "vault_custom_enabled"
        private const val KEY_CUSTOM_MODEL = "vault_custom_model"
        private const val KEY_CUSTOM_MODELS_JSON = "vault_custom_models_json"
        private const val KEY_HAS_SEEN_WELCOME = "key_vdpai_has_seen_welcome"

        // Comprehensive World Languages
        const val LANG_BANGLISH = "banglish"
        const val LANG_ENGLISH = "english"
        const val LANG_BENGALI = "bengali"
        const val LANG_HINDI = "hindi"
        const val LANG_SPANISH = "spanish"
        const val LANG_ARABIC = "arabic"
        const val LANG_FRENCH = "french"
        const val LANG_GERMAN = "german"
        const val LANG_JAPANESE = "japanese"
        const val LANG_CHINESE = "chinese"
        const val LANG_RUSSIAN = "russian"
        const val LANG_PORTUGUESE = "portuguese"
        const val LANG_URDU = "urdu"
        const val LANG_TURKISH = "turkish"
        const val LANG_INDONESIAN = "indonesian"

        val SUPPORTED_WORLD_LANGUAGES = listOf(
            WorldLanguage(LANG_BANGLISH, "Banglish", "বাংলিশ", "🇧🇩", "Salam Sir!", "bn"),
            WorldLanguage(LANG_ENGLISH, "English", "English (Sir)", "🇬🇧", "Greetings, Sir!", "en"),
            WorldLanguage(LANG_BENGALI, "Bengali", "বাংলা", "🇧🇩", "নমস্কার / সালাম স্যার!", "bn"),
            WorldLanguage(LANG_HINDI, "Hindi", "हिन्दी", "🇮🇳", "नमस्ते सर!", "hi"),
            WorldLanguage(LANG_SPANISH, "Spanish", "Español", "🇪🇸", "¡Hola, Señor!", "es"),
            WorldLanguage(LANG_ARABIC, "Arabic", "العربية", "🇸🇦", "أهلاً بك يا سيدي!", "ar"),
            WorldLanguage(LANG_FRENCH, "French", "Français", "🇫🇷", "Bonjour, Monsieur!", "fr"),
            WorldLanguage(LANG_GERMAN, "German", "Deutsch", "🇩🇪", "Guten Tag, mein Herr!", "de"),
            WorldLanguage(LANG_JAPANESE, "Japanese", "日本語", "🇯🇵", "こんにちは、旦那様！", "ja"),
            WorldLanguage(LANG_CHINESE, "Chinese", "中文 (Mandarin)", "🇨🇳", "您好，阁下！", "zh"),
            WorldLanguage(LANG_RUSSIAN, "Russian", "Русский", "🇷🇺", "Здравствуйте, сэр!", "ru"),
            WorldLanguage(LANG_PORTUGUESE, "Portuguese", "Português", "🇵🇹", "Olá, Senhor!", "pt"),
            WorldLanguage(LANG_URDU, "Urdu", "اردو", "🇵🇰", "السلام علیکم جناب!", "ur"),
            WorldLanguage(LANG_TURKISH, "Turkish", "Türkçe", "🇹🇷", "Merhaba Efendim!", "tr"),
            WorldLanguage(LANG_INDONESIAN, "Indonesian", "Bahasa Indonesia", "🇮🇩", "Halo, Tuan!", "id")
        )

        fun sanitizeModel(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            var result = raw.trim()
            while (result.length >= 2 &&
                ((result.startsWith("\"") && result.endsWith("\"")) ||
                 (result.startsWith("'") && result.endsWith("'")) ||
                 (result.startsWith("`") && result.endsWith("`")))
            ) {
                result = result.substring(1, result.length - 1).trim()
            }
            if (AiModelRegistry.isDeprecated(result)) {
                return AiModelRegistry.DEFAULT_GROQ_MODEL
            }
            return result
        }

        fun sanitizeKey(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            var result = raw.trim()
            while (result.length >= 2 &&
                ((result.startsWith("\"") && result.endsWith("\"")) ||
                 (result.startsWith("'") && result.endsWith("'")))
            ) {
                result = result.substring(1, result.length - 1).trim()
            }
            return result
        }

        fun detectProviderFromKey(key: String): String? {
            val clean = sanitizeKey(key)
            return when {
                clean.startsWith("gsk_") -> PROVIDER_GROQ
                clean.startsWith("sk-or-") -> PROVIDER_OPENROUTER
                clean.startsWith("sk-ant-") -> PROVIDER_ANTHROPIC
                clean.startsWith("AIza") -> PROVIDER_GEMINI
                clean.startsWith("sk-") -> PROVIDER_OPENAI
                else -> null
            }
        }

        fun sanitizeErrorMessage(message: String?): String {
            if (message.isNullOrBlank()) return "An error occurred while processing the request."
            return message
                .replace(Regex("gsk_[A-Za-z0-9_-]{20,}"), "[REDACTED_SECRET]")
                .replace(Regex("sk-ant-[A-Za-z0-9_-]{20,}"), "[REDACTED_SECRET]")
                .replace(Regex("sk-[A-Za-z0-9_-]{20,}"), "[REDACTED_SECRET]")
                .replace(Regex("AIza[A-Za-z0-9_-]{20,}"), "[REDACTED_SECRET]")
                .replace(Regex("Bearer\\s+[A-Za-z0-9_.-]+", RegexOption.IGNORE_CASE), "Bearer [REDACTED_TOKEN]")
                .replace(Regex("xi-api-key:[\\sA-Za-z0-9_-]+", RegexOption.IGNORE_CASE), "xi-api-key: [REDACTED]")
                .replace(Regex("key=[A-Za-z0-9_-]{20,}"), "key=[REDACTED]")
        }
    }
}
