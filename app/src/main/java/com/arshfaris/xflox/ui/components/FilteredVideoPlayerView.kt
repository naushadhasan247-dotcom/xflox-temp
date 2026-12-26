package com.arshfaris.xflox.ui.components

import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.view.TextureView
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.arshfaris.xflox.model.CameraFilterPreset

/**
 * Hardware-accelerated ExoPlayer TextureView wrapper that applies real-time
 * [CameraFilterPreset] ColorMatrix color-grading directly to playing video frames
 * while preserving clean center-crop aspect scaling with zero per-frame allocations.
 */
@Composable
fun FilteredVideoPlayerView(
    exoPlayer: ExoPlayer,
    filter: CameraFilterPreset,
    intensity: Float = 1f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var latestVideoSize by remember(exoPlayer) { mutableStateOf(exoPlayer.videoSize) }
    val transformMatrix = remember { Matrix() }

    val filterPaint = remember(filter, intensity) {
        if (filter == CameraFilterPreset.ORIGINAL || intensity <= 0.01f) {
            null
        } else {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(filter.scaledMatrixValues(intensity))
            }
        }
    }

    val textureView = remember(context) {
        TextureView(context).apply {
            isOpaque = false
        }
    }

    DisposableEffect(exoPlayer, textureView) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                latestVideoSize = videoSize
                applyCenterCropTransform(textureView, videoSize, transformMatrix)
            }
        }
        val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            applyCenterCropTransform(textureView, latestVideoSize, transformMatrix)
        }
        exoPlayer.addListener(listener)
        textureView.addOnLayoutChangeListener(layoutListener)
        exoPlayer.setVideoTextureView(textureView)
        applyCenterCropTransform(textureView, exoPlayer.videoSize, transformMatrix)

        onDispose {
            textureView.removeOnLayoutChangeListener(layoutListener)
            exoPlayer.removeListener(listener)
            runCatching { exoPlayer.clearVideoTextureView(textureView) }
        }
    }

    LaunchedEffect(textureView, filterPaint) {
        if (filterPaint == null) {
            if (textureView.layerType != View.LAYER_TYPE_NONE) {
                textureView.setLayerType(View.LAYER_TYPE_NONE, null)
            }
        } else {
            textureView.setLayerType(View.LAYER_TYPE_HARDWARE, filterPaint)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { textureView },
        update = { tv ->
            applyCenterCropTransform(tv, latestVideoSize, transformMatrix)
        }
    )
}

private fun applyCenterCropTransform(
    textureView: TextureView,
    videoSize: VideoSize,
    matrix: Matrix
) {
    val viewW = textureView.width.toFloat()
    val viewH = textureView.height.toFloat()
    if (viewW <= 0f || viewH <= 0f || videoSize.width <= 0 || videoSize.height <= 0) return

    val videoAspect =
        (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
    val viewAspect = viewW / viewH

    val scaleX: Float
    val scaleY: Float
    if (videoAspect > viewAspect) {
        scaleX = videoAspect / viewAspect
        scaleY = 1f
    } else {
        scaleX = 1f
        scaleY = viewAspect / videoAspect
    }

    matrix.reset()
    matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
    textureView.setTransform(matrix)
}
