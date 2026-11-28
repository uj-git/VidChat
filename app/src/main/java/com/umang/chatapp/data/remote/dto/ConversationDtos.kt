package com.umang.chatapp.data.remote.dto

import com.squareup.moshi.JsonClass
import com.umang.chatapp.domain.model.DeliveryStatus
import java.time.Instant

@JsonClass(generateAdapter = true)
data class ConversationResponseDto(
    val peerPhoneNumber: String,
    val peerDisplayName: String?,
    val peerUsername: String?,
    val lastMessage: LastMessageResponseDto?,
    val unreadCount: Long
)

@JsonClass(generateAdapter = true)
data class LastMessageResponseDto(
    val id: String?,
    val senderPhoneNumber: String,
    val payload: String?,
    val sentAt: Instant?,
    val status: DeliveryStatus
)

@JsonClass(generateAdapter = true)
data class PresenceResponseDto(
    val phoneNumber: String,
    val online: Boolean,
    val lastSeenAt: Instant?
)
