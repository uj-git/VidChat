package com.umang.chatapp.domain.model

import java.time.LocalDateTime

data class Contact(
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

val Contact.displayLabel: String
    get() = nickname?.takeIf { it.isNotBlank() }
        ?: displayName?.takeIf { it.isNotBlank() }
        ?: username
