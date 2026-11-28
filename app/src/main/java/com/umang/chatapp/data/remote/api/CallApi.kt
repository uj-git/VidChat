package com.umang.chatapp.data.remote.api

import com.umang.chatapp.data.remote.dto.IceServersResponseDto
import retrofit2.http.GET

interface CallApi {
    /** STUN always; TURN with time-limited credentials when the server has it configured. */
    @GET("calls/ice-servers")
    suspend fun getIceServers(): IceServersResponseDto
}
