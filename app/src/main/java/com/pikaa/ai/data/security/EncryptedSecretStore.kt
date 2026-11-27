package com.pikaa.ai.data.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

private const val TAG = "EncryptedSecretStore"
private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val KEY_ALIAS = "pikaa_ai_vault_aes256_gcm_v1"
private const val PREFS_NAME = "pikaa_encrypted_vault_v1"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_IV_LENGTH_BYTES = 12
private const val GCM_TAG_LENGTH_BITS = 128
private const val PBKDF2_ITERATIONS = 120_000
private const val PBKDF2_KEY_LENGTH_BITS = 256

/**
 * Hardware-backed Android Keystore AES-256-GCM secret vault.
 *
 * Encrypts sensitive values (API keys, auth session tokens, and salted password digests)
 * with a unique 12-byte random IV per write and 128-bit GCM authentication tag before
 * storing them in MODE_PRIVATE SharedPreferences.
 */
class EncryptedSecretStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    private val _vaultVersion = MutableStateFlow(0L)
    val vaultVersion: StateFlow<Long> = _vaultVersion.asStateFlow()

    val isHardwareKeystoreActive: Boolean
        get() = runCatching { getOrCreateSecretKey() != null }.getOrDefault(false)

    @Synchronized
    fun putSecret(key: String, value: String?) {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) return

        if (value.isNullOrBlank()) {
            prefs.edit().remove(cleanKey).apply()
            _vaultVersion.value += 1L
            return
        }

        val secretKey = getOrCreateSecretKey()
        if (secretKey == null) {
            Log.e(TAG, "Android Keystore unavailable; refusing to persist unencrypted secret.")
            return
        }

        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
            val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
            prefs.edit().putString(cleanKey, encoded).apply()
            _vaultVersion.value += 1L
        }.onFailure { err ->
            Log.e(TAG, "Failed to encrypt value for key=$cleanKey", err)
        }
    }

    @Synchronized
    fun getSecret(key: String): String {
        val encoded = prefs.getString(key.trim(), null) ?: return ""
        val secretKey = getOrCreateSecretKey() ?: return ""
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH_BYTES) return ""
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH_BYTES, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.onFailure { err ->
            Log.w(TAG, "Failed to decrypt value for key=$key; clearing corrupted entry", err)
            prefs.edit().remove(key.trim()).apply()
        }.getOrDefault("")
    }

    @Synchronized
    fun removeSecret(key: String) {
        prefs.edit().remove(key.trim()).apply()
        _vaultVersion.value += 1L
    }

    @Synchronized
    fun clearAllSecrets() {
        prefs.edit().clear().apply()
        _vaultVersion.value += 1L
    }

    /**
     * Encrypts an arbitrary string value (e.g., long-term AI memory fact stored in Room)
     * with the hardware-backed Android Keystore AES-256-GCM key, returning an inline
     * `ENC_GCM_V1:<base64>` payload. Returns null if the Keystore is unavailable.
     */
    fun encryptInlineValue(plainText: String): String? {
        if (plainText.isEmpty()) return ""
        val secretKey = getOrCreateSecretKey() ?: return null
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
            "$INLINE_CIPHER_PREFIX${Base64.encodeToString(combined, Base64.NO_WRAP)}"
        }.getOrNull()
    }

    /**
     * Decrypts an inline `ENC_GCM_V1:<base64>` payload back into plaintext.
     * If the string does not have the prefix, returns it as-is.
     */
    fun decryptInlineValue(payload: String): String {
        if (!payload.startsWith(INLINE_CIPHER_PREFIX)) return payload
        val encoded = payload.removePrefix(INLINE_CIPHER_PREFIX)
        val secretKey = getOrCreateSecretKey() ?: return ""
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH_BYTES) return ""
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH_BYTES, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun generateSessionToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    fun hashPassword(password: String): String {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        val hash = derivePbkdf2(password.toCharArray(), salt)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(hash, Base64.NO_WRAP)
        return "pbkdf2_sha256:$PBKDF2_ITERATIONS:$saltB64:$hashB64"
    }

    fun verifyPassword(password: String, storedHash: String): Boolean {
        val parts = storedHash.split(":")
        if (parts.size != 4 || parts[0] != "pbkdf2_sha256") return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val salt = runCatching { Base64.decode(parts[2], Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(parts[3], Base64.NO_WRAP) }.getOrNull() ?: return false
        val actual = derivePbkdf2(password.toCharArray(), salt, iterations)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun derivePbkdf2(
        passwordChars: CharArray,
        salt: ByteArray,
        iterations: Int = PBKDF2_ITERATIONS
    ): ByteArray {
        val spec = PBEKeySpec(passwordChars, salt, iterations, PBKDF2_KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            passwordChars.fill('\u0000')
        }
    }

    private fun getOrCreateSecretKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }.onFailure { err ->
            Log.e(TAG, "Unable to initialize Android Keystore secret key", err)
        }.getOrNull()
    }

    companion object {
        const val INLINE_CIPHER_PREFIX = "ENC_GCM_V1:"
        const val KEY_CUSTOM_GEMINI_API = "secret_custom_gemini_api_key"
        const val KEY_CUSTOM_GROQ_API = "secret_custom_groq_api_key"
        const val KEY_AUTH_ACCESS_TOKEN = "secret_auth_access_token"
        const val KEY_AUTH_REFRESH_TOKEN = "secret_auth_refresh_token"
        const val KEY_LOCAL_ACCOUNT_RECORD = "secret_local_account_record"
    }
}
