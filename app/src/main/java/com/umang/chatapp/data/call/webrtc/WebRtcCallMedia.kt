package com.umang.chatapp.data.call.webrtc

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.umang.chatapp.data.call.CallMedia
import com.umang.chatapp.data.call.CallMediaFactory
import com.umang.chatapp.data.call.IceServer
import com.umang.chatapp.data.call.MediaEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.JavaI420Buffer
import org.webrtc.VideoFrame
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
class WebRtcCallMediaFactory @Inject constructor(
    @ApplicationContext private val context: Context,
    private val environment: WebRtcEnvironment,
) : CallMediaFactory {
    override fun create(iceServers: List<IceServer>, isVideo: Boolean): CallMedia =
        WebRtcCallMedia(context, environment, iceServers, isVideo)
}

/**
 * One call's PeerConnection (unified plan) with a microphone track and, for video, a camera track.
 * A video call without camera permission still negotiates a receive-only video transceiver, so it
 * sees the other side; an audio call never touches the camera.
 *
 * ICE candidates travel as JSON {sdpMid, sdpMLineIndex, candidate}; SDP travels as the raw string.
 */
class WebRtcCallMedia(
    private val context: Context,
    private val environment: WebRtcEnvironment,
    iceServers: List<IceServer>,
    private val isVideo: Boolean,
) : CallMedia {

    private val eventChannel = Channel<MediaEvent>(Channel.UNLIMITED)
    override val events: Flow<MediaEvent> = eventChannel.receiveAsFlow()

    private val factory = environment.factory
    private val peerConnection: PeerConnection
    private val audioTrack: AudioTrack
    private var videoTrack: VideoTrack? = null
    private var videoSource: VideoSource? = null
    private var capturer: CameraVideoCapturer? = null
    private var textureHelper: SurfaceTextureHelper? = null
    private var capturing = false
    private var connectedOnce = false

    private val observer = object : PeerConnection.Observer {
        override fun onIceCandidate(candidate: IceCandidate) {
            val json = JSONObject()
                .put(KEY_MID, candidate.sdpMid)
                .put(KEY_MLINE, candidate.sdpMLineIndex)
                .put(KEY_CANDIDATE, candidate.sdp)
            eventChannel.trySend(MediaEvent.LocalIceCandidate(json.toString()))
        }

        override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
            Log.i(TAG, "peer connection: $newState")
            when (newState) {
                PeerConnection.PeerConnectionState.CONNECTED -> if (!connectedOnce) {
                    connectedOnce = true
                    eventChannel.trySend(MediaEvent.Connected)
                }
                // DISCONNECTED is often a blip (Wi-Fi roam); FAILED is ICE giving up.
                PeerConnection.PeerConnectionState.FAILED -> eventChannel.trySend(MediaEvent.Failed)
                else -> Unit
            }
        }

        override fun onTrack(transceiver: RtpTransceiver) {
            val track = transceiver.receiver.track()
            if (track is VideoTrack) environment.publishRemote(track)
        }

        override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit
        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
            Log.i(TAG, "ice connection: $state")
        }
        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) = Unit
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit
        override fun onAddStream(stream: MediaStream) = Unit
        override fun onRemoveStream(stream: MediaStream) = Unit
        override fun onDataChannel(channel: DataChannel) = Unit
        override fun onRenegotiationNeeded() = Unit
        override fun onAddTrack(receiver: RtpReceiver, streams: Array<out MediaStream>) = Unit
    }

    init {
        val config = PeerConnection.RTCConfiguration(
            iceServers.map { server ->
                PeerConnection.IceServer.builder(server.urls)
                    .apply {
                        server.username?.let(::setUsername)
                        server.credential?.let(::setPassword)
                    }
                    .createIceServer()
            }
        ).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        peerConnection = checkNotNull(factory.createPeerConnection(config, observer)) { "createPeerConnection failed" }

        audioTrack = factory.createAudioTrack(AUDIO_TRACK_ID, factory.createAudioSource(MediaConstraints()))
        peerConnection.addTrack(audioTrack, listOf(STREAM_ID))

        if (isVideo) {
            if (granted(Manifest.permission.CAMERA)) startCamera()
            if (videoTrack == null) {
                peerConnection.addTransceiver(
                    MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
                    RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY)
                )
            }
        }
        environment.publish(local = videoTrack, remote = null)
    }

    private fun startCamera() {
        val enumerator = Camera2Enumerator(context)
        val name = enumerator.deviceNames.firstOrNull(enumerator::isFrontFacing)
            ?: enumerator.deviceNames.firstOrNull()
            ?: return
        val cameraCapturer = enumerator.createCapturer(name, null) ?: return
        val helper = SurfaceTextureHelper.create("VidChatCapture", environment.eglBase.eglBaseContext)
        val source = factory.createVideoSource(false)
        cameraCapturer.initialize(helper, context, source.capturerObserver)
        cameraCapturer.startCapture(CAPTURE_WIDTH, CAPTURE_HEIGHT, CAPTURE_FPS)
        capturing = true
        val track = factory.createVideoTrack(VIDEO_TRACK_ID, source)
        peerConnection.addTrack(track, listOf(STREAM_ID))
        capturer = cameraCapturer
        textureHelper = helper
        videoSource = source
        videoTrack = track
    }

    override suspend fun createOffer(): String {
        val offer = createSdp(isOffer = true)
        setLocal(offer)
        return offer.description
    }

    override suspend fun acceptOffer(offerSdp: String): String {
        setRemote(SessionDescription(SessionDescription.Type.OFFER, offerSdp))
        val answer = createSdp(isOffer = false)
        setLocal(answer)
        return answer.description
    }

    override suspend fun applyAnswer(answerSdp: String) {
        setRemote(SessionDescription(SessionDescription.Type.ANSWER, answerSdp))
    }

    override fun addRemoteIceCandidate(payload: String) {
        runCatching {
            val json = JSONObject(payload)
            peerConnection.addIceCandidate(
                IceCandidate(json.getString(KEY_MID), json.getInt(KEY_MLINE), json.getString(KEY_CANDIDATE))
            )
        }.onFailure { Log.w(TAG, "bad remote ICE candidate: $it") }
    }

    override fun setMicrophoneEnabled(enabled: Boolean) {
        audioTrack.setEnabled(enabled)
    }

    /**
     * Off stops the capturer, so the camera (and its privacy indicator) is really off. With no frames
     * at all the other side would just freeze on our last one, so a black frame is fed to the source
     * once a second instead until the camera comes back.
     */
    override fun setCameraEnabled(enabled: Boolean) {
        val cameraCapturer = capturer ?: return
        if (enabled && !capturing) {
            blackFrames = false
            cameraCapturer.startCapture(CAPTURE_WIDTH, CAPTURE_HEIGHT, CAPTURE_FPS)
            capturing = true
        } else if (!enabled && capturing) {
            runCatching { cameraCapturer.stopCapture() }
            capturing = false
            blackFrames = true
            sendBlackFrame()
        }
    }

    @Volatile private var blackFrames = false

    private fun sendBlackFrame() {
        val helper = textureHelper ?: return
        val source = videoSource ?: return
        if (!blackFrames) return
        val buffer = JavaI420Buffer.allocate(BLACK_WIDTH, BLACK_HEIGHT)
        fill(buffer.dataY, LUMA_BLACK)
        fill(buffer.dataU, CHROMA_NEUTRAL)
        fill(buffer.dataV, CHROMA_NEUTRAL)
        val frame = VideoFrame(buffer, 0, System.nanoTime())
        source.capturerObserver.onFrameCaptured(frame)
        frame.release()
        helper.handler.postDelayed(::sendBlackFrame, BLACK_FRAME_INTERVAL_MILLIS)
    }

    private fun fill(plane: java.nio.ByteBuffer, value: Byte) {
        while (plane.hasRemaining()) plane.put(value)
        plane.rewind()
    }

    override fun switchCamera() {
        capturer?.switchCamera(null)
    }

    override fun close() {
        blackFrames = false
        environment.publish(local = null, remote = null)
        runCatching { if (capturing) capturer?.stopCapture() }
        capturer?.dispose()
        textureHelper?.dispose()
        // close() then dispose(): dispose also frees the tracks and transceivers it owns.
        peerConnection.close()
        peerConnection.dispose()
        videoSource?.dispose()
        eventChannel.close()
    }

    private suspend fun createSdp(isOffer: Boolean): SessionDescription = suspendCancellableCoroutine { cont ->
        val sdpObserver = object : SdpObserver {
            override fun onCreateSuccess(description: SessionDescription) = cont.resume(description)
            override fun onCreateFailure(error: String?) = cont.resumeWithException(IllegalStateException(error))
            override fun onSetSuccess() = Unit
            override fun onSetFailure(error: String?) = Unit
        }
        val constraints = MediaConstraints().apply {
            mandatory += MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true")
            mandatory += MediaConstraints.KeyValuePair("OfferToReceiveVideo", isVideo.toString())
        }
        if (isOffer) peerConnection.createOffer(sdpObserver, constraints)
        else peerConnection.createAnswer(sdpObserver, constraints)
    }

    private suspend fun setLocal(description: SessionDescription) = setDescription { peerConnection.setLocalDescription(it, description) }

    private suspend fun setRemote(description: SessionDescription) = setDescription { peerConnection.setRemoteDescription(it, description) }

    private suspend fun setDescription(apply: (SdpObserver) -> Unit): Unit = suspendCancellableCoroutine { cont ->
        apply(object : SdpObserver {
            override fun onCreateSuccess(description: SessionDescription?) = Unit
            override fun onCreateFailure(error: String?) = Unit
            override fun onSetSuccess() = cont.resume(Unit)
            override fun onSetFailure(error: String?) = cont.resumeWithException(IllegalStateException(error))
        })
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val TAG = "VidChatMedia"
        const val STREAM_ID = "vidchat"
        const val AUDIO_TRACK_ID = "audio0"
        const val VIDEO_TRACK_ID = "video0"
        const val CAPTURE_WIDTH = 1280
        const val CAPTURE_HEIGHT = 720
        const val CAPTURE_FPS = 30
        const val BLACK_WIDTH = 320
        const val BLACK_HEIGHT = 240
        const val BLACK_FRAME_INTERVAL_MILLIS = 1_000L
        const val LUMA_BLACK: Byte = 16
        const val CHROMA_NEUTRAL: Byte = 128.toByte()
        const val KEY_MID = "sdpMid"
        const val KEY_MLINE = "sdpMLineIndex"
        const val KEY_CANDIDATE = "candidate"
    }
}
