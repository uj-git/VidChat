package com.umang.chatapp.domain.model

/** Mirrors the backend's `org.uj777.dto.message.MessageType` enum exactly — names are sent over the wire as-is. */
enum class MessageType {
    CHAT,
    SENT,
    DELIVERED,
    SEEN,
    TYPING,
    CALL_REQUEST,
    CALL_ACCEPT,
    CALL_REJECT,
    OFFER,
    ANSWER,
    ICE_CANDIDATE,
    CALL_END,
    ERROR
}
