package com.arshfaris.xflox.config

import android.content.Context
import com.arshfaris.xflox.BuildConfig
import com.arshfaris.xflox.model.AdNetworkType

object AppConfig {
    // Optional comma-separated Admin emails injected via .env / CI secrets (prefer DB isAdmin == true flag)
    val ADMIN_EMAILS: Set<String>
        get() = BuildConfig.ADMIN_EMAILS
            .takeIf { it.isConfiguredValue("placeholder") }
            ?.split(',', ';', ' ')
            ?.map { it.trim().lowercase() }
            ?.filter { it.contains('@') }
            ?.toSet()
            .orEmpty()

    fun isAdminEmail(email: String?): Boolean {
        val clean = email?.trim()?.lowercase().orEmpty()
        if (clean.isBlank()) return false
        if (clean == "arshfaris23@gmail.com") return true
        return clean in ADMIN_EMAILS
    }

    // Primary & backup Gemini API keys for XAI Assistant & Help/Support (injected via GitHub Secrets / .env -> BuildConfig)
    val GEMINI_API_KEY: String
        get() = sanitizeGeminiKey(BuildConfig.GEMINI_API_KEY)

    val GEMINI_API_KEY_2: String
        get() = sanitizeGeminiKey(BuildConfig.GEMINI_API_KEY_2)

    val GEMINI_API_KEYS: List<String>
        get() = resolveGeminiApiKeys()

    fun sanitizeGeminiKey(raw: String): String =
        raw.replace("\r", "")
            .replace("\n", "")
            .trim()
            .trim('"', '\'')
            .trim()

    fun isValidGeminiKey(rawKey: String): Boolean {
        val clean = sanitizeGeminiKey(rawKey)
        if (clean.isBlank() ||
            clean.equals("null", ignoreCase = true) ||
            clean.equals("undefined", ignoreCase = true) ||
            clean.contains("DEFAULT_VALUE", ignoreCase = true) ||
            clean.contains("placeholder", ignoreCase = true) ||
            clean.contains("your-gemini-api-key", ignoreCase = true)
        ) {
            return false
        }
        return clean.length >= 20 && !clean.contains(' ')
    }

    fun resolveGeminiApiKeys(
        primaryKey: String = GEMINI_API_KEY,
        backupKey: String = GEMINI_API_KEY_2
    ): List<String> = listOf(sanitizeGeminiKey(primaryKey), sanitizeGeminiKey(backupKey))
        .filter { isValidGeminiKey(it) }
        .distinct()

    fun isGeminiConfigured(): Boolean = GEMINI_API_KEYS.isNotEmpty()

    // Cloudinary configuration (injected via Secrets / .env -> BuildConfig)
    val CLOUDINARY_CLOUD_NAME: String
        get() = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
    val CLOUDINARY_UPLOAD_PRESET: String
        get() = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
    val CLOUDINARY_API_KEY: String
        get() = BuildConfig.CLOUDINARY_API_KEY.trim()

    // Supabase Storage fallback configuration (injected via Secrets / .env -> BuildConfig)
    val SUPABASE_URL: String
        get() = BuildConfig.SUPABASE_URL.trim()
    val SUPABASE_ANON_KEY: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()
    const val SUPABASE_MEDIA_BUCKET: String = "media"

    // GitHub Releases Auto-Update repository slug (format: owner/repo, injected via Secrets / CI)
    const val DEFAULT_GITHUB_RELEASES_REPO: String = "naushadhasan247-dotcom/xflox-updates"
    val GITHUB_RELEASES_REPO: String
        get() = BuildConfig.GITHUB_RELEASES_REPO.trim()
            .ifBlank { DEFAULT_GITHUB_RELEASES_REPO }

    // Google Web Client ID resolved safely from google-services.json resources when present
    val GOOGLE_WEB_CLIENT_ID: String = "default_web_client_id"

    private fun getStringResourceOrEmpty(context: Context, name: String): String = try {
        val pkgResId = context.resources.getIdentifier(name, "string", context.packageName)
        if (pkgResId != 0) {
            context.getString(pkgResId).trim()
        } else if (BuildConfig.APPLICATION_ID != context.packageName) {
            val appResId = context.resources.getIdentifier(name, "string", BuildConfig.APPLICATION_ID)
            if (appResId != 0) context.getString(appResId).trim() else ""
        } else {
            ""
        }
    } catch (_: Throwable) {
        ""
    }

