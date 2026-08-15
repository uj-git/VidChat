package com.umang.chatapp.data.remote.dto

import com.squareup.moshi.JsonClass
import java.time.LocalDateTime

@JsonClass(generateAdapter = true)
data class AddContactRequestDto(
    val identifier: String
)

@JsonClass(generateAdapter = true)
data class ContactResponseDto(
    val contactId: Long,
    val userId: Long,
    val username: String,
    val displayName: String?,
    val phoneNumber: String,
    val nickname: String?,
    val blocked: Boolean,
    val favorite: Boolean,
    val addedAt: LocalDateTime?
)
