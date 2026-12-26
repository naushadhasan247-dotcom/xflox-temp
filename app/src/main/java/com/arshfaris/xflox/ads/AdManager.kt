package com.arshfaris.xflox.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import android.view.Gravity
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.arshfaris.xflox.config.AppConfig
import com.arshfaris.xflox.model.AdNetworkType
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.startapp.sdk.ads.banner.Banner
import com.startapp.sdk.adsbase.Ad
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import com.startapp.sdk.adsbase.adlisteners.AdEventListener
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize

object AdManager {
    private const val TAG = "AdManager"

    @Volatile
    private var admobInitialized = false

    @Volatile
    private var unityInitialized = false

    @Volatile
    private var startioInitialized = false

    private val ADMOB_META_ID_REGEX = Regex("^ca-app-pub-\\d{16}~\\d{10}$")
    private val STARTIO_META_ID_REGEX = Regex("^\\d{8,12}$")

    private fun readManifestMetaData(context: Context, key: String): String = try {
        val appInfo = context.applicationContext.packageManager.getApplicationInfo(
            context.applicationContext.packageName,
            android.content.pm.PackageManager.GET_META_DATA
        )
        appInfo.metaData?.getString(key)?.trim().orEmpty()
    } catch (_: Throwable) {
        ""
    }

    fun ensureAdMobInitialized(context: Context) {
        if (!AppConfig.isAdMobConfigured() || admobInitialized) return
        val manifestAppId = readManifestMetaData(context, "com.google.android.gms.ads.APPLICATION_ID")
        if (!ADMOB_META_ID_REGEX.matches(manifestAppId)) {
            Log.w(TAG, "AdMob manifest APPLICATION_ID invalid or missing; skipping init safely.")
            return
        }
        admobInitialized = true
        try {
            MobileAds.initialize(context.applicationContext) {
                Log.d(TAG, "AdMob initialized")
            }
        } catch (e: Throwable) {
            admobInitialized = false
            Log.w(TAG, "AdMob init notice: ${e.message}")
        }
    }

    fun ensureUnityInitialized(context: Context) {
        if (!AppConfig.isUnityAdsConfigured() || unityInitialized) return
        unityInitialized = true
        try {
            UnityAds.initialize(
                context.applicationContext,
                AppConfig.UNITY_GAME_ID,
                AppConfig.UNITY_TEST_MODE,
                object : IUnityAdsInitializationListener {
                    override fun onInitializationComplete() {
                        Log.d(TAG, "Unity Ads initialized")
                    }

                    override fun onInitializationFailed(
                        error: UnityAds.UnityAdsInitializationError?,
                        message: String?
                    ) {
                        Log.w(TAG, "Unity Ads init failed: $message")
                    }
                }
            )
        } catch (e: Throwable) {
            unityInitialized = false
            Log.w(TAG, "Unity init notice: ${e.message}")
        }
    }

    fun ensureStartIoInitialized(context: Context) {
        if (!AppConfig.isStartIoConfigured() || startioInitialized) return
        val effectiveId = AppConfig.STARTIO_APP_ID.trim()
        if (!STARTIO_META_ID_REGEX.matches(effectiveId)) return
        val manifestStartIoId = readManifestMetaData(context, "com.startapp.sdk.APPLICATION_ID")
        if (manifestStartIoId.isNotBlank() && !STARTIO_META_ID_REGEX.matches(manifestStartIoId)) {
            Log.w(TAG, "Start.io manifest APPLICATION_ID invalid; skipping init safely.")
            return
        }
        startioInitialized = true
        try {
            StartAppSDK.setTestAdsEnabled(AppConfig.STARTIO_TEST_ADS)
            StartAppSDK.initParams(context.applicationContext, effectiveId)
                .init()
            Log.d(TAG, "Start.io initialized")
        } catch (e: Throwable) {
            startioInitialized = false
            Log.w(TAG, "Start.io init notice: ${e.message}")
        }
    }

    fun warmUpAllSafely(context: Context) {
        val appContext = context.applicationContext
        try {
            ensureAdMobInitialized(appContext)
        } catch (_: Throwable) {
        }
        try {
            ensureUnityInitialized(appContext)
        } catch (_: Throwable) {
        }
        try {
            ensureStartIoInitialized(appContext)
        } catch (_: Throwable) {
        }
    }

