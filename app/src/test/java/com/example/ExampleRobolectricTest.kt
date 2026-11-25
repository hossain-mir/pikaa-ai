package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SecurePreferences
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("HANIYA AI", appName)
    }

    @Test
    fun `sanitizeModel removes quotes and backticks and migrates deprecated models`() {
        assertEquals("openai/gpt-oss-20b", SecurePreferences.sanitizeModel("\"openai/gpt-oss-20b\""))
        assertEquals("openai/gpt-oss-120b", SecurePreferences.sanitizeModel("'llama-3.1-70b-versatile'"))
        assertEquals("openai/gpt-oss-120b", SecurePreferences.sanitizeModel("`llama-3.3-70b-versatile`"))
        assertEquals("gpt-4o-mini", SecurePreferences.sanitizeModel("  \"gpt-4o-mini\"  "))
    }

    @Test
    fun `provider models resolve properly without cross-talk`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurePreferences(context)

        prefs.groqModel = "openai/gpt-oss-120b"
        prefs.openAiModel = "gpt-4o-mini"
        prefs.openRouterModel = "meta-llama/llama-3.3-70b-instruct"

        assertEquals("openai/gpt-oss-120b", prefs.getModelForProvider(SecurePreferences.PROVIDER_GROQ))
        assertEquals("gpt-4o-mini", prefs.getModelForProvider(SecurePreferences.PROVIDER_OPENAI))
        assertEquals("meta-llama/llama-3.3-70b-instruct", prefs.getModelForProvider(SecurePreferences.PROVIDER_OPENROUTER))
    }

    @Test
    fun `deprecated groq models migrate automatically to new default gpt-oss-120b`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurePreferences(context)

        prefs.groqModel = "llama-3.1-70b-versatile"
        assertEquals("openai/gpt-oss-120b", prefs.groqModel)
        assertEquals("openai/gpt-oss-120b", prefs.getModelForProvider(SecurePreferences.PROVIDER_GROQ))
        assertEquals("GPT-OSS 120B", prefs.getDisplayModelName(SecurePreferences.PROVIDER_GROQ))
    }

    @Test
    fun `PluginDataManager initializes notesFlow and tasksFlow without null pointer exception`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pluginDataManager = com.example.plugin.PluginDataManager(context)

        org.junit.Assert.assertNotNull(pluginDataManager.notesFlow.value)
        org.junit.Assert.assertNotNull(pluginDataManager.tasksFlow.value)
        org.junit.Assert.assertTrue(pluginDataManager.tasksFlow.value.isNotEmpty())

        // Test adding task safely
        pluginDataManager.addTask("Test Task", "High")
        val updatedTasks = pluginDataManager.tasksFlow.value
        org.junit.Assert.assertTrue(updatedTasks.any { it.title == "Test Task" })
    }

    @Test
    fun `loginWithCredentials authenticates valid user and sets rememberMe correctly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurePreferences(context)

        val testUser = "testuser@haniya.ai"
        val defaultPassword = "password123"
        prefs.registerUser("Test User", "testuser", testUser, defaultPassword)
        prefs.isUserLoggedIn = false

        // Invalid password test
        val failResult = prefs.loginWithCredentials(testUser, "wrongpassword", remember = true)
        org.junit.Assert.assertFalse(failResult)

        // Valid password test with rememberMe = true
        val successResult = prefs.loginWithCredentials(testUser, defaultPassword, remember = true)
        org.junit.Assert.assertTrue(successResult)
        org.junit.Assert.assertTrue(prefs.isUserLoggedIn)
        org.junit.Assert.assertTrue(prefs.rememberMe)
        org.junit.Assert.assertEquals(testUser, prefs.savedLoginIdentifier)

        // Test login with rememberMe = false
        prefs.isUserLoggedIn = false
        val successNoRemember = prefs.loginWithCredentials(testUser, defaultPassword, remember = false)
        org.junit.Assert.assertTrue(successNoRemember)
        org.junit.Assert.assertTrue(prefs.isUserLoggedIn)
        org.junit.Assert.assertFalse(prefs.rememberMe)
    }

    @Test
    fun `dark theme semantic colors meet requirements`() {
        val darkColors = com.example.ui.theme.DarkPikaaColors

        // Dark theme: primary text is white, secondary is light gray, icons are light, input is white
        assertEquals(androidx.compose.ui.graphics.Color(0xFFFFFFFF), darkColors.primaryText)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFCBD5E1), darkColors.secondaryText)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF94A3B8), darkColors.hintText)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFF1F5F9), darkColors.iconColor)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFFFFFFF), darkColors.inputText)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF94A3B8), darkColors.inputHint)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFFFFFFF), darkColors.cardText)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFFFFFFF), darkColors.buttonText)
    }

    @Test
    fun `light theme semantic colors meet requirements`() {
        val lightColors = com.example.ui.theme.LightPikaaColors

        // Light theme: primary text is dark/black, secondary is dark gray, icons are dark, input is black
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0F172A), lightColors.primaryText)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF334155), lightColors.secondaryText)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF64748B), lightColors.hintText)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF1E293B), lightColors.iconColor)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0F172A), lightColors.inputText)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF64748B), lightColors.inputHint)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0F172A), lightColors.cardText)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0F172A), lightColors.buttonText)
    }

    @Test
    fun `theme changes persist correctly across SecurePreferences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurePreferences(context)

        prefs.appTheme = SecurePreferences.THEME_LIGHT
        assertEquals(SecurePreferences.THEME_LIGHT, prefs.appTheme)

        prefs.appTheme = SecurePreferences.THEME_DARK
        assertEquals(SecurePreferences.THEME_DARK, prefs.appTheme)
    }

    @Test
    fun `test sign up, email login, invalid credentials, forgot password, and logout flow`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurePreferences(context)

        // 1. Sign Up test
        val newEmail = "testuser_haniya@example.com"
        val newUsername = "testuser"
        val newFullName = "Test Haniya User"
        val password = "SecurePassword@123"

        val regSuccess = prefs.registerUser(newFullName, newUsername, newEmail, password)
        org.junit.Assert.assertTrue("Sign up should succeed", regSuccess)
        org.junit.Assert.assertTrue("User should be logged in after sign up", prefs.isUserLoggedIn)
        assertEquals(newEmail, prefs.userEmail)
        assertEquals(newUsername, prefs.userUsername)

        // 2. Logout test
        prefs.logout()
        org.junit.Assert.assertFalse("User should be logged out", prefs.isUserLoggedIn)

        // 3. Invalid credentials test
        val failResult = prefs.loginWithCredentials(newEmail, "WrongPassword@999", remember = true)
        org.junit.Assert.assertFalse("Login with wrong password should fail", failResult)
        org.junit.Assert.assertFalse("User should remain logged out after failed login", prefs.isUserLoggedIn)

        // 4. Valid Email login test with Remember Me
        val loginSuccess = prefs.loginWithCredentials(newEmail, password, remember = true)
        org.junit.Assert.assertTrue("Login with correct credentials should succeed", loginSuccess)
        org.junit.Assert.assertTrue("User should be logged in", prefs.isUserLoggedIn)
        org.junit.Assert.assertTrue("Remember me should be active", prefs.rememberMe)
        assertEquals(newEmail, prefs.savedLoginIdentifier)

        // 5. Existing user session restoration test
        // Verify that isUserLoggedIn flag retains authenticated state
        org.junit.Assert.assertTrue("Existing session should be restored", prefs.isUserLoggedIn)

        // 6. Forgot password OTP generation and reset flow test
        val resetEmail = newEmail
        val otp = prefs.generateResetOtp(resetEmail)
        org.junit.Assert.assertTrue("Generated OTP must be 6 digits", otp.length == 6)

        val newPassword = "BrandNewPassword@456"
        val resetSuccess = prefs.resetPasswordWithOtp(resetEmail, otp, newPassword)
        org.junit.Assert.assertTrue("Password reset should succeed", resetSuccess)

        // Verify old password no longer works
        prefs.logout()
        val oldLogin = prefs.loginWithCredentials(resetEmail, password, remember = true)
        org.junit.Assert.assertFalse("Old password should be rejected", oldLogin)

        // Verify new password works
        val newLogin = prefs.loginWithCredentials(resetEmail, newPassword, remember = true)
        org.junit.Assert.assertTrue("New password should be accepted", newLogin)
        org.junit.Assert.assertTrue(prefs.isUserLoggedIn)
    }

    @Test
    fun `test google login direct session restoration and logout`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurePreferences(context)

        // Reset state
        prefs.logout()
        org.junit.Assert.assertFalse(prefs.isUserLoggedIn)

        // Google login sets profile and logs in
        prefs.userEmail = "hossainmir309@gmail.com"
        prefs.userFullName = "Mr. Hossain"
        prefs.isUserLoggedIn = true

        org.junit.Assert.assertTrue("Google login sets user logged in", prefs.isUserLoggedIn)
        assertEquals("hossainmir309@gmail.com", prefs.userEmail)
        assertEquals("Mr. Hossain", prefs.userFullName)

        // Session restoration check
        val reloadedPrefs = SecurePreferences(context)
        org.junit.Assert.assertTrue("Session restored on app reload", reloadedPrefs.isUserLoggedIn)
        assertEquals("hossainmir309@gmail.com", reloadedPrefs.userEmail)

        // Logout
        reloadedPrefs.logout()
        org.junit.Assert.assertFalse(reloadedPrefs.isUserLoggedIn)
    }

    @Test
    fun `test sendMessage with Hello HANIYA AI resolves to default model openai gpt-oss-120b`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurePreferences(context)
        val apiClient = com.example.data.remote.GroqApiClient()

        // Verify default model
        assertEquals(com.example.data.local.AiModelRegistry.DEFAULT_GROQ_MODEL, prefs.groqModel)
        assertEquals("openai/gpt-oss-120b", prefs.groqModel)

        // Verify fallback model
        assertEquals("openai/gpt-oss-20b", com.example.data.local.AiModelRegistry.FALLBACK_GROQ_MODEL)

        // Test sending message "Hello HANIYA AI"
        val response = apiClient.sendMessage(
            primaryApiKey = "",
            backupApiKey = "",
            baseUrl = SecurePreferences.DEFAULT_GROQ_BASE_URL,
            model = prefs.groqModel,
            language = SecurePreferences.LANG_ENGLISH,
            userSalutation = "Sir",
            userMessage = "Hello HANIYA AI",
            recentContext = emptyList(),
            base64Image = null,
            base64Images = emptyList(),
            firebaseIdToken = null
        )

        org.junit.Assert.assertTrue("Response should succeed", response.isSuccess)
        val reply = response.getOrNull().orEmpty()
        org.junit.Assert.assertTrue("Response should not be blank", reply.isNotBlank())
    }

    @Test
    fun `test zero secrets in client preferences and error message sanitization`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurePreferences(context)

        // Verify no real provider secrets are embedded by default in client preferences
        org.junit.Assert.assertTrue("Groq API key should default to empty", prefs.groqApiKey.isBlank())
        org.junit.Assert.assertTrue("ElevenLabs key should default to empty", prefs.elevenLabsApiKey.isBlank())
        org.junit.Assert.assertTrue("OpenAI key should default to empty", prefs.openAiApiKey.isBlank())

        // Verify secure backend default URL
        assertEquals("https://haniya-ai-backend.onrender.com/api/v1/", SecurePreferences.DEFAULT_SECURE_BACKEND_URL)
        assertEquals(SecurePreferences.DEFAULT_SECURE_BACKEND_URL, prefs.backendBaseUrl)

        // Verify secret redaction in error messages
        val leakedMessage = "Network error: gsk_1234567890123456789012 failed with Bearer eyJhbGciOiJIUzI1NiJ9 and xi-api-key: secretkey123"
        val sanitized = SecurePreferences.sanitizeErrorMessage(leakedMessage)
        org.junit.Assert.assertFalse("Should redact Groq key", sanitized.contains("gsk_1234567890123456789012"))
        org.junit.Assert.assertFalse("Should redact Bearer token", sanitized.contains("eyJhbGciOiJIUzI1NiJ9"))
        org.junit.Assert.assertFalse("Should redact ElevenLabs key", sanitized.contains("secretkey123"))
        org.junit.Assert.assertTrue("Should contain redacted secret placeholder", sanitized.contains("[REDACTED_SECRET]"))
        org.junit.Assert.assertTrue("Should contain redacted token placeholder", sanitized.contains("[REDACTED_TOKEN]"))
    }

    @Test
    fun `test secure user management record and field sanitization`() {
        val userRecord = com.example.data.remote.ManagedUserRecord(
            uid = "test_user_uid_12345",
            displayName = "Demo User",
            email = "demouser@example.com",
            loginProvider = "Email / Password",
            accountCreated = 1700000000000L,
            lastSignIn = 1700005000000L,
            accountStatus = "ACTIVE",
            photoUrl = ""
        )

        val safeMap = userRecord.toSafeMap()

        // Verify only authorized non-sensitive fields are present
        org.junit.Assert.assertEquals("test_user_uid_12345", safeMap["uid"])
        org.junit.Assert.assertEquals("Demo User", safeMap["displayName"])
        org.junit.Assert.assertEquals("demouser@example.com", safeMap["email"])
        org.junit.Assert.assertEquals("Email / Password", safeMap["loginProvider"])
        org.junit.Assert.assertEquals("ACTIVE", safeMap["accountStatus"])

        // Verify sensitive credentials cannot be exported
        org.junit.Assert.assertNull(safeMap["password"])
        org.junit.Assert.assertNull(safeMap["token"])
        org.junit.Assert.assertNull(safeMap["apiKey"])
        org.junit.Assert.assertNull(safeMap["secret"])
    }
}
