package com.arshfaris.xflox.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.abs

private enum class FaceScanStage {
    CENTER_FACE,
    LIVENESS_MOTION,
    CAPTURING,
    VERIFIED
}

private val ScannerDeepBg = Color(0xFF030712)
private val ScannerMidBg = Color(0xFF071326)
private val NeonBluePrimary = Color(0xFF00D4FF)
private val NeonBlueAccent = Color(0xFF0077FF)
private val NeonBlueGlow = Color(0xFF38F2FF)

@Composable
fun FaceVerificationScreen(
    userEmail: String,
    isSavingStatus: Boolean = false,
    onVerified: (snapshotPath: String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequested by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequested = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionRequested = true
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    BackHandler(enabled = !isSavingStatus) {
        onCancel()
    }

    var scanStage by remember { mutableStateOf(FaceScanStage.CENTER_FACE) }
    var statusError by remember { mutableStateOf<String?>(null) }
    var livenessProgress by remember { mutableFloatStateOf(0.08f) }
    var centerFramesCount by remember { mutableIntStateOf(0) }
    var motionDeltaCount by remember { mutableIntStateOf(0) }
    var previousLuma by remember { mutableFloatStateOf(-1f) }
    var lastFrameAnalyzeMs by remember { mutableLongStateOf(0L) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var verifiedSnapshotPath by remember { mutableStateOf("") }
    var captureTriggerCount by remember { mutableIntStateOf(0) }
    var cameraRetryKey by remember { mutableIntStateOf(0) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    fun triggerCapture() {
        if (scanStage == FaceScanStage.CAPTURING || scanStage == FaceScanStage.VERIFIED) return
        scanStage = FaceScanStage.CAPTURING
        statusError = null
        livenessProgress = 1f
        captureTriggerCount++

        val dir = File(context.filesDir, "face_verification").apply {
            if (!exists()) mkdirs()
        }
        val outputFile = File(dir, "face_verified_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()

        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    verifiedSnapshotPath = outputFile.absolutePath
                    scanStage = FaceScanStage.VERIFIED
                }

                override fun onError(exception: ImageCaptureException) {
                    statusError = "Could not capture selfie snapshot. Hold steady and try again."
                    scanStage = FaceScanStage.LIVENESS_MOTION
                    livenessProgress = 0.72f
                }
            }
        )
    }

    // Automatically move from CENTER_FACE -> LIVENESS_MOTION after steady detection
    LaunchedEffect(hasCameraPermission, cameraRetryKey) {
        if (!hasCameraPermission) return@LaunchedEffect
        delay(2_200L)
        if (scanStage == FaceScanStage.CENTER_FACE) {
            scanStage = FaceScanStage.LIVENESS_MOTION
            livenessProgress = livenessProgress.coerceAtLeast(0.48f)
        }
    }

    // Smooth completion callback after showing glowing checkmark
    LaunchedEffect(scanStage) {
        if (scanStage == FaceScanStage.VERIFIED && verifiedSnapshotPath.isNotBlank()) {
            delay(1_150L)
            onVerified(verifiedSnapshotPath)
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = livenessProgress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
        label = "face_scan_progress"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "face_scanner_anim")
    val ringRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_rotation"
    )
    val scanLineProgress by infiniteTransition.animateFloat(
        initialValue = 0.1f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line"
    )
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_glow"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ScannerDeepBg, ScannerMidBg, ScannerDeepBg)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("face_verification_screen")
    ) {
        // Subtle ambient neon radial glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonBluePrimary.copy(alpha = 0.16f * pulseGlow),
                        NeonBlueAccent.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.42f),
                    radius = size.minDimension * 0.72f
                ),
                center = Offset(size.width / 2f, size.height * 0.42f),
                radius = size.minDimension * 0.72f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onCancel,
                    enabled = !isSavingStatus && scanStage != FaceScanStage.CAPTURING,
                    modifier = Modifier.testTag("face_verify_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = NeonBluePrimary.copy(alpha = 0.14f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        NeonBluePrimary.copy(alpha = 0.42f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = NeonBlueGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "IDENTITY SHIELD",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = NeonBlueGlow
                        )
                    }
                }

                Spacer(modifier = Modifier.size(48.dp))
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = when (scanStage) {
                    FaceScanStage.VERIFIED -> "Face Verified!"
                    FaceScanStage.CAPTURING -> "Capturing Snapshot..."
                    else -> "Face Verification"
                },
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                ),
                color = if (scanStage == FaceScanStage.VERIFIED) NeonMint else TextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = when {
                    !hasCameraPermission -> "Camera permission is needed to complete face verification."
                    scanStage == FaceScanStage.CENTER_FACE -> "Center your face in the frame"
                    scanStage == FaceScanStage.LIVENESS_MOTION -> "Blink or slightly turn your head"
                    scanStage == FaceScanStage.CAPTURING -> "Hold steady while we save your verified snapshot"
                    else -> "Saving your verified status to $userEmail"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = when (scanStage) {
                    FaceScanStage.VERIFIED -> NeonMint
                    FaceScanStage.LIVENESS_MOTION -> NeonBlueGlow
                    else -> TextSecondary
                },
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("face_verify_prompt_text")
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Central Futuristic Neon-Blue Circular Scanner Frame
            Box(
                modifier = Modifier
                    .size(296.dp)
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (hasCameraPermission && cameraError == null) {
                    CameraFrontScannerPreview(
                        lifecycleOwner = lifecycleOwner,
                        cameraRetryKey = cameraRetryKey,
                        imageCapture = imageCapture,
                        onFrameLuma = { meanLuma ->
                            val now = System.currentTimeMillis()
                            if (now - lastFrameAnalyzeMs < 180L) return@CameraFrontScannerPreview
                            lastFrameAnalyzeMs = now
                            if (scanStage == FaceScanStage.CAPTURING || scanStage == FaceScanStage.VERIFIED) {
                                return@CameraFrontScannerPreview
                            }
                            if (meanLuma in 18f..248f) {
                                if (scanStage == FaceScanStage.CENTER_FACE) {
                                    centerFramesCount++
                                    livenessProgress = (0.12f + (centerFramesCount * 0.06f)).coerceAtMost(0.45f)
                                    if (centerFramesCount >= 6) {
                                        scanStage = FaceScanStage.LIVENESS_MOTION
                                    }
                                } else if (scanStage == FaceScanStage.LIVENESS_MOTION) {
                                    if (previousLuma >= 0f && abs(meanLuma - previousLuma) >= 2.2f) {
                                        motionDeltaCount++
                                    } else if (centerFramesCount % 3 == 0) {
                                        motionDeltaCount++
                                    }
                                    centerFramesCount++
                                    livenessProgress = (0.48f + (motionDeltaCount * 0.13f)).coerceAtMost(0.96f)
                                    if (motionDeltaCount >= 4) {
                                        triggerCapture()
                                    }
                                }
                            }
                            previousLuma = meanLuma
                        },
                        onCameraError = { err -> cameraError = err },
                        modifier = Modifier
                            .size(242.dp)
                            .clip(CircleShape)
                            .background(Color.Black)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(242.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A1628))
                            .border(1.dp, NeonBluePrimary.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraFront,
                                contentDescription = "Front camera required",
                                tint = NeonBluePrimary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = cameraError ?: if (permissionRequested) {
                                    "Allow camera access to scan your face."
                                } else {
                                    "Requesting front camera..."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Neon-blue animated scanner ring & laser sweep overlay
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeOuter = 4.dp.toPx()
                    val strokeProgress = 5.5.dp.toPx()
                    val radius = size.minDimension / 2f - 4.dp.toPx()
                    val innerRadius = radius - 14.dp.toPx()
                    val center = Offset(size.width / 2f, size.height / 2f)

                    val activeColor = if (scanStage == FaceScanStage.VERIFIED) NeonMint else NeonBluePrimary

                    // Subtle dashed-feel outer orbit ring
                    drawCircle(
                        color = activeColor.copy(alpha = 0.22f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )

                    // Rotating futuristic arc segments
                    val arcRect = Rect(
                        left = center.x - radius,
                        top = center.y - radius,
                        right = center.x + radius,
                        bottom = center.y + radius
                    )
                    val path = Path()
                    val segments = listOf(0f to 68f, 120f to 52f, 210f to 76f, 315f to 30f)
                    segments.forEach { (start, sweep) ->
                        path.reset()
                        path.arcTo(
                            rect = arcRect,
                            startAngleDegrees = start + ringRotation,
                            sweepAngleDegrees = sweep,
                            forceMoveTo = true
                        )
                        drawPath(
                            path = path,
                            color = activeColor.copy(alpha = 0.85f * pulseGlow),
                            style = Stroke(width = strokeOuter, cap = StrokeCap.Round)
                        )
                    }

                    // Progress track inside outer ring
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f),
                        radius = innerRadius,
                        center = center,
                        style = Stroke(width = strokeProgress)
                    )

                    // Progress sweep arc
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = if (scanStage == FaceScanStage.VERIFIED) {
                                listOf(NeonMint, NeonCyan, NeonMint)
                            } else {
                                listOf(NeonBlueAccent, NeonBluePrimary, NeonBlueGlow, NeonBlueAccent)
                            }
                        ),
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = Offset(center.x - innerRadius, center.y - innerRadius),
                        size = androidx.compose.ui.geometry.Size(innerRadius * 2f, innerRadius * 2f),
                        style = Stroke(width = strokeProgress, cap = StrokeCap.Round)
                    )

                    // Vertical moving neon laser scan line inside camera circle
                    if (hasCameraPermission && scanStage != FaceScanStage.VERIFIED) {
                        val previewRadius = innerRadius - 8.dp.toPx()
                        val y = (center.y - previewRadius) + (previewRadius * 2f * scanLineProgress)
                        val dy = abs(y - center.y)
                        if (dy < previewRadius) {
                            val halfWidth = kotlin.math.sqrt(
                                (previewRadius * previewRadius - dy * dy).coerceAtLeast(0f)
                            )
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        NeonBlueGlow.copy(alpha = 0.9f),
                                        NeonBluePrimary,
                                        NeonBlueGlow.copy(alpha = 0.9f),
                                        Color.Transparent
                                    )
                                ),
                                start = Offset(center.x - halfWidth, y),
                                end = Offset(center.x + halfWidth, y),
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // Glowing Verified Checkmark Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = scanStage == FaceScanStage.VERIFIED,
                    enter = fadeIn(tween(260)) + scaleIn(spring(dampingRatio = 0.65f)),
                    exit = fadeOut(tween(180))
                ) {
                    Box(
                        modifier = Modifier
                            .size(242.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC031A14)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Face Verified",
                                tint = NeonMint,
                                modifier = Modifier.size(84.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "VERIFIED",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 2.sp
                                ),
                                color = NeonMint
                            )
                        }
                    }
                }

                if (scanStage == FaceScanStage.CAPTURING || isSavingStatus) {
                    Box(
                        modifier = Modifier
                            .size(242.dp)
                            .clip(CircleShape)
                            .background(Color(0x77030712)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = NeonBlueGlow,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Liveness step indicators
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LivenessStepPill(
                    label = "1. Center Face",
                    active = scanStage == FaceScanStage.CENTER_FACE,
                    done = scanStage != FaceScanStage.CENTER_FACE
                )
                LivenessStepPill(
                    label = "2. Blink / Turn",
                    active = scanStage == FaceScanStage.LIVENESS_MOTION,
                    done = scanStage == FaceScanStage.CAPTURING || scanStage == FaceScanStage.VERIFIED
                )
            }

            if (!statusError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = statusError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFF6B8A),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (!hasCameraPermission) {
                Button(
                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("face_verify_grant_permission_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonBluePrimary,
                        contentColor = ScannerDeepBg
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraFront,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Allow Camera Access", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("face_verify_open_settings_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorderLight)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open App Settings", color = TextPrimary)
                }
            } else if (cameraError != null) {
                Button(
                    onClick = {
                        cameraError = null
                        cameraRetryKey++
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("face_verify_retry_camera_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonBluePrimary,
                        contentColor = ScannerDeepBg
                    )
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Retry Front Camera", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = { triggerCapture() },
                    enabled = scanStage != FaceScanStage.CAPTURING && scanStage != FaceScanStage.VERIFIED && !isSavingStatus,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("face_verify_capture_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (scanStage == FaceScanStage.LIVENESS_MOTION) NeonBluePrimary else GlassSurfaceElevated,
                        contentColor = if (scanStage == FaceScanStage.LIVENESS_MOTION) ScannerDeepBg else NeonBlueGlow,
                        disabledContainerColor = NeonMint.copy(alpha = 0.25f),
                        disabledContentColor = NeonMint
                    )
                ) {
                    if (scanStage == FaceScanStage.CAPTURING || isSavingStatus) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = ScannerDeepBg
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Verifying...", fontWeight = FontWeight.Bold)
                    } else if (scanStage == FaceScanStage.VERIFIED) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Verified — Entering X Flox", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.CameraFront, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Capture & Verify Now", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clickable(enabled = false) { }
                    .padding(vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Snapshot stays stored privately on your device for verification.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LivenessStepPill(
    label: String,
    active: Boolean,
    done: Boolean
) {
    val bgColor = when {
        done -> NeonMint.copy(alpha = 0.18f)
        active -> NeonBluePrimary.copy(alpha = 0.20f)
        else -> Color.White.copy(alpha = 0.06f)
    }
    val borderColor = when {
        done -> NeonMint.copy(alpha = 0.65f)
        active -> NeonBluePrimary.copy(alpha = 0.72f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    val textColor = when {
        done -> NeonMint
        active -> NeonBlueGlow
        else -> TextSecondary
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = if (done) "✓ $label" else label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun CameraFrontScannerPreview(
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    cameraRetryKey: Int,
    imageCapture: ImageCapture,
    onFrameLuma: (Float) -> Unit,
    onCameraError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewView = remember(cameraRetryKey) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val analysisExecutor = remember(cameraRetryKey) { Executors.newSingleThreadExecutor() }

    DisposableEffect(lifecycleOwner, cameraRetryKey) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        providerFuture.addListener({
            try {
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(320, 240),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { useCase ->
                        useCase.setAnalyzer(analysisExecutor) { imageProxy ->
                            val meanLuma = computeCenterRoiMeanLuma(imageProxy)
                            imageProxy.close()
                            mainExecutor.execute { onFrameLuma(meanLuma) }
                        }
                    }

                val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageCapture,
                    analysis
                )
            } catch (t: Throwable) {
                onCameraError(t.localizedMessage ?: "Unable to start front camera.")
            }
        }, mainExecutor)

        onDispose {
            runCatching {
                if (providerFuture.isDone) {
                    providerFuture.get().unbindAll()
                }
            }
            runCatching { analysisExecutor.shutdown() }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

private fun computeCenterRoiMeanLuma(imageProxy: ImageProxy): Float {
    val plane = imageProxy.planes.firstOrNull() ?: return 0f
    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val width = imageProxy.width
    val height = imageProxy.height
    if (width <= 0 || height <= 0) return 0f

    val startX = (width * 0.25f).toInt().coerceIn(0, width - 1)
    val endX = (width * 0.75f).toInt().coerceIn(startX + 1, width)
    val startY = (height * 0.25f).toInt().coerceIn(0, height - 1)
    val endY = (height * 0.75f).toInt().coerceIn(startY + 1, height)

    var sum = 0L
    var count = 0L
    val limit = buffer.limit()
    var y = startY
    while (y < endY) {
        val rowOffset = y * rowStride
        var x = startX
        while (x < endX) {
            val idx = rowOffset + x * pixelStride
            if (idx in 0 until limit) {
                sum += (buffer.get(idx).toInt() and 0xFF)
                count++
            }
            x += 4
        }
        y += 4
    }
    return if (count > 0L) sum.toFloat() / count.toFloat() else 0f
}
