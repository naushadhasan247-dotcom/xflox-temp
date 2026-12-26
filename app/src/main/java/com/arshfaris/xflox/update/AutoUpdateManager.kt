package com.arshfaris.xflox.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.arshfaris.xflox.BuildConfig
import com.arshfaris.xflox.config.AppConfig
import com.arshfaris.xflox.model.AppUpdateConfig
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "XfloxAutoUpdate"

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : ApkDownloadState
    data class NeedsInstallPermission(val apkFile: File) : ApkDownloadState
    data class ReadyToInstall(val apkFile: File) : ApkDownloadState
    data class Error(val message: String) : ApkDownloadState
}

object AutoUpdateManager {

    const val SOURCE_GITHUB = "GITHUB"
    const val SOURCE_REMOTE_CONFIG = "FIREBASE_REMOTE_CONFIG"
    const val SOURCE_SUPABASE = "SUPABASE"
    const val SOURCE_RTDB = "FIREBASE_RTDB"

    private const val RC_KEY_LATEST_VERSION_CODE = "latest_version_code"
    private const val RC_KEY_MIN_VERSION_CODE = "min_required_version_code"
    private const val RC_KEY_LATEST_VERSION_NAME = "latest_version_name"
    private const val RC_KEY_APK_URL = "apk_download_url"
    private const val RC_KEY_FORCE_UPDATE = "force_update"
    private const val RC_KEY_TITLE = "update_title"
    private const val RC_KEY_NOTES = "release_notes"

    private const val MIN_VALID_APK_BYTES = 10_240L

