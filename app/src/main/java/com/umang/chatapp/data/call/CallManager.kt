package com.umang.chatapp.data.call

import android.util.Log
import com.umang.chatapp.data.remote.websocket.SocketConnectionState
import com.umang.chatapp.data.remote.websocket.WebSocketManager
import com.umang.chatapp.domain.model.CallControls
import com.umang.chatapp.domain.model.CallDirection
import com.umang.chatapp.domain.model.CallEndReason
import com.umang.chatapp.domain.model.CallInfo
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.domain.model.MessageType
import com.umang.chatapp.domain.model.SocketMessage
import com.umang.chatapp.domain.repository.CallRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * The call state machine, following the backend README's call flow:
 *
 *   caller: mint callId → CALL_REQUEST(payload "audio"|"video") → [CALL_ACCEPT] → OFFER → [ANSWER]
 *   callee: [CALL_REQUEST] → ring → CALL_ACCEPT (or CALL_REJECT) → [OFFER] → ANSWER
 *   both:   ICE_CANDIDATE both ways, buffered until the remote description is set; CALL_END to hang up.
 *
 * Server-generated outcomes map to end reasons: CALL_REJECT "busy", CALL_END "missed" (ring timeout)
 * and "peer disconnected", and ERROR frames naming our callId. We also ring out on our own after
 * [ringTimeoutMillis], in case the server's "missed" is lost.
 *
 * Every input (socket frames, connection changes, media callbacks, user actions, timers) is an event
 * on one actor coroutine, so transitions never race, an OFFER that arrives while the callee is still
 * fetching ICE servers simply waits its turn, and tests can drive it deterministically.
 *
 * Only one call exists at a time. A CALL_REQUEST for a different call while we're busy is answered
 * with CALL_REJECT "busy" (the server only does that itself once we've *accepted* a call).
 */
class CallManager(
    private val webSocketManager: WebSocketManager,
    private val scope: CoroutineScope,
    sessionEnded: Flow<Unit>,
    private val iceServers: IceServerProvider,
    private val mediaFactory: CallMediaFactory,
    private val audio: CallAudio,
    private val newCallId: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = System::currentTimeMillis,
    private val ringTimeoutMillis: Long = RING_TIMEOUT_MILLIS,
    private val endedLingerMillis: Long = ENDED_LINGER_MILLIS,
) : CallRepository {

    private val _state = MutableStateFlow<CallState>(CallState.Idle)
    override val state: StateFlow<CallState> = _state.asStateFlow()

    private val _controls = MutableStateFlow(CallControls())
    override val controls: StateFlow<CallControls> = _controls.asStateFlow()

    private sealed interface Event {
        data class Frame(val frame: SocketMessage) : Event
        data class Connection(val state: SocketConnectionState) : Event
        data class Media(val callId: String, val event: MediaEvent) : Event
        data class Start(val peer: String, val isVideo: Boolean) : Event
        data class Push(val callId: String, val caller: String) : Event
        data object Accept : Event
        data object Reject : Event
        data object HangUp : Event
        data object ToggleMicrophone : Event
        data object ToggleCamera : Event
        data object SwitchCamera : Event
        data object ToggleSpeaker : Event
        data object SessionEnded : Event
        data class RingTimeout(val callId: String) : Event
        data class ClearEnded(val callId: String) : Event
        data class PendingAnswerExpired(val callId: String) : Event
    }

    private val events = Channel<Event>(Channel.UNLIMITED)
    private var ringTimer: Job? = null

    /**
     * The user answered (CALL_ACCEPT/CALL_REJECT) before the socket was up, typically right after a
     * push woke the app; sent as soon as it connects, even if a decline already took us back to Idle.
     */
    private var pendingAnswer: Pair<MessageType, String>? = null

    /**
     * Whether the server has seen our socket since this call started. The server ends every call of a
     * user whose socket drops, so a drop only kills the call if the call was live on the server.
     */
    private var connectedDuringCall = false

    // Media for the current call.
    private var media: CallMedia? = null
    private var mediaEvents: Job? = null
    private var remoteDescriptionSet = false
    private val pendingRemoteIce = mutableListOf<String>()

    init {
        scope.launch { for (event in events) handle(event) }
        scope.launch { webSocketManager.incoming.collect { events.send(Event.Frame(it)) } }
        scope.launch { webSocketManager.connectionState.collect { events.send(Event.Connection(it)) } }
        scope.launch { sessionEnded.collect { events.send(Event.SessionEnded) } }
    }

    override fun startCall(peerPhoneNumber: String, isVideo: Boolean) {
        events.trySend(Event.Start(peerPhoneNumber, isVideo))
    }

    override fun onCallPush(callId: String, callerPhoneNumber: String) {
        // Hold the socket right away, not when the event is processed: the push is our only chance.
        webSocketManager.acquire(WebSocketManager.REASON_CALL_PUSH)
        events.trySend(Event.Push(callId, callerPhoneNumber))
    }

    override fun accept() { events.trySend(Event.Accept) }
    override fun reject() { events.trySend(Event.Reject) }
    override fun hangUp() { events.trySend(Event.HangUp) }
    override fun toggleMicrophone() { events.trySend(Event.ToggleMicrophone) }
    override fun toggleCamera() { events.trySend(Event.ToggleCamera) }
    override fun switchCamera() { events.trySend(Event.SwitchCamera) }
    override fun toggleSpeaker() { events.trySend(Event.ToggleSpeaker) }

    private suspend fun handle(event: Event) {
        when (event) {
            is Event.Frame -> onFrame(event.frame)
            is Event.Connection -> onConnection(event.state)
            is Event.Media -> onMedia(event.callId, event.event)
            is Event.Start -> onStart(event.peer, event.isVideo)
            is Event.Push -> onPush(event.callId, event.caller)
            Event.Accept -> onAccept()
            Event.Reject -> onReject()
            Event.HangUp -> onHangUp()
            Event.ToggleMicrophone -> _controls.value.let {
                _controls.value = it.copy(microphoneMuted = !it.microphoneMuted)
                media?.setMicrophoneEnabled(it.microphoneMuted)
            }
            Event.ToggleCamera -> _controls.value.let {
                _controls.value = it.copy(cameraOn = !it.cameraOn)
                media?.setCameraEnabled(!it.cameraOn)
            }
            Event.SwitchCamera -> if (media != null && _controls.value.cameraOn) {
                media?.switchCamera()
                _controls.value = _controls.value.let { it.copy(frontCamera = !it.frontCamera) }
            }
            Event.ToggleSpeaker -> _controls.value.let {
                _controls.value = it.copy(speakerOn = !it.speakerOn)
                audio.setSpeakerOn(!it.speakerOn)
            }
            Event.SessionEnded -> liveCall()?.let {
                send(MessageType.CALL_END, it.callId)
                end(it, CallEndReason.HUNG_UP)
            }
            is Event.RingTimeout -> {
                val current = _state.value
                if (current is CallState.Ringing && current.call.callId == event.callId) {
                    // The server ends it as "missed" at the same moment; this covers a lost frame.
                    send(MessageType.CALL_END, current.call.callId, payload = PAYLOAD_MISSED)
                    end(current.call, CallEndReason.MISSED)
                }
            }
            is Event.ClearEnded -> {
                val current = _state.value
                if (current is CallState.Ended && current.call.callId == event.callId) {
                    _state.value = CallState.Idle
                    webSocketManager.release(WebSocketManager.REASON_CALL)
                    if (pendingAnswer == null) {
                        webSocketManager.release(WebSocketManager.REASON_CALL_PUSH)
                    } else {
                        // Keep the push's hold until the decline is out, but not past the ring timeout.
                        scope.launch {
                            delay(ringTimeoutMillis)
                            events.send(Event.PendingAnswerExpired(event.callId))
                        }
                    }
                }
            }
            is Event.PendingAnswerExpired -> if (pendingAnswer?.second == event.callId) {
                pendingAnswer = null
                if (_state.value is CallState.Idle) webSocketManager.release(WebSocketManager.REASON_CALL_PUSH)
            }
        }
    }

    // ---- starting and answering ---------------------------------------------------------------

    private suspend fun onStart(peer: String, isVideo: Boolean) {
        if (liveCall() != null) return
        val call = CallInfo(newCallId(), peer, isVideo, CallDirection.OUTGOING)
        if (webSocketManager.connectionState.value != SocketConnectionState.CONNECTED) {
            _state.value = CallState.Ringing(call)
            end(call, CallEndReason.CONNECTION_LOST, detail = "offline")
            return
        }
        beginCall(call)
        _state.value = CallState.Ringing(call)
        audio.setRingback(true)
        // Media first, so the local preview shows while it rings and the offer is ready on accept.
        if (!openMedia(call)) return
        val payload = if (isVideo) PAYLOAD_VIDEO else PAYLOAD_AUDIO
        if (!send(MessageType.CALL_REQUEST, call.callId, payload = payload, recipient = peer)) {
            end(call, CallEndReason.CONNECTION_LOST)
            return
        }
        startRingTimer(call)
    }

    private fun onPush(callId: String, caller: String) {
        val current = _state.value
        if (current is CallState.WithCall && current.call.callId == callId) return
        if (liveCall() != null) return // busy; the replay will be rejected
        // Audio/video isn't in the push; the replayed CALL_REQUEST corrects it.
        startRinging(CallInfo(callId, caller, isVideo = false, direction = CallDirection.INCOMING))
    }

    private suspend fun onAccept() {
        val current = _state.value as? CallState.Ringing ?: return
        if (current.call.direction != CallDirection.INCOMING) return
        ringTimer?.cancel()
        beginCall(current.call)
        _state.value = CallState.Connecting(current.call)
        answer(MessageType.CALL_ACCEPT)
        // The caller sends its OFFER as soon as it sees the accept; if that lands while this is still
        // fetching ICE servers it waits in the event queue, behind us.
        openMedia(current.call)
    }

    private fun onReject() {
        val current = _state.value as? CallState.Ringing ?: return
        if (current.call.direction != CallDirection.INCOMING) return
        answer(MessageType.CALL_REJECT)
        end(current.call, CallEndReason.DECLINED)
    }

    private fun onHangUp() {
        val call = liveCall() ?: return
        if (_state.value is CallState.Ringing && call.direction == CallDirection.INCOMING) {
            onReject()
            return
        }
        send(MessageType.CALL_END, call.callId)
        end(call, CallEndReason.HUNG_UP)
    }

    // ---- frames ---------------------------------------------------------------------------------

    private suspend fun onFrame(frame: SocketMessage) {
        val callId = frame.callId
        val call = liveCall()
        val isCurrent = call != null && callId != null && call.callId == callId
        val current = _state.value

        when (frame.type) {
            MessageType.CALL_REQUEST -> {
                val caller = frame.senderPhoneNumber ?: return
                callId ?: return
                val isVideo = frame.payload == PAYLOAD_VIDEO
                when {
                    // The replay of a call we're already ringing for from its push.
                    isCurrent && current is CallState.Ringing ->
                        _state.value = CallState.Ringing(current.call.copy(isVideo = isVideo, peerPhoneNumber = caller))
                    // Accepted from the push before the socket was up: now we can answer.
                    isCurrent && current is CallState.Connecting -> {
                        _state.value = CallState.Connecting(current.call.copy(isVideo = isVideo, peerPhoneNumber = caller))
                        flushPendingAnswer()
                    }
                    call == null -> startRinging(CallInfo(callId, caller, isVideo, CallDirection.INCOMING))
                    else -> send(MessageType.CALL_REJECT, callId, payload = PAYLOAD_BUSY)
                }
            }

            MessageType.CALL_ACCEPT -> if (isCurrent && current is CallState.Ringing &&
                current.call.direction == CallDirection.OUTGOING
            ) {
                ringTimer?.cancel()
                audio.setRingback(false)
                _state.value = CallState.Connecting(current.call)
                val offer = mediaStep(current.call) { createOffer() } ?: return
                send(MessageType.OFFER, current.call.callId, payload = offer)
            }

            MessageType.OFFER -> if (isCurrent && call!!.direction == CallDirection.INCOMING) {
                val sdp = frame.payload ?: return
                val answer = mediaStep(call) { acceptOffer(sdp) } ?: return
                onRemoteDescriptionSet()
                send(MessageType.ANSWER, call.callId, payload = answer)
            }

            MessageType.ANSWER -> if (isCurrent && call!!.direction == CallDirection.OUTGOING) {
                val sdp = frame.payload ?: return
                mediaStep(call) { applyAnswer(sdp) } ?: return
                onRemoteDescriptionSet()
            }

            MessageType.ICE_CANDIDATE -> if (isCurrent) {
                val candidate = frame.payload ?: return
                val target = media
                if (target != null && remoteDescriptionSet) target.addRemoteIceCandidate(candidate)
                else pendingRemoteIce += candidate
            }

            MessageType.CALL_END -> if (isCurrent) {
                val reason = when (frame.payload) {
                    PAYLOAD_MISSED -> CallEndReason.MISSED
                    PAYLOAD_PEER_DISCONNECTED -> CallEndReason.PEER_DISCONNECTED
                    else -> CallEndReason.REMOTE_HUNG_UP
                }
                end(call!!, reason)
            }

            MessageType.CALL_REJECT -> if (isCurrent && call!!.direction == CallDirection.OUTGOING) {
                end(call, if (frame.payload == PAYLOAD_BUSY) CallEndReason.BUSY else CallEndReason.REJECTED)
            }

            MessageType.ERROR -> if (isCurrent) {
                Log.w(TAG, "call ${call!!.callId} refused by server: ${frame.payload}")
                end(call, CallEndReason.ERROR, detail = frame.payload)
            }

            else -> Unit
        }
    }

    private fun onConnection(connection: SocketConnectionState) {
        if (connection == SocketConnectionState.CONNECTED) {
            flushPendingAnswer()
            connectedDuringCall = true
            return
        }
        if (connection == SocketConnectionState.CONNECTING) return
        val call = liveCall() ?: return
        // A push-rung call whose socket hasn't connected yet isn't affected: the server still has it.
        if (connectedDuringCall || call.direction == CallDirection.OUTGOING) {
            end(call, CallEndReason.CONNECTION_LOST)
        }
    }

    private fun onMedia(callId: String, event: MediaEvent) {
        val call = liveCall()?.takeIf { it.callId == callId } ?: return
        when (event) {
            is MediaEvent.LocalIceCandidate -> send(MessageType.ICE_CANDIDATE, callId, payload = event.payload)
            MediaEvent.Connected -> if (_state.value is CallState.Connecting) {
                _state.value = CallState.Active(call, connectedAtMillis = clock())
            }
            MediaEvent.Failed -> {
                send(MessageType.CALL_END, callId, payload = PAYLOAD_MEDIA_FAILED)
                end(call, CallEndReason.MEDIA_FAILED)
            }
        }
    }

    // ---- media ------------------------------------------------------------------------------------

    private suspend fun openMedia(call: CallInfo): Boolean {
        val servers = withTimeoutOrNull(ICE_FETCH_TIMEOUT_MILLIS) { iceServers.forNewCall() }.orEmpty()
        val created = runCatching { mediaFactory.create(servers, call.isVideo) }
            .onFailure { Log.w(TAG, "could not create media: $it") }
            .getOrNull()
        if (created == null) {
            send(MessageType.CALL_END, call.callId, payload = PAYLOAD_MEDIA_FAILED)
            end(call, CallEndReason.MEDIA_FAILED)
            return false
        }
        media = created
        remoteDescriptionSet = false
        mediaEvents = scope.launch { created.events.collect { events.send(Event.Media(call.callId, it)) } }
        return true
    }

    /** Runs one SDP step; on failure or timeout the call ends as MEDIA_FAILED and this returns null. */
    private suspend fun <T> mediaStep(call: CallInfo, step: suspend CallMedia.() -> T): T? {
        val target = media ?: return null
        val result = runCatching { withTimeoutOrNull(MEDIA_STEP_TIMEOUT_MILLIS) { target.step() } }.getOrNull()
        if (result == null) {
            Log.w(TAG, "media step failed for ${call.callId}")
            send(MessageType.CALL_END, call.callId, payload = PAYLOAD_MEDIA_FAILED)
            end(call, CallEndReason.MEDIA_FAILED)
        }
        return result
    }

    private fun onRemoteDescriptionSet() {
        remoteDescriptionSet = true
        val target = media ?: return
        pendingRemoteIce.forEach(target::addRemoteIceCandidate)
        pendingRemoteIce.clear()
    }

    private fun closeMedia() {
        mediaEvents?.cancel()
        mediaEvents = null
        media?.close()
        media = null
        remoteDescriptionSet = false
        pendingRemoteIce.clear()
    }

    // ---- shared ---------------------------------------------------------------------------------

    /** The call in progress, if any (an Ended call is no longer in progress). */
    private fun liveCall(): CallInfo? =
        (_state.value as? CallState.WithCall)?.takeIf { it !is CallState.Ended }?.call

    /** Audio routing and default toggles for a call we're actually going to talk on. */
    private fun beginCall(call: CallInfo) {
        _controls.value = CallControls(cameraOn = call.isVideo, speakerOn = call.isVideo)
        audio.start(call.isVideo)
    }

    /** CALL_ACCEPT / CALL_REJECT, kept until the socket can carry it if it can't right now. */
    private fun answer(type: MessageType) {
        val callId = liveCall()?.callId ?: return
        pendingAnswer = if (send(type, callId)) null else type to callId
    }

    private fun flushPendingAnswer() {
        val (type, callId) = pendingAnswer ?: return
        if (!send(type, callId)) return
        pendingAnswer = null
        if (_state.value is CallState.Idle) webSocketManager.release(WebSocketManager.REASON_CALL_PUSH)
    }

    private fun startRinging(call: CallInfo) {
        pendingAnswer = null
        connectedDuringCall = webSocketManager.connectionState.value == SocketConnectionState.CONNECTED
        _state.value = CallState.Ringing(call)
        webSocketManager.acquire(WebSocketManager.REASON_CALL)
        startRingTimer(call)
    }

    private fun startRingTimer(call: CallInfo) {
        webSocketManager.acquire(WebSocketManager.REASON_CALL)
        connectedDuringCall = connectedDuringCall || call.direction == CallDirection.OUTGOING
        ringTimer?.cancel()
        ringTimer = scope.launch {
            delay(ringTimeoutMillis)
            events.send(Event.RingTimeout(call.callId))
        }
    }

    private fun end(call: CallInfo, reason: CallEndReason, detail: String? = null) {
        if (_state.value is CallState.Ended) return
        ringTimer?.cancel()
        closeMedia()
        audio.stop()
        // A decline queued while offline is still worth delivering; anything else is moot now.
        if (pendingAnswer?.first != MessageType.CALL_REJECT) pendingAnswer = null
        Log.i(TAG, "call ${call.callId} ended: $reason ${detail.orEmpty()}")
        _state.value = CallState.Ended(call, reason, detail)
        scope.launch {
            delay(endedLingerMillis)
            events.send(Event.ClearEnded(call.callId))
        }
    }

    private fun send(type: MessageType, callId: String, payload: String? = null, recipient: String? = null): Boolean =
        webSocketManager.send(SocketMessage(type = type, callId = callId, payload = payload, recipientPhoneNumber = recipient))

    companion object {
        private const val TAG = "VidChatCall"

        /** Matches the server's default CALLS_RING_TIMEOUT_SECONDS. */
        const val RING_TIMEOUT_MILLIS = 45_000L
        const val ENDED_LINGER_MILLIS = 2_500L
        private const val ICE_FETCH_TIMEOUT_MILLIS = 5_000L
        private const val MEDIA_STEP_TIMEOUT_MILLIS = 15_000L

        const val PAYLOAD_VIDEO = "video"
        const val PAYLOAD_AUDIO = "audio"
        const val PAYLOAD_BUSY = "busy"
        const val PAYLOAD_MISSED = "missed"
        const val PAYLOAD_PEER_DISCONNECTED = "peer disconnected"
        const val PAYLOAD_MEDIA_FAILED = "media failed"
    }
}
