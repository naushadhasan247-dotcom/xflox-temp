package com.arshfaris.xflox

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.arshfaris.xflox.model.AppLocalization
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.arshfaris.xflox.ads.AdManager
import com.arshfaris.xflox.ai.XaiSupportService
import com.arshfaris.xflox.config.AppConfig
import com.arshfaris.xflox.config.configureAppCheck
import com.arshfaris.xflox.data.AuthHelper
import com.arshfaris.xflox.data.SupabaseAuthService
import com.arshfaris.xflox.data.SupabaseAuthStateEvent
import com.arshfaris.xflox.data.SupabaseClient
import com.arshfaris.xflox.data.SupabaseSession
import com.arshfaris.xflox.data.SupabaseSessionStore
import com.arshfaris.xflox.data.SupabaseStorageService
import com.arshfaris.xflox.data.UserPreferencesStore
import com.arshfaris.xflox.data.XfloxRepository
import com.arshfaris.xflox.data.authStateFlow
import com.arshfaris.xflox.data.isVerifiedXfloxUser
import com.arshfaris.xflox.model.AppUpdateConfig
import com.arshfaris.xflox.model.CallSession
import com.arshfaris.xflox.model.CaptureDestination
import com.arshfaris.xflox.model.ContactEdgeColorPreset
import com.arshfaris.xflox.notifications.BeatAudioReactiveEngine
import com.arshfaris.xflox.notifications.FlashAlertManager
import com.arshfaris.xflox.notifications.NotificationHelper
import com.arshfaris.xflox.rtc.AgoraCallManager
import com.arshfaris.xflox.security.ChatVaultStore
import com.arshfaris.xflox.sync.NetworkConnectivityMonitor
import com.arshfaris.xflox.sync.OfflineSyncQueue
import com.arshfaris.xflox.ui.components.CosmicBackdrop
import com.arshfaris.xflox.ui.components.CurvedRotatingDock
import com.arshfaris.xflox.ui.components.DockTab
import com.arshfaris.xflox.ui.components.EdgeLightingMode
import com.arshfaris.xflox.ui.components.SmartEdgeLightingOverlay
import com.arshfaris.xflox.ui.screens.AdminControlCenterDialog
import com.arshfaris.xflox.ui.screens.AgoraCallOverlay
import com.arshfaris.xflox.ui.screens.AuthScreen
import com.arshfaris.xflox.ui.screens.ChatListScreen
import com.arshfaris.xflox.ui.screens.ChatScreen
import com.arshfaris.xflox.ui.screens.CreateScreen
import com.arshfaris.xflox.ui.screens.FaceVerificationScreen
import com.arshfaris.xflox.ui.screens.ForceUpdateGateScreen
import com.arshfaris.xflox.ui.screens.HomeScreen
import com.arshfaris.xflox.ui.screens.InAppUpdateManagerHelper
import com.arshfaris.xflox.ui.screens.IncomingCallFullScreenOverlay
import com.arshfaris.xflox.ui.screens.LiveRoomStageOverlay
import com.arshfaris.xflox.ui.screens.ProfileSettingsScreen
import com.arshfaris.xflox.ui.screens.ReelsScreen
import com.arshfaris.xflox.ui.screens.SuspendedAccountScreen
import com.arshfaris.xflox.ui.screens.XfloxSplashScreen
import com.arshfaris.xflox.ui.theme.XfloxTheme
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel
import com.arshfaris.xflox.update.AutoUpdateManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val latestNotificationIntent = MutableStateFlow<Intent?>(null)
    private val _isInPipMode = MutableStateFlow(false)
    private var canAutoEnterPipForReels: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        try {
            CrashActivity.installGlobalHandler(this)
        } catch (_: Throwable) {
        }
        super.onCreate(savedInstanceState)
        // Mandatory App Check initialization BEFORE setContent or any Firebase AI Logic calls
        try {
            configureAppCheck(this, intent)
        } catch (_: Throwable) {
        }
        enableLockScreenWakeSupport()
        latestNotificationIntent.value = intent

        try {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            )
        } catch (_: Throwable) {
        }
        setContent {
            val prefsStore = remember(applicationContext) { UserPreferencesStore(applicationContext) }
            val userPrefs by prefsStore.preferences.collectAsStateWithLifecycle(
                initialValue = com.arshfaris.xflox.model.UserAppPreferences()
            )
            val batteryStatus = com.arshfaris.xflox.security.rememberDeviceBatteryStatus()
            val smartPowerSaveActive = com.arshfaris.xflox.security.DeviceBatteryStatus.shouldActivateSmartPowerSave(
                featureEnabled = userPrefs.smartBatterySaverEnabled,
                levelPercent = batteryStatus.levelPercent,
                isCharging = batteryStatus.isCharging
            )
            androidx.compose.runtime.CompositionLocalProvider(
                com.arshfaris.xflox.security.LocalDeviceBatteryStatus provides batteryStatus,
                com.arshfaris.xflox.security.LocalSmartPowerSaveActive provides smartPowerSaveActive
            ) {
                XfloxTheme(
                    appThemeId = userPrefs.appThemeId,
                    customWallpaperPath = userPrefs.customWallpaperPath,
                    wallpaperDimAlpha = userPrefs.wallpaperDimAlpha,
                    wallpaperBlurDp = userPrefs.wallpaperBlurDp
                ) {
                    val pendingIntent by latestNotificationIntent.collectAsStateWithLifecycle()
                    val isInPipMode by _isInPipMode.collectAsStateWithLifecycle()
                    XfloxAppRoot(
                        pendingNotificationIntent = pendingIntent,
                        onConsumeNotificationIntent = { latestNotificationIntent.value = null },
                        isInPipMode = isInPipMode,
                        onReelsPipEligibilityChanged = { eligible ->
                            canAutoEnterPipForReels = eligible
                        }
                    )
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (canAutoEnterPipForReels && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(9, 16))
                    .build()
                enterPictureInPictureMode(params)
            } catch (_: Throwable) {
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        _isInPipMode.value = isInPictureInPictureMode
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        enableLockScreenWakeSupport()
        latestNotificationIntent.value = intent
    }

    private fun enableLockScreenWakeSupport() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                window.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
        } catch (_: Throwable) {
        }
    }
}

