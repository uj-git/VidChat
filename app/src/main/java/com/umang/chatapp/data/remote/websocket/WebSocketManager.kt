package com.umang.chatapp.data.remote.websocket

import android.util.Log
import com.squareup.moshi.Moshi
import com.umang.chatapp.data.remote.dto.SocketMessageDto
import com.umang.chatapp.domain.model.MessageType
import com.umang.chatapp.domain.model.SocketMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SocketConnectionState { DISCONNECTED, CONNECTING, CONNECTED, WAITING_TO_RECONNECT }

/** Where the manager gets the JWT for the handshake, and who to tell when the server rejects it. */
interface SocketSession {
    val token: String?
    fun onUnauthorized()
}

/**
 * The one WebSocket for the whole authenticated session. Chat, receipts, typing and call signaling
 * all share it (see `Rules.md`), and the server replaces any older connection when a new one opens,
 * so there must never be two: every transition runs on a single actor coroutine, and a new socket is
 * only opened after the previous one has been cancelled. Callbacks from a superseded socket are
 * recognised by their generation number and ignored.
 *
 * The connection is wanted while at least one *reason* holds it ([acquire]/[release]): the app being
 * in the foreground, a call in progress, an incoming-call push being handled. Dropping the last
 * reason closes the socket cleanly, which is what makes the server fall back to push for messages
 * and calls instead of writing into a socket the OS has frozen.
 *
 * While wanted, a dropped connection is retried with exponential backoff and jitter
 * ([ReconnectPolicy]); coming to the foreground or regaining the network retries immediately.
 * A 401 at the handshake means the token is dead, so it ends the session instead of retrying.
 */
