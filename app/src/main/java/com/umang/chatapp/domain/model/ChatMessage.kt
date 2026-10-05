package com.umang.chatapp.domain.model

import java.time.Instant

/**
 * A persisted 1:1 message, matching the backend's `MessageResponse` shape — distinct from
 * [SocketMessage], which is the raw wire envelope for every real-time event type, not just chat.
 */
data class ChatMessage(
    val id: String? = null,
    val senderPhoneNumber: String,
    val recipientPhoneNumber: String,
    val payload: String?,
    val sentAt: Instant?,
    val status: DeliveryStatus = DeliveryStatus.SENT
)