    fun showInterstitial(
        activity: Activity,
        network: AdNetworkType,
        onStatus: (String) -> Unit
    ) {
        if (!AppConfig.isAdsConfiguredFor(network)) {
            onStatus("Unavailable right now")
            return
        }
        when (network) {
            AdNetworkType.ADMOB -> {
                ensureAdMobInitialized(activity)
                onStatus("Loading...")
                try {
                    InterstitialAd.load(
                        activity,
                        AppConfig.ADMOB_INTERSTITIAL_ID,
                        AdRequest.Builder().build(),
                        object : InterstitialAdLoadCallback() {
                            override fun onAdLoaded(ad: InterstitialAd) {
                                ad.show(activity)
                                onStatus("Ad displayed")
                            }

                            override fun onAdFailedToLoad(error: LoadAdError) {
                                Log.w(TAG, "Ad load failed: ${error.message}")
                                onStatus("Unavailable right now")
                            }
                        }
                    )
                } catch (e: Throwable) {
                    Log.w(TAG, "Interstitial notice: ${e.message}")
                    onStatus("Unavailable right now")
                }
            }

            AdNetworkType.UNITY -> {
                ensureUnityInitialized(activity)
                onStatus("Loading...")
                try {
                    UnityAds.load(
                        AppConfig.UNITY_INTERSTITIAL_PLACEMENT,
                        object : IUnityAdsLoadListener {
                            override fun onUnityAdsAdLoaded(placementId: String) {
                                try {
                                    UnityAds.show(
                                        activity,
                                        placementId,
                                        UnityAdsShowOptions(),
                                        object : IUnityAdsShowListener {
                                            override fun onUnityAdsShowFailure(
                                                placementId: String,
                                                error: UnityAds.UnityAdsShowError,
                                                message: String
                                            ) {
                                                Log.w(TAG, "Show error: $message")
                                                onStatus("Unavailable right now")
                                            }

                                            override fun onUnityAdsShowStart(placementId: String) {
                                                onStatus("Ad started")
                                            }

                                            override fun onUnityAdsShowClick(placementId: String) {}
                                            override fun onUnityAdsShowComplete(
                                                placementId: String,
                                                state: UnityAds.UnityAdsShowCompletionState
                                            ) {
                                                onStatus("Completed")
                                            }
                                        }
                                    )
                                } catch (e: Throwable) {
                                    Log.w(TAG, "Unity show error: ${e.message}")
                                    onStatus("Unavailable right now")
                                }
                            }

                            override fun onUnityAdsFailedToLoad(
                                placementId: String,
                                error: UnityAds.UnityAdsLoadError,
                                message: String
                            ) {
                                Log.w(TAG, "Interstitial load failed: $message")
                                onStatus("Unavailable right now")
                            }
                        }
                    )
                } catch (e: Throwable) {
                    Log.w(TAG, "Unity interstitial notice: ${e.message}")
                    onStatus("Unavailable right now")
                }
            }

            AdNetworkType.STARTIO -> {
                ensureStartIoInitialized(activity)
                onStatus("Loading...")
                try {
                    val startAppAd = StartAppAd(activity)
                    startAppAd.loadAd(object : AdEventListener {
                        override fun onReceiveAd(ad: Ad) {
                            try {
                                startAppAd.showAd()
                                onStatus("Ad displayed")
                            } catch (e: Throwable) {
                                Log.w(TAG, "Start.io show notice: ${e.message}")
                                onStatus("Unavailable right now")
                            }
                        }

                        override fun onFailedToReceiveAd(ad: Ad?) {
                            Log.w(TAG, "Interstitial unavailable: ${ad?.errorMessage}")
                            onStatus("Unavailable right now")
                        }
                    })
                } catch (e: Throwable) {
                    Log.w(TAG, "Start.io interstitial notice: ${e.message}")
                    onStatus("Unavailable right now")
                }
            }
        }
    }

    fun showFirstConfiguredRewarded(
        activity: Activity,
        onReward: (String) -> Unit,
        onStatus: (String) -> Unit
    ) {
        val preferredOrder = listOf(AdNetworkType.ADMOB, AdNetworkType.UNITY, AdNetworkType.STARTIO)
        val available = preferredOrder.firstOrNull { network ->
            when (network) {
                AdNetworkType.ADMOB -> AppConfig.isAdMobRewardedConfigured() || AppConfig.isAdMobConfigured()
                else -> AppConfig.isAdsConfiguredFor(network)
            }
        }
        if (available == null) {
            onStatus("No rewarded ad network configured yet. Set AdMob, Unity, or Start.io IDs in Secrets.")
            return
        }
        showRewarded(
            activity = activity,
            network = available,
            onReward = onReward,
            onStatus = onStatus
        )
    }

