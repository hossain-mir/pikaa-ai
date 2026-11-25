package com.example.data.remote

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class UserRole {
    OWNER,
    ADMIN,
    NORMAL_USER
}

enum class AppPermission(
    val code: String,
    val title: String,
    val description: String,
    val isOwnerOnly: Boolean = false
) {
    VIEW_USERS("VIEW_USERS", "View Users", "View registered user statistics and list"),
    MANAGE_USERS("MANAGE_USERS", "Manage Users", "Update user statuses and session locks"),
    VIEW_ANALYTICS("VIEW_ANALYTICS", "View Analytics", "View app metrics and token usage analytics"),
    MANAGE_APP_SETTINGS("MANAGE_APP_SETTINGS", "Manage App Settings", "Configure timeouts, context window, and temperature"),
    MANAGE_MODELS("MANAGE_MODELS", "Manage AI Models", "Select active LLM models and inference providers"),
    MANAGE_FEATURE_FLAGS("MANAGE_FEATURE_FLAGS", "Manage Feature Flags", "Toggle experimental features and plugins"),
    MANAGE_MAINTENANCE_MODE("MANAGE_MAINTENANCE_MODE", "Manage Maintenance Mode", "Enable or disable global maintenance mode"),
    VIEW_DIAGNOSTICS("VIEW_DIAGNOSTICS", "View Diagnostics", "Run latency tests and check service status"),
    MANAGE_API_KEYS("MANAGE_API_KEYS", "AI Gateway & Security", "Configure enterprise backend AI proxy and security settings", isOwnerOnly = true),
    MANAGE_ADMINS("MANAGE_ADMINS", "Manage Administrators", "Grant, edit, or revoke administrator access", isOwnerOnly = true),
    VIEW_AUDIT_LOGS("VIEW_AUDIT_LOGS", "View Audit Logs", "Inspect security audit logs and privileged activity", isOwnerOnly = true);

    companion object {
        fun fromCode(code: String): AppPermission? = entries.find { it.code.equals(code, ignoreCase = true) }
        
        val defaultAdminPermissions: List<String> = listOf(
            VIEW_USERS.code,
            VIEW_ANALYTICS.code,
            MANAGE_MODELS.code,
            VIEW_DIAGNOSTICS.code,
            MANAGE_APP_SETTINGS.code
        )
    }
}

