package com.pikaa.ai.data.auth

import android.content.Context
import android.util.Log
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.repository.ProductivityAndMemoryRepository
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.data.telemetry.AnalyticsAndCrashLogger
import com.pikaa.ai.data.telemetry.LocalAnalyticsAndCrashLogger
import com.pikaa.ai.domain.model.AuthProviderType
import com.pikaa.ai.domain.model.AuthSessionState
import com.pikaa.ai.domain.model.AuthUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "PikaaAuthRepository"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

interface AuthRepository {
    val sessionState: StateFlow<AuthSessionState>
    suspend fun continueAsGuest(): Result<AuthUser>
    suspend fun signUpWithEmail(displayName: String, email: String, password: String): Result<AuthUser>
    suspend fun signInWithEmail(email: String, password: String): Result<AuthUser>
    suspend fun signInWithGoogle(activityContext: Context): Result<AuthUser>
    suspend fun logout(): Result<Unit>
    suspend fun deleteAccount(): Result<Unit>
    fun getAccessToken(): String
    fun clearTransientMessages()
}

class PikaaAuthRepository(
    context: Context,
    private val preferencesRepository: UserPreferencesRepository,
    private val secretStore: EncryptedSecretStore,
    private val productivityAndMemoryRepository: ProductivityAndMemoryRepository,
    private val telemetry: AnalyticsAndCrashLogger
) : AuthRepository {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = com.pikaa.ai.data.network.SharedHttpClient.newClientBuilder(
        connectTimeoutSeconds = 12L,
        readTimeoutSeconds = 15L
    ).build()

    private val googleWebClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
    private val backendBaseUrl: String = BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/')

    private val _sessionState = MutableStateFlow(
        AuthSessionState(
            isGoogleSignInConfigured = googleWebClientId.isNotBlank(),
            isBackendAuthConfigured = backendBaseUrl.isNotBlank()
        )
    )
    override val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    init {
        scope.launch {
            preferencesRepository.migrateLegacyPlaintextSecretsIfNeeded()
            preferencesRepository.preferencesFlow.collect { prefs ->
                val uid = preferencesRepository.getAuthUid()
                val hasEncryptedToken = secretStore.getSecret(EncryptedSecretStore.KEY_AUTH_ACCESS_TOKEN).isNotBlank()
                val isSignedIn = !prefs.isGuestMode && (hasEncryptedToken || prefs.profileEmail.isNotBlank())
                val user = AuthUser(
                    uid = if (isSignedIn) uid else "guest_local",
                    displayName = prefs.profileName,
                    email = prefs.profileEmail,
                    provider = if (isSignedIn) prefs.authProvider else AuthProviderType.GUEST,
                    isGuest = !isSignedIn
                )
                _sessionState.update { current ->
                    current.copy(
                        user = user,
                        isAuthenticated = isSignedIn,
                        isGoogleSignInConfigured = googleWebClientId.isNotBlank(),
                        isBackendAuthConfigured = backendBaseUrl.isNotBlank()
                    )
                }
            }
        }
    }

    override suspend fun continueAsGuest(): Result<AuthUser> = withContext(Dispatchers.IO) {
        _sessionState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
        val guest = AuthUser(
            uid = "guest_local",
            displayName = "Guest Explorer",
            email = "",
            provider = AuthProviderType.GUEST,
            isGuest = true
        )
        secretStore.removeSecret(EncryptedSecretStore.KEY_AUTH_ACCESS_TOKEN)
        secretStore.removeSecret(EncryptedSecretStore.KEY_AUTH_REFRESH_TOKEN)
        preferencesRepository.updateAuthSessionProfile(
            uid = guest.uid,
            provider = AuthProviderType.GUEST,
            isGuestMode = true,
            name = guest.displayName,
            email = ""
        )
        _sessionState.update {
            it.copy(
                user = guest,
                isAuthenticated = false,
                isLoading = false,
                statusMessage = "Continuing in Guest Mode."
            )
        }
        Result.success(guest)
    }

    override suspend fun signUpWithEmail(
        displayName: String,
        email: String,
        password: String
    ): Result<AuthUser> = withContext(Dispatchers.IO) {
        val cleanName = displayName.trim().take(48)
        val cleanEmail = email.trim().lowercase()

        if (cleanName.length < 2) {
            return@withContext failAuth("Please enter your name (at least 2 characters).")
        }
        if (!isValidEmail(cleanEmail)) {
            return@withContext failAuth("Please enter a valid email address.")
        }
        if (password.length < 8) {
            return@withContext failAuth("Password must be at least 8 characters long.")
        }

        _sessionState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }

        // 1. If a backend URL is configured, attempt real backend account creation first.
        if (backendBaseUrl.isNotBlank()) {
            val remoteResult = performBackendAuthRequest(
                endpointPath = "/auth/signup",
                payload = JSONObject().apply {
                    put("name", cleanName)
                    put("email", cleanEmail)
                    put("password", password)
                },
                fallbackName = cleanName,
                fallbackEmail = cleanEmail
            )
            if (remoteResult.isSuccess) {
                telemetry.logEvent(
                    LocalAnalyticsAndCrashLogger.EVENT_AUTH_SIGNUP,
                    LocalAnalyticsAndCrashLogger.CATEGORY_AUTH,
                    "provider=email_backend"
                )
                return@withContext remoteResult
            }
            Log.w(TAG, "Backend signup unavailable; falling back to encrypted device account.")
        }

        // 2. Encrypted device-vault account fallback (PBKDF2-HMAC-SHA256 salted hash + Keystore AES-256-GCM)
        val uid = "usr_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val passwordHash = secretStore.hashPassword(password)
        val accountRecord = JSONObject().apply {
            put("uid", uid)
            put("name", cleanName)
            put("email", cleanEmail)
            put("passwordHash", passwordHash)
            put("createdAt", System.currentTimeMillis())
        }
        val sessionToken = secretStore.generateSessionToken()
        secretStore.putSecret(EncryptedSecretStore.KEY_LOCAL_ACCOUNT_RECORD, accountRecord.toString())
        secretStore.putSecret(EncryptedSecretStore.KEY_AUTH_ACCESS_TOKEN, sessionToken)

        preferencesRepository.updateAuthSessionProfile(
            uid = uid,
            provider = AuthProviderType.EMAIL,
            isGuestMode = false,
            name = cleanName,
            email = cleanEmail
        )

        val user = AuthUser(
            uid = uid,
            displayName = cleanName,
            email = cleanEmail,
            provider = AuthProviderType.EMAIL,
            isGuest = false
        )
        _sessionState.update {
            it.copy(
                user = user,
                isAuthenticated = true,
                isLoading = false,
                statusMessage = "Account created and secured with Android Keystore encryption.",
                errorMessage = null
            )
        }
        telemetry.logEvent(
            LocalAnalyticsAndCrashLogger.EVENT_AUTH_SIGNUP,
            LocalAnalyticsAndCrashLogger.CATEGORY_AUTH,
            "provider=email_local_vault"
        )
        Result.success(user)
    }

    override suspend fun signInWithEmail(
        email: String,
        password: String
    ): Result<AuthUser> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (!isValidEmail(cleanEmail)) {
            return@withContext failAuth("Please enter a valid email address.")
        }
        if (password.length < 8) {
            return@withContext failAuth("Password must be at least 8 characters long.")
        }

        _sessionState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }

        if (backendBaseUrl.isNotBlank()) {
            val remoteResult = performBackendAuthRequest(
                endpointPath = "/auth/login",
                payload = JSONObject().apply {
                    put("email", cleanEmail)
                    put("password", password)
                },
                fallbackName = cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() },
                fallbackEmail = cleanEmail
            )
            if (remoteResult.isSuccess) {
                telemetry.logEvent(
                    LocalAnalyticsAndCrashLogger.EVENT_AUTH_LOGIN,
                    LocalAnalyticsAndCrashLogger.CATEGORY_AUTH,
                    "provider=email_backend"
                )
                return@withContext remoteResult
            }
            Log.w(TAG, "Backend login unavailable; checking encrypted local account record.")
        }

        val rawRecord = secretStore.getSecret(EncryptedSecretStore.KEY_LOCAL_ACCOUNT_RECORD)
        if (rawRecord.isBlank()) {
            return@withContext failAuth("No account found for this email yet. Switch to Sign Up to create one.")
        }

        val record = runCatching { JSONObject(rawRecord) }.getOrNull()
            ?: return@withContext failAuth("Stored account record could not be verified. Please sign up again.")

        val storedEmail = record.optString("email", "").lowercase()
        val storedHash = record.optString("passwordHash", "")
        if (storedEmail != cleanEmail || !secretStore.verifyPassword(password, storedHash)) {
            return@withContext failAuth("Invalid email or password.")
        }

        val uid = record.optString("uid").ifBlank { "usr_local" }
        val name = record.optString("name").ifBlank { cleanEmail.substringBefore("@") }
        val sessionToken = secretStore.generateSessionToken()
        secretStore.putSecret(EncryptedSecretStore.KEY_AUTH_ACCESS_TOKEN, sessionToken)

        preferencesRepository.updateAuthSessionProfile(
            uid = uid,
            provider = AuthProviderType.EMAIL,
            isGuestMode = false,
            name = name,
            email = cleanEmail
        )

        val user = AuthUser(
            uid = uid,
            displayName = name,
            email = cleanEmail,
            provider = AuthProviderType.EMAIL,
            isGuest = false
        )
        _sessionState.update {
            it.copy(
                user = user,
                isAuthenticated = true,
                isLoading = false,
                statusMessage = "Signed in securely.",
                errorMessage = null
            )
        }
        telemetry.logEvent(
            LocalAnalyticsAndCrashLogger.EVENT_AUTH_LOGIN,
            LocalAnalyticsAndCrashLogger.CATEGORY_AUTH,
            "provider=email_local_vault"
        )
        Result.success(user)
    }

    override suspend fun signInWithGoogle(activityContext: Context): Result<AuthUser> {
        if (googleWebClientId.isBlank()) {
            val msg = "Google Sign-In OAuth client ID (GOOGLE_WEB_CLIENT_ID) is not configured yet. You can sign in with Email or continue in Guest Mode."
            _sessionState.update { it.copy(isLoading = false, errorMessage = msg, statusMessage = null) }
            return Result.failure(IllegalStateException(msg))
        }

        _sessionState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val googleOption = GetSignInWithGoogleOption.Builder(googleWebClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()

            val response = credentialManager.getCredential(
                request = request,
                context = activityContext
            )

            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val email = googleCred.id
                val displayName = googleCred.displayName
                    ?.takeIf { it.isNotBlank() }
                    ?: email.substringBefore("@").replaceFirstChar { it.uppercase() }
                val uid = "google_${UUID.nameUUIDFromBytes(email.toByteArray()).toString().take(12)}"

                withContext(Dispatchers.IO) {
                    secretStore.putSecret(EncryptedSecretStore.KEY_AUTH_ACCESS_TOKEN, googleCred.idToken)
                    preferencesRepository.updateAuthSessionProfile(
                        uid = uid,
                        provider = AuthProviderType.GOOGLE,
                        isGuestMode = false,
                        name = displayName,
                        email = email
                    )
                }

                val user = AuthUser(
                    uid = uid,
                    displayName = displayName,
                    email = email,
                    photoUrl = googleCred.profilePictureUri?.toString(),
                    provider = AuthProviderType.GOOGLE,
                    isGuest = false
                )
                _sessionState.update {
                    it.copy(
                        user = user,
                        isAuthenticated = true,
                        isLoading = false,
                        statusMessage = "Signed in with Google.",
                        errorMessage = null
                    )
                }
                telemetry.logEvent(
                    LocalAnalyticsAndCrashLogger.EVENT_AUTH_LOGIN,
                    LocalAnalyticsAndCrashLogger.CATEGORY_AUTH,
                    "provider=google_credential_manager"
                )
                Result.success(user)
            } else {
                failAuth("Unsupported credential type returned by Credential Manager.")
            }
        } catch (cancelled: GetCredentialCancellationException) {
            _sessionState.update {
                it.copy(isLoading = false, statusMessage = "Google Sign-In cancelled.", errorMessage = null)
            }
            Result.failure(cancelled)
        } catch (noCred: NoCredentialException) {
            failAuth("No Google account credentials found on this device. Use Email Sign-In or Guest Mode.")
        } catch (err: GetCredentialException) {
            telemetry.recordNonFatal("GoogleSignIn", err)
            failAuth("Google Sign-In could not complete: ${err.errorMessage ?: "OAuth configuration or Play Services unavailable."}")
        } catch (err: Exception) {
            telemetry.recordNonFatal("GoogleSignIn", err)
            failAuth("Google Sign-In failed safely. You can continue with Email or Guest Mode.")
        }
    }

    override suspend fun logout(): Result<Unit> = withContext(Dispatchers.IO) {
        _sessionState.update { it.copy(isLoading = true, errorMessage = null) }
        secretStore.removeSecret(EncryptedSecretStore.KEY_AUTH_ACCESS_TOKEN)
        secretStore.removeSecret(EncryptedSecretStore.KEY_AUTH_REFRESH_TOKEN)

        runCatching {
            CredentialManager.create(appContext)
                .clearCredentialState(ClearCredentialStateRequest())
        }

        preferencesRepository.updateAuthSessionProfile(
            uid = "guest_local",
            provider = AuthProviderType.GUEST,
            isGuestMode = true,
            name = "Guest Explorer",
            email = ""
        )
        telemetry.logEvent(
            LocalAnalyticsAndCrashLogger.EVENT_AUTH_LOGOUT,
            LocalAnalyticsAndCrashLogger.CATEGORY_AUTH,
            "logout_to_guest"
        )
        _sessionState.update {
            it.copy(
                user = AuthUser(),
                isAuthenticated = false,
                isLoading = false,
                statusMessage = "Logged out. Local chats remain on this device in Guest Mode.",
                errorMessage = null
            )
        }
        Result.success(Unit)
    }

    override suspend fun deleteAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        _sessionState.update { it.copy(isLoading = true, errorMessage = null) }
        runCatching {
            CredentialManager.create(appContext)
                .clearCredentialState(ClearCredentialStateRequest())
        }
        telemetry.clearDiagnostics()
        productivityAndMemoryRepository.deleteAllUserDataAndResetAccount()
        secretStore.clearAllSecrets()

        _sessionState.update {
            it.copy(
                user = AuthUser(),
                isAuthenticated = false,
                isLoading = false,
                statusMessage = "Account and all local data permanently deleted.",
                errorMessage = null
            )
        }
        Result.success(Unit)
    }

    override fun getAccessToken(): String =
        secretStore.getSecret(EncryptedSecretStore.KEY_AUTH_ACCESS_TOKEN)

    override fun clearTransientMessages() {
        _sessionState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    private suspend fun performBackendAuthRequest(
        endpointPath: String,
        payload: JSONObject,
        fallbackName: String,
        fallbackEmail: String
    ): Result<AuthUser> {
        return runCatching {
            val request = Request.Builder()
                .url("$backendBaseUrl$endpointPath")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Auth endpoint returned HTTP ${response.code}")
                }
                val json = if (rawBody.isNotBlank()) JSONObject(rawBody) else JSONObject()
                val token = json.optString("access_token")
                    .ifBlank { json.optString("token") }
                    .ifBlank { secretStore.generateSessionToken() }
                val refreshToken = json.optString("refresh_token")
                val uid = json.optString("uid").ifBlank { "usr_${UUID.randomUUID().toString().take(10)}" }
                val name = json.optString("name").ifBlank { fallbackName }
                val email = json.optString("email").ifBlank { fallbackEmail }

                secretStore.putSecret(EncryptedSecretStore.KEY_AUTH_ACCESS_TOKEN, token)
                if (refreshToken.isNotBlank()) {
                    secretStore.putSecret(EncryptedSecretStore.KEY_AUTH_REFRESH_TOKEN, refreshToken)
                }
                preferencesRepository.updateAuthSessionProfile(
                    uid = uid,
                    provider = AuthProviderType.EMAIL,
                    isGuestMode = false,
                    name = name,
                    email = email
                )
                val user = AuthUser(
                    uid = uid,
                    displayName = name,
                    email = email,
                    provider = AuthProviderType.EMAIL,
                    isGuest = false
                )
                _sessionState.update {
                    it.copy(
                        user = user,
                        isAuthenticated = true,
                        isLoading = false,
                        statusMessage = "Signed in with Novexa Cloud.",
                        errorMessage = null
                    )
                }
                user
            }
        }
    }

    private fun failAuth(message: String): Result<AuthUser> {
        _sessionState.update {
            it.copy(isLoading = false, errorMessage = message, statusMessage = null)
        }
        return Result.failure(IllegalArgumentException(message))
    }

    private fun isValidEmail(email: String): Boolean =
        email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches()
}
