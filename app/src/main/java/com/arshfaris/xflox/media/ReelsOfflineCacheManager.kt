package com.arshfaris.xflox.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arshfaris.xflox.model.ReelItem
import com.arshfaris.xflox.sync.NetworkConnectivityMonitor
import com.arshfaris.xflox.sync.NetworkGenerationTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Silent background 100-Reels offline cache using Media3 [SimpleCache] + [WorkManager].
 *
 * - Strictly downloads ONLY on 5G or Wi-Fi (pauses immediately on 4G/3G/Offline).
 * - Uses FIFO eviction (max 100 reels + device-tier bounded cache size inside app cacheDir).
 * - Supplies a [CacheDataSource.Factory] so ExoPlayer serves cached reels seamlessly offline.
 */
@OptIn(UnstableApi::class)
object ReelsOfflineCacheManager {

    const val MAX_CACHED_REELS = 100
    private const val PREFS_NAME = "xflox_reels_offline_cache_index"
    private const val KEY_FIFO_IDS = "fifo_reel_urls"
    private const val UNIQUE_WORK_NAME = "xflox_reels_prefetch_5g_wifi"
    private const val CACHE_DIR_NAME = "xflox_reels_offline_cache"
    private const val ENTRY_SEP = "\n"

    private val lock = Any()

    @Volatile
    private var simpleCache: SimpleCache? = null

    private val _cachedReelCount = MutableStateFlow(0)
    val cachedReelCount: StateFlow<Int> = _cachedReelCount.asStateFlow()

    private val _isDownloading = MutableStateFlow(false)
    val isDownloading: StateFlow<Boolean> = _isDownloading.asStateFlow()

    fun canPrefetchOnTier(tier: NetworkGenerationTier): Boolean =
        tier == NetworkGenerationTier.FIVE_G || tier == NetworkGenerationTier.WIFI

    fun offlineBadgeLabel(cachedCount: Int): String =
        "Offline Mode • ${cachedCount.coerceAtLeast(0)} Reels Left"

    fun maxCacheBytes(deviceTier: DevicePerformanceTier): Long = when (deviceTier) {
        DevicePerformanceTier.LOW_BUDGET -> 220L * 1024L * 1024L
        DevicePerformanceTier.BALANCED -> 380L * 1024L * 1024L
        DevicePerformanceTier.FLAGSHIP -> 520L * 1024L * 1024L
    }

    /**
     * Pure FIFO eviction helper (unit-test friendly).
     * Returns pair of (retainedOrderedUrls, evictedUrls).
     */
    fun applyFifoLimit(
        orderedUrls: List<String>,
        maxCount: Int = MAX_CACHED_REELS
    ): Pair<List<String>, List<String>> {
        val deduped = orderedUrls.filter { it.isNotBlank() }.distinct()
        if (deduped.size <= maxCount) return deduped to emptyList()
        val overflow = deduped.size - maxCount
        return deduped.drop(overflow) to deduped.take(overflow)
    }

