package com.umang.chatapp.data.call

import android.util.Log
import com.umang.chatapp.data.remote.websocket.SocketConnectionState
import com.umang.chatapp.data.remote.websocket.WebSocketManager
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

/**
 * The call state machine, following the backend README's call flow. Every input (socket frames,
 * connection changes, user actions, timers) is an event on one actor coroutine, so transitions
 * never race and tests can drive it deterministically.
 *
 * Only one call exists at a time. A CALL_REQUEST for a different call while we're busy is answered
 * with CALL_REJECT "busy" (the server only does that itself once we've *accepted* a call).
 */
class CallManager(
    private val webSocketManager: WebSocketManager,
    private val scope: CoroutineScope,
    sessionEnded: Flow<Unit>,
    private val ringTimeoutMillis: Long = RING_TIMEOUT_MILLIS,
    private val endedLingerMillis: Long = ENDED_LINGER_MILLIS,
) : CallRepository {

    private val _state = MutableStateFlow<CallState>(CallState.Idle)
    override val state: StateFlow<CallState> = _state.asStateFlow()

    private sealed interface Event {
        data class Frame(val frame: SocketMessage) : Event
        data class Connection(val state: SocketConnectionState) : Event
        data class Push(val callId: String, val caller: String) : Event
        data object Accept : Event
        data object Reject : Event
        data object HangUp : Event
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

    init {
        scope.launch { for (event in events) handle(event) }
        scope.launch { webSocketManager.incoming.collect { events.send(Event.Frame(it)) } }
        scope.launch { webSocketManager.connectionState.collect { events.send(Event.Connection(it)) } }
        scope.launch { sessionEnded.collect { events.send(Event.SessionEnded) } }
    }

    override fun onCallPush(callId: String, callerPhoneNumber: String) {
        // Hold the socket right away, not when the event is processed: the push is our only chance.
        webSocketManager.acquire(WebSocketManager.REASON_CALL_PUSH)
        events.trySend(Event.Push(callId, callerPhoneNumber))
    }

    override fun accept() {
        events.trySend(Event.Accept)
    }

    override fun reject() {
        events.trySend(Event.Reject)
    }

    override fun hangUp() {
        events.trySend(Event.HangUp)
    }

    private fun handle(event: Event) {
        when (event) {
            is Event.Frame -> onFrame(event.frame)
            is Event.Connection -> onConnection(event.state)
            is Event.Push -> onPush(event.callId, event.caller)
            Event.Accept -> onAccept()
            Event.Reject -> onReject()
            Event.HangUp -> onHangUp()
            Event.SessionEnded -> (_state.value as? CallState.WithCall)?.let { end(it.call, CallEndReason.HUNG_UP) }
            is Event.RingTimeout -> {
                val current = _state.value
                if (current is CallState.Ringing && current.call.callId == event.callId) {
                    // The server ends it as "missed" at the same moment; this covers a lost frame.
                    send(MessageType.CALL_END, current.call.callId, payload = "missed")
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

    private fun onPush(callId: String, caller: String) {
        val current = _state.value
        if (current is CallState.WithCall && current.call.callId == callId) return
        if (current !is CallState.Idle && current !is CallState.Ended) return // busy; the replay will be rejected
        // Audio/video isn't in the push; the replayed CALL_REQUEST corrects it.
        startRinging(CallInfo(callId, caller, isVideo = false, direction = CallDirection.INCOMING))
    }

    private fun onFrame(frame: SocketMessage) {
        val callId = frame.callId
        val current = _state.value as? CallState.WithCall
        val isCurrent = current != null && callId != null && current.call.callId == callId &&
            current !is CallState.Ended

        when (frame.type) {
            MessageType.CALL_REQUEST -> {
                val caller = frame.senderPhoneNumber ?: return
                callId ?: return
                val isVideo = frame.payload == PAYLOAD_VIDEO
                when {
                    // The replay of a call we're already ringing for from its push.
                    isCurrent && current is CallState.Ringing -> {
                        _state.value = CallState.Ringing(current.call.copy(isVideo = isVideo, peerPhoneNumber = caller))
                    }
                    isCurrent && current is CallState.Connecting -> {
                        // Accepted from the push before the socket was up: answer now.
                        _state.value = CallState.Connecting(current.call.copy(isVideo = isVideo, peerPhoneNumber = caller))
                        flushPendingAnswer()
                    }
                    current == null || current is CallState.Ended ->
                        startRinging(CallInfo(callId, caller, isVideo, CallDirection.INCOMING))
                    else -> send(MessageType.CALL_REJECT, callId, payload = PAYLOAD_BUSY)
                }
            }

            MessageType.CALL_END -> if (isCurrent) {
                val reason = when (frame.payload) {
                    PAYLOAD_MISSED -> CallEndReason.MISSED
                    PAYLOAD_PEER_DISCONNECTED -> CallEndReason.PEER_DISCONNECTED
                    else -> CallEndReason.REMOTE_HUNG_UP
                }
                end(current!!.call, reason)
            }

            MessageType.CALL_REJECT -> if (isCurrent && current!!.call.direction == CallDirection.OUTGOING) {
                end(current.call, if (frame.payload == PAYLOAD_BUSY) CallEndReason.BUSY else CallEndReason.REJECTED)
            }

            MessageType.ERROR -> if (isCurrent) {
                Log.w(TAG, "call ${current!!.call.callId} refused by server: ${frame.payload}")
                end(current.call, CallEndReason.ERROR, detail = frame.payload)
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
        val current = _state.value as? CallState.WithCall ?: return
        if (current is CallState.Ended) return
        // A push-rung call whose socket hasn't connected yet isn't affected: the server still has it.
        if (connectedDuringCall || current.call.direction == CallDirection.OUTGOING) {
            end(current.call, CallEndReason.CONNECTION_LOST)
        }
    }

    private fun onAccept() {
        val current = _state.value as? CallState.Ringing ?: return
        if (current.call.direction != CallDirection.INCOMING) return
        ringTimer?.cancel()
        _state.value = CallState.Connecting(current.call)
        answer(MessageType.CALL_ACCEPT)
    }

    private fun onReject() {
        val current = _state.value as? CallState.Ringing ?: return
        if (current.call.direction != CallDirection.INCOMING) return
        answer(MessageType.CALL_REJECT)
        end(current.call, CallEndReason.DECLINED)
    }

    private fun onHangUp() {
        val current = _state.value as? CallState.WithCall ?: return
        if (current is CallState.Ended) return
        if (current is CallState.Ringing && current.call.direction == CallDirection.INCOMING) {
            onReject()
            return
        }
        send(MessageType.CALL_END, current.call.callId)
        end(current.call, CallEndReason.HUNG_UP)
    }

    /** CALL_ACCEPT / CALL_REJECT, kept until the socket can carry it if it can't right now. */
    private fun answer(type: MessageType) {
        val callId = (_state.value as? CallState.WithCall)?.call?.callId ?: return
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
        ringTimer?.cancel()
        ringTimer = scope.launch {
            delay(ringTimeoutMillis)
            events.send(Event.RingTimeout(call.callId))
        }
    }

    private fun end(call: CallInfo, reason: CallEndReason, detail: String? = null) {
        ringTimer?.cancel()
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

        const val PAYLOAD_VIDEO = "video"
        const val PAYLOAD_AUDIO = "audio"
        const val PAYLOAD_BUSY = "busy"
        const val PAYLOAD_MISSED = "missed"
        const val PAYLOAD_PEER_DISCONNECTED = "peer disconnected"
    }
}
