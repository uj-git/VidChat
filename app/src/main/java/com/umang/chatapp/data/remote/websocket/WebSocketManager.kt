package com.umang.chatapp.data.remote.websocket

import com.squareup.moshi.Moshi
import com.umang.chatapp.data.local.TokenManager
import com.umang.chatapp.data.remote.WS_URL
import com.umang.chatapp.data.remote.dto.SocketMessageDto
import com.umang.chatapp.domain.model.SocketMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import javax.inject.Inject
import javax.inject.Singleton

enum class SocketConnectionState { DISCONNECTED, CONNECTING, CONNECTED }

/**
 * Single WebSocket connection for the whole authenticated session — connect once after login,
 * dispatch every incoming [SocketMessage] by its `type` to whichever ViewModel is listening on
 * [incoming]. Chat (C2/C3/C4/C5) and, later, call signaling (Phase D) both consume this same
 * instance rather than opening their own connections — see `Rules.md`.
 */
@Singleton
class WebSocketManager @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val tokenManager: TokenManager,
    moshi: Moshi,
) {
    private val messageAdapter = moshi.adapter(SocketMessageDto::class.java)
    private var webSocket: WebSocket? = null

    private val _incoming = MutableSharedFlow<SocketMessage>(extraBufferCapacity = 64)
    val incoming: SharedFlow<SocketMessage> = _incoming.asSharedFlow()

    private val _connectionState = MutableStateFlow(SocketConnectionState.DISCONNECTED)
    val connectionState: StateFlow<SocketConnectionState> = _connectionState.asStateFlow()

    fun connect() {
        if (_connectionState.value != SocketConnectionState.DISCONNECTED) return
        val token = tokenManager.token ?: return

        _connectionState.value = SocketConnectionState.CONNECTING
        val request = Request.Builder().url("$WS_URL?token=$token").build()
        webSocket = okHttpClient.newWebSocket(request, listener)
    }

    fun disconnect() {
        webSocket?.close(NORMAL_CLOSURE, "Client disconnect")
        webSocket = null
        _connectionState.value = SocketConnectionState.DISCONNECTED
    }

    /** Fire-and-forget, matching OkHttp's own `WebSocket.send` contract — queues the frame, doesn't suspend. */
    fun send(message: SocketMessage): Boolean {
        val socket = webSocket ?: return false
        return socket.send(messageAdapter.toJson(message.toDto()))
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            _connectionState.value = SocketConnectionState.CONNECTED
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val dto = runCatching { messageAdapter.fromJson(text) }.getOrNull() ?: return
            _incoming.tryEmit(dto.toDomain())
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            _connectionState.value = SocketConnectionState.DISCONNECTED
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            _connectionState.value = SocketConnectionState.DISCONNECTED
        }
    }

    private companion object {
        const val NORMAL_CLOSURE = 1000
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
