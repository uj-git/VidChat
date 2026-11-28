package com.umang.chatapp.data.remote.websocket

import com.umang.chatapp.domain.model.MessageType
import com.umang.chatapp.domain.model.SocketMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

/** The server refused an outgoing message (an ERROR frame naming its id); it won't be retried. */
data class OutboxFailure(val id: String, val code: String?)

/**
 * Outgoing CHAT messages until the server acks them with SENT.
 *
 * Each message gets a client UUID up front, and every resend reuses it: the server stores by that id
 * and re-acks a duplicate without delivering it twice, so resending is always safe. A message is
 * resent when the socket (re)connects, and periodically while it is still unacknowledged (a frame
 * written just before a drop can vanish without either side noticing). It leaves the queue on SENT,
 * or on an ERROR frame for its id, which is reported through [failures].
 *
 * Held in memory only: a message queued while offline is lost if the process dies before it is sent.
 * It is also dropped when the session ends ([sessionEnded]: logout or a rejected token), so nothing
 * queued by one account can go out under the next one to log in.
 */
class ChatOutbox(
    private val webSocketManager: WebSocketManager,
    scope: CoroutineScope,
    sessionEnded: Flow<Unit>,
    private val resendIntervalMillis: Long = RESEND_INTERVAL_MILLIS,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private class Pending(val message: SocketMessage, var sentSinceLastTick: Boolean = false)

    private val pending = LinkedHashMap<String, Pending>()

    private val _failures = MutableSharedFlow<OutboxFailure>(extraBufferCapacity = 16)
    val failures: SharedFlow<OutboxFailure> = _failures.asSharedFlow()

    init {
        scope.launch {
            webSocketManager.connectionState.collect { state ->
                if (state == SocketConnectionState.CONNECTED) resend(onlyIfStale = false)
            }
        }
        scope.launch {
            webSocketManager.incoming.collect { frame ->
                val id = frame.id ?: return@collect
                when (frame.type) {
                    MessageType.SENT -> remove(id)
                    MessageType.ERROR -> if (remove(id)) _failures.tryEmit(OutboxFailure(id, frame.payload))
                    else -> Unit
                }
            }
        }
        scope.launch {
            sessionEnded.collect { synchronized(pending) { pending.clear() } }
        }
        scope.launch {
            while (isActive) {
                delay(resendIntervalMillis)
                resend(onlyIfStale = true)
            }
        }
    }

    /** Queues a CHAT to [recipientPhoneNumber] and sends it now if connected. Returns the frame, id included. */
    fun enqueue(recipientPhoneNumber: String, payload: String): SocketMessage {
        val message = SocketMessage(
            id = newId(),
            type = MessageType.CHAT,
            recipientPhoneNumber = recipientPhoneNumber,
            payload = payload
        )
        val entry = Pending(message)
        synchronized(pending) { pending[message.id!!] = entry }
        if (webSocketManager.send(message)) entry.sentSinceLastTick = true
        return message
    }

    fun pendingIds(): Set<String> = synchronized(pending) { pending.keys.toSet() }

    private fun remove(id: String): Boolean = synchronized(pending) { pending.remove(id) != null }

    // A message counts as stale once a whole tick has passed since it was last written, so a resend
    // happens 1-2 intervals after the previous attempt, never immediately after it.
    private fun resend(onlyIfStale: Boolean) {
        val snapshot = synchronized(pending) { pending.values.toList() }
        for (entry in snapshot) {
            if (onlyIfStale && entry.sentSinceLastTick) {
                entry.sentSinceLastTick = false
                continue
            }
            if (!webSocketManager.send(entry.message)) return
            entry.sentSinceLastTick = true
        }
    }

    private companion object {
        const val RESEND_INTERVAL_MILLIS = 10_000L
    }
}
