package com.pikaa.ai.data.assistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.pikaa.ai.domain.model.AssistantActionResult
import com.pikaa.ai.domain.model.AssistantActionType
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Safely parses natural-language Android Personal Assistant intents from user messages
 * and executes them using standard Android Intents, BatteryManager, CameraManager,
 * AudioManager, FileProvider, and optional NotificationListenerService.
 */
object AndroidAssistantExecutor {

    @Volatile
    private var torchEnabledState: Boolean = false

    private val ALARM_REGEX = Regex(
        pattern = """(?i)(?:set|create|wake\s+me(?:\s+up)?|add)\s+(?:an?\s+)?alarm(?:\s+(?:for|at))?\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm)?(?:\s+(?:for|called|named|labeled)\s+(.+))?"""
    )

    private val CALENDAR_REGEX = Regex(
        pattern = """(?i)(?:add|create|schedule)\s+(?:a\s+)?(?:calendar\s+event|event|meeting|appointment)(?:\s+(?:called|named|titled|for))?\s*(.+)"""
    )

    private val VOLUME_PERCENT_REGEX = Regex(
        pattern = """(?i)(?:set|change)\s+(?:media\s+)?volume\s+(?:to\s+)?(\d{1,3})\s*%?"""
    )

    private val CALL_REGEX = Regex(
        pattern = """(?i)^(?:call|dial|phone|ring)\s+(.+)$"""
    )

    private val SMS_REGEX = Regex(
        pattern = """(?i)^(?:send\s+(?:an?\s+)?(?:sms|text|message)|text|sms)\s+(?:to\s+)?([+\d\s().\-]{3,24})(?:\s+(?:saying|that|:|-)\s*(.+)|\s+(.+))?$"""
    )

    private val NAVIGATION_REGEX = Regex(
        pattern = """(?i)^(?:navigate|directions|route|drive|take\s+me|go)\s+to\s+(.+)$"""
    )

    private val SHARE_FILE_REGEX = Regex(
        pattern = """(?i)^share\s+(?:a\s+)?(?:file|document|note|report|summary|text)(?:\s+(?:about|with|containing|saying|:)\s*(.+))?$"""
    )

    private val OPEN_APP_REGEX = Regex(
        pattern = """(?i)^(?:open|launch|start)\s+(?:the\s+)?(.+?)(?:\s+app)?$"""
    )

