package com.umang.chatapp.data.remote.api

import com.umang.chatapp.data.remote.dto.MessageResponseDto
import retrofit2.http.GET
import retrofit2.http.Path

interface ChatApi {
    @GET("messages/{peerPhoneNumber}")
    suspend fun getConversation(@Path("peerPhoneNumber") peerPhoneNumber: String): List<MessageResponseDto>
}
