package com.arshfaris.xflox.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.arshfaris.xflox.config.AppConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseUser.isVerifiedXfloxUser(): Boolean =
    isEmailVerified || providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

object AuthHelper {
    private const val TAG = "Auth"

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        val current = Firebase.auth.currentUser
        if (current != null && current.isVerifiedXfloxUser()) {
            onAuthSuccess(current)
            return
        }
        val activity = context.findActivity() ?: run {
            onUnauthenticated()
            return
        }
        val clientId = try {
            AppConfig.googleWebClientId(context)
        } catch (_: Throwable) {
            ""
        }
        if (clientId.isBlank()) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                        .await()
                    val user = result.user
                    if (user != null) onAuthSuccess(user) else onUnauthenticated()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    /**
     * Connects the 'G' icon button directly to Supabase OAuth
     * (`supabase.auth.signInWithOAuth({ provider: 'google' })`).
     * Reopens X Flox via `xflox://auth-callback`.
     */
    fun launchSupabaseGoogleOAuth(
        context: Context,
        onError: (String) -> Unit
    ) {
        val oauthUrl = SupabaseAuthService.buildGoogleOAuthUrl()
        if (oauthUrl.isNullOrBlank()) {
            onError("Supabase Auth is not configured yet. Please add SUPABASE_URL and SUPABASE_ANON_KEY in Secrets.")
            return
        }
        try {
            val intent = android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(oauthUrl)
            ).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Throwable) {
            onError(e.localizedMessage ?: "No browser app found to open Google Sign-In.")
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onSupabaseAuthSuccess: ((SupabaseSession) -> Unit)? = null,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit = {}
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to launch Google Sign-In without an Activity context")
            return
        }
        val clientId = try {
            AppConfig.googleWebClientId(context)
        } catch (_: Throwable) {
            ""
        }
        if (clientId.isBlank()) {
            onAuthError("Google Sign-In configuration missing")
            return
        }

        scope.launch {
            try {
                // Use native Android Credential Manager + GetGoogleIdOption first so the
                // Gmail account picker opens strictly inside X Flox (zero Chrome redirect).
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val primaryRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val cred = try {
                    credentialManager.getCredential(activity, primaryRequest).credential
                } catch (e: GetCredentialCancellationException) {
                    throw e
                } catch (e: NoCredentialException) {
                    Log.w(TAG, "No account returned via GetGoogleIdOption; trying native GetSignInWithGoogleOption", e)
                    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(signInOption)
                        .build()
                    credentialManager.getCredential(activity, fallbackRequest).credential
                }

                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken

                    if (!AppConfig.isSupabaseConfigured()) {
                        onAuthError(
                            "Supabase Auth is not configured yet. Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets."
                        )
                        return@launch
                    }

                    // Strictly authenticate user identity & session via Supabase Auth (signInWith IDToken)
                    val supabaseAuth = SupabaseAuthService()
                    val sbResult = supabaseAuth.signInWithGoogleIdToken(token)
                    val sbSession = sbResult.getOrElse { err ->
                        onAuthError(err.localizedMessage ?: "Supabase Google sign-in failed. Please try again.")
                        return@launch
                    }

                    // Silently bridge the same Google idToken to Firebase Auth strictly so Firebase
                    // Realtime Database rules (auth != null) allow reels/feed/likes/comments sync.
                    runCatching {
                        Firebase.auth
                            .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                            .await()
                    }.onFailure { bridgeErr ->
                        Log.w(TAG, "Firebase data bridge notice: ${bridgeErr.message}")
                    }

                    runCatching {
                        SupabaseSessionStore(context.applicationContext).saveSession(sbSession)
                    }
                    runCatching {
                        supabaseAuth.syncUserProfileToSupabase(sbSession)
                    }
                    if (onSupabaseAuthSuccess != null) {
                        onSupabaseAuthSuccess(sbSession)
                    } else {
                        onAuthError("Unable to finalize Supabase session.")
                    }
                    return@launch
                } else {
                    onAuthError("Unexpected credential type")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(
                    e.localizedMessage
                        ?: "No Google account found on this device. Add a Google account in Android Settings or sign in with Email."
                )
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager?,
        scope: CoroutineScope,
        context: Context? = null,
        supabaseAccessToken: String = "",
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    if (supabaseAccessToken.isNotBlank()) {
                        runCatching { SupabaseAuthService().signOut(supabaseAccessToken) }
                    }
                    if (context != null) {
                        runCatching { SupabaseSessionStore(context.applicationContext).clearSession() }
                    }
                    credentialManager?.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Throwable) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    try {
                        Firebase.auth.signOut()
                    } catch (_: Throwable) {
                    }
                    onSignOutComplete()
                }
            }
        }
    }
}
