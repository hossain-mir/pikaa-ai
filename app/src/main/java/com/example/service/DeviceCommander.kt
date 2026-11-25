package com.example.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.hardware.camera2.CameraManager
import com.example.plugin.PluginDataManager
import com.example.plugin.PluginRegistry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DeviceCommandResult(
    val isHandled: Boolean,
    val feedback: String,
    val commandType: String = ""
)

class DeviceCommander(private val context: Context) {

    fun evaluateAndExecute(input: String): DeviceCommandResult {
        val clean = input.lowercase().trim()

        val pluginManager = PluginDataManager.getInstance(context)

        // 0. Plugin Hub Query
        if (clean.matches(Regex(".*(open plugins|show plugins|list plugins|plugin apps|installed plugins|plugins hub|plugins).*"))
            && (clean.contains("open") || clean.contains("show") || clean.contains("list") || clean == "plugins")
        ) {
            return DeviceCommandResult(
                isHandled = true,
                feedback = "🧩 [Plugin Hub] 9 Modular Plugin Apps installed: Smart Calculator, Weather Radar, Quick Memos, Focus Pomodoro, Live Translator, QR Studio, Device Tools, Daily Tasks, and Deep Web Search. Tap the '🧩' icon in the top header to manage them!",
                commandType = "plugin_hub"
            )
        }

        // 0.1 Torch / Flashlight Control (Hardware Plugin)
        if (clean.contains("torch") || clean.contains("flashlight")) {
            if (clean.contains("on") || clean.contains("chalao") || clean.contains("jalao")) {
                return try {
                    val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                    val cameraId = cameraManager?.cameraIdList?.firstOrNull()
                    if (cameraId != null) cameraManager.setTorchMode(cameraId, true)
                    DeviceCommandResult(isHandled = true, feedback = "📱 [Device Tools Plugin] LED Torch Flashlight is turned ON, Sir.", commandType = "torch_on")
                } catch (_: Exception) {
                    DeviceCommandResult(isHandled = true, feedback = "Sir, torch turn on korte parini.", commandType = "torch_error")
                }
            } else if (clean.contains("off") || clean.contains("bondho") || clean.contains("nibhao")) {
                return try {
                    val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                    val cameraId = cameraManager?.cameraIdList?.firstOrNull()
                    if (cameraId != null) cameraManager.setTorchMode(cameraId, false)
                    DeviceCommandResult(isHandled = true, feedback = "📱 [Device Tools Plugin] LED Torch Flashlight is turned OFF, Sir.", commandType = "torch_off")
                } catch (_: Exception) {
                    DeviceCommandResult(isHandled = true, feedback = "Sir, torch turn off korte parini.", commandType = "torch_error")
                }
            }
        }

        // 0.2 Weather Plugin Query
        if (clean.startsWith("weather") || clean.contains("abohawa") || clean.contains("forecast") || clean.contains("ajker weather")) {
            val cityCandidate = clean
                .replace("weather in", "")
                .replace("weather of", "")
                .replace("weather", "")
                .replace("forecast of", "")
                .replace("forecast in", "")
                .replace("forecast", "")
                .replace("ajker", "")
                .replace("abohawa", "")
                .replace("kemon", "")
                .trim()
            val city = if (cityCandidate.isNotBlank()) cityCandidate else "Dhaka"
            val w = pluginManager.getWeatherForCity(city)
            return DeviceCommandResult(
                isHandled = true,
                feedback = "🌦️ [Weather Radar Plugin] ${w.city}: ${w.tempC}°C, ${w.condition} (High ${w.highC}°C / Low ${w.lowC}°C), Humidity: ${w.humidity}%, Wind: ${w.windKmh}km/h, AQI: ${w.aqi}.",
                commandType = "weather_plugin"
            )
        }

        // 0.3 Quick Notes Plugin (e.g. "note: buy milk", "save note meeting tomorrow")
        if (clean.startsWith("note:") || clean.startsWith("save note") || clean.startsWith("memo:") || clean.startsWith("jot down")) {
            val content = input
                .replace(Regex("^(?i)(note:|save note|memo:|jot down)\\s*"), "")
                .trim()
            if (content.isNotBlank()) {
                val title = content.take(30) + (if (content.length > 30) "..." else "")
                pluginManager.addOrUpdateNote(title = title, content = content)
                return DeviceCommandResult(
                    isHandled = true,
                    feedback = "📝 [Quick Notes Plugin] Saved memo: \"$title\" into your secure local notes vault.",
                    commandType = "notes_plugin"
                )
            }
        }

        // 0.4 Tasks / Todo Plugin (e.g. "task: call doctor", "add task prepare slides")
        if (clean.startsWith("task:") || clean.startsWith("add task") || clean.startsWith("todo:") || clean.startsWith("todo ")) {
            val taskText = input
                .replace(Regex("^(?i)(task:|add task|todo:|todo)\\s*"), "")
                .trim()
            if (taskText.isNotBlank()) {
                pluginManager.addTask(title = taskText)
                return DeviceCommandResult(
                    isHandled = true,
                    feedback = "🎯 [Tasks Plugin] Added to daily checklist: \"$taskText\".",
                    commandType = "tasks_plugin"
                )
            }
        }

        // 1. Battery Status Check
        if (clean.matches(Regex(".*(battery|charge|charging|battery level|battery koto|charge koto).*"))) {
            return getBatteryStatus()
        }

        // 2. Time and Date Check
        if (clean.matches(Regex(".*(time koto|shomoy koto|current time|what time|ajker tarikh|date koto|today date|current date).*"))
            || clean == "time" || clean == "shomoy" || clean == "date" || clean == "tarikh"
        ) {
            return getCurrentTimeAndDate()
        }

        // 3. Network and Internet Check
        if (clean.matches(Regex(".*(wifi status|network status|internet status|net status|internet check|wifi check).*"))) {
            return getNetworkStatus()
        }

        // 4. Open YouTube
        if (clean.contains("youtube") && (clean.contains("open") || clean.contains("kholo") || clean.contains("chalao") || clean.contains("start"))) {
            return launchAppOrWeb(
                packageName = "com.google.android.youtube",
                webFallbackUrl = "https://www.youtube.com",
                appName = "YouTube"
            )
        }

        // 5. Open WhatsApp
        if (clean.contains("whatsapp") && (clean.contains("open") || clean.contains("kholo") || clean.contains("start"))) {
            return launchAppOrWeb(
                packageName = "com.whatsapp",
                webFallbackUrl = "https://web.whatsapp.com",
                appName = "WhatsApp"
            )
        }

        // 6. Open Chrome or Browser
        if ((clean.contains("chrome") || clean.contains("browser")) && (clean.contains("open") || clean.contains("kholo") || clean.contains("start"))) {
            return launchAppOrWeb(
                packageName = "com.android.chrome",
                webFallbackUrl = "https://www.google.com",
                appName = "Chrome"
            )
        }

        // 7. Open Camera
        if (clean.contains("camera") || clean.contains("chobi tulbo") || clean.contains("picture tulbo")) {
            return launchCamera()
        }

        // 8. Open Google Maps
        if (clean.contains("map") || clean.contains("maps") || clean.contains("location")) {
            if (clean.contains("open") || clean.contains("kholo") || clean.contains("dekhao")) {
                return launchAppOrWeb(
                    packageName = "com.google.android.apps.maps",
                    webFallbackUrl = "https://maps.google.com",
                    appName = "Google Maps"
                )
            }
        }

        // 9. Open Settings
        if (clean.contains("setting") && (clean.contains("open") || clean.contains("kholo"))) {
            return launchSettings()
        }

        // 10. Open Calculator
        if (clean.contains("calculator") && (clean.contains("open") || clean.contains("kholo") || clean.contains("hishab"))) {
            return launchCalculator()
        }

        // 11. Open Clock / Alarm
        if (clean.contains("alarm") || clean.contains("clock")) {
            if (clean.contains("open") || clean.contains("kholo") || clean.contains("set")) {
                return launchClock()
            }
        }

        // 12. Google Web Search
        if (clean.startsWith("search ") || clean.startsWith("google search ") || clean.startsWith("khojo ")) {
            val query = clean.removePrefix("google search ")
                .removePrefix("search ")
                .removePrefix("khojo ")
                .trim()
            if (query.isNotBlank()) {
                return launchWebSearch(query)
            }
        }

        return DeviceCommandResult(isHandled = false, feedback = "")
    }

