package com.umang.chatapp.data.remote.dto

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class IceServerDto(
    val urls: List<String>,
    val username: String?,
    val credential: String?
)

@JsonClass(generateAdapter = true)
data class IceServersResponseDto(
    val iceServers: List<IceServerDto>,
    /** Lifetime of the TURN credentials; null when only STUN is configured (nothing expires). */
    val ttlSeconds: Long?
)