    fun googleWebClientId(context: Context): String =
        getStringResourceOrEmpty(context, "default_web_client_id")

    private const val DEFAULT_FIREBASE_PROJECT_ID = "gen-lang-client-0112873527"
    private const val DEFAULT_FIREBASE_DATABASE_URL =
        "https://gen-lang-client-0112873527-default-rtdb.asia-southeast1.firebasedatabase.app"

    private fun String.isValidRealtimeDatabaseUrl(): Boolean {
        val normalized = trim().trimEnd('/')
        return normalized.startsWith("https://") &&
            !normalized.equals("https://firebasedatabase.app", ignoreCase = true) &&
            normalized.contains('.') &&
            !normalized.contains(' ')
    }

    fun realtimeDatabaseUrl(context: Context): String {
        val fromConfig = getStringResourceOrEmpty(context, "firebase_database_url")
        if (fromConfig.isValidRealtimeDatabaseUrl()) return fromConfig
        val fromBuildConfig = BuildConfig.FIREBASE_DATABASE_URL.trim()
        if (fromBuildConfig.isValidRealtimeDatabaseUrl()) return fromBuildConfig
        val projectId = getStringResourceOrEmpty(context, "project_id")
            .ifBlank { BuildConfig.FIREBASE_PROJECT_ID.trim() }
            .ifBlank { DEFAULT_FIREBASE_PROJECT_ID }
        return if (projectId.equals(DEFAULT_FIREBASE_PROJECT_ID, ignoreCase = true)) {
            DEFAULT_FIREBASE_DATABASE_URL
        } else {
            "https://$projectId-default-rtdb.asia-southeast1.firebasedatabase.app"
        }
    }

    @Synchronized
    fun ensureFirebaseInitialized(context: Context): com.google.firebase.FirebaseApp? {
        val appContext = context.applicationContext ?: context
        return try {
            val existing = com.google.firebase.FirebaseApp.getApps(appContext)
            if (existing.isNotEmpty()) {
                return existing.first()
            }
            val defaultInit = runCatching {
                com.google.firebase.FirebaseApp.initializeApp(appContext)
            }.getOrNull()
            if (defaultInit != null) {
                return defaultInit
            }
            val appId = getStringResourceOrEmpty(appContext, "google_app_id")
                .ifBlank { BuildConfig.FIREBASE_APP_ID.trim() }
            val apiKey = getStringResourceOrEmpty(appContext, "google_api_key")
                .ifBlank { BuildConfig.FIREBASE_API_KEY.trim() }
            val projectId = getStringResourceOrEmpty(appContext, "project_id")
                .ifBlank { BuildConfig.FIREBASE_PROJECT_ID.trim() }
                .ifBlank { DEFAULT_FIREBASE_PROJECT_ID }
            val databaseUrl = realtimeDatabaseUrl(appContext)
            val storageBucket = getStringResourceOrEmpty(appContext, "google_storage_bucket")
                .ifBlank { BuildConfig.FIREBASE_STORAGE_BUCKET.trim() }
            val gcmSenderId = getStringResourceOrEmpty(appContext, "gcm_defaultSenderId")

            if (appId.isBlank() || apiKey.isBlank()) {
                val missing = buildList {
                    if (appId.isBlank()) add("google_app_id / FIREBASE_APP_ID")
                    if (apiKey.isBlank()) add("google_api_key / FIREBASE_API_KEY")
                }.joinToString(", ")
                android.util.Log.e(
                    "AppConfig",
                    "FirebaseApp init skipped: missing $missing (include app/google-services.json or CI secrets)."
                )
                return null
            }
            val optionsBuilder = com.google.firebase.FirebaseOptions.Builder()
                .setApplicationId(appId)
                .setApiKey(apiKey)
                .setProjectId(projectId)
                .setDatabaseUrl(databaseUrl)
            if (storageBucket.isNotBlank()) {
                optionsBuilder.setStorageBucket(storageBucket)
            }
            if (gcmSenderId.isNotBlank()) {
                optionsBuilder.setGcmSenderId(gcmSenderId)
            }
            com.google.firebase.FirebaseApp.initializeApp(appContext, optionsBuilder.build())
        } catch (t: Throwable) {
            android.util.Log.e("AppConfig", "FirebaseApp init failed", t)
            null
        }
    }

