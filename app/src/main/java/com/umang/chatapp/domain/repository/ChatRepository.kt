package com.umang.chatapp.domain.repository

import com.umang.chatapp.domain.model.ChatMessage
import com.umang.chatapp.domain.model.DeliveryStatus
import kotlinx.coroutines.flow.Flow

/** A server receipt for one of our own messages (SENT/DELIVERED/SEEN), or a refusal of it. */
data class MessageReceipt(val messageId: String, val status: DeliveryStatus?, val errorCode: String? = null)

interface ChatRepository {
    suspend fun getConversation(peerPhoneNumber: String): Result<List<ChatMessage>>

    /** Every live CHAT message routed to this session, regardless of which conversation it belongs to. */
    fun observeIncomingMessages(): Flow<ChatMessage>

    /** Receipts for messages this user sent; `status == null` means the server rejected it ([MessageReceipt.errorCode]). */
    fun observeReceipts(): Flow<MessageReceipt>

    /**
     * Queues a message and returns it with its client id and status PENDING. It is sent now if the
     * socket is up, otherwise as soon as it reconnects, and resent with the same id until SENT.
     */
    fun sendMessage(senderPhoneNumber: String, recipientPhoneNumber: String, payload: String): ChatMessage
}
