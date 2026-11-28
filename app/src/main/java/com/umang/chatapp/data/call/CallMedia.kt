package com.umang.chatapp.data.call

import kotlinx.coroutines.flow.Flow

/** What the media layer reports back to [CallManager]. */
sealed interface MediaEvent {
    /** A local ICE candidate, already serialised for the ICE_CANDIDATE frame's payload. */
    data class LocalIceCandidate(val payload: String) : MediaEvent

    /** ICE/DTLS is up: audio (and video) is flowing. */
    data object Connected : MediaEvent

    /** The transport failed and won't recover on its own. */
    data object Failed : MediaEvent
}

/**
 * One call's peer connection and local capture. SDP and ICE payloads are opaque strings: they're
 * produced and consumed only by the two apps, and the server never parses them. Kept behind an
 * interface so the signaling state machine is testable without libwebrtc.
 */
interface CallMedia {
    val events: Flow<MediaEvent>

    /** Caller: create the offer and set it as the local description; returns its SDP. */
    suspend fun createOffer(): String

    /** Callee: apply the caller's offer, create the answer and set it locally; returns its SDP. */
    suspend fun acceptOffer(offerSdp: String): String

    /** Caller: apply the callee's answer. */
    suspend fun applyAnswer(answerSdp: String)

    /** Only valid once a remote description is set; [CallManager] buffers until then. */
    fun addRemoteIceCandidate(payload: String)

    fun setMicrophoneEnabled(enabled: Boolean)
    fun setCameraEnabled(enabled: Boolean)
    fun switchCamera()
    fun close()
}

fun interface CallMediaFactory {
    fun create(iceServers: List<IceServer>, isVideo: Boolean): CallMedia
}

/** Audio routing and focus for the duration of a call. */
interface CallAudio {
    fun start(isVideo: Boolean)
    fun setSpeakerOn(on: Boolean)

    /** Ringback for the caller while the callee's phone rings. */
    fun setRingback(playing: Boolean)
    fun stop()
}