    private fun getBatteryStatus(): DeviceCommandResult {
        return try {
            val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val batteryStatus = context.registerReceiver(null, batteryFilter)
            val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

            val batteryPct = if (level != -1 && scale != -1) {
                (level * 100 / scale.toFloat()).toInt()
            } else {
                -1
            }

            val feedback = if (batteryPct >= 0) {
                if (isCharging) {
                    "Sir, apnar device e battery charge ekhon $batteryPct% ache ebong phone charging hocche."
                } else {
                    "Sir, apnar device e battery charge ekhon $batteryPct% ache."
                }
            } else {
                "Sir, battery status porte shomossha hoyeche, kintu apnar device active ache."
            }

            DeviceCommandResult(isHandled = true, feedback = feedback, commandType = "battery")
        } catch (e: Exception) {
            DeviceCommandResult(
                isHandled = true,
                feedback = "Sir, battery status check korte shomossha hoyeche.",
                commandType = "battery_error"
            )
        }
    }

    private fun getCurrentTimeAndDate(): DeviceCommandResult {
        val now = Date()
        val timeFormat = SimpleDateFormat("hh:mm a", Locale.US)
        val dateFormat = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.US)
        val formattedTime = timeFormat.format(now)
        val formattedDate = dateFormat.format(now)

        val feedback = "Sir, ekhon shomoy holo $formattedTime, ajke $formattedDate."
        return DeviceCommandResult(isHandled = true, feedback = feedback, commandType = "time")
    }

    private fun getNetworkStatus(): DeviceCommandResult {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val activeNetwork = cm?.activeNetwork
            val capabilities = cm?.getNetworkCapabilities(activeNetwork)
            val isConnected = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

            val type = when {
                capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
                capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Cellular Mobile Data"
                else -> "Network"
            }

            val feedback = if (isConnected) {
                "Sir, apnar $type connection active ache ebong internet running."
            } else {
                "Sir, apnar device e kono active internet connection pawa jayni."
            }

            DeviceCommandResult(isHandled = true, feedback = feedback, commandType = "network")
        } catch (_: Exception) {
            DeviceCommandResult(
                isHandled = true,
                feedback = "Sir, network status check korte parini.",
                commandType = "network_error"
            )
        }
    }

    private fun launchAppOrWeb(packageName: String, webFallbackUrl: String, appName: String): DeviceCommandResult {
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                DeviceCommandResult(
                    isHandled = true,
                    feedback = "Ji Sir, $appName open kore dicchi.",
                    commandType = "open_app"
                )
            } else {
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webFallbackUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
                DeviceCommandResult(
                    isHandled = true,
                    feedback = "Sir, $appName app ti installed chilo na, tai browser e open kore dilam.",
                    commandType = "open_web"
                )
            }
        } catch (_: Exception) {
            DeviceCommandResult(
                isHandled = true,
                feedback = "Sir, $appName open korte parini. Kripaya manually open korun.",
                commandType = "app_error"
            )
        }
    }

    private fun launchCamera(): DeviceCommandResult {
        return try {
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DeviceCommandResult(
                isHandled = true,
                feedback = "Ji Sir, camera open korchi.",
                commandType = "open_camera"
            )
        } catch (_: Exception) {
            DeviceCommandResult(
                isHandled = true,
                feedback = "Sir, camera open korte parini.",
                commandType = "camera_error"
            )
        }
    }

    private fun launchSettings(): DeviceCommandResult {
        return try {
            val intent = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DeviceCommandResult(
                isHandled = true,
                feedback = "Ji Sir, phone settings open kore dicchi.",
                commandType = "open_settings"
            )
        } catch (_: Exception) {
            DeviceCommandResult(
                isHandled = true,
                feedback = "Sir, settings open kora jayni.",
                commandType = "settings_error"
            )
        }
    }

    private fun launchCalculator(): DeviceCommandResult {
        val calcPackages = listOf(
            "com.google.android.calculator",
            "com.android.calculator2",
            "com.sec.android.app.popupcalculator"
        )
        for (pkg in calcPackages) {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return DeviceCommandResult(
                    isHandled = true,
                    feedback = "Ji Sir, calculator open kore dilam.",
                    commandType = "open_calc"
                )
            }
        }
        return DeviceCommandResult(
            isHandled = true,
            feedback = "Sir, device e standard calculator app pawa jayni.",
            commandType = "calc_error"
        )
    }

    private fun launchClock(): DeviceCommandResult {
        return try {
            val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DeviceCommandResult(
                isHandled = true,
                feedback = "Ji Sir, alarm and clock open kore dicchi.",
                commandType = "open_clock"
            )
        } catch (_: Exception) {
            DeviceCommandResult(
                isHandled = true,
                feedback = "Sir, clock open korte parini.",
                commandType = "clock_error"
            )
        }
    }

    private fun launchWebSearch(query: String): DeviceCommandResult {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DeviceCommandResult(
                isHandled = true,
                feedback = "Sir, \"$query\" er search results open kore dilam.",
                commandType = "search_web"
            )
        } catch (_: Exception) {
            DeviceCommandResult(
                isHandled = true,
                feedback = "Sir, search open korte parini.",
                commandType = "search_error"
            )
        }
    }
}
