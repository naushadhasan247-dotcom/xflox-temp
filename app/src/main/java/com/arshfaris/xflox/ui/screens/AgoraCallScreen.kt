package com.arshfaris.xflox.ui.screens

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ConcurrentCamera
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshfaris.xflox.camera.AiGreenScreenEngine
import com.arshfaris.xflox.camera.GreenScreenMode
import com.arshfaris.xflox.model.CallSession
import com.arshfaris.xflox.rtc.AgoraCallManager
import com.arshfaris.xflox.rtc.AgoraVoiceChangerPreset
import com.arshfaris.xflox.ui.components.CosmicBackdrop
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.components.UserAvatar
import com.arshfaris.xflox.ui.theme.LocalXfloxThemePalette
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.NeonViolet
import com.arshfaris.xflox.ui.theme.TextPrimary
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

internal fun isRobolectricCallTestRuntime(): Boolean =
    Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

internal fun resolveRealCallStatusLabel(
    callStatus: String,
    hasRemotePeer: Boolean,
    isJoined: Boolean,
    isScreenSharing: Boolean,
    isVideoActive: Boolean,
    hasCameraPermission: Boolean
): String {
    val normalized = callStatus.trim().lowercase()
    return when {
        normalized == "ended" || normalized == "declined" || normalized == "missed" || normalized == "cancelled" -> "Ended"
        isScreenSharing && hasRemotePeer -> "Sharing Screen"
        hasRemotePeer -> "Connected"
        isVideoActive && !hasCameraPermission -> "Camera Permission Needed"
        normalized == "ringing" || isJoined -> "Ringing"
        else -> "Calling"
    }
}

