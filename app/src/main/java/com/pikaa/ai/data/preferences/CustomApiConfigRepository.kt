package com.pikaa.ai.data.preferences

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.domain.model.CustomApiConfig
import com.pikaa.ai.domain.model.CustomApiProviderType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

private const val TAG = "CustomApiConfigRepo"
private val Context.customApiConfigDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pikaa_custom_api_configs_v1"
)

/**
 * Persists any number of user-defined [CustomApiConfig] profiles.
 *
 * Security boundary:
 * - Profile metadata (`id`, `name`, `providerType`, `baseUrl`, `modelId`, `isActive`) is stored
 *   as structured JSON inside private DataStore.
 * - Sensitive `apiKey` values are NEVER written to plain DataStore; every key is encrypted
 *   individually in [EncryptedSecretStore] (hardware-backed Android Keystore AES-256-GCM).
 */
class CustomApiConfigRepository(
    context: Context,
    private val secretStore: EncryptedSecretStore
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private object Keys {
        val CONFIGS_METADATA_JSON = stringPreferencesKey("custom_api_configs_metadata_json")
        val AUTO_FALLBACK_ENABLED = booleanPreferencesKey("custom_api_auto_fallback_enabled")
    }

    private val rawDataFlow = appContext.customApiConfigDataStore.data
        .catch { err ->
            if (err is IOException) {
                emit(emptyPreferences())
            } else {
                throw err
            }
        }

    val configsFlow: StateFlow<List<CustomApiConfig>> = combine(
        rawDataFlow,
        secretStore.vaultVersion
    ) { prefs, _ ->
        decodeConfigs(prefs[Keys.CONFIGS_METADATA_JSON].orEmpty())
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val activeConfigFlow: StateFlow<CustomApiConfig?> = configsFlow
        .map { list -> list.firstOrNull { it.isActive } }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    val autoFallbackEnabledFlow: StateFlow<Boolean> = rawDataFlow
        .map { prefs -> prefs[Keys.AUTO_FALLBACK_ENABLED] ?: true }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = true
        )

    suspend fun getConfigsSnapshot(): List<CustomApiConfig> {
        val prefs = rawDataFlow.first()
        return decodeConfigs(prefs[Keys.CONFIGS_METADATA_JSON].orEmpty())
    }

    suspend fun getActiveConfigSnapshot(): CustomApiConfig? =
        getConfigsSnapshot().firstOrNull { it.isActive }

    suspend fun isAutoFallbackEnabled(): Boolean =
        rawDataFlow.first()[Keys.AUTO_FALLBACK_ENABLED] ?: true

    suspend fun saveConfig(
        config: CustomApiConfig,
        activateImmediately: Boolean = true
    ): CustomApiConfig {
        val normalizedId = config.id.trim().ifEmpty { UUID.randomUUID().toString() }
        val normalizedBaseUrl = config.baseUrl.trim().trimEnd('/')
        val normalizedName = config.name.trim().ifEmpty { config.providerType.displayName }
        val normalizedModel = config.modelId.trim().ifEmpty { config.providerType.defaultModelId }
        val cleanKey = config.apiKey.trim()

        // Store the API key strictly inside Android Keystore AES-256-GCM vault
        secretStore.putSecret(secretKeyFor(normalizedId), cleanKey)

        val savedItem = config.copy(
            id = normalizedId,
            name = normalizedName,
            baseUrl = normalizedBaseUrl,
            apiKey = cleanKey,
            modelId = normalizedModel
        )

        appContext.customApiConfigDataStore.edit { prefs ->
            val current = decodeConfigs(prefs[Keys.CONFIGS_METADATA_JSON].orEmpty()).toMutableList()
            val existingIndex = current.indexOfFirst { it.id == normalizedId }
            val shouldBeActive = activateImmediately || (existingIndex >= 0 && current[existingIndex].isActive)

            if (existingIndex >= 0) {
                current[existingIndex] = savedItem.copy(isActive = shouldBeActive)
            } else {
                current.add(savedItem.copy(isActive = shouldBeActive))
            }

            val updated = if (shouldBeActive) {
                current.map { item -> item.copy(isActive = item.id == normalizedId) }
            } else {
                current
            }
            prefs[Keys.CONFIGS_METADATA_JSON] = encodeMetadata(updated)
        }

        return savedItem.copy(isActive = activateImmediately)
    }

    /**
     * Activates the matching [configId], or switches back to Built-in Pikaa AI if [configId] is null.
     */
    suspend fun setActiveConfig(configId: String?) {
        appContext.customApiConfigDataStore.edit { prefs ->
            val current = decodeConfigs(prefs[Keys.CONFIGS_METADATA_JSON].orEmpty())
            val updated = current.map { item ->
                item.copy(isActive = configId != null && item.id == configId)
            }
            prefs[Keys.CONFIGS_METADATA_JSON] = encodeMetadata(updated)
        }
    }

    suspend fun deleteConfig(configId: String) {
        secretStore.removeSecret(secretKeyFor(configId))
        appContext.customApiConfigDataStore.edit { prefs ->
            val current = decodeConfigs(prefs[Keys.CONFIGS_METADATA_JSON].orEmpty())
            val remaining = current.filterNot { it.id == configId }
            prefs[Keys.CONFIGS_METADATA_JSON] = encodeMetadata(remaining)
        }
    }

    suspend fun setAutoFallbackEnabled(enabled: Boolean) {
        appContext.customApiConfigDataStore.edit { prefs ->
            prefs[Keys.AUTO_FALLBACK_ENABLED] = enabled
        }
    }

    suspend fun clearAllConfigs() {
        val current = getConfigsSnapshot()
        current.forEach { secretStore.removeSecret(secretKeyFor(it.id)) }
        appContext.customApiConfigDataStore.edit { prefs ->
            prefs.remove(Keys.CONFIGS_METADATA_JSON)
            prefs[Keys.AUTO_FALLBACK_ENABLED] = true
        }
    }

    private fun decodeConfigs(rawJson: String): List<CustomApiConfig> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    if (id.isEmpty()) continue
                    val type = CustomApiProviderType.fromStored(obj.optString("providerType"))
                    val key = secretStore.getSecret(secretKeyFor(id))
                    add(
                        CustomApiConfig(
                            id = id,
                            name = obj.optString("name", type.displayName).ifBlank { type.displayName },
                            providerType = type,
                            baseUrl = obj.optString("baseUrl", type.defaultBaseUrl),
                            apiKey = key,
                            modelId = obj.optString("modelId", type.defaultModelId),
                            isActive = obj.optBoolean("isActive", false)
                        )
                    )
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed to decode custom API config metadata", err)
        }.getOrDefault(emptyList())
    }

    private fun encodeMetadata(configs: List<CustomApiConfig>): String {
        val array = JSONArray()
        configs.forEach { cfg ->
            // Intentionally NEVER serializing apiKey here; keys remain strictly in EncryptedSecretStore.
            array.put(
                JSONObject().apply {
                    put("id", cfg.id)
                    put("name", cfg.name)
                    put("providerType", cfg.providerType.name)
                    put("baseUrl", cfg.baseUrl)
                    put("modelId", cfg.modelId)
                    put("isActive", cfg.isActive)
                }
            )
        }
        return array.toString()
    }

    private fun secretKeyFor(configId: String): String =
        "${SECRET_KEY_PREFIX}${configId.trim()}"

    companion object {
        private const val SECRET_KEY_PREFIX = "secret_custom_api_profile_"
    }
}
