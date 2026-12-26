package com.arshfaris.xflox.rtc

import android.app.Application
import android.content.Context
import android.view.SurfaceView
import com.arshfaris.xflox.config.AppConfig
import im.zego.zegoexpress.ZegoExpressEngine
import im.zego.zegoexpress.callback.IZegoEventHandler
import im.zego.zegoexpress.constants.ZegoScenario
import im.zego.zegoexpress.constants.ZegoUpdateType
import im.zego.zegoexpress.constants.ZegoViewMode
import im.zego.zegoexpress.entity.ZegoCanvas
import im.zego.zegoexpress.entity.ZegoEngineProfile
import im.zego.zegoexpress.entity.ZegoRoomConfig
import im.zego.zegoexpress.entity.ZegoStream
import im.zego.zegoexpress.entity.ZegoUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

/**
 * Lazy ZegoCloud Express SDK backup calling engine (second 10,000 mins).
 * Never initialized simultaneously with Agora RtcEngine.
 */
class ZegoCallManager(private val context: Context) {

    private var engine: ZegoExpressEngine? = null
    private var currentRoomId: String = ""
    private var currentStreamId: String = ""
    private var remoteStreamId: String? = null
    private var pendingLocalView: SurfaceView? = null
    private var pendingRemoteView: SurfaceView? = null
    private var isVideoCall: Boolean = false

    private val _state = MutableStateFlow(AgoraCallUiState(activeProvider = "zego"))
    val state: StateFlow<AgoraCallUiState> = _state.asStateFlow()

    private val eventHandler = object : IZegoEventHandler() {
        override fun onRoomStreamUpdate(
            roomID: String?,
            updateType: ZegoUpdateType?,
            streamList: ArrayList<ZegoStream>?,
            extendedData: JSONObject?
        ) {
            val streams = streamList ?: return
            if (updateType == ZegoUpdateType.ADD) {
                val first = streams.firstOrNull { it.streamID != currentStreamId } ?: return
                remoteStreamId = first.streamID
                val remoteUidHash = (kotlin.math.abs(first.user.userID.hashCode()) % 900_000) + 100_000
                pendingRemoteView?.let { view ->
                    runCatching {
                        engine?.startPlayingStream(
                            first.streamID,
                            ZegoCanvas(view).apply { viewMode = ZegoViewMode.ASPECT_FILL }
                        )
                    }
                } ?: run {
                    runCatching { engine?.startPlayingStream(first.streamID) }
                }
                _state.update {
                    it.copy(
                        remoteUid = remoteUidHash,
                        remoteUids = it.remoteUids + remoteUidHash,
                        statusNote = "Live (ZegoCloud)",
                        activeProvider = "zego"
                    )
                }
            } else if (updateType == ZegoUpdateType.DELETE) {
                val removed = streams.map { (kotlin.math.abs(it.user.userID.hashCode()) % 900_000) + 100_000 }.toSet()
                _state.update {
                    val remaining = it.remoteUids - removed
                    it.copy(
                        remoteUid = remaining.firstOrNull(),
                        remoteUids = remaining,
                        statusNote = if (remaining.isEmpty()) "Peer left" else "Live (ZegoCloud)"
                    )
                }
            }
        }
    }

