package com.example

import android.content.ComponentCallbacks2
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.pikaa.ai.PikaaApp
import com.pikaa.ai.PikaaContainer
import com.pikaa.ai.data.ai.configureAppCheck
import com.pikaa.ai.data.network.SharedHttpClient
import com.pikaa.ai.data.vision.ImageVisionProcessor
import com.pikaa.ai.navigation.PikaaLaunchRequest
import com.pikaa.ai.navigation.PikaaRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : ComponentActivity() {

    private val container: PikaaContainer by lazy {
        PikaaContainer.getInstance(applicationContext)
    }

    private val pendingLaunchRequest = MutableStateFlow<PikaaLaunchRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        // STEP 1b: Install local sanitized uncaught exception logger (pluggable for Crashlytics).
        container.analyticsAndCrashLogger.installCrashHandler()

        // STEP 1c: Capture any Android App Shortcut action from launch intent.
        captureShortcutAction(intent)

        // STEP 2: Enable edge-to-edge and render Novexa Compose UI.
        applySystemBars(isDark = true)
        setContent {
            PikaaApp(
                container = container,
                launchRequestFlow = pendingLaunchRequest.asStateFlow(),
                onLaunchRequestHandled = { pendingLaunchRequest.value = null },
                onDarkThemeChanged = { isDark ->
                    applySystemBars(isDark = isDark)
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
        captureShortcutAction(intent)
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                ImageVisionProcessor.clearBitmapCache()
                SharedHttpClient.evictIdleConnections()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                ImageVisionProcessor.trimBitmapCache(fractionToKeep = 0.25f)
            }
        }
    }

    private fun captureShortcutAction(intent: Intent?) {
        val action = intent?.action ?: return
        if (action == PikaaRoute.SHORTCUT_NEW_CHAT ||
            action == PikaaRoute.SHORTCUT_VOICE_ASSISTANT ||
            action == PikaaRoute.SHORTCUT_STUDY_HELPER ||
            action == PikaaRoute.ACTION_OPEN_NOTIFICATIONS
        ) {
            val targetRoute = if (action == PikaaRoute.ACTION_OPEN_NOTIFICATIONS) {
                intent.getStringExtra(PikaaRoute.EXTRA_NOTIFICATION_TARGET_ROUTE)
            } else {
                null
            }
            pendingLaunchRequest.value = PikaaLaunchRequest(
                action = action,
                targetRoute = targetRoute
            )
        }
    }

    private fun applySystemBars(isDark: Boolean) {
        val style = if (isDark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(
            statusBarStyle = style,
            navigationBarStyle = style
        )
    }
}
