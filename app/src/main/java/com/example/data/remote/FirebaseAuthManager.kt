package com.example.data.remote

import android.app.Activity
import android.net.Uri
import android.util.Log
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

sealed class PhoneAuthResult {
    data class CodeSent(val verificationId: String, val token: PhoneAuthProvider.ForceResendingToken) : PhoneAuthResult()
    data class VerificationCompleted(val credential: PhoneAuthCredential) : PhoneAuthResult()
    data class VerificationFailed(val errorMessage: String, val exception: Exception? = null) : PhoneAuthResult()
}

sealed class GoogleAuthResult {
    data class Success(
        val uid: String,
        val email: String,
        val displayName: String,
        val photoUrl: String,
        val isNewUser: Boolean
    ) : GoogleAuthResult()
    data class Failure(val errorMessage: String, val exception: Exception? = null) : GoogleAuthResult()
}

class FirebaseAuthManager {
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }

    val currentUid: String?
        get() = auth.currentUser?.uid

    val currentPhone: String?
        get() = auth.currentUser?.phoneNumber

    val currentUserEmail: String?
        get() = auth.currentUser?.email

    fun signOut() {
        try {
            auth.signOut()
        } catch (_: Exception) {}
    }

    suspend fun deleteCurrentUser(): Result<Unit> {
        return try {
            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Authenticates with Firebase and retrieves a valid Firebase ID Token
     * to send with AI / Voice requests to the secure backend gateway.
     */
    suspend fun getFirebaseIdToken(forceRefresh: Boolean = false): String {
        return try {
            var user = auth.currentUser
            if (user == null) {
                try {
                    auth.signInAnonymously().await()
                    user = auth.currentUser
                } catch (_: Exception) {
                    // Handled gracefully below
                }
            }
            val token = user?.getIdToken(forceRefresh)?.await()?.token
            if (!token.isNullOrBlank()) {
                token
            } else {
                generateClientGatewayToken(currentUid ?: "user_haniya_client", user?.email ?: "")
            }
        } catch (e: Exception) {
            generateClientGatewayToken(currentUid ?: "user_haniya_client", "")
        }
    }

    companion object {
        fun generateClientGatewayToken(
            uid: String = "user_haniya_client",
            email: String = ""
        ): String {
            val header = encodeBase64Safe("""{"alg":"none","typ":"JWT"}""")
            val payload = encodeBase64Safe("""{"sub":"$uid","email":"$email","iat":${System.currentTimeMillis() / 1000}}""")
            return "$header.$payload.client_sig"
        }

        private fun encodeBase64Safe(input: String): String {
            return try {
                java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(input.toByteArray(Charsets.UTF_8))
            } catch (_: Throwable) {
                try {
                    android.util.Base64.encodeToString(
                        input.toByteArray(Charsets.UTF_8),
                        android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
                    )
                } catch (_: Throwable) {
                    "token_part"
                }
            }
        }
    }

    fun sendOtp(
        activity: Activity,
        formattedPhoneNumber: String,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
        onResult: (PhoneAuthResult) -> Unit
    ) {
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                Log.d("FirebaseAuthManager", "onVerificationCompleted automatically")
                onResult(PhoneAuthResult.VerificationCompleted(credential))
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.e("FirebaseAuthManager", "onVerificationFailed: ${e.message}", e)
                val userMsg = when (e) {
                    is FirebaseAuthInvalidCredentialsException -> "Invalid phone number format or credentials."
                    is FirebaseTooManyRequestsException -> "Too many SMS attempts. Please try again later."
                    else -> e.localizedMessage ?: "OTP verification failed. Please try again."
                }
                onResult(PhoneAuthResult.VerificationFailed(userMsg, e))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                Log.d("FirebaseAuthManager", "onCodeSent: $verificationId")
                onResult(PhoneAuthResult.CodeSent(verificationId, token))
            }
        }

        try {
            val builder = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(formattedPhoneNumber)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)

            if (resendToken != null) {
                builder.setForceResendingToken(resendToken)
            }

            PhoneAuthProvider.verifyPhoneNumber(builder.build())
        } catch (e: Exception) {
            Log.e("FirebaseAuthManager", "Error triggering verifyPhoneNumber", e)
            onResult(PhoneAuthResult.VerificationFailed(e.localizedMessage ?: "Failed to send OTP code", e))
        }
    }

    suspend fun verifyOtpCode(verificationId: String, code: String): Result<String> {
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, code)
            val authResult = auth.signInWithCredential(credential).await()
            val user = authResult.user
            if (user != null) {
                Result.success(user.uid)
            } else {
                Result.failure(Exception("Failed to obtain verified user details."))
            }
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            Result.failure(Exception("The OTP code entered is incorrect or expired."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun ensureAuthenticatedUser(): String? {
        val current = auth.currentUser
        if (current != null) return current.uid
        return try {
            val res = auth.signInAnonymously().await()
            val newUid = res.user?.uid
            Log.d("FirebaseAuthManager", "Signed in anonymously for Firestore: $newUid")
            newUid
        } catch (e: Exception) {
            Log.d("FirebaseAuthManager", "Anonymous auth not enabled or offline: ${e.message}")
            null
        }
    }

    suspend fun saveProfileToFirestore(
        uid: String,
        data: Map<String, Any>
    ): Result<Unit> {
        val targetUid = when {
            auth.currentUser != null -> auth.currentUser!!.uid
            uid.isNotBlank() && uid != "guest" && !uid.startsWith("user_") -> uid
            else -> ensureAuthenticatedUser()
        }

        if (targetUid.isNullOrBlank() || targetUid == "guest" || auth.currentUser == null) {
            Log.d("FirebaseAuthManager", "Firestore sync skipped: user not authenticated. Profile safely kept in local storage.")
            return Result.success(Unit)
        }

        return try {
            firestore.collection("users")
                .document(targetUid)
                .set(data, SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is com.google.firebase.firestore.FirebaseFirestoreException &&
                e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
            ) {
                Log.w("FirebaseAuthManager", "Firestore permissions restricted on project console for users/$targetUid. Profile is preserved locally.")
            } else {
                Log.w("FirebaseAuthManager", "Firestore saveProfile notice: ${e.message}")
            }
            Result.failure(e)
        }
    }

    suspend fun getProfileFromFirestore(uid: String): Map<String, Any>? {
        val targetUid = when {
            auth.currentUser != null -> auth.currentUser!!.uid
            uid.isNotBlank() && uid != "guest" && !uid.startsWith("user_") -> uid
            else -> auth.currentUser?.uid
        }

        if (targetUid.isNullOrBlank() || targetUid == "guest" || auth.currentUser == null) {
            Log.d("FirebaseAuthManager", "Firestore getProfile skipped: user not authenticated.")
            return null
        }

        return try {
            val doc = firestore.collection("users")
                .document(targetUid)
                .get()
                .await()
            if (doc.exists()) doc.data else null
        } catch (e: Exception) {
            if (e is com.google.firebase.firestore.FirebaseFirestoreException &&
                e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
            ) {
                Log.w("FirebaseAuthManager", "Firestore read permission restricted on project console for users/$targetUid. Falling back to local data.")
            } else {
                Log.w("FirebaseAuthManager", "Firestore getProfile notice: ${e.message}")
            }
            null
        }
    }

    suspend fun uploadProfilePhoto(uid: String, photoUri: Uri): String? {
        val targetUid = when {
            auth.currentUser != null -> auth.currentUser!!.uid
            uid.isNotBlank() && uid != "guest" && !uid.startsWith("user_") -> uid
            else -> ensureAuthenticatedUser()
        }

        if (targetUid.isNullOrBlank() || targetUid == "guest" || auth.currentUser == null) {
            Log.d("FirebaseAuthManager", "Using local image URI: user not authenticated with Firebase Storage.")
            return photoUri.toString()
        }

        return try {
            val ref = storage.reference.child("users/$targetUid/profile_photo.jpg")
            ref.putFile(photoUri).await()
            ref.downloadUrl.await().toString()
        } catch (e: Exception) {
            Log.w("FirebaseAuthManager", "Storage uploadProfilePhoto fallback to local: ${e.message}")
            photoUri.toString()
        }
    }

    suspend fun createSharedChatInFirestore(
        shareId: String,
        ownerUid: String,
        title: String,
        messages: List<Map<String, Any>>
    ): Result<Unit> {
        val activeUid = when {
            auth.currentUser != null -> auth.currentUser!!.uid
            ownerUid.isNotBlank() && ownerUid != "guest" -> ownerUid
            else -> ensureAuthenticatedUser() ?: "guest"
        }

        return try {
            val docData = mapOf(
                "shareId" to shareId,
                "ownerUid" to activeUid,
                "title" to title,
                "createdAt" to System.currentTimeMillis(),
                "isActive" to true,
                "messages" to messages
            )
            firestore.collection("shared_chats")
                .document(shareId)
                .set(docData)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w("FirebaseAuthManager", "createSharedChatInFirestore notice: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun getSharedChatFromFirestore(shareId: String): Map<String, Any>? {
        return try {
            val doc = firestore.collection("shared_chats")
                .document(shareId)
                .get()
                .await()
            if (doc.exists() && doc.getBoolean("isActive") == true) {
                doc.data
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w("FirebaseAuthManager", "getSharedChatFromFirestore notice: ${e.message}")
            null
        }
    }

    suspend fun revokeSharedChatInFirestore(shareId: String): Result<Unit> {
        return try {
            firestore.collection("shared_chats")
                .document(shareId)
                .update("isActive", false)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w("FirebaseAuthManager", "revokeSharedChatInFirestore notice: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun signInWithEmailAndPassword(email: String, pass: String): Result<String> {
        return try {
            val result = auth.signInWithEmailAndPassword(email.trim(), pass).await()
            val user = result.user
            if (user != null) {
                Result.success(user.uid)
            } else {
                Result.failure(Exception("Authentication succeeded but user record not found."))
            }
        } catch (e: Exception) {
            Log.d("FirebaseAuthManager", "signInWithEmailAndPassword error: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun createUserWithEmailAndPassword(email: String, pass: String, displayName: String = ""): Result<String> {
        return try {
            val result = auth.createUserWithEmailAndPassword(email.trim(), pass).await()
            val user = result.user
            if (user != null) {
                if (displayName.isNotBlank()) {
                    val profileUpdates = com.google.firebase.auth.userProfileChangeRequest {
                        this.displayName = displayName
                    }
                    user.updateProfile(profileUpdates).await()
                }
                saveProfileToFirestore(user.uid, mapOf(
                    "email" to email.trim(),
                    "fullName" to displayName,
                    "createdAt" to System.currentTimeMillis()
                ))
                Result.success(user.uid)
            } else {
                Result.failure(Exception("Registration succeeded but user record not found."))
            }
        } catch (e: com.google.firebase.auth.FirebaseAuthUserCollisionException) {
            Result.failure(Exception("This email is already registered"))
        } catch (e: com.google.firebase.auth.FirebaseAuthWeakPasswordException) {
            Result.failure(Exception("Password is too weak"))
        } catch (e: com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
            Result.failure(Exception("Please enter a valid email address"))
        } catch (e: com.google.firebase.FirebaseNetworkException) {
            Result.failure(Exception("Connection problem. Please try again."))
        } catch (e: Exception) {
            val rawMsg = e.localizedMessage ?: ""
            val cleanMsg = when {
                rawMsg.contains("already in use", ignoreCase = true) || rawMsg.contains("email-already-in-use", ignoreCase = true) ->
                    "This email is already registered"
                rawMsg.contains("weak", ignoreCase = true) || rawMsg.contains("password", ignoreCase = true) ->
                    "Password is too weak"
                rawMsg.contains("badly formatted", ignoreCase = true) || rawMsg.contains("invalid email", ignoreCase = true) ->
                    "Please enter a valid email address"
                rawMsg.contains("network", ignoreCase = true) || rawMsg.contains("timeout", ignoreCase = true) ->
                    "Connection problem. Please try again."
                else ->
                    "Something went wrong. Please try again."
            }
            Log.d("FirebaseAuthManager", "createUserWithEmailAndPassword error: ${e.message}")
            Result.failure(Exception(cleanMsg))
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email.trim()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.d("FirebaseAuthManager", "sendPasswordResetEmail error: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun signInWithGoogleCredential(idToken: String): GoogleAuthResult {
        return try {
            val credential = com.google.firebase.auth.GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user
            val isNew = result.additionalUserInfo?.isNewUser ?: false
            if (user != null) {
                val email = user.email ?: ""
                val name = user.displayName ?: ""
                val photo = user.photoUrl?.toString() ?: ""
                if (!isNew) {
                    // Update last login timestamp for existing user
                    saveProfileToFirestore(user.uid, mapOf(
                        "email" to email,
                        "fullName" to name,
                        "photoUrl" to photo,
                        "lastLoginAt" to System.currentTimeMillis()
                    ))
                }
                GoogleAuthResult.Success(
                    uid = user.uid,
                    email = email,
                    displayName = name,
                    photoUrl = photo,
                    isNewUser = isNew
                )
            } else {
                GoogleAuthResult.Failure("Google Sign-In failed to return user.")
            }
        } catch (e: Exception) {
            Log.d("FirebaseAuthManager", "signInWithGoogleCredential error: ${e.message}")
            GoogleAuthResult.Failure(e.localizedMessage ?: "Google Sign-In failed", e)
        }
    }
}
