package com.arshfaris.xflox.rtc

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.SurfaceView
import com.arshfaris.xflox.config.AppConfig
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import io.agora.rtc2.ScreenCaptureParameters
import io.agora.rtc2.video.VideoCanvas
import io.agora.rtc2.video.VideoEncoderConfiguration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.lang.ref.WeakReference

enum class AgoraVoiceChangerPreset(val displayName: String) {
    NORMAL("Normal"),
    DEEP_BASS("Deep Bass"),
    CYBER_ROBOT("Cyber Robot"),
    CHIPMUNK("Chipmunk")
}

data class AgoraCallUiState(
    val isEngineReady: Boolean = false,
    val isJoined: Boolean = false,
    val remoteUid: Int? = null,
    val remoteUids: Set<Int> = emptySet(),
    val isMuted: Boolean = false,
    val isCameraOff: Boolean = true,
    val isSpeakerOn: Boolean = true,
    val isFrontCamera: Boolean = true,
    val isDualCameraEnabled: Boolean = false,
    val isScreenSharing: Boolean = false,
    val isLowBitrateMode: Boolean = false,
    val voiceChangerPreset: AgoraVoiceChangerPreset = AgoraVoiceChangerPreset.NORMAL,
    val statusNote: String = "Connecting...",
    val activeProvider: String = "agora"
)

class AgoraCallManager(private val context: Context) {

    companion object {
        @Volatile
        private var activeRef: WeakReference<AgoraCallManager>? = null

        val activeInstance: AgoraCallManager?
            get() = activeRef?.get()

        fun warmUpSafely(context: Context) {
            try {
                if (AppConfig.isAgoraConfigured()) {
                    Class.forName("io.agora.rtc2.RtcEngine")
                }
            } catch (_: Throwable) {
            }
        }
    }

    private var rtcEngine: RtcEngine? = null
    private var zegoManager: ZegoCallManager? = null
    @Volatile
    private var usingZego: Boolean = false
    private var activeMediaProjection: MediaProjection? = null
    private var mediaProjectionCallback: MediaProjection.Callback? = null

    private val _state = MutableStateFlow(AgoraCallUiState())
    val state: StateFlow<AgoraCallUiState> = _state.asStateFlow()

    private fun destroyAgoraOnly() {
        try {
            stopScreenCapture()
            rtcEngine?.stopPreview()
            rtcEngine?.leaveChannel()
            RtcEngine.destroy()
        } catch (_: Throwable) {
        } finally {
            rtcEngine = null
        }
    }

    private fun destroyZegoOnly() {
        try {
            zegoManager?.leaveAndDestroy()
        } catch (_: Throwable) {
        } finally {
            zegoManager = null
            usingZego = false
        }
    }

    private fun ensureZegoAndJoin(channelName: String, isVideo: Boolean, localUidSeed: String) {
        destroyAgoraOnly()
        usingZego = true
        val zm = zegoManager ?: ZegoCallManager(context.applicationContext).also { zegoManager = it }
        zm.joinCall(channelName, isVideo, localUidSeed)
        _state.value = zm.state.value.copy(activeProvider = "zego")
    }

