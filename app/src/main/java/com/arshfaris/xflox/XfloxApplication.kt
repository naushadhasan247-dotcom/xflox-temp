package com.arshfaris.xflox

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.net.Uri
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.disk.DiskCache
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.memory.MemoryCache
import coil.request.Options
import com.arshfaris.xflox.config.AppConfig
import com.arshfaris.xflox.media.DevicePerformanceOptimizer
import com.arshfaris.xflox.media.ImageCompressionUtils
import com.arshfaris.xflox.notifications.NotificationHelper
import com.google.firebase.FirebaseApp
import okio.Buffer

class XfloxApplication : Application(), ImageLoaderFactory {

    override fun attachBaseContext(base: Context) {
        try {
            super.attachBaseContext(base)
        } catch (_: Throwable) {
        }
        try {
            CrashActivity.installGlobalHandler(base)
        } catch (_: Throwable) {
        }
    }

    override fun onCreate() {
        val isCrashProcess = try {
            resolveProcessName().endsWith(":crash")
        } catch (_: Throwable) {
            false
        }
        if (!isCrashProcess) {
            try {
                CrashActivity.installGlobalHandler(this)
            } catch (_: Throwable) {
            }
        }
        super.onCreate()
        if (isCrashProcess) return
        initializeSdksSafely()
    }

    private fun resolveProcessName(): String {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            return getProcessName().orEmpty()
        }
        val pid = android.os.Process.myPid()
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        return am?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName.orEmpty()
    }

    private fun initializeSdksSafely() {
        // Firebase Core with safe FirebaseOptions fallback (prevents IllegalStateException after login)
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this) ?: AppConfig.ensureFirebaseInitialized(this)
            }
        } catch (_: Throwable) {
            try {
                AppConfig.ensureFirebaseInitialized(this)
            } catch (_: Throwable) {
            }
        }

        // Firebase Realtime Database persistence
        try {
            AppConfig.firebaseDatabase(this)
                .setPersistenceEnabled(true)
        } catch (_: Throwable) {
            // Already initialized or unsupported in unit test environment
        }

        // Notification channels
        try {
            NotificationHelper.ensureChannels(this)
        } catch (_: Throwable) {
        }

        // Foreground/background presence observer (sets profiles.is_online / last_seen)
        try {
            com.arshfaris.xflox.data.AppPresenceTracker.register()
        } catch (_: Throwable) {
        }

        // Defensive guards for optional startup warmup (never throws before UI opens)
        try {
            Class.forName("com.arshfaris.xflox.data.SupabaseClient")
        } catch (_: Throwable) {
        }
        try {
            Class.forName("com.arshfaris.xflox.rtc.AgoraCallManager")
        } catch (_: Throwable) {
        }
        try {
            Class.forName("com.arshfaris.xflox.ads.AdManager")
        } catch (_: Throwable) {
        }
    }

    override fun newImageLoader(): ImageLoader {
        return try {
            val deviceProfile = DevicePerformanceOptimizer.profile(this)
            val memPercent = DevicePerformanceOptimizer.coilMemoryCachePercent(deviceProfile.tier)
            val diskBytes = DevicePerformanceOptimizer.coilDiskCacheBytes(deviceProfile.tier)
            val okHttpClient = okhttp3.OkHttpClient.Builder()
                .connectTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(45, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)
                .build()
            ImageLoader.Builder(this)
                .okHttpClient(okHttpClient)
                .components {
                    add(Base64DataUriFetcher.StringFactory())
                    add(Base64DataUriFetcher.UriFactory())
                }
                .memoryCache {
                    MemoryCache.Builder(this)
                        .maxSizePercent(memPercent)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(cacheDir.resolve("xflox_image_cache"))
                        .maxSizeBytes(diskBytes)
                        .build()
                }
                .respectCacheHeaders(false)
                .crossfade(true)
                .allowRgb565(deviceProfile.isLowRamDevice)
                .build()
        } catch (_: Throwable) {
            ImageLoader(this)
        }
    }

    private class Base64DataUriFetcher(
        private val dataUri: String,
        private val options: Options
    ) : Fetcher {

        override suspend fun fetch(): FetchResult {
            val decoded = ImageCompressionUtils.decodeBase64DataUri(dataUri)
                ?: throw IllegalArgumentException("Invalid Base64 data URI")
            val (mimeType, bytes) = decoded
            val buffer = Buffer().write(bytes)
            return SourceResult(
                source = ImageSource(source = buffer, context = options.context),
                mimeType = mimeType,
                dataSource = DataSource.MEMORY
            )
        }

        class StringFactory : Fetcher.Factory<String> {
            override fun create(data: String, options: Options, imageLoader: ImageLoader): Fetcher? {
                return if (data.startsWith("data:", ignoreCase = true) && data.contains(";base64,", ignoreCase = true)) {
                    Base64DataUriFetcher(data, options)
                } else {
                    null
                }
            }
        }

        class UriFactory : Fetcher.Factory<Uri> {
            override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
                val raw = data.toString()
                return if (raw.startsWith("data:", ignoreCase = true) && raw.contains(";base64,", ignoreCase = true)) {
                    Base64DataUriFetcher(raw, options)
                } else {
                    null
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        runCatching { com.arshfaris.xflox.media.ReelsPlayerPool.onTrimMemory(level) }
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        ) {
            runCatching { Coil.imageLoader(this).memoryCache?.clear() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { com.arshfaris.xflox.media.ReelsPlayerPool.releaseAll() }
        runCatching { Coil.imageLoader(this).memoryCache?.clear() }
    }
}