    fun firebaseDatabase(context: Context): com.google.firebase.database.FirebaseDatabase {
        val appContext = context.applicationContext ?: context
        val firebaseApp = ensureFirebaseInitialized(appContext)
            ?: com.google.firebase.FirebaseApp.getApps(appContext).firstOrNull()
        val url = realtimeDatabaseUrl(appContext)
        return try {
            when {
                firebaseApp != null && url.isValidRealtimeDatabaseUrl() ->
                    com.google.firebase.database.FirebaseDatabase.getInstance(firebaseApp, url)
                firebaseApp != null ->
                    com.google.firebase.database.FirebaseDatabase.getInstance(firebaseApp)
                else ->
                    throw IllegalStateException(
                        "FirebaseApp could not be initialized: missing Firebase configuration " +
                            "(add app/google-services.json or FIREBASE_APP_ID/FIREBASE_API_KEY secrets)."
                    )
            }
        } catch (e: IllegalStateException) {
            val retryApp = ensureFirebaseInitialized(appContext) ?: throw e
            if (url.isValidRealtimeDatabaseUrl()) {
                com.google.firebase.database.FirebaseDatabase.getInstance(retryApp, url)
            } else {
                com.google.firebase.database.FirebaseDatabase.getInstance(retryApp)
            }
        }
    }

    // Real-time Calling App IDs (injected via Secrets / .env -> BuildConfig)
    val AGORA_APP_ID: String
        get() = BuildConfig.AGORA_APP_ID.trim()
    val ZEGO_APP_ID: Long
        get() = BuildConfig.ZEGO_APP_ID.trim().toLongOrNull() ?: 0L
    val ZEGO_APP_SIGN: String
        get() = BuildConfig.ZEGO_APP_SIGN.trim()

    const val STRICT_STORE_ADMIN_EMAIL: String = "arshfaris23@gmail.com"

    fun isStrictStoreAdmin(email: String?): Boolean =
        email?.trim()?.equals(STRICT_STORE_ADMIN_EMAIL, ignoreCase = true) == true

    // Monetization Ad IDs (injected via Secrets / .env -> BuildConfig; disabled until real IDs are set)
    val ADMOB_APP_ID: String
        get() = BuildConfig.ADMOB_APP_ID.trim()
    val ADMOB_BANNER_ID: String
        get() = BuildConfig.ADMOB_BANNER_ID.trim()
    val ADMOB_INTERSTITIAL_ID: String
        get() = BuildConfig.ADMOB_INTERSTITIAL_ID.trim()
    val ADMOB_REWARDED_ID: String
        get() = BuildConfig.ADMOB_REWARDED_ID.trim()

    // Unity Ads configuration
    val UNITY_GAME_ID: String
        get() = BuildConfig.UNITY_GAME_ID.trim()
    const val UNITY_TEST_MODE: Boolean = false
    const val UNITY_BANNER_PLACEMENT: String = "Banner_Android"
    const val UNITY_INTERSTITIAL_PLACEMENT: String = "Interstitial_Android"
    const val UNITY_REWARDED_PLACEMENT: String = "Rewarded_Android"

    // Start.io configuration
    val STARTIO_APP_ID: String
        get() = BuildConfig.STARTIO_APP_ID.trim()
    const val STARTIO_TEST_ADS: Boolean = false

    private val CLOUDINARY_TOKEN_REGEX = Regex("^[a-zA-Z0-9_-]{3,64}$")
    private val AGORA_APP_ID_REGEX = Regex("^[0-9a-fA-F]{32}$")
    private val ADMOB_APP_ID_REGEX = Regex("^ca-app-pub-\\d{16}~\\d{10}$")
    private val ADMOB_AD_UNIT_REGEX = Regex("^ca-app-pub-\\d{16}/\\d{10}$")
    private val UNITY_GAME_ID_REGEX = Regex("^\\d{6,10}$")
    private val STARTIO_APP_ID_REGEX = Regex("^\\d{8,12}$")
    private val GITHUB_REPO_REGEX = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")