    private val eventHandler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
            _state.update {
                it.copy(
                    isJoined = true,
                    statusNote = "Connected • Waiting for peer"
                )
            }
        }

        override fun onUserJoined(uid: Int, elapsed: Int) {
            _state.update {
                val updated = it.remoteUids + uid
                it.copy(
                    remoteUid = uid,
                    remoteUids = updated,
                    statusNote = "Live"
                )
            }
        }

        override fun onUserOffline(uid: Int, reason: Int) {
            _state.update {
                val remaining = it.remoteUids - uid
                it.copy(
                    remoteUid = remaining.firstOrNull(),
                    remoteUids = remaining,
                    statusNote = if (remaining.isEmpty()) "Peer left" else "Live"
                )
            }
        }

        override fun onError(err: Int) {
            _state.update {
                it.copy(statusNote = "Connection issue ($err)")
            }
        }
    }

    fun joinCall(
        channelName: String,
        isVideo: Boolean,
        localUidSeed: String,
        preferredProvider: String = "agora"
    ) {
        activeRef = WeakReference(this)
        val useZegoRequested = preferredProvider.equals("zego", ignoreCase = true)
        if (useZegoRequested) {
            ensureZegoAndJoin(channelName, isVideo, localUidSeed)
            return
        }
        // Strictly destroy Zego before touching Agora
        destroyZegoOnly()
        if (!AppConfig.isAgoraConfigured()) {
            if (AppConfig.isZegoConfigured()) {
                ensureZegoAndJoin(channelName, isVideo, localUidSeed)
                return
            }
            _state.update {
                it.copy(
                    isEngineReady = false,
                    isJoined = true,
                    isCameraOff = !isVideo,
                    isSpeakerOn = isVideo,
                    isScreenSharing = false,
                    activeProvider = "agora",
                    statusNote = "Connecting..."
                )
            }
            return
        }
        try {
            if (rtcEngine == null) {
                val config = RtcEngineConfig().apply {
                    mContext = context.applicationContext
                    mAppId = AppConfig.AGORA_APP_ID
                    mEventHandler = eventHandler
                }
                rtcEngine = RtcEngine.create(config)
            }

            val engine = rtcEngine ?: run {
                if (AppConfig.isZegoConfigured()) {
                    ensureZegoAndJoin(channelName, isVideo, localUidSeed)
                }
                return
            }
            engine.setChannelProfile(Constants.CHANNEL_PROFILE_COMMUNICATION)
            engine.enableAudio()
            if (isVideo) {
                engine.enableVideo()
                engine.setVideoEncoderConfiguration(
                    VideoEncoderConfiguration(
                        VideoEncoderConfiguration.VideoDimensions(1920, 1080),
                        VideoEncoderConfiguration.FRAME_RATE.FRAME_RATE_FPS_30,
                        VideoEncoderConfiguration.STANDARD_BITRATE,
                        VideoEncoderConfiguration.ORIENTATION_MODE.ORIENTATION_MODE_ADAPTIVE
                    )
                )
                engine.startPreview()
            } else {
                engine.disableVideo()
            }
            engine.setEnableSpeakerphone(isVideo)

            val options = ChannelMediaOptions().apply {
                autoSubscribeAudio = true
                autoSubscribeVideo = isVideo
                publishMicrophoneTrack = true
                publishCameraTrack = isVideo
                clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
            }
            val uidInt = (kotlin.math.abs(localUidSeed.hashCode()) % 900_000) + 100_000
            val joinCode = engine.joinChannel(null, channelName, uidInt, options)
            if (joinCode != 0 && AppConfig.isZegoConfigured()) {
                ensureZegoAndJoin(channelName, isVideo, localUidSeed)
                return
            }

            _state.update {
                it.copy(
                    isEngineReady = true,
                    isCameraOff = !isVideo,
                    isSpeakerOn = isVideo,
                    isScreenSharing = false,
                    activeProvider = "agora",
                    statusNote = "Joining channel..."
                )
            }
        } catch (e: Throwable) {
            if (AppConfig.isZegoConfigured()) {
                ensureZegoAndJoin(channelName, isVideo, localUidSeed)
            } else {
                _state.update {
                    it.copy(
                        activeProvider = "agora",
                        statusNote = e.localizedMessage ?: "Unable to start call"
                    )
                }
            }
        }
    }

    fun attachLocalView(
        surfaceView: SurfaceView,
        isFrontCamera: Boolean = _state.value.isFrontCamera,
        isOverlay: Boolean = true
    ) {
        if (usingZego) {
            surfaceView.setZOrderMediaOverlay(isOverlay)
            zegoManager?.attachLocalView(surfaceView)
            return
        }
        val engine = rtcEngine ?: return
        surfaceView.setZOrderMediaOverlay(isOverlay)
        val mirrorMode = if (isFrontCamera) {
            Constants.VIDEO_MIRROR_MODE_ENABLED
        } else {
            Constants.VIDEO_MIRROR_MODE_DISABLED
        }
        engine.setupLocalVideo(
            VideoCanvas(surfaceView, VideoCanvas.RENDER_MODE_HIDDEN, 0).apply {
                this.mirrorMode = mirrorMode
            }
        )
    }

    fun attachRemoteView(surfaceView: SurfaceView, remoteUid: Int) {
        if (usingZego) {
            surfaceView.setZOrderMediaOverlay(false)
            zegoManager?.attachRemoteView(surfaceView)
            return
        }
        val engine = rtcEngine ?: return
        surfaceView.setZOrderMediaOverlay(false)
        engine.setupRemoteVideo(
            VideoCanvas(surfaceView, VideoCanvas.RENDER_MODE_HIDDEN, remoteUid).apply {
                this.mirrorMode = Constants.VIDEO_MIRROR_MODE_DISABLED
            }
        )
    }

    fun toggleMute() {
        if (usingZego) {
            zegoManager?.let {
                it.toggleMute()
                _state.value = it.state.value.copy(activeProvider = "zego")
            }
            return
        }
        val next = !_state.value.isMuted
        rtcEngine?.muteLocalAudioStream(next)
        _state.update { it.copy(isMuted = next) }
    }

    fun toggleCamera() {
        if (usingZego) {
            zegoManager?.let {
                it.toggleCamera()
                _state.value = it.state.value.copy(activeProvider = "zego")
            }
            return
        }
        val nextCameraOff = !_state.value.isCameraOff
        if (!nextCameraOff) {
            runCatching {
                rtcEngine?.enableVideo()
                rtcEngine?.startPreview()
            }
        }
        rtcEngine?.muteLocalVideoStream(nextCameraOff)
        runCatching {
            rtcEngine?.updateChannelMediaOptions(
                ChannelMediaOptions().apply {
                    publishCameraTrack = !nextCameraOff
                }
            )
        }
        _state.update { it.copy(isCameraOff = nextCameraOff) }
    }

    fun joinRoomChannel(channelName: String, isVideo: Boolean, localUidSeed: String) {
        joinCall(channelName = channelName, isVideo = isVideo, localUidSeed = localUidSeed)
        _state.update {
            it.copy(
                isSpeakerOn = true,
                statusNote = if (isVideo) "Live Video Room" else "Live Audio Room"
            )
        }
    }

    fun switchCamera() {
        if (usingZego) {
            zegoManager?.let {
                it.switchCamera()
                _state.value = it.state.value.copy(activeProvider = "zego")
            }
            return
        }
        rtcEngine?.switchCamera()
        _state.update { it.copy(isFrontCamera = !it.isFrontCamera) }
    }

    fun toggleDualCamera() {
        _state.update { it.copy(isDualCameraEnabled = !it.isDualCameraEnabled) }
    }

    fun toggleSpeaker() {
        if (usingZego) {
            zegoManager?.let {
                it.toggleSpeaker()
                _state.value = it.state.value.copy(activeProvider = "zego")
            }
            return
        }
        val next = !_state.value.isSpeakerOn
        rtcEngine?.setEnableSpeakerphone(next)
        _state.update { it.copy(isSpeakerOn = next) }
    }

    fun startScreenCaptureWithIntent(resultCode: Int, data: Intent) {
        activeRef = WeakReference(this)
        runCatching {
            ScreenShareForegroundService.start(context.applicationContext, resultCode, data)
        }.onSuccess {
            _state.update { it.copy(isScreenSharing = true, statusNote = "Sharing Screen") }
        }.onFailure {
            _state.update { it.copy(isScreenSharing = false) }
        }
    }

    internal fun onMediaProjectionAcquired(projection: MediaProjection) {
        releaseMediaProjectionOnly()
        activeMediaProjection = projection
        val callback = object : MediaProjection.Callback() {
            override fun onStop() {
                stopScreenCapture()
            }
        }
        mediaProjectionCallback = callback
        runCatching {
            projection.registerCallback(callback, Handler(Looper.getMainLooper()))
        }

        val engine = rtcEngine
        if (engine != null) {
            runCatching {
                engine.setExternalMediaProjection(projection)
                engine.setScreenCaptureScenario(Constants.ScreenScenarioType.SCREEN_SCENARIO_VIDEO)
                val params = ScreenCaptureParameters().apply {
                    captureVideo = true
                    captureAudio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    videoCaptureParameters.width = 1080
                    videoCaptureParameters.height = 1920
                    videoCaptureParameters.framerate = 24
                    videoCaptureParameters.bitrate = 2000
                    audioCaptureParameters.captureSignalVolume = 100
                }
                engine.startScreenCapture(params)
                engine.updateChannelMediaOptions(
                    ChannelMediaOptions().apply {
                        publishScreenCaptureVideo = true
                        publishScreenCaptureAudio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                        publishCameraTrack = false
                    }
                )
            }
        }
        _state.update { it.copy(isScreenSharing = true, statusNote = "Sharing Screen") }
    }

    fun stopScreenCapture() {
        runCatching {
            rtcEngine?.let { engine ->
                engine.stopScreenCapture()
                val keepCam = !_state.value.isCameraOff
                engine.updateChannelMediaOptions(
                    ChannelMediaOptions().apply {
                        publishScreenCaptureVideo = false
                        publishScreenCaptureAudio = false
                        publishCameraTrack = keepCam
                    }
                )
                if (keepCam) {
                    engine.enableVideo()
                    engine.startPreview()
                }
            }
        }
        releaseMediaProjectionOnly()
        ScreenShareForegroundService.stop(context.applicationContext)
        _state.update {
            it.copy(
                isScreenSharing = false,
                statusNote = if (it.remoteUid != null) "Live" else "Connected"
            )
        }
    }

    private fun releaseMediaProjectionOnly() {
        val proj = activeMediaProjection
        val cb = mediaProjectionCallback
        activeMediaProjection = null
        mediaProjectionCallback = null
        if (proj != null) {
            runCatching {
                if (cb != null) proj.unregisterCallback(cb)
                proj.stop()
            }
        }
    }

    fun setScreenSharing(enabled: Boolean) {
        if (!enabled) {
            stopScreenCapture()
        } else {
            _state.update { it.copy(isScreenSharing = true) }
        }
    }

    fun setCameraPausedForVirtualBg(paused: Boolean) {
        val engine = rtcEngine ?: return
        runCatching {
            if (paused) {
                engine.stopPreview()
                engine.enableLocalVideo(false)
            } else if (!_state.value.isCameraOff) {
                engine.enableLocalVideo(true)
                engine.startPreview()
            }
        }
    }

    fun setLowBitrateMode(enabled: Boolean) {
        runCatching {
            val engine = rtcEngine
            if (engine != null) {
                val cfg = if (enabled) {
                    VideoEncoderConfiguration(
                        VideoEncoderConfiguration.VideoDimensions(640, 480),
                        VideoEncoderConfiguration.FRAME_RATE.FRAME_RATE_FPS_15,
                        420,
                        VideoEncoderConfiguration.ORIENTATION_MODE.ORIENTATION_MODE_ADAPTIVE
                    )
                } else {
                    VideoEncoderConfiguration(
                        VideoEncoderConfiguration.VideoDimensions(1920, 1080),
                        VideoEncoderConfiguration.FRAME_RATE.FRAME_RATE_FPS_30,
                        VideoEncoderConfiguration.STANDARD_BITRATE,
                        VideoEncoderConfiguration.ORIENTATION_MODE.ORIENTATION_MODE_ADAPTIVE
                    )
                }
                engine.setVideoEncoderConfiguration(cfg)
            }
        }
        _state.update { it.copy(isLowBitrateMode = enabled) }
    }

    fun setVoiceChanger(preset: AgoraVoiceChangerPreset) {
        runCatching {
            val engine = rtcEngine
            if (engine != null) {
                when (preset) {
                    AgoraVoiceChangerPreset.NORMAL -> {
                        engine.setAudioEffectPreset(Constants.AUDIO_EFFECT_OFF)
                        engine.setLocalVoicePitch(1.0)
                    }
                    AgoraVoiceChangerPreset.DEEP_BASS -> {
                        engine.setAudioEffectPreset(Constants.VOICE_CHANGER_EFFECT_UNCLE)
                        engine.setLocalVoicePitch(0.78)
                    }
                    AgoraVoiceChangerPreset.CYBER_ROBOT -> {
                        engine.setAudioEffectPreset(Constants.VOICE_CHANGER_EFFECT_BOY)
                        engine.setLocalVoicePitch(0.92)
                        engine.setAudioEffectPreset(Constants.ROOM_ACOUSTICS_SPACIAL)
                    }
                    AgoraVoiceChangerPreset.CHIPMUNK -> {
                        engine.setAudioEffectPreset(Constants.VOICE_CHANGER_EFFECT_GIRL)
                        engine.setLocalVoicePitch(1.48)
                    }
                }
            }
        }
        _state.update { it.copy(voiceChangerPreset = preset) }
    }

    fun leaveAndDestroy() {
        try {
            destroyZegoOnly()
            destroyAgoraOnly()
        } catch (_: Throwable) {
        } finally {
            if (activeRef?.get() === this) {
                activeRef = null
            }
            _state.value = AgoraCallUiState()
        }
    }
}
