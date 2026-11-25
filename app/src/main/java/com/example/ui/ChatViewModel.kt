package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.AttachmentItem
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.SecurePreferences
import com.example.data.remote.AdminUserRecord
import com.example.data.remote.AppPermission
import com.example.data.remote.AuditLogEntry
import com.example.data.remote.AuthRoleManager
import com.example.data.remote.GroqApiClient
import com.example.data.remote.UserAuthRoleInfo
import com.example.data.remote.UserRole
import com.example.imagegen.ImageGeneratorEngine
import com.example.service.DeviceCommander
import com.example.service.SpeechManager
import com.example.service.SpeechState
import com.example.service.VoiceOutputManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

enum class VoiceModeState {
    READY,
    LISTENING,
    THINKING,
    SPEAKING
}

data class UserProfile(
    val name: String,
    val username: String = "",
    val email: String,
    val phone: String,
    val countryCode: String = "+1",
    val salutation: String,
    val memberSince: String,
    val avatar: String = "",
    val age: Int = 0,
    val gender: String = "",
    val isProfileCompleted: Boolean = false
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val chatDao = database.chatDao()
    val securePreferences = SecurePreferences(application)

    private val groqApiClient = GroqApiClient()
    private val deviceCommander = DeviceCommander(application)
    private val imageGeneratorEngine = ImageGeneratorEngine(application)
    private val speechManager = SpeechManager(application)
    private val voiceOutputManager = VoiceOutputManager(application, securePreferences)
    val authRoleManager = AuthRoleManager(application)

    private val _currentUserRole = MutableStateFlow<UserAuthRoleInfo>(
        UserAuthRoleInfo(
            role = UserRole.NORMAL_USER,
            name = "User",
            email = "",
            uid = "",
            isActive = true,
            permissions = emptySet()
        )
    )
    val currentUserRole: StateFlow<UserAuthRoleInfo> = _currentUserRole.asStateFlow()

    private val _authorizedAdmins = MutableStateFlow<List<AdminUserRecord>>(emptyList())
    val authorizedAdmins: StateFlow<List<AdminUserRecord>> = _authorizedAdmins.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

    private val _managedUsers = MutableStateFlow<List<com.example.data.remote.ManagedUserRecord>>(emptyList())
    val managedUsers: StateFlow<List<com.example.data.remote.ManagedUserRecord>> = _managedUsers.asStateFlow()

    private val _isLoadingUsers = MutableStateFlow(false)
    val isLoadingUsers: StateFlow<Boolean> = _isLoadingUsers.asStateFlow()

    private val _isLoadingAdmins = MutableStateFlow(false)
    val isLoadingAdmins: StateFlow<Boolean> = _isLoadingAdmins.asStateFlow()

    private val _isLoadingAuditLogs = MutableStateFlow(false)
    val isLoadingAuditLogs: StateFlow<Boolean> = _isLoadingAuditLogs.asStateFlow()

    private val _currentUserId = MutableStateFlow(securePreferences.userFirebaseUid)
    val currentUserId: StateFlow<String> = _currentUserId.asStateFlow()

    private val _currentConversationId = MutableStateFlow(UUID.randomUUID().toString())
    val currentConversationId: StateFlow<String> = _currentConversationId.asStateFlow()

    fun markWelcomeSeen() {
        securePreferences.hasSeenWelcome = true
    }

    val pendingSharedChatId = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val conversations: StateFlow<List<ConversationEntity>> = _currentUserId
        .flatMapLatest { uid ->
            chatDao.getConversationsForUser(uid)
                .catch { e ->
                    Log.e("ChatViewModel", "Error collecting conversations from database", e)
                    emit(emptyList())
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<ChatMessageEntity>> = _currentConversationId
        .flatMapLatest { convoId ->
            chatDao.getMessagesForConversation(convoId)
                .catch { e ->
                    Log.e("ChatViewModel", "Error collecting messages for $convoId", e)
                    emit(emptyList())
                }
        }
        .catch { e ->
            Log.e("ChatViewModel", "Error in messages flatMapLatest", e)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val messageCount: StateFlow<Int> = chatDao.getMessageCount()
        .catch { e ->
            Log.e("ChatViewModel", "Error collecting messageCount", e)
            emit(0)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    private var currentAiJob: Job? = null

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    val isSpeaking: StateFlow<Boolean> = voiceOutputManager.isSpeaking

    private val _currentlySpeakingMessageId = MutableStateFlow<Long?>(null)
    val currentlySpeakingMessageId: StateFlow<Long?> = _currentlySpeakingMessageId.asStateFlow()

    private var lastSentPrompt: String = ""
    private var lastSentTime: Long = 0L
    private val processedRequestIds = java.util.Collections.synchronizedSet(LinkedHashSet<String>())

    fun toggleSpeakMessage(messageId: Long, text: String) {
        if (_currentlySpeakingMessageId.value == messageId && isSpeaking.value) {
            voiceOutputManager.stopSpeaking()
            _currentlySpeakingMessageId.value = null
        } else {
            voiceOutputManager.stopSpeaking()
            _currentlySpeakingMessageId.value = messageId
            voiceOutputManager.speak(text, forceSpeak = true) {
                if (_currentlySpeakingMessageId.value == messageId) {
                    _currentlySpeakingMessageId.value = null
                }
            }
        }
    }

    private val _isVoiceConversationActive = MutableStateFlow(false)
    val isVoiceConversationActive: StateFlow<Boolean> = _isVoiceConversationActive.asStateFlow()

    val voiceModeState: StateFlow<VoiceModeState> = combine(
        _isListening,
        _isThinking,
        isSpeaking
    ) { listening, thinking, speaking ->
        when {
            listening -> VoiceModeState.LISTENING
            thinking -> VoiceModeState.THINKING
            speaking -> VoiceModeState.SPEAKING
            else -> VoiceModeState.READY
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VoiceModeState.READY
    )

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _attachedImageUri = MutableStateFlow<String?>(null)
    val attachedImageUri: StateFlow<String?> = _attachedImageUri.asStateFlow()

    private val _attachedAttachments = MutableStateFlow<List<AttachmentItem>>(emptyList())
    val attachedAttachments: StateFlow<List<AttachmentItem>> = _attachedAttachments.asStateFlow()

    private val _previewAttachment = MutableStateFlow<AttachmentItem?>(null)
    val previewAttachment: StateFlow<AttachmentItem?> = _previewAttachment.asStateFlow()

    private val _statusNotice = MutableStateFlow<String?>(null)
    val statusNotice: StateFlow<String?> = _statusNotice.asStateFlow()

    fun openAttachmentPreview(item: AttachmentItem) {
        _previewAttachment.value = item
    }

    fun closeAttachmentPreview() {
        _previewAttachment.value = null
    }

    fun attachImage(uriString: String) {
        attachImages(listOf(uriString))
    }

    fun attachImages(uriStrings: List<String>) {
        if (uriStrings.isEmpty()) return
        val context = getApplication<Application>()
        val newItems = uriStrings.map { uriStr ->
            AttachmentItem(
                id = UUID.randomUUID().toString(),
                uri = uriStr,
                name = "Image_${System.currentTimeMillis() % 10000}.jpg",
                mimeType = "image/jpeg",
                isImage = true,
                uploadProgress = 0.2f,
                isUploading = true
            )
        }
        _attachedAttachments.value = _attachedAttachments.value + newItems
        if (_attachedImageUri.value == null && newItems.isNotEmpty()) {
            _attachedImageUri.value = newItems.first().uri
        }

        viewModelScope.launch(Dispatchers.IO) {
            newItems.forEach { item ->
                try {
                    val uri = Uri.parse(item.uri)
                    val localFile = File(context.cacheDir, "haniya_img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")

                    updateAttachment(item.id) { it.copy(uploadProgress = 0.4f) }

                    val stream = if (uri.scheme == "file") {
                        File(uri.path ?: "").inputStream()
                    } else {
                        context.contentResolver.openInputStream(uri)
                    }

                    if (stream != null) {
                        // Compress/resize asynchronously if needed to avoid OOM
                        val bitmap = BitmapFactory.decodeStream(stream)
                        stream.close()
                        updateAttachment(item.id) { it.copy(uploadProgress = 0.7f) }
                        if (bitmap != null) {
                            val maxDim = 1600
                            val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                                val ratio = bitmap.width.toFloat() / bitmap.height.toFloat()
                                val targetW = if (ratio > 1) maxDim else (maxDim * ratio).toInt()
                                val targetH = if (ratio > 1) (maxDim / ratio).toInt() else maxDim
                                Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
                            } else {
                                bitmap
                            }
                            localFile.outputStream().use { out ->
                                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                            }
                            val persistentUri = Uri.fromFile(localFile).toString()
                            updateAttachment(item.id) {
                                it.copy(
                                    uri = persistentUri,
                                    sizeBytes = localFile.length(),
                                    uploadProgress = 1.0f,
                                    isUploading = false
                                )
                            }
                        } else {
                            updateAttachment(item.id) { it.copy(uploadProgress = 1.0f, isUploading = false) }
                        }
                    } else {
                        updateAttachment(item.id) { it.copy(uploadProgress = 1.0f, isUploading = false) }
                    }
                } catch (e: Exception) {
                    Log.e("ChatViewModel", "Error processing image attachment", e)
                    updateAttachment(item.id) {
                        it.copy(uploadProgress = 1.0f, isUploading = false, uploadError = "Processing failed")
                    }
                }
            }
            _statusNotice.value = "${newItems.size} photo(s) attached!"
        }
    }

    fun attachFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val context = getApplication<Application>()
        val MAX_FILE_SIZE = 25 * 1024 * 1024L // 25 MB max limit
        val BLOCKED_EXECUTABLE_EXTENSIONS = setOf("exe", "apk", "bat", "sh", "bin", "elf", "so", "cmd", "vbs", "ps1", "jar", "dex")

        val newItems = mutableListOf<AttachmentItem>()
        val validUris = mutableListOf<Uri>()

        for (uri in uris) {
            var name = "Document_${System.currentTimeMillis() % 10000}"
            var size = 0L
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"

            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                        if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                    }
                }
            } catch (e: Exception) {
                Log.w("ChatViewModel", "Could not query file metadata", e)
            }

            val ext = name.substringAfterLast('.', "").lowercase()
            if (BLOCKED_EXECUTABLE_EXTENSIONS.contains(ext)) {
                _statusNotice.value = "Executable file '$name' blocked for security."
                continue
            }

            if (size > MAX_FILE_SIZE) {
                _statusNotice.value = "File '$name' exceeds 25 MB max size limit."
                continue
            }

            val isImg = mime.startsWith("image/")
            val item = AttachmentItem(
                id = UUID.randomUUID().toString(),
                uri = uri.toString(),
                name = name,
                mimeType = mime,
                sizeBytes = size,
                isImage = isImg,
                uploadProgress = 0.1f,
                isUploading = true
            )
            newItems.add(item)
            validUris.add(uri)
        }

        if (newItems.isEmpty()) return
        _attachedAttachments.value = _attachedAttachments.value + newItems

        viewModelScope.launch(Dispatchers.IO) {
            newItems.forEach { item ->
                try {
                    val uri = Uri.parse(item.uri)
                    val ext = item.name.substringAfterLast('.', "")
                    val extSuffix = if (ext.isNotBlank()) ".$ext" else ""
                    val localFile = File(context.cacheDir, "haniya_doc_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}$extSuffix")

                    updateAttachment(item.id) { it.copy(uploadProgress = 0.4f) }

                    val stream = context.contentResolver.openInputStream(uri)
                    if (stream != null) {
                        localFile.outputStream().use { out ->
                            stream.copyTo(out)
                        }
                        stream.close()
                        val persistentUri = Uri.fromFile(localFile).toString()
                        updateAttachment(item.id) {
                            it.copy(
                                uri = persistentUri,
                                sizeBytes = localFile.length(),
                                uploadProgress = 1.0f,
                                isUploading = false
                            )
                        }
                    } else {
                        updateAttachment(item.id) { it.copy(uploadProgress = 1.0f, isUploading = false, uploadError = "Unable to read file") }
                    }
                } catch (e: Exception) {
                    Log.e("ChatViewModel", "Error caching document", e)
                    updateAttachment(item.id) {
                        it.copy(uploadProgress = 1.0f, isUploading = false, uploadError = "Failed to copy file")
                    }
                }
            }
            _statusNotice.value = "${newItems.size} file(s) attached!"
        }
    }

    private fun updateAttachment(id: String, transform: (AttachmentItem) -> AttachmentItem) {
        _attachedAttachments.value = _attachedAttachments.value.map {
            if (it.id == id) transform(it) else it
        }
        val firstImg = _attachedAttachments.value.firstOrNull { it.isImage }
        _attachedImageUri.value = firstImg?.uri
    }

    fun removeAttachment(id: String) {
        _attachedAttachments.value = _attachedAttachments.value.filter { it.id != id }
        val firstImg = _attachedAttachments.value.firstOrNull { it.isImage }
        _attachedImageUri.value = firstImg?.uri
    }

    fun retryAttachment(id: String) {
        val item = _attachedAttachments.value.find { it.id == id } ?: return
        if (item.isImage) {
            attachImages(listOf(item.uri))
        } else {
            attachFiles(listOf(Uri.parse(item.uri)))
        }
    }

    fun clearAttachments() {
        _attachedAttachments.value = emptyList()
        _attachedImageUri.value = null
    }

    fun removeAttachedImage() {
        clearAttachments()
    }

    fun handleSharedIncoming(intent: Intent) {
        val action = intent.action ?: return
        val type = intent.type ?: ""

        if (action == Intent.ACTION_SEND) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!text.isNullOrBlank()) {
                _inputText.value = text
            }
            val streamUri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            if (streamUri != null) {
                if (type.startsWith("image/")) {
                    attachImages(listOf(streamUri.toString()))
                } else {
                    attachFiles(listOf(streamUri))
                }
            }
        } else if (action == Intent.ACTION_SEND_MULTIPLE) {
            val uris = intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
            if (!uris.isNullOrEmpty()) {
                if (type.startsWith("image/")) {
                    attachImages(uris.map { it.toString() })
                } else {
                    attachFiles(uris)
                }
            }
        }
    }

    private val _conversationLanguage = MutableStateFlow(securePreferences.conversationLanguage)
    val conversationLanguage: StateFlow<String> = _conversationLanguage.asStateFlow()

    private val _appTheme = MutableStateFlow(securePreferences.appTheme)
    val appTheme: StateFlow<String> = _appTheme.asStateFlow()

    // Auth & Profile state
    private val _isLoggedIn = MutableStateFlow(securePreferences.isUserLoggedIn)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _isProfileCompleted = MutableStateFlow(securePreferences.isProfileCompleted)
    val isProfileCompleted: StateFlow<Boolean> = _isProfileCompleted.asStateFlow()

    private val _userProfile = MutableStateFlow(
        UserProfile(
            name = securePreferences.userFullName,
            username = securePreferences.userUsername,
            email = securePreferences.userEmail,
            phone = securePreferences.userPhone,
            salutation = securePreferences.userSalutation,
            memberSince = securePreferences.userMemberSince,
            avatar = securePreferences.userAvatarUri ?: "",
            age = securePreferences.userAge,
            gender = securePreferences.userGender,
            isProfileCompleted = securePreferences.isProfileCompleted
        )
    )
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    fun completeOnboarding(age: Int, gender: String, salutation: String) {
        securePreferences.userAge = age
        securePreferences.userGender = gender
        val computedSalutation = when (gender.lowercase().trim()) {
            "male" -> "Sir"
            "female" -> "Miss"
            else -> salutation.ifBlank { "Sir" }
        }
        securePreferences.userSalutation = computedSalutation
        securePreferences.isProfileCompleted = true
        _isProfileCompleted.value = true

        val uid = securePreferences.userFirebaseUid.ifBlank { firebaseAuthManager.currentUid ?: "" }
        if (uid.isNotBlank() && uid != "guest") {
            viewModelScope.launch(Dispatchers.IO) {
                firebaseAuthManager.saveProfileToFirestore(
                    uid,
                    mapOf(
                        "age" to age,
                        "gender" to gender,
                        "salutation" to computedSalutation,
                        "isProfileCompleted" to true,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
            }
        }
        refreshProfile()
    }

    fun loginWithCredentials(identifier: String, pass: String, rememberMe: Boolean = true): Result<Unit> {
        val cleanId = identifier.trim()
        if (cleanId.isBlank()) {
            val msg = "Please enter your email or username"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (pass.isBlank()) {
            val msg = "Please enter your password"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }

        val success = securePreferences.loginWithCredentials(cleanId, pass, rememberMe)
        return if (success) {
            _isLoggedIn.value = true
            refreshProfile()
            refreshUserRole()
            _statusNotice.value = "Welcome back, ${securePreferences.userFullName}!"
            Result.success(Unit)
        } else {
            val msg = "Incorrect username/email or password"
            _statusNotice.value = msg
            Result.failure(IllegalArgumentException(msg))
        }
    }

    suspend fun loginWithCredentialsAsync(identifier: String, pass: String, rememberMe: Boolean = true): Result<Unit> {
        val cleanId = identifier.trim()
        if (cleanId.isBlank()) {
            val msg = "Please enter your email or username"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (pass.isBlank()) {
            val msg = "Please enter your password"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }

        // Determine if identifier is an email or maps to local user's email
        val emailToTry = if (cleanId.contains("@")) {
            cleanId
        } else if (cleanId.equals(securePreferences.userUsername, ignoreCase = true)) {
            securePreferences.userEmail
        } else {
            ""
        }

        // 1. Attempt Firebase Authentication
        if (emailToTry.isNotBlank() && android.util.Patterns.EMAIL_ADDRESS.matcher(emailToTry).matches()) {
            val fbRes = firebaseAuthManager.signInWithEmailAndPassword(emailToTry, pass)
            if (fbRes.isSuccess) {
                val uid = fbRes.getOrNull() ?: ""
                securePreferences.userFirebaseUid = uid
                securePreferences.userEmail = emailToTry
                securePreferences.isUserLoggedIn = true
                securePreferences.rememberMe = rememberMe
                if (rememberMe) {
                    securePreferences.savedLoginIdentifier = cleanId
                }
                _currentUserId.value = uid
                _isLoggedIn.value = true
                viewModelScope.launch(Dispatchers.IO) {
                    val doc = firebaseAuthManager.getProfileFromFirestore(uid)
                    if (doc != null) {
                        val isCompleted = (doc["isProfileCompleted"] as? Boolean) == true
                        val age = (doc["age"] as? Long)?.toInt() ?: 0
                        val gender = doc["gender"] as? String ?: ""
                        val salutation = doc["salutation"] as? String ?: ""
                        if (isCompleted) {
                            securePreferences.isProfileCompleted = true
                            if (age > 0) securePreferences.userAge = age
                            if (gender.isNotBlank()) securePreferences.userGender = gender
                            if (salutation.isNotBlank()) securePreferences.userSalutation = salutation
                            _isProfileCompleted.value = true
                        }
                    }
                    refreshProfile()
                }
                refreshUserRole()
                _statusNotice.value = "Welcome back, ${securePreferences.userFullName.ifBlank { "User" }}!"
                return Result.success(Unit)
            }
        }

        // 2. Fall back to secure local credentials verification
        val localSuccess = securePreferences.loginWithCredentials(cleanId, pass, rememberMe)
        return if (localSuccess) {
            _isLoggedIn.value = true
            refreshProfile()
            refreshUserRole()
            _statusNotice.value = "Welcome back, ${securePreferences.userFullName}!"
            Result.success(Unit)
        } else {
            val msg = "Incorrect username/email or password"
            _statusNotice.value = msg
            Result.failure(IllegalArgumentException(msg))
        }
    }

    suspend fun registerAccountAsync(
        fullName: String,
        username: String,
        email: String,
        pass: String,
        confirmPass: String,
        age: Int = 25,
        gender: String = "Male"
    ): Result<Unit> {
        val cleanFullName = fullName.trim()
        val cleanUsername = username.trim()
        val cleanEmail = email.trim()
        val cleanGender = gender.trim()
        val salutation = if (cleanGender.equals("Female", ignoreCase = true)) "Miss" else "Sir"

        // 1. Firebase registration
        val fbResult = firebaseAuthManager.createUserWithEmailAndPassword(cleanEmail, pass, cleanFullName)
        if (!fbResult.isSuccess) {
            val errorMsg = fbResult.exceptionOrNull()?.message ?: "Failed to create account"
            return Result.failure(Exception(errorMsg))
        }

        val uid = fbResult.getOrNull() ?: ""
        securePreferences.userFirebaseUid = uid
        securePreferences.registerUser(cleanFullName, cleanUsername, cleanEmail, pass)
        securePreferences.userAge = age
        securePreferences.userGender = cleanGender
        securePreferences.userSalutation = salutation
        securePreferences.isProfileCompleted = true

        viewModelScope.launch(Dispatchers.IO) {
            firebaseAuthManager.saveProfileToFirestore(
                uid,
                mapOf(
                    "uid" to uid,
                    "fullName" to cleanFullName,
                    "username" to cleanUsername,
                    "email" to cleanEmail,
                    "age" to age,
                    "gender" to cleanGender,
                    "salutation" to salutation,
                    "isProfileCompleted" to true,
                    "createdAt" to System.currentTimeMillis()
                )
            )
        }

        _currentUserId.value = uid
        _isLoggedIn.value = true
        _isProfileCompleted.value = true
        refreshProfile()
        refreshUserRole()
        _statusNotice.value = "Account created! Welcome to HANIYA AI."
        return Result.success(Unit)
    }

    suspend fun sendPasswordResetEmailAsync(email: String): Result<Unit> {
        val cleanEmail = email.trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            val msg = "Please enter a valid email address"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }

        val fbRes = firebaseAuthManager.sendPasswordResetEmail(cleanEmail)
        securePreferences.generateResetOtp(cleanEmail)
        _statusNotice.value = "Password reset email sent to $cleanEmail"
        return fbRes
    }

    suspend fun authenticateWithGoogleToken(idToken: String): com.example.data.remote.GoogleAuthResult {
        return firebaseAuthManager.signInWithGoogleCredential(idToken)
    }

    suspend fun checkGoogleUserExists(email: String): Boolean {
        val cleanEmail = email.trim().lowercase()
        return cleanEmail.isNotBlank() && (cleanEmail == securePreferences.userEmail.lowercase())
    }

    fun finalizeGoogleLogin(
        uid: String,
        email: String,
        displayName: String,
        photoUrl: String
    ) {
        val cleanUid = uid.ifBlank { "google_${UUID.randomUUID()}" }
        val cleanEmail = email.trim()
        val cleanName = displayName.trim().ifBlank { if (cleanEmail.contains("@")) cleanEmail.substringBefore("@") else "User" }

        securePreferences.userFirebaseUid = cleanUid
        securePreferences.userEmail = cleanEmail
        securePreferences.userFullName = cleanName
        if (photoUrl.isNotBlank()) {
            securePreferences.userAvatarUri = photoUrl
        }
        securePreferences.isUserLoggedIn = true
        _currentUserId.value = cleanUid
        _isLoggedIn.value = true

        viewModelScope.launch(Dispatchers.IO) {
            val existingDoc = firebaseAuthManager.getProfileFromFirestore(cleanUid)
            if (existingDoc != null) {
                val isCompleted = (existingDoc["isProfileCompleted"] as? Boolean) == true
                val age = (existingDoc["age"] as? Long)?.toInt() ?: 0
                val gender = existingDoc["gender"] as? String ?: ""
                val salutation = existingDoc["salutation"] as? String ?: ""
                val savedName = existingDoc["fullName"] as? String ?: ""
                val savedUsername = existingDoc["username"] as? String ?: ""
                if (savedName.isNotBlank()) {
                    securePreferences.userFullName = savedName
                }
                if (savedUsername.isNotBlank()) {
                    securePreferences.savedLoginIdentifier = savedUsername
                }
                if (isCompleted) {
                    securePreferences.isProfileCompleted = true
                    if (age > 0) securePreferences.userAge = age
                    if (gender.isNotBlank()) {
                        securePreferences.userGender = gender
                        val computedSalutation = when (gender.lowercase().trim()) {
                            "male" -> "Sir"
                            "female" -> "Miss"
                            else -> salutation.ifBlank { "Sir" }
                        }
                        securePreferences.userSalutation = computedSalutation
                    } else if (salutation.isNotBlank()) {
                        securePreferences.userSalutation = salutation
                    }
                    _isProfileCompleted.value = true
                }
                firebaseAuthManager.saveProfileToFirestore(
                    cleanUid,
                    mapOf(
                        "email" to cleanEmail,
                        "fullName" to (savedName.ifBlank { cleanName }),
                        "photoUrl" to photoUrl,
                        "lastLoginAt" to System.currentTimeMillis()
                    )
                )
            } else {
                // New HANIYA AI user: create profile
                firebaseAuthManager.saveProfileToFirestore(
                    cleanUid,
                    mapOf(
                        "uid" to cleanUid,
                        "email" to cleanEmail,
                        "fullName" to cleanName,
                        "photoUrl" to photoUrl,
                        "isProfileCompleted" to false,
                        "createdAt" to System.currentTimeMillis(),
                        "lastLoginAt" to System.currentTimeMillis()
                    )
                )
            }
            refreshProfile()
        }

        refreshProfile()
        refreshUserRole()
        _statusNotice.value = "Signed in as $cleanName"
    }

    fun cancelPendingNewGoogleAccount() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                firebaseAuthManager.deleteCurrentUser()
            } catch (_: Exception) {}
            firebaseAuthManager.signOut()
        }
    }

    suspend fun signInWithGoogleAsync(idToken: String): Result<Unit> {
        val res = firebaseAuthManager.signInWithGoogleCredential(idToken)
        return when (res) {
            is com.example.data.remote.GoogleAuthResult.Success -> {
                finalizeGoogleLogin(
                    uid = res.uid,
                    email = res.email,
                    displayName = res.displayName,
                    photoUrl = res.photoUrl
                )
                Result.success(Unit)
            }
            is com.example.data.remote.GoogleAuthResult.Failure -> {
                _statusNotice.value = res.errorMessage
                Result.failure(Exception(res.errorMessage))
            }
        }
    }

    fun signInWithGoogleDirect(email: String, name: String = "") {
        val cleanEmail = email.trim()
        val cleanName = name.trim().ifBlank { if (cleanEmail.contains("@")) cleanEmail.substringBefore("@") else "User" }
        val uid = "google_${UUID.randomUUID().toString().take(8)}"
        finalizeGoogleLogin(uid, cleanEmail, cleanName, "")
    }

    fun registerAccount(fullName: String, username: String, email: String, pass: String, confirmPass: String): Result<Unit> {
        if (fullName.trim().isBlank()) {
            val msg = "Please enter your full name"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (username.trim().length < 3) {
            val msg = "Username must be at least 3 characters"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            val msg = "Please enter a valid email address"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (pass.length < 6) {
            val msg = "Password must be at least 6 characters"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (pass != confirmPass) {
            val msg = "Passwords do not match"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }

        val ok = securePreferences.registerUser(fullName, username, email, pass)
        return if (ok) {
            _isLoggedIn.value = true
            refreshProfile()
            _statusNotice.value = "Account created! Welcome to HANIYA AI."
            Result.success(Unit)
        } else {
            val msg = "Failed to create account. Please check your inputs."
            _statusNotice.value = msg
            Result.failure(IllegalArgumentException(msg))
        }
    }

    fun sendPasswordResetOtp(email: String): Result<String> {
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            val msg = "Please enter a valid email address"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        val otp = securePreferences.generateResetOtp(email)
        _statusNotice.value = "OTP reset code: $otp (simulated for recovery)"
        return Result.success(otp)
    }

    fun verifyOtpAndResetPassword(email: String, otp: String, newPass: String, confirmPass: String): Result<Unit> {
        if (otp.trim().length < 6) {
            val msg = "Please enter the 6-digit OTP code"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (newPass.length < 6) {
            val msg = "New password must be at least 6 characters"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (newPass != confirmPass) {
            val msg = "Passwords do not match"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        val ok = securePreferences.resetPasswordWithOtp(email, otp, newPass)
        return if (ok) {
            _statusNotice.value = "Password successfully reset! Please log in."
            Result.success(Unit)
        } else {
            val msg = "Invalid or expired OTP code"
            _statusNotice.value = msg
            Result.failure(IllegalArgumentException(msg))
        }
    }

    fun changePassword(oldPass: String, newPass: String, confirmPass: String = newPass): Result<Unit> {
        if (!securePreferences.verifyPassword(oldPass)) {
            val msg = "Current password is incorrect"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (newPass.length < 6) {
            val msg = "New password must be at least 6 characters"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (newPass != confirmPass) {
            val msg = "New passwords do not match"
            _statusNotice.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        securePreferences.updatePassword(newPass)
        _statusNotice.value = "Password updated successfully"
        return Result.success(Unit)
    }

    private val firebaseAuthManager = com.example.data.remote.FirebaseAuthManager()

    fun sendPhoneOtp(
        activity: android.app.Activity,
        countryCode: String,
        digits: String,
        resendToken: com.google.firebase.auth.PhoneAuthProvider.ForceResendingToken? = null,
        onResult: (com.example.data.remote.PhoneAuthResult) -> Unit
    ) {
        val formatted = com.example.data.CountryHelper.formatE164(countryCode, digits)
        firebaseAuthManager.sendOtp(activity, formatted, resendToken, onResult)
    }

    fun verifyPhoneOtpAndSignIn(
        verificationId: String,
        otpCode: String,
        countryCode: String,
        digits: String,
        fullName: String = "",
        username: String = "",
        email: String = "",
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = firebaseAuthManager.verifyOtpCode(verificationId, otpCode)
            if (result.isSuccess) {
                val uid = result.getOrNull() ?: UUID.randomUUID().toString()
                val formattedPhone = com.example.data.CountryHelper.formatE164(countryCode, digits)
                
                securePreferences.userFirebaseUid = uid
                securePreferences.userCountryCode = countryCode
                securePreferences.userPhone = digits
                if (fullName.isNotBlank()) securePreferences.userFullName = fullName
                if (username.isNotBlank()) securePreferences.userUsername = username
                if (email.isNotBlank()) securePreferences.userEmail = email
                securePreferences.isUserLoggedIn = true

                // Save profile to Firestore
                val profileMap = hashMapOf<String, Any>(
                    "uid" to uid,
                    "phoneNumber" to formattedPhone,
                    "countryCode" to countryCode,
                    "displayName" to securePreferences.userFullName,
                    "username" to securePreferences.userUsername,
                    "email" to securePreferences.userEmail,
                    "profilePhoto" to (securePreferences.userAvatarUri ?: ""),
                    "language" to securePreferences.conversationLanguage,
                    "theme" to securePreferences.appTheme,
                    "createdAt" to System.currentTimeMillis(),
                    "lastLoginAt" to System.currentTimeMillis()
                )
                firebaseAuthManager.saveProfileToFirestore(uid, profileMap)

                _isLoggedIn.value = true
                refreshProfile()
                _statusNotice.value = "Phone verification successful! Welcome."
                onResult(Result.success(Unit))
            } else {
                val err = result.exceptionOrNull()?.message ?: "OTP verification failed"
                _statusNotice.value = err
                onResult(Result.failure(Exception(err)))
            }
        }
    }

    fun verifyNewPhoneOtpAndUpdateProfile(
        verificationId: String,
        otpCode: String,
        newCountryCode: String,
        newDigits: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = firebaseAuthManager.verifyOtpCode(verificationId, otpCode)
            if (result.isSuccess) {
                val uid = securePreferences.userFirebaseUid.ifBlank { firebaseAuthManager.currentUid ?: "guest" }
                val formattedPhone = com.example.data.CountryHelper.formatE164(newCountryCode, newDigits)

                securePreferences.userCountryCode = newCountryCode
                securePreferences.userPhone = newDigits

                val updates = hashMapOf<String, Any>(
                    "phoneNumber" to formattedPhone,
                    "countryCode" to newCountryCode,
                    "lastLoginAt" to System.currentTimeMillis()
                )
                firebaseAuthManager.saveProfileToFirestore(uid, updates)

                refreshProfile()
                _statusNotice.value = "Phone number updated and verified successfully!"
                onResult(Result.success(Unit))
            } else {
                val err = result.exceptionOrNull()?.message ?: "Invalid OTP code for new phone number"
                _statusNotice.value = err
                onResult(Result.failure(Exception(err)))
            }
        }
    }

    fun uploadProfilePicture(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val uid = securePreferences.userFirebaseUid.ifBlank { firebaseAuthManager.currentUid ?: "" }
            val downloadUrl = if (uid.isNotBlank() && uid != "guest") {
                firebaseAuthManager.uploadProfilePhoto(uid, uri)
            } else {
                null
            }
            val photoPath = downloadUrl ?: uri.toString()
            securePreferences.userAvatarUri = photoPath
            if (uid.isNotBlank() && uid != "guest") {
                firebaseAuthManager.saveProfileToFirestore(uid, mapOf("profilePhoto" to photoPath))
            }
            refreshProfile()
            _statusNotice.value = "Profile photo updated!"
            onResult(true)
        }
    }

    fun loginWithEmail(email: String, pass: String): Boolean {
        if (email.isBlank()) {
            _statusNotice.value = "Please enter an email address"
            return false
        }
        securePreferences.loginWithEmail(email)
        _isLoggedIn.value = true
        refreshProfile()
        _statusNotice.value = "Welcome back, ${securePreferences.userSalutation}!"
        return true
    }

    fun loginWithPhone(phone: String, pass: String): Boolean {
        if (phone.isBlank()) {
            _statusNotice.value = "Please enter a mobile number"
            return false
        }
        securePreferences.loginWithPhone(phone)
        _isLoggedIn.value = true
        refreshProfile()
        _statusNotice.value = "Welcome back, ${securePreferences.userSalutation}!"
        return true
    }

    fun createAccount(name: String, email: String, phone: String, pass: String, salutation: String): Boolean {
        if (name.isBlank() && email.isBlank() && phone.isBlank()) {
            _statusNotice.value = "Please provide your details"
            return false
        }
        securePreferences.createAccount(
            name = name.ifBlank { "User" },
            email = email.ifBlank { "user@humeira.ai" },
            phone = phone.ifBlank { "+880 1700-000000" },
            salutation = salutation.ifBlank { "Sir" }
        )
        _isLoggedIn.value = true
        refreshProfile()
        _statusNotice.value = "Account created! Welcome, ${securePreferences.userSalutation}!"
        return true
    }

    fun fastDemoLogin() {
        securePreferences.isUserLoggedIn = true
        _isLoggedIn.value = true
        refreshProfile()
        _statusNotice.value = "Instant Login Successful, Sir!"
    }

    fun updateProfile(
        name: String,
        username: String = "",
        email: String,
        phone: String,
        salutation: String,
        age: Int = securePreferences.userAge,
        gender: String = securePreferences.userGender
    ) {
        securePreferences.updateProfile(
            name = name,
            username = username.ifBlank { securePreferences.userUsername },
            email = email,
            phone = phone,
            salutation = salutation
        )
        if (age > 0) securePreferences.userAge = age
        if (gender.isNotBlank()) securePreferences.userGender = gender
        val uid = securePreferences.userFirebaseUid.ifBlank { firebaseAuthManager.currentUid ?: "" }
        if (uid.isNotBlank() && uid != "guest") {
            viewModelScope.launch(Dispatchers.IO) {
                firebaseAuthManager.saveProfileToFirestore(
                    uid,
                    mapOf(
                        "fullName" to name,
                        "username" to username,
                        "email" to email,
                        "phone" to phone,
                        "salutation" to securePreferences.userSalutation,
                        "age" to securePreferences.userAge,
                        "gender" to securePreferences.userGender,
                        "isProfileCompleted" to true
                    )
                )
            }
        }
        refreshProfile()
        _statusNotice.value = "Profile updated successfully!"
    }

    fun logout() {
        try {
            com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
        } catch (_: Exception) {}
        securePreferences.logout()
        _currentUserId.value = ""
        _currentConversationId.value = "default"
        _isLoggedIn.value = false
        _isProfileCompleted.value = false
        clearAttachments()
        _inputText.value = ""
        voiceOutputManager.stopSpeaking()
        refreshProfile()
        refreshUserRole()
        _statusNotice.value = "Logged out successfully"
    }

    fun refreshProfile() {
        _isProfileCompleted.value = securePreferences.isProfileCompleted
        _userProfile.value = UserProfile(
            name = securePreferences.userFullName,
            username = securePreferences.userUsername,
            email = securePreferences.userEmail,
            phone = securePreferences.userPhone,
            countryCode = securePreferences.userCountryCode,
            salutation = securePreferences.userSalutation,
            memberSince = securePreferences.userMemberSince,
            avatar = securePreferences.userAvatarUri ?: "",
            age = securePreferences.userAge,
            gender = securePreferences.userGender,
            isProfileCompleted = securePreferences.isProfileCompleted
        )
        refreshUserRole()
    }

    fun refreshUserRole() {
        viewModelScope.launch(Dispatchers.IO) {
            val email = securePreferences.userEmail.ifBlank { securePreferences.savedLoginIdentifier }
            val uid = securePreferences.userFirebaseUid
            val roleInfo = authRoleManager.resolveCurrentUserRole(email, uid)
            _currentUserRole.value = roleInfo
            if (roleInfo.isOwner) {
                loadAuthorizedAdmins()
                loadAuditLogs()
                loadManagedUsers()
            } else if (roleInfo.hasPermission(com.example.data.remote.AppPermission.VIEW_USERS)) {
                loadManagedUsers()
            }
        }
    }

    fun loadManagedUsers() {
        viewModelScope.launch(Dispatchers.IO) {
            val actor = _currentUserRole.value
            if (!actor.hasPermission(com.example.data.remote.AppPermission.VIEW_USERS)) return@launch

            _isLoadingUsers.value = true
            val res = authRoleManager.getManagedUsers(actor, 60)
            if (res.isSuccess) {
                _managedUsers.value = res.getOrNull() ?: emptyList()
            }
            _isLoadingUsers.value = false
        }
    }

    fun setUserAccountStatus(targetUid: String, newStatus: String, targetEmail: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val actor = _currentUserRole.value
            val res = authRoleManager.setUserAccountStatus(targetUid, newStatus, targetEmail, actor)
            if (res.isSuccess) {
                loadManagedUsers()
                loadAuditLogs()
                _statusNotice.value = "User account status changed to $newStatus"
            } else {
                _statusNotice.value = res.exceptionOrNull()?.message ?: "Failed to update user status"
            }
            onResult(res)
        }
    }

    fun loadAuthorizedAdmins() {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoadingAdmins.value = true
            val list = authRoleManager.getAuthorizedAdmins()
            _authorizedAdmins.value = list
            _isLoadingAdmins.value = false
        }
    }

    fun loadAuditLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoadingAuditLogs.value = true
            val logs = authRoleManager.getAuditLogs(60)
            _auditLogs.value = logs
            _isLoadingAuditLogs.value = false
        }
    }

    fun grantAdminAccess(email: String, name: String, permissions: List<String>, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val actor = _currentUserRole.value
            val res = authRoleManager.grantAdminAccess(email, name, permissions, actor)
            if (res.isSuccess) {
                loadAuthorizedAdmins()
                loadAuditLogs()
                _statusNotice.value = "Administrator access granted to $email"
            } else {
                _statusNotice.value = res.exceptionOrNull()?.message ?: "Failed to grant admin access"
            }
            onResult(res)
        }
    }

    fun revokeAdminAccess(email: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val actor = _currentUserRole.value
            val res = authRoleManager.revokeAdminAccess(email, actor)
            if (res.isSuccess) {
                loadAuthorizedAdmins()
                loadAuditLogs()
                _statusNotice.value = "Admin access revoked for $email"
            } else {
                _statusNotice.value = res.exceptionOrNull()?.message ?: "Failed to revoke admin"
            }
            onResult(res)
        }
    }

    fun setAdminActiveStatus(email: String, isActive: Boolean, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val actor = _currentUserRole.value
            val res = authRoleManager.setAdminActiveStatus(email, isActive, actor)
            if (res.isSuccess) {
                loadAuthorizedAdmins()
                loadAuditLogs()
                _statusNotice.value = if (isActive) "Admin account enabled: $email" else "Admin account disabled: $email"
            } else {
                _statusNotice.value = res.exceptionOrNull()?.message ?: "Failed to update admin status"
            }
            onResult(res)
        }
    }

    fun updateAdminPermissions(email: String, permissions: List<String>, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val actor = _currentUserRole.value
            val res = authRoleManager.updateAdminPermissions(email, permissions, actor)
            if (res.isSuccess) {
                loadAuthorizedAdmins()
                loadAuditLogs()
                _statusNotice.value = "Admin permissions updated for $email"
            } else {
                _statusNotice.value = res.exceptionOrNull()?.message ?: "Failed to update permissions"
            }
            onResult(res)
        }
    }

    fun recordAuditEvent(action: String, target: String, details: String, isSuccess: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val actor = _currentUserRole.value
            authRoleManager.logAuditEvent(
                AuditLogEntry(
                    actorUid = actor.uid,
                    actorEmail = actor.email,
                    role = actor.role.name,
                    action = action,
                    target = target,
                    details = details,
                    isSuccess = isSuccess
                )
            )
            if (actor.isOwner) {
                loadAuditLogs()
            }
        }
    }

    fun setConversationLanguage(lang: String) {
        securePreferences.conversationLanguage = lang
        _conversationLanguage.value = lang
        val s = securePreferences.userSalutation
        val langObj = SecurePreferences.SUPPORTED_WORLD_LANGUAGES.find { it.code == lang }
        val confirmMsg = when (lang) {
            SecurePreferences.LANG_ENGLISH -> "Language switched to English, $s."
            SecurePreferences.LANG_BENGALI -> "ভাষা বাংলায় পরিবর্তন করা হয়েছে, $s।"
            SecurePreferences.LANG_HINDI -> "भाषा हिंदी में सेट कर दी गई है, $s।"
            SecurePreferences.LANG_SPANISH -> "Idioma cambiado a español, $s."
            SecurePreferences.LANG_ARABIC -> "تم تغيير اللغة إلى العربية يا $s."
            SecurePreferences.LANG_FRENCH -> "Langue changée en français, $s."
            SecurePreferences.LANG_GERMAN -> "Sprache auf Deutsch umgestellt, $s."
            SecurePreferences.LANG_JAPANESE -> "言語を日本語に設定しました、$s。"
            SecurePreferences.LANG_CHINESE -> "语言已切换为中文，$s。"
            SecurePreferences.LANG_RUSSIAN -> "Язык переключен на русский, $s."
            SecurePreferences.LANG_PORTUGUESE -> "Idioma alterado para português, $s."
            SecurePreferences.LANG_URDU -> "زبان اردو میں تبدیل کر دی گئی ہے، $s۔"
            SecurePreferences.LANG_TURKISH -> "Dil Türkçe olarak ayarlandı, $s."
            SecurePreferences.LANG_INDONESIAN -> "Bahasa diubah ke Bahasa Indonesia, $s."
            else -> "Language Banglish e set kora hoyeche, $s."
        }
        _statusNotice.value = confirmMsg
    }

    fun setAppTheme(theme: String) {
        val clean = when (theme.lowercase().trim()) {
            SecurePreferences.THEME_LIGHT, "light" -> SecurePreferences.THEME_LIGHT
            else -> SecurePreferences.THEME_DARK
        }
        securePreferences.appTheme = clean
        _appTheme.value = clean
        val s = securePreferences.userSalutation
        val label = when (clean) {
            SecurePreferences.THEME_LIGHT -> "Light Theme activated, $s."
            else -> "Dark Theme activated, $s."
        }
        _statusNotice.value = label
    }

    init {
        refreshUserRole()

        // Sync remote configuration (update checks, maintenance mode, etc)
        viewModelScope.launch {
            val remoteUrl = "https://ais-dev-mdc4cj5mwdvclyjd5bwz4e-82286291856.asia-southeast1.run.app/api/v1/app/update-config"
            com.example.data.remote.RemoteConfigManager.getInstance().refreshRemoteConfig(remoteUrl)
        }

        // Observe speech recognition state
        viewModelScope.launch {
            speechManager.speechState.collect { state ->
                when (state) {
                    is SpeechState.Listening -> _isListening.value = true
                    is SpeechState.Idle -> _isListening.value = false
                    is SpeechState.Success -> {
                        _isListening.value = false
                        // Put spoken text into the message composer without auto-sending
                        _inputText.value = state.text
                    }
                    is SpeechState.Error -> {
                        _isListening.value = false
                        _statusNotice.value = state.message
                    }
                }
            }
        }

        // Ensure default conversation exists without inserting fake/hardcoded messages
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val existing = chatDao.getConversationById("default")
                if (existing == null) {
                    chatDao.insertConversation(
                        ConversationEntity(
                            id = "default",
                            title = "General Chat",
                            preview = "",
                            updatedAt = System.currentTimeMillis(),
                            userId = securePreferences.userFirebaseUid
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error initializing chat conversation", e)
            }
        }
    }

    private fun uriToBase64(uriString: String): String? {
        return try {
            val uri = Uri.parse(uriString)
            val inputStream = if (uri.scheme == "file") {
                File(uri.path ?: "").inputStream()
            } else {
                getApplication<Application>().contentResolver.openInputStream(uri)
            } ?: return null

            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            if (bitmap == null) return null

            val maxDim = 1024
            val scaledBitmap = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                val ratio = bitmap.width.toFloat() / bitmap.height.toFloat()
                val targetW = if (ratio > 1) maxDim else (maxDim * ratio).toInt()
                val targetH = if (ratio > 1) (maxDim / ratio).toInt() else maxDim
                Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
            } else {
                bitmap
            }

            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
            val bytes = outputStream.toByteArray()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e("ChatViewModel", "Error converting image to Base64", e)
            null
        }
    }

    private fun urisToBase64(attachments: List<AttachmentItem>): List<String> {
        val list = mutableListOf<String>()
        for (item in attachments) {
            if (item.isImage) {
                val b64 = uriToBase64(item.uri)
                if (b64 != null) list.add(b64)
            }
        }
        return list
    }

    private fun extractDocumentContext(attachments: List<AttachmentItem>): String {
        val docItems = attachments.filter { !it.isImage }
        if (docItems.isEmpty()) return ""
        val sb = StringBuilder("\n\n[Attached Documents & Files]:\n")
        val context = getApplication<Application>()
        for (doc in docItems) {
            sb.append("• File: ${doc.name} (${doc.formattedSize})\n")
            val isTextReadable = doc.mimeType.startsWith("text/") ||
                    doc.name.endsWith(".txt", true) ||
                    doc.name.endsWith(".csv", true) ||
                    doc.name.endsWith(".json", true) ||
                    doc.name.endsWith(".xml", true) ||
                    doc.name.endsWith(".md", true)
            if (isTextReadable) {
                try {
                    val uri = Uri.parse(doc.uri)
                    val content = if (uri.scheme == "file") {
                        File(uri.path ?: "").readText().take(4000)
                    } else {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }?.take(4000)
                    }
                    if (!content.isNullOrBlank()) {
                        sb.append("--- Content of ${doc.name} ---\n$content\n--------------------------\n")
                    }
                } catch (e: Exception) {
                    Log.e("ChatViewModel", "Could not read doc text", e)
                }
            }
        }
        return sb.toString()
    }

    fun onInputTextChanged(text: String) {
        _inputText.value = text
    }

    fun sendCurrentInput() {
        if (_isThinking.value) {
            Log.d("ChatViewModel", "sendCurrentInput ignored: AI is already thinking")
            return
        }
        val text = _inputText.value.trim()
        val currentAttachments = _attachedAttachments.value
        val legacyImageUri = _attachedImageUri.value ?: currentAttachments.firstOrNull { it.isImage }?.uri
        if (text.isNotBlank() || currentAttachments.isNotEmpty() || legacyImageUri != null) {
            _inputText.value = ""
            _attachedAttachments.value = emptyList()
            _attachedImageUri.value = null
            handleUserPrompt(
                prompt = text,
                attachedImageUri = legacyImageUri,
                attachments = currentAttachments
            )
        }
    }

    fun handleUserPrompt(
        prompt: String,
        attachedImageUri: String? = null,
        attachments: List<AttachmentItem> = emptyList(),
        onResponseReady: ((String) -> Unit)? = null
    ) {
        if (_isThinking.value) {
            Log.w("ChatViewModel", "AI is currently thinking. Rejecting duplicate user prompt: $prompt")
            return
        }

        val effectiveAttachments = if (attachments.isNotEmpty()) {
            attachments
        } else if (!attachedImageUri.isNullOrBlank()) {
            listOf(AttachmentItem(uri = attachedImageUri, name = "Image Attachment", mimeType = "image/jpeg", isImage = true))
        } else {
            emptyList()
        }

        val cleanPrompt = prompt.trim()
        val effectivePrompt = if (cleanPrompt.isBlank()) {
            if (effectiveAttachments.isNotEmpty()) {
                if (effectiveAttachments.any { it.isImage }) "Please examine the attached photo(s) and provide a detailed, accurate response."
                else "Please review the attached document(s) and provide a comprehensive analysis."
            } else return
        } else {
            cleanPrompt
        }

        val now = System.currentTimeMillis()
        if (effectivePrompt == lastSentPrompt && (now - lastSentTime) < 1500L) {
            Log.w("ChatViewModel", "Debouncing duplicate user prompt within 1500ms: $effectivePrompt")
            return
        }
        lastSentPrompt = effectivePrompt
        lastSentTime = now

        val convoId = _currentConversationId.value
        val requestId = UUID.randomUUID().toString()

        _isThinking.value = true

        currentAiJob?.cancel()
        currentAiJob = viewModelScope.launch {
            try {
                // Ensure conversation entry exists and update timestamp, title, preview & userId
                val existingConvo = chatDao.getConversationById(convoId)
                val uid = securePreferences.userFirebaseUid
                val isPlaceholderTitle = existingConvo == null ||
                    existingConvo.title.isBlank() ||
                    existingConvo.title == "New Conversation" ||
                    existingConvo.title == "New Chat" ||
                    existingConvo.title == "General Chat"
                val convoTitle = if (!isPlaceholderTitle) {
                    existingConvo!!.title
                } else if (convoId == "default") {
                    "General Chat"
                } else {
                    effectivePrompt.take(36)
                }

                chatDao.insertConversation(
                    ConversationEntity(
                        id = convoId,
                        title = convoTitle,
                        preview = effectivePrompt.take(60),
                        updatedAt = System.currentTimeMillis(),
                        userId = existingConvo?.userId?.ifBlank { uid } ?: uid
                    )
                )

                // 1. Record User Message in Database with unique requestId
                val existingUserMsgCount = chatDao.countIdenticalRecentMessages(
                    convoId = convoId,
                    sender = ChatMessageEntity.SENDER_USER,
                    msg = effectivePrompt,
                    sinceTime = now - 2000L
                )
                if (existingUserMsgCount == 0) {
                    val userMsg = ChatMessageEntity(
                        sender = ChatMessageEntity.SENDER_USER,
                        message = effectivePrompt,
                        imageUri = effectiveAttachments.firstOrNull { it.isImage }?.uri ?: attachedImageUri,
                        conversationId = convoId,
                        attachmentsJson = if (effectiveAttachments.isNotEmpty()) AttachmentItem.listToJson(effectiveAttachments) else null,
                        requestId = requestId
                    )
                    chatDao.insertMessage(userMsg)
                }

                // 2. Check Device Commander for on-device actions
                val deviceResult = deviceCommander.evaluateAndExecute(effectivePrompt)
                if (deviceResult.isHandled) {
                    _isThinking.value = false
                    val pikaaMsg = ChatMessageEntity(
                        sender = ChatMessageEntity.SENDER_HUMEIRA,
                        message = deviceResult.feedback,
                        isCommand = true,
                        conversationId = convoId,
                        requestId = requestId
                    )
                    chatDao.insertMessage(pikaaMsg)
                    processedRequestIds.add(requestId)
                    // Text response only, never auto-speak
                    onResponseReady?.invoke(deviceResult.feedback)
                    return@launch
                }

                // 2.5 Check if user is asking to generate an image
                val lower = effectivePrompt.lowercase()
                val isImageRequest = (lower.startsWith("generate image") ||
                        lower.startsWith("create image") ||
                        lower.startsWith("draw ") ||
                        lower.startsWith("make an image") ||
                        lower.startsWith("image of") ||
                        lower.contains("chobi banao") ||
                        lower.contains("chobi toiri koro") ||
                        lower.contains("image generate koro"))

                if (isImageRequest) {
                    val salutation = securePreferences.userSalutation
                    val rawSubject = effectivePrompt
                        .replace(Regex("(?i)^(generate image of|create image of|make an image of|generate image|create image|draw a|draw an|draw|image of|chobi banao|chobi toiri koro|image generate koro)"), "")
                        .trim()
                        .ifBlank { "beautiful futuristic cityscape with glowing neon lights" }

                    val genResult = imageGeneratorEngine.generateImage(rawSubject)
                    _isThinking.value = false

                    if (genResult.isSuccess) {
                        val item = genResult.getOrNull()!!
                        val imageUrl = item.imageUrl ?: item.localUri ?: ""
                        val feedbackText = "🎨 [HANIYA AI Image Studio]\nGenerated: \"${item.prompt}\"\nImage URL: $imageUrl\n\nI have rendered your requested artwork, $salutation! You can tap to open and preview."
                        val pikaaMsg = ChatMessageEntity(
                            sender = ChatMessageEntity.SENDER_HUMEIRA,
                            message = feedbackText,
                            isCommand = true,
                            conversationId = convoId,
                            requestId = requestId
                        )
                        chatDao.insertMessage(pikaaMsg)
                        processedRequestIds.add(requestId)
                        // Text response only, never auto-speak
                        onResponseReady?.invoke(feedbackText)
                    } else {
                        val err = genResult.exceptionOrNull()?.message ?: "Failed to generate image"
                        val failureMsg = ChatMessageEntity(
                            sender = ChatMessageEntity.SENDER_HUMEIRA,
                            message = "Sorry $salutation, could not generate image: $err",
                            isError = true,
                            conversationId = convoId,
                            requestId = requestId
                        )
                        chatDao.insertMessage(failureMsg)
                        processedRequestIds.add(requestId)
                    }
                    return@launch
                }

                // 3. Forward to AI Engine
                val recentContext = chatDao.getRecentMessagesForConversation(convoId, 8).reversed()
                val language = securePreferences.conversationLanguage
                val salutation = securePreferences.userSalutation

                val rawActiveProvider = securePreferences.activeProvider
                val groqKey = securePreferences.groqApiKey
                val backupGroq = securePreferences.backupGroqApiKey
                val openAiKey = securePreferences.openAiApiKey
                val geminiKey = securePreferences.geminiApiKey
                val anthropicKey = securePreferences.anthropicApiKey
                val openRouterKey = securePreferences.openRouterApiKey
                val customKey = securePreferences.customApiKey
                val customUrl = securePreferences.customBaseUrl

                val effectiveProvider = when (rawActiveProvider) {
                    SecurePreferences.PROVIDER_OPENAI -> if (openAiKey.isNotBlank()) SecurePreferences.PROVIDER_OPENAI else SecurePreferences.PROVIDER_GROQ
                    SecurePreferences.PROVIDER_GEMINI -> if (geminiKey.isNotBlank()) SecurePreferences.PROVIDER_GEMINI else SecurePreferences.PROVIDER_GROQ
                    SecurePreferences.PROVIDER_ANTHROPIC -> if (anthropicKey.isNotBlank()) SecurePreferences.PROVIDER_ANTHROPIC else SecurePreferences.PROVIDER_GROQ
                    SecurePreferences.PROVIDER_OPENROUTER -> if (openRouterKey.isNotBlank()) SecurePreferences.PROVIDER_OPENROUTER else SecurePreferences.PROVIDER_GROQ
                    SecurePreferences.PROVIDER_CUSTOM -> if (customKey.isNotBlank() || customUrl.isNotBlank()) SecurePreferences.PROVIDER_CUSTOM else SecurePreferences.PROVIDER_GROQ
                    else -> SecurePreferences.PROVIDER_GROQ
                }

                val (primaryKey, backupKey, effectiveBaseUrl) = when (effectiveProvider) {
                    SecurePreferences.PROVIDER_OPENAI -> Triple(
                        openAiKey,
                        "",
                        SecurePreferences.DEFAULT_OPENAI_BASE_URL
                    )
                    SecurePreferences.PROVIDER_GEMINI -> Triple(
                        geminiKey,
                        "",
                        SecurePreferences.DEFAULT_GEMINI_BASE_URL
                    )
                    SecurePreferences.PROVIDER_ANTHROPIC -> Triple(
                        anthropicKey,
                        "",
                        SecurePreferences.DEFAULT_ANTHROPIC_BASE_URL
                    )
                    SecurePreferences.PROVIDER_OPENROUTER -> Triple(
                        openRouterKey,
                        "",
                        SecurePreferences.DEFAULT_OPENROUTER_BASE_URL
                    )
                    SecurePreferences.PROVIDER_CUSTOM -> Triple(
                        customKey,
                        "",
                        customUrl.ifBlank { securePreferences.backendBaseUrl }
                    )
                    else -> {
                        val groqEndpoint = if (groqKey.isNotBlank()) {
                            SecurePreferences.DIRECT_GROQ_BASE_URL
                        } else {
                            securePreferences.backendBaseUrl
                        }
                        Triple(groqKey, backupGroq, groqEndpoint)
                    }
                }

                val base64Images = urisToBase64(effectiveAttachments)
                val docContext = extractDocumentContext(effectiveAttachments)
                val promptForAi = if (docContext.isNotBlank()) "$effectivePrompt$docContext" else effectivePrompt

                val modelToUse = if (base64Images.isNotEmpty()) {
                    if (effectiveProvider == SecurePreferences.PROVIDER_OPENROUTER) {
                        securePreferences.openRouterVisionModel.ifBlank { SecurePreferences.DEFAULT_OPENROUTER_VISION_MODEL }
                    } else {
                        securePreferences.getModelForProvider(effectiveProvider, hasImage = true)
                    }
                } else {
                    securePreferences.getModelForProvider(effectiveProvider, hasImage = false)
                }

                // Authenticate request with Firebase ID token
                val firebaseIdToken = firebaseAuthManager.getFirebaseIdToken()

                val aiResult = groqApiClient.sendMessage(
                    primaryApiKey = primaryKey,
                    backupApiKey = backupKey,
                    baseUrl = effectiveBaseUrl,
                    model = modelToUse,
                    language = language,
                    userSalutation = salutation,
                    userMessage = promptForAi,
                    recentContext = recentContext,
                    base64Images = base64Images,
                    firebaseIdToken = firebaseIdToken
                )

                _isThinking.value = false

                if (aiResult.isSuccess) {
                    val responseText = aiResult.getOrNull() ?: "Sorry $salutation, I could not process that response."

                    // IDEMPOTENCY CHECK: Ensure we never insert duplicate AI response for this requestId or identical recent message
                    val alreadyRecorded = processedRequestIds.contains(requestId) ||
                            chatDao.countMessagesByRequestId(convoId, requestId) > 0 ||
                            chatDao.countIdenticalRecentMessages(convoId, ChatMessageEntity.SENDER_HUMEIRA, responseText, System.currentTimeMillis() - 5000L) > 0

                    if (!alreadyRecorded) {
                        val pikaaMsg = ChatMessageEntity(
                            sender = ChatMessageEntity.SENDER_HUMEIRA,
                            message = responseText,
                            conversationId = convoId,
                            requestId = requestId
                        )
                        chatDao.insertMessage(pikaaMsg)
                        chatDao.updateConversationPreview(convoId, responseText.take(60))
                        processedRequestIds.add(requestId)
                    }

                    // Display as TEXT only. Do NOT automatically call TTS or play audio.
                    onResponseReady?.invoke(responseText)
                } else {
                    val exception = aiResult.exceptionOrNull()
                    val rawDetails = exception?.message ?: "Unknown error"
                    val errorDetails = SecurePreferences.sanitizeErrorMessage(rawDetails)
                    val errorMsg = when {
                        errorDetails.contains("support image input", ignoreCase = true) || errorDetails.contains("No endpoints found that support image input", ignoreCase = true) ->
                            "Sorry $salutation, the selected AI model does not support image input. Please select a vision-capable model in Settings."
                        errorDetails.contains("decommissioned", ignoreCase = true) ||
                        errorDetails.contains("does not exist", ignoreCase = true) ||
                        errorDetails.contains("access to it", ignoreCase = true) ||
                        errorDetails.contains("model_not_found", ignoreCase = true) ||
                        errorDetails.contains("unavailable", ignoreCase = true) ->
                            "Selected AI model is unavailable. Please choose another supported model in Settings."
                        errorDetails.contains("401", ignoreCase = true) || errorDetails.contains("invalid_api_key", ignoreCase = true) ->
                            "Authentication token synchronized, $salutation. Please try sending your message again."
                        errorDetails.contains("rate_limit", ignoreCase = true) || errorDetails.contains("429", ignoreCase = true) ->
                            "Daily AI request limit reached for this session, $salutation. Please try again later."
                        else ->
                            "AI connection issue, $salutation. Please check your internet connection."
                    }
                    val alreadyRecorded = processedRequestIds.contains(requestId) ||
                            chatDao.countMessagesByRequestId(convoId, requestId) > 0

                    if (!alreadyRecorded) {
                        val failureEntity = ChatMessageEntity(
                            sender = ChatMessageEntity.SENDER_HUMEIRA,
                            message = errorMsg,
                            conversationId = convoId,
                            requestId = requestId
                        )
                        chatDao.insertMessage(failureEntity)
                        processedRequestIds.add(requestId)
                    }
                    onResponseReady?.invoke(errorMsg)
                }
            } catch (e: Throwable) {
                _isThinking.value = false
                if (e is kotlinx.coroutines.CancellationException) {
                    Log.d("ChatViewModel", "Generation job cancelled by user")
                    return@launch
                }
                Log.e("ChatViewModel", "Unhandled error in handleUserPrompt", e)
                val salutation = securePreferences.userSalutation
                val errorMsg = "Sorry $salutation, could not complete request: ${e.localizedMessage ?: "Please try again."}"
                try {
                    val alreadyRecorded = processedRequestIds.contains(requestId) ||
                            chatDao.countMessagesByRequestId(convoId, requestId) > 0
                    if (!alreadyRecorded) {
                        val failureEntity = ChatMessageEntity(
                            sender = ChatMessageEntity.SENDER_HUMEIRA,
                            message = errorMsg,
                            isError = true,
                            conversationId = convoId,
                            requestId = requestId
                        )
                        chatDao.insertMessage(failureEntity)
                        processedRequestIds.add(requestId)
                    }
                } catch (_: Exception) {
                    _statusNotice.value = errorMsg
                }
            } finally {
                _isThinking.value = false
            }
        }
    }

    fun stopGeneration() {
        if (currentAiJob?.isActive == true) {
            currentAiJob?.cancel()
            _isThinking.value = false
            voiceOutputManager.stopSpeaking()
            _statusNotice.value = "Response generation stopped"
        }
    }

    /**
     * Synchronously switches to a brand-new empty draft conversation so Chat opens fresh immediately
     * without race conditions or cluttering History with empty conversation rows.
     * The conversation row is persisted in Room as soon as the first message is sent.
     */
    fun prepareFreshChat(showNotice: Boolean = false) {
        currentAiJob?.cancel()
        currentAiJob = null
        _isThinking.value = false
        voiceOutputManager.stopSpeaking()
        _currentlySpeakingMessageId.value = null
        _inputText.value = ""
        _attachedImageUri.value = null
        _attachedAttachments.value = emptyList()
        lastSentPrompt = ""
        lastSentTime = 0L
        _currentConversationId.value = UUID.randomUUID().toString()
        if (showNotice) {
            _statusNotice.value = "New chat started"
        }
    }

    /**
     * Starts a fresh conversation synchronously and immediately runs the requested prompt inside it.
     */
    fun startFreshChatAndSend(prompt: String) {
        prepareFreshChat(showNotice = false)
        sendMessage(prompt)
    }

    fun createNewConversation(title: String = "New Chat") {
        prepareFreshChat(showNotice = true)
    }

    fun selectConversation(convoId: String) {
        currentAiJob?.cancel()
        currentAiJob = null
        _isThinking.value = false
        voiceOutputManager.stopSpeaking()
        _currentlySpeakingMessageId.value = null
        _currentConversationId.value = convoId
    }

    fun renameConversation(convoId: String, newTitle: String) {
        viewModelScope.launch(Dispatchers.IO) {
            chatDao.renameConversation(convoId, newTitle.trim())
            _statusNotice.value = "Conversation renamed"
        }
    }

    fun deleteConversation(convoId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            chatDao.deleteMessagesForConversation(convoId)
            chatDao.deleteConversation(convoId)
            if (_currentConversationId.value == convoId) {
                _currentConversationId.value = UUID.randomUUID().toString()
            }
            _statusNotice.value = "Conversation deleted"
        }
    }

    fun deleteAllConversations() {
        viewModelScope.launch(Dispatchers.IO) {
            val uid = securePreferences.userFirebaseUid
            chatDao.deleteConversationsForUser(uid)
            val newId = UUID.randomUUID().toString()
            chatDao.insertConversation(
                ConversationEntity(
                    id = newId,
                    title = "General Chat",
                    preview = "",
                    updatedAt = System.currentTimeMillis(),
                    userId = uid
                )
            )
            // No default greeting message inserted
            _currentConversationId.value = newId
            voiceOutputManager.stopSpeaking()
            _statusNotice.value = "All conversations cleared"
        }
    }

    fun deleteMessage(msgId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            chatDao.deleteMessageById(msgId)
            _statusNotice.value = "Message deleted"
        }
    }

    fun regenerateLastResponse() {
        viewModelScope.launch {
            val convoId = _currentConversationId.value
            val recent = chatDao.getRecentMessagesForConversation(convoId, 5)
            val lastUserMsg = recent.find { it.sender == ChatMessageEntity.SENDER_USER }
            if (lastUserMsg != null) {
                handleUserPrompt(lastUserMsg.message, lastUserMsg.imageUri)
            } else {
                _statusNotice.value = "No previous prompt to regenerate"
            }
        }
    }

    fun toggleVoiceConversation() {
        if (isSpeaking.value) {
            // Immediate interruption when speaking (Requirement 6)
            stopSpeaking()
            _isVoiceConversationActive.value = false
            return
        }
        if (_isThinking.value) {
            stopGeneration()
            _isVoiceConversationActive.value = false
            return
        }
        if (_isListening.value) {
            stopListening()
            _isVoiceConversationActive.value = false
            return
        }

        // Start voice-to-voice conversation loop
        startVoiceConversation()
    }

    fun startVoiceConversation() {
        _isVoiceConversationActive.value = true
        startListeningInternal()
    }

    fun stopVoiceConversation() {
        _isVoiceConversationActive.value = false
        stopListening()
        stopSpeaking()
        stopGeneration()
    }

    private fun startListeningInternal() {
        val langTag = when (securePreferences.conversationLanguage) {
            SecurePreferences.LANG_BENGALI, SecurePreferences.LANG_BANGLISH -> "bn-BD"
            SecurePreferences.LANG_HINDI -> "hi-IN"
            SecurePreferences.LANG_SPANISH -> "es-ES"
            SecurePreferences.LANG_ARABIC -> "ar-SA"
            SecurePreferences.LANG_FRENCH -> "fr-FR"
            SecurePreferences.LANG_GERMAN -> "de-DE"
            SecurePreferences.LANG_JAPANESE -> "ja-JP"
            SecurePreferences.LANG_CHINESE -> "zh-CN"
            SecurePreferences.LANG_RUSSIAN -> "ru-RU"
            SecurePreferences.LANG_PORTUGUESE -> "pt-BR"
            SecurePreferences.LANG_URDU -> "ur-PK"
            SecurePreferences.LANG_TURKISH -> "tr-TR"
            SecurePreferences.LANG_INDONESIAN -> "id-ID"
            else -> "en-US"
        }

        speechManager.startListening(
            languageTag = langTag,
            onResult = { spokenText ->
                _isListening.value = false
                _inputText.value = spokenText
            },
            onError = { err ->
                _isListening.value = false
                _statusNotice.value = err
            }
        )
    }

    private fun handleVoiceConversationPrompt(spokenText: String) {
        if (spokenText.isBlank()) return
        handleUserPrompt(prompt = spokenText)
    }

    fun startListening() {
        stopSpeaking()
        startListeningInternal()
    }

    fun stopListening() {
        speechManager.stopListening()
    }

    fun stopSpeaking() {
        voiceOutputManager.stopSpeaking()
        _currentlySpeakingMessageId.value = null
    }

    fun replayVoice(text: String) {
        if (isSpeaking.value) {
            stopSpeaking()
        } else {
            voiceOutputManager.speak(text, forceSpeak = true)
        }
    }

    fun clearChat() {
        viewModelScope.launch {
            val convoId = _currentConversationId.value
            chatDao.deleteMessagesForConversation(convoId)
            chatDao.updateConversationPreview(convoId, "")
            voiceOutputManager.stopSpeaking()
            _statusNotice.value = "Conversation messages cleared"
        }
    }

    fun wipeAllUserData() {
        viewModelScope.launch {
            chatDao.deleteAllMessages()
            securePreferences.clearAllKeys()
            voiceOutputManager.stopSpeaking()
            _statusNotice.value = "All data & credentials successfully wiped"
        }
    }

    fun clearAllAppData() = wipeAllUserData()

    suspend fun getExportDataFormatted(): String {
        val allMessages = chatDao.getRecentMessages(500).reversed()
        val builder = StringBuilder()
        builder.append("=== HANIYA AI CHAT TRANSCRIPT ===\n")
        builder.append("User: ${securePreferences.userFullName} (${securePreferences.userSalutation})\n")
        builder.append("Email: ${securePreferences.userEmail}\n")
        builder.append("Mobile: ${securePreferences.userPhone}\n")
        builder.append("Total Messages: ${allMessages.size}\n")
        builder.append("Active AI Provider: ${securePreferences.activeProvider}\n")
        builder.append("Active Model: ${securePreferences.getModelForProvider()}\n")
        builder.append("Conversation Language: ${securePreferences.conversationLanguage}\n\n")
        builder.append("-------------------------------------------\n\n")

        allMessages.forEach { msg ->
            val speaker = if (msg.sender == ChatMessageEntity.SENDER_USER) "User" else "Haniya"
            builder.append("[$speaker - ${msg.timestamp}]\n")
            builder.append(msg.message)
            builder.append("\n\n")
        }

        return builder.toString()
    }

    fun dismissNotice() {
        _statusNotice.value = null
    }

    fun sendMessage(prompt: String) {
        handleUserPrompt(prompt)
    }

    fun speakText(text: String) {
        voiceOutputManager.speak(text)
    }

    // =========================================================================
    // SHARE CHAT FEATURE
    // =========================================================================
    val activeSharedChats: StateFlow<List<com.example.data.local.SharedChatEntity>> = chatDao.getAllSharedChats()
        .catch { e ->
            Log.e("ChatViewModel", "Error collecting shared chats", e)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun shareCurrentChat(context: android.content.Context) {
        val currentConvoId = _currentConversationId.value
        viewModelScope.launch(Dispatchers.IO) {
            val msgs = chatDao.getRecentMessagesForConversation(currentConvoId, 200).reversed()
            if (msgs.isEmpty()) {
                _statusNotice.value = "Cannot share an empty conversation."
                return@launch
            }

            val shareId = UUID.randomUUID().toString()
            val convo = chatDao.getConversationById(currentConvoId)
            val title = convo?.title ?: "Shared Chat"

            // Convert messages to JSON without any secrets or private user data
            val jsonArray = org.json.JSONArray()
            val firestoreMsgsList = mutableListOf<Map<String, Any>>()

            msgs.forEach { msg ->
                val sender = if (msg.sender == ChatMessageEntity.SENDER_USER) "USER" else "AI"
                val text = msg.message

                val obj = org.json.JSONObject()
                obj.put("sender", sender)
                obj.put("content", text)
                obj.put("timestamp", msg.timestamp)
                jsonArray.put(obj)

                firestoreMsgsList.add(
                    mapOf(
                        "sender" to sender,
                        "content" to text,
                        "timestamp" to msg.timestamp
                    )
                )
            }

            val jsonString = jsonArray.toString()
            val entity = com.example.data.local.SharedChatEntity(
                shareId = shareId,
                conversationId = currentConvoId,
                title = title,
                createdAt = System.currentTimeMillis(),
                isActive = true,
                jsonMessages = jsonString
            )

            // Save to local Room DB
            chatDao.insertSharedChat(entity)

            // Upload to Firestore shared_chats
            val ownerUid = securePreferences.userFirebaseUid.ifBlank { firebaseAuthManager.currentUid ?: "guest" }
            firebaseAuthManager.createSharedChatInFirestore(
                shareId = shareId,
                ownerUid = ownerUid,
                title = title,
                messages = firestoreMsgsList
            )

            val shareUrl = "https://ais-dev-mdc4cj5mwdvclyjd5bwz4e-82286291856.asia-southeast1.run.app/share?id=$shareId"

            // Launch Native Share Sheet
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Shared Chat: $title")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Check out this conversation on HANIYA AI:\n$title\n\n$shareUrl"
                )
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }

            val chooserIntent = Intent.createChooser(shareIntent, "Share Conversation via").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }

            context.startActivity(chooserIntent)
            _statusNotice.value = "Share link created!"
        }
    }

    fun revokeSharedChat(shareId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            chatDao.disableSharedChat(shareId)
            firebaseAuthManager.revokeSharedChatInFirestore(shareId)
            _statusNotice.value = "Share link has been disabled."
        }
    }

    fun getSharedChatData(
        shareId: String,
        onResult: (com.example.data.local.SharedChatEntity?, List<com.example.data.local.SharedChatMessageDto>) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            // Check local Room DB first
            val localEntity = chatDao.getSharedChatById(shareId)
            if (localEntity != null && localEntity.isActive) {
                val parsedList = parseJsonMessages(localEntity.jsonMessages)
                onResult(localEntity, parsedList)
                return@launch
            }

            // Check Firestore
            val remoteDoc = firebaseAuthManager.getSharedChatFromFirestore(shareId)
            if (remoteDoc != null && remoteDoc["isActive"] == true) {
                val title = remoteDoc["title"] as? String ?: "Shared Conversation"
                val convoId = remoteDoc["conversationId"] as? String ?: ""
                val createdAt = (remoteDoc["createdAt"] as? Long) ?: System.currentTimeMillis()

                @Suppress("UNCHECKED_CAST")
                val rawMsgs = remoteDoc["messages"] as? List<Map<String, Any>> ?: emptyList()
                val parsedList = rawMsgs.map { map ->
                    com.example.data.local.SharedChatMessageDto(
                        sender = map["sender"] as? String ?: "AI",
                        content = map["content"] as? String ?: "",
                        timestamp = (map["timestamp"] as? Long) ?: System.currentTimeMillis()
                    )
                }

                val remoteEntity = com.example.data.local.SharedChatEntity(
                    shareId = shareId,
                    conversationId = convoId,
                    title = title,
                    createdAt = createdAt,
                    isActive = true,
                    jsonMessages = ""
                )
                onResult(remoteEntity, parsedList)
            } else {
                onResult(null, emptyList())
            }
        }
    }

    private fun parseJsonMessages(jsonString: String): List<com.example.data.local.SharedChatMessageDto> {
        val list = mutableListOf<com.example.data.local.SharedChatMessageDto>()
        try {
            val jsonArray = org.json.JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(
                    com.example.data.local.SharedChatMessageDto(
                        sender = obj.optString("sender", "AI"),
                        content = obj.optString("content", ""),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        } catch (e: Exception) {
            Log.e("ChatViewModel", "Error parsing json messages", e)
        }
        return list
    }

    override fun onCleared() {
        super.onCleared()
        speechManager.destroy()
        voiceOutputManager.destroy()
    }
}
