package com.arshfaris.xflox.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Headless background controller for Reels screen.
 * Driven strictly by Settings toggles (no extra UI overlays on Reels).
 */
@Composable
fun ReelsHandsFreeController(
    voiceEnabled: Boolean,
    gestureEnabled: Boolean,
    onNextReel: () -> Unit,
    onPrevReel: () -> Unit,
    onSetPaused: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val currentOnNext by rememberUpdatedState(onNextReel)
    val currentOnPrev by rememberUpdatedState(onPrevReel)
    val currentOnSetPaused by rememberUpdatedState(onSetPaused)

    // 1. Hand Gesture Control (Proximity Air Wave: 1 wave = Next, 2 quick waves = Back)
    DisposableEffect(context, gestureEnabled) {
        if (!gestureEnabled) {
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
            if (sensorManager == null || proximitySensor == null) {
                onDispose { }
            } else {
                val handler = Handler(Looper.getMainLooper())
                val nearThreshold = minOf(proximitySensor.maximumRange, 4.5f).coerceAtLeast(1.0f)
                var isNear = false
                var nearStartedMs = 0L
                var waveCount = 0
                var cooldownUntilMs = 0L
                var pendingSingleWaveRunnable: Runnable? = null

                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val now = System.currentTimeMillis()
                        if (now < cooldownUntilMs) return
                        val dist = event.values.firstOrNull() ?: return
                        val currentlyNear = dist < nearThreshold

                        if (currentlyNear && !isNear) {
                            isNear = true
                            nearStartedMs = now
                        } else if (!currentlyNear && isNear) {
                            isNear = false
                            // Count deliberate hand wave across proximity sensor
                            if (now - nearStartedMs in 20L..1600L) {
                                waveCount += 1
                                pendingSingleWaveRunnable?.let { handler.removeCallbacks(it) }
                                if (waveCount >= 2) {
                                    waveCount = 0
                                    cooldownUntilMs = now + 750L
                                    currentOnPrev()
                                } else {
                                    val task = Runnable {
                                        if (waveCount == 1) {
                                            waveCount = 0
                                            cooldownUntilMs = System.currentTimeMillis() + 650L
                                            currentOnNext()
                                        }
                                    }
                                    pendingSingleWaveRunnable = task
                                    handler.postDelayed(task, 420L)
                                }
                            }
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }

                sensorManager.registerListener(listener, proximitySensor, SensorManager.SENSOR_DELAY_UI)
                onDispose {
                    pendingSingleWaveRunnable?.let { handler.removeCallbacks(it) }
                    sensorManager.unregisterListener(listener)
                }
            }
        }
    }

    // 2. Continuous Voice Command Control ("next/upar/aage" vs "back/piche/neeche" vs "pause/play")
    DisposableEffect(context, voiceEnabled) {
        val hasMicPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!voiceEnabled || !hasMicPermission || !SpeechRecognizer.isRecognitionAvailable(context)) {
            onDispose { }
        } else {
            val handler = Handler(Looper.getMainLooper())
            var disposed = false
            var recognizer: SpeechRecognizer? = null
            var lastCommandAtMs = 0L

            fun createIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 4)
            }

            fun scheduleRestart(delayMs: Long) {
                if (disposed) return
                handler.removeCallbacksAndMessages(null)
                handler.postDelayed({
                    if (!disposed) {
                        runCatching { recognizer?.startListening(createIntent()) }
                    }
                }, delayMs)
            }

            fun handleSpokenTexts(texts: List<String>): Boolean {
                val now = System.currentTimeMillis()
                if (now - lastCommandAtMs < 1150L) return false
                val action = parseReelsVoiceCommand(texts) ?: return false
                lastCommandAtMs = now
                when (action) {
                    ReelsVoiceAction.NEXT -> currentOnNext()
                    ReelsVoiceAction.PREV -> currentOnPrev()
                    ReelsVoiceAction.PAUSE -> currentOnSetPaused(true)
                    ReelsVoiceAction.PLAY -> currentOnSetPaused(false)
                }
                return true
            }

            val speechRecognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
            if (speechRecognizer == null) {
                onDispose { }
            } else {
                recognizer = speechRecognizer
                speechRecognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}

                    override fun onError(error: Int) {
                        if (disposed) return
                        val fatal = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                            error == SpeechRecognizer.ERROR_CLIENT
                        if (!fatal) {
                            val delay = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 700L else 350L
                            scheduleRestart(delay)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            .orEmpty()
                        if (handleSpokenTexts(matches)) {
                            runCatching { speechRecognizer.cancel() }
                            scheduleRestart(450L)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            .orEmpty()
                        handleSpokenTexts(matches)
                        scheduleRestart(300L)
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                runCatching { speechRecognizer.startListening(createIntent()) }

                onDispose {
                    disposed = true
                    handler.removeCallbacksAndMessages(null)
                    runCatching { speechRecognizer.cancel() }
                    runCatching { speechRecognizer.destroy() }
                }
            }
        }
    }
}

enum class ReelsVoiceAction {
    NEXT,
    PREV,
    PAUSE,
    PLAY
}

fun parseReelsVoiceCommand(candidates: List<String>): ReelsVoiceAction? {
    if (candidates.isEmpty()) return null
    val joined = candidates.joinToString(" ").lowercase()

    val backKeywords = listOf(
        "back reel", "back reels", "back", "previous", "prev",
        "piche", "pichla", "pichle", "neeche", "niche", "wapas", "vapas",
        "बैक", "पीछे", "पिछला", "पिछले", "नीचे", "वापस"
    )
    val nextKeywords = listOf(
        "next reel", "next reels", "next", "reels upar", "reel upar",
        "upar karo", "upar", "aage", "agla", "agle", "scroll up", "scroll",
        "नेक्स्ट", "अगला", "अगले", "ऊपर", "आगे", "रील ऊपर", "रील्स ऊपर"
    )
    val pauseKeywords = listOf("pause", "ruko", "ruk jao", "stop", "रुको", "पॉज")
    val playKeywords = listOf("play", "resume", "chalu", "chalao", "चलाओ", "प्ले")

    return when {
        backKeywords.any { joined.contains(it) } -> ReelsVoiceAction.PREV
        nextKeywords.any { joined.contains(it) } -> ReelsVoiceAction.NEXT
        pauseKeywords.any { joined.contains(it) } -> ReelsVoiceAction.PAUSE
        playKeywords.any { joined.contains(it) } -> ReelsVoiceAction.PLAY
        else -> null
    }
}
