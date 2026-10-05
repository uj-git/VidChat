package com.umang.chatapp.domain.model

/** Mirrors the backend's `org.uj777.entity.DeliveryStatus` — SENT is the default until a DELIVERED/SEEN ack arrives. */
enum class DeliveryStatus { SENT, DELIVERED, SEEN }
