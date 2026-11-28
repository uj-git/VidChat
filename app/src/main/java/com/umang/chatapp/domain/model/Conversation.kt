package com.umang.chatapp.domain.model

import java.time.Instant

/** One row of the chat list, matching the backend's `ConversationResponse`. */
data class Conversation(
    val peerPhoneNumber: String,
    val peerDisplayName: String?,
    val peerUsername: String?,
    val lastMessage: ChatMessage?,
    val unreadCount: Long
) {
    val peerLabel: String
        get() = peerDisplayName?.takeIf { it.isNotBlank() }
            ?: peerUsername?.takeIf { it.isNotBlank() }
            ?: peerPhoneNumber
}

/** `lastSeenAt` is null when the server has never seen them, or when they've blocked you. */
data class Presence(val online: Boolean, val lastSeenAt: Instant?)
