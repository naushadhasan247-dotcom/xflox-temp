package com.arshfaris.xflox.media

import android.app.ActivityManager
import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import com.arshfaris.xflox.sync.NetworkGenerationTier

/**
 * Classifies the host device's RAM/performance tier so video buffers, preloading,
 * image caches, and animated canvas layers stay smooth from low-RAM budget phones
 * up to flagship devices.
 */
enum class DevicePerformanceTier {
    LOW_BUDGET,
    BALANCED,
    FLAGSHIP
}

data class DevicePerformanceProfile(
    val tier: DevicePerformanceTier,
    val isLowRamDevice: Boolean,
    val memoryClassMb: Int
)

object DevicePerformanceOptimizer {

    fun classify(isLowRamDevice: Boolean, memoryClassMb: Int): DevicePerformanceTier = when {
        isLowRamDevice || memoryClassMb <= 128 -> DevicePerformanceTier.LOW_BUDGET
        memoryClassMb >= 384 -> DevicePerformanceTier.FLAGSHIP
        else -> DevicePerformanceTier.BALANCED
    }

    fun profile(context: Context): DevicePerformanceProfile {
        val am = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = runCatching { am?.isLowRamDevice ?: false }.getOrDefault(false)
        val memClass = runCatching { am?.memoryClass ?: 192 }.getOrDefault(192)
        return DevicePerformanceProfile(
            tier = classify(isLowRam, memClass),
            isLowRamDevice = isLowRam,
            memoryClassMb = memClass
        )
    }

    fun isLowRamOrBudget(context: Context): Boolean =
        profile(context).tier == DevicePerformanceTier.LOW_BUDGET

    /**
     * Number of reels allowed to preload ahead of the active page.
     * Kept tight on budget devices or metered 4G/slow networks to prevent OOM and frame drops.
     */
    fun maxPreloadReels(
        deviceTier: DevicePerformanceTier,
        networkTier: NetworkGenerationTier
    ): Int = when {
        deviceTier == DevicePerformanceTier.LOW_BUDGET -> 1
        networkTier == NetworkGenerationTier.OFFLINE -> 1
        networkTier == NetworkGenerationTier.SLOW_CELLULAR -> 1
        networkTier == NetworkGenerationTier.FOUR_G -> 1
        else -> 2
    }

    /**
     * Builds a memory- and bandwidth-aware Media3 [DefaultLoadControl].
     * Low-RAM or 4G/slow connections use tighter forward buffers and zero back-buffer;
     * 5G/Wi-Fi on balanced/flagship devices buffer deeper for zero-stall Ultra-HD scrolling.
     */
    @OptIn(UnstableApi::class)
    fun buildLoadControl(
        deviceTier: DevicePerformanceTier,
        networkTier: NetworkGenerationTier
    ): DefaultLoadControl {
        val constrain = deviceTier == DevicePerformanceTier.LOW_BUDGET ||
            networkTier == NetworkGenerationTier.FOUR_G ||
            networkTier == NetworkGenerationTier.SLOW_CELLULAR ||
            networkTier == NetworkGenerationTier.OFFLINE

        return if (constrain) {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 1_500,
                    /* maxBufferMs = */ 6_000,
                    /* bufferForPlaybackMs = */ 500,
                    /* bufferForPlaybackAfterRebufferMs = */ 1_200
                )
                .setBackBuffer(0, false)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        } else {
            val maxBufferMs = if (deviceTier == DevicePerformanceTier.FLAGSHIP) 15_000 else 10_000
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 2_500,
                    /* maxBufferMs = */ maxBufferMs,
                    /* bufferForPlaybackMs = */ 450,
                    /* bufferForPlaybackAfterRebufferMs = */ 1_000
                )
                .setBackBuffer(1_500, false)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        }
    }

    fun coilMemoryCachePercent(deviceTier: DevicePerformanceTier): Double = when (deviceTier) {
        DevicePerformanceTier.LOW_BUDGET -> 0.16
        DevicePerformanceTier.BALANCED -> 0.22
        DevicePerformanceTier.FLAGSHIP -> 0.25
    }

    fun coilDiskCacheBytes(deviceTier: DevicePerformanceTier): Long = when (deviceTier) {
        DevicePerformanceTier.LOW_BUDGET -> 64L * 1024L * 1024L
        DevicePerformanceTier.BALANCED -> 128L * 1024L * 1024L
        DevicePerformanceTier.FLAGSHIP -> 192L * 1024L * 1024L
    }

    /**
     * Creates a memory-bounded ExoPlayer tuned to the current device RAM tier
     * and network tier, with cross-protocol redirect support and generous HTTP
     * timeouts so cloud videos (Cloudinary / Supabase / Firebase) play reliably
     * on all Android versions and networks.
     */
    @OptIn(UnstableApi::class)
    fun buildExoPlayer(
        context: Context,
        networkTier: NetworkGenerationTier = NetworkGenerationTier.FOUR_G
    ): androidx.media3.exoplayer.ExoPlayer {
        val appContext = context.applicationContext
        val deviceProfile = profile(appContext)
        val loadControl = buildLoadControl(deviceProfile.tier, networkTier)
        val httpFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(35_000)
            .setUserAgent("XFlox-Android")
        val dataSourceFactory = androidx.media3.datasource.DefaultDataSource.Factory(appContext, httpFactory)
        val mediaSourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(dataSourceFactory)
        return androidx.media3.exoplayer.ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
    }
}
