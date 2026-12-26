package com.arshfaris.xflox.data

import com.arshfaris.xflox.config.AppConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class SupabaseSession(
    val userId: String,
    val email: String,
    val fullName: String,
    val username: String,
    val accessToken: String,
    val refreshToken: String = "",
    val avatarUrl: String = "",
    val emailConfirmed: Boolean = true,
    val expiresAtEpochSec: Long = 0L,
    val provider: String = "email",
    val faceVerified: Boolean = false
) {
    fun isExpiredOrNearExpiry(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Boolean =
        expiresAtEpochSec > 0L && nowEpochSec >= (expiresAtEpochSec - 90L)
}

/**
 * Mirrors Supabase JS `onAuthStateChange` events for Android deep links and session updates.
 */
sealed interface SupabaseAuthStateEvent {
    data object None : SupabaseAuthStateEvent
    data class SignedIn(val session: SupabaseSession, val message: String? = null) : SupabaseAuthStateEvent
    data class EmailVerified(val session: SupabaseSession, val message: String) : SupabaseAuthStateEvent
    data class PasswordRecovery(val recoverySession: SupabaseSession) : SupabaseAuthStateEvent
    data class SignedOut(val reason: String? = null) : SupabaseAuthStateEvent
    data class Error(val message: String) : SupabaseAuthStateEvent
}

sealed interface SignUpChallenge {
    val email: String
    val message: String

    data class EmailVerificationLinkSent(
        override val email: String,
        override val message: String
    ) : SignUpChallenge

    data class SupabaseSignedIn(
        val session: SupabaseSession,
        override val email: String = session.email,
        override val message: String = "Account created and signed in!"
    ) : SignUpChallenge

    data class SupabaseOtp(
        override val email: String,
        override val message: String
    ) : SignUpChallenge

    data class FirebaseEmailLink(
        override val email: String,
        override val message: String
    ) : SignUpChallenge
}

sealed interface AuthLoginOutcome {
    data class Supabase(val session: SupabaseSession) : AuthLoginOutcome
    data class FirebaseVerified(val user: FirebaseUser) : AuthLoginOutcome
}

sealed interface PasswordResetChallenge {
    val email: String
    val message: String

    data class ResetLinkSent(
        override val email: String,
        override val message: String
    ) : PasswordResetChallenge

    data class SupabaseOtp(
        override val email: String,
        override val message: String
    ) : PasswordResetChallenge

    data class FirebaseLinkSent(
        override val email: String,
        override val message: String
    ) : PasswordResetChallenge
}

class EmailVerificationPendingException(
    val email: String,
    message: String = "Please verify your email first. Check your inbox and click the verification link to activate your account."
) : IllegalStateException(message)

class SupabaseAuthService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    companion object {
        const val AUTH_REDIRECT_SCHEME = "xflox"
        const val AUTH_REDIRECT_HOST = "auth-callback"
        const val AUTH_REDIRECT_URL = "$AUTH_REDIRECT_SCHEME://$AUTH_REDIRECT_HOST"

        const val PASSWORD_RESET_REDIRECT_SCHEME = "com.arshfaris.xflox"
        const val PASSWORD_RESET_REDIRECT_HOST = "login-callback"
        const val PASSWORD_RESET_REDIRECT_URL = "$PASSWORD_RESET_REDIRECT_SCHEME://$PASSWORD_RESET_REDIRECT_HOST"

        const val SIGN_UP_OTP_SENT_MESSAGE =
            "A 6-digit verification code has been sent to your email. Enter it below to verify your account."
        const val SIGN_UP_LINK_SENT_MESSAGE =
            "Verification link sent! Please check your email inbox and click the link to activate your account."
        const val PASSWORD_RESET_LINK_SENT_MESSAGE =
            "Password reset link sent to your email. Click the link to set a new password."
        const val ACCOUNT_SUSPENDED_MESSAGE =
            "Your account has been suspended by Admin"

        private val _authStateEvents = MutableStateFlow<SupabaseAuthStateEvent>(SupabaseAuthStateEvent.None)
        val authStateEvents: StateFlow<SupabaseAuthStateEvent> = _authStateEvents.asStateFlow()

        fun consumeAuthStateEvent() {
            _authStateEvents.value = SupabaseAuthStateEvent.None
        }

        fun emitAuthEvent(event: SupabaseAuthStateEvent) {
            _authStateEvents.value = event
        }

        /**
         * Preserves the user's chosen username characters (lowercase letters, digits, '.' and '_').
         */
        fun sanitizeUsername(raw: String): String {
            return raw.trim()
                .removePrefix("@")
                .lowercase()
                .replace(Regex("[^a-z0-9._]"), "")
                .replace(Regex("\\.{2,}"), ".")
                .trim('.')
                .take(24)
        }

        /**
         * Generates a clean, unique default username for Google Sign-In accounts
         * combining the display name and Gmail prefix with a deterministic numeric suffix.
         */
        fun generateDefaultUsernameFromGoogle(
            fullName: String,
            email: String,
            uniqueSeed: String
        ): String {
            val namePart = fullName.lowercase()
                .replace(Regex("[^a-z0-9]"), "")
                .take(10)
            val emailPrefix = email.substringBefore("@")
                .lowercase()
                .replace(Regex("[^a-z0-9]"), "")
                .take(8)
            val combinedBase = when {
                namePart.isNotBlank() && emailPrefix.isNotBlank() -> {
                    if (emailPrefix.startsWith(namePart) || namePart.startsWith(emailPrefix)) {
                        if (namePart.length >= emailPrefix.length) namePart else emailPrefix
                    } else {
                        "${namePart.take(7)}_${emailPrefix.take(5)}"
                    }
                }
                namePart.isNotBlank() -> namePart
                emailPrefix.isNotBlank() -> emailPrefix
                else -> "xfloxuser"
            }
            val seedSource = uniqueSeed.ifBlank { "${fullName}_${email}" }
            val suffix = (kotlin.math.abs(seedSource.hashCode()) % 9000) + 1000
            return "${combinedBase}_$suffix".take(24)
        }

        private val EMAIL_REGEX = Regex(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
        )

        private val BLOCKED_FAKE_DOMAINS = setOf(
            "example.com",
            "test.com",
            "fake.com",
            "abc.com",
            "xyz.com",
            "temp.com",
            "tempmail.com",
            "temp-mail.org",
            "temp-mail.com",
            "tempail.com",
            "mailinator.com",
            "yopmail.com",
            "10minutemail.com",
            "10minutemail.net",
            "guerrillamail.com",
            "guerrillamail.net",
            "guerrillamail.org",
            "sharklasers.com",
            "trashmail.com",
            "getnada.com",
            "maildrop.cc",
            "fakeinbox.com",
            "dispostable.com",
            "mohmal.com",
            "throwawaymail.com",
            "burnermail.io",
            "mintemail.com",
            "emailondeck.com",
            "invalid.com"
        )

        private val TRUSTED_EMAIL_DOMAINS = setOf(
            "gmail.com",
            "googlemail.com",
            "yahoo.com",
            "yahoo.co.in",
            "yahoo.co.uk",
            "ymail.com",
            "outlook.com",
            "hotmail.com",
            "live.com",
            "msn.com",
            "icloud.com",
            "me.com",
            "mac.com",
            "proton.me",
            "protonmail.com"
        )

        fun validateRealEmail(rawEmail: String): String {
            val clean = rawEmail.trim().lowercase()
            require(clean.isNotBlank()) { "Please enter your email address." }
            require(EMAIL_REGEX.matches(clean)) { "Please enter a valid email address." }
            val domain = clean.substringAfter("@")
            val isDisposable = domain.endsWith(".local") ||
                BLOCKED_FAKE_DOMAINS.any { blocked ->
                    domain == blocked || domain.endsWith(".$blocked")
                }
            require(!isDisposable) {
                "Temporary or disposable email addresses are not allowed. Use Gmail, Yahoo, Outlook, Hotmail, or iCloud."
            }
            require(domain in TRUSTED_EMAIL_DOMAINS) {
                "Only trusted email providers are allowed (@gmail.com, @yahoo.com, @outlook.com, @hotmail.com, @icloud.com)."
            }
            val localPart = clean.substringBefore("@")
            require(localPart.length >= 2) { "Please enter your full email address." }
            return clean
        }

        fun buildGoogleOAuthUrl(redirectTo: String = AUTH_REDIRECT_URL): String? {
            if (!AppConfig.isSupabaseConfigured()) return null
            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val encodedRedirect = URLEncoder.encode(redirectTo, "UTF-8")
            return "$baseUrl/auth/v1/authorize?provider=google&redirect_to=$encodedRedirect&prompt=select_account"
        }

        fun isAuthCallbackUri(scheme: String?, host: String?): Boolean {
            val isLegacyCallback = scheme.equals(AUTH_REDIRECT_SCHEME, ignoreCase = true) &&
                host.equals(AUTH_REDIRECT_HOST, ignoreCase = true)
            val isLoginCallback = scheme.equals(PASSWORD_RESET_REDIRECT_SCHEME, ignoreCase = true) &&
                host.equals(PASSWORD_RESET_REDIRECT_HOST, ignoreCase = true)
            return isLegacyCallback || isLoginCallback
        }

        /**
         * Parses both URL fragment (`#access_token=...`) and query (`?type=recovery&...`)
         * parameters returned by Supabase email verification, password reset, and OAuth links.
         */
        fun parseCallbackParams(rawUri: String): Map<String, String> {
            val result = linkedMapOf<String, String>()
            val queryPart = rawUri.substringAfter('?', "").substringBefore('#')
            val fragmentPart = rawUri.substringAfter('#', "")

            for (segment in listOf(queryPart, fragmentPart)) {
                if (segment.isBlank()) continue
                for (pair in segment.split('&')) {
                    if (pair.isBlank()) continue
                    val eqIdx = pair.indexOf('=')
                    val rawKey = if (eqIdx >= 0) pair.substring(0, eqIdx) else pair
                    val rawValue = if (eqIdx >= 0) pair.substring(eqIdx + 1) else ""
                    val key = runCatching { URLDecoder.decode(rawKey, "UTF-8") }.getOrDefault(rawKey)
                    val value = runCatching { URLDecoder.decode(rawValue, "UTF-8") }.getOrDefault(rawValue)
                    if (key.isNotBlank()) {
                        result[key.lowercase()] = value
                    }
                }
            }
            return result
        }
    }

    /**
     * Processes deep link callbacks from Supabase (`xflox://auth-callback#...`) and emits
     * the corresponding [SupabaseAuthStateEvent] (`SignedIn`, `EmailVerified`, `PasswordRecovery`, or `Error`).
     */
    suspend fun handleAuthCallbackUri(rawUri: String): Result<SupabaseAuthStateEvent> =
        withContext(Dispatchers.IO) {
            try {
                val params = parseCallbackParams(rawUri)
                if (params.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalStateException("Invalid authentication link. Please request a fresh link.")
                    )
                }

                val errorDesc = params["error_description"] ?: params["error"]
                if (!errorDesc.isNullOrBlank()) {
                    val friendly = humanizeAuthError(errorDesc.replace('+', ' '))
                    val event = SupabaseAuthStateEvent.Error(friendly)
                    emitAuthEvent(event)
                    return@withContext Result.failure(IllegalStateException(friendly))
                }

                val type = params["type"].orEmpty().lowercase()
                val accessToken = params["access_token"].orEmpty()
                val refreshToken = params["refresh_token"].orEmpty()
                val expiresIn = params["expires_in"]?.toLongOrNull() ?: 3600L

                if (accessToken.isBlank()) {
                    val msg = if (type == "recovery") {
                        "This password reset link is expired or incomplete. Please request a new reset link."
                    } else {
                        "Verification link could not be completed. Please try signing in or request a new link."
                    }
                    val event = SupabaseAuthStateEvent.Error(msg)
                    emitAuthEvent(event)
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                val baseSession = fetchUserForAccessToken(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + expiresIn
                ).getOrElse {
                    SupabaseSession(
                        userId = "sb_pending",
                        email = "",
                        fullName = "",
                        username = "",
                        accessToken = accessToken,
                        refreshToken = refreshToken,
                        emailConfirmed = type != "recovery",
                        expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + expiresIn,
                        provider = if (type == "signup" || type == "recovery") "email" else "google"
                    )
                }

                val isBanned = if (type != "recovery") {
                    isUserBanned(baseSession.userId, baseSession.accessToken, baseSession.email)
                } else {
                    false
                }
                if (isBanned) {
                    signOut(baseSession.accessToken)
                    val err = SupabaseAuthStateEvent.Error(ACCOUNT_SUSPENDED_MESSAGE)
                    emitAuthEvent(err)
                    return@withContext Result.failure(IllegalStateException(ACCOUNT_SUSPENDED_MESSAGE))
                }

                val event = when (type) {
                    "recovery" -> SupabaseAuthStateEvent.PasswordRecovery(baseSession)
                    "signup", "email" -> SupabaseAuthStateEvent.EmailVerified(
                        session = baseSession.copy(emailConfirmed = true),
                        message = "Email verified! Welcome to X Flox."
                    )
                    else -> SupabaseAuthStateEvent.SignedIn(
                        session = baseSession,
                        message = "Signed in with Google successfully."
                    )
                }
                emitAuthEvent(event)
                Result.success(event)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val friendly = humanizeAuthError(e.localizedMessage.orEmpty())
                emitAuthEvent(SupabaseAuthStateEvent.Error(friendly))
                Result.failure(IllegalStateException(friendly))
            }
        }

    private suspend fun fetchUserForAccessToken(
        accessToken: String,
        refreshToken: String,
        expiresAtEpochSec: Long
    ): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        try {
            if (!AppConfig.isSupabaseConfigured() || accessToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
            }
            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/user")
                .get()
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer $accessToken")
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(parseSupabaseError(raw, "Could not load user session (${response.code})"))
                    )
                }
                val userObj = JSONObject(raw)
                val email = userObj.optString("email")
                val meta = userObj.optJSONObject("user_metadata")
                val appMeta = userObj.optJSONObject("app_metadata")
                val fullName = meta?.optString("full_name")?.takeIf { it.isNotBlank() }
                    ?: meta?.optString("name")?.takeIf { it.isNotBlank() }
                    ?: email.substringBefore("@")
                val username = meta?.optString("username")?.takeIf { it.isNotBlank() }
                    ?: fullName.lowercase().replace(Regex("[^a-z0-9]"), "").take(14)
                        .ifBlank { email.substringBefore("@") }
                val avatarUrl = meta?.optString("avatar_url")?.takeIf { it.isNotBlank() }
                    ?: meta?.optString("picture")?.takeIf { it.isNotBlank() }.orEmpty()
                val provider = appMeta?.optString("provider")?.takeIf { it.isNotBlank() } ?: "email"
                val faceVerified = meta?.optBoolean("face_verified", false) == true
                val confirmedAt = userObj.optString("email_confirmed_at")
                    .ifBlank { userObj.optString("confirmed_at") }
                Result.success(
                    SupabaseSession(
                        userId = userObj.optString("id").ifBlank { "sb_${email.hashCode()}" },
                        email = email,
                        fullName = fullName,
                        username = username,
                        accessToken = accessToken,
                        refreshToken = refreshToken,
                        avatarUrl = avatarUrl,
                        emailConfirmed = confirmedAt.isNotBlank() || provider == "google",
                        expiresAtEpochSec = expiresAtEpochSec,
                        provider = provider,
                        faceVerified = faceVerified
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Equivalent to `supabase.auth.signUp({ email, password, options: { data } })`.
     * Sends a 6-digit OTP code for in-app verification and blocks entry until verified.
     */
    suspend fun signUpWithEmail(
        fullName: String,
        username: String,
        email: String,
        password: String
    ): Result<SignUpChallenge> = withContext(Dispatchers.IO) {
        try {
            val cleanEmail = validateRealEmail(email)
            val cleanName = fullName.trim()
            val cleanUsername = sanitizeUsername(username)

            require(cleanName.isNotBlank()) { "Please enter your full name." }
            require(cleanUsername.length >= 3) { "Username must be at least 3 characters." }
            require(password.length >= 6) { "Password must be at least 6 characters." }

            if (!AppConfig.isSupabaseConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Supabase Auth is not configured yet. Please add SUPABASE_URL and SUPABASE_ANON_KEY in Secrets."
                    )
                )
            }

            val bodyJson = JSONObject().apply {
                put("email", cleanEmail)
                put("password", password)
                put("data", JSONObject().apply {
                    put("full_name", cleanName)
                    put("username", cleanUsername)
                })
            }
            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val encodedRedirect = URLEncoder.encode(AUTH_REDIRECT_URL, "UTF-8")
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/signup?redirect_to=$encodedRedirect")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Content-Type", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = humanizeAuthError(parseSupabaseError(raw, "Sign up failed (${response.code})"))
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                // Return an in-app 6-digit OTP verification challenge
                return@withContext Result.success(
                    SignUpChallenge.SupabaseOtp(
                        email = cleanEmail,
                        message = "6-digit verification code sent to $cleanEmail. Enter it below to verify your account."
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(humanizeAuthError(e.localizedMessage.orEmpty())))
        }
    }

    /**
     * Equivalent to `supabase.auth.signInWithPassword({ email, password })`.
     * Rejects unverified accounts with [EmailVerificationPendingException].
     */
    suspend fun signInWithPassword(
        email: String,
        password: String
    ): Result<AuthLoginOutcome> = withContext(Dispatchers.IO) {
        try {
            val cleanEmail = validateRealEmail(email)
            require(password.isNotBlank()) { "Please enter your password." }

            if (!AppConfig.isSupabaseConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Supabase Auth is not configured yet. Please add SUPABASE_URL and SUPABASE_ANON_KEY in Secrets."
                    )
                )
            }

            val bodyJson = JSONObject().apply {
                put("email", cleanEmail)
                put("password", password)
            }

            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=password")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Content-Type", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val rawMsg = parseSupabaseError(raw, "Login failed (${response.code})")
                    if (rawMsg.contains("email not confirmed", ignoreCase = true) ||
                        rawMsg.contains("confirm your email", ignoreCase = true)
                    ) {
                        return@withContext Result.failure(
                            EmailVerificationPendingException(
                                email = cleanEmail,
                                message = "Your email is not verified yet. Enter the 6-digit OTP code sent to your inbox (or tap Resend OTP) to activate your account."
                            )
                        )
                    }
                    return@withContext Result.failure(IllegalStateException(humanizeAuthError(rawMsg)))
                }
                val session = parseSession(raw, cleanEmail, fallbackProvider = "email")
                if (!session.emailConfirmed) {
                    return@withContext Result.failure(
                        EmailVerificationPendingException(
                            email = cleanEmail,
                            message = "Your email is not verified yet. Enter the 6-digit OTP code sent to your inbox (or tap Resend OTP) to activate your account."
                        )
                    )
                }
                if (isUserBanned(session.userId, session.accessToken, session.email)) {
                    signOut(session.accessToken)
                    return@withContext Result.failure(IllegalStateException(ACCOUNT_SUSPENDED_MESSAGE))
                }
                return@withContext Result.success(AuthLoginOutcome.Supabase(session))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: EmailVerificationPendingException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(humanizeAuthError(e.localizedMessage.orEmpty())))
        }
    }

    /**
     * Equivalent to `supabase.auth.resetPasswordForEmail(email, { redirectTo: "xflox://auth-callback" })`.
     * Sends a direct password reset link redirecting back into X Flox.
     */
    suspend fun sendPasswordReset(email: String): Result<PasswordResetChallenge> = withContext(Dispatchers.IO) {
        try {
            val cleanEmail = validateRealEmail(email)

            if (!AppConfig.isSupabaseConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Supabase Auth is not configured yet. Please add SUPABASE_URL and SUPABASE_ANON_KEY in Secrets."
                    )
                )
            }

            val bodyJson = JSONObject().apply {
                put("email", cleanEmail)
            }

            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val encodedRedirect = URLEncoder.encode(AUTH_REDIRECT_URL, "UTF-8")
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/recover?redirect_to=$encodedRedirect")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Content-Type", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = humanizeAuthError(parseSupabaseError(raw, "Reset request failed (${response.code})"))
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                return@withContext Result.success(
                    PasswordResetChallenge.ResetLinkSent(
                        email = cleanEmail,
                        message = PASSWORD_RESET_LINK_SENT_MESSAGE
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(humanizeAuthError(e.localizedMessage.orEmpty())))
        }
    }

    /**
     * Equivalent to `supabase.auth.updateUser({ password })` triggered after the user opens
     * X Flox from a `PASSWORD_RECOVERY` reset link.
     */
    suspend fun updatePassword(
        recoverySession: SupabaseSession,
        newPassword: String
    ): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        try {
            if (!AppConfig.isSupabaseConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException("Supabase Auth is not configured yet.")
                )
            }
            require(recoverySession.accessToken.isNotBlank()) {
                "Your reset link session expired. Please request a fresh password reset link."
            }
            require(newPassword.length >= 6) { "New password must be at least 6 characters." }

            val bodyJson = JSONObject().apply {
                put("password", newPassword)
            }

            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/user")
                .put(bodyJson.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer ${recoverySession.accessToken}")
                .addHeader("Content-Type", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = humanizeAuthError(parseSupabaseError(raw, "Could not update password (${response.code})"))
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val updatedSession = recoverySession.copy(emailConfirmed = true)
                Result.success(updatedSession)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(humanizeAuthError(e.localizedMessage.orEmpty())))
        }
    }

    /**
     * Verifies a 6-digit Email OTP code via Supabase `POST /auth/v1/verify`.
     * Attempts [type] ("signup" by default) and automatically falls back to "email"
     * so both Confirm Signup OTP templates and `signInWithOtp` codes work smoothly.
     */
    suspend fun verifyEmailOtp(
        email: String,
        token: String,
        type: String = "signup"
    ): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        try {
            if (!AppConfig.isSupabaseConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException("Supabase Auth is not configured yet.")
                )
            }
            val cleanEmail = validateRealEmail(email)
            val cleanToken = token.filter { it.isDigit() }
            require(cleanToken.length == 6) { "Please enter the complete 6-digit verification code." }

            val candidateTypes = if (type.equals("signup", ignoreCase = true)) {
                listOf("signup", "email")
            } else {
                listOf(type)
            }
            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            var lastErrorMsg = "Invalid or expired 6-digit code. Please check your email or tap Resend OTP."

            for (attemptType in candidateTypes) {
                val bodyJson = JSONObject().apply {
                    put("email", cleanEmail)
                    put("token", cleanToken)
                    put("type", attemptType)
                }
                val request = Request.Builder()
                    .url("$baseUrl/auth/v1/verify")
                    .post(bodyJson.toString().toRequestBody(jsonMediaType))
                    .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                    .addHeader("Content-Type", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val session = parseSession(raw, fallbackEmail = cleanEmail, fallbackProvider = "email")
                        if (isUserBanned(session.userId, session.accessToken, session.email)) {
                            signOut(session.accessToken)
                            return@withContext Result.failure(IllegalStateException(ACCOUNT_SUSPENDED_MESSAGE))
                        }
                        return@withContext Result.success(session.copy(emailConfirmed = true))
                    } else {
                        lastErrorMsg = humanizeAuthError(
                            parseSupabaseError(raw, "Verification failed (${response.code})")
                        )
                    }
                }
            }
            Result.failure(IllegalStateException(lastErrorMsg))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(humanizeAuthError(e.localizedMessage.orEmpty())))
        }
    }

    /**
     * Triggers Supabase `POST /auth/v1/otp` to send a 6-digit OTP code for an existing account.
     */
    suspend fun sendEmailOtp(email: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!AppConfig.isSupabaseConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException("Supabase Auth is not configured yet.")
                )
            }
            val cleanEmail = validateRealEmail(email)
            val bodyJson = JSONObject().apply {
                put("email", cleanEmail)
                put("create_user", false)
            }
            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/otp")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Content-Type", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = humanizeAuthError(
                        parseSupabaseError(raw, "Could not send verification code (${response.code})")
                    )
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                Result.success("A new 6-digit verification code has been sent to $cleanEmail.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(humanizeAuthError(e.localizedMessage.orEmpty())))
        }
    }

    /**
     * Resends the signup 6-digit OTP code via `/auth/v1/resend` and falls back to `/auth/v1/otp`
     * if the resend endpoint rejects the request (e.g. account already confirmed).
     */
    suspend fun resendEmailOtp(email: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!AppConfig.isSupabaseConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException("Supabase Auth is not configured yet.")
                )
            }
            val cleanEmail = validateRealEmail(email)
            val bodyJson = JSONObject().apply {
                put("type", "signup")
                put("email", cleanEmail)
            }
            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val encodedRedirect = URLEncoder.encode(AUTH_REDIRECT_URL, "UTF-8")
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/resend?redirect_to=$encodedRedirect")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Content-Type", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    return@withContext Result.success(
                        "A new 6-digit verification code has been sent to $cleanEmail."
                    )
                }
            }
            sendEmailOtp(cleanEmail)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(humanizeAuthError(e.localizedMessage.orEmpty())))
        }
    }

    suspend fun resendSupabaseVerificationEmail(email: String): Result<String> =
        resendEmailOtp(email)

    /**
     * Saves `face_verified = true` to the authenticated user's Supabase Auth metadata.
     */
    suspend fun markFaceVerified(session: SupabaseSession): Result<SupabaseSession> =
        withContext(Dispatchers.IO) {
            try {
                if (!AppConfig.isSupabaseConfigured() || session.accessToken.isBlank()) {
                    return@withContext Result.success(session.copy(faceVerified = true))
                }
                val bodyJson = JSONObject().apply {
                    put("data", JSONObject().apply {
                        put("face_verified", true)
                        put("face_verified_at", System.currentTimeMillis())
                    })
                }
                val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
                val request = Request.Builder()
                    .url("$baseUrl/auth/v1/user")
                    .put(bodyJson.toString().toRequestBody(jsonMediaType))
                    .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer ${session.accessToken}")
                    .addHeader("Content-Type", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val raw = response.body?.string().orEmpty()
                        return@withContext Result.failure(
                            IllegalStateException(
                                humanizeAuthError(
                                    parseSupabaseError(raw, "Could not update face verification status (${response.code})")
                                )
                            )
                        )
                    }
                    Result.success(session.copy(faceVerified = true))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun signInWithGoogleIdToken(idToken: String): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        try {
            if (!AppConfig.isSupabaseConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException("Google authentication service is not configured yet.")
                )
            }
            require(idToken.isNotBlank()) { "Missing Google credential token." }

            val bodyJson = JSONObject().apply {
                put("provider", "google")
                put("id_token", idToken)
            }

            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=id_token")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Content-Type", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = humanizeAuthError(parseSupabaseError(raw, "Google sign-in failed (${response.code})"))
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val session = parseSession(raw, fallbackEmail = "", fallbackProvider = "google")
                if (isUserBanned(session.userId, session.accessToken, session.email)) {
                    signOut(session.accessToken)
                    return@withContext Result.failure(IllegalStateException(ACCOUNT_SUSPENDED_MESSAGE))
                }
                Result.success(session)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(humanizeAuthError(e.localizedMessage.orEmpty())))
        }
    }

    suspend fun refreshSession(refreshToken: String): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        try {
            if (!AppConfig.isSupabaseConfigured() || refreshToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Unable to refresh session."))
            }
            val bodyJson = JSONObject().apply {
                put("refresh_token", refreshToken)
            }
            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=refresh_token")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Content-Type", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = humanizeAuthError(parseSupabaseError(raw, "Session expired. Please sign in again."))
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                Result.success(parseSession(raw, fallbackEmail = ""))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkFirebaseEmailVerified(): Result<FirebaseUser> = withContext(Dispatchers.IO) {
        try {
            val user = Firebase.auth.currentUser
                ?: return@withContext Result.failure(
                    IllegalStateException("No pending verification session found. Please sign in after clicking the link.")
                )
            user.reload().await()
            val refreshed = Firebase.auth.currentUser
            if (refreshed != null && refreshed.isEmailVerified) {
                Result.success(refreshed)
            } else {
                Result.failure(
                    IllegalStateException("Email is not verified yet. Please click the verification link in your inbox first.")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signOut(accessToken: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!AppConfig.isSupabaseConfigured() || accessToken.isBlank()) {
                return@withContext Result.success(Unit)
            }
            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/logout")
                .post("".toRequestBody(jsonMediaType))
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer $accessToken")
                .build()

            client.newCall(request).execute().close()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun isUserBanned(
        userId: String,
        accessToken: String,
        email: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        if (AppConfig.isAdminEmail(email)) return@withContext false
        if (!AppConfig.isSupabaseConfigured() || userId.isBlank() || accessToken.isBlank()) {
            return@withContext false
        }
        return@withContext runCatching {
            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val encodedUid = URLEncoder.encode(userId.trim(), "UTF-8")
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/profiles?id=eq.$encodedUid&select=is_banned,is_suspended,is_admin&limit=1")
                .get()
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use false
                val raw = response.body?.string().orEmpty()
                val arr = org.json.JSONArray(raw)
                if (arr.length() == 0) return@use false
                val row = arr.getJSONObject(0)
                if (row.optBoolean("is_admin", false)) return@use false
                row.optBoolean("is_banned", false) || row.optBoolean("is_suspended", false)
            }
        }.getOrDefault(false)
    }

    suspend fun syncUserProfileToSupabase(
        session: SupabaseSession,
        bio: String = "",
        photoUrl: String = session.avatarUrl,
        faceVerified: Boolean = session.faceVerified
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!AppConfig.isSupabaseConfigured() || session.accessToken.isBlank()) {
                return@withContext Result.success(Unit)
            }
            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val encodedUid = URLEncoder.encode(session.userId.trim(), "UTF-8")
            val checkRequest = Request.Builder()
                .url("$baseUrl/rest/v1/profiles?id=eq.$encodedUid&select=id,photo_url,username,display_name&limit=1")
                .get()
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer ${session.accessToken}")
                .addHeader("Accept", "application/json")
                .build()

            var rowExists = false
            var existingPhotoUrl = ""
            var existingUsername = ""
            var existingDisplayName = ""
            client.newCall(checkRequest).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = org.json.JSONArray(resp.body?.string().orEmpty())
                    if (arr.length() > 0) {
                        val row = arr.getJSONObject(0)
                        rowExists = true
                        existingPhotoUrl = row.optString("photo_url").takeUnless { it.equals("null", true) }.orEmpty()
                        existingUsername = row.optString("username").takeUnless { it.equals("null", true) }.orEmpty()
                        existingDisplayName = row.optString("display_name").takeUnless { it.equals("null", true) }.orEmpty()
                    }
                }
            }

            val cleanUsername = sanitizeUsername(session.username)
                .ifBlank {
                    generateDefaultUsernameFromGoogle(
                        fullName = session.fullName,
                        email = session.email,
                        uniqueSeed = session.userId
                    )
                }

            val request = if (rowExists) {
                // Never overwrite user-edited username, display_name, bio, or existing avatar on re-login.
                val patchJson = JSONObject().apply {
                    put("updated_at", System.currentTimeMillis())
                    if (existingDisplayName.isBlank() && session.fullName.isNotBlank()) {
                        put("display_name", session.fullName)
                    }
                    if (existingUsername.isBlank()) {
                        put("username", cleanUsername)
                    }
                    if (existingPhotoUrl.isBlank() && photoUrl.isNotBlank()) {
                        put("photo_url", photoUrl)
                    }
                    if (faceVerified) {
                        put("face_verified", true)
                    }
                }
                Request.Builder()
                    .url("$baseUrl/rest/v1/profiles?id=eq.$encodedUid")
                    .patch(patchJson.toString().toRequestBody(jsonMediaType))
                    .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer ${session.accessToken}")
                    .addHeader("Prefer", "return=minimal")
                    .addHeader("Content-Type", "application/json")
                    .build()
            } else {
                val xfId = "XF-${kotlin.math.abs(session.userId.hashCode()) % 9000 + 1000}"
                val bodyJson = JSONObject().apply {
                    put("id", session.userId)
                    put("email", session.email)
                    put("display_name", session.fullName)
                    put("username", cleanUsername)
                    put("xf_id", xfId)
                    put("short_code", xfId)
                    put("photo_url", photoUrl)
                    put("bio", bio)
                    put("face_verified", faceVerified)
                    put("updated_at", System.currentTimeMillis())
                }
                Request.Builder()
                    .url("$baseUrl/rest/v1/profiles")
                    .post(bodyJson.toString().toRequestBody(jsonMediaType))
                    .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer ${session.accessToken}")
                    .addHeader("Prefer", "resolution=ignore-duplicates,return=minimal")
                    .addHeader("Content-Type", "application/json")
                    .build()
            }

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Profile sync skipped (${response.code})")
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseSession(
        raw: String,
        fallbackEmail: String,
        fallbackProvider: String = "email"
    ): SupabaseSession {
        val json = JSONObject(raw)
        val accessToken = json.optString("access_token")
        val refreshToken = json.optString("refresh_token")
        val expiresAt = json.optLong("expires_at", 0L).let { direct ->
            if (direct > 0L) direct
            else {
                val expiresIn = json.optLong("expires_in", 0L)
                if (expiresIn > 0L) (System.currentTimeMillis() / 1000L) + expiresIn else 0L
            }
        }
        val userObj = json.optJSONObject("user")
        val uid = userObj?.optString("id")?.takeIf { it.isNotBlank() }
            ?: "sb_${fallbackEmail.hashCode()}"
        val email = userObj?.optString("email")?.takeIf { it.isNotBlank() } ?: fallbackEmail
        val meta = userObj?.optJSONObject("user_metadata")
        val appMeta = userObj?.optJSONObject("app_metadata")
        val fullName = meta?.optString("full_name")?.takeIf { it.isNotBlank() }
            ?: meta?.optString("name")?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@")
        val explicitUsername = meta?.optString("username")
            ?.takeUnless { it.equals("null", ignoreCase = true) }
            ?.let { sanitizeUsername(it) }
            ?.takeIf { it.isNotBlank() }
        val username = explicitUsername
            ?: generateDefaultUsernameFromGoogle(
                fullName = fullName,
                email = email,
                uniqueSeed = uid
            )
        val avatarUrl = meta?.optString("avatar_url")?.takeIf { it.isNotBlank() }
            ?: meta?.optString("picture")?.takeIf { it.isNotBlank() }.orEmpty()
        val emailConfirmed = userObj?.optString("email_confirmed_at")?.isNotBlank() == true ||
            userObj?.optString("confirmed_at")?.isNotBlank() == true ||
            fallbackProvider == "google"
        val provider = appMeta?.optString("provider")?.takeIf { it.isNotBlank() } ?: fallbackProvider
        val faceVerified = meta?.optBoolean("face_verified", false) == true
        return SupabaseSession(
            userId = uid,
            email = email,
            fullName = fullName,
            username = username,
            accessToken = accessToken,
            refreshToken = refreshToken,
            avatarUrl = avatarUrl,
            emailConfirmed = emailConfirmed,
            expiresAtEpochSec = expiresAt,
            provider = provider,
            faceVerified = faceVerified
        )
    }

    private fun parseSupabaseError(raw: String, fallback: String): String {
        return try {
            val json = JSONObject(raw)
            json.optString("msg").takeIf { it.isNotBlank() }
                ?: json.optString("error_description").takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    private fun humanizeAuthError(raw: String): String {
        val msg = raw.trim()
        return when {
            msg.isBlank() -> "Something went wrong. Please check your connection and try again."
            msg.contains("Invalid login credentials", ignoreCase = true) ->
                "Incorrect email or password. Please double-check and try again."
            msg.contains("User already registered", ignoreCase = true) ||
                msg.contains("already exists", ignoreCase = true) ->
                "An account with this email already exists. Please log in or reset your password."
            msg.contains("Email rate limit", ignoreCase = true) ||
                msg.contains("over_email_send_rate_limit", ignoreCase = true) ->
                "Too many email requests. Please wait a minute and try again."
            msg.contains("Unable to resolve host", ignoreCase = true) ||
                msg.contains("Failed to connect", ignoreCase = true) ->
                "No internet connection. Please check your network and try again."
            msg.contains("token has expired", ignoreCase = true) ||
                msg.contains("otp_expired", ignoreCase = true) ||
                (msg.contains("expired", ignoreCase = true) && msg.contains("otp", ignoreCase = true)) ||
                msg.contains("invalid token", ignoreCase = true) ->
                "Invalid or expired 6-digit code. Please check your email or tap Resend OTP."
            msg.contains("New password should be different", ignoreCase = true) ->
                "Please choose a new password different from your previous password."
            else -> msg
        }
    }
}
