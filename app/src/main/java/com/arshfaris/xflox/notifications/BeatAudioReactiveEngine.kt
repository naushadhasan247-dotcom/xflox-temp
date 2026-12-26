package com.arshfaris.xflox.notifications

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

/**
 * Computes real-time music/audio beat energy (0f..1f) for Beat-Reactive Edge Lighting.
 * Uses Android's Visualizer attached to the active ExoPlayer audioSessionId when RECORD_AUDIO
 * permission is available, and falls back smoothly to a tempo-synchronized playback envelope
 * whenever audio output runs without RECORD_AUDIO or on emulators lacking Visualizer support.
 */
object BeatAudioReactiveEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _beatEnergy = MutableStateFlow(0.25f)
    val beatEnergy: StateFlow<Float> = _beatEnergy.asStateFlow()

    @Volatile
    private var visualizer: Visualizer? = null

    @Volatile
    private var attachedSessionId: Int = 0

    @Volatile
    private var isPlayingNow: Boolean = false

    @Volatile
    private var envelopeJob: Job? = null

    @Volatile
    private var hasLiveVisualizerSignal: Boolean = false

    fun updatePlaybackState(context: Context, audioSessionId: Int, isPlaying: Boolean) {
        isPlayingNow = isPlaying
        if (!isPlaying) {
            hasLiveVisualizerSignal = false
            releaseVisualizer()
            envelopeJob?.cancel()
            envelopeJob = null
            _beatEnergy.value = 0.2f
            return
        }

        if (audioSessionId > 0 && audioSessionId != attachedSessionId) {
            tryAttachVisualizer(context.applicationContext, audioSessionId)
        }
        startFallbackEnvelopeIfNeeded()
    }

    fun release() {
        isPlayingNow = false
        hasLiveVisualizerSignal = false
        releaseVisualizer()
        envelopeJob?.cancel()
        envelopeJob = null
        _beatEnergy.value = 0.2f
    }

    private fun tryAttachVisualizer(context: Context, sessionId: Int) {
        val hasAudioPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasAudioPerm) return

        releaseVisualizer()
        try {
            val rate = Visualizer.getMaxCaptureRate().coerceAtMost(20_000)
            val capSize = Visualizer.getCaptureSizeRange().getOrElse(0) { 128 }.coerceAtLeast(128)
            val vis = Visualizer(sessionId).apply {
                captureSize = capSize
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (waveform == null || waveform.isEmpty() || !isPlayingNow) return
                            var sum = 0L
                            var peak = 0
                            for (b in waveform) {
                                val amp = abs((b.toInt() and 0xFF) - 128)
                                sum += amp
                                if (amp > peak) peak = amp
                            }
                            val avgNorm = (sum.toFloat() / waveform.size.coerceAtLeast(1)) / 42f
                            val peakNorm = peak / 96f
                            val combined = ((avgNorm * 0.55f) + (peakNorm * 0.45f)).coerceIn(0.15f, 1.0f)
                            hasLiveVisualizerSignal = true
                            val prev = _beatEnergy.value
                            _beatEnergy.value = (prev * 0.35f + combined * 0.65f).coerceIn(0.15f, 1.0f)
                        }

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) = Unit
                    },
                    rate,
                    true,
                    false
                )
                enabled = true
            }
            visualizer = vis
            attachedSessionId = sessionId
        } catch (_: Throwable) {
            releaseVisualizer()
        }
    }

    private fun startFallbackEnvelopeIfNeeded() {
        if (envelopeJob?.isActive == true) return
        envelopeJob = scope.launch {
            var phase = 0.0
            while (isActive && isPlayingNow) {
                if (!hasLiveVisualizerSignal) {
                    // Dual-harmonic ~126 BPM pulse envelope for sleek music-synced edge breathing
                    val kick = ((sin(phase) + 1.0) * 0.5)
                    val hihat = ((sin(phase * 2.0 + 0.7) + 1.0) * 0.5)
                    val punch = (kick * kick * 0.68 + hihat * 0.32).toFloat()
                    _beatEnergy.value = (0.24f + punch * 0.76f).coerceIn(0.2f, 1.0f)
                    phase += 0.38
                }
                delay(55L)
            }
        }
    }

    private fun releaseVisualizer() {
        try {
            visualizer?.enabled = false
            visualizer?.release()
        } catch (_: Throwable) {
        } finally {
            visualizer = null
            attachedSessionId = 0
        }
    }
}
