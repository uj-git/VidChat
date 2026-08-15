package com.umang.chatapp.domain.model

import java.time.Instant

/**
 * One envelope for every real-time event — chat, typing, receipts, and (Phase D) call signaling —
 * mirroring the backend's single `SocketMessage` record. `id` is only meaningful for CHAT/SEEN
 * (a persisted message id); `callId` only for call-signaling types. The server always overwrites
 * `senderPhoneNumber` and `timestamp` on anything a client sends, so those are safe to leave null
 * when constructing an outgoing message.
 */
data class SocketMessage(
    val id: String? = null,
    val type: MessageType,
    val senderPhoneNumber: String? = null,
    val recipientPhoneNumber: String? = null,
    val payload: String? = null,
    val callId: String? = null,
    val timestamp: Instant? = null
)
