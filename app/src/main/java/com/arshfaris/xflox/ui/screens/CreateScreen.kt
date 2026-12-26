package com.arshfaris.xflox.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.arshfaris.xflox.R
import com.arshfaris.xflox.camera.AiGreenScreenEngine
import com.arshfaris.xflox.camera.ArFaceCanvasRenderer
import com.arshfaris.xflox.camera.FaceArEngine
import com.arshfaris.xflox.camera.GreenScreenMode
import com.arshfaris.xflox.camera.MediaVideoFilterBaker
import com.arshfaris.xflox.camera.TrackedFaceState
import com.arshfaris.xflox.camera.TwinCloneCompositor
import com.arshfaris.xflox.camera.TwinCloneStage
import com.arshfaris.xflox.camera.TwinSplitLayout
import com.arshfaris.xflox.data.MusicAttachment
import com.arshfaris.xflox.media.DevicePerformanceOptimizer
import com.arshfaris.xflox.model.ArFaceFilter
import com.arshfaris.xflox.model.CameraFilterPreset
import com.arshfaris.xflox.model.CaptureDestination
import com.arshfaris.xflox.model.FilterCategory
import com.arshfaris.xflox.model.loadOrientedBitmap
import com.arshfaris.xflox.ui.components.ArLensCarouselRow
import com.arshfaris.xflox.ui.components.BeatSyncDialog
import com.arshfaris.xflox.ui.components.CameraProFxRail
import com.arshfaris.xflox.ui.components.FilterCategoryTabsRow
import com.arshfaris.xflox.ui.components.FilterCarouselRow
import com.arshfaris.xflox.ui.components.FilterIntensitySliderBar
import com.arshfaris.xflox.ui.components.FilteredVideoPlayerView
import com.arshfaris.xflox.ui.components.GreenScreenPickerRow
import com.arshfaris.xflox.ui.components.InstagramFilterAtmosphereOverlay
import com.arshfaris.xflox.ui.components.LiveArFaceOverlayCanvas
import com.arshfaris.xflox.ui.components.MusicPickerDialog
import com.arshfaris.xflox.ui.components.StudioEffectDeckMode
import com.arshfaris.xflox.ui.components.StudioEffectModeSwitcher
import com.arshfaris.xflox.ui.components.TopProfileCrownButton
import com.arshfaris.xflox.ui.components.TwinCloneControlsBar
import com.arshfaris.xflox.ui.components.TwinCloneViewfinderOverlay
import com.arshfaris.xflox.ui.theme.CosmicBgTop
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.theme.XfloxPrimaryButtonGradient
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs

private const val CREATE_TAG = "XfloxCreateStudio"

