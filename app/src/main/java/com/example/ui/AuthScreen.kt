package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.remote.GoogleAuthResult
import com.example.ui.theme.LocalPikaaColors
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthMode {
    LOGIN,
    REGISTER,
    FORGOT_PASSWORD
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun AuthScreen(
    viewModel: ChatViewModel,
    onLoginSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scrollState = rememberScrollState()

    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) {
            onLoginSuccess()
        }
    }

    var authMode by remember { mutableStateOf(AuthMode.LOGIN) }
    var isLoading by remember { mutableStateOf(false) }
    var globalNoticeMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    // Login Form State
    var loginIdentifier by remember {
        mutableStateOf(
            if (viewModel.securePreferences.rememberMe) viewModel.securePreferences.savedLoginIdentifier
            else ""
        )
    }
    var loginPassword by remember { mutableStateOf("") }
    var rememberMe by remember { mutableStateOf(viewModel.securePreferences.rememberMe) }
    var showLoginPassword by remember { mutableStateOf(false) }
    var loginIdentifierError by remember { mutableStateOf<String?>(null) }
    var loginPasswordError by remember { mutableStateOf<String?>(null) }

    // Sign Up Form State & Specific Field Error States
    var regFullName by remember { mutableStateOf("") }
    var regFullNameError by remember { mutableStateOf<String?>(null) }

    var regUsername by remember { mutableStateOf("") }
    var regUsernameError by remember { mutableStateOf<String?>(null) }

    var regEmail by remember { mutableStateOf("") }
    var regEmailError by remember { mutableStateOf<String?>(null) }

    var regPassword by remember { mutableStateOf("") }
    var regPasswordError by remember { mutableStateOf<String?>(null) }

    var regConfirmPassword by remember { mutableStateOf("") }
    var regConfirmPasswordError by remember { mutableStateOf<String?>(null) }

    var regAge by remember { mutableStateOf("") }
    var regAgeError by remember { mutableStateOf<String?>(null) }

    var regGender by remember { mutableStateOf("Male") }
    var regGenderError by remember { mutableStateOf<String?>(null) }

    var showRegPassword by remember { mutableStateOf(false) }
    var showRegConfirmPassword by remember { mutableStateOf(false) }

    // Focus Requesters for auto-scrolling / focusing to the first invalid field
    val fullNameFocusRequester = remember { FocusRequester() }
    val usernameFocusRequester = remember { FocusRequester() }
    val emailFocusRequester = remember { FocusRequester() }
    val passwordFocusRequester = remember { FocusRequester() }
    val confirmPasswordFocusRequester = remember { FocusRequester() }
    val ageFocusRequester = remember { FocusRequester() }

    // Forgot Password Form State
    var resetEmail by remember { mutableStateOf("") }
    var resetEmailError by remember { mutableStateOf<String?>(null) }
    var resetOtp by remember { mutableStateOf("") }
    var resetOtpError by remember { mutableStateOf<String?>(null) }
    var newResetPassword by remember { mutableStateOf("") }
    var newResetPasswordError by remember { mutableStateOf<String?>(null) }
    var otpSent by remember { mutableStateOf(false) }

    val palette = LocalPikaaColors.current
    val isDark = palette.isDark
    val screenBg = palette.background
    val cardBg = palette.surface
    val cardBorder = palette.border
    val textColor = palette.textPrimary
    val subTextColor = palette.textSecondary
    val accentBlue = com.example.ui.theme.VdpaiRoyalBlue
    val errorRed = Color(0xFFEF4444)

    val webClientId = remember(context) {
        try {
            val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
            if (resId != 0) context.getString(resId)
            else "376859568206-gbrnvv3vbtr6os53makmcnp4te3kfsog.apps.googleusercontent.com"
        } catch (_: Exception) {
            "376859568206-gbrnvv3vbtr6os53makmcnp4te3kfsog.apps.googleusercontent.com"
        }
    }

    // Google Sign-In client setup for official Google account chooser
    val googleSignInClient: GoogleSignInClient = remember(activity, webClientId) {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .requestProfile()
            .build()
        GoogleSignIn.getClient(activity ?: context, gso)
    }

    // Helper to process authenticated Google ID token with Firebase Auth
    fun processGoogleAuth(idToken: String, fallbackEmail: String, fallbackName: String, fallbackPhoto: String) {
        coroutineScope.launch {
            try {
                val authResult = viewModel.authenticateWithGoogleToken(idToken)
                isLoading = false
                when (authResult) {
                    is GoogleAuthResult.Success -> {
                        val userEmail = authResult.email.ifBlank { fallbackEmail }
                        val userDisplayName = authResult.displayName.ifBlank { fallbackName }
                        val userPhoto = authResult.photoUrl.ifBlank { fallbackPhoto }

                        viewModel.finalizeGoogleLogin(
                            uid = authResult.uid,
                            email = userEmail,
                            displayName = userDisplayName,
                            photoUrl = userPhoto
                        )
                        onLoginSuccess()
                    }
                    is GoogleAuthResult.Failure -> {
                        globalNoticeMessage = authResult.errorMessage
                    }
                }
            } catch (e: Exception) {
                isLoading = false
                Log.e("AuthScreen", "Google Firebase authentication error", e)
                globalNoticeMessage = "Authentication failed: ${e.localizedMessage ?: "Please try again."}"
            }
        }
    }

    // Official Google Account Chooser Activity Result Launcher
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            try {
                val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                val account: GoogleSignInAccount = task.getResult(ApiException::class.java)
                val idToken = account.idToken
                if (!idToken.isNullOrBlank()) {
                    processGoogleAuth(
                        idToken = idToken,
                        fallbackEmail = account.email ?: "",
                        fallbackName = account.displayName ?: "",
                        fallbackPhoto = account.photoUrl?.toString() ?: ""
                    )
                } else {
                    isLoading = false
                    globalNoticeMessage = "Unable to retrieve Google token. Please try again."
                }
            } catch (e: ApiException) {
                isLoading = false
                when (e.statusCode) {
                    CommonStatusCodes.SIGN_IN_REQUIRED -> {
                        globalNoticeMessage = "Please sign in to a Google account on this device."
                    }
                    CommonStatusCodes.CANCELED -> {
                        Log.d("AuthScreen", "Google Sign-In chooser dismissed by user")
                    }
                    else -> {
                        Log.e("AuthScreen", "Google Sign-In API exception: ${e.statusCode}", e)
                        globalNoticeMessage = "Google Sign-In was not completed. Please try again."
                    }
                }
            } catch (e: Exception) {
                isLoading = false
                Log.e("AuthScreen", "Error handling Google Sign-In intent result", e)
                globalNoticeMessage = "Google Sign-In error. Please try again."
            }
        } else {
            isLoading = false
            Log.d("AuthScreen", "Google chooser cancelled or result code ${result.resultCode}")
        }
    }

    // Launch official Google Sign-In flow
    fun launchGoogleSignInFlow() {
        focusManager.clearFocus()
        isLoading = true
        globalNoticeMessage = null

        coroutineScope.launch {
            val targetContext = activity ?: context

            var credentialManagerHandled = false
            try {
                val credentialManager = androidx.credentials.CredentialManager.create(targetContext)

                val googleIdOption = com.google.android.libraries.identity.googleid.GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()

                val request = androidx.credentials.GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(
                    request = request,
                    context = targetContext
                )
                val credential = result.credential
                if (credential is androidx.credentials.CustomCredential &&
                    credential.type == com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleIdTokenCredential = com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.createFrom(credential.data)
                    val idToken = googleIdTokenCredential.idToken
                    if (idToken.isNotBlank()) {
                        credentialManagerHandled = true
                        processGoogleAuth(
                            idToken = idToken,
                            fallbackEmail = googleIdTokenCredential.id,
                            fallbackName = googleIdTokenCredential.displayName ?: "",
                            fallbackPhoto = googleIdTokenCredential.profilePictureUri?.toString() ?: ""
                        )
                    }
                }
            } catch (e: androidx.credentials.exceptions.GetCredentialCancellationException) {
                Log.d("AuthScreen", "Credential Manager cancelled by user")
                isLoading = false
                credentialManagerHandled = true
            } catch (e: Throwable) {
                Log.d("AuthScreen", "Credential Manager bypassed: ${e.message}. Launching Google Account Chooser intent.")
            }

            if (!credentialManagerHandled) {
                try {
                    googleSignInClient.signOut()
                    val signInIntent = googleSignInClient.signInIntent
                    googleSignInLauncher.launch(signInIntent)
                } catch (e: Exception) {
                    isLoading = false
                    Log.e("AuthScreen", "Failed to launch Google Sign-In intent", e)
                    globalNoticeMessage = "Unable to open Google account chooser. Please ensure Google Play Services is available."
                }
            }
        }
    }

    // Login Submission Handler
    fun submitLogin() {
        loginIdentifierError = null
        loginPasswordError = null
        globalNoticeMessage = null

        var hasError = false
        if (loginIdentifier.trim().isBlank()) {
            loginIdentifierError = "Please enter your email or username"
            hasError = true
        }
        if (loginPassword.isBlank()) {
            loginPasswordError = "Please enter your password"
            hasError = true
        }

        if (hasError) return

        focusManager.clearFocus()
        isLoading = true
        coroutineScope.launch {
            try {
                delay(150)
                val result = viewModel.loginWithCredentialsAsync(loginIdentifier.trim(), loginPassword, rememberMe)
                isLoading = false
                if (result.isSuccess) {
                    onLoginSuccess()
                } else {
                    globalNoticeMessage = result.exceptionOrNull()?.message ?: "Invalid credentials. Please try again."
                }
            } catch (e: Exception) {
                isLoading = false
                globalNoticeMessage = "Unable to sign in. Please try again."
            }
        }
    }

    // Email strict validation helper
    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        if (trimmed.isBlank() || trimmed.contains(" ")) return false
        if (!trimmed.contains("@") || !trimmed.contains(".")) return false
        val parts = trimmed.split("@")
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return false
        val domain = parts[1]
        if (!domain.contains(".") || domain.startsWith(".") || domain.endsWith(".")) return false
        val tld = domain.substringAfterLast(".")
        if (tld.length < 2) return false
        return Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
    }

    // Username strict validation helper
    fun isValidUsername(username: String): Boolean {
        val trimmed = username.trim()
        if (trimmed.length < 3 || trimmed.contains(" ")) return false
        val usernameRegex = Regex("^[a-zA-Z0-9_.]+$")
        return usernameRegex.matches(trimmed)
    }

    // Sign Up Submission Handler with Strict Field-Level Validation
    fun submitRegister() {
        regFullNameError = null
        regUsernameError = null
        regEmailError = null
        regPasswordError = null
        regConfirmPasswordError = null
        regAgeError = null
        regGenderError = null
        globalNoticeMessage = null

        val trimmedName = regFullName.trim()
        val trimmedUsername = regUsername.trim()
        val trimmedEmail = regEmail.trim()
        val trimmedAge = regAge.trim()
        val ageNum = trimmedAge.toIntOrNull()

        var firstInvalidFocusRequester: FocusRequester? = null

        // 1. Full Name Validation
        if (trimmedName.isBlank()) {
            regFullNameError = "Please enter your full name"
            if (firstInvalidFocusRequester == null) firstInvalidFocusRequester = fullNameFocusRequester
        }

        // 2. Username Validation
        if (trimmedUsername.isBlank() || !isValidUsername(trimmedUsername)) {
            regUsernameError = "Please enter a valid username"
            if (firstInvalidFocusRequester == null) firstInvalidFocusRequester = usernameFocusRequester
        }

        // 3. Email Address Validation
        if (trimmedEmail.isBlank() || !isValidEmail(trimmedEmail)) {
            regEmailError = "Please enter a valid email address"
            if (firstInvalidFocusRequester == null) firstInvalidFocusRequester = emailFocusRequester
        }

        // 4. Password Security Validation
        if (regPassword.length < 6 || regPassword.isBlank()) {
            regPasswordError = "Password does not meet the requirements"
            if (firstInvalidFocusRequester == null) firstInvalidFocusRequester = passwordFocusRequester
        }

        // 5. Confirm Password Validation
        if (regConfirmPassword.isBlank() || regConfirmPassword != regPassword) {
            regConfirmPasswordError = "Passwords do not match"
            if (firstInvalidFocusRequester == null) firstInvalidFocusRequester = confirmPasswordFocusRequester
        }

        // 6. Age Validation
        if (trimmedAge.isBlank() || ageNum == null || ageNum < 5 || ageNum > 120) {
            regAgeError = "Please enter a valid age"
            if (firstInvalidFocusRequester == null) firstInvalidFocusRequester = ageFocusRequester
        }

        // 7. Gender Validation
        if (regGender.isBlank()) {
            regGenderError = "Please select your gender"
        }

        // Stop if any field is invalid
        if (firstInvalidFocusRequester != null || regGenderError != null) {
            coroutineScope.launch {
                try {
                    firstInvalidFocusRequester?.requestFocus()
                } catch (_: Exception) {}
                scrollState.animateScrollTo(0)
            }
            return
        }

        focusManager.clearFocus()
        isLoading = true

        coroutineScope.launch {
            val result = viewModel.registerAccountAsync(
                fullName = trimmedName,
                username = trimmedUsername,
                email = trimmedEmail,
                pass = regPassword,
                confirmPass = regConfirmPassword,
                age = ageNum ?: 25,
                gender = regGender
            )

            isLoading = false

            if (result.isSuccess) {
                viewModel.refreshProfile()
                onLoginSuccess()
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: "Registration failed."
                when {
                    errorMsg.contains("already registered", ignoreCase = true) ||
                    errorMsg.contains("already in use", ignoreCase = true) -> {
                        regEmailError = "This email is already registered"
                        try { emailFocusRequester.requestFocus() } catch (_: Exception) {}
                    }
                    errorMsg.contains("weak", ignoreCase = true) -> {
                        regPasswordError = "Password is too weak"
                        try { passwordFocusRequester.requestFocus() } catch (_: Exception) {}
                    }
                    errorMsg.contains("valid email", ignoreCase = true) ||
                    errorMsg.contains("badly formatted", ignoreCase = true) -> {
                        regEmailError = "Please enter a valid email address"
                        try { emailFocusRequester.requestFocus() } catch (_: Exception) {}
                    }
                    errorMsg.contains("Connection problem", ignoreCase = true) ||
                    errorMsg.contains("network", ignoreCase = true) -> {
                        globalNoticeMessage = "Connection problem. Please try again."
                    }
                    else -> {
                        globalNoticeMessage = "Something went wrong. Please try again."
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        containerColor = screenBg,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // VDPAI Hex Logo & Title
                com.example.ui.components.VdpaiHexLogo(size = 54.dp)

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "VDPAI",
                    color = textColor,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )

                Text(
                    text = when (authMode) {
                        AuthMode.LOGIN -> "Sign in to continue"
                        AuthMode.REGISTER -> "Create your account"
                        AuthMode.FORGOT_PASSWORD -> "Reset your password"
                    },
                    color = subTextColor,
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Global Notice / Network Error
                if (globalNoticeMessage != null) {
                    Text(
                        text = globalNoticeMessage ?: "",
                        color = errorRed,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    )
                }

                if (successMessage != null) {
                    Text(
                        text = successMessage ?: "",
                        color = Color(0xFF10B981),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    )
                }

                when (authMode) {
                    AuthMode.LOGIN -> {
                        // Email / Username field
                        OutlinedTextField(
                            value = loginIdentifier,
                            onValueChange = {
                                loginIdentifier = it
                                loginIdentifierError = null
                            },
                            label = { Text("Email or Username") },
                            isError = loginIdentifierError != null,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("email_input_field"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentBlue,
                                unfocusedBorderColor = cardBorder,
                                errorBorderColor = errorRed,
                                errorLabelColor = errorRed,
                                focusedTextColor = textColor,
                                unfocusedTextColor = textColor
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            )
                        )

                        if (loginIdentifierError != null) {
                            Text(
                                text = loginIdentifierError ?: "",
                                color = errorRed,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, top = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Password field
                        OutlinedTextField(
                            value = loginPassword,
                            onValueChange = {
                                loginPassword = it
                                loginPasswordError = null
                            },
                            label = { Text("Password") },
                            isError = loginPasswordError != null,
                            singleLine = true,
                            visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showLoginPassword = !showLoginPassword }) {
                                    Icon(
                                        imageVector = if (showLoginPassword) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "Toggle password visibility",
                                        tint = subTextColor
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("password_input_field"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentBlue,
                                unfocusedBorderColor = cardBorder,
                                errorBorderColor = errorRed,
                                errorLabelColor = errorRed,
                                focusedTextColor = textColor,
                                unfocusedTextColor = textColor
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { submitLogin() }
                            )
                        )

                        if (loginPasswordError != null) {
                            Text(
                                text = loginPasswordError ?: "",
                                color = errorRed,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, top = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Remember Me & Forgot Password Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable { rememberMe = !rememberMe }
                                    .testTag("remember_me_checkbox")
                            ) {
                                Checkbox(
                                    checked = rememberMe,
                                    onCheckedChange = { rememberMe = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = accentBlue
                                    )
                                )
                                Text(
                                    text = "Remember me",
                                    color = textColor,
                                    fontSize = 13.sp
                                )
                            }

                            Text(
                                text = "Forgot password?",
                                color = accentBlue,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clickable {
                                        focusManager.clearFocus()
                                        globalNoticeMessage = null
                                        authMode = AuthMode.FORGOT_PASSWORD
                                    }
                                    .testTag("forgot_password_button")
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Login Button
                        Button(
                            onClick = { submitLogin() },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("login_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentBlue
                            )
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Log In", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Divider
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = cardBorder)
                            Text("  OR  ", color = subTextColor, fontSize = 12.sp)
                            HorizontalDivider(modifier = Modifier.weight(1f), color = cardBorder)
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Continue with Google Button
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                .clickable { launchGoogleSignInFlow() }
                                .testTag("google_login_button")
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_google_logo),
                                contentDescription = "Google",
                                tint = Color.Unspecified,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Continue with Google",
                                color = textColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Toggle to Sign Up
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Don't have an account? ", color = subTextColor, fontSize = 13.5.sp)
                            Text(
                                text = "Sign Up",
                                color = accentBlue,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable {
                                        focusManager.clearFocus()
                                        globalNoticeMessage = null
                                        authMode = AuthMode.REGISTER
                                    }
                                    .testTag("toggle_auth_mode_button")
                            )
                        }
                    }

                    AuthMode.REGISTER -> {
                        // 1. FULL NAME FIELD
                        OutlinedTextField(
                            value = regFullName,
                            onValueChange = {
                                regFullName = it
                                regFullNameError = null
                            },
                            label = { Text("Full Name") },
                            isError = regFullNameError != null,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(fullNameFocusRequester)
                                .testTag("reg_fullname_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentBlue,
                                unfocusedBorderColor = cardBorder,
                                errorBorderColor = errorRed,
                                errorLabelColor = errorRed,
                                focusedTextColor = textColor,
                                unfocusedTextColor = textColor
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                        )
                        if (regFullNameError != null) {
                            Text(
                                text = regFullNameError ?: "",
                                color = errorRed,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, top = 3.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 2. USERNAME FIELD
                        OutlinedTextField(
                            value = regUsername,
                            onValueChange = {
                                regUsername = it
                                regUsernameError = null
                            },
                            label = { Text("Username") },
                            isError = regUsernameError != null,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(usernameFocusRequester)
                                .testTag("reg_username_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentBlue,
                                unfocusedBorderColor = cardBorder,
                                errorBorderColor = errorRed,
                                errorLabelColor = errorRed,
                                focusedTextColor = textColor,
                                unfocusedTextColor = textColor
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                        )
                        if (regUsernameError != null) {
                            Text(
                                text = regUsernameError ?: "",
                                color = errorRed,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, top = 3.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 3. EMAIL ADDRESS FIELD
                        OutlinedTextField(
                            value = regEmail,
                            onValueChange = {
                                regEmail = it
                                regEmailError = null
                            },
                            label = { Text("Email Address") },
                            isError = regEmailError != null,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(emailFocusRequester)
                                .testTag("reg_email_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentBlue,
                                unfocusedBorderColor = cardBorder,
                                errorBorderColor = errorRed,
                                errorLabelColor = errorRed,
                                focusedTextColor = textColor,
                                unfocusedTextColor = textColor
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                        )
                        if (regEmailError != null) {
                            Text(
                                text = regEmailError ?: "",
                                color = errorRed,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, top = 3.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 4. PASSWORD FIELD
                        OutlinedTextField(
                            value = regPassword,
                            onValueChange = {
                                regPassword = it
                                regPasswordError = null
                                if (regConfirmPassword.isNotBlank() && it != regConfirmPassword) {
                                    regConfirmPasswordError = "Passwords do not match"
                                } else if (it == regConfirmPassword) {
                                    regConfirmPasswordError = null
                                }
                            },
                            label = { Text("Password") },
                            isError = regPasswordError != null,
                            singleLine = true,
                            visualTransformation = if (showRegPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showRegPassword = !showRegPassword }) {
                                    Icon(
                                        imageVector = if (showRegPassword) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "Toggle password",
                                        tint = subTextColor
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(passwordFocusRequester)
                                .testTag("reg_password_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentBlue,
                                unfocusedBorderColor = cardBorder,
                                errorBorderColor = errorRed,
                                errorLabelColor = errorRed,
                                focusedTextColor = textColor,
                                unfocusedTextColor = textColor
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                        )
                        if (regPasswordError != null) {
                            Text(
                                text = regPasswordError ?: "",
                                color = errorRed,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, top = 3.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 5. CONFIRM PASSWORD FIELD
                        OutlinedTextField(
                            value = regConfirmPassword,
                            onValueChange = {
                                regConfirmPassword = it
                                regConfirmPasswordError = if (it != regPassword) "Passwords do not match" else null
                            },
                            label = { Text("Confirm Password") },
                            isError = regConfirmPasswordError != null,
                            singleLine = true,
                            visualTransformation = if (showRegConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showRegConfirmPassword = !showRegConfirmPassword }) {
                                    Icon(
                                        imageVector = if (showRegConfirmPassword) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "Toggle password",
                                        tint = subTextColor
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(confirmPasswordFocusRequester)
                                .testTag("reg_confirm_password_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentBlue,
                                unfocusedBorderColor = cardBorder,
                                errorBorderColor = errorRed,
                                errorLabelColor = errorRed,
                                focusedTextColor = textColor,
                                unfocusedTextColor = textColor
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                        )
                        if (regConfirmPasswordError != null) {
                            Text(
                                text = regConfirmPasswordError ?: "",
                                color = errorRed,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, top = 3.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 6. AGE & GENDER ROW
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = regAge,
                                    onValueChange = {
                                        val digitsOnly = it.filter { char -> char.isDigit() }
                                        regAge = digitsOnly
                                        regAgeError = null
                                    },
                                    label = { Text("Age") },
                                    isError = regAgeError != null,
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(ageFocusRequester),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = accentBlue,
                                        unfocusedBorderColor = cardBorder,
                                        errorBorderColor = errorRed,
                                        errorLabelColor = errorRed,
                                        focusedTextColor = textColor,
                                        unfocusedTextColor = textColor
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submitRegister() })
                                )
                                if (regAgeError != null) {
                                    Text(
                                        text = regAgeError ?: "",
                                        color = errorRed,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 4.dp, top = 3.dp)
                                    )
                                }
                            }

                            // Gender Selector
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gender",
                                    color = if (regGenderError != null) errorRed else subTextColor,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cardBg)
                                        .border(1.dp, if (regGenderError != null) errorRed else cardBorder, RoundedCornerShape(12.dp))
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val isMale = regGender.equals("Male", ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isMale) accentBlue else Color.Transparent)
                                            .clickable {
                                                regGender = "Male"
                                                regGenderError = null
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Male",
                                            color = if (isMale) Color.White else textColor,
                                            fontSize = 13.sp,
                                            fontWeight = if (isMale) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }

                                    val isFemale = regGender.equals("Female", ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isFemale) accentBlue else Color.Transparent)
                                            .clickable {
                                                regGender = "Female"
                                                regGenderError = null
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Female",
                                            color = if (isFemale) Color.White else textColor,
                                            fontSize = 13.sp,
                                            fontWeight = if (isFemale) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                                if (regGenderError != null) {
                                    Text(
                                        text = regGenderError ?: "",
                                        color = errorRed,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 4.dp, top = 3.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Register Button
                        Button(
                            onClick = { submitRegister() },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("register_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentBlue
                            )
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Create Account", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Already have an account? ", color = subTextColor, fontSize = 13.5.sp)
                            Text(
                                text = "Log In",
                                color = accentBlue,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    focusManager.clearFocus()
                                    globalNoticeMessage = null
                                    authMode = AuthMode.LOGIN
                                }
                            )
                        }
                    }

                    AuthMode.FORGOT_PASSWORD -> {
                        // Forgot password form
                        OutlinedTextField(
                            value = resetEmail,
                            onValueChange = {
                                resetEmail = it
                                resetEmailError = null
                            },
                            label = { Text("Email Address") },
                            isError = resetEmailError != null,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentBlue,
                                unfocusedBorderColor = cardBorder,
                                errorBorderColor = errorRed,
                                errorLabelColor = errorRed,
                                focusedTextColor = textColor,
                                unfocusedTextColor = textColor
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                        )
                        if (resetEmailError != null) {
                            Text(
                                text = resetEmailError ?: "",
                                color = errorRed,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, top = 3.dp)
                            )
                        }

                        if (otpSent) {
                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = resetOtp,
                                onValueChange = {
                                    resetOtp = it
                                    resetOtpError = null
                                },
                                label = { Text("6-digit OTP Code") },
                                isError = resetOtpError != null,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accentBlue,
                                    unfocusedBorderColor = cardBorder,
                                    errorBorderColor = errorRed,
                                    errorLabelColor = errorRed,
                                    focusedTextColor = textColor,
                                    unfocusedTextColor = textColor
                                )
                            )
                            if (resetOtpError != null) {
                                Text(
                                    text = resetOtpError ?: "",
                                    color = errorRed,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, top = 3.dp)
                                    )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = newResetPassword,
                                onValueChange = {
                                    newResetPassword = it
                                    newResetPasswordError = null
                                },
                                label = { Text("New Password") },
                                isError = newResetPasswordError != null,
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accentBlue,
                                    unfocusedBorderColor = cardBorder,
                                    errorBorderColor = errorRed,
                                    errorLabelColor = errorRed,
                                    focusedTextColor = textColor,
                                    unfocusedTextColor = textColor
                                )
                            )
                            if (newResetPasswordError != null) {
                                Text(
                                    text = newResetPasswordError ?: "",
                                    color = errorRed,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, top = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                if (!otpSent) {
                                    if (resetEmail.isBlank() || !isValidEmail(resetEmail)) {
                                        resetEmailError = "Please enter a valid email address"
                                        return@Button
                                    }
                                    val generatedOtp = viewModel.securePreferences.generateResetOtp(resetEmail.trim())
                                    otpSent = true
                                    successMessage = "OTP generated: $generatedOtp"
                                } else {
                                    var hasError = false
                                    if (resetOtp.trim().isBlank()) {
                                        resetOtpError = "Please enter the OTP code"
                                        hasError = true
                                    }
                                    if (newResetPassword.length < 6) {
                                        newResetPasswordError = "Password does not meet the requirements"
                                        hasError = true
                                    }
                                    if (hasError) return@Button

                                    val success = viewModel.securePreferences.resetPasswordWithOtp(
                                        resetEmail.trim(),
                                        resetOtp.trim(),
                                        newResetPassword
                                    )
                                    if (success) {
                                        successMessage = "Password reset successful! Please log in."
                                        authMode = AuthMode.LOGIN
                                    } else {
                                        resetOtpError = "Invalid OTP code"
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentBlue)
                        ) {
                            Text(if (!otpSent) "Send Reset OTP" else "Reset Password", color = Color.White)
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Back to Login",
                            color = accentBlue,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable {
                                focusManager.clearFocus()
                                globalNoticeMessage = null
                                authMode = AuthMode.LOGIN
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
