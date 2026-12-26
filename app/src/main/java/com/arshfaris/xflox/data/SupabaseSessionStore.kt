package com.arshfaris.xflox.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arshfaris.xflox.security.VaultCryptoHelper
import kotlinx.coroutines.flow.firstOrNull
import org.json.JSONObject

private val Context.supabaseSessionDataStore by preferencesDataStore(name = "xflox_supabase_auth_session")

/**
 * Persists the active Supabase Auth session encrypted at rest using Android Keystore AES-GCM.
 */
class SupabaseSessionStore(private val context: Context) {

    private companion object {
        val KEY_ENCRYPTED_SESSION = stringPreferencesKey("encrypted_session_blob")
        const val CRYPTO_SCOPE = "supabase_auth_session"
    }

    suspend fun saveSession(session: SupabaseSession) {
        if (session.accessToken.isBlank()) return
        val json = JSONObject().apply {
            put("userId", session.userId)
            put("email", session.email)
            put("fullName", session.fullName)
            put("username", session.username)
            put("accessToken", session.accessToken)
            put("refreshToken", session.refreshToken)
            put("avatarUrl", session.avatarUrl)
            put("emailConfirmed", session.emailConfirmed)
            put("expiresAtEpochSec", session.expiresAtEpochSec)
            put("provider", session.provider)
            put("faceVerified", session.faceVerified)
        }.toString()

        val encrypted = runCatching {
            VaultCryptoHelper.encryptBlob(json, CRYPTO_SCOPE)
        }.getOrNull() ?: return

        context.supabaseSessionDataStore.edit { prefs ->
            prefs[KEY_ENCRYPTED_SESSION] = encrypted
        }
    }

    suspend fun loadSession(): SupabaseSession? {
        val encrypted = runCatching {
            context.supabaseSessionDataStore.data.firstOrNull()?.get(KEY_ENCRYPTED_SESSION)
        }.getOrNull() ?: return null
        if (encrypted.isBlank()) return null

        val plain = VaultCryptoHelper.decryptBlob(encrypted, CRYPTO_SCOPE) ?: return null
        return runCatching {
            val json = JSONObject(plain)
            val accessToken = json.optString("accessToken")
            val userId = json.optString("userId")
            if (userId.isBlank() || accessToken.isBlank()) return@runCatching null
            SupabaseSession(
                userId = userId,
                email = json.optString("email"),
                fullName = json.optString("fullName"),
                username = json.optString("username"),
                accessToken = accessToken,
                refreshToken = json.optString("refreshToken"),
                avatarUrl = json.optString("avatarUrl"),
                emailConfirmed = json.optBoolean("emailConfirmed", true),
                expiresAtEpochSec = json.optLong("expiresAtEpochSec", 0L),
                provider = json.optString("provider", "email"),
                faceVerified = json.optBoolean("faceVerified", false)
            )
        }.getOrNull()
    }

    suspend fun clearSession() {
        runCatching {
            context.supabaseSessionDataStore.edit { prefs ->
                prefs.remove(KEY_ENCRYPTED_SESSION)
            }
        }
    }
}
