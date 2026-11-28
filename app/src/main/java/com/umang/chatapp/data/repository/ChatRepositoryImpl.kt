package com.umang.chatapp.data.repository

import com.squareup.moshi.Moshi
import com.umang.chatapp.data.remote.api.ChatApi
import com.umang.chatapp.data.remote.dto.MessageResponseDto
import com.umang.chatapp.data.remote.toReadableMessage
import com.umang.chatapp.data.remote.websocket.ChatOutbox
import com.umang.chatapp.data.remote.websocket.WebSocketManager
import com.umang.chatapp.domain.model.ChatMessage
import com.umang.chatapp.domain.model.DeliveryStatus
import com.umang.chatapp.domain.model.MessageType
import com.umang.chatapp.domain.model.SocketMessage
import com.umang.chatapp.domain.repository.ChatRepository
import com.umang.chatapp.domain.repository.MessageReceipt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import java.time.Instant
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val chatApi: ChatApi,
    private val webSocketManager: WebSocketManager,
    private val outbox: ChatOutbox,
    private val moshi: Moshi,
) : ChatRepository {

    override suspend fun getConversation(peerPhoneNumber: String): Result<List<ChatMessage>> = runCatching {
        chatApi.getConversation(peerPhoneNumber).map { it.toDomain() }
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

    private fun mapError(e: Throwable): Throwable =
        if (e is HttpException) Exception(e.toReadableMessage(moshi)) else e
}

private fun MessageResponseDto.toDomain() = ChatMessage(
    id = id,
    senderPhoneNumber = senderPhoneNumber,
    recipientPhoneNumber = recipientPhoneNumber,
    payload = payload,
    sentAt = sentAt,
    status = status
)

// Incoming CHAT SocketMessages always have sender/recipient/id/timestamp set by the server (see
// ChatWebSocketHandler.handleChat) — the empty-string/SENT fallbacks only guard the domain type's nullability.
private fun SocketMessage.toDomain() = ChatMessage(
    id = id,
    senderPhoneNumber = senderPhoneNumber ?: "",
    recipientPhoneNumber = recipientPhoneNumber ?: "",
    payload = payload,
    sentAt = timestamp,
    status = DeliveryStatus.SENT
)
