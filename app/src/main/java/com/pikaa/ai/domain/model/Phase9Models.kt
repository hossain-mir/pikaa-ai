package com.pikaa.ai.domain.model

enum class AuthProviderType(val displayName: String) {
    GUEST("Guest Mode"),
    EMAIL("Email Account"),
    GOOGLE("Google Account");

    companion object {
        fun fromName(name: String?): AuthProviderType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: GUEST
    }
}

data class AuthUser(
    val uid: String = "guest_local",
    val displayName: String = "Guest Explorer",
    val email: String = "",
    val photoUrl: String? = null,
    val provider: AuthProviderType = AuthProviderType.GUEST,
    val isGuest: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    val initials: String
        get() {
            val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> "G"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts[0].first()}${parts[1].first()}".uppercase()
            }
        }
}

data class AuthSessionState(
    val user: AuthUser = AuthUser(),
    val isAuthenticated: Boolean = false,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isGoogleSignInConfigured: Boolean = false,
    val isBackendAuthConfigured: Boolean = false
)

enum class SyncStatus(val label: String) {
    IDLE("Ready"),
    SYNCING("Syncing..."),
    SYNCED("Up to Date"),
    OFFLINE("Offline"),
    REQUIRES_LOGIN("Sign In Required"),
    ERROR("Sync Error")
}

data class SyncState(
    val status: SyncStatus = SyncStatus.IDLE,
    val lastSyncedAt: Long = 0L,
    val syncedConversationCount: Int = 0,
    val message: String = "Sign in to enable cloud sync across devices."
)

data class DailyUsageSnapshot(
    val dateKey: String = "",
    val messagesUsedToday: Int = 0,
    val dailyLimit: Int = 50,
    val totalMessagesAllTime: Int = 0,
    val isGuestTier: Boolean = true
) {
    val progressFraction: Float
        get() = if (dailyLimit <= 0) 0f else (messagesUsedToday.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f)

    val remainingToday: Int
        get() = (dailyLimit - messagesUsedToday).coerceAtLeast(0)

    val isSoftLimitReached: Boolean
        get() = messagesUsedToday >= dailyLimit
}

data class CrashReportItem(
    val id: String,
    val threadName: String,
    val exceptionType: String,
    val message: String,
    val stackTrace: String,
    val isFatal: Boolean,
    val createdAt: Long
)

data class UsageAnalyticsSummary(
    val totalEvents: Int = 0,
    val messagesSent: Int = 0,
    val imagesGenerated: Int = 0,
    val deepResearchRuns: Int = 0,
    val voiceQueries: Int = 0,
    val authEvents: Int = 0,
    val crashCount: Int = 0
)

enum class LegalDocumentType(val title: String) {
    PRIVACY_POLICY("Privacy Policy"),
    TERMS_CONDITIONS("Terms & Conditions"),
    FAIR_USAGE("Fair Usage Policy");

    companion object {
        fun fromName(name: String?): LegalDocumentType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PRIVACY_POLICY
    }
}

enum class FeedbackCategory(val label: String) {
    BUG_REPORT("Bug Report"),
    FEATURE_REQUEST("Feature Request"),
    AI_QUALITY("AI Quality"),
    UI_UX("Design & UX"),
    OTHER("General")
}
