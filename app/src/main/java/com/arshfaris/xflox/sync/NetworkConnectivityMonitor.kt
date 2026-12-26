package com.arshfaris.xflox.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

/**
 * Real-time network generation tier used by Xflox Smart Streaming to automatically
 * lock 4G/slow cellular into low-MB Data Saver mode and unlock full Ultra-HD quality
 * on 5G or Wi-Fi without manual user toggles.
 */
enum class NetworkGenerationTier {
    OFFLINE,
    SLOW_CELLULAR,
    FOUR_G,
    FIVE_G,
    WIFI;

    companion object {
        /**
         * Pure classifier (unit-test friendly) combining transport flags,
         * telephony 5G NR / override info (when available via READ_BASIC_PHONE_STATE),
         * and downstream bandwidth estimate fallback.
         */
        fun fromCapabilitiesAndTelephony(
            hasInternet: Boolean,
            isWifiOrEthernet: Boolean,
            isCellular: Boolean,
            isFiveGNr: Boolean,
            isSlowRadio: Boolean,
            downstreamBandwidthKbps: Int
        ): NetworkGenerationTier = when {
            !hasInternet -> OFFLINE
            isWifiOrEthernet -> WIFI
            isCellular && isFiveGNr -> FIVE_G
            isCellular && isSlowRadio -> SLOW_CELLULAR
            isCellular && downstreamBandwidthKbps >= 50_000 -> FIVE_G
            isCellular && downstreamBandwidthKbps in 1..2_999 -> SLOW_CELLULAR
            isCellular -> FOUR_G
            else -> WIFI
        }
    }
}

/**
 * Adaptive video streaming constraints automatically derived from [NetworkGenerationTier].
 */
data class StreamingProfile(
    val tier: NetworkGenerationTier,
    val isDataSaverActive: Boolean,
    val maxVideoBitrateBps: Int,
    val maxVideoWidth: Int,
    val maxVideoHeight: Int,
    val badgeLabel: String,
    val preloadReelCount: Int
) {
    /**
     * Applies lightweight Cloudinary server-side transcoding transforms for 4G / slow cellular
     * so mobile users get smooth, clear playback with minimal data usage.
     * Leaves 5G, Wi-Fi, Firebase Storage, and non-Cloudinary URLs untouched for maximum quality.
     */
    fun optimizeStreamUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (!isDataSaverActive || trimmed.isBlank()) return trimmed
        if (!trimmed.contains("res.cloudinary.com") || !trimmed.contains("/video/upload/")) {
            return trimmed
        }
        val transform = when (tier) {
            NetworkGenerationTier.SLOW_CELLULAR -> "f_auto,q_auto:eco,w_360"
            NetworkGenerationTier.FOUR_G -> "f_auto,q_auto:eco,w_540"
            else -> return trimmed
        }
        // Avoid double-injecting if already transformed
        val marker = "/video/upload/"
        val afterMarker = trimmed.substringAfter(marker)
        if (afterMarker.startsWith("f_auto") || afterMarker.startsWith("q_auto")) {
            return trimmed
        }
        return trimmed.replaceFirst(marker, "$marker$transform/")
    }

    /**
     * Applies lightweight Cloudinary image transforms on 4G / slow cellular for profile photos
     * and feed images while delivering full original resolution on 5G and Wi-Fi.
     */
    fun optimizeImageUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (!isDataSaverActive || trimmed.isBlank()) return trimmed
        if (!trimmed.contains("res.cloudinary.com") || !trimmed.contains("/image/upload/")) {
            return trimmed
        }
        val transform = when (tier) {
            NetworkGenerationTier.SLOW_CELLULAR -> "f_auto,q_auto:eco,w_480"
            NetworkGenerationTier.FOUR_G -> "f_auto,q_auto:eco,w_720"
            else -> return trimmed
        }
        val marker = "/image/upload/"
        val afterMarker = trimmed.substringAfter(marker)
        if (afterMarker.startsWith("f_auto") || afterMarker.startsWith("q_auto")) {
            return trimmed
        }
        return trimmed.replaceFirst(marker, "$marker$transform/")
    }

    companion object {
        fun forTier(tier: NetworkGenerationTier): StreamingProfile = when (tier) {
            NetworkGenerationTier.FIVE_G -> StreamingProfile(
                tier = tier,
                isDataSaverActive = false,
                maxVideoBitrateBps = Int.MAX_VALUE,
                maxVideoWidth = Int.MAX_VALUE,
                maxVideoHeight = Int.MAX_VALUE,
                badgeLabel = "5G • MAX HD",
                preloadReelCount = 2
            )
            NetworkGenerationTier.WIFI -> StreamingProfile(
                tier = tier,
                isDataSaverActive = false,
                maxVideoBitrateBps = Int.MAX_VALUE,
                maxVideoWidth = Int.MAX_VALUE,
                maxVideoHeight = Int.MAX_VALUE,
                badgeLabel = "Wi-Fi • MAX HD",
                preloadReelCount = 2
            )
            NetworkGenerationTier.FOUR_G -> StreamingProfile(
                tier = tier,
                isDataSaverActive = true,
                maxVideoBitrateBps = 850_000,
                maxVideoWidth = 540,
                maxVideoHeight = 960,
                badgeLabel = "4G • DATA SAVER",
                preloadReelCount = 1
            )
            NetworkGenerationTier.SLOW_CELLULAR -> StreamingProfile(
                tier = tier,
                isDataSaverActive = true,
                maxVideoBitrateBps = 450_000,
                maxVideoWidth = 360,
                maxVideoHeight = 640,
                badgeLabel = "3G • ECO",
                preloadReelCount = 1
            )
            NetworkGenerationTier.OFFLINE -> StreamingProfile(
                tier = tier,
                isDataSaverActive = true,
                maxVideoBitrateBps = 450_000,
                maxVideoWidth = 360,
                maxVideoHeight = 640,
                badgeLabel = "OFFLINE",
                preloadReelCount = 1
            )
        }
    }
}