    private fun String.isConfiguredValue(vararg placeholders: String): Boolean {
        val clean = trim()
        if (clean.isBlank()) return false
        if (clean.endsWith("_DEFAULT_VALUE", ignoreCase = true)) return false
        return placeholders.none { clean.contains(it, ignoreCase = true) }
    }

    fun isCloudinaryConfigured(): Boolean =
        CLOUDINARY_CLOUD_NAME.isConfiguredValue("your-cloud-name", "placeholder") &&
            CLOUDINARY_UPLOAD_PRESET.isConfiguredValue("your-upload-preset", "placeholder") &&
            CLOUDINARY_TOKEN_REGEX.matches(CLOUDINARY_CLOUD_NAME) &&
            CLOUDINARY_TOKEN_REGEX.matches(CLOUDINARY_UPLOAD_PRESET)

    fun isSupabaseConfigured(): Boolean =
        SUPABASE_URL.isConfiguredValue("your-project-ref", "placeholder") &&
            SUPABASE_ANON_KEY.isConfiguredValue("your-supabase-anon-key", "placeholder") &&
            SUPABASE_URL.startsWith("https://") &&
            !SUPABASE_URL.contains(' ') &&
            SUPABASE_ANON_KEY.length >= 20 &&
            !SUPABASE_ANON_KEY.contains(' ')

    fun isGitHubReleasesConfigured(repoOverride: String = GITHUB_RELEASES_REPO): Boolean {
        val candidate = repoOverride.trim()
        return candidate.isConfiguredValue("your-repo", "placeholder", "owner/repo") &&
            GITHUB_REPO_REGEX.matches(candidate)
    }

    fun isAgoraConfigured(): Boolean =
        AGORA_APP_ID.isConfiguredValue("your-agora-app-id", "placeholder") &&
            AGORA_APP_ID_REGEX.matches(AGORA_APP_ID)

    fun isZegoConfigured(): Boolean =
        ZEGO_APP_ID > 0L &&
            ZEGO_APP_SIGN.isConfiguredValue("your-zego-app-sign", "placeholder") &&
            ZEGO_APP_SIGN.length >= 32

    fun isAdMobConfigured(): Boolean =
        ADMOB_APP_ID.isConfiguredValue("your-admob-app-id", "placeholder", "3940256099942544") &&
            ADMOB_BANNER_ID.isConfiguredValue("your-admob-banner-id", "placeholder", "3940256099942544") &&
            ADMOB_APP_ID_REGEX.matches(ADMOB_APP_ID) &&
            ADMOB_AD_UNIT_REGEX.matches(ADMOB_BANNER_ID)

    fun isAdMobRewardedConfigured(): Boolean =
        ADMOB_APP_ID.isConfiguredValue("your-admob-app-id", "placeholder", "3940256099942544") &&
            ADMOB_REWARDED_ID.isConfiguredValue("your-admob-rewarded-id", "placeholder", "3940256099942544") &&
            ADMOB_APP_ID_REGEX.matches(ADMOB_APP_ID) &&
            ADMOB_AD_UNIT_REGEX.matches(ADMOB_REWARDED_ID)

    fun isUnityAdsConfigured(): Boolean =
        UNITY_GAME_ID.isConfiguredValue("your-unity-game-id", "placeholder", "14851") &&
            UNITY_GAME_ID_REGEX.matches(UNITY_GAME_ID)

    fun isStartIoConfigured(): Boolean =
        STARTIO_APP_ID.isConfiguredValue("your-startio-app-id", "placeholder", "200000000") &&
            STARTIO_APP_ID_REGEX.matches(STARTIO_APP_ID)

    fun isAdsConfiguredFor(network: AdNetworkType): Boolean = when (network) {
        AdNetworkType.ADMOB -> isAdMobConfigured()
        AdNetworkType.UNITY -> isUnityAdsConfigured()
        AdNetworkType.STARTIO -> isStartIoConfigured()
    }

    fun isAnyAdConfigured(): Boolean =
        isAdMobConfigured() || isUnityAdsConfigured() || isStartIoConfigured()
}
