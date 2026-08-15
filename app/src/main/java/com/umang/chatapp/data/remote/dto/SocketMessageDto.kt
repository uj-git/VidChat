package com.umang.chatapp.data.remote.dto

import com.squareup.moshi.JsonClass
import com.umang.chatapp.domain.model.MessageType
import java.time.Instant

/** Wire shape for the WebSocket envelope — see `SocketMessage` (domain) for field meaning. */
@JsonClass(generateAdapter = true)
data class SocketMessageDto(
    val id: String? = null,
    val type: MessageType,
    val senderPhoneNumber: String? = null,
    val recipientPhoneNumber: String? = null,
    val payload: String? = null,
    val callId: String? = null,
    val timestamp: Instant? = null
)
