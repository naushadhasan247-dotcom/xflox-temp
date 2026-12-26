package com.arshfaris.xflox.media

import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.arshfaris.xflox.sync.NetworkGenerationTier
import com.arshfaris.xflox.sync.StreamingProfile

/**
 * Pooled [ExoPlayer] handle recycled across Reels pages so hardware MediaCodec decoders
 * are strictly bounded (max 2 on low-RAM phones, max 3 on balanced/flagship phones)
 * instead of repeatedly allocated and torn down on every swipe.
 */
@OptIn(UnstableApi::class)
class PooledReelPlayer internal constructor(
    val key: String,
    val player: ExoPlayer,
    val trackSelector: DefaultTrackSelector,
    private val isAudioOnly: Boolean
) {
    internal var boundUrl: String = ""
    internal var lastUsedAtMs: Long = System.currentTimeMillis()
    internal var inUse: Boolean = false

    fun applyStreamingProfile(profile: StreamingProfile, manualDataSaver: Boolean) {
        if (isAudioOnly) return
        val forceSaver = profile.isDataSaverActive || manualDataSaver
        val params = trackSelector.buildUponParameters().apply {
            if (forceSaver) {
                val maxW = if (profile.isDataSaverActive) profile.maxVideoWidth else 540
                val maxH = if (profile.isDataSaverActive) profile.maxVideoHeight else 960
                val maxBps = if (profile.isDataSaverActive) profile.maxVideoBitrateBps else 750_000
                setMaxVideoSize(maxW, maxH)
                setMaxVideoBitrate(maxBps)
            } else {
                clearVideoSizeConstraints()
                setMaxVideoBitrate(Int.MAX_VALUE)
            }
        }.build()
        trackSelector.parameters = params
    }

    fun prepareMedia(
        url: String,
        volume: Float,
        forcePrepare: Boolean = false,
        startMs: Long = 0L,
        clipDurationMs: Long = 0L
    ) {
        lastUsedAtMs = System.currentTimeMillis()
        val cacheKey = if (startMs > 0L || clipDurationMs > 0L) {
            "$url#$startMs+$clipDurationMs"
        } else {
            url
        }
        if (boundUrl != cacheKey || forcePrepare) {
            boundUrl = cacheKey
            player.stop()
            player.clearMediaItems()
            val item = if (startMs > 0L || clipDurationMs > 0L) {
                com.arshfaris.xflox.data.OnlineMusicService.buildClippedMediaItem(
                    url = url,
                    startMs = startMs,
                    clipDurationMs = clipDurationMs
                )
            } else {
                MediaItem.fromUri(url)
            }
            player.setMediaItem(item)
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.volume = volume
            player.prepare()
        } else {
            player.volume = volume
        }
    }

    internal fun resetForPool() {
        inUse = false
        boundUrl = ""
        runCatching {
            player.playWhenReady = false
            player.stop()
            player.clearMediaItems()
            player.clearVideoSurface()
        }
    }

    internal fun destroy() {
        inUse = false
        boundUrl = ""
        runCatching {
            player.playWhenReady = false
            player.stop()
            player.clearMediaItems()
            player.release()
        }
    }
}

/**
 * Strict, bounded player recycler for Reels playback across all Android devices.
 *
 * - Enforces a hard cap on concurrent hardware video decoders (2 on LOW_BUDGET, 3 otherwise).
 * - Recycles idle ExoPlayer instances instead of thrashing MediaCodec on every scroll.
 * - Responds to Android [onTrimMemory] / [onLowMemory] by draining idle or all pooled players.
 */
@OptIn(UnstableApi::class)
object ReelsPlayerPool {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private val videoPool = mutableListOf<PooledReelPlayer>()
    private val audioPool = mutableListOf<PooledReelPlayer>()

    fun maxVideoPlayers(deviceTier: DevicePerformanceTier): Int = when (deviceTier) {
        DevicePerformanceTier.LOW_BUDGET -> 2
        DevicePerformanceTier.BALANCED -> 3
        DevicePerformanceTier.FLAGSHIP -> 3
    }

    fun maxAudioPlayers(deviceTier: DevicePerformanceTier): Int = when (deviceTier) {
        DevicePerformanceTier.LOW_BUDGET -> 1
        else -> 2
    }