    private val apiClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val downloadClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * 3-in-1 Automatic Update Check Pipeline:
     * 1) Primary: GitHub Latest Release API (no database required)
     * 2) Fallback 1: Firebase Remote Config
     * 3) Fallback 2: Supabase `app_updates` table
     * 4) Fallback 3: Firebase Realtime Database (`app_config/update_policy`)
     */
    suspend fun checkForMandatoryUpdate(
        rtdbFallback: AppUpdateConfig = AppUpdateConfig(),
        forceRemoteFetch: Boolean = false
    ): AppUpdateConfig? {
        val currentCode = BuildConfig.VERSION_CODE
        val currentName = BuildConfig.VERSION_NAME

        // 1. Primary: GitHub Releases Latest API
        val repoSlug = rtdbFallback.githubRepo.trim()
            .takeIf { AppConfig.isGitHubReleasesConfigured(it) }
            ?: AppConfig.GITHUB_RELEASES_REPO.takeIf { AppConfig.isGitHubReleasesConfigured(it) }
            ?: AppConfig.DEFAULT_GITHUB_RELEASES_REPO
        if (AppConfig.isGitHubReleasesConfigured(repoSlug)) {
            val ghConfig = fetchFromGitHubReleases(
                repoSlug = repoSlug,
                currentVersionCode = currentCode,
                currentVersionName = currentName
            )
            if (ghConfig != null && ghConfig.requiresForceUpdate(currentCode, currentName)) {
                return ghConfig
            }
        }

        // 2. Fallback 1: Firebase Remote Config
        val rcConfig = fetchFromFirebaseRemoteConfig(forceFetch = forceRemoteFetch)
        if (rcConfig != null && rcConfig.requiresForceUpdate(currentCode, currentName)) {
            return rcConfig
        }

        // 3. Fallback 2: Supabase `app_updates` table
        if (AppConfig.isSupabaseConfigured()) {
            val sbConfig = fetchFromSupabaseAppUpdates()
            if (sbConfig != null && sbConfig.requiresForceUpdate(currentCode, currentName)) {
                return sbConfig
            }
        }

        // 4. Fallback 3: Existing Firebase RTDB live Admin Control Center policy
        if (rtdbFallback.requiresForceUpdate(currentCode, currentName)) {
            return rtdbFallback.copy(source = SOURCE_RTDB)
        }

        return null
    }

    private suspend fun fetchFromGitHubReleases(
        repoSlug: String,
        currentVersionCode: Int,
        currentVersionName: String
    ): AppUpdateConfig? = withContext(Dispatchers.IO) {
        try {
            val latestUrl = "https://api.github.com/repos/$repoSlug/releases/latest"
            val latestRequest = Request.Builder()
                .url(latestUrl)
                .header("Accept", "application/vnd.github+json")
                .header("Cache-Control", "no-cache, no-store")
                .header("Pragma", "no-cache")
                .header("User-Agent", "Xflox-Android-Updater/${BuildConfig.VERSION_NAME}")
                .build()
            apiClient.newCall(latestRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        val parsed = parseGitHubReleaseJson(
                            json = body,
                            repoSlug = repoSlug,
                            currentVersionCode = currentVersionCode,
                            currentVersionName = currentVersionName
                        )
                        if (parsed != null) return@withContext parsed
                    }
                } else {
                    Log.d(TAG, "GitHub latest release check HTTP ${response.code}")
                }
            }

            // Fallback: fetch recent releases list in case latest endpoint is 404
            val listUrl = "https://api.github.com/repos/$repoSlug/releases?per_page=5"
            val listRequest = Request.Builder()
                .url(listUrl)
                .header("Accept", "application/vnd.github+json")
                .header("Cache-Control", "no-cache, no-store")
                .header("Pragma", "no-cache")
                .header("User-Agent", "Xflox-Android-Updater/${BuildConfig.VERSION_NAME}")
                .build()
            apiClient.newCall(listRequest).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val listBody = response.body?.string().orEmpty().trim()
                if (!listBody.startsWith("[")) return@withContext null
                val arr = JSONArray(listBody)
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val parsed = parseGitHubReleaseJson(
                        json = item.toString(),
                        repoSlug = repoSlug,
                        currentVersionCode = currentVersionCode,
                        currentVersionName = currentVersionName
                    )
                    if (parsed != null) return@withContext parsed
                }
                null
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.d(TAG, "GitHub release check skipped: ${e.message}")
            null
        }
    }

    private suspend fun fetchFromFirebaseRemoteConfig(
        forceFetch: Boolean
    ): AppUpdateConfig? = try {
        val remoteConfig = Firebase.remoteConfig
        val settings = remoteConfigSettings {
            minimumFetchIntervalInSeconds = if (forceFetch) 0L else 300L
        }
        remoteConfig.setConfigSettingsAsync(settings).await()
        remoteConfig.setDefaultsAsync(
            mapOf(
                RC_KEY_LATEST_VERSION_CODE to 0L,
                RC_KEY_MIN_VERSION_CODE to 0L,
                RC_KEY_LATEST_VERSION_NAME to "",
                RC_KEY_APK_URL to "",
                RC_KEY_FORCE_UPDATE to false,
                RC_KEY_TITLE to "New X Flox Update Available",
                RC_KEY_NOTES to "A mandatory update is available. Please install the latest version."
            )
        ).await()
        remoteConfig.fetchAndActivate().await()

        val latestCode = remoteConfig.getLong(RC_KEY_LATEST_VERSION_CODE).toInt()
        val minCode = remoteConfig.getLong(RC_KEY_MIN_VERSION_CODE).toInt()
        val latestName = remoteConfig.getString(RC_KEY_LATEST_VERSION_NAME).trim()
        val apkUrl = remoteConfig.getString(RC_KEY_APK_URL).trim()
        val force = remoteConfig.getBoolean(RC_KEY_FORCE_UPDATE)
        val title = remoteConfig.getString(RC_KEY_TITLE).trim()
        val notes = remoteConfig.getString(RC_KEY_NOTES).trim()

        if (latestCode <= 0 && minCode <= 0 && latestName.isBlank()) {
            null
        } else {
            AppUpdateConfig(
                minRequiredVersionCode = minCode.coerceAtLeast(0),
                latestVersionCode = latestCode.coerceAtLeast(minCode),
                latestVersionName = latestName.ifBlank { latestCode.toString() },
                forceUpdate = force,
                updateTitle = title.ifBlank { "New X Flox Update Available" },
                releaseNotes = notes.ifBlank { "Install the latest X Flox release to continue." },
                updateUrl = apkUrl,
                apkDownloadUrl = apkUrl,
                source = SOURCE_REMOTE_CONFIG
            )
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Throwable) {
        Log.d(TAG, "Firebase Remote Config check skipped: ${e.message}")
        null
    }

    private suspend fun fetchFromSupabaseAppUpdates(): AppUpdateConfig? = withContext(Dispatchers.IO) {
        try {
            val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
            val url = "$baseUrl/rest/v1/app_updates?select=*&order=latest_version_code.desc&limit=1"
            val request = Request.Builder()
                .url(url)
                .header("apikey", AppConfig.SUPABASE_ANON_KEY)
                .header("Authorization", "Bearer ${AppConfig.SUPABASE_ANON_KEY}")
                .header("Accept", "application/json")
                .build()
            apiClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.d(TAG, "Supabase app_updates HTTP ${response.code}")
                    return@withContext null
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@withContext null
                parseSupabaseAppUpdatesJson(body)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.d(TAG, "Supabase update check skipped: ${e.message}")
            null
        }
    }

    fun parseGitHubReleaseJson(
        json: String,
        repoSlug: String = "",
        currentVersionCode: Int,
        currentVersionName: String
    ): AppUpdateConfig? = try {
        val obj = JSONObject(json)
        if (obj.optBoolean("draft", false) || obj.optBoolean("prerelease", false)) {
            null
        } else {
            val tagName = obj.optString("tag_name").trim()
            if (tagName.isBlank()) {
                null
            } else {
                val releaseName = obj.optString("name").trim()
                val releaseBody = obj.optString("body").trim()
                val htmlUrl = obj.optString("html_url").trim()
                val assets = obj.optJSONArray("assets") ?: JSONArray()

                var apkUrl = ""
                var fallbackApkUrl = ""
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name").lowercase()
                    val downloadUrl = asset.optString("browser_download_url").trim()
                    if (assetName.endsWith(".apk") && isSafeHttpsUrl(downloadUrl)) {
                        if (fallbackApkUrl.isBlank()) fallbackApkUrl = downloadUrl
                        if (assetName.contains("arm64") || assetName.contains("release") || assetName.contains("universal")) {
                            apkUrl = downloadUrl
                            if (assetName.contains("arm64")) break
                        }
                    }
                }
                if (apkUrl.isBlank()) apkUrl = fallbackApkUrl

                val cleanVersion = tagName.removePrefix("v").removePrefix("V").trim()
                val semVerDiff = if (currentVersionName.isNotBlank()) {
                    AppUpdateConfig.compareSemVer(cleanVersion, currentVersionName)
                } else {
                    0
                }
                val patchOrNumeric = extractPatchOrSingleCode(cleanVersion)
                val inferredCode = when {
                    semVerDiff > 0 -> maxOf(patchOrNumeric, currentVersionCode + 1)
                    currentVersionName.isNotBlank() && semVerDiff <= 0 -> currentVersionCode
                    else -> extractNumericCode(tagName)
                }
                val resolvedTargetUrl = apkUrl.ifBlank { htmlUrl }
                if (resolvedTargetUrl.isBlank()) {
                    return null
                }

                val subtitlePrefix = if (releaseName.isNotBlank() && !releaseName.equals(tagName, ignoreCase = true)) {
                    "$releaseName • "
                } else {
                    ""
                }

                AppUpdateConfig(
                    minRequiredVersionCode = inferredCode,
                    latestVersionCode = inferredCode,
                    latestVersionName = cleanVersion,
                    forceUpdate = true,
                    updateTitle = "New Update Available!",
                    releaseNotes = releaseBody.ifBlank {
                        "${subtitlePrefix}Download latest X FLOX version (v$cleanVersion). Update directly over your existing app without losing any chats or data."
                    },
                    updateUrl = resolvedTargetUrl,
                    apkDownloadUrl = apkUrl,
                    source = SOURCE_GITHUB,
                    githubRepo = repoSlug
                )
            }
        }
    } catch (_: Exception) {
        null
    }

    fun parseSupabaseAppUpdatesJson(json: String): AppUpdateConfig? = try {
        val trimmed = json.trim()
        val obj = when {
            trimmed.startsWith("[") -> {
                val arr = JSONArray(trimmed)
                if (arr.length() == 0) return null
                arr.optJSONObject(0) ?: return null
            }
            trimmed.startsWith("{") -> JSONObject(trimmed)
            else -> return null
        }

        val latestCode = obj.optInt("latest_version_code", obj.optInt("version_code", 0))
        val minCode = obj.optInt("min_required_version_code", latestCode)
        val latestName = obj.optString("latest_version_name")
            .ifBlank { obj.optString("version_name") }
            .trim()
        val apkUrl = obj.optString("apk_download_url")
            .ifBlank { obj.optString("download_url") }
            .ifBlank { obj.optString("update_url") }
            .trim()
        val force = obj.optBoolean("force_update", true)
        val title = obj.optString("update_title")
            .ifBlank { obj.optString("title") }
            .ifBlank { "New X Flox Update Available" }
            .trim()
        val notes = obj.optString("release_notes")
            .ifBlank { "Please install the latest X Flox update to continue." }
            .trim()

        if (latestCode <= 0 && latestName.isBlank()) {
            null
        } else {
            AppUpdateConfig(
                minRequiredVersionCode = minCode.coerceAtLeast(0),
                latestVersionCode = latestCode.coerceAtLeast(minCode),
                latestVersionName = latestName.ifBlank { latestCode.toString() },
                forceUpdate = force,
                updateTitle = title,
                releaseNotes = notes,
                updateUrl = apkUrl,
                apkDownloadUrl = apkUrl,
                source = SOURCE_SUPABASE
            )
        }
    } catch (_: Exception) {
        null
    }

    private fun extractPatchOrSingleCode(cleanTag: String): Int {
        val clean = cleanTag.trim().removePrefix("v").removePrefix("V")
        val digitsOnly = clean.toIntOrNull()
        if (digitsOnly != null && digitsOnly > 0) return digitsOnly
        val parts = Regex("\\d+").findAll(clean).mapNotNull { it.value.toIntOrNull() }.toList()
        return parts.lastOrNull() ?: 0
    }

    private fun extractNumericCode(tag: String): Int {
        val clean = tag.trim().removePrefix("v").removePrefix("V")
        val digitsOnly = clean.toIntOrNull()
        if (digitsOnly != null && digitsOnly > 0) return digitsOnly
        val parts = Regex("\\d+").findAll(clean).mapNotNull { it.value.toIntOrNull() }.toList()
        return when {
            parts.isEmpty() -> 0
            parts.size == 1 -> parts[0]
            parts.size == 2 -> parts[0] * 100 + parts[1]
            else -> parts[0] * 10_000 + parts[1] * 100 + parts[2].coerceAtMost(99)
        }
    }

    fun isSafeHttpsUrl(rawUrl: String): Boolean {
        val url = rawUrl.trim()
        if (!url.startsWith("https://", ignoreCase = true)) return false
        return try {
            val uri = java.net.URI(url)
            !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun isDirectApkUrl(rawUrl: String): Boolean {
        val clean = rawUrl.trim().lowercase()
        if (!isSafeHttpsUrl(clean)) return false
        val path = clean.substringBefore("?")
        return path.endsWith(".apk") ||
            clean.contains("/releases/download/") ||
            clean.contains("download=1")
    }

    fun downloadApkWithProgress(
        context: Context,
        downloadUrl: String
    ): Flow<ApkDownloadState> = flow {
        val cleanUrl = downloadUrl.trim()
        if (!isSafeHttpsUrl(cleanUrl)) {
            emit(ApkDownloadState.Error("Invalid download link. Only secure HTTPS APK URLs are allowed."))
            return@flow
        }

        val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
        val tempFile = File(updatesDir, "xflox-update.apk.tmp")
        val finalFile = File(updatesDir, "xflox-update.apk")

        try {
            if (tempFile.exists()) tempFile.delete()
            emit(ApkDownloadState.Downloading(progress = 0f, downloadedBytes = 0L, totalBytes = -1L))

            val request = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "Xflox-Android-Updater/${BuildConfig.VERSION_NAME}")
                .header("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                .build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    emit(ApkDownloadState.Error("Download failed (HTTP ${response.code}). Please try again."))
                    return@flow
                }
                val body = response.body
                if (body == null) {
                    emit(ApkDownloadState.Error("Empty response received while downloading update."))
                    return@flow
                }

                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastEmitTime = 0L

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastEmitTime = now
                                val progress = if (totalBytes > 0L) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                emit(
                                    ApkDownloadState.Downloading(
                                        progress = progress,
                                        downloadedBytes = downloaded,
                                        totalBytes = totalBytes
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Validate APK ZIP magic header ("PK") to reject HTML/corrupt downloads
            if (!isLikelyValidApkFile(tempFile)) {
                runCatching { tempFile.delete() }
                emit(ApkDownloadState.Error("Downloaded file is not a valid APK package."))
                return@flow
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            val canInstall = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else {
                true
            }

            if (!canInstall) {
                emit(ApkDownloadState.NeedsInstallPermission(finalFile))
            } else {
                emit(ApkDownloadState.ReadyToInstall(finalFile))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            runCatching { tempFile.delete() }
            emit(ApkDownloadState.Error(e.localizedMessage ?: "Failed to download update APK."))
        }
    }.flowOn(Dispatchers.IO)

    private fun isLikelyValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < MIN_VALID_APK_BYTES) return false
        return try {
            file.inputStream().use { input ->
                val header = ByteArray(2)
                input.read(header) == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }

    fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        if (!canInstallPackages(context)) {
            openInstallUnknownAppsSettings(context)
            return false
        }
        return try {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch APK installer", e)
            false
        }
    }
}
