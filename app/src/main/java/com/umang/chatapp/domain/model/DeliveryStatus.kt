package com.umang.chatapp.domain.model

/**
 * Mirrors the backend's `org.uj777.entity.DeliveryStatus` (SENT, DELIVERED, SEEN), plus the
 * client-only [PENDING]: written locally but not yet acked with SENT. The server never sends PENDING.
 * Declared in progress order, so a receipt can only ever move a message forward.
 */
enum class DeliveryStatus { PENDING, SENT, DELIVERED, SEEN }