@Composable
internal fun LiveCallCameraPreviewSurface(
    isFrontCamera: Boolean,
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    virtualBackgroundMode: GreenScreenMode = GreenScreenMode.OFF,
    customBackgroundUri: Uri? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isTestRuntime = remember { isRobolectricCallTestRuntime() }
    val isLowRamDevice = remember(context) {
        runCatching {
            (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
        }.getOrDefault(false)
    }
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    var bindFailed by remember(isFrontCamera, hasCameraPermission) { mutableStateOf(false) }
    var retryNonce by remember { mutableStateOf(0) }
    var errorMessage by remember(isFrontCamera, hasCameraPermission, retryNonce) { mutableStateOf<String?>(null) }
    var virtualBgFrame by remember { mutableStateOf<Bitmap?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var previewContainerSize by remember { mutableStateOf(IntSize.Zero) }
    var focusTapOffset by remember { mutableStateOf<Offset?>(null) }

    val aiGreenScreenEngine = remember(isLowRamDevice) {
        AiGreenScreenEngine(isLowRamDevice = isLowRamDevice) { composited ->
            mainExecutor.execute {
                virtualBgFrame = composited
            }
        }.apply {
            attachContext(context)
        }
    }

    LaunchedEffect(virtualBackgroundMode, customBackgroundUri) {
        if (virtualBackgroundMode == GreenScreenMode.CUSTOM_PHOTO && customBackgroundUri != null) {
            withContext(Dispatchers.IO) {
                aiGreenScreenEngine.loadCustomBackgroundFromUri(context, customBackgroundUri)
            }
        }
        aiGreenScreenEngine.setMode(virtualBackgroundMode)
        if (virtualBackgroundMode == GreenScreenMode.OFF) {
            virtualBgFrame = null
        }
    }

    LaunchedEffect(focusTapOffset) {
        if (focusTapOffset != null) {
            delay(1300L)
            focusTapOffset = null
        }
    }

    DisposableEffect(aiGreenScreenEngine) {
        onDispose {
            aiGreenScreenEngine.close()
        }
    }

    if (!hasCameraPermission) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1E1B4B).copy(alpha = 0.72f), Color(0xFF0B1022))
                    )
                )
                .clickable(onClick = onRequestCameraPermission)
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = "Allow camera permission",
                    tint = NeonCyan,
                    modifier = Modifier.size(34.dp)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = NeonCyan.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = "Tap to Enable Camera",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        return
    }

    if (isTestRuntime || bindFailed) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF141B36), Color(0xFF060913))
                    )
                )
                .then(
                    if (!isTestRuntime) {
                        Modifier.clickable {
                            bindFailed = false
                            errorMessage = null
                            retryNonce += 1
                        }
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideocamOff,
                    contentDescription = "Camera unavailable",
                    tint = NeonCyan,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = if (isTestRuntime) {
                        if (isFrontCamera) "YOU • FRONT" else "YOU • REAR"
                    } else {
                        errorMessage ?: "Camera unavailable"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                if (!isTestRuntime) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = NeonCyan.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.72f))
                    ) {
                        Text(
                            text = "Tap to Retry Camera",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
        return
    }

    val displayRotation = view.display?.rotation ?: Surface.ROTATION_0
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val useVirtualBg = virtualBackgroundMode != GreenScreenMode.OFF

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { previewContainerSize = it }
            .pointerInput(boundCamera, previewContainerSize) {
                detectTapGestures { offset ->
                    val cam = boundCamera ?: return@detectTapGestures
                    focusTapOffset = offset
                    runCatching {
                        val factory = previewView.meteringPointFactory
                        val pt = factory.createPoint(offset.x, offset.y)
                        val action = FocusMeteringAction.Builder(
                            pt,
                            FocusMeteringAction.FLAG_AF or
                                FocusMeteringAction.FLAG_AE or
                                FocusMeteringAction.FLAG_AWB
                        )
                            .setAutoCancelDuration(3, TimeUnit.SECONDS)
                            .build()
                        cam.cameraControl.startFocusAndMetering(action)
                    }
                }
            }
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        val compositedBitmap = virtualBgFrame
        if (useVirtualBg && compositedBitmap != null && !compositedBitmap.isRecycled) {
            Image(
                bitmap = compositedBitmap.asImageBitmap(),
                contentDescription = "HD video call with virtual background",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        focusTapOffset?.let { tap ->
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (tap.x - 28f).roundToInt(),
                            (tap.y - 28f).roundToInt()
                        )
                    }
                    .size(56.dp)
                    .border(2.dp, NeonCyan, CircleShape)
            )
        }
    }

    DisposableEffect(lifecycleOwner, isFrontCamera, hasCameraPermission, displayRotation, retryNonce, useVirtualBg) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var providerRef: ProcessCameraProvider? = null
        var activePreviewUseCase: Preview? = null
        var activeAnalysisUseCase: ImageAnalysis? = null
        var activeCameraRef: Camera? = null
        var stateObserver: Observer<CameraState>? = null
        var pendingBindRunnable: Runnable? = null
        var disposed = false

        providerFuture.addListener({
            if (disposed) return@addListener
            val bindRunnable = Runnable {
                if (disposed) return@Runnable
                try {
                    val provider = providerFuture.get()
                    providerRef = provider
                    val preferred = if (isFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    val alternate = if (isFrontCamera) {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    } else {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                    val selector = when {
                        provider.hasCamera(preferred) -> preferred
                        provider.hasCamera(alternate) -> alternate
                        else -> {
                            errorMessage = "No physical camera detected"
                            bindFailed = true
                            return@Runnable
                        }
                    }
                    val hdPreviewResolution = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                android.util.Size(1080, 1920),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()
                    val previewUseCase = Preview.Builder()
                        .setResolutionSelector(hdPreviewResolution)
                        .setTargetRotation(displayRotation)
                        .build()
                        .apply {
                            surfaceProvider = previewView.surfaceProvider
                        }
                    activePreviewUseCase = previewUseCase

                    provider.unbindAll()
                    val camera = if (useVirtualBg) {
                        val analysisSelector = ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    aiGreenScreenEngine.analysisTargetSize(),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            )
                            .build()
                        val analysisUseCase = ImageAnalysis.Builder()
                            .setResolutionSelector(analysisSelector)
                            .setTargetRotation(displayRotation)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { analysis ->
                                analysis.setAnalyzer(
                                    aiGreenScreenEngine.getExecutor(),
                                    aiGreenScreenEngine.createAnalyzer { isFrontCamera }
                                )
                            }
                        activeAnalysisUseCase = analysisUseCase
                        provider.bindToLifecycle(lifecycleOwner, selector, previewUseCase, analysisUseCase)
                    } else {
                        activeAnalysisUseCase = null
                        provider.bindToLifecycle(lifecycleOwner, selector, previewUseCase)
                    }
                    activeCameraRef = camera
                    boundCamera = camera

                    // Continuous sharp center autofocus on both front and rear cameras
                    runCatching {
                        val centerPt = previewView.meteringPointFactory.createPoint(
                            (previewView.width.takeIf { it > 0 } ?: 540) / 2f,
                            (previewView.height.takeIf { it > 0 } ?: 960) / 2f
                        )
                        val focusAction = FocusMeteringAction.Builder(
                            centerPt,
                            FocusMeteringAction.FLAG_AF or
                                FocusMeteringAction.FLAG_AE or
                                FocusMeteringAction.FLAG_AWB
                        )
                            .setAutoCancelDuration(4, TimeUnit.SECONDS)
                            .build()
                        camera.cameraControl.startFocusAndMetering(focusAction)
                    }

                    val observer = Observer<CameraState> { state ->
                        if (state.error == null || disposed) return@Observer
                        runCatching {
                            activeAnalysisUseCase?.clearAnalyzer()
                            activePreviewUseCase?.surfaceProvider = null
                            providerRef?.unbindAll()
                        }
                        errorMessage = "Camera preview stopped"
                        bindFailed = true
                    }
                    stateObserver = observer
                    camera.cameraInfo.cameraState.observe(lifecycleOwner, observer)
                } catch (_: Throwable) {
                    errorMessage = "Unable to open camera"
                    bindFailed = true
                }
            }
            pendingBindRunnable = bindRunnable
            if (previewView.isAttachedToWindow) {
                bindRunnable.run()
            } else {
                previewView.post(bindRunnable)
            }
        }, mainExecutor)

        onDispose {
            disposed = true
            boundCamera = null
            pendingBindRunnable?.let { previewView.removeCallbacks(it) }
            pendingBindRunnable = null
            stateObserver?.let { obs ->
                runCatching { activeCameraRef?.cameraInfo?.cameraState?.removeObserver(obs) }
            }
            stateObserver = null
            activeCameraRef = null
            runCatching {
                activeAnalysisUseCase?.clearAnalyzer()
                activeAnalysisUseCase = null
                activePreviewUseCase?.surfaceProvider = null
                activePreviewUseCase = null
                providerRef?.unbindAll()
            }
        }
    }
}