class WebSocketManager(
    private val connector: SocketConnector,
    private val session: SocketSession,
    moshi: Moshi,
    private val scope: CoroutineScope,
    private val wsUrl: String,
    private val policy: ReconnectPolicy = ReconnectPolicy(),
) {
    private val messageAdapter = moshi.adapter(SocketMessageDto::class.java)

    private val _incoming = MutableSharedFlow<SocketMessage>(extraBufferCapacity = 256)

    /** Every frame the server sends, parsed; CHAT frames are de-duplicated by id. Includes ERROR frames. */
    val incoming: SharedFlow<SocketMessage> = _incoming.asSharedFlow()

    private val _connectionState = MutableStateFlow(SocketConnectionState.DISCONNECTED)
    val connectionState: StateFlow<SocketConnectionState> = _connectionState.asStateFlow()

    private sealed interface Event {
        data class Acquire(val reason: String) : Event
        data class Release(val reason: String) : Event
        data object ReleaseAll : Event
        data object RetryNow : Event
        data class RetryTimer(val generation: Int) : Event
        data class Opened(val generation: Int) : Event
        data class Dropped(val generation: Int, val httpCode: Int?) : Event
    }

    private val events = Channel<Event>(Channel.UNLIMITED)

    // Only touched on the actor coroutine, except `generation`/`socket`, which the send path and the
    // listener read; both are volatile and only written by the actor.
    private val reasons = mutableSetOf<String>()
    private var attempt = 0
    private var retryJob: Job? = null
    @Volatile private var generation = 0
    @Volatile private var socket: SocketHandle? = null

    private val seenChatIds = object : LinkedHashMap<String, Unit>(SEEN_IDS_CAPACITY, 0.75f, false) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Unit>?) = size > SEEN_IDS_CAPACITY
    }

    init {
        scope.launch { for (event in events) handle(event) }
    }

    /** Keep the connection open for [reason] until [release] is called with the same reason. */
    fun acquire(reason: String) {
        events.trySend(Event.Acquire(reason))
    }

    fun release(reason: String) {
        events.trySend(Event.Release(reason))
    }

    /** Logout: drop every reason and close the socket. */
    fun releaseAll() {
        events.trySend(Event.ReleaseAll)
    }

    /** Foreground or a network change: if we're waiting out a backoff, stop waiting. */
    fun retryNow() {
        events.trySend(Event.RetryNow)
    }

    /**
     * Writes one frame if the socket is open. Fire-and-forget like OkHttp's own `send`: `true` means
     * queued on an open socket, not delivered. Callers that need delivery wait for the server's ack.
     */
    fun send(message: SocketMessage): Boolean {
        if (_connectionState.value != SocketConnectionState.CONNECTED) return false
        val current = socket ?: return false
        return current.send(messageAdapter.toJson(message.toDto()))
    }

    private fun handle(event: Event) {
        when (event) {
            is Event.Acquire -> {
                reasons += event.reason
                if (_connectionState.value == SocketConnectionState.DISCONNECTED ||
                    _connectionState.value == SocketConnectionState.WAITING_TO_RECONNECT
                ) {
                    attempt = 0
                    connectNow()
                }
            }

            is Event.Release -> {
                reasons -= event.reason
                if (reasons.isEmpty()) shutDown()
            }

            Event.ReleaseAll -> {
                reasons.clear()
                shutDown()
            }

            Event.RetryNow -> if (_connectionState.value == SocketConnectionState.WAITING_TO_RECONNECT) {
                attempt = 0
                connectNow()
            }

            is Event.RetryTimer -> if (event.generation == generation &&
                _connectionState.value == SocketConnectionState.WAITING_TO_RECONNECT
            ) {
                connectNow()
            }

            is Event.Opened -> if (event.generation == generation) {
                attempt = 0
                _connectionState.value = SocketConnectionState.CONNECTED
                Log.i(TAG, "connected (generation ${event.generation})")
            }

            is Event.Dropped -> if (event.generation == generation) onDropped(event.httpCode)
        }
    }

    private fun connectNow() {
        retryJob?.cancel()
        retryJob = null
        val token = session.token
        if (token == null || reasons.isEmpty()) {
            shutDown()
            return
        }
        // Never two sockets: the old one (if any) is gone before the new one exists.
        socket?.cancel()
        val myGeneration = ++generation
        _connectionState.value = SocketConnectionState.CONNECTING
        socket = connector.open("$wsUrl?token=$token", listenerFor(myGeneration))
    }

    private fun onDropped(httpCode: Int?) {
        // Already dead as far as the transport is concerned; cancelling makes sure of it.
        socket?.cancel()
        socket = null
        if (httpCode == HTTP_UNAUTHORIZED) {
            Log.w(TAG, "handshake rejected with 401; ending the session")
            reasons.clear()
            _connectionState.value = SocketConnectionState.DISCONNECTED
            session.onUnauthorized()
            return
        }
        if (reasons.isEmpty()) {
            _connectionState.value = SocketConnectionState.DISCONNECTED
            return
        }
        val delayMillis = policy.delayMillis(attempt++)
        val myGeneration = generation
        _connectionState.value = SocketConnectionState.WAITING_TO_RECONNECT
        Log.i(TAG, "connection lost; retry #$attempt in ${delayMillis}ms")
        retryJob = scope.launch {
            delay(delayMillis)
            events.trySend(Event.RetryTimer(myGeneration))
        }
    }

    private fun shutDown() {
        retryJob?.cancel()
        retryJob = null
        attempt = 0
        val current = socket
        socket = null
        // Bumping the generation makes the closing socket's late callbacks no-ops.
        generation++
        current?.close(NORMAL_CLOSURE, "Client disconnect")
        _connectionState.value = SocketConnectionState.DISCONNECTED
    }

    private fun listenerFor(myGeneration: Int) = object : SocketListener {
        override fun onOpen() {
            events.trySend(Event.Opened(myGeneration))
        }

        override fun onMessage(text: String) {
            if (myGeneration != generation) return
            val message = runCatching { messageAdapter.fromJson(text)?.toDomain() }
                .onFailure { Log.w(TAG, "unparseable frame dropped: ${it.message}") }
                .getOrNull() ?: return
            if (message.type == MessageType.CHAT && !firstSighting(message.id)) return
            if (message.type == MessageType.ERROR) {
                Log.w(TAG, "server ERROR ${message.payload} for id=${message.id} callId=${message.callId}")
            }
            _incoming.tryEmit(message)
        }

        override fun onClosed(code: Int, reason: String) {
            events.trySend(Event.Dropped(myGeneration, httpCode = null))
        }

        override fun onFailure(error: Throwable, httpCode: Int?) {
            events.trySend(Event.Dropped(myGeneration, httpCode))
        }
    }

    /** The server replays pending messages on every connect, so the same CHAT can arrive twice. */
    private fun firstSighting(id: String?): Boolean {
        if (id == null) return true
        synchronized(seenChatIds) {
            if (seenChatIds.containsKey(id)) return false
            seenChatIds[id] = Unit
            return true
        }
    }

    companion object {
        private const val TAG = "VidChatSocket"
        private const val NORMAL_CLOSURE = 1000
        private const val HTTP_UNAUTHORIZED = 401
        private const val SEEN_IDS_CAPACITY = 2_000

        const val REASON_FOREGROUND = "foreground"
        const val REASON_CALL = "call"
        const val REASON_CALL_PUSH = "call-push"
    }
}

private fun SocketMessageDto.toDomain() = SocketMessage(
    id = id,
    type = type,
    senderPhoneNumber = senderPhoneNumber,
    recipientPhoneNumber = recipientPhoneNumber,
    payload = payload,
    callId = callId,
    timestamp = timestamp
)

private fun SocketMessage.toDto() = SocketMessageDto(
    id = id,
    type = type,
    senderPhoneNumber = senderPhoneNumber,
    recipientPhoneNumber = recipientPhoneNumber,
    payload = payload,
    callId = callId,
    timestamp = timestamp
)