    fun showRewarded(
        activity: Activity,
        network: AdNetworkType,
        onReward: (String) -> Unit,
        onStatus: (String) -> Unit
    ) {
        val networkReady = when (network) {
            AdNetworkType.ADMOB -> AppConfig.isAdMobRewardedConfigured() || AppConfig.isAdMobConfigured()
            else -> AppConfig.isAdsConfiguredFor(network)
        }
        if (!networkReady) {
            onStatus("AdMob Rewarded ad is unavailable right now")
            return
        }
        when (network) {
            AdNetworkType.ADMOB -> {
                ensureAdMobInitialized(activity)
                onStatus("Loading AdMob Rewarded Ad...")
                try {
                    val unitId = AppConfig.ADMOB_REWARDED_ID
                    if (!Regex("^ca-app-pub-\\d{16}/\\d{10}$").matches(unitId)) {
                        onStatus("Rewarded Ad unit is not configured")
                        return
                    }
                    RewardedAd.load(
                        activity,
                        unitId,
                        AdRequest.Builder().build(),
                        object : RewardedAdLoadCallback() {
                            override fun onAdLoaded(ad: RewardedAd) {
                                ad.show(activity) { rewardItem ->
                                    onReward("Earned ${rewardItem.amount} ${rewardItem.type}")
                                }
                            }

                            override fun onAdFailedToLoad(error: LoadAdError) {
                                Log.w(TAG, "Rewarded failed: ${error.message}")
                                onStatus("Unavailable right now")
                            }
                        }
                    )
                } catch (e: Throwable) {
                    Log.w(TAG, "Rewarded notice: ${e.message}")
                    onStatus("Unavailable right now")
                }
            }

            AdNetworkType.UNITY -> {
                ensureUnityInitialized(activity)
                onStatus("Loading...")
                try {
                    UnityAds.load(
                        AppConfig.UNITY_REWARDED_PLACEMENT,
                        object : IUnityAdsLoadListener {
                            override fun onUnityAdsAdLoaded(placementId: String) {
                                try {
                                    UnityAds.show(
                                        activity,
                                        placementId,
                                        UnityAdsShowOptions(),
                                        object : IUnityAdsShowListener {
                                            override fun onUnityAdsShowFailure(
                                                placementId: String,
                                                error: UnityAds.UnityAdsShowError,
                                                message: String
                                            ) {
                                                Log.w(TAG, "Rewarded error: $message")
                                                onStatus("Unavailable right now")
                                            }

                                            override fun onUnityAdsShowStart(placementId: String) {}
                                            override fun onUnityAdsShowClick(placementId: String) {}
                                            override fun onUnityAdsShowComplete(
                                                placementId: String,
                                                state: UnityAds.UnityAdsShowCompletionState
                                            ) {
                                                if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) {
                                                    onReward("Reward unlocked")
                                                } else {
                                                    onStatus("Video skipped")
                                                }
                                            }
                                        }
                                    )
                                } catch (e: Throwable) {
                                    Log.w(TAG, "Unity rewarded show notice: ${e.message}")
                                    onStatus("Unavailable right now")
                                }
                            }

                            override fun onUnityAdsFailedToLoad(
                                placementId: String,
                                error: UnityAds.UnityAdsLoadError,
                                message: String
                            ) {
                                Log.w(TAG, "Rewarded load failed: $message")
                                onStatus("Unavailable right now")
                            }
                        }
                    )
                } catch (e: Throwable) {
                    Log.w(TAG, "Unity rewarded notice: ${e.message}")
                    onStatus("Unavailable right now")
                }
            }

            AdNetworkType.STARTIO -> {
                ensureStartIoInitialized(activity)
                onStatus("Loading...")
                try {
                    val rewardedAd = StartAppAd(activity)
                    rewardedAd.loadAd(StartAppAd.AdMode.REWARDED_VIDEO, object : AdEventListener {
                        override fun onReceiveAd(ad: Ad) {
                            try {
                                rewardedAd.setVideoListener {
                                    onReward("Reward unlocked")
                                }
                                rewardedAd.showAd()
                            } catch (e: Throwable) {
                                Log.w(TAG, "Start.io rewarded show notice: ${e.message}")
                                onStatus("Unavailable right now")
                            }
                        }

                        override fun onFailedToReceiveAd(ad: Ad?) {
                            Log.w(TAG, "Rewarded unavailable: ${ad?.errorMessage}")
                            onStatus("Unavailable right now")
                        }
                    })
                } catch (e: Throwable) {
                    Log.w(TAG, "Start.io rewarded notice: ${e.message}")
                    onStatus("Unavailable right now")
                }
            }
        }
    }
}

