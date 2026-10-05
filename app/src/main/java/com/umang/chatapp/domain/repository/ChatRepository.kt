package com.umang.chatapp.domain.repository

import com.umang.chatapp.domain.model.ChatMessage
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    suspend fun getConversation(peerPhoneNumber: String): Result<List<ChatMessage>>

    /** Every live CHAT message routed to this session, regardless of which conversation it belongs to. */
    fun observeIncomingMessages(): Flow<ChatMessage>

    fun sendMessage(recipientPhoneNumber: String, payload: String): Result<Unit>
}