@Composable
fun XfloxAppRoot(
    pendingNotificationIntent: Intent? = null,
    onConsumeNotificationIntent: () -> Unit = {},
    isInPipMode: Boolean = false,
    onReelsPipEligibilityChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        try {
            CredentialManager.create(context)
        } catch (_: Throwable) {
            null
        }
    }

    val rootRepo = remember(context) {
        try {
            XfloxRepository(context.applicationContext)
        } catch (_: Throwable) {
            null
        }
    }
    var recheckTick by remember { mutableIntStateOf(0) }
    val remoteUpdateConfig by remember(rootRepo, recheckTick) {
        rootRepo?.observeAppUpdateConfig()?.catch { emit(AppUpdateConfig()) }
            ?: kotlinx.coroutines.flow.flowOf(AppUpdateConfig())
    }.collectAsStateWithLifecycle(initialValue = AppUpdateConfig())

    var playUpdatePending by remember { mutableStateOf(false) }
    var isCheckingPlayUpdate by remember { mutableStateOf(false) }
    var resolvedUpdateConfig by remember { mutableStateOf<AppUpdateConfig?>(null) }

    val playUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != android.app.Activity.RESULT_OK) {
            playUpdatePending = true
        }
    }

    fun triggerPlayUpdateCheck() {
        isCheckingPlayUpdate = true
        try {
            InAppUpdateManagerHelper.checkAndTriggerImmediatePlayUpdate(
                context = context,
                launcher = playUpdateLauncher
            ) { hasUpdate, _ ->
                playUpdatePending = hasUpdate
                isCheckingPlayUpdate = false
            }
        } catch (_: Throwable) {
            isCheckingPlayUpdate = false
        }
    }

    LaunchedEffect(remoteUpdateConfig, recheckTick) {
        isCheckingPlayUpdate = true
        val detected = try {
            AutoUpdateManager.checkForMandatoryUpdate(
                rtdbFallback = remoteUpdateConfig,
                forceRemoteFetch = recheckTick > 0
            )
        } catch (_: Throwable) {
            null
        }
        resolvedUpdateConfig = detected
        isCheckingPlayUpdate = false
    }

    var skipInitialResumeCheck by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(600L)
        triggerPlayUpdateCheck()
        skipInitialResumeCheck = false
        kotlinx.coroutines.delay(1_200L)
        try {
            AdManager.warmUpAllSafely(context)
        } catch (_: Throwable) {
        }
        try {
            AgoraCallManager.warmUpSafely(context)
        } catch (_: Throwable) {
        }
        try {
            SupabaseClient.warmUpSafely()
        } catch (_: Throwable) {
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !skipInitialResumeCheck) {
                triggerPlayUpdateCheck()
                scope.launch {
                    resolvedUpdateConfig = try {
                        AutoUpdateManager.checkForMandatoryUpdate(
                            rtdbFallback = remoteUpdateConfig,
                            forceRemoteFetch = false
                        )
                    } catch (_: Throwable) {
                        resolvedUpdateConfig
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val firebaseAuth = remember {
        try {
            Firebase.auth
        } catch (_: Throwable) {
            null
        }
    }
    val currentUser by remember(firebaseAuth) {
        firebaseAuth?.authStateFlow()?.catch { emit(null) }
            ?: kotlinx.coroutines.flow.flowOf<FirebaseUser?>(null)
    }.collectAsStateWithLifecycle(
        initialValue = try {
            firebaseAuth?.currentUser
        } catch (_: Throwable) {
            null
        }
    )

    val supabaseSessionStore = remember(context) { SupabaseSessionStore(context.applicationContext) }
    val rootPrefsStore = remember(context) { UserPreferencesStore(context.applicationContext) }
    var supabaseSession by remember { mutableStateOf<SupabaseSession?>(null) }
    var pendingRecoverySession by remember { mutableStateOf<SupabaseSession?>(null) }
    var pendingFaceVerifySession by remember { mutableStateOf<SupabaseSession?>(null) }
    var isSavingFaceVerification by remember { mutableStateOf(false) }
    var externalAuthNotice by remember { mutableStateOf<String?>(null) }
    var verificationTick by remember { mutableIntStateOf(0) }

    // Intercept Supabase deep link callbacks (`xflox://auth-callback#...` and `com.arshfaris.xflox://login-callback#...`)
    LaunchedEffect(pendingNotificationIntent) {
        val data = pendingNotificationIntent?.data ?: return@LaunchedEffect
        if (SupabaseAuthService.isAuthCallbackUri(data.scheme, data.host)) {
            val rawUri = data.toString()
            onConsumeNotificationIntent()
            try {
                SupabaseAuthService().handleAuthCallbackUri(rawUri)
            } catch (_: Throwable) {
            }
        }
    }

    // Listen to global Supabase auth state events (especially PASSWORD_RECOVERY even when signed in)
    val rootAuthEvent by SupabaseAuthService.authStateEvents.collectAsStateWithLifecycle()
    LaunchedEffect(rootAuthEvent) {
        when (val event = rootAuthEvent) {
            is SupabaseAuthStateEvent.PasswordRecovery -> {
                pendingRecoverySession = event.recoverySession
                SupabaseAuthService.consumeAuthStateEvent()
            }
            is SupabaseAuthStateEvent.EmailVerified -> {
                supabaseSession = event.session
                verificationTick++
                runCatching { supabaseSessionStore.saveSession(event.session) }
                runCatching { SupabaseAuthService().syncUserProfileToSupabase(event.session) }
                SupabaseAuthService.consumeAuthStateEvent()
            }
            is SupabaseAuthStateEvent.SignedIn -> {
                supabaseSession = event.session
                verificationTick++
                runCatching { supabaseSessionStore.saveSession(event.session) }
                runCatching { SupabaseAuthService().syncUserProfileToSupabase(event.session) }
                SupabaseAuthService.consumeAuthStateEvent()
            }
            else -> Unit
        }
    }

    // Restore persisted encrypted Supabase session on cold start, refresh if near expiry, and enforce Admin ban lockout
    LaunchedEffect(Unit) {
        try {
            val restored = supabaseSessionStore.loadSession() ?: return@LaunchedEffect
            val authService = SupabaseAuthService()
            val resolved = if (restored.isExpiredOrNearExpiry() && restored.refreshToken.isNotBlank()) {
                try {
                    authService.refreshSession(restored.refreshToken).getOrElse { restored }
                } catch (_: Throwable) {
                    restored
                }
            } else {
                restored
            }
            val banned = authService.isUserBanned(
                userId = resolved.userId,
                accessToken = resolved.accessToken,
                email = resolved.email
            )
            if (banned) {
                runCatching { supabaseSessionStore.clearSession() }
                runCatching { authService.signOut(resolved.accessToken) }
                supabaseSession = null
                externalAuthNotice = SupabaseAuthService.ACCOUNT_SUSPENDED_MESSAGE
                return@LaunchedEffect
            }
            if (resolved != restored) {
                runCatching { supabaseSessionStore.saveSession(resolved) }
            }
            supabaseSession = resolved
        } catch (_: Throwable) {
        }
    }

    val verifiedFirebaseUser = remember(currentUser, verificationTick) {
        currentUser?.takeIf { it.isVerifiedXfloxUser() }
    }
    val sbSession = supabaseSession

    val activeRootUpdateConfig = resolvedUpdateConfig
        ?: remoteUpdateConfig.takeIf {
            it.requiresForceUpdate(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
        }
    val mustForceUpdate = playUpdatePending || activeRootUpdateConfig != null
    var showSplash by remember { mutableStateOf(true) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (mustForceUpdate && sbSession == null) {
            // Render Login screen underneath the non-dismissible Force Update popup
            AuthScreen(
                onGoogleAuthSuccess = { },
                onSupabaseAuthSuccess = { },
                externalRecoverySession = null
            )
            if (!showSplash) {
                ForceUpdateGateScreen(
                    config = activeRootUpdateConfig ?: remoteUpdateConfig,
                    isCheckingPlayUpdate = isCheckingPlayUpdate,
                    isAdminUser = false,
                    onCheckPlayAndInstall = { triggerPlayUpdateCheck() },
                    onRecheckRemoteConfig = { recheckTick++ },
                    renderBackdrop = false
                )
            }
        } else if (pendingFaceVerifySession != null) {
            val faceSession = pendingFaceVerifySession!!
            FaceVerificationScreen(
                userEmail = faceSession.email,
                isSavingStatus = isSavingFaceVerification,
                onVerified = { snapshotPath ->
                    isSavingFaceVerification = true
                    scope.launch {
                        runCatching {
                            rootPrefsStore.setFaceVerified(
                                verified = true,
                                snapshotPath = snapshotPath
                            )
                        }
                        val service = SupabaseAuthService()
                        val markedSession = service.markFaceVerified(faceSession)
                            .getOrElse { faceSession.copy(faceVerified = true) }
                        runCatching { supabaseSessionStore.saveSession(markedSession) }
                        runCatching {
                            service.syncUserProfileToSupabase(
                                session = markedSession,
                                faceVerified = true
                            )
                        }
                        runCatching {
                            rootRepo?.markUserFaceVerified(
                                userId = markedSession.userId,
                                verified = true
                            )
                        }
                        runCatching {
                            com.arshfaris.xflox.security.AntiHackSecurityManager(context.applicationContext)
                                .evaluateDeviceLogin(markedSession)
                        }
                        isSavingFaceVerification = false
                        pendingFaceVerifySession = null
                        supabaseSession = markedSession
                        verificationTick++
                    }
                },
                onCancel = {
                    pendingFaceVerifySession = null
                }
            )
        } else if (sbSession == null || pendingRecoverySession != null) {
            AuthScreen(
                onGoogleAuthSuccess = {
                    externalAuthNotice = null
                    verificationTick++
                },
                onSupabaseAuthSuccess = { session ->
                    externalAuthNotice = null
                    supabaseSession = session
                    pendingRecoverySession = null
                    verificationTick++
                    scope.launch {
                        runCatching { supabaseSessionStore.saveSession(session) }
                    }
                },
                onRequireFaceVerification = { verifiedOtpSession ->
                    externalAuthNotice = null
                    pendingRecoverySession = null
                    pendingFaceVerifySession = verifiedOtpSession
                },
                externalRecoverySession = pendingRecoverySession,
                onRecoveryCompleted = {
                    pendingRecoverySession = null
                },
                externalErrorMessage = externalAuthNotice,
                onConsumeExternalError = { externalAuthNotice = null }
            )
        } else {
            // Strict 3-service architecture:
            // - Supabase Auth owns user identity & sessionId (never overridden by Firebase UID).
            // - Cloudinary owns video/reels/photo uploads & 4G/5G adaptive URL delivery.
            // - Firebase Realtime Database stores reels feed metadata, likes, comments & interactions linked to Supabase User ID.
            val sessionId = sbSession.userId
            val initialDisplayName = sbSession.fullName.takeIf { it.isNotBlank() }
                ?: verifiedFirebaseUser?.displayName.orEmpty()
            val initialUsername = sbSession.username
            val initialEmail = sbSession.email.takeIf { it.isNotBlank() }
                ?: verifiedFirebaseUser?.email.orEmpty()

            key(sessionId) {
                AuthenticatedXfloxShell(
                    sessionUserId = sessionId,
                    firebaseUser = verifiedFirebaseUser,
                    initialDisplayName = initialDisplayName,
                    initialUsername = initialUsername,
                    initialEmail = initialEmail,
                    initialUpdateConfig = resolvedUpdateConfig,
                    onSignOut = {
                        val tokenToRevoke = supabaseSession?.accessToken.orEmpty()
                        supabaseSession = null
                        AuthHelper.signOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            context = context,
                            supabaseAccessToken = tokenToRevoke
                        )
                    },
                    onForceBannedLogout = { suspendedMsg ->
                        val tokenToRevoke = supabaseSession?.accessToken.orEmpty()
                        externalAuthNotice = suspendedMsg
                        supabaseSession = null
                        AuthHelper.signOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            context = context,
                            supabaseAccessToken = tokenToRevoke
                        )
                    },
                    pendingNotificationIntent = pendingNotificationIntent,
                    onConsumeNotificationIntent = onConsumeNotificationIntent,
                    isInPipMode = isInPipMode,
                    onReelsPipEligibilityChanged = onReelsPipEligibilityChanged
                )
            }
        }

        AnimatedVisibility(
            visible = showSplash,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(420))
        ) {
            XfloxSplashScreen(
                onFinished = { showSplash = false },
                durationMs = 1400L
            )
        }
    }
}