/**
 * Monitors real-time internet reachability and cellular generation (4G vs. 5G vs. Wi-Fi)
 * using ConnectivityManager.NetworkCallback + TelephonyCallback.DisplayInfoListener (API 31+,
 * powered by the normal READ_BASIC_PHONE_STATE permission on API 33+ with bandwidth fallback).
 */
class NetworkConnectivityMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val telephonyManager =
        appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    @Volatile
    private var lastDisplayInfoFiveG: Boolean = false

    @Volatile
    private var lastDisplayInfoSlow: Boolean = false

    private val _isOnline = MutableStateFlow(checkCurrentConnectivity())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _networkTier = MutableStateFlow(detectCurrentTier())
    val networkTier: StateFlow<NetworkGenerationTier> = _networkTier.asStateFlow()

    private val _streamingProfile = MutableStateFlow(StreamingProfile.forTier(_networkTier.value))
    val streamingProfile: StateFlow<StreamingProfile> = _streamingProfile.asStateFlow()

    private var registered = false
    private var telephonyCallbackRef: Any? = null
    private val telephonyExecutor by lazy { Executors.newSingleThreadExecutor() }

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshState()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            refreshState(networkCapabilities)
        }

        override fun onLost(network: Network) {
            refreshState()
        }

        override fun onUnavailable() {
            _isOnline.value = false
            updateTier(NetworkGenerationTier.OFFLINE)
        }
    }

    fun start() {
        if (registered) return
        val cm = connectivityManager ?: return
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            registered = true
            registerTelephonyDisplayInfoListener()
            refreshState()
        } catch (_: Throwable) {
            // Safe fallback for restricted environments / Robolectric
            refreshState()
        }
    }

    fun stop() {
        if (!registered) return
        val cm = connectivityManager
        try {
            cm?.unregisterNetworkCallback(callback)
        } catch (_: Throwable) {
        }
        unregisterTelephonyDisplayInfoListener()
        registered = false
    }

    private fun refreshState(overrideCapabilities: NetworkCapabilities? = null) {
        val online = if (overrideCapabilities != null) {
            overrideCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (overrideCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                    overrideCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    overrideCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    overrideCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        } else {
            checkCurrentConnectivity()
        }
        _isOnline.value = online
        updateTier(detectCurrentTier(overrideCapabilities, online))
    }

    private fun updateTier(tier: NetworkGenerationTier) {
        if (_networkTier.value != tier) {
            _networkTier.value = tier
            _streamingProfile.value = StreamingProfile.forTier(tier)
        }
    }

    private fun checkCurrentConnectivity(): Boolean {
        val cm = connectivityManager ?: return true
        return try {
            val activeNetwork = cm.activeNetwork ?: return false
            val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        } catch (_: Throwable) {
            true
        }
    }

    private fun detectCurrentTier(
        overrideCapabilities: NetworkCapabilities? = null,
        knownOnline: Boolean? = null
    ): NetworkGenerationTier {
        val cm = connectivityManager ?: return NetworkGenerationTier.WIFI
        return try {
            val capabilities = overrideCapabilities
                ?: cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
                ?: return NetworkGenerationTier.OFFLINE
            val hasInternet = knownOnline ?: (
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
                )
            val isWifiOrEth = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            val isCellular = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
            val downstreamKbps = runCatching { capabilities.linkDownstreamBandwidthKbps }.getOrDefault(0)
            NetworkGenerationTier.fromCapabilitiesAndTelephony(
                hasInternet = hasInternet,
                isWifiOrEthernet = isWifiOrEth,
                isCellular = isCellular,
                isFiveGNr = lastDisplayInfoFiveG,
                isSlowRadio = lastDisplayInfoSlow,
                downstreamBandwidthKbps = downstreamKbps
            )
        } catch (_: Throwable) {
            NetworkGenerationTier.WIFI
        }
    }

    private fun registerTelephonyDisplayInfoListener() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val tm = telephonyManager ?: return
        try {
            val listener = createDisplayInfoCallback()
            tm.registerTelephonyCallback(telephonyExecutor, listener)
            telephonyCallbackRef = listener
        } catch (_: Throwable) {
            // Permission unavailable or unsupported radio; bandwidth heuristic handles detection.
        }
    }

    private fun unregisterTelephonyDisplayInfoListener() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val tm = telephonyManager ?: return
        val ref = telephonyCallbackRef as? TelephonyCallback ?: return
        try {
            tm.unregisterTelephonyCallback(ref)
        } catch (_: Throwable) {
        } finally {
            telephonyCallbackRef = null
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun createDisplayInfoCallback(): TelephonyCallback =
        object : TelephonyCallback(), TelephonyCallback.DisplayInfoListener {
            override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                val overrideType = telephonyDisplayInfo.overrideNetworkType
                val networkType = telephonyDisplayInfo.networkType
                lastDisplayInfoFiveG =
                    overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA ||
                        overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED ||
                        networkType == TelephonyManager.NETWORK_TYPE_NR
                lastDisplayInfoSlow = networkType in SLOW_RADIO_TYPES
                refreshState()
            }
        }

    companion object {
        @Suppress("DEPRECATION")
        private val SLOW_RADIO_TYPES = setOf(
            TelephonyManager.NETWORK_TYPE_GPRS,
            TelephonyManager.NETWORK_TYPE_EDGE,
            TelephonyManager.NETWORK_TYPE_CDMA,
            TelephonyManager.NETWORK_TYPE_1xRTT,
            TelephonyManager.NETWORK_TYPE_IDEN,
            TelephonyManager.NETWORK_TYPE_UMTS,
            TelephonyManager.NETWORK_TYPE_EVDO_0,
            TelephonyManager.NETWORK_TYPE_EVDO_A,
            TelephonyManager.NETWORK_TYPE_EVDO_B,
            TelephonyManager.NETWORK_TYPE_HSDPA,
            TelephonyManager.NETWORK_TYPE_HSUPA,
            TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_HSPAP,
            TelephonyManager.NETWORK_TYPE_GSM,
            TelephonyManager.NETWORK_TYPE_TD_SCDMA
        )
    }
}
