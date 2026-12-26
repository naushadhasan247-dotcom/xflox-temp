package com.arshfaris.xflox.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshfaris.xflox.R
import com.arshfaris.xflox.data.AuthHelper
import com.arshfaris.xflox.data.AuthLoginOutcome
import com.arshfaris.xflox.data.EmailVerificationPendingException
import com.arshfaris.xflox.data.PasswordResetChallenge
import com.arshfaris.xflox.data.SignUpChallenge
import com.arshfaris.xflox.data.SupabaseAuthService
import com.arshfaris.xflox.data.SupabaseAuthStateEvent
import com.arshfaris.xflox.data.SupabaseSession
import com.arshfaris.xflox.data.SupabaseSessionStore
import com.arshfaris.xflox.data.UserPreferencesStore
import com.arshfaris.xflox.security.VaultBiometricHelper
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    onGoogleAuthSuccess: () -> Unit,
    onSupabaseAuthSuccess: (SupabaseSession) -> Unit,
    onRequireFaceVerification: ((SupabaseSession) -> Unit)? = null,
    externalRecoverySession: SupabaseSession? = null,
    onRecoveryCompleted: () -> Unit = {},
    externalErrorMessage: String? = null,
    onConsumeExternalError: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val supabaseAuth = remember { SupabaseAuthService() }
    val sessionStore = remember(context) { SupabaseSessionStore(context.applicationContext) }
    val prefsStore = remember(context) { UserPreferencesStore(context.applicationContext) }
    val securityManager = remember(context) { com.arshfaris.xflox.security.AntiHackSecurityManager(context.applicationContext) }

    // Anti-Spyware Screen Protection: block screenshots & screen recording on Login, OTP & Reset screens
    com.arshfaris.xflox.security.ProtectScreenFromCapture(enabled = true)

    var pendingApprovalSession by remember { mutableStateOf<SupabaseSession?>(null) }
    var pendingApprovalRequestId by remember { mutableStateOf<String?>(null) }
    var pendingApprovalPrimaryName by remember { mutableStateOf("") }
    var pendingApprovalDevice by remember { mutableStateOf<com.arshfaris.xflox.security.DeviceFingerprintInfo?>(null) }

    var isLoading by remember { mutableStateOf(false) }
    var isBiometricScanning by remember { mutableStateOf(false) }
    var errorMessage by remember(externalErrorMessage) { mutableStateOf(externalErrorMessage) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(externalErrorMessage) {
        if (!externalErrorMessage.isNullOrBlank()) {
            errorMessage = externalErrorMessage
            infoMessage = null
            onConsumeExternalError()
        }
    }

    // Create Account dialog state (sends 6-digit Email OTP)
    var showCreateAccountDialog by remember { mutableStateOf(false) }
    var fullNameInput by remember { mutableStateOf("") }
    var usernameInput by remember { mutableStateOf("") }
    var signUpEmailInput by remember { mutableStateOf("") }
    var signUpPasswordInput by remember { mutableStateOf("") }
    var signUpConfirmPasswordInput by remember { mutableStateOf("") }
    var signUpPasswordVisible by remember { mutableStateOf(false) }
    var isSignUpSubmitting by remember { mutableStateOf(false) }
    var signUpError by remember { mutableStateOf<String?>(null) }

    // 6-Digit Email OTP Verification dialog state
    var pendingVerifyEmail by remember { mutableStateOf<String?>(null) }
    var otpCodeInput by remember { mutableStateOf("") }
    var verifyOtpMessage by remember { mutableStateOf<String?>(null) }
    var verifyOtpError by remember { mutableStateOf<String?>(null) }
    var isVerifyingOtp by remember { mutableStateOf(false) }
    var isResendingOtp by remember { mutableStateOf(false) }
    var resendCooldownSec by remember { mutableIntStateOf(0) }

    // Inline Face Verification fallback (when host does not pass onRequireFaceVerification)
    var inlineFaceVerifySession by remember { mutableStateOf<SupabaseSession?>(null) }
    var isSavingFaceStatus by remember { mutableStateOf(false) }

    LaunchedEffect(pendingVerifyEmail, resendCooldownSec) {
        if (pendingVerifyEmail != null && resendCooldownSec > 0) {
            delay(1_000L)
            resendCooldownSec -= 1
        }
    }

    // Forgot Password dialog state (Direct Password Reset Link -> xflox://auth-callback)
    var showForgotDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var resetLinkSent by remember { mutableStateOf(false) }
    var resetStatus by remember { mutableStateOf<String?>(null) }
    var resetError by remember { mutableStateOf<String?>(null) }
    var isSendingReset by remember { mutableStateOf(false) }

    // Set New Password modal (triggered automatically by PASSWORD_RECOVERY auth state event)
    var recoverySession by remember { mutableStateOf<SupabaseSession?>(externalRecoverySession) }
    var recoveryNewPassword by remember { mutableStateOf("") }
    var recoveryConfirmPassword by remember { mutableStateOf("") }
    var recoveryPasswordVisible by remember { mutableStateOf(false) }
    var recoveryError by remember { mutableStateOf<String?>(null) }
    var isUpdatingPassword by remember { mutableStateOf(false) }

    LaunchedEffect(externalRecoverySession) {
        if (externalRecoverySession != null) {
            recoverySession = externalRecoverySession
            recoveryError = null
        }
    }

    // Listen for Supabase `onAuthStateChange` events (OAuth callback, email verified, PASSWORD_RECOVERY)
    val authStateEvent by SupabaseAuthService.authStateEvents.collectAsStateWithLifecycle()
    LaunchedEffect(authStateEvent) {
        when (val event = authStateEvent) {
            is SupabaseAuthStateEvent.None -> Unit
            is SupabaseAuthStateEvent.PasswordRecovery -> {
                isLoading = false
                showForgotDialog = false
                showCreateAccountDialog = false
                pendingVerifyEmail = null
                recoverySession = event.recoverySession
                recoveryNewPassword = ""
                recoveryConfirmPassword = ""
                recoveryError = null
                errorMessage = null
                SupabaseAuthService.consumeAuthStateEvent()
            }
            is SupabaseAuthStateEvent.EmailVerified -> {
                isLoading = false
                pendingVerifyEmail = null
                showCreateAccountDialog = false
                infoMessage = event.message
                errorMessage = null
                SupabaseAuthService.consumeAuthStateEvent()
                scope.launch {
                    when (val check = securityManager.evaluateDeviceLogin(event.session)) {
                        is com.arshfaris.xflox.security.DeviceLoginCheckResult.Allowed -> {
                            runCatching { sessionStore.saveSession(event.session) }
                            runCatching { supabaseAuth.syncUserProfileToSupabase(event.session) }
                            onSupabaseAuthSuccess(event.session)
                        }
                        is com.arshfaris.xflox.security.DeviceLoginCheckResult.Frozen -> {
                            runCatching { supabaseAuth.signOut(event.session.accessToken) }
                            infoMessage = null
                            errorMessage = check.message
                        }
                        is com.arshfaris.xflox.security.DeviceLoginCheckResult.ApprovalRequired -> {
                            pendingApprovalSession = event.session
                            pendingApprovalRequestId = check.requestId
                            pendingApprovalPrimaryName = check.primaryDeviceName
                            pendingApprovalDevice = check.thisDevice
                        }
                    }
                }
            }
            is SupabaseAuthStateEvent.SignedIn -> {
                isLoading = false
                infoMessage = event.message
                errorMessage = null
                SupabaseAuthService.consumeAuthStateEvent()
                scope.launch {
                    when (val check = securityManager.evaluateDeviceLogin(event.session)) {
                        is com.arshfaris.xflox.security.DeviceLoginCheckResult.Allowed -> {
                            runCatching { sessionStore.saveSession(event.session) }
                            runCatching { supabaseAuth.syncUserProfileToSupabase(event.session) }
                            onSupabaseAuthSuccess(event.session)
                        }
                        is com.arshfaris.xflox.security.DeviceLoginCheckResult.Frozen -> {
                            runCatching { supabaseAuth.signOut(event.session.accessToken) }
                            infoMessage = null
                            errorMessage = check.message
                        }
                        is com.arshfaris.xflox.security.DeviceLoginCheckResult.ApprovalRequired -> {
                            pendingApprovalSession = event.session
                            pendingApprovalRequestId = check.requestId
                            pendingApprovalPrimaryName = check.primaryDeviceName
                            pendingApprovalDevice = check.thisDevice
                        }
                    }
                }
            }
            is SupabaseAuthStateEvent.SignedOut -> {
                isLoading = false
                SupabaseAuthService.consumeAuthStateEvent()
            }
            is SupabaseAuthStateEvent.Error -> {
                isLoading = false
                infoMessage = null
                errorMessage = event.message
                SupabaseAuthService.consumeAuthStateEvent()
            }
        }
    }

    XfloxAuthScreen(
        initialEmail = "",
        logoResId = R.drawable.ic_xflox_crystal_emblem,
        onGoogleSignIn = {
            errorMessage = null
            infoMessage = "Opening Google Sign-In..."
            AuthHelper.launchSupabaseGoogleOAuth(
                context = context,
                onError = { msg ->
                    infoMessage = null
                    errorMessage = msg
                }
            )
        },
        onLoginClick = { emailInput, passwordInput ->
            isLoading = true
            errorMessage = null
            infoMessage = null
            scope.launch {
                val lockKey = emailInput.trim().lowercase()
                if (lockKey.isNotBlank()) {
                    val lockState = securityManager.getLockState(lockKey)
                    val now = System.currentTimeMillis()
                    if (com.arshfaris.xflox.security.BruteForceEvaluator.isLocked(lockState, now)) {
                        isLoading = false
                        val rem = com.arshfaris.xflox.security.BruteForceEvaluator.formatRemainingTime(
                            com.arshfaris.xflox.security.BruteForceEvaluator.remainingLockMs(lockState, now)
                        )
                        errorMessage = "Too many failed attempts. Login locked for $rem."
                        return@launch
                    }
                }
                supabaseAuth.signInWithPassword(emailInput, passwordInput).fold(
                    onSuccess = { outcome ->
                        if (lockKey.isNotBlank()) {
                            runCatching { securityManager.clearFailedAttempts(lockKey) }
                        }
                        when (outcome) {
                            is AuthLoginOutcome.Supabase -> {
                                when (val check = securityManager.evaluateDeviceLogin(outcome.session)) {
                                    is com.arshfaris.xflox.security.DeviceLoginCheckResult.Allowed -> {
                                        isLoading = false
                                        runCatching { sessionStore.saveSession(outcome.session) }
                                        runCatching { supabaseAuth.syncUserProfileToSupabase(outcome.session) }
                                        onSupabaseAuthSuccess(outcome.session)
                                    }
                                    is com.arshfaris.xflox.security.DeviceLoginCheckResult.Frozen -> {
                                        isLoading = false
                                        runCatching { supabaseAuth.signOut(outcome.session.accessToken) }
                                        errorMessage = check.message
                                    }
                                    is com.arshfaris.xflox.security.DeviceLoginCheckResult.ApprovalRequired -> {
                                        isLoading = false
                                        pendingApprovalSession = outcome.session
                                        pendingApprovalRequestId = check.requestId
                                        pendingApprovalPrimaryName = check.primaryDeviceName
                                        pendingApprovalDevice = check.thisDevice
                                    }
                                }
                            }
                            is AuthLoginOutcome.FirebaseVerified -> {
                                isLoading = false
                                onGoogleAuthSuccess()
                            }
                        }
                    },
                    onFailure = { err ->
                        isLoading = false
                        if (err is EmailVerificationPendingException) {
                            pendingVerifyEmail = err.email
                            otpCodeInput = ""
                            verifyOtpMessage = err.message
                            verifyOtpError = null
                            resendCooldownSec = 0
                        } else {
                            if (lockKey.isNotBlank()) {
                                val (nextLock, justLocked) = securityManager.recordFailedAttempt(lockKey, "Password")
                                if (justLocked) {
                                    val rem = com.arshfaris.xflox.security.BruteForceEvaluator.formatRemainingTime(
                                        com.arshfaris.xflox.security.BruteForceEvaluator.remainingLockMs(
                                            nextLock,
                                            System.currentTimeMillis()
                                        )
                                    )
                                    errorMessage = "Account temporarily locked for $rem after 5 failed attempts."
                                } else {
                                    val left = (com.arshfaris.xflox.security.BruteForceEvaluator.MAX_FAILED_ATTEMPTS - nextLock.failedAttempts).coerceAtLeast(0)
                                    val base = err.localizedMessage ?: "Login failed. Please try again."
                                    errorMessage = "$base ($left attempt${if (left == 1) "" else "s"} left before 30m lock)"
                                }
                            } else {
                                errorMessage = err.localizedMessage ?: "Login failed. Please try again."
                            }
                        }
                    }
                )
            }
        },
        onCreateAccountClick = {
            errorMessage = null
            infoMessage = null
            signUpError = null
            signUpConfirmPasswordInput = ""
            showCreateAccountDialog = true
        },
        onForgotPasswordClick = {
            errorMessage = null
            infoMessage = null
            resetLinkSent = false
            resetStatus = null
            resetError = null
            showForgotDialog = true
        },
        onBiometricClick = {
            val activity = context as? FragmentActivity
            if (activity == null) {
                errorMessage = "Biometric prompt requires a supported Android screen."
            } else if (!VaultBiometricHelper.canAuthenticateOwner(context)) {
                errorMessage = "No Face, Fingerprint, or Screen Lock enrolled on this device."
            } else {
                isBiometricScanning = true
                errorMessage = null
                infoMessage = null
                VaultBiometricHelper.authenticateOwner(
                    activity = activity,
                    title = "X Flox Biometric Sign-In",
                    subtitle = "Verify your identity to access your account",
                    onAuthenticated = {
                        scope.launch {
                            val savedSession = sessionStore.loadSession()
                            if (savedSession != null) {
                                val banned = supabaseAuth.isUserBanned(
                                    userId = savedSession.userId,
                                    accessToken = savedSession.accessToken,
                                    email = savedSession.email
                                )
                                isBiometricScanning = false
                                if (banned) {
                                    runCatching { sessionStore.clearSession() }
                                    runCatching { supabaseAuth.signOut(savedSession.accessToken) }
                                    errorMessage = SupabaseAuthService.ACCOUNT_SUSPENDED_MESSAGE
                                } else {
                                    onSupabaseAuthSuccess(savedSession)
                                }
                            } else {
                                isBiometricScanning = false
                                errorMessage = "Biometric verified. Sign in once with Google or Email first to link your account."
                            }
                        }
                    },
                    onFailureOrError = { msg ->
                        isBiometricScanning = false
                        errorMessage = msg
                    }
                )
            }
        },
        isLoading = isLoading,
        isBiometricScanning = isBiometricScanning,
        errorMessage = errorMessage,
        infoMessage = infoMessage
    )

    // Create Account Modal Dialog (Direct Email Verification Link — NO OTP)
    if (showCreateAccountDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSignUpSubmitting) showCreateAccountDialog = false },
            containerColor = GlassSurfaceElevated,
            title = { Text("Create X Flox Account", color = TextPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Use a real email (@gmail.com, @yahoo.com, @outlook.com, @hotmail.com, @icloud.com). We'll send a 6-digit verification code right here in X Flox.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = fullNameInput,
                        onValueChange = { fullNameInput = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        enabled = !isSignUpSubmitting,
                        colors = authDialogFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("full_name_input")
                    )
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it.replace(" ", "").lowercase() },
                        label = { Text("username") },
                        singleLine = true,
                        enabled = !isSignUpSubmitting,
                        colors = authDialogFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("username_input")
                    )
                    OutlinedTextField(
                        value = signUpEmailInput,
                        onValueChange = { signUpEmailInput = it },
                        label = { Text("Email Address") },
                        placeholder = {
                            Text("name@gmail.com", color = TextSecondary.copy(alpha = 0.6f))
                        },
                        singleLine = true,
                        enabled = !isSignUpSubmitting,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = authDialogFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_email_input")
                    )
                    OutlinedTextField(
                        value = signUpPasswordInput,
                        onValueChange = { signUpPasswordInput = it },
                        label = { Text("Password (min 6 chars)") },
                        singleLine = true,
                        enabled = !isSignUpSubmitting,
                        visualTransformation = if (signUpPasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { signUpPasswordVisible = !signUpPasswordVisible },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (signUpPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Toggle password visibility",
                                    tint = TextSecondary
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = authDialogFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_password_input")
                    )
                    OutlinedTextField(
                        value = signUpConfirmPasswordInput,
                        onValueChange = { signUpConfirmPasswordInput = it },
                        label = { Text("Confirm Password") },
                        singleLine = true,
                        enabled = !isSignUpSubmitting,
                        visualTransformation = if (signUpPasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = authDialogFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_confirm_password_input")
                    )
                    if (!signUpError.isNullOrBlank()) {
                        Text(
                            text = signUpError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFF6B8A)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSignUpSubmitting,
                    modifier = Modifier.testTag("signup_submit_button"),
                    onClick = {
                        if (signUpPasswordInput != signUpConfirmPasswordInput) {
                            signUpError = "Passwords do not match. Please re-enter carefully."
                            return@TextButton
                        }
                        isSignUpSubmitting = true
                        signUpError = null
                        scope.launch {
                            supabaseAuth.signUpWithEmail(
                                fullName = fullNameInput,
                                username = usernameInput,
                                email = signUpEmailInput,
                                password = signUpPasswordInput
                            ).fold(
                                onSuccess = { challenge ->
                                    isSignUpSubmitting = false
                                    showCreateAccountDialog = false
                                    when (challenge) {
                                        is SignUpChallenge.SupabaseOtp -> {
                                            pendingVerifyEmail = challenge.email
                                            otpCodeInput = ""
                                            verifyOtpMessage = challenge.message
                                            verifyOtpError = null
                                            resendCooldownSec = 60
                                        }
                                        is SignUpChallenge.EmailVerificationLinkSent,
                                        is SignUpChallenge.FirebaseEmailLink -> {
                                            pendingVerifyEmail = challenge.email
                                            otpCodeInput = ""
                                            verifyOtpMessage = SupabaseAuthService.SIGN_UP_OTP_SENT_MESSAGE
                                            verifyOtpError = null
                                            resendCooldownSec = 60
                                        }
                                        is SignUpChallenge.SupabaseSignedIn -> {
                                            if (onRequireFaceVerification != null) {
                                                onRequireFaceVerification(challenge.session)
                                            } else {
                                                inlineFaceVerifySession = challenge.session
                                            }
                                        }
                                    }
                                },
                                onFailure = { err ->
                                    isSignUpSubmitting = false
                                    signUpError = err.localizedMessage ?: "Sign up failed. Please try again."
                                }
                            )
                        }
                    }
                ) {
                    if (isSignUpSubmitting) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = NeonMint
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sending...", color = NeonMint)
                        }
                    } else {
                        Text("Create Account", color = NeonMint)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSignUpSubmitting,
                    onClick = { showCreateAccountDialog = false },
                    modifier = Modifier.testTag("tab_login")
                ) {
                    Text("Back to Login", color = TextSecondary)
                }
            }
        )
    }

    // In-App 6-Digit Email OTP Verification Dialog with Resend Cooldown
    val verifyEmailTarget = pendingVerifyEmail
    if (verifyEmailTarget != null) {
        fun submitOtp() {
            val clean = otpCodeInput.filter { it.isDigit() }
            if (clean.length != 6) {
                verifyOtpError = "Enter all 6 digits from your email."
                return
            }
            isVerifyingOtp = true
            verifyOtpError = null
            scope.launch {
                val otpLockKey = "otp:${verifyEmailTarget.trim().lowercase()}"
                val lockState = securityManager.getLockState(otpLockKey)
                val now = System.currentTimeMillis()
                if (com.arshfaris.xflox.security.BruteForceEvaluator.isLocked(lockState, now)) {
                    isVerifyingOtp = false
                    val rem = com.arshfaris.xflox.security.BruteForceEvaluator.formatRemainingTime(
                        com.arshfaris.xflox.security.BruteForceEvaluator.remainingLockMs(lockState, now)
                    )
                    verifyOtpError = "Too many failed OTP attempts. Locked for $rem."
                    return@launch
                }
                supabaseAuth.verifyEmailOtp(email = verifyEmailTarget, token = clean).fold(
                    onSuccess = { verifiedSession ->
                        isVerifyingOtp = false
                        pendingVerifyEmail = null
                        otpCodeInput = ""
                        runCatching { securityManager.clearFailedAttempts(otpLockKey) }
                        if (onRequireFaceVerification != null) {
                            onRequireFaceVerification(verifiedSession)
                        } else {
                            inlineFaceVerifySession = verifiedSession
                        }
                    },
                    onFailure = { err ->
                        isVerifyingOtp = false
                        val (nextLock, justLocked) = securityManager.recordFailedAttempt(otpLockKey, "OTP")
                        verifyOtpError = if (justLocked) {
                            val rem = com.arshfaris.xflox.security.BruteForceEvaluator.formatRemainingTime(
                                com.arshfaris.xflox.security.BruteForceEvaluator.remainingLockMs(nextLock, System.currentTimeMillis())
                            )
                            "Too many wrong codes. OTP verification locked for $rem."
                        } else {
                            val left = (com.arshfaris.xflox.security.BruteForceEvaluator.MAX_FAILED_ATTEMPTS - nextLock.failedAttempts).coerceAtLeast(0)
                            val base = err.localizedMessage ?: "Invalid or expired 6-digit code."
                            "$base ($left attempt${if (left == 1) "" else "s"} left)"
                        }
                    }
                )
            }
        }

        AlertDialog(
            onDismissRequest = {
                if (!isVerifyingOtp && !isResendingOtp) {
                    pendingVerifyEmail = null
                    verifyOtpError = null
                }
            },
            containerColor = GlassSurfaceElevated,
            title = {
                Text(
                    text = "Enter 6-Digit Code",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                com.arshfaris.xflox.security.ProtectScreenFromCapture(enabled = true)
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = verifyOtpMessage ?: SupabaseAuthService.SIGN_UP_OTP_SENT_MESSAGE,
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonCyan,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Sent to: $verifyEmailTarget",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    // Sleek 6-digit glass OTP input boxes
                    BasicTextField(
                        value = otpCodeInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(6)
                            otpCodeInput = digits
                            verifyOtpError = null
                        },
                        enabled = !isVerifyingOtp,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        cursorBrush = SolidColor(NeonCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_code_input"),
                        decorationBox = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(6) { index ->
                                    val ch = otpCodeInput.getOrNull(index)?.toString().orEmpty()
                                    val isFocusedSlot = index == otpCodeInput.length.coerceAtMost(5)
                                    val borderColor = when {
                                        !verifyOtpError.isNullOrBlank() -> Color(0xFFFF6B8A)
                                        ch.isNotEmpty() -> NeonCyan
                                        isFocusedSlot -> NeonMint
                                        else -> GlassBorderLight
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .background(
                                                color = if (ch.isNotEmpty()) {
                                                    NeonCyan.copy(alpha = 0.14f)
                                                } else {
                                                    GlassSurface.copy(alpha = 0.65f)
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .border(
                                                width = if (isFocusedSlot || ch.isNotEmpty()) 1.5.dp else 1.dp,
                                                color = borderColor,
                                                shape = RoundedCornerShape(12.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = ch,
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 20.sp
                                            ),
                                            color = TextPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    )

                    if (!verifyOtpError.isNullOrBlank()) {
                        Text(
                            text = verifyOtpError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFF6B8A),
                            textAlign = TextAlign.Center
                        )
                    }

                    // Working Resend OTP row with live cooldown timer
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.04f),
                        border = BorderStroke(
                            1.dp,
                            if (resendCooldownSec == 0) NeonCyan.copy(alpha = 0.45f) else GlassBorderLight
                        )
                    ) {
                        TextButton(
                            enabled = resendCooldownSec == 0 && !isResendingOtp && !isVerifyingOtp,
                            modifier = Modifier.testTag("resend_otp_button"),
                            onClick = {
                                isResendingOtp = true
                                verifyOtpError = null
                                scope.launch {
                                    supabaseAuth.resendEmailOtp(verifyEmailTarget).fold(
                                        onSuccess = { msg ->
                                            isResendingOtp = false
                                            verifyOtpMessage = msg
                                            resendCooldownSec = 60
                                        },
                                        onFailure = { err ->
                                            isResendingOtp = false
                                            verifyOtpError = err.localizedMessage ?: "Failed to resend OTP."
                                        }
                                    )
                                }
                            }
                        ) {
                            if (isResendingOtp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = NeonCyan
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sending OTP...", color = NeonCyan, fontSize = 12.sp)
                                }
                            } else if (resendCooldownSec > 0) {
                                Text(
                                    text = "Resend OTP in ${resendCooldownSec}s",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                            } else {
                                Text(
                                    text = "Resend OTP",
                                    color = NeonCyan,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isVerifyingOtp && !isResendingOtp && otpCodeInput.length == 6,
                    modifier = Modifier.testTag("verify_otp_submit_button"),
                    onClick = { submitOtp() }
                ) {
                    if (isVerifyingOtp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = NeonMint
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verifying...", color = NeonMint)
                        }
                    } else {
                        Text("Verify & Continue", color = NeonMint, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isVerifyingOtp && !isResendingOtp,
                    onClick = {
                        pendingVerifyEmail = null
                        verifyOtpError = null
                    }
                ) {
                    Text("Back", color = TextSecondary)
                }
            }
        )
    }

    // Fallback inline Face Verification when AuthScreen is rendered standalone
    val activeInlineFaceSession = inlineFaceVerifySession
    if (activeInlineFaceSession != null && onRequireFaceVerification == null) {
        FaceVerificationScreen(
            userEmail = activeInlineFaceSession.email,
            isSavingStatus = isSavingFaceStatus,
            onVerified = { snapshotPath ->
                isSavingFaceStatus = true
                scope.launch {
                    runCatching {
                        prefsStore.setFaceVerified(
                            verified = true,
                            snapshotPath = snapshotPath
                        )
                    }
                    val marked = supabaseAuth.markFaceVerified(activeInlineFaceSession)
                        .getOrElse { activeInlineFaceSession.copy(faceVerified = true) }
                    runCatching { sessionStore.saveSession(marked) }
                    runCatching { supabaseAuth.syncUserProfileToSupabase(marked, faceVerified = true) }
                    isSavingFaceStatus = false
                    inlineFaceVerifySession = null
                    onSupabaseAuthSuccess(marked)
                }
            },
            onCancel = {
                inlineFaceVerifySession = null
                infoMessage = "Complete face verification to finish activating your account."
            }
        )
    }

    // Forgot Password Dialog (Direct Password Reset Link — NO OTP)
    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSendingReset) showForgotDialog = false },
            containerColor = GlassSurfaceElevated,
            title = { Text("Reset Password", color = TextPrimary) },
            text = {
                com.arshfaris.xflox.security.ProtectScreenFromCapture(enabled = true)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your registered email address. We'll send a direct link to set a new password.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        label = { Text("Registered Email") },
                        placeholder = {
                            Text("name@gmail.com", color = TextSecondary.copy(alpha = 0.6f))
                        },
                        singleLine = true,
                        enabled = !isSendingReset && !resetLinkSent,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = authDialogFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_email_input")
                    )

                    if (!resetStatus.isNullOrBlank()) {
                        Text(
                            text = resetStatus.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = NeonCyan
                        )
                    }
                    if (!resetError.isNullOrBlank()) {
                        Text(
                            text = resetError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFF6B8A)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSendingReset,
                    modifier = Modifier.testTag("send_reset_link_button"),
                    onClick = {
                        if (resetLinkSent) {
                            showForgotDialog = false
                            return@TextButton
                        }
                        isSendingReset = true
                        resetError = null
                        resetStatus = null
                        scope.launch {
                            supabaseAuth.sendPasswordReset(resetEmail).fold(
                                onSuccess = { challenge ->
                                    isSendingReset = false
                                    resetLinkSent = true
                                    resetStatus = when (challenge) {
                                        is PasswordResetChallenge.ResetLinkSent -> challenge.message
                                        else -> SupabaseAuthService.PASSWORD_RESET_LINK_SENT_MESSAGE
                                    }
                                },
                                onFailure = { err ->
                                    isSendingReset = false
                                    resetError = err.localizedMessage ?: "Enter a valid registered email."
                                }
                            )
                        }
                    }
                ) {
                    if (isSendingReset) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = NeonMint
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sending...", color = NeonMint)
                        }
                    } else {
                        Text(if (resetLinkSent) "Done" else "Send Reset Link", color = NeonMint)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSendingReset,
                    onClick = { showForgotDialog = false }
                ) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    // Set New Password Screen (Auto-opened on Supabase PASSWORD_RECOVERY event)
    val activeRecovery = recoverySession
    if (activeRecovery != null) {
        AlertDialog(
            onDismissRequest = {
                if (!isUpdatingPassword) {
                    recoverySession = null
                    onRecoveryCompleted()
                }
            },
            containerColor = GlassSurfaceElevated,
            title = { Text("Set New Password", color = TextPrimary) },
            text = {
                com.arshfaris.xflox.security.ProtectScreenFromCapture(enabled = true)
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (activeRecovery.email.isNotBlank()) {
                            "Choose a new password for ${activeRecovery.email}."
                        } else {
                            "Enter and confirm your new password below."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = recoveryNewPassword,
                        onValueChange = { recoveryNewPassword = it },
                        label = { Text("New Password") },
                        singleLine = true,
                        enabled = !isUpdatingPassword,
                        visualTransformation = if (recoveryPasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { recoveryPasswordVisible = !recoveryPasswordVisible },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (recoveryPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Toggle password visibility",
                                    tint = TextSecondary
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = authDialogFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recovery_new_password_input")
                    )
                    OutlinedTextField(
                        value = recoveryConfirmPassword,
                        onValueChange = { recoveryConfirmPassword = it },
                        label = { Text("Confirm New Password") },
                        singleLine = true,
                        enabled = !isUpdatingPassword,
                        visualTransformation = if (recoveryPasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = authDialogFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recovery_confirm_password_input")
                    )
                    if (!recoveryError.isNullOrBlank()) {
                        Text(
                            text = recoveryError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFF6B8A)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isUpdatingPassword,
                    modifier = Modifier.testTag("recovery_update_password_button"),
                    onClick = {
                        when {
                            recoveryNewPassword.length < 6 -> {
                                recoveryError = "New password must be at least 6 characters."
                                return@TextButton
                            }
                            recoveryNewPassword != recoveryConfirmPassword -> {
                                recoveryError = "Passwords do not match."
                                return@TextButton
                            }
                        }
                        isUpdatingPassword = true
                        recoveryError = null
                        scope.launch {
                            supabaseAuth.updatePassword(activeRecovery, recoveryNewPassword).fold(
                                onSuccess = { updatedSession ->
                                    isUpdatingPassword = false
                                    recoverySession = null
                                    infoMessage = "Password updated successfully!"
                                    runCatching { sessionStore.saveSession(updatedSession) }
                                    runCatching { supabaseAuth.syncUserProfileToSupabase(updatedSession) }
                                    onRecoveryCompleted()
                                    onSupabaseAuthSuccess(updatedSession)
                                },
                                onFailure = { err ->
                                    isUpdatingPassword = false
                                    recoveryError = err.localizedMessage ?: "Failed to update password."
                                }
                            )
                        }
                    }
                ) {
                    if (isUpdatingPassword) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = NeonMint
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Updating...", color = NeonMint)
                        }
                    } else {
                        Text("Update Password", color = NeonMint)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isUpdatingPassword,
                    onClick = {
                        recoverySession = null
                        onRecoveryCompleted()
                    }
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    val heldSession = pendingApprovalSession
    val heldReqId = pendingApprovalRequestId
    val heldDevice = pendingApprovalDevice
    if (heldSession != null && heldReqId != null && heldDevice != null) {
        NewDeviceApprovalPendingDialog(
            primaryDeviceName = pendingApprovalPrimaryName,
            thisDevice = heldDevice,
            userId = heldSession.userId,
            requestId = heldReqId,
            onApproved = {
                pendingApprovalSession = null
                pendingApprovalRequestId = null
                pendingApprovalDevice = null
                scope.launch {
                    securityManager.recordSessionLoginTimestamp(heldSession.userId)
                    runCatching { sessionStore.saveSession(heldSession) }
                    runCatching { supabaseAuth.syncUserProfileToSupabase(heldSession) }
                    onSupabaseAuthSuccess(heldSession)
                }
            },
            onDenied = { notice ->
                pendingApprovalSession = null
                pendingApprovalRequestId = null
                pendingApprovalDevice = null
                scope.launch {
                    runCatching { supabaseAuth.signOut(heldSession.accessToken) }
                }
                errorMessage = notice
            },
            onCancel = {
                pendingApprovalSession = null
                pendingApprovalRequestId = null
                pendingApprovalDevice = null
                scope.launch {
                    runCatching { securityManager.cancelApprovalRequest(heldSession.userId, heldReqId) }
                    runCatching { supabaseAuth.signOut(heldSession.accessToken) }
                }
                infoMessage = "New device sign-in cancelled."
            }
        )
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun XfloxAuthScreen(
    initialEmail: String = "",
    logoResId: Int? = R.drawable.ic_xflox_crystal_emblem,
    onGoogleSignIn: () -> Unit,
    onLoginClick: (email: String, password: String) -> Unit,
    onCreateAccountClick: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    onBiometricClick: () -> Unit = {},
    isLoading: Boolean = false,
    isBiometricScanning: Boolean = false,
    errorMessage: String? = null,
    infoMessage: String? = null
) {
    SapphireCrystalAuthView(
        initialEmail = initialEmail,
        onGoogleSignIn = onGoogleSignIn,
        onLoginClick = onLoginClick,
        onBiometricClick = onBiometricClick,
        onCreateAccountClick = onCreateAccountClick,
        onForgotPasswordClick = onForgotPasswordClick,
        isLoading = isLoading,
        isBiometricScanning = isBiometricScanning,
        errorMessage = errorMessage,
        infoMessage = infoMessage
    )
}

@Composable
internal fun GoogleMulticolorGMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeW = size.minDimension * 0.21f
        val inset = strokeW / 2f
        val arcSize = Size(size.width - strokeW, size.height - strokeW)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -140f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.50f),
            end = Offset(size.width - inset * 0.4f, size.height * 0.50f),
            strokeWidth = strokeW,
            cap = StrokeCap.Butt
        )
    }
}

@Composable
private fun authDialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonCyan,
    unfocusedBorderColor = GlassBorderLight,
    focusedContainerColor = GlassSurface.copy(alpha = 0.72f),
    unfocusedContainerColor = GlassSurface.copy(alpha = 0.52f),
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)
