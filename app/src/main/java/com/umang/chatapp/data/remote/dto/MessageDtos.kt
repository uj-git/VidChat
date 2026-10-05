package com.umang.chatapp.data.remote.dto

import com.squareup.moshi.JsonClass
import com.umang.chatapp.domain.model.DeliveryStatus
import java.time.Instant

@JsonClass(generateAdapter = true)
data class MessageResponseDto(
    val id: String?,
    val senderPhoneNumber: String,
    val recipientPhoneNumber: String,
    val payload: String?,
    val sentAt: Instant?,
    val status: DeliveryStatus
)