    fun getOrCreateCache(context: Context): SimpleCache {
        val existing = simpleCache
        if (existing != null) return existing
        return synchronized(lock) {
            simpleCache ?: run {
                val appCtx = context.applicationContext
                val tier = DevicePerformanceOptimizer.profile(appCtx).tier
                val dir = File(appCtx.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
                val evictor = LeastRecentlyUsedCacheEvictor(maxCacheBytes(tier))
                val dbProvider = StandaloneDatabaseProvider(appCtx)
                SimpleCache(dir, evictor, dbProvider).also {
                    simpleCache = it
                    _cachedReelCount.value = readFifoEntries(appCtx).size
                }
            }
        }
    }

    fun buildCacheDataSourceFactory(context: Context): CacheDataSource.Factory {
        val appCtx = context.applicationContext
        val cache = getOrCreateCache(appCtx)
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
        val upstreamFactory = DefaultDataSource.Factory(appCtx, httpFactory)
        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun buildMediaSourceFactory(context: Context): MediaSource.Factory =
        DefaultMediaSourceFactory(buildCacheDataSourceFactory(context))

    fun refreshCount(context: Context): Int {
        val count = readFifoEntries(context.applicationContext).size
        _cachedReelCount.value = count
        return count
    }

    fun getCachedUrls(context: Context): Set<String> =
        readFifoEntries(context.applicationContext).toSet()

    fun isUrlCached(context: Context, url: String): Boolean =
        url.isNotBlank() && url in readFifoEntries(context.applicationContext)

    /**
     * Enqueues silent background caching of up to [MAX_CACHED_REELS] fresh reels
     * strictly when connected to 5G or Wi-Fi. On 4G/3G/Offline any pending job is cancelled
     * immediately to protect mobile data.
     */
    fun syncPrefetchQueue(
        context: Context,
        reels: List<ReelItem>,
        networkTier: NetworkGenerationTier
    ) {
        val appCtx = context.applicationContext
        refreshCount(appCtx)
        val wm = runCatching { WorkManager.getInstance(appCtx) }.getOrNull() ?: return
        if (!canPrefetchOnTier(networkTier)) {
            wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            _isDownloading.value = false
            return
        }
        val urls = reels
            .map { it.videoUrl.trim() }
            .filter { it.startsWith("http://") || it.startsWith("https://") }
            .distinct()
            .take(MAX_CACHED_REELS)
        if (urls.isEmpty()) return

        // Persist candidate queue in prefs to stay well below WorkManager 10KB Data payload limit
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("pending_queue_urls", urls.joinToString(ENTRY_SEP))
            .apply()

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<ReelsPrefetchWorker>()
            .setConstraints(constraints)
            .setInputData(Data.Builder().putInt("max_count", MAX_CACHED_REELS).build())
            .build()

        wm.enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    fun cancelPrefetch(context: Context) {
        runCatching { WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME) }
        _isDownloading.value = false
    }

    internal fun readPendingUrls(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("pending_queue_urls", "")
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(ENTRY_SEP).map { it.trim() }.filter { it.isNotBlank() }
    }

    internal fun readFifoEntries(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FIFO_IDS, "")
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(ENTRY_SEP).map { it.trim() }.filter { it.isNotBlank() }
    }

    internal fun recordCachedUrl(context: Context, url: String) {
        synchronized(lock) {
            val current = readFifoEntries(context).filter { it != url } + url
            val (retained, evicted) = applyFifoLimit(current, MAX_CACHED_REELS)
            evicted.forEach { oldUrl ->
                runCatching { simpleCache?.removeResource(oldUrl) }
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_FIFO_IDS, retained.joinToString(ENTRY_SEP))
                .apply()
            _cachedReelCount.value = retained.size
        }
    }

    internal fun setDownloading(active: Boolean) {
        _isDownloading.value = active
    }

    /**
     * Checks whether a given reel URL is currently backed by bytes in SimpleCache.
     */
    fun getLocalCacheFileCopyIfAvailable(context: Context, url: String, outFile: File): Boolean {
        return try {
            val cache = getOrCreateCache(context)
            val spans = cache.getCachedSpans(url)
            if (spans.isEmpty()) return false
            val dataSource = buildCacheDataSourceFactory(context).createDataSource()
            dataSource.open(DataSpec.Builder().setUri(Uri.parse(url)).build())
            outFile.outputStream().use { output ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = dataSource.read(buf, 0, buf.size)
                    if (read <= 0) break
                    output.write(buf, 0, read)
                }
            }
            runCatching { dataSource.close() }
            outFile.length() > 0L
        } catch (_: Throwable) {
            runCatching { outFile.delete() }
            false
        }
    }
}

@OptIn(UnstableApi::class)
class ReelsPrefetchWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val monitor = NetworkConnectivityMonitor(applicationContext)
        monitor.start()
        try {
            // Strict gate: never download on 4G, 3G, or Offline!
            if (!ReelsOfflineCacheManager.canPrefetchOnTier(monitor.networkTier.value)) {
                ReelsOfflineCacheManager.setDownloading(false)
                return@withContext Result.success()
            }

            val pending = ReelsOfflineCacheManager.readPendingUrls(applicationContext)
            if (pending.isEmpty()) return@withContext Result.success()

            val alreadyCached = ReelsOfflineCacheManager.getCachedUrls(applicationContext)
            val toFetch = pending.filterNot { it in alreadyCached }
                .take(ReelsOfflineCacheManager.MAX_CACHED_REELS)

            if (toFetch.isEmpty()) {
                ReelsOfflineCacheManager.refreshCount(applicationContext)
                return@withContext Result.success()
            }

            val cacheDsFactory = ReelsOfflineCacheManager.buildCacheDataSourceFactory(applicationContext)
            ReelsOfflineCacheManager.setDownloading(true)

            for (url in toFetch) {
                if (isStopped) break
                // Re-check network before every reel so switching 5G/Wi-Fi -> 4G pauses instantly
                if (!ReelsOfflineCacheManager.canPrefetchOnTier(monitor.networkTier.value)) {
                    break
                }
                val cached = runCatching {
                    val dataSpec = DataSpec.Builder()
                        .setUri(Uri.parse(url))
                        .setKey(url)
                        // Cache full reel up to 12 MB safety ceiling per clip
                        .setLength(12L * 1024L * 1024L)
                        .build()
                    val ds = cacheDsFactory.createDataSource()
                    val writer = CacheWriter(ds, dataSpec, ByteArray(32 * 1024), null)
                    writer.cache()
                    true
                }.getOrDefault(false)

                if (cached) {
                    ReelsOfflineCacheManager.recordCachedUrl(applicationContext, url)
                }
            }
            Result.success()
        } finally {
            ReelsOfflineCacheManager.setDownloading(false)
            monitor.stop()
        }
    }
}