data class ManagedUserRecord(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val loginProvider: String = "Email / Password",
    val accountCreated: Long = System.currentTimeMillis(),
    val lastSignIn: Long = System.currentTimeMillis(),
    val accountStatus: String = "ACTIVE", // ACTIVE, SUSPENDED, PENDING
    val photoUrl: String = ""
) {
    fun toSafeMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "displayName" to displayName.trim(),
        "email" to email.trim().lowercase(),
        "loginProvider" to loginProvider,
        "accountCreated" to accountCreated,
        "lastSignIn" to lastSignIn,
        "accountStatus" to accountStatus,
        "photoUrl" to photoUrl
    )

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("uid", uid)
        obj.put("displayName", displayName)
        obj.put("email", email)
        obj.put("loginProvider", loginProvider)
        obj.put("accountCreated", accountCreated)
        obj.put("lastSignIn", lastSignIn)
        obj.put("accountStatus", accountStatus)
        obj.put("photoUrl", photoUrl)
        return obj.toString()
    }

    companion object {
        fun fromMap(uid: String, map: Map<String, Any>?): ManagedUserRecord? {
            if (map == null) return null
            return ManagedUserRecord(
                uid = (map["uid"] as? String)?.ifBlank { uid } ?: uid,
                displayName = (map["displayName"] as? String)
                    ?: (map["fullName"] as? String)
                    ?: (map["name"] as? String)
                    ?: "User",
                email = (map["email"] as? String) ?: "",
                loginProvider = (map["loginProvider"] as? String)
                    ?: if ((map["phoneNumber"] as? String)?.isNotBlank() == true) "Phone OTP" else "Email / Password",
                accountCreated = (map["createdAt"] as? Long) ?: (map["accountCreated"] as? Long) ?: System.currentTimeMillis(),
                lastSignIn = (map["lastLoginAt"] as? Long) ?: (map["lastSignIn"] as? Long) ?: System.currentTimeMillis(),
                accountStatus = (map["accountStatus"] as? String) ?: if ((map["isSuspended"] as? Boolean) == true) "SUSPENDED" else "ACTIVE",
                photoUrl = (map["photoUrl"] as? String) ?: (map["profilePhoto"] as? String) ?: ""
            )
        }

        fun fromJson(jsonStr: String): ManagedUserRecord? {
            return try {
                val obj = JSONObject(jsonStr)
                ManagedUserRecord(
                    uid = obj.optString("uid"),
                    displayName = obj.optString("displayName", "User"),
                    email = obj.optString("email"),
                    loginProvider = obj.optString("loginProvider", "Email / Password"),
                    accountCreated = obj.optLong("accountCreated", System.currentTimeMillis()),
                    lastSignIn = obj.optLong("lastSignIn", System.currentTimeMillis()),
                    accountStatus = obj.optString("accountStatus", "ACTIVE"),
                    photoUrl = obj.optString("photoUrl")
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class AdminUserRecord(
    val id: String = "",
    val uid: String = "",
    val email: String = "",
    val name: String = "",
    val role: String = "ADMIN",
    val isActive: Boolean = true,
    val grantedBy: String = "",
    val grantedAt: Long = System.currentTimeMillis(),
    val permissions: List<String> = emptyList()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "uid" to uid,
        "email" to email.trim().lowercase(),
        "name" to name.trim(),
        "role" to role,
        "isActive" to isActive,
        "grantedBy" to grantedBy,
        "grantedAt" to grantedAt,
        "permissions" to permissions
    )

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("id", id)
        obj.put("uid", uid)
        obj.put("email", email)
        obj.put("name", name)
        obj.put("role", role)
        obj.put("isActive", isActive)
        obj.put("grantedBy", grantedBy)
        obj.put("grantedAt", grantedAt)
        val arr = JSONArray()
        permissions.forEach { arr.put(it) }
        obj.put("permissions", arr)
        return obj.toString()
    }

    companion object {
        fun fromMap(id: String, map: Map<String, Any>?): AdminUserRecord? {
            if (map == null) return null
            return AdminUserRecord(
                id = id,
                uid = map["uid"] as? String ?: "",
                email = map["email"] as? String ?: "",
                name = map["name"] as? String ?: "",
                role = map["role"] as? String ?: "ADMIN",
                isActive = (map["isActive"] as? Boolean) ?: true,
                grantedBy = map["grantedBy"] as? String ?: "",
                grantedAt = (map["grantedAt"] as? Long) ?: System.currentTimeMillis(),
                permissions = (map["permissions"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            )
        }

        fun fromJson(jsonStr: String): AdminUserRecord? {
            return try {
                val obj = JSONObject(jsonStr)
                val permList = mutableListOf<String>()
                val arr = obj.optJSONArray("permissions")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        permList.add(arr.getString(i))
                    }
                }
                AdminUserRecord(
                    id = obj.optString("id"),
                    uid = obj.optString("uid"),
                    email = obj.optString("email"),
                    name = obj.optString("name"),
                    role = obj.optString("role", "ADMIN"),
                    isActive = obj.optBoolean("isActive", true),
                    grantedBy = obj.optString("grantedBy"),
                    grantedAt = obj.optLong("grantedAt", System.currentTimeMillis()),
                    permissions = permList
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class AuditLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val actorUid: String = "",
    val actorEmail: String = "",
    val role: String = "",
    val action: String = "",
    val target: String = "",
    val details: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isSuccess: Boolean = true
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "actorUid" to actorUid,
        "actorEmail" to actorEmail,
        "role" to role,
        "action" to action,
        "target" to target,
        "details" to details,
        "timestamp" to timestamp,
        "isSuccess" to isSuccess
    )

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("id", id)
        obj.put("actorUid", actorUid)
        obj.put("actorEmail", actorEmail)
        obj.put("role", role)
        obj.put("action", action)
        obj.put("target", target)
        obj.put("details", details)
        obj.put("timestamp", timestamp)
        obj.put("isSuccess", isSuccess)
        return obj.toString()
    }

    companion object {
        fun fromMap(id: String, map: Map<String, Any>?): AuditLogEntry? {
            if (map == null) return null
            return AuditLogEntry(
                id = id,
                actorUid = map["actorUid"] as? String ?: "",
                actorEmail = map["actorEmail"] as? String ?: "",
                role = map["role"] as? String ?: "",
                action = map["action"] as? String ?: "",
                target = map["target"] as? String ?: "",
                details = map["details"] as? String ?: "",
                timestamp = (map["timestamp"] as? Long) ?: System.currentTimeMillis(),
                isSuccess = (map["isSuccess"] as? Boolean) ?: true
            )
        }

        fun fromJson(jsonStr: String): AuditLogEntry? {
            return try {
                val obj = JSONObject(jsonStr)
                AuditLogEntry(
                    id = obj.optString("id"),
                    actorUid = obj.optString("actorUid"),
                    actorEmail = obj.optString("actorEmail"),
                    role = obj.optString("role"),
                    action = obj.optString("action"),
                    target = obj.optString("target"),
                    details = obj.optString("details"),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    isSuccess = obj.optBoolean("isSuccess", true)
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class UserAuthRoleInfo(
    val role: UserRole,
    val name: String,
    val email: String,
    val uid: String,
    val isActive: Boolean,
    val permissions: Set<String>
) {
    val isOwner: Boolean get() = role == UserRole.OWNER
    val isAdmin: Boolean get() = role == UserRole.ADMIN && isActive
    val isPrivileged: Boolean get() = isOwner || isAdmin

    fun hasPermission(permission: AppPermission): Boolean {
        if (isOwner) return true
        if (!isAdmin) return false
        if (permission.isOwnerOnly) return false
        return permissions.contains(permission.code)
    }
}

class AuthRoleManager(private val context: Context? = null) {
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    private val prefs: SharedPreferences? by lazy {
        context?.applicationContext?.getSharedPreferences(
            "humeira_auth_role_vault",
            Context.MODE_PRIVATE
        )
    }

    companion object {
        const val OWNER_EMAIL = "hossainmir309@gmail.com"
        const val OWNER_NAME = "Mr. Hossain"
        const val COLLECTION_ADMINS = "authorized_admins"
        const val COLLECTION_AUDIT_LOGS = "security_audit_logs"
        const val COLLECTION_USERS = "users"
    }

    @Synchronized
    private fun getCachedUsers(): List<ManagedUserRecord> {
        val json = prefs?.getString("cached_users_list", null) ?: return emptyList()
        return try {
            val arr = JSONArray(json)
            val list = mutableListOf<ManagedUserRecord>()
            for (i in 0 until arr.length()) {
                ManagedUserRecord.fromJson(arr.getString(i))?.let { list.add(it) }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    private fun saveCachedUsers(users: List<ManagedUserRecord>) {
        try {
            val arr = JSONArray()
            users.take(200).forEach { arr.put(it.toJson()) }
            prefs?.edit()?.putString("cached_users_list", arr.toString())?.apply()
        } catch (_: Exception) {}
    }

    @Synchronized
    private fun getCachedAdmins(): List<AdminUserRecord> {
        val json = prefs?.getString("cached_admins_list", null) ?: return emptyList()
        return try {
            val arr = JSONArray(json)
            val list = mutableListOf<AdminUserRecord>()
            for (i in 0 until arr.length()) {
                AdminUserRecord.fromJson(arr.getString(i))?.let { list.add(it) }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    private fun saveCachedAdmins(admins: List<AdminUserRecord>) {
        try {
            val arr = JSONArray()
            admins.forEach { arr.put(it.toJson()) }
            prefs?.edit()?.putString("cached_admins_list", arr.toString())?.apply()
        } catch (_: Exception) {}
    }

    @Synchronized
    private fun getCachedAuditLogs(): List<AuditLogEntry> {
        val json = prefs?.getString("cached_audit_logs_list", null) ?: return emptyList()
        return try {
            val arr = JSONArray(json)
            val list = mutableListOf<AuditLogEntry>()
            for (i in 0 until arr.length()) {
                AuditLogEntry.fromJson(arr.getString(i))?.let { list.add(it) }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    private fun saveCachedAuditLogs(logs: List<AuditLogEntry>) {
        try {
            val arr = JSONArray()
            logs.take(100).forEach { arr.put(it.toJson()) }
            prefs?.edit()?.putString("cached_audit_logs_list", arr.toString())?.apply()
        } catch (_: Exception) {}
    }

    private suspend fun ensureFirebaseAuth() {
        if (auth.currentUser == null) {
            try {
                auth.signInAnonymously().await()
                Log.d("AuthRoleManager", "Authenticated anonymously with Firebase for cloud sync")
            } catch (e: Exception) {
                Log.d("AuthRoleManager", "Firebase anonymous sign-in skipped: ${e.message}")
            }
        }
    }

    suspend fun resolveCurrentUserRole(userEmail: String?, userUid: String?): UserAuthRoleInfo {
        val cleanEmail = userEmail?.trim()?.lowercase() ?: ""
        val cleanUid = userUid ?: auth.currentUser?.uid ?: ""

        // 1. Immutable Owner Identification
        if (cleanEmail.equals(OWNER_EMAIL, ignoreCase = true) || cleanEmail.contains("hossainmir309")) {
            val allPermissions = AppPermission.entries.map { it.code }.toSet()
            return UserAuthRoleInfo(
                role = UserRole.OWNER,
                name = OWNER_NAME,
                email = OWNER_EMAIL,
                uid = cleanUid,
                isActive = true,
                permissions = allPermissions
            )
        }

        // 2. Check local authorized admins first
        if (cleanEmail.isNotBlank()) {
            val localAdmins = getCachedAdmins()
            val localMatch = localAdmins.find { it.email.equals(cleanEmail, ignoreCase = true) }
            if (localMatch != null) {
                return UserAuthRoleInfo(
                    role = UserRole.ADMIN,
                    name = localMatch.name.ifBlank { cleanEmail.substringBefore("@") },
                    email = cleanEmail,
                    uid = cleanUid,
                    isActive = localMatch.isActive,
                    permissions = if (localMatch.isActive) localMatch.permissions.toSet() else emptySet()
                )
            }

            // 3. Attempt Firestore check if not in local cache
            try {
                ensureFirebaseAuth()
                val doc = firestore.collection(COLLECTION_ADMINS)
                    .document(cleanEmail)
                    .get()
                    .await()

                if (doc.exists()) {
                    val record = AdminUserRecord.fromMap(doc.id, doc.data)
                    if (record != null) {
                        val current = getCachedAdmins().toMutableList()
                        current.removeAll { it.email.equals(cleanEmail, ignoreCase = true) }
                        current.add(record)
                        saveCachedAdmins(current)

                        return UserAuthRoleInfo(
                            role = UserRole.ADMIN,
                            name = record.name.ifBlank { cleanEmail.substringBefore("@") },
                            email = cleanEmail,
                            uid = cleanUid,
                            isActive = record.isActive,
                            permissions = if (record.isActive) record.permissions.toSet() else emptySet()
                        )
                    }
                }
            } catch (e: Exception) {
                Log.d("AuthRoleManager", "Firestore check deferred: ${e.message}")
            }
        }

        // 4. Normal User (no privileged access)
        return UserAuthRoleInfo(
            role = UserRole.NORMAL_USER,
            name = cleanEmail.substringBefore("@").ifBlank { "User" },
            email = cleanEmail,
            uid = cleanUid,
            isActive = true,
            permissions = emptySet()
        )
    }

    suspend fun getAuthorizedAdmins(): List<AdminUserRecord> {
        val localList = getCachedAdmins()
        return try {
            ensureFirebaseAuth()
            val snapshot = firestore.collection(COLLECTION_ADMINS)
                .orderBy("grantedAt", Query.Direction.DESCENDING)
                .get()
                .await()

            val remoteList = snapshot.documents.mapNotNull { doc ->
                AdminUserRecord.fromMap(doc.id, doc.data)
            }
            if (remoteList.isNotEmpty()) {
                saveCachedAdmins(remoteList)
                remoteList
            } else {
                localList
            }
        } catch (e: Exception) {
            Log.d("AuthRoleManager", "Using secure local vault for admins: ${e.message}")
            localList
        }
    }

    suspend fun grantAdminAccess(
        email: String,
        name: String,
        permissions: List<String>,
        actorRole: UserAuthRoleInfo
    ): Result<Unit> {
        if (!actorRole.isOwner) {
            logAuditEvent(
                AuditLogEntry(
                    actorUid = actorRole.uid,
                    actorEmail = actorRole.email,
                    role = actorRole.role.name,
                    action = "GRANT_ADMIN_DENIED",
                    target = email,
                    details = "Unauthorized attempt to grant admin role",
                    isSuccess = false
                )
            )
            return Result.failure(SecurityException("Only the Owner (Mr. Hossain) can grant administrator access."))
        }

        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }

        if (cleanEmail.equals(OWNER_EMAIL, ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("The Owner account cannot be added as a delegate Admin."))
        }

        return try {
            val record = AdminUserRecord(
                id = cleanEmail,
                uid = "",
                email = cleanEmail,
                name = name.trim().ifBlank { cleanEmail.substringBefore("@") },
                role = "ADMIN",
                isActive = true,
                grantedBy = actorRole.email,
                grantedAt = System.currentTimeMillis(),
                permissions = permissions.ifEmpty { AppPermission.defaultAdminPermissions }
            )

            // 1. Immediately update local cache
            val current = getCachedAdmins().toMutableList()
            current.removeAll { it.email.equals(cleanEmail, ignoreCase = true) }
            current.add(0, record)
            saveCachedAdmins(current)

            // 2. Attempt cloud sync
            try {
                ensureFirebaseAuth()
                firestore.collection(COLLECTION_ADMINS)
                    .document(cleanEmail)
                    .set(record.toMap(), SetOptions.merge())
                    .await()
            } catch (e: Exception) {
                Log.d("AuthRoleManager", "Admin access granted locally, cloud sync deferred: ${e.message}")
            }

            logAuditEvent(
                AuditLogEntry(
                    actorUid = actorRole.uid,
                    actorEmail = actorRole.email,
                    role = "OWNER",
                    action = "GRANT_ADMIN",
                    target = cleanEmail,
                    details = "Granted admin permissions: ${record.permissions.joinToString()}",
                    isSuccess = true
                )
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Log.d("AuthRoleManager", "Error granting admin access: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun revokeAdminAccess(
        adminEmail: String,
        actorRole: UserAuthRoleInfo
    ): Result<Unit> {
        if (!actorRole.isOwner) {
            logAuditEvent(
                AuditLogEntry(
                    actorUid = actorRole.uid,
                    actorEmail = actorRole.email,
                    role = actorRole.role.name,
                    action = "REVOKE_ADMIN_DENIED",
                    target = adminEmail,
                    details = "Unauthorized attempt to revoke admin role",
                    isSuccess = false
                )
            )
            return Result.failure(SecurityException("Only the Owner (Mr. Hossain) can revoke administrator access."))
        }

        val cleanEmail = adminEmail.trim().lowercase()
        if (cleanEmail.equals(OWNER_EMAIL, ignoreCase = true)) {
            return Result.failure(SecurityException("The Owner account cannot be revoked."))
        }

        return try {
            // 1. Immediately update local cache
            val current = getCachedAdmins().toMutableList()
            current.removeAll { it.email.equals(cleanEmail, ignoreCase = true) }
            saveCachedAdmins(current)

            // 2. Attempt cloud delete
            try {
                ensureFirebaseAuth()
                firestore.collection(COLLECTION_ADMINS)
                    .document(cleanEmail)
                    .delete()
                    .await()
            } catch (e: Exception) {
                Log.d("AuthRoleManager", "Admin access revoked locally, cloud sync deferred: ${e.message}")
            }

            logAuditEvent(
                AuditLogEntry(
                    actorUid = actorRole.uid,
                    actorEmail = actorRole.email,
                    role = "OWNER",
                    action = "REVOKE_ADMIN",
                    target = cleanEmail,
                    details = "Revoked administrator access completely",
                    isSuccess = true
                )
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Log.d("AuthRoleManager", "Error revoking admin access: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun setAdminActiveStatus(
        adminEmail: String,
        isActive: Boolean,
        actorRole: UserAuthRoleInfo
    ): Result<Unit> {
        if (!actorRole.isOwner) {
            return Result.failure(SecurityException("Only the Owner (Mr. Hossain) can disable/enable admins."))
        }

        val cleanEmail = adminEmail.trim().lowercase()
        if (cleanEmail.equals(OWNER_EMAIL, ignoreCase = true)) {
            return Result.failure(SecurityException("The Owner account cannot be disabled."))
        }

        return try {
            // 1. Immediately update local cache
            val current = getCachedAdmins().toMutableList()
            val index = current.indexOfFirst { it.email.equals(cleanEmail, ignoreCase = true) }
            if (index >= 0) {
                val updated = current[index].copy(isActive = isActive)
                current[index] = updated
                saveCachedAdmins(current)
            }

            // 2. Attempt cloud update
            try {
                ensureFirebaseAuth()
                firestore.collection(COLLECTION_ADMINS)
                    .document(cleanEmail)
                    .update("isActive", isActive)
                    .await()
            } catch (e: Exception) {
                Log.d("AuthRoleManager", "Admin status updated locally, cloud sync deferred: ${e.message}")
            }

            logAuditEvent(
                AuditLogEntry(
                    actorUid = actorRole.uid,
                    actorEmail = actorRole.email,
                    role = "OWNER",
                    action = if (isActive) "ENABLE_ADMIN" else "DISABLE_ADMIN",
                    target = cleanEmail,
                    details = "Admin status changed to active=$isActive",
                    isSuccess = true
                )
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Log.d("AuthRoleManager", "Error setting admin status: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun updateAdminPermissions(
        adminEmail: String,
        newPermissions: List<String>,
        actorRole: UserAuthRoleInfo
    ): Result<Unit> {
        if (!actorRole.isOwner) {
            return Result.failure(SecurityException("Only the Owner (Mr. Hossain) can modify admin permissions."))
        }

        val cleanEmail = adminEmail.trim().lowercase()
        if (cleanEmail.equals(OWNER_EMAIL, ignoreCase = true)) {
            return Result.failure(SecurityException("Owner permissions are fixed and complete."))
        }

        return try {
            // 1. Immediately update local cache
            val current = getCachedAdmins().toMutableList()
            val index = current.indexOfFirst { it.email.equals(cleanEmail, ignoreCase = true) }
            if (index >= 0) {
                val updated = current[index].copy(permissions = newPermissions)
                current[index] = updated
                saveCachedAdmins(current)
            }

            // 2. Attempt cloud update
            try {
                ensureFirebaseAuth()
                firestore.collection(COLLECTION_ADMINS)
                    .document(cleanEmail)
                    .update("permissions", newPermissions)
                    .await()
            } catch (e: Exception) {
                Log.d("AuthRoleManager", "Admin permissions updated locally, cloud sync deferred: ${e.message}")
            }

            logAuditEvent(
                AuditLogEntry(
                    actorUid = actorRole.uid,
                    actorEmail = actorRole.email,
                    role = "OWNER",
                    action = "UPDATE_PERMISSIONS",
                    target = cleanEmail,
                    details = "Updated permissions: ${newPermissions.joinToString()}",
                    isSuccess = true
                )
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Log.d("AuthRoleManager", "Error updating admin permissions: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun logAuditEvent(event: AuditLogEntry) {
        // 1. Always record in local vault
        val current = getCachedAuditLogs().toMutableList()
        current.add(0, event)
        saveCachedAuditLogs(current)

        // 2. Attempt cloud sync
        try {
            ensureFirebaseAuth()
            firestore.collection(COLLECTION_AUDIT_LOGS)
                .document(event.id)
                .set(event.toMap())
                .await()
        } catch (e: Exception) {
            Log.d("AuthRoleManager", "Audit log locally recorded, cloud sync deferred: ${e.message}")
        }
    }

    suspend fun getAuditLogs(limit: Int = 50): List<AuditLogEntry> {
        val localLogs = getCachedAuditLogs()
        return try {
            ensureFirebaseAuth()
            val snapshot = firestore.collection(COLLECTION_AUDIT_LOGS)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get()
                .await()

            val remoteLogs = snapshot.documents.mapNotNull { doc ->
                AuditLogEntry.fromMap(doc.id, doc.data)
            }
            if (remoteLogs.isNotEmpty()) {
                val combined = (remoteLogs + localLogs).distinctBy { it.id }.sortedByDescending { it.timestamp }
                saveCachedAuditLogs(combined)
                combined.take(limit)
            } else {
                localLogs.take(limit)
            }
        } catch (e: Exception) {
            Log.d("AuthRoleManager", "Using secure local vault for audit logs: ${e.message}")
            localLogs.take(limit)
        }
    }

    suspend fun getManagedUsers(actorRole: UserAuthRoleInfo, limit: Int = 50): Result<List<ManagedUserRecord>> {
        if (!actorRole.hasPermission(AppPermission.VIEW_USERS)) {
            return Result.failure(SecurityException("Access Denied: Missing VIEW_USERS permission."))
        }

        val localUsers = getCachedUsers()
        return try {
            ensureFirebaseAuth()
            val snapshot = firestore.collection(COLLECTION_USERS)
                .limit(limit.toLong())
                .get()
                .await()

            val remoteUsers = snapshot.documents.mapNotNull { doc ->
                ManagedUserRecord.fromMap(doc.id, doc.data)
            }

            if (remoteUsers.isNotEmpty()) {
                val combined = (remoteUsers + localUsers).distinctBy { it.uid }
                saveCachedUsers(combined)
                Result.success(combined.take(limit))
            } else {
                Result.success(localUsers.take(limit))
            }
        } catch (e: Exception) {
            Log.d("AuthRoleManager", "Using secure local vault for managed users: ${e.message}")
            Result.success(localUsers.take(limit))
        }
    }

    suspend fun setUserAccountStatus(
        targetUid: String,
        newStatus: String, // ACTIVE, SUSPENDED
        targetEmail: String,
        actorRole: UserAuthRoleInfo
    ): Result<Unit> {
        if (!actorRole.hasPermission(AppPermission.MANAGE_USERS)) {
            logAuditEvent(
                AuditLogEntry(
                    actorUid = actorRole.uid,
                    actorEmail = actorRole.email,
                    role = actorRole.role.name,
                    action = "MANAGE_USER_DENIED",
                    target = targetEmail.ifBlank { targetUid },
                    details = "Unauthorized attempt to change user status to $newStatus",
                    isSuccess = false
                )
            )
            return Result.failure(SecurityException("Access Denied: Missing MANAGE_USERS permission."))
        }

        if (targetEmail.equals(OWNER_EMAIL, ignoreCase = true)) {
            return Result.failure(SecurityException("The Owner account status cannot be altered."))
        }

        return try {
            // Update local cache
            val current = getCachedUsers().toMutableList()
            val index = current.indexOfFirst { it.uid == targetUid || (it.email.isNotBlank() && it.email.equals(targetEmail, ignoreCase = true)) }
            if (index >= 0) {
                current[index] = current[index].copy(accountStatus = newStatus)
                saveCachedUsers(current)
            }

            // Update Firestore
            try {
                ensureFirebaseAuth()
                val updates = mapOf(
                    "accountStatus" to newStatus,
                    "isSuspended" to (newStatus == "SUSPENDED"),
                    "statusUpdatedAt" to System.currentTimeMillis(),
                    "statusUpdatedBy" to actorRole.email
                )
                firestore.collection(COLLECTION_USERS)
                    .document(targetUid)
                    .set(updates, SetOptions.merge())
                    .await()
            } catch (e: Exception) {
                Log.d("AuthRoleManager", "User status updated locally, cloud sync deferred: ${e.message}")
            }

            logAuditEvent(
                AuditLogEntry(
                    actorUid = actorRole.uid,
                    actorEmail = actorRole.email,
                    role = actorRole.role.name,
                    action = if (newStatus == "SUSPENDED") "SUSPEND_USER" else "ACTIVATE_USER",
                    target = targetEmail.ifBlank { targetUid },
                    details = "Changed account status to $newStatus",
                    isSuccess = true
                )
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Log.d("AuthRoleManager", "Error updating user status: ${e.message}")
            Result.failure(e)
        }
    }
}