    fun tryExecuteIntent(
        context: Context,
        rawInput: String,
        notificationSummaryOptIn: Boolean = false,
        latestAssistantContent: String? = null
    ): AssistantActionResult? {
        val text = rawInput.trim()
        val lower = text.lowercase(Locale.US)
        if (text.length > 220) return null

        // 1. Check Battery Level & Charging Status (BatteryManager)
        if (isBatteryQuery(lower)) {
            return readBatteryStatus(context)
        }

        // 2. Optional Notification Summary (NotificationListenerService)
        if (isNotificationSummaryQuery(lower)) {
            val (ok, summary) = NotificationAccessHelper.buildSummaryText(
                context = context,
                optInEnabled = notificationSummaryOptIn
            )
            return AssistantActionResult(
                type = AssistantActionType.NOTIFICATION_SUMMARY,
                title = if (ok) "Notification Summary" else "Notification Access Needed",
                summary = summary,
                succeeded = ok
            )
        }

        // 3. Make Phone Calls (Intent.ACTION_DIAL by default for safety)
        CALL_REGEX.find(text)?.let { match ->
            val target = match.groupValues[1].trim()
            if (target.isNotEmpty() && !lower.contains("api") && !lower.contains("function")) {
                return openPhoneDialer(context, target)
            }
        }

        // 4. Send SMS (Intent.ACTION_SENDTO with smsto: pre-filled for user confirmation)
        SMS_REGEX.find(text)?.let { match ->
            val recipient = match.groupValues[1].trim()
            val message = match.groupValues[2].ifBlank { match.groupValues[3] }.trim()
            return composeSms(context, recipient, message)
        }

        // 5. Navigation Assistance (Google Maps turn-by-turn google.navigation: / geo:)
        NAVIGATION_REGEX.find(text)?.let { match ->
            val destination = match.groupValues[1].trim()
            if (destination.isNotEmpty() && !destination.contains("settings", ignoreCase = true)) {
                return launchNavigation(context, destination)
            }
        }

        // 6. Share File via FileProvider & Android Share Sheet
        SHARE_FILE_REGEX.find(text)?.let { match ->
            val explicitText = match.groupValues[1].trim()
            val contentToShare = explicitText.ifBlank {
                latestAssistantContent?.trim().orEmpty()
            }.ifBlank {
                "Shared from Pikaa AI Assistant on ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())}."
            }
            return shareTextAsFile(context, contentToShare)
        }

        // 7. Flashlight / Torch Control
        if (lower.contains("flashlight") || lower.contains("torch")) {
            val targetEnable = when {
                lower.contains("off") || lower.contains("disable") || lower.contains("stop") -> false
                lower.contains("on") || lower.contains("enable") -> true
                lower.contains("toggle") -> !torchEnabledState
                else -> !torchEnabledState
            }
            return toggleFlashlight(context, targetEnable)
        }

        // 8. Set Alarm via AlarmClock.ACTION_SET_ALARM
        ALARM_REGEX.find(text)?.let { match ->
            var hour = match.groupValues[1].toIntOrNull() ?: return null
            val minute = (match.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
            val amPm = match.groupValues[3].lowercase(Locale.US)
            val label = match.groupValues[4].trim().ifBlank { "Pikaa AI Alarm" }
            if (amPm == "pm" && hour in 1..11) hour += 12
            if (amPm == "am" && hour == 12) hour = 0
            hour = hour.coerceIn(0, 23)
            return setAlarm(context, hour, minute, label)
        }

        // 9. Calendar Event via CalendarContract.Events
        CALENDAR_REGEX.find(text)?.let { match ->
            val title = match.groupValues[1].trim().ifBlank { "Pikaa AI Event" }
            return insertCalendarEvent(context, title)
        }

        // 10. Adjust Volume via AudioManager
        VOLUME_PERCENT_REGEX.find(text)?.let { match ->
            val pct = (match.groupValues[1].toIntOrNull() ?: 50).coerceIn(0, 100)
            return setVolumePercent(context, pct)
        }
        if (lower.contains("volume")) {
            return when {
                lower.contains("up") || lower.contains("increase") || lower.contains("louder") || lower.contains("raise") ->
                    adjustVolume(context, AudioManager.ADJUST_RAISE, "Increased media volume")
                lower.contains("down") || lower.contains("decrease") || lower.contains("lower") || lower.contains("quieter") ->
                    adjustVolume(context, AudioManager.ADJUST_LOWER, "Decreased media volume")
                lower.contains("unmute") ->
                    adjustVolume(context, AudioManager.ADJUST_UNMUTE, "Unmuted media audio")
                lower.contains("mute") || lower.contains("silent") ->
                    adjustVolume(context, AudioManager.ADJUST_MUTE, "Muted media audio")
                else -> null
            }
        }

        // 11. Music Media Controls via AudioManager.dispatchMediaKeyEvent
        when {
            lower == "pause music" || lower == "stop music" || lower == "pause song" ->
                return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PAUSE, "Paused music playback")
            lower == "play music" || lower == "resume music" || lower == "play song" ->
                return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY, "Resumed music playback")
            lower == "play pause" || lower == "toggle music" ->
                return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Toggled music play/pause")
            lower == "next song" || lower == "next track" || lower == "skip song" || lower == "skip track" ->
                return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT, "Skipped to next track")
            lower == "previous song" || lower == "previous track" || lower == "last song" ->
                return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Returned to previous track")
        }

        // 12. Phone Settings Shortcuts
        if (lower.contains("settings") && (lower.startsWith("open") || lower.startsWith("show") || lower.startsWith("go to") || lower.endsWith("settings"))) {
            return openPhoneSettingsShortcut(context, lower)
        }

        // 13. Open Installed Apps (safe launcher query — no QUERY_ALL_PACKAGES)
        OPEN_APP_REGEX.find(text)?.let { match ->
            val targetName = match.groupValues[1].trim()
            if (targetName.isNotEmpty() && !targetName.contains("http") && targetName.length <= 36) {
                return openInstalledApp(context, targetName)
            }
        }

        return null
    }

    private fun isBatteryQuery(lower: String): Boolean {
        if (!lower.contains("battery") && !lower.contains("charging")) return false
        if (lower.contains("settings")) return false
        return lower.contains("battery level") ||
            lower.contains("battery status") ||
            lower.contains("battery percent") ||
            lower.contains("check battery") ||
            lower.contains("how much battery") ||
            lower.contains("my battery") ||
            lower.contains("is my phone charging") ||
            lower == "battery"
    }

    private fun isNotificationSummaryQuery(lower: String): Boolean {
        return lower.contains("summarize notifications") ||
            lower.contains("summarize my notifications") ||
            lower.contains("notification summary") ||
            lower.contains("read notifications") ||
            lower.contains("read my notifications") ||
            lower.contains("check my notifications")
    }

    private fun readBatteryStatus(context: Context): AssistantActionResult {
        return runCatching {
            val batteryStatusIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

            val levelFromIntent = batteryStatusIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scaleFromIntent = batteryStatusIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val percent = when {
                levelFromIntent >= 0 && scaleFromIntent > 0 -> ((levelFromIntent * 100f) / scaleFromIntent).toInt()
                batteryManager != null -> batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                else -> -1
            }.coerceIn(0, 100)

            val status = batteryStatusIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val plugged = batteryStatusIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            val tempTenths = batteryStatusIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1

            val sourceLabel = when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> "AC adapter"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "wireless charger"
                else -> null
            }

            val chargingPhrase = when (status) {
                BatteryManager.BATTERY_STATUS_FULL -> "fully charged"
                BatteryManager.BATTERY_STATUS_CHARGING ->
                    if (sourceLabel != null) "charging via $sourceLabel" else "currently charging"
                else -> "running on battery (not charging)"
            }

            val tempPart = if (tempTenths > 0) {
                val c = tempTenths / 10.0
                String.format(Locale.US, " Battery temperature is %.1f°C.", c)
            } else {
                ""
            }

            val advice = when {
                percent <= 15 && status != BatteryManager.BATTERY_STATUS_CHARGING ->
                    " Consider plugging in soon or turning on Battery Saver."
                percent >= 95 && status == BatteryManager.BATTERY_STATUS_CHARGING ->
                    " You're nearly topped up and ready to unplug."
                else -> ""
            }

            AssistantActionResult(
                type = AssistantActionType.BATTERY_STATUS,
                title = "$percent% · ${chargingPhrase.replaceFirstChar { it.uppercase() }}",
                summary = "Your device battery is at **$percent%** and is $chargingPhrase.$tempPart$advice",
                succeeded = true
            )
        }.getOrElse { err ->
            AssistantActionResult(
                type = AssistantActionType.BATTERY_STATUS,
                title = "Battery Status Unavailable",
                summary = err.localizedMessage ?: "Couldn't read battery telemetry right now.",
                succeeded = false
            )
        }
    }

    private fun openPhoneDialer(context: Context, target: String): AssistantActionResult {
        val sanitizedNumber = target.filter { it.isDigit() || it in setOf('+', '*', '#', '-') }
        return runCatching {
            val intent = if (sanitizedNumber.length >= 3) {
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(sanitizedNumber)}"))
            } else {
                Intent(Intent.ACTION_DIAL)
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AssistantActionResult(
                type = AssistantActionType.PHONE_CALL,
                title = if (sanitizedNumber.length >= 3) "Dialer Ready ($sanitizedNumber)" else "Opened Phone Dialer",
                summary = if (sanitizedNumber.length >= 3) {
                    "Opened your Phone dialer with $sanitizedNumber pre-filled so you can confirm before calling."
                } else {
                    "Opened your Phone dialer to call \"$target\" safely."
                },
                succeeded = true
            )
        }.getOrElse { err ->
            AssistantActionResult(
                type = AssistantActionType.PHONE_CALL,
                title = "Dialer Unavailable",
                summary = err.localizedMessage ?: "No compatible Phone dialer app is installed on this device.",
                succeeded = false
            )
        }
    }

    /**
     * Direct call helper only invoked after explicit user confirmation + CALL_PHONE permission grant.
     */
    fun executeDirectCallIfPermitted(context: Context, rawPhoneNumber: String): AssistantActionResult {
        val sanitized = rawPhoneNumber.filter { it.isDigit() || it in setOf('+', '*', '#', '-') }
        if (sanitized.length < 3) {
            return AssistantActionResult(
                type = AssistantActionType.PHONE_CALL,
                title = "Invalid Phone Number",
                summary = "Please provide a valid phone number to place a call.",
                succeeded = false
            )
        }
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            return openPhoneDialer(context, sanitized)
        }
        return runCatching {
            val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(sanitized)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(callIntent)
            AssistantActionResult(
                type = AssistantActionType.PHONE_CALL,
                title = "Calling $sanitized",
                summary = "Placed direct phone call to $sanitized after confirmation.",
                succeeded = true
            )
        }.getOrElse {
            openPhoneDialer(context, sanitized)
        }
    }

    private fun composeSms(context: Context, recipient: String, message: String): AssistantActionResult {
        val sanitizedRecipient = recipient.filter { it.isDigit() || it in setOf('+', '-') }
        return runCatching {
            val smsUri = Uri.parse("smsto:${Uri.encode(sanitizedRecipient)}")
            val intent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
                if (message.isNotBlank()) {
                    putExtra("sms_body", message.take(500))
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AssistantActionResult(
                type = AssistantActionType.SEND_SMS,
                title = "SMS Drafted to $sanitizedRecipient",
                summary = if (message.isNotBlank()) {
                    "Opened your Messages app to $sanitizedRecipient with \"$message\" pre-filled for confirmation."
                } else {
                    "Opened your Messages app addressed to $sanitizedRecipient."
                },
                succeeded = true
            )
        }.getOrElse { err ->
            AssistantActionResult(
                type = AssistantActionType.SEND_SMS,
                title = "Messages App Unavailable",
                summary = err.localizedMessage ?: "No SMS messaging app found on this device.",
                succeeded = false
            )
        }
    }

    private fun launchNavigation(context: Context, destination: String): AssistantActionResult {
        val cleanDest = destination.trim().take(120)
        val encoded = Uri.encode(cleanDest)

        // 1. Try Google Maps turn-by-turn navigation first
        val mapsTurnByTurn = runCatching {
            val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded")).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(navIntent)
        }
        if (mapsTurnByTurn.isSuccess) {
            return AssistantActionResult(
                type = AssistantActionType.NAVIGATION,
                title = "Navigating to $cleanDest",
                summary = "Started turn-by-turn navigation to \"$cleanDest\" in Google Maps.",
                succeeded = true
            )
        }

        // 2. Fallback to standard geo: URI
        val geoFallback = runCatching {
            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(geoIntent)
        }
        if (geoFallback.isSuccess) {
            return AssistantActionResult(
                type = AssistantActionType.NAVIGATION,
                title = "Directions to $cleanDest",
                summary = "Opened your Maps app with directions for \"$cleanDest\".",
                succeeded = true
            )
        }

        // 3. Final fallback to HTTPS web maps
        return runCatching {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
            AssistantActionResult(
                type = AssistantActionType.NAVIGATION,
                title = "Maps Opened for $cleanDest",
                summary = "Opened Google Maps in your browser for \"$cleanDest\".",
                succeeded = true
            )
        }.getOrElse { err ->
            AssistantActionResult(
                type = AssistantActionType.NAVIGATION,
                title = "Navigation Unavailable",
                summary = err.localizedMessage ?: "No Maps or browser app available to navigate to \"$cleanDest\".",
                succeeded = false
            )
        }
    }

    fun shareTextAsFile(
        context: Context,
        content: String,
        filePrefix: String = "pikaa_share"
    ): AssistantActionResult {
        return runCatching {
            val dir = File(context.cacheDir, "shared_files").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outFile = File(dir, "${filePrefix}_$stamp.txt")
            outFile.writeText(content, Charsets.UTF_8)

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "Shared from Pikaa AI")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share File via Pikaa AI").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)

            AssistantActionResult(
                type = AssistantActionType.SHARE_FILE,
                title = "File Ready to Share",
                summary = "Created ${outFile.name} via FileProvider and opened the Android Share Sheet.",
                succeeded = true
            )
        }.getOrElse { err ->
            AssistantActionResult(
                type = AssistantActionType.SHARE_FILE,
                title = "File Share Failed",
                summary = err.localizedMessage ?: "Unable to prepare file for sharing right now.",
                succeeded = false
            )
        }
    }

    private fun toggleFlashlight(context: Context, enable: Boolean): AssistantActionResult {
        return runCatching {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: throw IllegalStateException("CameraManager unavailable")
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: throw IllegalStateException("No camera flash hardware detected on this device.")

            cameraManager.setTorchMode(cameraId, enable)
            torchEnabledState = enable
            AssistantActionResult(
                type = AssistantActionType.FLASHLIGHT,
                title = if (enable) "Flashlight Turned On" else "Flashlight Turned Off",
                summary = if (enable) "Camera torch is now illuminated." else "Camera torch has been switched off.",
                succeeded = true
            )
        }.getOrElse { err ->
            AssistantActionResult(
                type = AssistantActionType.FLASHLIGHT,
                title = "Flashlight Unavailable",
                summary = err.localizedMessage ?: "This device or emulator does not expose a camera flash.",
                succeeded = false
            )
        }
    }

    private fun setAlarm(
        context: Context,
        hour: Int,
        minute: Int,
        label: String
    ): AssistantActionResult {
        val formattedTime = String.format(Locale.US, "%02d:%02d", hour, minute)
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AssistantActionResult(
                type = AssistantActionType.SET_ALARM,
                title = "Alarm Ready for $formattedTime",
                summary = "Opened Clock to confirm alarm \"$label\" at $formattedTime.",
                succeeded = true
            )
        }.getOrElse { err ->
            AssistantActionResult(
                type = AssistantActionType.SET_ALARM,
                title = "Couldn't Open Alarm Clock",
                summary = err.localizedMessage ?: "No compatible Clock app found to schedule $formattedTime.",
                succeeded = false
            )
        }
    }

    private fun insertCalendarEvent(context: Context, title: String): AssistantActionResult {
        return runCatching {
            val start = Calendar.getInstance().apply {
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
            }.timeInMillis
            val end = start + 60 * 60 * 1000L
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, title)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AssistantActionResult(
                type = AssistantActionType.CALENDAR_EVENT,
                title = "Calendar Event Drafted",
                summary = "Opened Calendar to save \"$title\".",
                succeeded = true
            )
        }.getOrElse { err ->
            AssistantActionResult(
                type = AssistantActionType.CALENDAR_EVENT,
                title = "Calendar Unavailable",
                summary = err.localizedMessage ?: "No Calendar app found to add \"$title\".",
                succeeded = false
            )
        }
    }

    private fun adjustVolume(context: Context, direction: Int, message: String): AssistantActionResult {
        return runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
            val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val pct = (current * 100) / max
            AssistantActionResult(
                type = AssistantActionType.VOLUME,
                title = message,
                summary = "Media volume is now at $pct%.",
                succeeded = true
            )
        }.getOrElse { err ->
            AssistantActionResult(
                type = AssistantActionType.VOLUME,
                title = "Volume Control Failed",
                summary = err.localizedMessage ?: "Unable to adjust device volume.",
                succeeded = false
            )
        }
    }

    private fun setVolumePercent(context: Context, percent: Int): AssistantActionResult {
        return runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val targetIndex = ((percent / 100f) * max).toInt().coerceIn(0, max)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, AudioManager.FLAG_SHOW_UI)
            AssistantActionResult(
                type = AssistantActionType.VOLUME,
                title = "Volume Set to $percent%",
                summary = "Adjusted Android media stream volume to $percent%.",
                succeeded = true
            )
        }.getOrElse { err ->
            AssistantActionResult(
                type = AssistantActionType.VOLUME,
                title = "Volume Control Failed",
                summary = err.localizedMessage ?: "Unable to set media volume.",
                succeeded = false
            )
        }
    }

    private fun dispatchMediaKey(context: Context, keyCode: Int, label: String): AssistantActionResult {
        return runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            AssistantActionResult(
                type = AssistantActionType.MEDIA_CONTROL,
                title = label,
                summary = "Dispatched Android media key command to the active music player.",
                succeeded = true
            )
        }.getOrElse { err ->
            AssistantActionResult(
                type = AssistantActionType.MEDIA_CONTROL,
                title = "Media Control Failed",
                summary = err.localizedMessage ?: "Unable to control media playback.",
                succeeded = false
            )
        }
    }

    private fun openPhoneSettingsShortcut(context: Context, lowerQuery: String): AssistantActionResult {
        val (action, label) = when {
            lowerQuery.contains("wi-fi") || lowerQuery.contains("wifi") ->
                Settings.ACTION_WIFI_SETTINGS to "Wi-Fi Settings"
            lowerQuery.contains("bluetooth") ->
                Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth Settings"
            lowerQuery.contains("display") || lowerQuery.contains("brightness") ->
                Settings.ACTION_DISPLAY_SETTINGS to "Display Settings"
            lowerQuery.contains("sound") || lowerQuery.contains("audio") ->
                Settings.ACTION_SOUND_SETTINGS to "Sound Settings"
            lowerQuery.contains("battery") ->
                Settings.ACTION_BATTERY_SAVER_SETTINGS to "Battery Settings"
            lowerQuery.contains("location") || lowerQuery.contains("gps") ->
                Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Location Settings"
            lowerQuery.contains("notification access") || lowerQuery.contains("notification listener") ->
                Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS to "Notification Access"
            lowerQuery.contains("notification") ->
                Settings.ACTION_APP_NOTIFICATION_SETTINGS to "Notification Settings"
            else ->
                Settings.ACTION_SETTINGS to "Phone Settings"
        }

        return runCatching {
            val intent = Intent(action).apply {
                if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AssistantActionResult(
                type = AssistantActionType.DEVICE_SETTINGS,
                title = "Opened $label",
                summary = "Launched Android $label shortcut safely.",
                succeeded = true
            )
        }.getOrElse {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            AssistantActionResult(
                type = AssistantActionType.DEVICE_SETTINGS,
                title = "Opened System Settings",
                summary = "Redirected to main Android Settings.",
                succeeded = true
            )
        }
    }

    private fun openInstalledApp(context: Context, appQuery: String): AssistantActionResult {
        val pm = context.packageManager
        val normalizedQuery = appQuery.lowercase(Locale.US).trim()

        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(launcherIntent, 0)

        val matched = resolveInfos.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.US)
            label == normalizedQuery
        } ?: resolveInfos.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.US)
            label.contains(normalizedQuery) || info.activityInfo.packageName.lowercase(Locale.US).contains(normalizedQuery)
        }

        if (matched != null) {
            val packageName = matched.activityInfo.packageName
            val appLabel = matched.loadLabel(pm).toString()
            val launch = pm.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null) {
                return runCatching {
                    context.startActivity(launch)
                    AssistantActionResult(
                        type = AssistantActionType.OPEN_APP,
                        title = "Launched $appLabel",
                        summary = "Opened installed app ($packageName).",
                        succeeded = true
                    )
                }.getOrElse { err ->
                    AssistantActionResult(
                        type = AssistantActionType.OPEN_APP,
                        title = "Couldn't Open $appLabel",
                        summary = err.localizedMessage ?: "Failed to start $appLabel.",
                        succeeded = false
                    )
                }
            }
        }

        return AssistantActionResult(
            type = AssistantActionType.OPEN_APP,
            title = "App Not Found",
            summary = "No installed launcher app matching \"$appQuery\" was found on this device.",
            succeeded = false
        )
    }
}
