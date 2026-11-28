package com.umang.chatapp.data.remote.api

import com.umang.chatapp.data.remote.dto.ConversationResponseDto
import com.umang.chatapp.data.remote.dto.MessageResponseDto
import com.umang.chatapp.data.remote.dto.PresenceResponseDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface ChatApi {
    /** Newest first. `since` (ISO-8601, exclusive) limits it to messages sent after that instant. */
    @GET("messages/{peerPhoneNumber}")
    suspend fun getMessages(
        @Path("peerPhoneNumber") peerPhoneNumber: String,
        @Query("page") page: Int,
        @Query("size") size: Int,
        @Query("since") since: String? = null,
    ): List<MessageResponseDto>

    /** One entry per peer, newest conversation first. */
    @GET("conversations")
    suspend fun getConversations(): List<ConversationResponseDto>

    /** 403 unless [phoneNumber] is one of our contacts (or ourselves). */
    @GET("presence/{phoneNumber}")
    suspend fun getPresence(@Path("phoneNumber") phoneNumber: String): PresenceResponseDto
}