@Composable
fun MultiNetworkBannerAd(
    network: AdNetworkType,
    modifier: Modifier = Modifier,
    onAdLoaded: (Boolean) -> Unit = {}
) {
    if (!AppConfig.isAdsConfiguredFor(network)) return
    val context = LocalContext.current
    var unityBanner by remember(network) { mutableStateOf<BannerView?>(null) }
    var adMobBanner by remember(network) { mutableStateOf<AdView?>(null) }

    DisposableEffect(network) {
        onAdLoaded(false)
        onDispose {
            try {
                adMobBanner?.pause()
                adMobBanner?.destroy()
            } catch (_: Throwable) {
            }
            adMobBanner = null

            try {
                unityBanner?.destroy()
            } catch (_: Throwable) {
            }
            unityBanner = null
        }
    }

    when (network) {
        AdNetworkType.ADMOB -> {
            AndroidView(
                modifier = modifier
                    .fillMaxWidth()
                    .height(54.dp),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        try {
                            AdManager.ensureAdMobInitialized(ctx)
                            val adView = AdView(ctx).apply {
                                setAdSize(AdSize.BANNER)
                                adUnitId = AppConfig.ADMOB_BANNER_ID
                                adListener = object : AdListener() {
                                    override fun onAdLoaded() {
                                        onAdLoaded(true)
                                    }

                                    override fun onAdFailedToLoad(error: LoadAdError) {
                                        Log.d("AdManager", "Banner unavailable: ${error.code}")
                                        onAdLoaded(false)
                                    }
                                }
                                loadAd(AdRequest.Builder().build())
                            }
                            adMobBanner = adView
                            addView(
                                adView,
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.WRAP_CONTENT,
                                    Gravity.CENTER
                                )
                            )
                        } catch (e: Throwable) {
                            Log.w("AdManager", "Banner setup notice: ${e.message}")
                            onAdLoaded(false)
                        }
                    }
                },
                onRelease = { container ->
                    try {
                        for (i in 0 until container.childCount) {
                            val child = container.getChildAt(i)
                            if (child is AdView) {
                                child.pause()
                                child.destroy()
                            }
                        }
                        container.removeAllViews()
                    } catch (_: Throwable) {
                    }
                    adMobBanner = null
                }
            )
        }

        AdNetworkType.UNITY -> {
            val activity = context as? Activity
            AndroidView(
                modifier = modifier
                    .fillMaxWidth()
                    .height(54.dp),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        try {
                            AdManager.ensureUnityInitialized(ctx)
                            if (activity != null) {
                                val banner = BannerView(
                                    activity,
                                    AppConfig.UNITY_BANNER_PLACEMENT,
                                    UnityBannerSize(320, 50)
                                ).apply {
                                    listener = object : BannerView.IListener {
                                        override fun onBannerLoaded(bannerAdView: BannerView?) {
                                            onAdLoaded(true)
                                        }
                                        override fun onBannerClick(bannerAdView: BannerView?) {}
                                        override fun onBannerFailedToLoad(
                                            bannerAdView: BannerView?,
                                            errorInfo: BannerErrorInfo?
                                        ) {
                                            Log.w("AdManager", "Unity banner: ${errorInfo?.errorMessage}")
                                            onAdLoaded(false)
                                        }

                                        override fun onBannerLeftApplication(bannerView: BannerView?) {}
                                        override fun onBannerShown(bannerAdView: BannerView?) {
                                            onAdLoaded(true)
                                        }
                                    }
                                    load()
                                }
                                unityBanner = banner
                                addView(
                                    banner,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.WRAP_CONTENT,
                                        FrameLayout.LayoutParams.WRAP_CONTENT,
                                        Gravity.CENTER
                                    )
                                )
                            } else {
                                onAdLoaded(false)
                            }
                        } catch (e: Throwable) {
                            Log.w("AdManager", "Unity banner setup notice: ${e.message}")
                            onAdLoaded(false)
                        }
                    }
                },
                onRelease = { container ->
                    try {
                        unityBanner?.destroy()
                        container.removeAllViews()
                    } catch (_: Throwable) {
                    }
                    unityBanner = null
                }
            )
        }

        AdNetworkType.STARTIO -> {
            AndroidView(
                modifier = modifier
                    .fillMaxWidth()
                    .height(54.dp),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        try {
                            AdManager.ensureStartIoInitialized(ctx)
                            val banner = Banner(ctx, object : com.startapp.sdk.ads.banner.BannerListener {
                                override fun onReceiveAd(banner: android.view.View?) {
                                    onAdLoaded(true)
                                }

                                override fun onFailedToReceiveAd(banner: android.view.View?) {
                                    onAdLoaded(false)
                                }

                                override fun onImpression(banner: android.view.View?) {}
                                override fun onClick(banner: android.view.View?) {}
                            })
                            addView(
                                banner,
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.WRAP_CONTENT,
                                    FrameLayout.LayoutParams.WRAP_CONTENT,
                                    Gravity.CENTER
                                )
                            )
                        } catch (e: Throwable) {
                            Log.w("AdManager", "Start.io banner setup notice: ${e.message}")
                            onAdLoaded(false)
                        }
                    }
                },
                onRelease = { container ->
                    try {
                        container.removeAllViews()
                    } catch (_: Throwable) {
                    }
                }
            )
        }
    }
}