@Composable
fun CreateScreen(
    viewModel: XfloxViewModel,
    onPublished: (CaptureDestination) -> Unit,
    onOpenProfile: () -> Unit,
    isCameraActive: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isGeneratingCaption by viewModel.isGeneratingCaption.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var destination by remember { mutableStateOf(CaptureDestination.FEED) }
    var storyAudience by remember { mutableStateOf("PUBLIC") }
    var isVideoMode by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var selectedFilter by remember { mutableStateOf(CameraFilterPreset.ORIGINAL) }
    var selectedCategory by remember { mutableStateOf(FilterCategory.ALL) }
    var filterIntensity by remember { mutableFloatStateOf(0.85f) }
    var selectedArFilter by remember { mutableStateOf(ArFaceFilter.NONE) }
    var effectDeckMode by remember { mutableStateOf(StudioEffectDeckMode.COLOR_LUTS) }

    var capturedUri by remember { mutableStateOf<Uri?>(null) }
    var capturedIsVideo by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf("") }
    var isBakingFilter by remember { mutableStateOf(false) }
    var selectedMusic by remember { mutableStateOf<MusicAttachment?>(null) }
    var showMusicPicker by remember { mutableStateOf(false) }
    var showBeatSyncDialog by remember { mutableStateOf(false) }

    var isRecording by remember { mutableStateOf(false) }
    var isStudioRecording by remember { mutableStateOf(false) }
    var isFinalizingVideo by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var pendingSystemPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingSystemVideoUri by remember { mutableStateOf<Uri?>(null) }
    var cameraRetryNonce by remember { mutableIntStateOf(0) }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }

    val isEmulatorEnv = remember { isRunningOnEmulator() }
    var cameraBound by remember { mutableStateOf(false) }
    var cameraBindFailed by remember { mutableStateOf(false) }
    var syntheticColorBarsDetected by remember { mutableStateOf(false) }
    var frameVerifiedReal by remember { mutableStateOf(!isEmulatorEnv) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val isLowRamDevice = remember(context) { DevicePerformanceOptimizer.isLowRamOrBudget(context) }

    // Feature 1: Twin / Clone double-role split recording state
    var twinStage by remember { mutableStateOf(TwinCloneStage.OFF) }
    var twinLayout by remember { mutableStateOf(TwinSplitLayout.SIDE_BY_SIDE) }
    var twinPart1File by remember { mutableStateOf<File?>(null) }
    var twinPart1FreezeBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Feature 2: AI Magic Green Screen (Google ML Kit Selfie Segmentation)
    var greenScreenMode by remember { mutableStateOf(GreenScreenMode.OFF) }
    var showGreenScreenPicker by remember { mutableStateOf(false) }
    var greenScreenFrame by remember { mutableStateOf<Bitmap?>(null) }

    // Feature 3: Snapchat-style Live AR Face Tracking Lenses (ML Kit Face Detection)
    var trackedFaces by remember { mutableStateOf<List<TrackedFaceState>>(emptyList()) }
    var warpedPreviewFrame by remember { mutableStateOf<Bitmap?>(null) }
    val faceArEngine = remember(isLowRamDevice) {
        FaceArEngine(
            isLowRamDevice = isLowRamDevice,
            onFacesUpdated = { faces ->
                mainExecutor.execute { trackedFaces = faces }
            },
            onWarpedPreviewFrame = { bmp ->
                mainExecutor.execute { warpedPreviewFrame = bmp }
            }
        )
    }

    LaunchedEffect(selectedArFilter) {
        faceArEngine.setActiveFilter(selectedArFilter)
        if (selectedArFilter == ArFaceFilter.NONE) {
            trackedFaces = emptyList()
            warpedPreviewFrame = null
        } else if (!selectedArFilter.requiresBitmapWarp) {
            warpedPreviewFrame = null
        }
    }

    val aiGreenScreenEngine = remember(isLowRamDevice) {
        AiGreenScreenEngine(isLowRamDevice = isLowRamDevice) { composited ->
            mainExecutor.execute {
                greenScreenFrame = composited
            }
        }.apply {
            attachContext(context)
        }
    }

    LaunchedEffect(greenScreenMode) {
        aiGreenScreenEngine.setMode(greenScreenMode)
        if (greenScreenMode == GreenScreenMode.OFF) {
            greenScreenFrame = null
        }
    }

    DisposableEffect(aiGreenScreenEngine, faceArEngine) {
        onDispose {
            aiGreenScreenEngine.close()
            faceArEngine.close()
            twinPart1FreezeBitmap?.let { if (!it.isRecycled) runCatching { it.recycle() } }
            twinPart1FreezeBitmap = null
        }
    }

    val greenScreenBgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val ok = aiGreenScreenEngine.loadCustomBackgroundFromUri(context, uri)
                withContext(Dispatchers.Main) {
                    if (ok) {
                        greenScreenMode = GreenScreenMode.CUSTOM_PHOTO
                    } else {
                        viewModel.postStatusMessage("Could not load selected background photo")
                    }
                }
            }
        }
    }

    fun resetTwinClonePart1() {
        twinPart1File?.let { runCatching { it.delete() } }
        twinPart1File = null
        twinPart1FreezeBitmap?.let { if (!it.isRecycled) runCatching { it.recycle() } }
        twinPart1FreezeBitmap = null
        twinStage = if (twinStage != TwinCloneStage.OFF) TwinCloneStage.READY_PART_1 else TwinCloneStage.OFF
    }

    val showLiveCameraFeed =
        hasCameraPermission && !cameraBindFailed && !syntheticColorBarsDetected
    val useStudioFallback = !showLiveCameraFeed
    val previewAlpha by animateFloatAsState(
        targetValue = if (showLiveCameraFeed && frameVerifiedReal) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "cameraPreviewAlpha"
    )

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        hasMicPermission = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val videoSelected = mime.startsWith("video/")
            capturedIsVideo = videoSelected
            capturedUri = uri
            if (videoSelected && destination == CaptureDestination.FEED) {
                isVideoMode = true
            } else if (!videoSelected && destination == CaptureDestination.REELS) {
                destination = CaptureDestination.FEED
            }
        }
    }

    val systemPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingSystemPhotoUri
        pendingSystemPhotoUri = null
        if (saved && uri != null) {
            capturedIsVideo = false
            capturedUri = uri
        }
    }

    val systemVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { saved ->
        val uri = pendingSystemVideoUri
        pendingSystemVideoUri = null
        if (saved && uri != null) {
            capturedIsVideo = true
            capturedUri = uri
            if (destination == CaptureDestination.FEED) {
                isVideoMode = true
            }
        }
    }

    fun launchSystemCamera() {
        if (isVideoMode) {
            val outFile = File(context.cacheDir, "xflox_cam_vid_${System.currentTimeMillis()}.mp4")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            pendingSystemVideoUri = uri
            runCatching { systemVideoLauncher.launch(uri) }
                .onFailure {
                    isStudioRecording = true
                    isRecording = true
                }
        } else {
            val outFile = File(context.cacheDir, "xflox_cam_pic_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            pendingSystemPhotoUri = uri
            runCatching { systemPhotoLauncher.launch(uri) }
                .onFailure {
                    viewModel.postStatusMessage("System camera unavailable — enable Camera permission or pick from Gallery")
                }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    // Re-check camera & mic permissions whenever returning from Android system Settings.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val camGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                val micGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (camGranted != hasCameraPermission) {
                    hasCameraPermission = camGranted
                    if (camGranted) {
                        cameraRetryNonce += 1
                    }
                }
                hasMicPermission = micGranted
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Recording duration ticker
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0L
            while (isActive && isRecording) {
                delay(1000L)
                recordingSeconds += 1L
            }
        } else {
            recordingSeconds = 0L
        }
    }

    // Always bind real CameraX Preview + Photo/Video capture when screen is active and permission is granted
    val needsGreenScreenAnalyzer = greenScreenMode != GreenScreenMode.OFF
    val needsFaceArAnalyzer = selectedArFilter != ArFaceFilter.NONE
    val needsAnyAnalyzer = needsGreenScreenAnalyzer || needsFaceArAnalyzer
    DisposableEffect(
        hasCameraPermission,
        isCameraActive,
        useFrontCamera,
        isVideoMode,
        capturedUri,
        cameraRetryNonce,
        needsGreenScreenAnalyzer,
        needsFaceArAnalyzer
    ) {
        if (!hasCameraPermission || !isCameraActive || capturedUri != null) {
            boundCamera = null
            imageCapture = null
            videoCapture = null
            cameraBound = false
            cameraBindFailed = false
            syntheticColorBarsDetected = false
            frameVerifiedReal = !isEmulatorEnv
            onDispose { }
        } else if (isEmulatorEnv && cameraRetryNonce == 0) {
            // Avoid stalling the emulator virtual camera HAL (Camera2CameraImpl 5000ms configure timeout).
            boundCamera = null
            imageCapture = null
            videoCapture = null
            cameraBound = false
            cameraBindFailed = false
            syntheticColorBarsDetected = true
            frameVerifiedReal = false
            onDispose { }
        } else {
            val providerFuture = ProcessCameraProvider.getInstance(context)
            var providerRef: ProcessCameraProvider? = null
            var activePreviewUseCase: Preview? = null
            var activeCameraRef: Camera? = null
            var stateObserver: Observer<CameraState>? = null
            var pendingBindRunnable: Runnable? = null
            var isDisposed = false
            boundCamera = null
            imageCapture = null
            videoCapture = null
            cameraBound = false
            cameraBindFailed = false
            syntheticColorBarsDetected = false
            frameVerifiedReal = !isEmulatorEnv

            providerFuture.addListener({
                if (isDisposed) return@addListener
                val bindRunnable = Runnable {
                    if (isDisposed) return@Runnable
                    try {
                        val provider = providerFuture.get()
                        providerRef = provider

                        val preferredSelector = if (useFrontCamera) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        val alternateSelector = if (useFrontCamera) {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        } else {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        }
                        val selector = when {
                            runCatching { provider.hasCamera(preferredSelector) }.getOrDefault(false) -> preferredSelector
                            runCatching { provider.hasCamera(alternateSelector) }.getOrDefault(false) -> alternateSelector
                            provider.availableCameraInfos.isNotEmpty() -> provider.availableCameraInfos.first().cameraSelector
                            else -> {
                                Log.w(CREATE_TAG, "No camera hardware available on device")
                                cameraBindFailed = true
                                cameraBound = false
                                return@Runnable
                            }
                        }

                        val previewUseCase = Preview.Builder().build().apply {
                            surfaceProvider = previewView.surfaceProvider
                        }
                        activePreviewUseCase = previewUseCase

                        provider.unbindAll()
                        val analysisUseCase = if (needsAnyAnalyzer) {
                            ImageAnalysis.Builder()
                                .setTargetResolution(
                                    if (needsGreenScreenAnalyzer) aiGreenScreenEngine.analysisTargetSize()
                                    else faceArEngine.analysisTargetSize()
                                )
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .setOutputImageFormat(
                                    if (needsGreenScreenAnalyzer) {
                                        ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888
                                    } else {
                                        ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888
                                    }
                                )
                                .build()
                                .apply {
                                    when {
                                        needsGreenScreenAnalyzer && !needsFaceArAnalyzer -> {
                                            setAnalyzer(
                                                aiGreenScreenEngine.getExecutor(),
                                                aiGreenScreenEngine.createAnalyzer { useFrontCamera }
                                            )
                                        }
                                        needsFaceArAnalyzer && !needsGreenScreenAnalyzer -> {
                                            setAnalyzer(
                                                faceArEngine.getExecutor()
                                            ) { proxy ->
                                                faceArEngine.analyzeImageProxy(proxy, useFrontCamera)
                                            }
                                        }
                                        else -> {
                                            setAnalyzer(
                                                faceArEngine.getExecutor()
                                            ) { proxy ->
                                                val rotation = proxy.imageInfo.rotationDegrees
                                                val bmp = runCatching {
                                                    val raw = proxy.toBitmap()
                                                    FaceArEngine.rotateAndMirror(raw, rotation, useFrontCamera)
                                                }.getOrNull()
                                                if (bmp != null) {
                                                    val copyForAr = bmp.copy(Bitmap.Config.ARGB_8888, false)
                                                    bmp.recycle()
                                                    faceArEngine.analyzeUprightBitmap(copyForAr, releaseBitmapWhenDone = true)
                                                }
                                                aiGreenScreenEngine.createAnalyzer { useFrontCamera }.analyze(proxy)
                                            }
                                        }
                                    }
                                }
                        } else null

                        val camera = if (isVideoMode) {
                            val recorder = Recorder.Builder()
                                .setQualitySelector(
                                    QualitySelector.fromOrderedList(
                                        listOf(Quality.HD, Quality.SD),
                                        FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                                    )
                                )
                                .build()
                            val vidUseCase = VideoCapture.withOutput(recorder)
                            imageCapture = null
                            videoCapture = vidUseCase
                            val withAnalysis = if (analysisUseCase != null) {
                                runCatching {
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        selector,
                                        previewUseCase,
                                        vidUseCase,
                                        analysisUseCase
                                    )
                                }.getOrNull()
                            } else null
                            withAnalysis ?: runCatching {
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, selector, previewUseCase, vidUseCase)
                            }.getOrElse {
                                videoCapture = null
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, selector, previewUseCase)
                            }
                        } else {
                            val imgUseCase = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .setFlashMode(flashMode)
                                .build()
                            videoCapture = null
                            imageCapture = imgUseCase
                            val withAnalysis = if (analysisUseCase != null) {
                                runCatching {
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        selector,
                                        previewUseCase,
                                        imgUseCase,
                                        analysisUseCase
                                    )
                                }.getOrNull()
                            } else null
                            withAnalysis ?: runCatching {
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, selector, previewUseCase, imgUseCase)
                            }.getOrElse {
                                imageCapture = null
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, selector, previewUseCase)
                            }
                        }

                        var didRetryRecoverableError = false
                        activeCameraRef = camera
                        val observer = Observer<CameraState> { state ->
                            val err = state.error ?: return@Observer
                            if (isDisposed) return@Observer
                            if (err.type == CameraState.ErrorType.RECOVERABLE && !didRetryRecoverableError) {
                                didRetryRecoverableError = true
                                Log.w(CREATE_TAG, "Recoverable camera error (${err.code}); retrying bind once", err.cause)
                                previewView.postDelayed({
                                    if (!isDisposed) {
                                        cameraRetryNonce += 1
                                    }
                                }, 350L)
                                return@Observer
                            }
                            Log.w(CREATE_TAG, "Camera state error (${err.code}); switching to fallback", err.cause)
                            runCatching {
                                activePreviewUseCase?.surfaceProvider = null
                                providerRef?.unbindAll()
                            }
                            boundCamera = null
                            imageCapture = null
                            videoCapture = null
                            cameraBound = false
                            cameraBindFailed = true
                        }
                        stateObserver = observer
                        camera.cameraInfo.cameraState.observe(lifecycleOwner, observer)

                        boundCamera = camera
                        cameraBound = true
                        cameraBindFailed = false
                    } catch (e: Exception) {
                        Log.w(CREATE_TAG, "CameraX bind failed, falling back to Studio Preview", e)
                        boundCamera = null
                        imageCapture = null
                        videoCapture = null
                        cameraBindFailed = true
                        cameraBound = false
                    }
                }
                pendingBindRunnable = bindRunnable
                // Wait until PreviewView is attached so SurfaceProvider is ready before Camera2 configures.
                if (previewView.isAttachedToWindow) {
                    bindRunnable.run()
                } else {
                    previewView.post(bindRunnable)
                }
            }, mainExecutor)

            onDispose {
                isDisposed = true
                pendingBindRunnable?.let { previewView.removeCallbacks(it) }
                pendingBindRunnable = null
                stateObserver?.let { obs ->
                    runCatching { activeCameraRef?.cameraInfo?.cameraState?.removeObserver(obs) }
                }
                stateObserver = null
                activeCameraRef = null
                boundCamera = null
                imageCapture = null
                videoCapture = null
                cameraBound = false
                try {
                    activeRecording?.stop()
                    activeRecording = null
                    isRecording = false
                    activePreviewUseCase?.surfaceProvider = null
                    activePreviewUseCase = null
                    providerRef?.unbindAll()
                } catch (_: Exception) {
                }
            }
        }
    }

    // Apply GPU hardware ColorMatrixColorFilter directly onto PreviewView's TextureView
    LaunchedEffect(cameraBound, selectedFilter, filterIntensity, showLiveCameraFeed, capturedUri) {
        if (showLiveCameraFeed && capturedUri == null) {
            applyFilterToPreviewView(previewView, selectedFilter, filterIntensity)
            if (findTextureView(previewView) == null) {
                delay(90L)
                applyFilterToPreviewView(previewView, selectedFilter, filterIntensity)
            }
        } else {
            applyFilterToPreviewView(previewView, CameraFilterPreset.ORIGINAL, 1f)
        }
    }

    // Detect SMPTE color bars and flat yellow/green emulator VirtualScene test blocks (emulator only)
    LaunchedEffect(cameraBound, useFrontCamera, isVideoMode, capturedUri, cameraRetryNonce) {
        if (!cameraBound || cameraBindFailed || !hasCameraPermission || capturedUri != null) {
            return@LaunchedEffect
        }
        if (!isEmulatorEnv) {
            syntheticColorBarsDetected = false
            frameVerifiedReal = true
            return@LaunchedEffect
        }
        var confirmedRealCount = 0
        val maxAttempts = if (isEmulatorEnv) 8 else 5
        repeat(maxAttempts) { attempt ->
            delay(if (attempt == 0) 220L else 260L)
            val snap = previewView.bitmap
            if (snap != null) {
                val quality = withContext(Dispatchers.Default) {
                    try {
                        analyzeCameraBitmap(snap, isEmulatorEnv)
                    } finally {
                        snap.recycle()
                    }
                }
                when (quality) {
                    CameraFrameQuality.SYNTHETIC_PATTERN -> {
                        syntheticColorBarsDetected = true
                        frameVerifiedReal = false
                        return@LaunchedEffect
                    }
                    CameraFrameQuality.REAL_SCENE -> {
                        confirmedRealCount += 1
                        val needed = if (isEmulatorEnv) 2 else 1
                        if (confirmedRealCount >= needed) {
                            frameVerifiedReal = true
                            return@LaunchedEffect
                        }
                    }
                    CameraFrameQuality.BLANK_OR_PENDING -> Unit
                }
            }
        }
        if (isEmulatorEnv && !frameVerifiedReal) {
            syntheticColorBarsDetected = true
        }
    }

    LaunchedEffect(flashMode, isVideoMode, isRecording, boundCamera) {
        imageCapture?.flashMode = flashMode
        val torchOn = (isVideoMode || isRecording) && flashMode == ImageCapture.FLASH_MODE_ON
        boundCamera?.cameraControl?.enableTorch(torchOn)
    }

    fun takePhoto() {
        if (useStudioFallback) {
            if (isEmulatorEnv) {
                viewModel.postStatusMessage("Emulator virtual camera shows test blocks — pick a photo from Gallery or run on a real phone.")
            } else {
                launchSystemCamera()
            }
            return
        }
        val capture = imageCapture ?: run {
            viewModel.postStatusMessage("Camera is initializing...")
            return
        }
        val outFile = File(context.cacheDir, "xflox_photo_${System.currentTimeMillis()}.jpg")

        // If AI Magic Green Screen is live, save the real-time segmented frame directly!
        if (greenScreenMode != GreenScreenMode.OFF && greenScreenFrame != null) {
            val saved = aiGreenScreenEngine.saveLatestFrameToJpeg(context, outFile)
            if (saved) {
                if (twinStage == TwinCloneStage.READY_PART_1) {
                    twinPart1File = outFile
                    twinPart1FreezeBitmap = aiGreenScreenEngine.latestFrameSnapshot()
                    twinStage = TwinCloneStage.READY_PART_2
                    viewModel.postStatusMessage("First twin captured! Move to the other side and tap shutter.")
                } else if (twinStage == TwinCloneStage.READY_PART_2 && twinPart1File != null) {
                    val p1 = twinPart1File!!
                    val stitched = File(context.cacheDir, "xflox_twin_photo_${System.currentTimeMillis()}.jpg")
                    twinStage = TwinCloneStage.COMPOSITING
                    scope.launch {
                        val ok = TwinCloneCompositor.compositeTwinPhotos(p1, outFile, stitched, twinLayout)
                        twinStage = TwinCloneStage.OFF
                        resetTwinClonePart1()
                        runCatching { outFile.delete() }
                        if (ok) {
                            capturedIsVideo = false
                            capturedUri = Uri.fromFile(stitched)
                        } else {
                            viewModel.postStatusMessage("Twin Clone photo merge failed")
                        }
                    }
                } else {
                    capturedIsVideo = false
                    capturedUri = Uri.fromFile(outFile)
                }
                return
            }
        }

        val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()
        capture.takePicture(
            outputOptions,
            mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    if (twinStage == TwinCloneStage.READY_PART_1) {
                        twinPart1File = outFile
                        twinPart1FreezeBitmap = runCatching { BitmapFactory.decodeFile(outFile.absolutePath) }.getOrNull()
                        twinStage = TwinCloneStage.READY_PART_2
                        viewModel.postStatusMessage("First twin captured! Move to the other side and tap shutter.")
                    } else if (twinStage == TwinCloneStage.READY_PART_2 && twinPart1File != null) {
                        val p1 = twinPart1File!!
                        val stitched = File(context.cacheDir, "xflox_twin_photo_${System.currentTimeMillis()}.jpg")
                        twinStage = TwinCloneStage.COMPOSITING
                        scope.launch {
                            val ok = TwinCloneCompositor.compositeTwinPhotos(p1, outFile, stitched, twinLayout)
                            twinStage = TwinCloneStage.OFF
                            resetTwinClonePart1()
                            runCatching { outFile.delete() }
                            if (ok) {
                                capturedIsVideo = false
                                capturedUri = Uri.fromFile(stitched)
                            } else {
                                viewModel.postStatusMessage("Twin Clone photo merge failed")
                            }
                        }
                    } else {
                        capturedIsVideo = false
                        capturedUri = outputFileResults.savedUri ?: Uri.fromFile(outFile)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    viewModel.postStatusMessage(
                        exception.localizedMessage ?: "Photo capture failed"
                    )
                }
            }
        )
    }

    @SuppressLint("MissingPermission")
    fun toggleVideoRecording() {
        if (isFinalizingVideo) return

        // Stop active Studio Video recording and encode playable MP4 clip
        if (isRecording && isStudioRecording) {
            val capturedSeconds = recordingSeconds.coerceIn(2L, 10L)
            isRecording = false
            isStudioRecording = false
            isFinalizingVideo = true
            scope.launch {
                val encodedUri = recordStudioVideoMp4(
                    context = context,
                    durationSeconds = capturedSeconds,
                    mirrorHorizontal = useFrontCamera
                )
                isFinalizingVideo = false
                if (encodedUri != null) {
                    capturedIsVideo = true
                    capturedUri = encodedUri
                } else {
                    val outFile = File(context.cacheDir, "xflox_cam_vid_${System.currentTimeMillis()}.mp4")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                    pendingSystemVideoUri = uri
                    runCatching { systemVideoLauncher.launch(uri) }
                        .onFailure {
                            viewModel.postStatusMessage("Video recorder unavailable — pick a video from Gallery")
                        }
                }
            }
            return
        }

        if (isRecording) {
            activeRecording?.stop()
            activeRecording = null
            return
        }

        // Real hardware CameraX video recording whenever camera is bound
        val canUseCameraXVideo = hasCameraPermission && !cameraBindFailed && videoCapture != null && !syntheticColorBarsDetected
        if (!canUseCameraXVideo) {
            if (isEmulatorEnv) {
                viewModel.postStatusMessage("Emulator virtual camera shows test blocks — pick a video from Gallery or run on a real phone.")
            } else {
                launchSystemCamera()
            }
            return
        }

        val vc = videoCapture ?: run {
            if (isEmulatorEnv) {
                viewModel.postStatusMessage("Emulator virtual camera shows test blocks — pick a video from Gallery or run on a real phone.")
            } else {
                launchSystemCamera()
            }
            return
        }
        val isTwinPart1 = twinStage == TwinCloneStage.READY_PART_1
        val isTwinPart2 = twinStage == TwinCloneStage.READY_PART_2
        val outFile = File(
            context.cacheDir,
            when {
                isTwinPart1 -> "xflox_twin_p1_${System.currentTimeMillis()}.mp4"
                isTwinPart2 -> "xflox_twin_p2_${System.currentTimeMillis()}.mp4"
                else -> "xflox_video_${System.currentTimeMillis()}.mp4"
            }
        )
        val outputOptions = FileOutputOptions.Builder(outFile).build()
        var pending = vc.output.prepareRecording(context, outputOptions)
        if (hasMicPermission) {
            pending = pending.withAudioEnabled()
        }
        isStudioRecording = false
        isRecording = true
        if (isTwinPart1) twinStage = TwinCloneStage.RECORDING_PART_1
        if (isTwinPart2) twinStage = TwinCloneStage.RECORDING_PART_2

        activeRecording = pending.start(mainExecutor) { event ->
            when (event) {
                is VideoRecordEvent.Finalize -> {
                    isRecording = false
                    activeRecording = null
                    if (!event.hasError()) {
                        when {
                            isTwinPart1 -> {
                                twinPart1File = outFile
                                scope.launch(Dispatchers.IO) {
                                    val freeze = TwinCloneCompositor.extractFreezePreviewFrame(outFile)
                                    withContext(Dispatchers.Main) {
                                        twinPart1FreezeBitmap?.let { if (!it.isRecycled) runCatching { it.recycle() } }
                                        twinPart1FreezeBitmap = freeze
                                        twinStage = TwinCloneStage.READY_PART_2
                                        viewModel.postStatusMessage("Part 1 saved! Move to the other half & record Part 2.")
                                    }
                                }
                            }
                            isTwinPart2 && twinPart1File != null -> {
                                val p1 = twinPart1File!!
                                val stitched = File(context.cacheDir, "xflox_twin_final_${System.currentTimeMillis()}.mp4")
                                twinStage = TwinCloneStage.COMPOSITING
                                scope.launch {
                                    val ok = TwinCloneCompositor.compositeTwinVideos(
                                        part1File = p1,
                                        part2File = outFile,
                                        outputFile = stitched,
                                        layout = twinLayout,
                                        isLowRamDevice = isLowRamDevice
                                    )
                                    runCatching { p1.delete() }
                                    runCatching { outFile.delete() }
                                    twinPart1File = null
                                    twinPart1FreezeBitmap?.let { if (!it.isRecycled) runCatching { it.recycle() } }
                                    twinPart1FreezeBitmap = null
                                    twinStage = TwinCloneStage.OFF
                                    if (ok) {
                                        capturedIsVideo = true
                                        capturedUri = Uri.fromFile(stitched)
                                    } else {
                                        viewModel.postStatusMessage("Twin Clone merge failed — try shorter clips.")
                                    }
                                }
                            }
                            else -> {
                                capturedIsVideo = true
                                capturedUri = event.outputResults.outputUri
                            }
                        }
                    } else {
                        if (isTwinPart1) twinStage = TwinCloneStage.READY_PART_1
                        if (isTwinPart2) twinStage = TwinCloneStage.READY_PART_2
                        viewModel.postStatusMessage("Recording stopped (${event.error})")
                    }
                }
            }
        }
    }

    val currentPreviewUri = capturedUri
    if (currentPreviewUri != null) {
        CaptureReviewComposer(
            mediaUri = currentPreviewUri,
            isVideo = capturedIsVideo,
            selectedFilter = selectedFilter,
            filterIntensity = filterIntensity,
            selectedCategory = selectedCategory,
            selectedArFilter = selectedArFilter,
            liveFacesFallback = trackedFaces,
            faceArEngine = faceArEngine,
            onSelectCategory = { selectedCategory = it },
            onSelectFilter = { selectedFilter = it },
            onIntensityChange = { filterIntensity = it },
            onSelectArFilter = { selectedArFilter = it },
            destination = destination,
            onSelectDestination = { dest ->
                destination = dest
            },
            storyAudience = storyAudience,
            onSelectStoryAudience = { storyAudience = it },
            caption = caption,
            onCaptionChange = { caption = it.take(220) },
            selectedMusic = selectedMusic,
            onOpenMusicPicker = { showMusicPicker = true },
            onClearMusic = { selectedMusic = null },
            isGeneratingCaption = isGeneratingCaption,
            onGenerateAiCaption = {
                val combinedEffectName = listOfNotNull(
                    selectedFilter.displayName.takeIf { selectedFilter != CameraFilterPreset.ORIGINAL },
                    selectedArFilter.displayName.takeIf { selectedArFilter != ArFaceFilter.NONE }
                ).joinToString(" + ").ifBlank { "Original" }
                viewModel.generateAiCaption(
                    mediaUri = currentPreviewUri,
                    isVideo = capturedIsVideo,
                    destinationLabel = destination.label,
                    filterName = combinedEffectName
                ) { generated ->
                    caption = generated.take(220)
                }
            },
            isBusy = isBusy || isBakingFilter,
            onDiscard = {
                capturedUri = null
                caption = ""
                selectedMusic = null
            },
            onPublish = {
                scope.launch {
                    val hasColorEffect = selectedFilter != CameraFilterPreset.ORIGINAL && filterIntensity > 0.01f
                    val hasArEffect = selectedArFilter != ArFaceFilter.NONE
                    val cleanEffectLabel = listOfNotNull(
                        selectedFilter.displayName.takeIf { hasColorEffect },
                        selectedArFilter.displayName.takeIf { hasArEffect }
                    ).joinToString(" • ").ifBlank { CameraFilterPreset.ORIGINAL.displayName }

                    var uploadUri = currentPreviewUri
                    var publishFilterName = cleanEffectLabel

                    if (hasColorEffect || hasArEffect) {
                        isBakingFilter = true
                        try {
                            if (!capturedIsVideo) {
                                uploadUri = MediaVideoFilterBaker.bakePhotoWithFilterAndAr(
                                    context = context,
                                    sourceUri = currentPreviewUri,
                                    preset = selectedFilter,
                                    intensity = filterIntensity,
                                    arFilter = selectedArFilter,
                                    faceArEngine = faceArEngine,
                                    fallbackFaces = trackedFaces
                                )
                                publishFilterName = "${CameraFilterPreset.BAKED_PREFIX}$cleanEffectLabel"
                            } else {
                                val (bakedVidUri, wasBaked) = MediaVideoFilterBaker.bakeVideoWithFilterAndAr(
                                    context = context,
                                    sourceUri = currentPreviewUri,
                                    preset = selectedFilter,
                                    intensity = filterIntensity,
                                    arFilter = selectedArFilter,
                                    faceArEngine = faceArEngine,
                                    fallbackFaces = trackedFaces
                                )
                                uploadUri = bakedVidUri
                                if (wasBaked) {
                                    publishFilterName = "${CameraFilterPreset.BAKED_PREFIX}$cleanEffectLabel"
                                }
                            }
                        } catch (t: Throwable) {
                            Log.w(CREATE_TAG, "Media filter bake failed, continuing with original URI", t)
                        } finally {
                            isBakingFilter = false
                        }
                    }

                    val targetDest = if (destination == CaptureDestination.REELS && !capturedIsVideo) {
                        CaptureDestination.FEED
                    } else {
                        destination
                    }
                    when (targetDest) {
                        CaptureDestination.FEED -> {
                            viewModel.publishFeedPost(
                                mediaUri = uploadUri,
                                isVideo = capturedIsVideo,
                                caption = caption,
                                filterName = publishFilterName
                            ) {
                                capturedUri = null
                                caption = ""
                                selectedMusic = null
                                onPublished(CaptureDestination.FEED)
                            }
                        }
                        CaptureDestination.REELS -> {
                            viewModel.uploadAndPublishReel(
                                videoUri = uploadUri,
                                caption = caption,
                                filterName = publishFilterName,
                                music = selectedMusic
                            ) {
                                capturedUri = null
                                caption = ""
                                selectedMusic = null
                                onPublished(CaptureDestination.REELS)
                            }
                        }
                        CaptureDestination.STORY -> {
                            viewModel.publishStory(
                                mediaUri = uploadUri,
                                isVideo = capturedIsVideo,
                                caption = caption,
                                filterName = publishFilterName,
                                audience = storyAudience,
                                music = selectedMusic
                            ) {
                                capturedUri = null
                                caption = ""
                                selectedMusic = null
                                onPublished(CaptureDestination.STORY)
                            }
                        }
                    }
                }
            }
        )
        if (showMusicPicker) {
            MusicPickerDialog(
                currentMusic = selectedMusic,
                onSelectMusic = { selectedMusic = it },
                onDismiss = { showMusicPicker = false }
            )
        }
        return
    }

    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // True Edge-to-Edge Full-Screen Camera Viewfinder (Reels / Story / Feed)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF040710), Color(0xFF090F20), Color(0xFF03050B))
                    )
                )
                .clipToBounds()
                .pointerInput(selectedFilter, selectedArFilter, effectDeckMode) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulator = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulator += dragAmount
                            val threshold = 110f
                            if (dragAccumulator <= -threshold) {
                                if (effectDeckMode == StudioEffectDeckMode.AR_LENSES) {
                                    val entries = ArFaceFilter.entries
                                    val nextIdx = (entries.indexOf(selectedArFilter) + 1) % entries.size
                                    selectedArFilter = entries[nextIdx]
                                } else {
                                    val entries = CameraFilterPreset.entries
                                    val nextIdx = (entries.indexOf(selectedFilter) + 1) % entries.size
                                    selectedFilter = entries[nextIdx]
                                }
                                dragAccumulator = 0f
                            } else if (dragAccumulator >= threshold) {
                                if (effectDeckMode == StudioEffectDeckMode.AR_LENSES) {
                                    val entries = ArFaceFilter.entries
                                    val prevIdx = (entries.indexOf(selectedArFilter) - 1 + entries.size) % entries.size
                                    selectedArFilter = entries[prevIdx]
                                } else {
                                    val entries = CameraFilterPreset.entries
                                    val prevIdx = (entries.indexOf(selectedFilter) - 1 + entries.size) % entries.size
                                    selectedFilter = entries[prevIdx]
                                }
                                dragAccumulator = 0f
                            }
                        }
                    )
                }
        ) {
            if (showLiveCameraFeed) {
                AndroidView(
                    factory = { previewView },
                    update = { pv ->
                        applyFilterToPreviewView(pv, selectedFilter, filterIntensity)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .graphicsLayer { alpha = previewAlpha }
                )
            } else {
                // Clean Dark Original Camera Viewfinder when permission pending or synthetic emulator feed detected
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(GlassSurface.copy(alpha = 0.78f))
                            .border(1.dp, GlassBorderLight, RoundedCornerShape(24.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isVideoMode) Icons.Rounded.Videocam else Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = if (!hasCameraPermission) "Allow Camera Access" else "Original Camera Viewfinder",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (!hasCameraPermission) {
                                "Enable Camera & Microphone permission to open live full-screen camera preview."
                            } else if (isEmulatorEnv) {
                                "Emulator virtual camera pattern hidden — pick a photo/video from Gallery to apply filters, or open on a real phone."
                            } else {
                                "Live camera sensor unavailable here — open your device's native camera or retry."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!hasCameraPermission) {
                                Button(
                                    onClick = {
                                        cameraPermissionLauncher.launch(
                                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("grant_camera_permission_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta)
                                ) {
                                    Text("Open Camera", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        if (isEmulatorEnv) {
                                            val visualType = if (destination == CaptureDestination.REELS) {
                                                ActivityResultContracts.PickVisualMedia.VideoOnly
                                            } else {
                                                ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                            }
                                            galleryPicker.launch(PickVisualMediaRequest(visualType))
                                        } else {
                                            launchSystemCamera()
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                                ) {
                                    Text(
                                        text = if (isEmulatorEnv) "Open Gallery" else "System Camera",
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        syntheticColorBarsDetected = false
                                        cameraBindFailed = false
                                        frameVerifiedReal = !isEmulatorEnv
                                        cameraRetryNonce += 1
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    border = BorderStroke(1.dp, GlassBorderLight)
                                ) {
                                    Text("Retry", color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Live AI Magic Green Screen composited output (ML Kit Selfie Segmentation)
            val liveGreenFrame = greenScreenFrame
            val liveWarpFrame = warpedPreviewFrame
            if (showLiveCameraFeed && greenScreenMode != GreenScreenMode.OFF && liveGreenFrame != null && !liveGreenFrame.isRecycled) {
                Image(
                    bitmap = liveGreenFrame.asImageBitmap(),
                    contentDescription = "AI Magic Green Screen preview",
                    contentScale = ContentScale.Crop,
                    colorFilter = selectedFilter.toComposeColorFilter(filterIntensity),
                    modifier = Modifier.fillMaxSize()
                )
            } else if (showLiveCameraFeed && selectedArFilter.requiresBitmapWarp && liveWarpFrame != null && !liveWarpFrame.isRecycled) {
                Image(
                    bitmap = liveWarpFrame.asImageBitmap(),
                    contentDescription = "Live Big Eyes AR warp preview",
                    contentScale = ContentScale.Crop,
                    colorFilter = selectedFilter.toComposeColorFilter(filterIntensity),
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Twin / Clone split divider + transparent freeze-frame preview of Part 1
            TwinCloneViewfinderOverlay(
                stage = twinStage,
                layout = twinLayout,
                part1FreezeBitmap = twinPart1FreezeBitmap
            )

            // Live 60fps Snapchat-style ML Kit AR Face Tracking Overlay
            if (showLiveCameraFeed && frameVerifiedReal && selectedArFilter != ArFaceFilter.NONE) {
                LiveArFaceOverlayCanvas(
                    faces = trackedFaces,
                    arFilter = selectedArFilter,
                    centerCropMatch = true
                )
            }

            if (showLiveCameraFeed && frameVerifiedReal) {
                InstagramFilterAtmosphereOverlay(
                    filter = selectedFilter,
                    intensity = filterIntensity,
                    applyFallbackTint = false
                )
            }

            if (isFinalizingVideo) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = NeonCyan,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Preparing video for filters...",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                    }
                }
            } else if (hasCameraPermission && !cameraBindFailed && !syntheticColorBarsDetected && (!cameraBound || !frameVerifiedReal)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(1.dp, GlassBorderLight.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = NeonCyan,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Opening camera...",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Top Translucent Gradient Protection + Floating Studio HUD
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(1.dp, GlassBorderLight, RoundedCornerShape(999.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CaptureDestination.entries.forEach { dest ->
                        val active = destination == dest
                        val pillColor by animateColorAsState(
                            targetValue = if (active) NeonMagenta else Color.Transparent,
                            label = "destPill"
                        )
                        Box(
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(pillColor)
                                .clickable {
                                    destination = dest
                                    if (dest == CaptureDestination.REELS) {
                                        isVideoMode = true
                                    }
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                                .testTag("create_dest_${dest.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp
                                ),
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    IconButton(
                        onClick = {
                            flashMode = when (flashMode) {
                                ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                                ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                                else -> ImageCapture.FLASH_MODE_OFF
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("camera_flash_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.62f))
                                .border(1.dp, GlassBorderLight, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            val flashIcon = when (flashMode) {
                                ImageCapture.FLASH_MODE_ON -> Icons.Rounded.FlashOn
                                ImageCapture.FLASH_MODE_AUTO -> Icons.Rounded.FlashAuto
                                else -> Icons.Rounded.FlashOff
                            }
                            Icon(
                                imageVector = flashIcon,
                                contentDescription = "Toggle flash",
                                tint = if (flashMode == ImageCapture.FLASH_MODE_OFF) Color.White else NeonOrange,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { useFrontCamera = !useFrontCamera },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("camera_flip_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.62f))
                                .border(1.dp, GlassBorderLight, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = "Flip camera",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    TopProfileCrownButton(
                        onClick = onOpenProfile,
                        testTag = "top_profile_button"
                    )
                }
            }

            // Floating Recording / Active Filter & FX Pill
            if (isRecording) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, NeonDanger, RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    val mins = recordingSeconds / 60
                    val secs = recordingSeconds % 60
                    Text(
                        text = String.format(Locale.US, "REC • %02d:%02d", mins, secs),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = NeonDanger
                    )
                }
            } else {
                Row(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedFilter != CameraFilterPreset.ORIGINAL) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(1.dp, selectedFilter.glowAccent.copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${selectedFilter.displayName} • ${(filterIntensity * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                    if (selectedArFilter != ArFaceFilter.NONE) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black.copy(alpha = 0.62f))
                                .border(1.dp, selectedArFilter.accentColor.copy(alpha = 0.88f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = selectedArFilter.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = selectedArFilter.accentColor,
                                maxLines = 1
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.48f))
                            .border(1.dp, NeonCyan.copy(alpha = 0.42f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (showLiveCameraFeed && frameVerifiedReal) {
                                "AR Studio • ${CameraFilterPreset.entries.size - 1} LUTs"
                            } else {
                                "${CameraFilterPreset.entries.size - 1} LUTs • ${ArFaceFilter.entries.size - 1} AR"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = NeonCyan,
                            maxLines = 1
                        )
                    }
                }
            }

            if (twinStage != TwinCloneStage.OFF) {
                TwinCloneControlsBar(
                    stage = twinStage,
                    layout = twinLayout,
                    onSelectLayout = { twinLayout = it },
                    onResetPart1 = { resetTwinClonePart1() },
                    onCloseTwin = {
                        resetTwinClonePart1()
                        twinStage = TwinCloneStage.OFF
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }

        // Right-edge Floating Pro FX Rail (Twin Clone, AI Green Screen, Beat-Sync)
        CameraProFxRail(
            twinActive = twinStage != TwinCloneStage.OFF,
            greenScreenActive = greenScreenMode != GreenScreenMode.OFF || showGreenScreenPicker,
            onToggleTwin = {
                if (twinStage == TwinCloneStage.OFF) {
                    twinStage = TwinCloneStage.READY_PART_1
                    viewModel.postStatusMessage("Twin Clone ON: Record Part 1 in the highlighted half!")
                } else {
                    resetTwinClonePart1()
                    twinStage = TwinCloneStage.OFF
                }
            },
            onToggleGreenScreen = {
                showGreenScreenPicker = !showGreenScreenPicker
            },
            onOpenBeatSync = {
                if (!isRecording) {
                    showBeatSyncDialog = true
                }
            },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp, bottom = 72.dp)
        )

        // Floating Bottom Filter Studio + Gallery / Shutter / Photo-Video Deck over Full-Screen Viewfinder
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.56f),
                            Color.Black.copy(alpha = 0.84f)
                        )
                    )
                )
                .navigationBarsPadding()
                .padding(top = 18.dp, bottom = 106.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (effectDeckMode == StudioEffectDeckMode.COLOR_LUTS && selectedFilter != CameraFilterPreset.ORIGINAL) {
                FilterIntensitySliderBar(
                    preset = selectedFilter,
                    intensity = filterIntensity,
                    onIntensityChange = { filterIntensity = it }
                )
            }

            if (showGreenScreenPicker) {
                GreenScreenPickerRow(
                    selectedMode = greenScreenMode,
                    onSelectMode = { greenScreenMode = it },
                    onPickCustomPhoto = {
                        greenScreenBgPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioEffectModeSwitcher(
                    deckMode = effectDeckMode,
                    activeFilter = selectedFilter,
                    activeArFilter = selectedArFilter,
                    onSelectDeckMode = { effectDeckMode = it }
                )
                if (effectDeckMode == StudioEffectDeckMode.AR_LENSES) {
                    Text(
                        text = if (trackedFaces.isNotEmpty()) "Face Locked" else "Point at face",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (trackedFaces.isNotEmpty()) selectedArFilter.accentColor else TextSecondary,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }

            if (effectDeckMode == StudioEffectDeckMode.COLOR_LUTS) {
                FilterCategoryTabsRow(
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it }
                )
                FilterCarouselRow(
                    selectedFilter = selectedFilter,
                    selectedCategory = selectedCategory,
                    previewBitmap = null,
                    onSelectFilter = { selectedFilter = it }
                )
            } else {
                ArLensCarouselRow(
                    selectedArFilter = selectedArFilter,
                    onSelectArFilter = { selectedArFilter = it }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Surface(
                        onClick = {
                            val visualType = if (destination == CaptureDestination.REELS) {
                                ActivityResultContracts.PickVisualMedia.VideoOnly
                            } else {
                                ActivityResultContracts.PickVisualMedia.ImageAndVideo
                            }
                            galleryPicker.launch(PickVisualMediaRequest(visualType))
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("create_gallery_button"),
                        shape = RoundedCornerShape(16.dp),
                        color = GlassSurface.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = "Pick from Gallery",
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Gallery",
                                color = TextPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .size(68.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = CircleShape,
                            ambientColor = if (isVideoMode) NeonMagenta else NeonCyan,
                            spotColor = NeonOrange
                        )
                        .clip(CircleShape)
                        .border(
                            width = 3.dp,
                            brush = Brush.linearGradient(
                                listOf(Color(0xFFFF6B00), Color(0xFFFF007F), Color(0xFF00F5FF))
                            ),
                            shape = CircleShape
                        )
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (isRecording) NeonDanger
                            else if (isVideoMode) NeonMagenta
                            else Color.White
                        )
                        .clickable {
                            if (isVideoMode) toggleVideoRecording() else takePhoto()
                        }
                        .testTag("camera_shutter_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isRecording) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "Stop recording",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    } else if (isVideoMode) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = "Record video",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Surface(
                        onClick = {
                            if (!isRecording) {
                                isVideoMode = !isVideoMode
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("capture_mode_toggle"),
                        shape = RoundedCornerShape(16.dp),
                        color = GlassSurface.copy(alpha = 0.88f),
                        border = BorderStroke(
                            1.dp,
                            if (isVideoMode) NeonMagenta.copy(alpha = 0.75f) else NeonOrange.copy(alpha = 0.75f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isVideoMode) Icons.Rounded.Videocam else Icons.Rounded.CameraAlt,
                                contentDescription = "Switch Photo or Video mode",
                                tint = if (isVideoMode) NeonMagenta else NeonOrange,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isVideoMode) "Video" else "Photo",
                                color = TextPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBeatSyncDialog) {
        BeatSyncDialog(
            selectedMusic = selectedMusic,
            isLowRamDevice = isLowRamDevice,
            onOpenMusicPicker = { showMusicPicker = true },
            onClearMusic = { selectedMusic = null },
            onVideoReady = { outFile ->
                showBeatSyncDialog = false
                capturedIsVideo = true
                capturedUri = Uri.fromFile(outFile)
                viewModel.postStatusMessage("Beat-Sync video ready! Add caption & post.")
            },
            onError = { msg -> viewModel.postStatusMessage(msg) },
            onDismiss = { showBeatSyncDialog = false }
        )
    }

    if (showMusicPicker) {
        MusicPickerDialog(
            currentMusic = selectedMusic,
            onSelectMusic = { selectedMusic = it },
            onDismiss = { showMusicPicker = false }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun CaptureReviewComposer(
    mediaUri: Uri,
    isVideo: Boolean,
    selectedFilter: CameraFilterPreset,
    filterIntensity: Float,
    selectedCategory: FilterCategory,
    selectedArFilter: ArFaceFilter,
    liveFacesFallback: List<TrackedFaceState>,
    faceArEngine: FaceArEngine,
    onSelectCategory: (FilterCategory) -> Unit,
    onSelectFilter: (CameraFilterPreset) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onSelectArFilter: (ArFaceFilter) -> Unit,
    destination: CaptureDestination,
    onSelectDestination: (CaptureDestination) -> Unit,
    storyAudience: String,
    onSelectStoryAudience: (String) -> Unit,
    caption: String,
    onCaptionChange: (String) -> Unit,
    selectedMusic: MusicAttachment?,
    onOpenMusicPicker: () -> Unit,
    onClearMusic: () -> Unit,
    isGeneratingCaption: Boolean,
    onGenerateAiCaption: () -> Unit,
    isBusy: Boolean,
    onDiscard: () -> Unit,
    onPublish: () -> Unit
) {
    val context = LocalContext.current
    var reviewThumbnail by remember(mediaUri) { mutableStateOf<ImageBitmap?>(null) }
    var reviewFaces by remember(mediaUri) { mutableStateOf(liveFacesFallback) }
    var reviewWarpedBitmap by remember(mediaUri) { mutableStateOf<Bitmap?>(null) }
    var reviewDeckMode by remember {
        mutableStateOf(
            if (selectedArFilter != ArFaceFilter.NONE && selectedFilter == CameraFilterPreset.ORIGINAL) {
                StudioEffectDeckMode.AR_LENSES
            } else {
                StudioEffectDeckMode.COLOR_LUTS
            }
        )
    }

    val supportsMusic = destination == CaptureDestination.STORY || (destination == CaptureDestination.REELS && isVideo)
    val musicAudioUrl = selectedMusic?.audioUrlOrUri.orEmpty()
    if (supportsMusic && musicAudioUrl.isNotBlank()) {
        val musicPlayer = remember(musicAudioUrl) {
            com.arshfaris.xflox.media.DevicePerformanceOptimizer.buildExoPlayer(context).apply {
                repeatMode = Player.REPEAT_MODE_ONE
                setMediaItem(MediaItem.fromUri(Uri.parse(musicAudioUrl)))
                prepare()
                playWhenReady = true
            }
        }
        DisposableEffect(musicPlayer) {
            onDispose {
                runCatching { musicPlayer.stop() }
                runCatching { musicPlayer.release() }
            }
        }
    }

    LaunchedEffect(mediaUri, isVideo) {
        reviewThumbnail = loadReviewThumbnail(context, mediaUri, isVideo)
        if (!isVideo) {
            val detected = withContext(Dispatchers.Default) {
                val bmp = loadOrientedBitmap(context, mediaUri) ?: return@withContext emptyList()
                try {
                    faceArEngine.detectFacesBlocking(bmp, useAccurate = true)
                } finally {
                    bmp.recycle()
                }
            }
            if (detected.isNotEmpty()) {
                reviewFaces = detected
            }
        } else if (reviewFaces.isEmpty()) {
            val probed = withContext(Dispatchers.Default) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, mediaUri)
                    val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (frame != null) {
                        val faces = faceArEngine.detectFacesBlocking(frame, useAccurate = false)
                        frame.recycle()
                        faces
                    } else emptyList()
                } catch (_: Throwable) {
                    emptyList()
                } finally {
                    runCatching { retriever.release() }
                }
            }
            if (probed.isNotEmpty()) {
                reviewFaces = probed
            }
        }
    }

    LaunchedEffect(mediaUri, isVideo, selectedArFilter, reviewFaces) {
        if (!isVideo && selectedArFilter.requiresBitmapWarp && reviewFaces.isNotEmpty()) {
            reviewWarpedBitmap = withContext(Dispatchers.Default) {
                val bmp = loadOrientedBitmap(context, mediaUri) ?: return@withContext null
                try {
                    val maxDim = 960
                    val scale = minOf(1f, maxDim.toFloat() / maxOf(bmp.width, bmp.height).coerceAtLeast(1))
                    val scaled = if (scale < 0.99f) {
                        Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true).also {
                            if (it !== bmp) bmp.recycle()
                        }
                    } else {
                        bmp
                    }
                    ArFaceCanvasRenderer.applyBigEyesWarpToBitmap(scaled, reviewFaces).also {
                        scaled.recycle()
                    }
                } catch (_: Throwable) {
                    null
                }
            }
        } else {
            reviewWarpedBitmap = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicBgTop)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onDiscard,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("review_discard_button"),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, GlassBorderLight),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.58f)
                )
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.size(6.dp))
                Text("Retake", color = Color.White)
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(1.dp, selectedFilter.glowAccent, RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                val activeTag = listOfNotNull(
                    selectedFilter.displayName.takeIf { selectedFilter != CameraFilterPreset.ORIGINAL },
                    selectedArFilter.shortLabel.takeIf { selectedArFilter != ArFaceFilter.NONE }
                ).joinToString(" • ").ifBlank { CameraFilterPreset.ORIGINAL.displayName }
                Text(
                    text = activeTag,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = selectedFilter.glowAccent,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 10.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF060A15))
                .border(1.dp, GlassBorderLight.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                .clipToBounds()
        ) {
            if (isVideo) {
                val player = remember(mediaUri) {
                    com.arshfaris.xflox.media.DevicePerformanceOptimizer.buildExoPlayer(context).apply {
                        repeatMode = Player.REPEAT_MODE_ONE
                        setMediaItem(MediaItem.fromUri(mediaUri))
                        prepare()
                        playWhenReady = true
                    }
                }
                LaunchedEffect(player, supportsMusic, musicAudioUrl) {
                    player.volume = if (supportsMusic && musicAudioUrl.isNotBlank()) 0.2f else 1f
                }
                DisposableEffect(player) {
                    onDispose { player.release() }
                }
                FilteredVideoPlayerView(
                    exoPlayer = player,
                    filter = selectedFilter,
                    intensity = filterIntensity,
                    modifier = Modifier.fillMaxSize()
                )
                LiveArFaceOverlayCanvas(
                    faces = reviewFaces,
                    arFilter = selectedArFilter,
                    centerCropMatch = true
                )
                InstagramFilterAtmosphereOverlay(filter = selectedFilter, intensity = filterIntensity)
            } else {
                val warpBmp = reviewWarpedBitmap
                if (warpBmp != null && !warpBmp.isRecycled) {
                    Image(
                        bitmap = warpBmp.asImageBitmap(),
                        contentDescription = "Captured preview",
                        contentScale = ContentScale.Crop,
                        colorFilter = selectedFilter.toComposeColorFilter(filterIntensity),
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AsyncImage(
                        model = mediaUri,
                        contentDescription = "Captured preview",
                        contentScale = ContentScale.Crop,
                        colorFilter = selectedFilter.toComposeColorFilter(filterIntensity),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                LiveArFaceOverlayCanvas(
                    faces = reviewFaces,
                    arFilter = selectedArFilter,
                    centerCropMatch = true
                )
                InstagramFilterAtmosphereOverlay(filter = selectedFilter, intensity = filterIntensity)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(top = 10.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (reviewDeckMode == StudioEffectDeckMode.COLOR_LUTS && selectedFilter != CameraFilterPreset.ORIGINAL) {
                FilterIntensitySliderBar(
                    preset = selectedFilter,
                    intensity = filterIntensity,
                    onIntensityChange = onIntensityChange
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                StudioEffectModeSwitcher(
                    deckMode = reviewDeckMode,
                    activeFilter = selectedFilter,
                    activeArFilter = selectedArFilter,
                    onSelectDeckMode = { reviewDeckMode = it },
                    modifier = Modifier.align(Alignment.CenterStart)
                )
            }

            if (reviewDeckMode == StudioEffectDeckMode.COLOR_LUTS) {
                FilterCategoryTabsRow(
                    selectedCategory = selectedCategory,
                    onSelectCategory = onSelectCategory
                )
                FilterCarouselRow(
                    selectedFilter = selectedFilter,
                    selectedCategory = selectedCategory,
                    previewBitmap = reviewThumbnail,
                    onSelectFilter = onSelectFilter
                )
            } else {
                ArLensCarouselRow(
                    selectedArFilter = selectedArFilter,
                    onSelectArFilter = onSelectArFilter
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CaptureDestination.entries.forEach { dest ->
                    val enabledForMedia = dest != CaptureDestination.REELS || isVideo
                    val selected = destination == dest && enabledForMedia
                    OutlinedButton(
                        enabled = enabledForMedia,
                        onClick = { onSelectDestination(dest) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("review_dest_${dest.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.2.dp,
                            if (selected) NeonCyan else GlassBorderLight
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) NeonCyan.copy(alpha = 0.18f) else GlassSurface.copy(alpha = 0.6f)
                        )
                    ) {
                        Text(
                            text = dest.label,
                            color = if (selected) NeonCyan else TextSecondary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            if (destination == CaptureDestination.STORY) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isPublic = storyAudience != "CLOSE_FRIENDS"
                    OutlinedButton(
                        onClick = { onSelectStoryAudience("PUBLIC") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("story_audience_everyone"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (isPublic) NeonCyan else GlassBorderLight),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isPublic) NeonCyan.copy(alpha = 0.16f) else GlassSurface.copy(alpha = 0.55f)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (isPublic) NeonCyan else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Everyone",
                            color = if (isPublic) NeonCyan else TextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    val closeColor = Color(0xFF10B981)
                    OutlinedButton(
                        onClick = { onSelectStoryAudience("CLOSE_FRIENDS") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("story_audience_close_friends"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (!isPublic) closeColor else GlassBorderLight),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (!isPublic) closeColor.copy(alpha = 0.2f) else GlassSurface.copy(alpha = 0.55f)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = if (!isPublic) closeColor else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Close Friends",
                            color = if (!isPublic) closeColor else TextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            if (supportsMusic) {
                Surface(
                    onClick = onOpenMusicPicker,
                    shape = RoundedCornerShape(16.dp),
                    color = if (selectedMusic != null) NeonMagenta.copy(alpha = 0.20f) else GlassSurface.copy(alpha = 0.72f),
                    border = BorderStroke(
                        1.1.dp,
                        if (selectedMusic != null) Brush.horizontalGradient(listOf(NeonCyan, NeonMagenta))
                        else Brush.horizontalGradient(listOf(GlassBorderLight, GlassBorderLight))
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .heightIn(min = 48.dp)
                        .testTag("create_add_music_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = "Add Music",
                            tint = if (selectedMusic != null) NeonCyan else NeonMagenta,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (selectedMusic != null) {
                                "${selectedMusic.title} • ${selectedMusic.artist}"
                            } else {
                                "Add Music (Gallery Audio / Online)"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedMusic != null) {
                            IconButton(
                                onClick = onClearMusic,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove music",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = onCaptionChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_caption_input"),
                    placeholder = { Text("Write a caption for ${destination.label}...", color = TextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonMagenta,
                        unfocusedBorderColor = GlassBorderLight,
                        focusedContainerColor = GlassSurface.copy(alpha = 0.8f),
                        unfocusedContainerColor = GlassSurface.copy(alpha = 0.6f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Surface(
                    onClick = { if (!isGeneratingCaption) onGenerateAiCaption() },
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("ai_generate_caption_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = NeonMagenta.copy(alpha = 0.22f),
                    border = BorderStroke(1.2.dp, Brush.linearGradient(listOf(NeonCyan, NeonMagenta)))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isGeneratingCaption) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = NeonCyan,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Generate AI caption and hashtags",
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = if (isGeneratingCaption) "AI..." else "AI",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }

            Button(
                enabled = !isBusy,
                onClick = onPublish,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .heightIn(min = 54.dp)
                    .testTag("publish_creation_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .background(XfloxPrimaryButtonGradient, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = Color.White)
                            val targetLabel = if (destination == CaptureDestination.REELS && !isVideo) {
                                "Feed"
                            } else {
                                destination.label
                            }
                            Text(
                                text = "Publish to $targetLabel",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun findTextureView(view: View): TextureView? {
    if (view is TextureView) return view
    if (view is ViewGroup) {
        for (i in 0 until view.childCount) {
            findTextureView(view.getChildAt(i))?.let { return it }
        }
    }
    return null
}

private fun applyFilterToPreviewView(
    previewView: PreviewView,
    filter: CameraFilterPreset,
    intensity: Float
) {
    val textureView = findTextureView(previewView) ?: return
    if (filter == CameraFilterPreset.ORIGINAL || intensity <= 0.01f) {
        textureView.setLayerType(View.LAYER_TYPE_NONE, null)
    } else {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(filter.scaledMatrixValues(intensity))
        }
        textureView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
    }
}

internal enum class CameraFrameQuality {
    REAL_SCENE,
    BLANK_OR_PENDING,
    SYNTHETIC_PATTERN
}

internal fun isRunningOnEmulator(): Boolean {
    val fingerprint = Build.FINGERPRINT.orEmpty().lowercase(Locale.US)
    val model = Build.MODEL.orEmpty().lowercase(Locale.US)
    val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.US)
    val hardware = Build.HARDWARE.orEmpty().lowercase(Locale.US)
    val product = Build.PRODUCT.orEmpty().lowercase(Locale.US)
    return fingerprint.startsWith("generic") ||
        fingerprint.startsWith("unknown") ||
        model.contains("emulator") ||
        model.contains("android sdk") ||
        model.contains("sdk_gphone") ||
        manufacturer.contains("genymotion") ||
        hardware.contains("goldfish") ||
        hardware.contains("ranchu") ||
        product.contains("sdk_gphone") ||
        product.contains("emulator")
}

internal fun analyzeCameraPixels(
    width: Int,
    height: Int,
    strictEmulatorChecks: Boolean,
    pixelAt: (x: Int, y: Int) -> Int
): CameraFrameQuality {
    if (width < 32 || height < 32) return CameraFrameQuality.BLANK_OR_PENDING

    // 1. Sample dense grid for global contrast, pixel flatness (no sensor grain), and yellow/green test blocks
    val gridCols = 20
    val gridRows = 26
    val step = 2
    var minGlobalR = 255
    var maxGlobalR = 0
    var minGlobalG = 255
    var maxGlobalG = 0
    var minGlobalB = 255
    var maxGlobalB = 0

    var totalLocalPairs = 0
    var flatLocalPairs = 0
    var sharpGridEdges = 0
    var yellowGreenBlockSamples = 0
    var totalSamples = 0
    val rowAvg = IntArray(gridCols * 3)

    for (ry in 0 until gridRows) {
        val y = ((0.06f + 0.88f * ry / gridRows) * height).toInt().coerceIn(0, height - step - 1)
        var prevR = -1
        var prevG = -1
        var prevB = -1
        for (cx in 0 until gridCols) {
            val x = ((0.06f + 0.88f * cx / gridCols) * width).toInt().coerceIn(0, width - step - 1)
            val p1 = pixelAt(x, y)
            val r1 = (p1 ushr 16) and 0xFF
            val g1 = (p1 ushr 8) and 0xFF
            val b1 = p1 and 0xFF

            val pRight = pixelAt(x + step, y)
            val rR = (pRight ushr 16) and 0xFF
            val gR = (pRight ushr 8) and 0xFF
            val bR = pRight and 0xFF

            val pDown = pixelAt(x, y + step)
            val rD = (pDown ushr 16) and 0xFF
            val gD = (pDown ushr 8) and 0xFF
            val bD = pDown and 0xFF

            if (abs(r1 - rR) + abs(g1 - gR) + abs(b1 - bR) <= 4) flatLocalPairs++
            if (abs(r1 - rD) + abs(g1 - gD) + abs(b1 - bD) <= 4) flatLocalPairs++
            totalLocalPairs += 2

            if (r1 < minGlobalR) minGlobalR = r1
            if (r1 > maxGlobalR) maxGlobalR = r1
            if (g1 < minGlobalG) minGlobalG = g1
            if (g1 > maxGlobalG) maxGlobalG = g1
            if (b1 < minGlobalB) minGlobalB = b1
            if (b1 > maxGlobalB) maxGlobalB = b1

            if (prevR >= 0 && (abs(r1 - prevR) + abs(g1 - prevG) + abs(b1 - prevB)) >= 60) {
                sharpGridEdges++
            }
            if (ry > 0) {
                val base = cx * 3
                val upDiff = abs(r1 - rowAvg[base]) + abs(g1 - rowAvg[base + 1]) + abs(b1 - rowAvg[base + 2])
                if (upDiff >= 60) sharpGridEdges++
            }
            rowAvg[cx * 3] = r1
            rowAvg[cx * 3 + 1] = g1
            rowAvg[cx * 3 + 2] = b1
            prevR = r1
            prevG = g1
            prevB = b1

            // Detect saturated yellow, green, cyan, or magenta emulator test-block patches
            val isSyntheticYellow = r1 >= 185 && g1 >= 185 && b1 <= 95
            val isSyntheticGreen = g1 >= 145 && r1 <= 120 && b1 <= 120 && (g1 - maxOf(r1, b1)) >= 45
            val isSyntheticYellowGreen = g1 >= 150 && r1 >= 115 && b1 <= 90 && (g1 - b1) >= 85
            if (isSyntheticYellow || isSyntheticGreen || isSyntheticYellowGreen) {
                yellowGreenBlockSamples++
            }
            totalSamples++
        }
    }

    val maxGlobalDiff = maxOf(
        maxGlobalR - minGlobalR,
        maxGlobalG - minGlobalG,
        maxGlobalB - minGlobalB
    )
    if (maxGlobalDiff <= 8) {
        return CameraFrameQuality.BLANK_OR_PENDING
    }

    val flatRatio = flatLocalPairs.toFloat() / totalLocalPairs.coerceAtLeast(1)
    val yellowGreenRatio = yellowGreenBlockSamples.toFloat() / totalSamples.coerceAtLeast(1)

    // 2. Classic vertical SMPTE color bars
    val colCount = 14
    val ySamples = floatArrayOf(0.20f, 0.38f, 0.55f, 0.72f)
    var uniformColumns = 0
    var sharpHorizontalSteps = 0
    var prevColR = -1
    var prevColG = -1
    var prevColB = -1

    for (i in 0 until colCount) {
        val x = ((i + 0.5f) / colCount * width).toInt().coerceIn(0, width - 1)
        var minR = 255; var maxR = 0
        var minG = 255; var maxG = 0
        var minB = 255; var maxB = 0
        var sumR = 0; var sumG = 0; var sumB = 0

        for (yf in ySamples) {
            val y = (yf * height).toInt().coerceIn(0, height - 1)
            val px = pixelAt(x, y)
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            if (r < minR) minR = r; if (r > maxR) maxR = r
            if (g < minG) minG = g; if (g > maxG) maxG = g
            if (b < minB) minB = b; if (b > maxB) maxB = b
            sumR += r; sumG += g; sumB += b
        }

        if (maxOf(maxR - minR, maxG - minG, maxB - minB) <= 12) {
            uniformColumns++
        }

        val avgR = sumR / ySamples.size
        val avgG = sumG / ySamples.size
        val avgB = sumB / ySamples.size
        if (prevColR >= 0 && (abs(avgR - prevColR) + abs(avgG - prevColG) + abs(avgB - prevColB)) >= 60) {
            sharpHorizontalSteps++
        }
        prevColR = avgR; prevColG = avgG; prevColB = avgB
    }
    if (uniformColumns >= 10 && sharpHorizontalSteps >= 4) {
        return CameraFrameQuality.SYNTHETIC_PATTERN
    }

    // 3. Horizontal color bars
    val rowCount = 14
    val xSamples = floatArrayOf(0.20f, 0.38f, 0.55f, 0.72f)
    var uniformRows = 0
    var sharpVerticalSteps = 0
    var prevRowR = -1
    var prevRowG = -1
    var prevRowB = -1

    for (i in 0 until rowCount) {
        val y = ((i + 0.5f) / rowCount * height).toInt().coerceIn(0, height - 1)
        var minR = 255; var maxR = 0
        var minG = 255; var maxG = 0
        var minB = 255; var maxB = 0
        var sumR = 0; var sumG = 0; var sumB = 0

        for (xf in xSamples) {
            val x = (xf * width).toInt().coerceIn(0, width - 1)
            val px = pixelAt(x, y)
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            if (r < minR) minR = r; if (r > maxR) maxR = r
            if (g < minG) minG = g; if (g > maxG) maxG = g
            if (b < minB) minB = b; if (b > maxB) maxB = b
            sumR += r; sumG += g; sumB += b
        }

        if (maxOf(maxR - minR, maxG - minG, maxB - minB) <= 12) {
            uniformRows++
        }

        val avgR = sumR / xSamples.size
        val avgG = sumG / xSamples.size
        val avgB = sumB / xSamples.size
        if (prevRowR >= 0 && (abs(avgR - prevRowR) + abs(avgG - prevRowG) + abs(avgB - prevRowB)) >= 60) {
            sharpVerticalSteps++
        }
        prevRowR = avgR; prevRowG = avgG; prevRowB = avgB
    }
    if (uniformRows >= 10 && sharpVerticalSteps >= 3) {
        return CameraFrameQuality.SYNTHETIC_PATTERN
    }

    // 4. Flat synthetic block / VirtualScene yellow-green test pattern detection
    if (flatRatio >= 0.78f && maxGlobalDiff >= 95 && sharpGridEdges >= 4) {
        return CameraFrameQuality.SYNTHETIC_PATTERN
    }
    if (strictEmulatorChecks) {
        val flatBlocks = flatRatio >= 0.48f && maxGlobalDiff >= 65 && sharpGridEdges >= 2
        val yellowGreenGrid = yellowGreenRatio >= 0.14f && flatRatio >= 0.35f
        val checkerBlocks = sharpGridEdges >= 6 && flatRatio >= 0.30f && maxGlobalDiff >= 90
        if (flatBlocks || yellowGreenGrid || checkerBlocks) {
            return CameraFrameQuality.SYNTHETIC_PATTERN
        }
    }

    return CameraFrameQuality.REAL_SCENE
}

private fun analyzeCameraBitmap(bitmap: Bitmap, strictEmulatorChecks: Boolean): CameraFrameQuality {
    return analyzeCameraPixels(
        width = bitmap.width,
        height = bitmap.height,
        strictEmulatorChecks = strictEmulatorChecks,
        pixelAt = { x, y -> bitmap.getPixel(x, y) }
    )
}


private suspend fun recordStudioVideoMp4(
    context: Context,
    durationSeconds: Long,
    mirrorHorizontal: Boolean
): Uri? = withContext(Dispatchers.Default) {
    val width = 360
    val height = 640
    val fps = 20
    val totalFrames = (durationSeconds.coerceIn(2L, 10L) * fps).toInt()
    val outFile = File(context.cacheDir, "xflox_studio_video_${System.currentTimeMillis()}.mp4")
    var sourceBmp: Bitmap? = null
    var codec: MediaCodec? = null
    var muxer: MediaMuxer? = null
    var inputSurface: android.view.Surface? = null
    var muxerStarted = false

    try {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        sourceBmp = BitmapFactory.decodeResource(
            context.resources,
            R.drawable.img_camera_studio_preview_1797743656573,
            opts
        ) ?: return@withContext null

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
            )
            setInteger(MediaFormat.KEY_BIT_RATE, 1_400_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
            configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = createInputSurface()
            start()
        }
        muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        val bufferInfo = MediaCodec.BufferInfo()
        var videoTrackIndex = -1
        var lastPtsUs = -1L
        val frameDurationUs = 1_000_000L / fps
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val matrix = Matrix()
        val baseScale = maxOf(
            width.toFloat() / sourceBmp.width.coerceAtLeast(1),
            height.toFloat() / sourceBmp.height.coerceAtLeast(1)
        )

        fun drainEncoder(endOfStream: Boolean) {
            val encoder = codec
            val m = muxer
            if (endOfStream) {
                encoder.signalEndOfInputStream()
            }
            while (true) {
                val outIndex = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                    }
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            videoTrackIndex = m.addTrack(encoder.outputFormat)
                            m.start()
                            muxerStarted = true
                        }
                    }
                    outIndex >= 0 -> {
                        val encodedData = encoder.getOutputBuffer(outIndex)
                        if (encodedData != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                            bufferInfo.size > 0 && muxerStarted && videoTrackIndex >= 0
                        ) {
                            if (bufferInfo.presentationTimeUs <= lastPtsUs) {
                                bufferInfo.presentationTimeUs = lastPtsUs + frameDurationUs
                            }
                            lastPtsUs = bufferInfo.presentationTimeUs
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            m.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }
        }

        val surface = inputSurface ?: return@withContext null
        for (frame in 0 until totalFrames) {
            drainEncoder(false)
            val progress = frame.toFloat() / totalFrames.coerceAtLeast(1)
            val kenBurnsZoom = 1.0f + 0.08f * kotlin.math.sin(progress * Math.PI).toFloat()
            val scale = baseScale * kenBurnsZoom

            val canvas = surface.lockCanvas(null)
            try {
                canvas.drawColor(android.graphics.Color.BLACK)
                matrix.reset()
                matrix.postTranslate(-sourceBmp.width / 2f, -sourceBmp.height / 2f)
                matrix.postScale(if (mirrorHorizontal) -scale else scale, scale)
                matrix.postTranslate(width / 2f, height / 2f)
                canvas.drawBitmap(sourceBmp, matrix, paint)
            } finally {
                surface.unlockCanvasAndPost(canvas)
            }
            Thread.sleep(6L)
        }
        drainEncoder(true)

        if (outFile.exists() && outFile.length() > 1024L) {
            Uri.fromFile(outFile)
        } else {
            outFile.delete()
            null
        }
    } catch (e: Exception) {
        Log.w(CREATE_TAG, "Studio video encoding failed", e)
        runCatching { outFile.delete() }
        null
    } finally {
        runCatching { inputSurface?.release() }
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        runCatching { if (muxerStarted) muxer?.stop() }
        runCatching { muxer?.release() }
        runCatching { sourceBmp?.recycle() }
    }
}

private suspend fun loadReviewThumbnail(context: Context, uri: Uri, isVideo: Boolean): ImageBitmap? =
    withContext(Dispatchers.IO) {
        if (isVideo) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?.let { frame ->
                        val scaled = Bitmap.createScaledBitmap(frame, 180, 180, true)
                        if (scaled !== frame) frame.recycle()
                        scaled.asImageBitmap()
                    }
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        } else {
            try {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                }
            } catch (_: Exception) {
                null
            }
        }
    }
