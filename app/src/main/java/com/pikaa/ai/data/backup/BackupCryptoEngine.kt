package com.pikaa.ai.data.backup

import android.util.Base64
import com.pikaa.ai.domain.model.BackupErrorCode
import com.pikaa.ai.domain.model.BackupException
import com.pikaa.ai.domain.model.PassphraseStrength
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Authenticated encryption helper for user-controlled Novexa backups.
 *
 * Uses PBKDF2WithHmacSHA256 (120,000 iterations, random 16-byte salt) to derive a 256-bit AES key,
 * and AES/GCM/NoPadding (random 12-byte IV, 128-bit authentication tag) to ensure both
 * confidentiality and tamper detection without any hardcoded keys or secrets.
 */
class BackupCryptoEngine {

    private val secureRandom = SecureRandom()

    data class EncryptedPayload(
        val algorithm: String,
        val kdf: String,
        val iterations: Int,
        val saltBase64: String,
        val ivBase64: String,
        val ciphertextBase64: String
    )

    fun encrypt(plainBytes: ByteArray, passphrase: CharArray): EncryptedPayload {
        if (passphrase.size < MIN_PASSPHRASE_LENGTH) {
            throw BackupException(
                BackupErrorCode.PASSPHRASE_REQUIRED,
                "Passphrase must be at least $MIN_PASSPHRASE_LENGTH characters long."
            )
        }
        val salt = ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(GCM_IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val keyBytes = deriveKeyBytes(passphrase, salt, PBKDF2_ITERATIONS)
        return try {
            val secretKey = SecretKeySpec(keyBytes, KEY_ALGORITHM_AES)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            cipher.updateAAD(AAD_CONTEXT.toByteArray(Charsets.UTF_8))
            val ciphertext = cipher.doFinal(plainBytes)
            EncryptedPayload(
                algorithm = CIPHER_TRANSFORMATION,
                kdf = KDF_ALGORITHM,
                iterations = PBKDF2_ITERATIONS,
                saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
                ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            )
        } catch (err: Exception) {
            throw BackupException(
                BackupErrorCode.IO_ERROR,
                "Unable to encrypt backup payload.",
                err
            )
        } finally {
            keyBytes.fill(0)
        }
    }

    fun decrypt(payload: EncryptedPayload, passphrase: CharArray): ByteArray {
        if (passphrase.isEmpty()) {
            throw BackupException(
                BackupErrorCode.PASSPHRASE_REQUIRED,
                "Enter the backup passphrase to decrypt this archive."
            )
        }
        if (payload.algorithm != CIPHER_TRANSFORMATION || payload.kdf != KDF_ALGORITHM) {
            throw BackupException(
                BackupErrorCode.UNSUPPORTED_VERSION,
                "Unsupported backup encryption algorithm."
            )
        }
        if (payload.iterations !in MIN_ALLOWED_ITERATIONS..MAX_ALLOWED_ITERATIONS) {
            throw BackupException(
                BackupErrorCode.CORRUPTED_DATA,
                "Invalid key derivation parameters in backup file."
            )
        }

        val salt = decodeBase64Strict(payload.saltBase64)
        val iv = decodeBase64Strict(payload.ivBase64)
        val ciphertext = decodeBase64Strict(payload.ciphertextBase64)
        if (salt.size != SALT_LENGTH_BYTES || iv.size != GCM_IV_LENGTH_BYTES || ciphertext.size <= 16) {
            throw BackupException(
                BackupErrorCode.CORRUPTED_DATA,
                "Encrypted backup header or ciphertext is damaged."
            )
        }

        val keyBytes = deriveKeyBytes(passphrase, salt, payload.iterations)
        return try {
            val secretKey = SecretKeySpec(keyBytes, KEY_ALGORITHM_AES)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            cipher.updateAAD(AAD_CONTEXT.toByteArray(Charsets.UTF_8))
            cipher.doFinal(ciphertext)
        } catch (badTag: AEADBadTagException) {
            throw BackupException(
                BackupErrorCode.WRONG_PASSPHRASE,
                "Incorrect passphrase or tampered encrypted backup file.",
                badTag
            )
        } catch (err: Exception) {
            throw BackupException(
                BackupErrorCode.CORRUPTED_DATA,
                "Failed to decrypt backup archive.",
                err
            )
        } finally {
            keyBytes.fill(0)
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(HEX_CHARS[(b.toInt() ushr 4) and 0x0F])
            sb.append(HEX_CHARS[b.toInt() and 0x0F])
        }
        return sb.toString()
    }

    fun constantTimeEqualsHex(expectedHex: String, actualHex: String): Boolean {
        val a = expectedHex.trim().lowercase().toByteArray(Charsets.UTF_8)
        val b = actualHex.trim().lowercase().toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(a, b)
    }

    fun evaluatePassphraseStrength(passphrase: String): PassphraseStrength {
        if (passphrase.isEmpty()) return PassphraseStrength.EMPTY
        if (passphrase.length < MIN_PASSPHRASE_LENGTH) return PassphraseStrength.TOO_SHORT

        var score = 0
        if (passphrase.length >= 10) score++
        if (passphrase.length >= 14) score++
        if (passphrase.any { it.isLowerCase() } && passphrase.any { it.isUpperCase() }) score++
        if (passphrase.any { it.isDigit() }) score++
        if (passphrase.any { !it.isLetterOrDigit() }) score++

        return when {
            score >= 4 -> PassphraseStrength.STRONG
            score >= 2 -> PassphraseStrength.MEDIUM
            else -> PassphraseStrength.WEAK
        }
    }

    private fun deriveKeyBytes(
        passphrase: CharArray,
        salt: ByteArray,
        iterations: Int
    ): ByteArray {
        val copy = passphrase.copyOf()
        val spec = PBEKeySpec(copy, salt, iterations, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            copy.fill('\u0000')
        }
    }

    private fun decodeBase64Strict(encoded: String): ByteArray {
        if (encoded.isBlank()) {
            throw BackupException(BackupErrorCode.CORRUPTED_DATA, "Missing encrypted data block.")
        }
        return try {
            Base64.decode(encoded, Base64.DEFAULT)
        } catch (err: IllegalArgumentException) {
            throw BackupException(BackupErrorCode.CORRUPTED_DATA, "Malformed Base64 data in backup.", err)
        }
    }

    companion object {
        const val MIN_PASSPHRASE_LENGTH = 8
        const val KEY_ALGORITHM_AES = "AES"
        const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        const val PBKDF2_ITERATIONS = 120_000
        private const val MIN_ALLOWED_ITERATIONS = 60_000
        private const val MAX_ALLOWED_ITERATIONS = 600_000
        private const val KEY_LENGTH_BITS = 256
        private const val SALT_LENGTH_BYTES = 16
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val AAD_CONTEXT = "novexa_backup_v1"
        private val HEX_CHARS = "0123456789abcdef".toCharArray()
    }
}
