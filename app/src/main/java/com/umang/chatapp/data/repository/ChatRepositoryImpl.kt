package com.umang.chatapp.data.repository

import com.squareup.moshi.Moshi
import com.umang.chatapp.data.remote.api.ChatApi
import com.umang.chatapp.data.remote.dto.ConversationResponseDto
import com.umang.chatapp.data.remote.dto.MessageResponseDto
import com.umang.chatapp.data.remote.toReadableMessage
import com.umang.chatapp.data.remote.websocket.ChatOutbox
import com.umang.chatapp.data.remote.websocket.SocketConnectionState
import com.umang.chatapp.data.remote.websocket.WebSocketManager
import com.umang.chatapp.domain.model.ChatMessage
import com.umang.chatapp.domain.model.Conversation
import com.umang.chatapp.domain.model.DeliveryStatus
import com.umang.chatapp.domain.model.MessageType
import com.umang.chatapp.domain.model.SocketMessage
import com.umang.chatapp.domain.repository.ChatRepository
import com.umang.chatapp.domain.repository.MessageReceipt
import com.umang.chatapp.domain.repository.TypingEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import retrofit2.HttpException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val chatApi: ChatApi,
    private val webSocketManager: WebSocketManager,
    private val outbox: ChatOutbox,
    private val moshi: Moshi,
) : ChatRepository {

    override suspend fun getConversations(): Result<List<Conversation>> = runCatching {
        chatApi.getConversations().map { it.toDomain() }
    }.recoverCatching { e -> throw mapError(e) }

    override suspend fun getMessages(
        peerPhoneNumber: String,
        page: Int,
        size: Int,
        since: Instant?,
    ): Result<List<ChatMessage>> = runCatching {
        chatApi.getMessages(peerPhoneNumber, page, size, since?.toString()).map { it.toDomain() }
    }.recoverCatching { e -> throw mapError(e) }

    override fun observeIncomingMessages(): Flow<ChatMessage> =
        webSocketManager.incoming
            .filter { it.type == MessageType.CHAT }
            .map { it.toDomain() }

    override fun observeReceipts(): Flow<MessageReceipt> = merge(
        webSocketManager.incoming.mapNotNull { frame ->
            val id = frame.id ?: return@mapNotNull null
            when (frame.type) {
                MessageType.SENT -> MessageReceipt(id, DeliveryStatus.SENT)
                MessageType.DELIVERED -> MessageReceipt(id, DeliveryStatus.DELIVERED)
                // A SEEN frame reaching us is always the peer reading *our* message: the server only
                // forwards SEEN to the original sender.
                MessageType.SEEN -> MessageReceipt(id, DeliveryStatus.SEEN)
                else -> null
            }
        },
        outbox.failures.map { MessageReceipt(it.id, status = null, errorCode = it.code) }
    )

    override fun observeTyping(): Flow<TypingEvent> =
        webSocketManager.incoming.mapNotNull { frame ->
            if (frame.type != MessageType.TYPING) return@mapNotNull null
            val peer = frame.senderPhoneNumber ?: return@mapNotNull null
            TypingEvent(peer, isTyping = frame.payload != TYPING_STOPPED)
        }

    // StateFlow replays its current value; drop it so only real transitions into CONNECTED count.
    override fun observeReconnects(): Flow<Unit> =
        webSocketManager.connectionState
            .drop(1)
            .filter { it == SocketConnectionState.CONNECTED }
            .map { }

    override fun sendMessage(senderPhoneNumber: String, recipientPhoneNumber: String, payload: String): ChatMessage {
        val frame = outbox.enqueue(recipientPhoneNumber, payload)
        return ChatMessage(
            id = frame.id,
            senderPhoneNumber = senderPhoneNumber,
            recipientPhoneNumber = recipientPhoneNumber,
            payload = payload,
            sentAt = Instant.now(),
            status = DeliveryStatus.PENDING
        )
    }

    override fun markSeen(messageId: String): Boolean =
        webSocketManager.send(SocketMessage(id = messageId, type = MessageType.SEEN))

    override fun sendTyping(recipientPhoneNumber: String, isTyping: Boolean) {
        webSocketManager.send(
            SocketMessage(
                type = MessageType.TYPING,
                recipientPhoneNumber = recipientPhoneNumber,
                payload = if (isTyping) TYPING_STARTED else TYPING_STOPPED
            )
        )
    }

    private fun mapError(e: Throwable): Throwable =
        if (e is HttpException) Exception(e.toReadableMessage(moshi)) else e

    private companion object {
        // TYPING's payload is free-form on the server; these two values are this app's convention.
        const val TYPING_STARTED = "true"
        const val TYPING_STOPPED = "false"
    }
}

private fun MessageResponseDto.toDomain() = ChatMessage(
    id = id,
    senderPhoneNumber = senderPhoneNumber,
    recipientPhoneNumber = recipientPhoneNumber,
    payload = payload,
    sentAt = sentAt,
    status = status
)

private fun ConversationResponseDto.toDomain() = Conversation(
    peerPhoneNumber = peerPhoneNumber,
    peerDisplayName = peerDisplayName,
    peerUsername = peerUsername,
    lastMessage = lastMessage?.let {
        ChatMessage(
            id = it.id,
            senderPhoneNumber = it.senderPhoneNumber,
            recipientPhoneNumber = if (it.senderPhoneNumber == peerPhoneNumber) "" else peerPhoneNumber,
            payload = it.payload,
            sentAt = it.sentAt,
            status = it.status
        )
    },
    unreadCount = unreadCount
)

// A live CHAT reaching us has, by definition, been delivered to this device; the server sets
// sender/recipient/id/timestamp itself, so the fallbacks only satisfy the domain type's nullability.
private fun SocketMessage.toDomain() = ChatMessage(
    id = id,
    senderPhoneNumber = senderPhoneNumber ?: "",
    recipientPhoneNumber = recipientPhoneNumber ?: "",
    payload = payload,
    sentAt = timestamp,
    status = DeliveryStatus.DELIVERED
)
