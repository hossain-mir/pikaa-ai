package com.pikaa.ai.data.assistant

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.CopyOnWriteArrayList

data class EphemeralNotificationEntry(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val snippet: String,
    val postedAt: Long
)

/**
 * Optional, strictly opt-in Android NotificationListenerService.
 * Keeps only a short in-memory snapshot of active non-ongoing notifications so Pikaa AI
 * can summarize recent notifications on user request. Never persists notifications to disk.
 */
class PikaaNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationSummaryStore.clear()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null || sbn.isOngoing) return
        val entry = extractEntry(sbn) ?: return
        NotificationSummaryStore.addOrUpdate(entry)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshActiveNotifications()
    }

    private fun refreshActiveNotifications() {
        val entries = runCatching {
            activeNotifications.orEmpty()
                .filter { !it.isOngoing }
                .mapNotNull { extractEntry(it) }
                .sortedByDescending { it.postedAt }
                .take(MAX_STORED_ENTRIES)
        }.getOrDefault(emptyList())
        NotificationSummaryStore.replaceAll(entries)
    }

    private fun extractEntry(sbn: StatusBarNotification): EphemeralNotificationEntry? {
        val extras = sbn.notification?.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return null

        val appLabel = runCatching {
            val pm = applicationContext.packageManager
            val appInfo = pm.getApplicationInfo(sbn.packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        }.getOrDefault(sbn.packageName.substringAfterLast('.'))

        return EphemeralNotificationEntry(
            packageName = sbn.packageName,
            appLabel = appLabel.take(32),
            title = title.take(80),
            snippet = text.take(120),
            postedAt = sbn.postTime
        )
    }

    companion object {
        private const val MAX_STORED_ENTRIES = 20
    }
}

object NotificationSummaryStore {
    private val entries = CopyOnWriteArrayList<EphemeralNotificationEntry>()

    fun addOrUpdate(entry: EphemeralNotificationEntry) {
        entries.add(0, entry)
        while (entries.size > 20) {
            entries.removeAt(entries.lastIndex)
        }
    }

    fun replaceAll(newEntries: List<EphemeralNotificationEntry>) {
        entries.clear()
        entries.addAll(newEntries.take(20))
    }

    fun snapshot(): List<EphemeralNotificationEntry> = entries.toList()

    fun clear() {
        entries.clear()
    }
}

object NotificationAccessHelper {

    fun isNotificationAccessGranted(context: Context): Boolean {
        return runCatching {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            val expected = ComponentName(context, PikaaNotificationListenerService::class.java)
            enabledListeners.split(":").any { raw ->
                val comp = ComponentName.unflattenFromString(raw)
                comp != null && comp.packageName == expected.packageName && comp.className == expected.className
            }
        }.getOrDefault(false)
    }

    fun openNotificationAccessSettings(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun buildSummaryText(context: Context, optInEnabled: Boolean): Pair<Boolean, String> {
        if (!optInEnabled) {
            return false to "Notification Summary is currently turned off. Enable \"Optional Notification Summary\" in Settings -> Notifications to let Pikaa summarize alerts locally."
        }
        if (!isNotificationAccessGranted(context)) {
            openNotificationAccessSettings(context)
            return false to "Android Notification Access is not granted yet. Opened Android Notification Access settings — enable Pikaa AI to summarize recent notifications."
        }
        val items = NotificationSummaryStore.snapshot()
        if (items.isEmpty()) {
            return true to "You're all caught up! There are currently no recent unread notifications to summarize."
        }
        val grouped = items.groupBy { it.appLabel }
        val summary = buildString {
            appendLine("Here's a quick summary of your ${items.size} recent notifications:")
            grouped.entries.take(6).forEach { (appName, list) ->
                val latest = list.first()
                val detail = listOf(latest.title, latest.snippet)
                    .filter { it.isNotBlank() }
                    .joinToString(" — ")
                    .take(110)
                val countSuffix = if (list.size > 1) " (+${list.size - 1} more)" else ""
                appendLine("- **$appName**$countSuffix: $detail")
            }
        }.trim()
        return true to summary
    }
}