@Composable
private fun AuthenticatedXfloxShell(
    sessionUserId: String,
    firebaseUser: FirebaseUser?,
    initialDisplayName: String,
    initialUsername: String,
    initialEmail: String,
    initialUpdateConfig: AppUpdateConfig? = null,
    onSignOut: () -> Unit,
    onForceBannedLogout: (String) -> Unit,
    pendingNotificationIntent: Intent? = null,
    onConsumeNotificationIntent: () -> Unit = {},
    isInPipMode: Boolean = false,
    onReelsPipEligibilityChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    var reelsImmersiveChromeHidden by remember { mutableStateOf(false) }
    val viewModel: XfloxViewModel = viewModel(
        key = sessionUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                XfloxViewModel(
                    repository = XfloxRepository(app),
                    storageService = SupabaseStorageService(app),
                    preferencesStore = UserPreferencesStore(app),
                    chatVaultStore = ChatVaultStore(app),
                    xaiSupportService = XaiSupportService(),
                    agoraCallManager = AgoraCallManager(app),
                    currentUserId = sessionUserId,
                    firebaseUser = firebaseUser,
                    initialDisplayName = initialDisplayName,
                    initialUsername = initialUsername,
                    initialEmail = initialEmail,
                    appContext = app,
                    networkMonitor = NetworkConnectivityMonitor(app),
                    offlineSyncQueue = OfflineSyncQueue(app)
                )
            }
        }
    )

    val currentUserProfile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val isAdminUser by viewModel.isAdminUser.collectAsStateWithLifecycle()
    val appUpdateConfig by viewModel.appUpdateConfig.collectAsStateWithLifecycle()
    val bannedForceLogoutMessage by viewModel.bannedForceLogoutMessage.collectAsStateWithLifecycle()
    val shellLifecycleOwner = LocalLifecycleOwner.current
    val shellUpdateScope = rememberCoroutineScope()

    LaunchedEffect(bannedForceLogoutMessage, currentUserProfile.isSuspended, isAdminUser) {
        if (!isAdminUser && (bannedForceLogoutMessage != null || currentUserProfile.isSuspended)) {
            val notice = bannedForceLogoutMessage ?: SupabaseAuthService.ACCOUNT_SUSPENDED_MESSAGE
            viewModel.consumeBannedLogoutMessage()
            onForceBannedLogout(notice)
        }
    }

    // Bank-Grade Anti-Hack Security Shield live session & new-device approval monitor
    val securityManager = remember(context) { com.arshfaris.xflox.security.AntiHackSecurityManager(context) }
    val currentDeviceId = remember(securityManager) { securityManager.getCurrentDeviceInfo().deviceId }
    val shieldState by remember(securityManager, sessionUserId) {
        securityManager.observeSecurityShield(sessionUserId)
    }.collectAsStateWithLifecycle(initialValue = com.arshfaris.xflox.security.SecurityShieldState())
    var dismissedApprovalIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(shieldState.isAccountFrozen, shieldState.sessionRevokedAfterMs) {
        val loginAt = securityManager.getSessionLoginTimestamp(sessionUserId)
        val revokedRemotely = loginAt > 0L && shieldState.sessionRevokedAfterMs > loginAt
        if (shieldState.isAccountFrozen || revokedRemotely) {
            onForceBannedLogout(
                com.arshfaris.xflox.security.AntiHackSecurityManager.ACCOUNT_FROZEN_MESSAGE
            )
        }
    }

    val isThisTrustedDevice = shieldState.trustedDevices.any { it.deviceId == currentDeviceId }
    val incomingApproval = if (isThisTrustedDevice) {
        shieldState.pendingApprovals.firstOrNull {
            it.deviceId != currentDeviceId && it.id !in dismissedApprovalIds
        }
    } else null
    if (incomingApproval != null) {
        com.arshfaris.xflox.ui.screens.IncomingDeviceApprovalAlertDialog(
            request = incomingApproval,
            onApprove = {
                dismissedApprovalIds = dismissedApprovalIds + incomingApproval.id
                shellUpdateScope.launch {
                    securityManager.approveDeviceLogin(sessionUserId, incomingApproval)
                    viewModel.postStatusMessage("Approved login from ${incomingApproval.deviceName}")
                }
            },
            onDeny = {
                dismissedApprovalIds = dismissedApprovalIds + incomingApproval.id
                shellUpdateScope.launch {
                    securityManager.denyDeviceLogin(sessionUserId, incomingApproval)
                    viewModel.postStatusMessage("Blocked login from ${incomingApproval.deviceName}")
                }
            },
            onDismiss = {
                dismissedApprovalIds = dismissedApprovalIds + incomingApproval.id
            }
        )
    }

    var showAdminFromUpdateGate by remember { mutableStateOf(false) }
    var shellRecheckTick by remember { mutableIntStateOf(0) }
    var shellResolvedUpdate by remember { mutableStateOf(initialUpdateConfig) }
    var shellCheckingUpdate by remember { mutableStateOf(false) }

    val shellUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { }

    LaunchedEffect(initialUpdateConfig) {
        if (initialUpdateConfig != null && shellResolvedUpdate == null) {
            shellResolvedUpdate = initialUpdateConfig
        }
    }

    LaunchedEffect(appUpdateConfig, shellRecheckTick) {
        shellCheckingUpdate = true
        val detected = AutoUpdateManager.checkForMandatoryUpdate(
            rtdbFallback = appUpdateConfig,
            forceRemoteFetch = shellRecheckTick > 0
        )
        shellResolvedUpdate = detected
        shellCheckingUpdate = false
    }

    DisposableEffect(shellLifecycleOwner, appUpdateConfig) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                shellUpdateScope.launch {
                    shellResolvedUpdate = AutoUpdateManager.checkForMandatoryUpdate(
                        rtdbFallback = appUpdateConfig,
                        forceRemoteFetch = false
                    )
                }
            }
        }
        shellLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { shellLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activeShellUpdateConfig = shellResolvedUpdate
        ?: appUpdateConfig.takeIf {
            it.requiresForceUpdate(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
        }

    if (activeShellUpdateConfig != null) {
        if (showAdminFromUpdateGate && isAdminUser) {
            AdminControlCenterDialog(
                viewModel = viewModel,
                onDismiss = { showAdminFromUpdateGate = false }
            )
        } else {
            ForceUpdateGateScreen(
                config = activeShellUpdateConfig,
                isCheckingPlayUpdate = shellCheckingUpdate,
                isAdminUser = isAdminUser,
                onCheckPlayAndInstall = {
                    InAppUpdateManagerHelper.checkAndTriggerImmediatePlayUpdate(
                        context = context,
                        launcher = shellUpdateLauncher
                    )
                },
                onRecheckRemoteConfig = { shellRecheckTick++ },
                onOpenAdminPanel = { showAdminFromUpdateGate = true }
            )
        }
        return
    }

    // Immediate lockout fallback for suspended accounts if sign-out is still settling
    if (currentUserProfile.isSuspended && !isAdminUser) {
        SuspendedAccountScreen(
            viewModel = viewModel,
            onSignOut = {
                onForceBannedLogout(SupabaseAuthService.ACCOUNT_SUSPENDED_MESSAGE)
            }
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "main"
    val scope = rememberCoroutineScope()
    val mainTabs = DockTab.entries
    val mainPagerState = rememberPagerState(initialPage = 0, pageCount = { mainTabs.size })

    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val incomingCall by viewModel.incomingCall.collectAsStateWithLifecycle()
    val activeLiveRoom by viewModel.activeLiveRoom.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val appPrefs by viewModel.preferences.collectAsStateWithLifecycle()
    val chatPeers by viewModel.chatPeers.collectAsStateWithLifecycle()

    // Keep display awake while ringing or in an active call
    val hostActivity = context as? android.app.Activity
    DisposableEffect(incomingCall != null, activeCall != null) {
        val window = hostActivity?.window
        if (incomingCall != null || activeCall != null) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Request POST_NOTIFICATIONS runtime permission on Android 13+
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    var pendingAcceptCall by remember { mutableStateOf<CallSession?>(null) }
    val acceptCallPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val call = pendingAcceptCall
        pendingAcceptCall = null
        val audioOk = grants[Manifest.permission.RECORD_AUDIO] == true
        val camOk = call == null || !call.videoCall || grants[Manifest.permission.CAMERA] == true
        if (call != null && audioOk && camOk) {
            viewModel.acceptIncomingCall(call)
        } else if (call != null) {
            viewModel.declineIncomingCall(call)
            viewModel.postStatusMessage("Microphone/Camera permission required to join call")
        }
    }

    // Handle taps on incoming call or message notifications
    LaunchedEffect(pendingNotificationIntent, incomingCall) {
        val intent = pendingNotificationIntent ?: return@LaunchedEffect
        val action = intent.getStringExtra(NotificationHelper.EXTRA_CALL_ACTION)
        val openPeerUid = intent.getStringExtra(NotificationHelper.EXTRA_OPEN_CHAT_PEER_UID)
        val openProfileUid = intent.getStringExtra(NotificationHelper.EXTRA_OPEN_PROFILE_UID)
        when {
            action == NotificationHelper.ACTION_ANSWER_CALL -> {
                val ringing = incomingCall
                if (ringing != null) {
                    val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
                    if (ringing.videoCall) needed.add(Manifest.permission.CAMERA)
                    val granted = needed.all {
                        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                    }
                    if (granted) {
                        viewModel.acceptIncomingCall(ringing)
                    } else {
                        pendingAcceptCall = ringing
                        acceptCallPermissionLauncher.launch(needed.toTypedArray())
                    }
                    onConsumeNotificationIntent()
                }
            }
            !openPeerUid.isNullOrBlank() -> {
                viewModel.requestOwnerFaceReverification()
                navController.navigate("chat/$openPeerUid") { launchSingleTop = true }
                onConsumeNotificationIntent()
            }
            !openProfileUid.isNullOrBlank() -> {
                viewModel.requestOwnerFaceReverification()
                navController.navigate("chat/$openProfileUid") { launchSingleTop = true }
                onConsumeNotificationIntent()
            }
            intent.getBooleanExtra(NotificationHelper.EXTRA_FROM_NOTIFICATION, false) -> {
                viewModel.requestOwnerFaceReverification()
                onConsumeNotificationIntent()
            }
            action == NotificationHelper.ACTION_SHOW_INCOMING_CALL -> {
                onConsumeNotificationIntent()
            }
        }
    }

    fun navigateToDockTab(tab: DockTab) {
        viewModel.closeActiveChat()
        if (currentRoute != "main") {
            navController.popBackStack("main", inclusive = false)
        }
        scope.launch {
            mainPagerState.animateScrollToPage(tab.ordinal)
        }
    }

    fun openChatRoute(peerUid: String) {
        navController.navigate("chat/$peerUid") {
            launchSingleTop = true
        }
    }

    val selectedTab = if (currentRoute.startsWith("chat/")) {
        DockTab.CHAT
    } else {
        mainTabs.getOrElse(mainPagerState.currentPage) { DockTab.HOME }
    }

    val isReelsTabVisible = activeCall == null &&
        incomingCall == null &&
        activeLiveRoom == null &&
        currentRoute == "main" &&
        mainTabs.getOrElse(mainPagerState.currentPage) { DockTab.HOME } == DockTab.REELS

    LaunchedEffect(isReelsTabVisible) {
        onReelsPipEligibilityChanged(isReelsTabVisible)
        if (!isReelsTabVisible) {
            reelsImmersiveChromeHidden = false
        }
    }
    DisposableEffect(Unit) {
        onDispose { onReelsPipEligibilityChanged(false) }
    }

    val messageEdgeGlowPulse by FlashAlertManager.messageEdgeGlowPulse.collectAsStateWithLifecycle()
    val messageEdgeColorPreset by FlashAlertManager.messageEdgeGlowColorPreset.collectAsStateWithLifecycle()
    val beatEnergy by BeatAudioReactiveEngine.beatEnergy.collectAsStateWithLifecycle()
    var messageEdgeGlowActive by remember { mutableStateOf(false) }
    LaunchedEffect(messageEdgeGlowPulse) {
        if (messageEdgeGlowPulse > 0L) {
            messageEdgeGlowActive = true
            kotlinx.coroutines.delay(2_600L)
            messageEdgeGlowActive = false
        }
    }

    val isChatSurfaceVisible = activeCall == null &&
        incomingCall == null &&
        activeLiveRoom == null &&
        (currentRoute.startsWith("chat/") ||
            (currentRoute == "main" && mainTabs.getOrElse(mainPagerState.currentPage) { DockTab.HOME } == DockTab.CHAT))

    val edgeGlowActive = !isInPipMode && (
        messageEdgeGlowActive ||
            (isReelsTabVisible && appPrefs.reelsEdgeGlowEnabled) ||
            isChatSurfaceVisible
        )
    val edgeGlowMode = if (messageEdgeGlowActive) {
        EdgeLightingMode.NEW_MESSAGE_PULSE
    } else {
        EdgeLightingMode.REELS_CONTINUOUS
    }
    val customMessageEdgeColors = remember(messageEdgeGlowActive, messageEdgeColorPreset) {
        if (messageEdgeGlowActive) {
            val primary = Color(messageEdgeColorPreset.primaryArgb.toInt())
            val secondary = Color(messageEdgeColorPreset.secondaryArgb.toInt())
            listOf(primary, primary.copy(alpha = 0.92f), secondary, secondary.copy(alpha = 0.92f), primary)
        } else {
            null
        }
    }

    // Always show the curved neon bottom dock across ALL main tabs unless hidden by PiP, Zen, Pocket mode, or active Live Room
    val showCurvedDock = activeCall == null &&
        incomingCall == null &&
        activeLiveRoom == null &&
        currentRoute == "main" &&
        !isInPipMode &&
        !(isReelsTabVisible && reelsImmersiveChromeHidden)

    val isRtl = AppLocalization.isRtl(appPrefs.languageLabel)
    CompositionLocalProvider(
        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        com.arshfaris.xflox.model.LocalAppLanguage provides appPrefs.languageLabel
    ) {
        CosmicBackdrop {
            com.arshfaris.xflox.ui.components.TypingBubbleOverlayHost {
            Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = "main",
                modifier = Modifier.fillMaxSize()
            ) {
                composable("main") {
                    HorizontalPager(
                        state = mainPagerState,
                        beyondViewportPageCount = 0,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (mainTabs[page]) {
                            DockTab.HOME -> {
                                HomeScreen(
                                    viewModel = viewModel,
                                    onOpenChat = { peerUid -> openChatRoute(peerUid) },
                                    onOpenChatTab = { navigateToDockTab(DockTab.CHAT) },
                                    onOpenReels = { navigateToDockTab(DockTab.REELS) },
                                    onOpenProfile = { navigateToDockTab(DockTab.PROFILE) },
                                    onOpenCreate = { navigateToDockTab(DockTab.CREATE) }
                                )
                            }
                            DockTab.REELS -> {
                                ReelsScreen(
                                    viewModel = viewModel,
                                    onBackHome = { navigateToDockTab(DockTab.HOME) },
                                    onOpenCreate = { navigateToDockTab(DockTab.CREATE) },
                                    onOpenProfile = { navigateToDockTab(DockTab.PROFILE) },
                                    onOpenChat = { peerUid -> openChatRoute(peerUid) },
                                    isInPipMode = isInPipMode,
                                    onImmersiveChromeHiddenChanged = { hidden ->
                                        reelsImmersiveChromeHidden = hidden
                                    }
                                )
                            }
                            DockTab.CREATE -> {
                                CreateScreen(
                                    viewModel = viewModel,
                                    onPublished = { dest ->
                                        when (dest) {
                                            CaptureDestination.REELS -> navigateToDockTab(DockTab.REELS)
                                            CaptureDestination.FEED, CaptureDestination.STORY -> navigateToDockTab(DockTab.HOME)
                                        }
                                    },
                                    onOpenProfile = { navigateToDockTab(DockTab.PROFILE) },
                                    isCameraActive = currentRoute == "main" &&
                                        mainTabs.getOrElse(mainPagerState.settledPage) { DockTab.HOME } == DockTab.CREATE
                                )
                            }
                            DockTab.CHAT -> {
                                ChatListScreen(
                                    viewModel = viewModel,
                                    onOpenChat = { peerUid -> openChatRoute(peerUid) },
                                    onBackHome = { navigateToDockTab(DockTab.HOME) },
                                    onOpenProfile = { navigateToDockTab(DockTab.PROFILE) }
                                )
                            }
                            DockTab.PROFILE -> {
                                ProfileSettingsScreen(
                                    viewModel = viewModel,
                                    onSignOut = onSignOut,
                                    onOpenChat = { peerUid -> openChatRoute(peerUid) }
                                )
                            }
                        }
                    }
                }

                composable(
                    route = "chat/{peerUid}",
                    arguments = listOf(navArgument("peerUid") { type = NavType.StringType }),
                    enterTransition = {
                        slideInHorizontally(
                            animationSpec = tween(260),
                            initialOffsetX = { it }
                        ) + fadeIn(animationSpec = tween(220))
                    },
                    exitTransition = {
                        slideOutHorizontally(
                            animationSpec = tween(220),
                            targetOffsetX = { -it / 3 }
                        ) + fadeOut(animationSpec = tween(180))
                    },
                    popEnterTransition = {
                        slideInHorizontally(
                            animationSpec = tween(220),
                            initialOffsetX = { -it / 3 }
                        ) + fadeIn(animationSpec = tween(180))
                    },
                    popExitTransition = {
                        slideOutHorizontally(
                            animationSpec = tween(260),
                            targetOffsetX = { it }
                        ) + fadeOut(animationSpec = tween(200))
                    }
                ) { entry ->
                    val peerUid = entry.arguments?.getString("peerUid").orEmpty()
                    ChatScreen(
                        peerUid = peerUid,
                        viewModel = viewModel,
                        onBack = {
                            viewModel.closeActiveChat()
                            navController.popBackStack()
                        },
                        onSwitchNextChat = {
                            val peers = chatPeers.map { it.uid }.filter { it.isNotBlank() && it != sessionUserId }
                            if (peers.size > 1) {
                                val currentIdx = peers.indexOf(peerUid)
                                val nextUid = peers[(currentIdx + 1) % peers.size]
                                navController.navigate("chat/$nextUid") {
                                    popUpTo("chat/$peerUid") { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                    )
                }
            }

            // Curved Neon Bottom Navigation Dock (always visible across all 5 main tabs)
            CurvedRotatingDock(
                visible = showCurvedDock,
                selectedTab = selectedTab,
                onSelectTab = { tab -> navigateToDockTab(tab) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )

            // Smooth Neon Front Screen Edge Lighting (Beat-Reactive on Reels & VIP colored on messages)
            if (activeCall == null && incomingCall == null) {
                SmartEdgeLightingOverlay(
                    active = edgeGlowActive,
                    mode = edgeGlowMode,
                    colors = customMessageEdgeColors,
                    beatReactive = isReelsTabVisible && appPrefs.beatReactiveEdgeGlowEnabled && !messageEdgeGlowActive,
                    beatEnergy = beatEnergy,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Active Group Audio / Video Live Room Full-Screen Stage
            val liveRoom = activeLiveRoom
            if (liveRoom != null && activeCall == null && incomingCall == null) {
                LiveRoomStageOverlay(
                    room = liveRoom,
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Full-Screen Incoming Call Overlay with Animated VIP Neon Edge Lighting
            val ringing = incomingCall
            if (ringing != null && activeCall == null) {
                val callerEdgeColors = remember(ringing.callerUid, appPrefs.contactAlertStyles) {
                    appPrefs.contactAlertStyles[ringing.callerUid]?.let { style ->
                        val p = ContactEdgeColorPreset.fromId(style.edgeColorId)
                        val primary = Color(p.primaryArgb.toInt())
                        val secondary = Color(p.secondaryArgb.toInt())
                        listOf(primary, primary.copy(alpha = 0.92f), secondary, secondary.copy(alpha = 0.92f), primary)
                    }
                }
                IncomingCallFullScreenOverlay(
                    call = ringing,
                    edgeColors = callerEdgeColors,
                    onAccept = {
                        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
                        if (ringing.videoCall) needed.add(Manifest.permission.CAMERA)
                        val granted = needed.all {
                            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                        }
                        if (granted) {
                            viewModel.acceptIncomingCall(ringing)
                        } else {
                            pendingAcceptCall = ringing
                            acceptCallPermissionLauncher.launch(needed.toTypedArray())
                        }
                    },
                    onDecline = { viewModel.declineIncomingCall(ringing) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Active Agora Call Full-Screen Overlay
            val call = activeCall
            if (call != null) {
                AgoraCallOverlay(
                    call = call,
                    myUid = sessionUserId,
                    callManager = viewModel.agoraCallManager,
                    voiceChangerEnabled = appPrefs.callVoiceChangerEnabled,
                    watchTogetherEnabled = appPrefs.callWatchTogetherEnabled,
                    onEndCall = { viewModel.endActiveCall() }
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (showCurvedDock) 104.dp else 16.dp, start = 16.dp, end = 16.dp)
            )
        }
      }
    }
  }
}