    fun joinCall(channelName: String, isVideo: Boolean, localUidSeed: String): Boolean {
        isVideoCall = isVideo
        if (!AppConfig.isZegoConfigured()) {
            _state.update {
                it.copy(
                    isEngineReady = false,
                    isJoined = true,
                    isCameraOff = !isVideo,
                    isSpeakerOn = isVideo,
                    activeProvider = "zego",
                    statusNote = "ZegoCloud keys not configured"
                )
            }
            return false
        }
        return try {
            val app = context.applicationContext as? Application ?: return false
            if (engine == null) {
                val profile = ZegoEngineProfile().apply {
                    appID = AppConfig.ZEGO_APP_ID
                    appSign = AppConfig.ZEGO_APP_SIGN
                    scenario = ZegoScenario.COMMUNICATION
                    application = app
                }
                engine = ZegoExpressEngine.createEngine(profile, eventHandler)
            }
            val zego = engine ?: return false
            currentRoomId = channelName
            val cleanUid = localUidSeed.replace(Regex("[^a-zA-Z0-9_]"), "").take(32).ifBlank { "u_${System.currentTimeMillis()}" }
            currentStreamId = "${channelName}_$cleanUid"
            val roomConfig = ZegoRoomConfig().apply { isUserStatusNotify = true }
            zego.enableCamera(isVideo)
            zego.muteMicrophone(false)
            zego.setAudioRouteToSpeaker(isVideo)
            zego.loginRoom(channelName, ZegoUser(cleanUid, cleanUid), roomConfig) { err, _ ->
                if (err == 0) {
                    if (isVideo) {
                        val canvas = pendingLocalView?.let { v ->
                            ZegoCanvas(v).apply { viewMode = ZegoViewMode.ASPECT_FILL }
                        }
                        if (canvas != null) zego.startPreview(canvas)
                    }
                    zego.startPublishingStream(currentStreamId)
                    _state.update {
                        it.copy(
                            isEngineReady = true,
                            isJoined = true,
                            isCameraOff = !isVideo,
                            isSpeakerOn = isVideo,
                            activeProvider = "zego",
                            statusNote = "Connected • Waiting for peer"
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isEngineReady = false,
                            activeProvider = "zego",
                            statusNote = "Zego error ($err)"
                        )
                    }
                }
            }
            _state.update {
                it.copy(
                    isEngineReady = true,
                    isCameraOff = !isVideo,
                    isSpeakerOn = isVideo,
                    activeProvider = "zego",
                    statusNote = "Joining backup call..."
                )
            }
            true
        } catch (t: Throwable) {
            _state.update {
                it.copy(
                    isEngineReady = false,
                    activeProvider = "zego",
                    statusNote = t.localizedMessage ?: "Unable to start ZegoCloud call"
                )
            }
            false
        }
    }

    fun attachLocalView(surfaceView: SurfaceView) {
        pendingLocalView = surfaceView
        if (!isVideoCall) return
        runCatching {
            engine?.startPreview(
                ZegoCanvas(surfaceView).apply { viewMode = ZegoViewMode.ASPECT_FILL }
            )
        }
    }

    fun attachRemoteView(surfaceView: SurfaceView) {
        pendingRemoteView = surfaceView
        val stream = remoteStreamId ?: return
        runCatching {
            engine?.startPlayingStream(
                stream,
                ZegoCanvas(surfaceView).apply { viewMode = ZegoViewMode.ASPECT_FILL }
            )
        }
    }

    fun toggleMute() {
        val next = !_state.value.isMuted
        runCatching { engine?.muteMicrophone(next) }
        _state.update { it.copy(isMuted = next) }
    }

    fun toggleCamera() {
        val nextOff = !_state.value.isCameraOff
        runCatching { engine?.enableCamera(!nextOff) }
        _state.update { it.copy(isCameraOff = nextOff) }
    }

    fun toggleSpeaker() {
        val next = !_state.value.isSpeakerOn
        runCatching { engine?.setAudioRouteToSpeaker(next) }
        _state.update { it.copy(isSpeakerOn = next) }
    }

    fun switchCamera() {
        val nextFront = !_state.value.isFrontCamera
        runCatching { engine?.useFrontCamera(nextFront) }
        _state.update { it.copy(isFrontCamera = nextFront) }
    }

    fun leaveAndDestroy() {
        runCatching {
            engine?.stopPreview()
            engine?.stopPublishingStream()
            remoteStreamId?.let { engine?.stopPlayingStream(it) }
            if (currentRoomId.isNotBlank()) engine?.logoutRoom(currentRoomId)
        }
        runCatching { ZegoExpressEngine.destroyEngine(null) }
        engine = null
        currentRoomId = ""
        currentStreamId = ""
        remoteStreamId = null
        pendingLocalView = null
        pendingRemoteView = null
        _state.value = AgoraCallUiState(activeProvider = "zego")
    }
}
