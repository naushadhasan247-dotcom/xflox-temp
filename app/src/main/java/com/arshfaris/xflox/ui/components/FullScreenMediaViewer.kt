package com.arshfaris.xflox.ui.components

import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.compose.runtime.mutableIntStateOf
import coil.compose.SubcomposeAsyncImage
import com.arshfaris.xflox.media.DevicePerformanceOptimizer
import com.arshfaris.xflox.media.ImageCompressionUtils
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import kotlinx.coroutines.launch

data class MediaViewerPayload(
    val url: String,
    val isVideo: Boolean,
    val title: String = "",
    val subtitle: String = ""
)

@Composable
fun FullScreenMediaViewerDialog(
    media: MediaViewerPayload,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler { onDismiss() }
        FullScreenMediaViewerContent(
            media = media,
            onDismiss = onDismiss
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun FullScreenMediaViewerContent(
    media: MediaViewerPayload,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showOverlayChrome by remember { mutableStateOf(true) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadBanner by remember { mutableStateOf<String?>(null) }

    // Video player state (only created when media.isVideo)
    var isMuted by remember { mutableStateOf(false) }
    var isFullscreenZoom by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(media.isVideo) }
    var videoError by remember { mutableStateOf<String?>(null) }

    fun triggerDownload() {
        if (isDownloading) return
        isDownloading = true
        downloadBanner = null
        scope.launch {
            val res = ImageCompressionUtils.saveMediaToDownloads(
                context = context,
                sourceUrl = media.url,
                isVideo = media.isVideo
            )
            isDownloading = false
            res.fold(
                onSuccess = { msg ->
                    downloadBanner = msg
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                },
                onFailure = { err ->
                    val errText = err.localizedMessage ?: "Download failed"
                    downloadBanner = errText
                    Toast.makeText(context, errText, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    val cleanMediaUrl = remember(media.url) { media.url.trim() }
    val hasValidUrl = remember(cleanMediaUrl) { isRenderableMediaUrl(cleanMediaUrl) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.97f))
            .testTag("fullscreen_media_viewer")
    ) {
        if (!hasValidUrl) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xE6101526),
                border = BorderStroke(1.dp, NeonDanger.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "Unavailable media",
                        tint = NeonDanger,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = if (media.isVideo) "Video link is unavailable" else "Photo link is unavailable",
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                    ) {
                        Text("Close", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (!media.isVideo) {
            // Zoomable & Pannable Photo Lightbox
            var targetScale by remember(media.url) { mutableFloatStateOf(1f) }
            val animatedScale by animateFloatAsState(
                targetValue = targetScale,
                animationSpec = tween(durationMillis = 160),
                label = "lightboxZoomScale"
            )
            var offset by remember(media.url) { mutableStateOf(Offset.Zero) }
            var viewportSize by remember { mutableStateOf(IntSize.Zero) }

            fun clampOffset(raw: Offset, currentScale: Float): Offset {
                if (currentScale <= 1.02f || viewportSize.width == 0 || viewportSize.height == 0) {
                    return Offset.Zero
                }
                val maxX = (viewportSize.width * (currentScale - 1f)) / 2f
                val maxY = (viewportSize.height * (currentScale - 1f)) / 2f
                return Offset(
                    x = raw.x.coerceIn(-maxX, maxX),
                    y = raw.y.coerceIn(-maxY, maxY)
                )
            }

            var photoRetryNonce by remember(cleanMediaUrl) { mutableIntStateOf(0) }
            val photoModel = remember(cleanMediaUrl, photoRetryNonce) {
                if (photoRetryNonce == 0 || cleanMediaUrl.startsWith("data:", ignoreCase = true)) {
                    cleanMediaUrl
                } else {
                    val sep = if (cleanMediaUrl.contains('?')) '&' else '?'
                    "$cleanMediaUrl${sep}xflox_retry=$photoRetryNonce"
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewportSize = it }
                    .pointerInput(cleanMediaUrl) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (targetScale * zoom).coerceIn(1f, 5f)
                            targetScale = newScale
                            offset = if (newScale <= 1.02f) {
                                Offset.Zero
                            } else {
                                clampOffset(offset + pan, newScale)
                            }
                        }
                    }
                    .pointerInput(cleanMediaUrl) {
                        detectTapGestures(
                            onTap = {
                                showOverlayChrome = !showOverlayChrome
                            },
                            onDoubleTap = { tapOffset ->
                                if (targetScale > 1.25f) {
                                    targetScale = 1f
                                    offset = Offset.Zero
                                } else {
                                    val zoomScale = 2.6f
                                    targetScale = zoomScale
                                    val centerX = viewportSize.width / 2f
                                    val centerY = viewportSize.height / 2f
                                    val shift = Offset(
                                        x = (centerX - tapOffset.x) * (zoomScale - 1f),
                                        y = (centerY - tapOffset.y) * (zoomScale - 1f)
                                    )
                                    offset = clampOffset(shift, zoomScale)
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                SubcomposeAsyncImage(
                    model = photoModel,
                    contentDescription = media.title.ifBlank { "Full screen photo" },
                    contentScale = ContentScale.Fit,
                    loading = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = NeonCyan)
                        }
                    },
                    error = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xE6101526),
                                border = BorderStroke(1.dp, NeonDanger.copy(alpha = 0.7f)),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = "Photo load error",
                                        tint = NeonDanger,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = "Unable to load photo",
                                        color = TextPrimary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Button(
                                        onClick = { photoRetryNonce += 1 },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                                    ) {
                                        Text("Retry", color = Color.Black, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = animatedScale
                            scaleY = animatedScale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }
        } else {
            // In-App ExoPlayer Video Viewer with Full Native Controls
            val exoPlayer = remember(cleanMediaUrl) {
                DevicePerformanceOptimizer.buildExoPlayer(context).apply {
                    repeatMode = Player.REPEAT_MODE_OFF
                    setMediaItem(MediaItem.fromUri(cleanMediaUrl))
                    prepare()
                    playWhenReady = true
                }
            }

            DisposableEffect(exoPlayer) {
                val listener = object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        isBuffering = playbackState == Player.STATE_BUFFERING
                        if (playbackState == Player.STATE_READY) {
                            videoError = null
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        isBuffering = false
                        videoError = error.localizedMessage ?: "Unable to play video"
                    }
                }
                exoPlayer.addListener(listener)
                onDispose {
                    runCatching { exoPlayer.removeListener(listener) }
                    runCatching { exoPlayer.stop() }
                    runCatching { exoPlayer.release() }
                }
            }

            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        controllerAutoShow = true
                        controllerShowTimeoutMs = 3500
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    view.resizeMode = if (isFullscreenZoom) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (isBuffering && videoError == null) {
                CircularProgressIndicator(
                    color = NeonCyan,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            val err = videoError
            if (err != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xE6101526),
                    border = BorderStroke(1.dp, NeonDanger.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Playback error",
                            tint = NeonDanger,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = err,
                            color = TextPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(
                            onClick = {
                                videoError = null
                                isBuffering = true
                                exoPlayer.setMediaItem(MediaItem.fromUri(cleanMediaUrl))
                                exoPlayer.prepare()
                                exoPlayer.playWhenReady = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                        ) {
                            Text("Retry", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Top Chrome Bar Overlay for Video (Mute, Fullscreen Zoom, Download, Close)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (media.title.isNotBlank()) {
                        Text(
                            text = media.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (media.subtitle.isNotBlank()) {
                        Text(
                            text = media.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Mute / Volume toggle (48dp touch target)
                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        exoPlayer.volume = if (isMuted) 0f else 1f
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .testTag("media_viewer_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (isMuted) "Unmute video" else "Mute video",
                        tint = if (isMuted) NeonMagenta else Color.White
                    )
                }

                // Fullscreen Fit / Fill toggle (48dp touch target)
                IconButton(
                    onClick = { isFullscreenZoom = !isFullscreenZoom },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .testTag("media_viewer_fullscreen_button")
                ) {
                    Icon(
                        imageVector = if (isFullscreenZoom) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = if (isFullscreenZoom) "Fit screen" else "Fullscreen fill",
                        tint = if (isFullscreenZoom) NeonCyan else Color.White
                    )
                }

                // Download Video (48dp touch target)
                IconButton(
                    onClick = { triggerDownload() },
                    enabled = !isDownloading,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .testTag("media_viewer_download_button")
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            color = NeonCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download video",
                            tint = Color.White
                        )
                    }
                }

                // Clear Close (X) button (48dp touch target)
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                        .testTag("media_viewer_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close media viewer",
                        tint = Color.White
                    )
                }
            }
        }

        // Photo Lightbox Top & Bottom HUD Chrome (toggled cleanly by single tap)
        if (hasValidUrl && !media.isVideo) {
            AnimatedVisibility(
                visible = showOverlayChrome,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(160)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.80f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (media.title.isNotBlank()) {
                            Text(
                                text = media.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Pinch or double-tap to zoom",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }

                    // Download Photo Button (48dp touch target)
                    IconButton(
                        onClick = { triggerDownload() },
                        enabled = !isDownloading,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .border(1.dp, NeonCyan.copy(alpha = 0.45f), CircleShape)
                            .testTag("media_viewer_download_button")
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                color = NeonCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Download photo",
                                tint = NeonCyan
                            )
                        }
                    }

                    // Close (X) Button (48dp touch target)
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .testTag("media_viewer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close photo viewer",
                            tint = Color.White
                        )
                    }
                }
            }

            if (media.subtitle.isNotBlank()) {
                AnimatedVisibility(
                    visible = showOverlayChrome,
                    enter = fadeIn(tween(160)),
                    exit = fadeOut(tween(160)),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                                )
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = media.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Download status pill banner
        val banner = downloadBanner
        if (!banner.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xEE0B1222),
                border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 68.dp)
            ) {
                Text(
                    text = banner,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = NeonMint,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}
