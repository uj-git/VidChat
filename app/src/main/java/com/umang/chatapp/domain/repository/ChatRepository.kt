package com.umang.chatapp.domain.repository

import com.umang.chatapp.domain.model.ChatMessage
import com.umang.chatapp.domain.model.Conversation
import com.umang.chatapp.domain.model.DeliveryStatus
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** A server receipt for one of our own messages (SENT/DELIVERED/SEEN), or a refusal of it. */
data class MessageReceipt(val messageId: String, val status: DeliveryStatus?, val errorCode: String? = null)

/** The peer started (`true`) or stopped typing to us. */
data class TypingEvent(val peerPhoneNumber: String, val isTyping: Boolean)

interface ChatRepository {
    suspend fun getConversations(): Result<List<Conversation>>

    /** One page of history with [peerPhoneNumber], newest first; [since] (exclusive) limits it to newer messages. */
    suspend fun getMessages(
        peerPhoneNumber: String,
        page: Int = 0,
        size: Int = DEFAULT_PAGE_SIZE,
        since: Instant? = null,
    ): Result<List<ChatMessage>>

    /** Every live CHAT message routed to this session, regardless of which conversation it belongs to. */
    fun observeIncomingMessages(): Flow<ChatMessage>

    /** Receipts for messages this user sent; `status == null` means the server rejected it ([MessageReceipt.errorCode]). */
    fun observeReceipts(): Flow<MessageReceipt>

    fun observeTyping(): Flow<TypingEvent>

    /** Emits each time the real-time connection is (re)established, so screens can catch up over REST. */
    fun observeReconnects(): Flow<Unit>

    /**
     * Queues a message and returns it with its client id and status PENDING. It is sent now if the
     * socket is up, otherwise as soon as it reconnects, and resent with the same id until SENT.
     */
    fun sendMessage(senderPhoneNumber: String, recipientPhoneNumber: String, payload: String): ChatMessage

    /** Tells the sender we've read [messageId]. `false` if it couldn't be sent right now (offline). */
    fun markSeen(messageId: String): Boolean

    fun sendTyping(recipientPhoneNumber: String, isTyping: Boolean)

    companion object {
        const val DEFAULT_PAGE_SIZE = 50
    }
}