@Composable
internal fun DualCallCameraSurface(
    primaryIsFront: Boolean,
    hasCameraPermission: Boolean,
    onSwapPrimary: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isTestRuntime = remember { isRobolectricCallTestRuntime() }
    var concurrentFailed by remember(primaryIsFront, hasCameraPermission) { mutableStateOf(false) }

    if (!hasCameraPermission || isTestRuntime || concurrentFailed) {
        LaunchedEffect(concurrentFailed) {
            if (concurrentFailed) {
                Toast.makeText(
                    context,
                    "Dual camera is not supported on this device",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        Box(modifier = modifier.fillMaxSize()) {
            LiveCallCameraPreviewSurface(
                isFrontCamera = primaryIsFront,
                hasCameraPermission = hasCameraPermission,
                onRequestCameraPermission = onRequestCameraPermission,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val displayRotation = view.display?.rotation ?: Surface.ROTATION_0
    val primaryView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val secondaryView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { primaryView },
            modifier = Modifier.fillMaxSize()
        )

        DualCameraSecondaryPipCard(
            secondaryLabel = if (primaryIsFront) "REAR" else "FRONT",
            subtitle = "Swap",
            onClick = onSwapPrimary,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 66.dp, end = 14.dp)
        ) {
            AndroidView(
                factory = { secondaryView },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    DisposableEffect(lifecycleOwner, primaryIsFront, hasCameraPermission, displayRotation) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var providerRef: ProcessCameraProvider? = null
        var p1: Preview? = null
        var p2: Preview? = null
        var disposed = false

        providerFuture.addListener({
            if (disposed) return@addListener
            try {
                val provider = providerFuture.get()
                providerRef = provider
                val concurrentPair = provider.availableConcurrentCameraInfos.firstOrNull { pair ->
                    val hasFront = pair.any { it.lensFacing == CameraSelector.LENS_FACING_FRONT }
                    val hasBack = pair.any { it.lensFacing == CameraSelector.LENS_FACING_BACK }
                    hasFront && hasBack
                }
                if (concurrentPair == null) {
                    concurrentFailed = true
                    return@addListener
                }
                val frontInfo = concurrentPair.first { it.lensFacing == CameraSelector.LENS_FACING_FRONT }
                val backInfo = concurrentPair.first { it.lensFacing == CameraSelector.LENS_FACING_BACK }
                val primarySelector = if (primaryIsFront) frontInfo.cameraSelector else backInfo.cameraSelector
                val secondarySelector = if (primaryIsFront) backInfo.cameraSelector else frontInfo.cameraSelector

                val primaryPreview = Preview.Builder()
                    .setTargetRotation(displayRotation)
                    .build()
                    .apply { surfaceProvider = primaryView.surfaceProvider }
                val secondaryPreview = Preview.Builder()
                    .setTargetRotation(displayRotation)
                    .build()
                    .apply { surfaceProvider = secondaryView.surfaceProvider }

                p1 = primaryPreview
                p2 = secondaryPreview

                val primaryGroup = UseCaseGroup.Builder().addUseCase(primaryPreview).build()
                val secondaryGroup = UseCaseGroup.Builder().addUseCase(secondaryPreview).build()

                val primaryConfig = ConcurrentCamera.SingleCameraConfig(
                    primarySelector,
                    primaryGroup,
                    lifecycleOwner
                )
                val secondaryConfig = ConcurrentCamera.SingleCameraConfig(
                    secondarySelector,
                    secondaryGroup,
                    lifecycleOwner
                )

                provider.unbindAll()
                provider.bindToLifecycle(listOf(primaryConfig, secondaryConfig))
            } catch (_: Throwable) {
                concurrentFailed = true
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            runCatching {
                p1?.surfaceProvider = null
                p2?.surfaceProvider = null
                providerRef?.unbindAll()
            }
        }
    }
}

@Composable
private fun DualCameraSecondaryPipCard(
    secondaryLabel: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color(0xCC0A1020),
        modifier = modifier
            .size(width = 114.dp, height = 164.dp)
            .shadow(16.dp, RoundedCornerShape(18.dp), ambientColor = NeonCyan, spotColor = NeonMagenta)
            .border(
                width = 1.6.dp,
                brush = Brush.linearGradient(listOf(NeonCyan, NeonMagenta)),
                shape = RoundedCornerShape(18.dp)
            )
            .testTag("dual_camera_pip_card")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0xB3050814))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = secondaryLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = NeonCyan
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun AgoraCallOverlay(
    call: CallSession,
    myUid: String,
    callManager: AgoraCallManager,
    voiceChangerEnabled: Boolean = true,
    watchTogetherEnabled: Boolean = true,
    onEndCall: () -> Unit
) {
    BackHandler { onEndCall() }

    val context = LocalContext.current
    val rtcState by callManager.state.collectAsStateWithLifecycle()
    val peerName = if (call.callerUid == myUid) call.calleeName else call.callerName
    val peerPhoto = if (call.callerUid == myUid) call.calleePhotoUrl else call.callerPhotoUrl

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val camGranted = results[Manifest.permission.CAMERA] ?: hasCameraPermission
        val micGranted = results[Manifest.permission.RECORD_AUDIO] ?: hasAudioPermission
        hasCameraPermission = camGranted
        hasAudioPermission = micGranted
        if (call.videoCall && camGranted && rtcState.isCameraOff) {
            callManager.toggleCamera()
        } else if (call.videoCall && !camGranted) {
            Toast.makeText(context, "Camera permission required for video", Toast.LENGTH_SHORT).show()
        }
        if (!micGranted) {
            Toast.makeText(context, "Microphone permission required for audio", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(call.callId, call.videoCall) {
        val missing = buildList {
            if (call.videoCall && !hasCameraPermission) add(Manifest.permission.CAMERA)
            if (!hasAudioPermission) add(Manifest.permission.RECORD_AUDIO)
        }
        if (missing.isNotEmpty()) {
            callPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    val requestCallPermissions: () -> Unit = {
        val missing = buildList {
            if (!hasCameraPermission) add(Manifest.permission.CAMERA)
            if (!hasAudioPermission) add(Manifest.permission.RECORD_AUDIO)
        }
        if (missing.isNotEmpty()) {
            callPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    val isSmartPowerSave = com.arshfaris.xflox.security.LocalSmartPowerSaveActive.current
    LaunchedEffect(isSmartPowerSave, call.callId) {
        callManager.setLowBitrateMode(isSmartPowerSave)
    }

    val remoteUid = rtcState.remoteUid
    val isConnected = remoteUid != null
    var elapsedSeconds by remember(call.callId) { mutableLongStateOf(0L) }
    LaunchedEffect(call.callId, isConnected) {
        if (!isConnected) {
            elapsedSeconds = 0L
            return@LaunchedEffect
        }
        elapsedSeconds = 0L
        while (isActive) {
            delay(1000L)
            elapsedSeconds += 1L
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val projectionData = result.data
        if (result.resultCode == Activity.RESULT_OK && projectionData != null) {
            callManager.startScreenCaptureWithIntent(result.resultCode, projectionData)
            Toast.makeText(
                context,
                "Screen sharing live — switch to any app to share",
                Toast.LENGTH_LONG
            ).show()
        } else {
            callManager.stopScreenCapture()
            Toast.makeText(context, "Screen share cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    val showRemoteVideo = call.videoCall && rtcState.isEngineReady && remoteUid != null
    val isVideoActive = !rtcState.isCameraOff
    var selectedVirtualBg by remember(call.callId) { mutableStateOf(GreenScreenMode.OFF) }
    var customVirtualBgUri by remember(call.callId) { mutableStateOf<Uri?>(null) }

    LaunchedEffect(selectedVirtualBg, rtcState.isEngineReady, isVideoActive) {
        callManager.setCameraPausedForVirtualBg(isVideoActive && selectedVirtualBg != GreenScreenMode.OFF)
    }

    val realCallStatus = resolveRealCallStatusLabel(
        callStatus = call.status,
        hasRemotePeer = isConnected,
        isJoined = rtcState.isJoined,
        isScreenSharing = rtcState.isScreenSharing,
        isVideoActive = isVideoActive,
        hasCameraPermission = hasCameraPermission
    )

    FrostedNeonCallStage(
        peerName = peerName,
        peerPhotoUrl = peerPhoto,
        elapsedSeconds = elapsedSeconds,
        isConnected = isConnected,
        statusLabel = realCallStatus,
        isSpeakerOn = rtcState.isSpeakerOn,
        isMuted = rtcState.isMuted,
        isVideoOn = isVideoActive,
        isFrontCamera = rtcState.isFrontCamera,
        isScreenSharing = rtcState.isScreenSharing,
        showSwitchCamera = isVideoActive,
        isDualCameraEnabled = rtcState.isDualCameraEnabled,
        hideTopRightPip = rtcState.isDualCameraEnabled && isVideoActive && hasCameraPermission && !showRemoteVideo,
        voiceChangerEnabled = voiceChangerEnabled,
        watchTogetherEnabled = watchTogetherEnabled,
        activeVoiceChanger = rtcState.voiceChangerPreset,
        selectedVirtualBg = selectedVirtualBg,
        onSelectVirtualBg = { mode, uri ->
            selectedVirtualBg = mode
            if (uri != null) {
                customVirtualBgUri = uri
            }
        },
        onCycleVoiceChanger = { nextPreset ->
            callManager.setVoiceChanger(nextPreset)
        },
        onToggleSpeaker = { callManager.toggleSpeaker() },
        onToggleMute = {
            if (!hasAudioPermission) {
                callPermissionsLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            } else {
                callManager.toggleMute()
            }
        },
        onToggleVideo = {
            if (rtcState.isCameraOff && !hasCameraPermission) {
                callPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
            } else {
                callManager.toggleCamera()
            }
        },
        onToggleScreenShare = {
            if (rtcState.isScreenSharing) {
                callManager.stopScreenCapture()
                Toast.makeText(context, "Screen sharing stopped", Toast.LENGTH_SHORT).show()
            } else {
                val mpm = runCatching {
                    context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
                }.getOrNull()
                if (mpm != null) {
                    runCatching {
                        screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
                    }.onFailure {
                        Toast.makeText(context, "Could not start screen sharing", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Screen sharing unavailable on this device", Toast.LENGTH_SHORT).show()
                }
            }
        },
        onSwitchCamera = {
            if (!hasCameraPermission) {
                callPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
            } else {
                callManager.switchCamera()
            }
        },
        onToggleDualCamera = {
            if (!hasCameraPermission) {
                callPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
            } else {
                callManager.toggleDualCamera()
            }
        },
        onEndCall = onEndCall,
        fullBleedVideoBackground = when {
            showRemoteVideo -> {
                {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            SurfaceView(ctx).also { view ->
                                callManager.attachRemoteView(view, remoteUid)
                            }
                        },
                        update = { view ->
                            callManager.attachRemoteView(view, remoteUid)
                        }
                    )
                }
            }
            isVideoActive && rtcState.isDualCameraEnabled && selectedVirtualBg == GreenScreenMode.OFF -> {
                {
                    DualCallCameraSurface(
                        primaryIsFront = rtcState.isFrontCamera,
                        hasCameraPermission = hasCameraPermission,
                        onSwapPrimary = { callManager.switchCamera() },
                        onRequestCameraPermission = requestCallPermissions,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            isVideoActive -> {
                {
                    if (rtcState.isEngineReady && hasCameraPermission && selectedVirtualBg == GreenScreenMode.OFF) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                SurfaceView(ctx).also { view ->
                                    callManager.attachLocalView(
                                        surfaceView = view,
                                        isFrontCamera = rtcState.isFrontCamera,
                                        isOverlay = false
                                    )
                                }
                            },
                            update = { view ->
                                callManager.attachLocalView(
                                    surfaceView = view,
                                    isFrontCamera = rtcState.isFrontCamera,
                                    isOverlay = false
                                )
                            }
                        )
                    } else {
                        LiveCallCameraPreviewSurface(
                            isFrontCamera = rtcState.isFrontCamera,
                            hasCameraPermission = hasCameraPermission,
                            onRequestCameraPermission = requestCallPermissions,
                            virtualBackgroundMode = selectedVirtualBg,
                            customBackgroundUri = customVirtualBgUri,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            else -> null
        },
        localVideoPip = if (showRemoteVideo && isVideoActive) {
            {
                if (rtcState.isEngineReady && hasCameraPermission && selectedVirtualBg == GreenScreenMode.OFF) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            SurfaceView(ctx).also { view ->
                                callManager.attachLocalView(
                                    surfaceView = view,
                                    isFrontCamera = rtcState.isFrontCamera,
                                    isOverlay = true
                                )
                            }
                        },
                        update = { view ->
                            callManager.attachLocalView(
                                surfaceView = view,
                                isFrontCamera = rtcState.isFrontCamera,
                                isOverlay = true
                            )
                        }
                    )
                } else {
                    LiveCallCameraPreviewSurface(
                        isFrontCamera = rtcState.isFrontCamera,
                        hasCameraPermission = hasCameraPermission,
                        onRequestCameraPermission = requestCallPermissions,
                        virtualBackgroundMode = selectedVirtualBg,
                        customBackgroundUri = customVirtualBgUri,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        } else null
    )
}

@Composable
internal fun FrostedNeonCallStage(
    peerName: String,
    peerPhotoUrl: String,
    elapsedSeconds: Long,
    isConnected: Boolean = false,
    statusLabel: String,
    isSpeakerOn: Boolean,
    isMuted: Boolean,
    isVideoOn: Boolean,
    isFrontCamera: Boolean = true,
    isScreenSharing: Boolean,
    showSwitchCamera: Boolean = false,
    isDualCameraEnabled: Boolean = false,
    hideTopRightPip: Boolean = false,
    voiceChangerEnabled: Boolean = true,
    watchTogetherEnabled: Boolean = true,
    activeVoiceChanger: AgoraVoiceChangerPreset = AgoraVoiceChangerPreset.NORMAL,
    selectedVirtualBg: GreenScreenMode = GreenScreenMode.OFF,
    onSelectVirtualBg: ((GreenScreenMode, Uri?) -> Unit)? = null,
    onCycleVoiceChanger: ((AgoraVoiceChangerPreset) -> Unit)? = null,
    onToggleSpeaker: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleVideo: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onSwitchCamera: (() -> Unit)? = null,
    onToggleDualCamera: (() -> Unit)? = null,
    onOpenChat: (() -> Unit)? = null,
    onEndCall: () -> Unit,
    fullBleedVideoBackground: (@Composable BoxScope.() -> Unit)? = null,
    localVideoPip: (@Composable BoxScope.() -> Unit)? = null
) {
    val palette = LocalXfloxThemePalette.current
    val isSmartPowerSave = com.arshfaris.xflox.security.LocalSmartPowerSaveActive.current
    val pulseScale: Float
    val sweepAngle: Float
    val glowAlpha: Float
    val wavePhase: Float
    if (isSmartPowerSave) {
        pulseScale = 1.0f
        sweepAngle = 0f
        glowAlpha = 0.62f
        wavePhase = 0f
    } else {
        val ringTransition = rememberInfiniteTransition(label = "frostedCallRings")
        val aPulse by ringTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(1750),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ringPulseScale"
        )
        val aSweep by ringTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(5500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ringSweepAngle"
        )
        val aGlow by ringTransition.animateFloat(
            initialValue = 0.52f,
            targetValue = 0.96f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ringGlowAlpha"
        )
        val aWave by ringTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "callWavePhase"
        )
        pulseScale = aPulse
        sweepAngle = aSweep
        glowAlpha = aGlow
        wavePhase = aWave
    }

    FullScreenCallHud(
        peerName = peerName,
        peerPhotoUrl = peerPhotoUrl,
        elapsedSeconds = elapsedSeconds,
        isConnected = isConnected,
        statusLabel = statusLabel,
        isSpeakerOn = isSpeakerOn,
        isMuted = isMuted,
        isVideoOn = isVideoOn,
        isFrontCamera = isFrontCamera,
        isScreenSharing = isScreenSharing,
        showSwitchCamera = showSwitchCamera,
        isDualCameraEnabled = isDualCameraEnabled,
        hideTopRightPip = hideTopRightPip,
        voiceChangerEnabled = voiceChangerEnabled,
        watchTogetherEnabled = watchTogetherEnabled,
        activeVoiceChanger = activeVoiceChanger,
        palette = palette,
        pulseScale = pulseScale,
        sweepAngle = sweepAngle,
        glowAlpha = glowAlpha,
        wavePhase = wavePhase,
        onCycleVoiceChanger = onCycleVoiceChanger,
        onToggleSpeaker = onToggleSpeaker,
        onToggleMute = onToggleMute,
        onToggleVideo = onToggleVideo,
        onToggleScreenShare = onToggleScreenShare,
        onSwitchCamera = onSwitchCamera,
        onToggleDualCamera = onToggleDualCamera,
        onOpenChat = onOpenChat,
        onEndCall = onEndCall,
        selectedVirtualBg = selectedVirtualBg,
        onSelectVirtualBg = onSelectVirtualBg,
        fullBleedVideoBackground = fullBleedVideoBackground,
        localVideoPip = localVideoPip
    )
}

@Composable
private fun CallTopWaveformRibbon(
    phase: Float,
    leftColor: Color,
    rightColor: Color,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barCount = 34
        val spacing = size.width / barCount
        val centerY = size.height / 2f
        val maxHalfH = size.height * 0.44f

        for (i in 0 until barCount) {
            val norm = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val edgeFade = sin(norm * PI).toFloat()
            val wave = if (active) {
                0.28f + 0.72f * abs(sin(phase + i * 0.52f)) * (0.45f + 0.55f * abs(cos(phase * 0.6f + i * 0.25f)))
            } else {
                0.14f
            }
            val barH = (maxHalfH * edgeFade * wave).coerceAtLeast(2.dp.toPx())
            val x = i * spacing + spacing / 2f
            val color = if (norm < 0.5f) leftColor else rightColor
            drawLine(
                color = color.copy(alpha = 0.18f + 0.52f * edgeFade),
                start = Offset(x, centerY - barH),
                end = Offset(x, centerY + barH),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun CallSideWaveformBars(
    phase: Float,
    color: Color,
    isMuted: Boolean,
    mirror: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barCount = 12
        val spacing = size.width / barCount
        val centerY = size.height / 2f
        val maxHalfH = size.height * 0.46f

        for (i in 0 until barCount) {
            val idx = if (mirror) (barCount - 1 - i) else i
            val proximity = (idx.toFloat() / (barCount - 1).coerceAtLeast(1))
            val amp = if (isMuted) {
                0.10f
            } else {
                val s = abs(sin(phase + idx * 0.68f))
                val c = 0.5f + 0.5f * cos(phase * 0.8f - idx * 0.4f)
                (0.18f + 0.82f * s * c) * (0.30f + 0.70f * proximity)
            }
            val halfH = (maxHalfH * amp).coerceAtLeast(2.5.dp.toPx())
            val x = i * spacing + spacing / 2f
            drawLine(
                color = color.copy(alpha = (0.28f + 0.62f * proximity).coerceIn(0f, 1f)),
                start = Offset(x, centerY - halfH),
                end = Offset(x, centerY + halfH),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun CallBottomHudArc(
    leftColor: Color,
    centerColor: Color,
    rightColor: Color,
    sweepAngle: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val arcCenter = Offset(w / 2f, h + w * 0.24f)
        val radiusOuter = w * 0.58f
        val radiusInner = w * 0.52f

        val arcBrush = Brush.horizontalGradient(
            listOf(
                Color.Transparent,
                leftColor.copy(alpha = 0.58f),
                centerColor.copy(alpha = 0.72f),
                rightColor.copy(alpha = 0.58f),
                Color.Transparent
            )
        )

        drawCircle(
            brush = arcBrush,
            radius = radiusOuter,
            center = arcCenter,
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawCircle(
            brush = arcBrush,
            radius = radiusInner,
            center = arcCenter,
            style = Stroke(width = 1.dp.toPx()),
            alpha = 0.62f
        )

        for (deg in -126..-54 step 4) {
            val rad = (deg + sin(sweepAngle * PI / 180.0) * 1.2) * PI / 180.0
            val r1 = radiusInner + 3.dp.toPx()
            val r2 = if (deg % 8 == 0) radiusOuter - 2.dp.toPx() else radiusInner + 8.dp.toPx()
            drawLine(
                color = if (deg < -90) leftColor.copy(alpha = 0.42f) else rightColor.copy(alpha = 0.42f),
                start = Offset(
                    arcCenter.x + (r1 * cos(rad)).toFloat(),
                    arcCenter.y + (r1 * sin(rad)).toFloat()
                ),
                end = Offset(
                    arcCenter.x + (r2 * cos(rad)).toFloat(),
                    arcCenter.y + (r2 * sin(rad)).toFloat()
                ),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun NeonEdgeLightingFrame(
    active: Boolean,
    colors: List<Color> = listOf(NeonCyan, NeonMagenta, NeonCyan),
    borderWidth: Dp = 4.dp,
    modifier: Modifier = Modifier
) {
    if (!active) return
    val isSmartPowerSave = com.arshfaris.xflox.security.LocalSmartPowerSaveActive.current
    val angle: Float
    val glowPulse: Float
    if (isSmartPowerSave) {
        angle = 25f
        glowPulse = 0.72f
    } else {
        val transition = rememberInfiniteTransition(label = "neonEdgeLighting")
        val aAngle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "edgeSweepAngle"
        )
        val aPulse by transition.animateFloat(
            initialValue = 0.62f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 760),
                repeatMode = RepeatMode.Reverse
            ),
            label = "edgeGlowPulse"
        )
        angle = aAngle
        glowPulse = aPulse
    }

    com.arshfaris.xflox.ui.components.NeonPerimeterBorderCanvas(
        colors = colors,
        angle = angle,
        glowPulse = glowPulse,
        borderWidth = borderWidth,
        cornerRadius = 28.dp,
        modifier = modifier
    )
}

@Composable
fun IncomingCallFullScreenOverlay(
    call: CallSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    edgeColors: List<Color>? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalXfloxThemePalette.current
    val pulseTransition = rememberInfiniteTransition(label = "incomingCallPulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1150),
            repeatMode = RepeatMode.Reverse
        ),
        label = "incomingRingScale"
    )
    val ringAlpha by pulseTransition.animateFloat(
        initialValue = 0.66f,
        targetValue = 0.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(1150),
            repeatMode = RepeatMode.Reverse
        ),
        label = "incomingRingAlpha"
    )
    val sweepAngle by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "incomingSweepAngle"
    )
    val wavePhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "incomingWavePhase"
    )

    CosmicBackdrop(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("incoming_call_fullscreen")
        ) {
            NeonEdgeLightingFrame(
                active = true,
                colors = edgeColors ?: listOf(NeonCyan, NeonCyan.copy(alpha = 0.92f), NeonMagenta, NeonMagenta.copy(alpha = 0.92f), NeonCyan),
                borderWidth = 4.5.dp,
                modifier = Modifier.fillMaxSize()
            )

            CallBottomHudArc(
                leftColor = palette.primaryAccent,
                centerColor = palette.tertiaryAccent,
                rightColor = palette.secondaryAccent,
                sweepAngle = sweepAngle,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .height(172.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassCard(
                        cornerRadius = 22.dp,
                        borderBrush = Brush.horizontalGradient(
                            listOf(palette.primaryAccent.copy(alpha = 0.78f), palette.secondaryAccent.copy(alpha = 0.72f))
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (call.videoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (call.videoCall) "Incoming Video Call" else "Incoming Audio Call",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    CallTopWaveformRibbon(
                        phase = wavePhase,
                        leftColor = palette.primaryAccent,
                        rightColor = palette.secondaryAccent,
                        active = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .height(40.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CallSideWaveformBars(
                            phase = wavePhase,
                            color = palette.primaryAccent,
                            isMuted = false,
                            mirror = false,
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                        )

                        Box(
                            modifier = Modifier.size(216.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(204.dp)
                                    .scale(ringScale)
                                    .alpha(ringAlpha)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(
                                                if (call.videoCall) palette.secondaryAccent else NeonMint,
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val ringGradient = Brush.sweepGradient(
                                    colors = listOf(palette.primaryAccent, palette.tertiaryAccent, palette.secondaryAccent, palette.primaryAccent),
                                    center = center
                                )
                                rotate(degrees = sweepAngle, pivot = center) {
                                    drawCircle(
                                        brush = ringGradient,
                                        radius = 78.dp.toPx(),
                                        center = center,
                                        style = Stroke(width = 9.dp.toPx()),
                                        alpha = 0.24f
                                    )
                                    drawCircle(
                                        brush = ringGradient,
                                        radius = 78.dp.toPx(),
                                        center = center,
                                        style = Stroke(width = 3.2.dp.toPx()),
                                        alpha = 0.96f
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(140.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF101627))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                UserAvatar(
                                    photoUrl = call.callerPhotoUrl,
                                    displayName = call.callerName,
                                    size = 136.dp
                                )
                            }
                        }

                        CallSideWaveformBars(
                            phase = wavePhase + 1.0f,
                            color = palette.secondaryAccent,
                            isMuted = false,
                            mirror = true,
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                        )
                    }

                    Text(
                        text = call.callerName.ifBlank { "X Flox Caller" },
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xB80E1629),
                        modifier = Modifier.border(
                            width = 1.dp,
                            color = palette.primaryAccent.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(999.dp)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Ringing",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color(0xFFE2E8F0),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 18.dp, start = 24.dp, end = 24.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = onDecline,
                            modifier = Modifier
                                .size(76.dp)
                                .testTag("incoming_call_decline")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .shadow(
                                        elevation = 20.dp,
                                        shape = CircleShape,
                                        ambientColor = NeonDanger,
                                        spotColor = NeonDanger
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0xFFFF6B7E), Color(0xFFE11D48), Color(0xFF9F1239))
                                        )
                                    )
                                    .border(1.6.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CallEnd,
                                    contentDescription = "Decline call",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            text = "Decline",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFFDA4AF)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = onAccept,
                            modifier = Modifier
                                .size(76.dp)
                                .testTag("incoming_call_accept")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .shadow(
                                        elevation = 20.dp,
                                        shape = CircleShape,
                                        ambientColor = NeonMint,
                                        spotColor = NeonMint
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0xFF6EE7B7), NeonMint, Color(0xFF059669))
                                        )
                                    )
                                    .border(1.6.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (call.videoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                    contentDescription = "Accept call",
                                    tint = Color(0xFF031510),
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            text = "Accept",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = NeonMint
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IncomingCallBanner(
    call: CallSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("incoming_call_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UserAvatar(
                photoUrl = call.callerPhotoUrl,
                displayName = call.callerName,
                size = 46.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = call.callerName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (call.videoCall) "Incoming Video Call" else "Incoming Voice Call",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeonCyan
                )
            }

            IconButton(
                onClick = onDecline,
                modifier = Modifier.testTag("incoming_call_decline")
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(NeonDanger),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = "Decline", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            IconButton(
                onClick = onAccept,
                modifier = Modifier.testTag("incoming_call_accept")
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(NeonMint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = "Accept", tint = Color.Black, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
