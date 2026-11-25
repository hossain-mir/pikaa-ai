package com.example.data.remote

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class RemoteConfigData(
    val appName: String = "HANIYA AI",
    val developerName: String = "Mr. Hossain",
    val createdByName: String = "Mr. Hossain",
    val appVersion: String = "v3.2.0 Pro",
    val buildNumber: Int = 2,
    val supportEmail: String = "hossainmir309@gmail.com",
    val supportWebsite: String = "https://haniya.ai/support",
    val activeAiModel: String = com.example.data.local.AiModelRegistry.DEFAULT_GROQ_MODEL,
    val apiBackendEndpoint: String = "https://api.groq.com/openai/v1",
    val aiServiceStatus: String = "operational", // "operational", "degraded", "maintenance"
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "HANIYA AI is currently undergoing brief scheduled maintenance. Please try again shortly, Sir.",
    val usageLimitStatus: String = "active", // "active", "rate_limited", "quota_exceeded"
    val customErrorMessage: String = "AI service request limit reached. Please wait a moment or contact Mr. Hossain for assistance.",
    val uploadMaxFileSizeBytes: Long = 10 * 1024 * 1024L,
    val latestVersion: String = "1.0",
    val minimumSupportedVersion: String = "1.0",
    val updateUrl: String = "https://haniya.ai/download",
    val forceUpdateRequired: Boolean = false,
    val updateMessage: String = "A new version of HANIYA AI is available with performance enhancements and bug fixes.",
    val features: Map<String, Boolean> = mapOf(
        "image_gen" to true,
        "voice_tts" to true,
        "multimodal" to true,
        "device_commands" to true,
        "plugins" to true
    )
)

class RemoteConfigManager private constructor() {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val _configState = MutableStateFlow(RemoteConfigData())
    val configState: StateFlow<RemoteConfigData> = _configState.asStateFlow()

    suspend fun refreshRemoteConfig(remoteUrl: String? = null) = withContext(Dispatchers.IO) {
        if (remoteUrl.isNullOrBlank()) {
            return@withContext
        }

        try {
            val request = Request.Builder()
                .url(remoteUrl)
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "HumeiraAI-AndroidClient/3.2.0")
                .build()

            val response = client.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (response.isSuccessful && body.isNotBlank()) {
                val json = JSONObject(body)
                val current = _configState.value

                val updated = current.copy(
                    appName = json.optString("app_name", current.appName),
                    developerName = json.optString("developer_name", current.developerName),
                    createdByName = json.optString("created_by", current.createdByName),
                    appVersion = json.optString("app_version", current.appVersion),
                    supportEmail = json.optString("support_email", current.supportEmail),
                    supportWebsite = json.optString("support_website", current.supportWebsite),
                    activeAiModel = json.optString("active_ai_model", current.activeAiModel),
                    apiBackendEndpoint = json.optString("api_backend_endpoint", current.apiBackendEndpoint),
                    aiServiceStatus = json.optString("ai_service_status", current.aiServiceStatus),
                    maintenanceMode = json.optBoolean("maintenance_mode", current.maintenanceMode),
                    maintenanceMessage = json.optString("maintenance_message", current.maintenanceMessage),
                    usageLimitStatus = json.optString("usage_limit_status", current.usageLimitStatus),
                    customErrorMessage = json.optString("custom_error_message", current.customErrorMessage),
                    uploadMaxFileSizeBytes = json.optLong("upload_max_bytes", current.uploadMaxFileSizeBytes),
                    latestVersion = json.optString("latest_version", current.latestVersion),
                    minimumSupportedVersion = json.optString("minimum_supported_version", current.minimumSupportedVersion),
                    updateUrl = json.optString("update_url", current.updateUrl),
                    forceUpdateRequired = json.optBoolean("force_update_required", current.forceUpdateRequired),
                    updateMessage = json.optString("update_message", current.updateMessage)
                )

                _configState.value = updated
                Log.d("RemoteConfigManager", "Remote configuration updated successfully")
            }
        } catch (e: Exception) {
            Log.w("RemoteConfigManager", "Unable to fetch remote config; using default config: ${e.message}")
        }
    }

    fun getFormattedErrorMessage(rawError: String, salutation: String = "Sir"): String {
        val cleanSalutation = salutation.ifBlank { "Sir" }
        val config = _configState.value

        if (config.maintenanceMode) {
            return config.maintenanceMessage
        }

        val err = rawError.lowercase()
        return when {
            err.contains("429") || err.contains("rate_limit") || err.contains("quota") || err.contains("limit reached") -> {
                "Sorry $cleanSalutation, ${config.customErrorMessage}"
            }
            err.contains("401") || err.contains("invalid_api_key") || err.contains("unauthorized") -> {
                "Authentication limit or provider key issue, $cleanSalutation. Please verify backend API credentials."
            }
            err.contains("503") || err.contains("maintenance") || config.aiServiceStatus == "maintenance" -> {
                config.maintenanceMessage
            }
            else -> {
                "AI response processing issue ($rawError), $cleanSalutation. Please check your network connection or try again."
            }
        }
    }

    companion object {
        @Volatile
        private var instance: RemoteConfigManager? = null

        fun getInstance(): RemoteConfigManager {
            return instance ?: synchronized(this) {
                instance ?: RemoteConfigManager().also { instance = it }
            }
        }
    }
}
