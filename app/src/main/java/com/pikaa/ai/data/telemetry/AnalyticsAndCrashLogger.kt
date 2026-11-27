package com.pikaa.ai.data.telemetry

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.pikaa.ai.data.local.AnalyticsEventEntity
import com.pikaa.ai.data.local.CrashReportEntity
import com.pikaa.ai.data.local.PikaaDao
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.domain.model.CrashReportItem
import com.pikaa.ai.domain.model.UsageAnalyticsSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "PikaaTelemetry"
private const val CRASH_DIR_NAME = "crash_logs"
private const val PENDING_CRASH_FILE = "pending_fatal_crash.json"

/**
 * Clean telemetry and crash logging interface designed so Firebase Analytics /
 * Crashlytics or any external telemetry backend can be plugged in seamlessly.
 */
interface AnalyticsAndCrashLogger {
    fun installCrashHandler()
    fun logEvent(eventName: String, category: String = "general", metadata: String = "")
    fun recordNonFatal(tag: String, throwable: Throwable)
    fun observeUsageSummary(): Flow<UsageAnalyticsSummary>
    fun observeCrashReports(): Flow<List<CrashReportItem>>
    suspend fun buildDiagnosticsReportText(): String
    suspend fun clearDiagnostics()
}

class LocalAnalyticsAndCrashLogger(
    context: Context,
    private val dao: PikaaDao,
    private val preferencesRepository: UserPreferencesRepository
) : AnalyticsAndCrashLogger {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var crashHandlerInstalled = false

    override fun installCrashHandler() {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true

        // Import any fatal crash captured on the previous process run into Room.
        scope.launch {
            importPendingFatalCrashIfPresent()
        }

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                persistFatalCrashToDisk(thread.name, throwable)
            }.onFailure { err ->
                Log.e(TAG, "Unable to write crash snapshot", err)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    override fun logEvent(eventName: String, category: String, metadata: String) {
        val cleanName = eventName.trim().take(64)
        if (cleanName.isEmpty()) return
        scope.launch {
            runCatching {
                if (!preferencesRepository.isAnalyticsEnabled()) return@launch
                dao.insertAnalyticsEvent(
                    AnalyticsEventEntity(
                        id = UUID.randomUUID().toString(),
                        eventName = cleanName,
                        category = category.trim().take(32).ifBlank { "general" },
                        metadata = sanitizeSensitiveData(metadata.trim().take(240)),
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    override fun recordNonFatal(tag: String, throwable: Throwable) {
        scope.launch {
            runCatching {
                val trace = sanitizeSensitiveData(extractStackTrace(throwable)).take(3000)
                val msg = sanitizeSensitiveData("${tag}: ${throwable.message.orEmpty()}").take(300)
                dao.insertCrashReport(
                    CrashReportEntity(
                        id = UUID.randomUUID().toString(),
                        threadName = Thread.currentThread().name,
                        exceptionType = throwable::class.java.simpleName.ifBlank { "Exception" },
                        message = msg,
                        stackTrace = trace,
                        isFatal = false,
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    override fun observeUsageSummary(): Flow<UsageAnalyticsSummary> {
        return combine(
            dao.observeAnalyticsEvents(),
            dao.observeCrashReports()
        ) { events, crashes ->
            UsageAnalyticsSummary(
                totalEvents = events.size,
                messagesSent = events.count { it.eventName == EVENT_MESSAGE_SENT },
                imagesGenerated = events.count { it.eventName == EVENT_IMAGE_GENERATED },
                deepResearchRuns = events.count { it.eventName == EVENT_DEEP_RESEARCH },
                voiceQueries = events.count { it.eventName == EVENT_VOICE_QUERY },
                authEvents = events.count { it.category == CATEGORY_AUTH },
                crashCount = crashes.size
            )
        }
    }

    override fun observeCrashReports(): Flow<List<CrashReportItem>> {
        return dao.observeCrashReports().map { list ->
            list.map { entity ->
                CrashReportItem(
                    id = entity.id,
                    threadName = entity.threadName,
                    exceptionType = entity.exceptionType,
                    message = entity.message,
                    stackTrace = entity.stackTrace,
                    isFatal = entity.isFatal,
                    createdAt = entity.createdAt
                )
            }
        }
    }

    override suspend fun buildDiagnosticsReportText(): String = withContext(Dispatchers.IO) {
        val crashes = dao.getCrashReportsOnce()
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        buildString {
            appendLine("=== Pikaa AI Diagnostics Report ===")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
            appendLine("Encrypted Keystore Vault: ${if (preferencesRepository.isEncryptedStorageActive) "Active (AES-256-GCM)" else "Unavailable"}")
            appendLine("Recorded Crash/Error Logs: ${crashes.size}")
            appendLine()
            if (crashes.isEmpty()) {
                appendLine("No crash reports or non-fatal errors recorded.")
            } else {
                crashes.take(15).forEachIndexed { idx, crash ->
                    appendLine("--- Log #${idx + 1} [${if (crash.isFatal) "FATAL" else "NON-FATAL"}] ---")
                    appendLine("Time: ${formatter.format(Date(crash.createdAt))}")
                    appendLine("Thread: ${crash.threadName}")
                    appendLine("Type: ${crash.exceptionType}")
                    appendLine("Message: ${crash.message}")
                    appendLine(crash.stackTrace.take(1200))
                    appendLine()
                }
            }
        }
    }

    override suspend fun clearDiagnostics(): Unit = withContext(Dispatchers.IO) {
        dao.deleteAllAnalyticsEvents()
        dao.deleteAllCrashReports()
        runCatching {
            val file = File(File(appContext.filesDir, CRASH_DIR_NAME), PENDING_CRASH_FILE)
            if (file.exists()) file.delete()
        }
        Unit
    }

    private fun persistFatalCrashToDisk(threadName: String, throwable: Throwable) {
        val dir = File(appContext.filesDir, CRASH_DIR_NAME).apply { mkdirs() }
        val file = File(dir, PENDING_CRASH_FILE)
        val payload = JSONObject().apply {
            put("id", UUID.randomUUID().toString())
            put("threadName", threadName.take(64))
            put("exceptionType", throwable::class.java.simpleName.ifBlank { "Throwable" })
            put("message", sanitizeSensitiveData(throwable.message.orEmpty()).take(300))
            put("stackTrace", sanitizeSensitiveData(extractStackTrace(throwable)).take(3500))
            put("createdAt", System.currentTimeMillis())
        }
        file.writeText(payload.toString(), Charsets.UTF_8)
    }

    private suspend fun importPendingFatalCrashIfPresent() = withContext(Dispatchers.IO) {
        val file = File(File(appContext.filesDir, CRASH_DIR_NAME), PENDING_CRASH_FILE)
        if (!file.exists()) return@withContext
        runCatching {
            val raw = file.readText(Charsets.UTF_8)
            val json = JSONObject(raw)
            dao.insertCrashReport(
                CrashReportEntity(
                    id = json.optString("id").ifBlank { UUID.randomUUID().toString() },
                    threadName = json.optString("threadName", "main"),
                    exceptionType = json.optString("exceptionType", "UncaughtException"),
                    message = sanitizeSensitiveData(json.optString("message", "")),
                    stackTrace = sanitizeSensitiveData(json.optString("stackTrace", "")),
                    isFatal = true,
                    createdAt = json.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }.also {
            runCatching { file.delete() }
        }
    }

    private fun extractStackTrace(throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        return sw.toString()
    }

    companion object {
        const val EVENT_MESSAGE_SENT = "message_sent"
        const val EVENT_IMAGE_GENERATED = "image_generated"
        const val EVENT_DEEP_RESEARCH = "deep_research_run"
        const val EVENT_VOICE_QUERY = "voice_query"
        const val EVENT_AUTH_LOGIN = "auth_login"
        const val EVENT_AUTH_SIGNUP = "auth_signup"
        const val EVENT_AUTH_LOGOUT = "auth_logout"
        const val EVENT_SYNC_COMPLETED = "sync_completed"
        const val EVENT_FEEDBACK_SUBMITTED = "feedback_submitted"

        const val CATEGORY_CHAT = "chat"
        const val CATEGORY_VISION = "vision"
        const val CATEGORY_VOICE = "voice"
        const val CATEGORY_AUTH = "auth"
        const val CATEGORY_SYNC = "sync"

        private val SECRET_PATTERNS = listOf(
            Regex("""AIza[0-9A-Za-z\-_]{20,}"""),
            Regex("""gsk_[0-9A-Za-z\-_]{16,}"""),
            Regex("""sk-[0-9A-Za-z\-_]{16,}"""),
            Regex("""Bearer\s+[0-9A-Za-z\-_.=:+/]{12,}""", RegexOption.IGNORE_CASE),
            Regex("""(password|token|secret|apikey|api_key)\s*[:=]\s*[^\s,;]+""", RegexOption.IGNORE_CASE)
        )

        fun sanitizeSensitiveData(input: String): String {
            var result = input
            SECRET_PATTERNS.forEach { regex ->
                result = result.replace(regex, "[REDACTED]")
            }
            return result
        }
    }
}