    fun acquireVideoPlayer(
        context: Context,
        reelKey: String,
        deviceTier: DevicePerformanceTier,
        networkTier: NetworkGenerationTier
    ): PooledReelPlayer {
        val appCtx = context.applicationContext
        val maxSize = maxVideoPlayers(deviceTier)
        synchronized(lock) {
            // Reuse if already bound to this key
            videoPool.firstOrNull { it.key == reelKey && !it.inUse }?.let { existing ->
                existing.inUse = true
                existing.lastUsedAtMs = System.currentTimeMillis()
                return existing
            }
            // Recycle oldest idle player to avoid allocating a brand-new hardware MediaCodec decoder
            videoPool.filter { !it.inUse }.minByOrNull { it.lastUsedAtMs }?.let { idle ->
                idle.inUse = true
                idle.lastUsedAtMs = System.currentTimeMillis()
                return idle
            }
            // Trim oldest idle if somehow over cap, otherwise create up to hard cap
            if (videoPool.size >= maxSize) {
                val victim = videoPool.filter { !it.inUse }.minByOrNull { it.lastUsedAtMs }
                if (victim != null) {
                    victim.inUse = true
                    victim.lastUsedAtMs = System.currentTimeMillis()
                    return victim
                }
                // Absolute fallback: evict oldest entry so we never leak beyond cap
                val forced = videoPool.minByOrNull { it.lastUsedAtMs }!!
                forced.resetForPool()
                forced.inUse = true
                forced.lastUsedAtMs = System.currentTimeMillis()
                return forced
            }
            val selector = DefaultTrackSelector(appCtx)
            val loadControl = DevicePerformanceOptimizer.buildLoadControl(deviceTier, networkTier)
            val cacheMediaSourceFactory = runCatching {
                ReelsOfflineCacheManager.buildMediaSourceFactory(appCtx)
            }.getOrNull()
            val exo = ExoPlayer.Builder(appCtx).apply {
                setTrackSelector(selector)
                setLoadControl(loadControl)
                if (cacheMediaSourceFactory != null) {
                    setMediaSourceFactory(cacheMediaSourceFactory)
                }
            }.build().apply {
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = false
            }
            val handle = PooledReelPlayer(
                key = reelKey,
                player = exo,
                trackSelector = selector,
                isAudioOnly = false
            ).apply { inUse = true }
            videoPool.add(handle)
            return handle
        }
    }

    fun acquireAudioPlayer(
        context: Context,
        reelKey: String,
        deviceTier: DevicePerformanceTier,
        networkTier: NetworkGenerationTier
    ): PooledReelPlayer {
        val appCtx = context.applicationContext
        val maxSize = maxAudioPlayers(deviceTier)
        synchronized(lock) {
            audioPool.filter { !it.inUse }.minByOrNull { it.lastUsedAtMs }?.let { idle ->
                idle.inUse = true
                idle.lastUsedAtMs = System.currentTimeMillis()
                return idle
            }
            if (audioPool.size >= maxSize) {
                val forced = audioPool.minByOrNull { it.lastUsedAtMs }!!
                forced.resetForPool()
                forced.inUse = true
                forced.lastUsedAtMs = System.currentTimeMillis()
                return forced
            }
            val selector = DefaultTrackSelector(appCtx)
            val loadControl = DevicePerformanceOptimizer.buildLoadControl(deviceTier, networkTier)
            val exo = ExoPlayer.Builder(appCtx)
                .setTrackSelector(selector)
                .setLoadControl(loadControl)
                .build()
                .apply {
                    repeatMode = Player.REPEAT_MODE_ONE
                    playWhenReady = false
                }
            val handle = PooledReelPlayer(
                key = reelKey,
                player = exo,
                trackSelector = selector,
                isAudioOnly = true
            ).apply { inUse = true }
            audioPool.add(handle)
            return handle
        }
    }

    fun recycle(handle: PooledReelPlayer?) {
        if (handle == null) return
        synchronized(lock) {
            handle.resetForPool()
        }
    }

    /**
     * Releases all idle pooled players immediately (called when leaving Reels or on memory warning).
     */
    fun releaseIdle() {
        runOnMain {
            synchronized(lock) {
                val idleVideo = videoPool.filter { !it.inUse }
                idleVideo.forEach { it.destroy() }
                videoPool.removeAll(idleVideo)

                val idleAudio = audioPool.filter { !it.inUse }
                idleAudio.forEach { it.destroy() }
                audioPool.removeAll(idleAudio)
            }
        }
    }

    /**
     * Releases every pooled player and clears all decoders (called on screen exit / onLowMemory).
     */
    fun releaseAll() {
        runOnMain {
            synchronized(lock) {
                videoPool.forEach { it.destroy() }
                videoPool.clear()
                audioPool.forEach { it.destroy() }
                audioPool.clear()
            }
        }
    }

    @Suppress("DEPRECATION")
    fun onTrimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> releaseAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE ||
                level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> releaseIdle()
        }
    }

    fun activeVideoCount(): Int = synchronized(lock) { videoPool.size }
    fun activeAudioCount(): Int = synchronized(lock) { audioPool.size }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
