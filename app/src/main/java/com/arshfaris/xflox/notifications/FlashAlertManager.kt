package com.arshfaris.xflox.notifications

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.arshfaris.xflox.data.UserPreferencesStore
import com.arshfaris.xflox.model.ContactAlertStyle
import com.arshfaris.xflox.model.ContactEdgeColorPreset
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

/**
 * Controls event-based rear LED flash alerts (Calls & Messages ONLY — never Reels)
 * and emits lightweight in-app pulse signals for sleek front-screen neon edge lighting.
 */
object FlashAlertManager {

    private const val CALL_FLASH_INTERVAL_MS = 110L
    private const val CALL_FLASH_MAX_DURATION_MS = 50_000L
    private const val MESSAGE_FLASH_ON_MS = 90L
    private const val MESSAGE_FLASH_OFF_MS = 90L
    private const val MESSAGE_FLASH_BURST_COUNT = 3

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var callBlinkJob: Job? = null

    @Volatile
    private var messageBurstJob: Job? = null

    @Volatile
    private var cachedRearFlashCameraId: String? = null

    @Volatile
    private var cameraLookupCompleted: Boolean = false

    @Volatile
    private var lastTorchOn: Boolean = false

    private val _messageEdgeGlowPulse = MutableStateFlow(0L)
    val messageEdgeGlowPulse: StateFlow<Long> = _messageEdgeGlowPulse.asStateFlow()

    private val _messageEdgeGlowColorPreset = MutableStateFlow(ContactEdgeColorPreset.CYBER_CYAN)
    val messageEdgeGlowColorPreset: StateFlow<ContactEdgeColorPreset> = _messageEdgeGlowColorPreset.asStateFlow()

    fun isReelsEdgeGlowEnabled(context: Context): Boolean =
        UserPreferencesStore.isReelsEdgeGlowEnabledSync(context)

    fun isBeatReactiveEdgeGlowEnabled(context: Context): Boolean =
        UserPreferencesStore.isBeatReactiveEdgeGlowEnabledSync(context)

    fun isCallFlashAlertEnabled(context: Context): Boolean =
        UserPreferencesStore.isCallFlashAlertEnabledSync(context)

    fun isMessageFlashAlertEnabled(context: Context): Boolean =
        UserPreferencesStore.isMessageFlashAlertEnabledSync(context)

    /**
     * Emits a new-message timestamp + optional per-contact neon palette so the front screen
     * displays a sleek edge lighting pulse tailored to VIP friends.
     */
    fun notifyMessageEdgeGlow(style: ContactAlertStyle? = null) {
        _messageEdgeGlowColorPreset.value = ContactEdgeColorPreset.fromId(style?.edgeColorId)
        _messageEdgeGlowPulse.value = System.currentTimeMillis()
    }

    /**
     * Starts rapid continuous rear LED blinking for an incoming call until stopped
     * (call answered, declined, missed, or user turns off Call Flash Alert).
     */
    fun startIncomingCallFlash(context: Context) {
        val appCtx = context.applicationContext
        if (!isCallFlashAlertEnabled(appCtx)) {
            stopIncomingCallFlash(appCtx)
            return
        }
        messageBurstJob?.cancel()
        messageBurstJob = null
        if (callBlinkJob?.isActive == true) return

        callBlinkJob = scope.launch {
            val startedAt = System.currentTimeMillis()
            try {
                while (isActive &&
                    System.currentTimeMillis() - startedAt < CALL_FLASH_MAX_DURATION_MS &&
                    isCallFlashAlertEnabled(appCtx)
                ) {
                    setTorchSafe(appCtx, true)
                    delay(CALL_FLASH_INTERVAL_MS)
                    setTorchSafe(appCtx, false)
                    delay(CALL_FLASH_INTERVAL_MS)
                }
            } finally {
                setTorchSafe(appCtx, false)
            }
        }
    }

    /**
     * Immediately stops incoming call rear LED blinking and guarantees torch is OFF.
     */
    fun stopIncomingCallFlash(context: Context) {
        val appCtx = context.applicationContext
        callBlinkJob?.cancel()
        callBlinkJob = null
        setTorchSafe(appCtx, false)
    }

    /**
     * Triggers a sharp 3-flash rear LED burst for a newly arrived message, then stops.
     * Never interrupts an active incoming call flash alert, and never runs during Reels.
     */
    fun triggerMessageFlashBurst(
        context: Context,
        peerUid: String = "",
        styleOverride: ContactAlertStyle? = null
    ) {
        val appCtx = context.applicationContext
        val resolvedStyle = styleOverride ?: UserPreferencesStore.getContactAlertStyleSync(appCtx, peerUid)
        notifyMessageEdgeGlow(resolvedStyle)
        if (!isMessageFlashAlertEnabled(appCtx)) return
        if (callBlinkJob?.isActive == true) return

        val burstCount = when (resolvedStyle?.vibrationId) {
            "rapid", "sos" -> 4
            else -> MESSAGE_FLASH_BURST_COUNT
        }
        messageBurstJob?.cancel()
        messageBurstJob = scope.launch {
            try {
                repeat(burstCount) { idx ->
                    if (!isActive || !isMessageFlashAlertEnabled(appCtx) || callBlinkJob?.isActive == true) {
                        return@launch
                    }
                    setTorchSafe(appCtx, true)
                    delay(MESSAGE_FLASH_ON_MS)
                    setTorchSafe(appCtx, false)
                    if (idx < burstCount - 1) {
                        delay(MESSAGE_FLASH_OFF_MS)
                    }
                }
            } finally {
                if (callBlinkJob?.isActive != true) {
                    setTorchSafe(appCtx, false)
                }
            }
        }
    }

    fun stopAll(context: Context) {
        val appCtx = context.applicationContext
        callBlinkJob?.cancel()
        callBlinkJob = null
        messageBurstJob?.cancel()
        messageBurstJob = null
        setTorchSafe(appCtx, false)
    }

    private fun resolveRearFlashCameraId(context: Context): String? {
        if (cameraLookupCompleted) return cachedRearFlashCameraId
        return synchronized(this) {
            if (cameraLookupCompleted) return@synchronized cachedRearFlashCameraId
            val result = try {
                val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                val ids = manager?.cameraIdList.orEmpty()
                ids.firstOrNull { id ->
                    val chars = manager?.getCameraCharacteristics(id) ?: return@firstOrNull false
                    val facing = chars.get(CameraCharacteristics.LENS_FACING)
                    val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                    facing == CameraCharacteristics.LENS_FACING_BACK && hasFlash
                }
            } catch (_: Throwable) {
                null
            }
            cachedRearFlashCameraId = result
            cameraLookupCompleted = true
            result
        }
    }

    private fun setTorchSafe(context: Context, enabled: Boolean) {
        if (!enabled && !lastTorchOn) return
        try {
            val cameraId = resolveRearFlashCameraId(context) ?: return
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            manager.setTorchMode(cameraId, enabled)
            lastTorchOn = enabled
        } catch (_: Throwable) {
            // Gracefully ignore when device has no rear flash, camera is busy, or running on emulator
            lastTorchOn = false
        }
    }
}
