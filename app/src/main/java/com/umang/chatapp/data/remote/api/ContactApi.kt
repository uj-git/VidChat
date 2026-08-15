package com.umang.chatapp.data.remote.api

import com.umang.chatapp.data.remote.dto.AddContactRequestDto
import com.umang.chatapp.data.remote.dto.ContactResponseDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ContactApi {
    @POST("contacts")
    suspend fun addContact(@Body request: AddContactRequestDto): ContactResponseDto

    @GET("contacts")
    suspend fun getContacts(): List<ContactResponseDto>

    @DELETE("contacts/{contactId}")
    suspend fun removeContact(@Path("contactId") contactId: Long)

    @PATCH("contacts/{contactId}/favourite")
    suspend fun toggleFavorite(@Path("contactId") contactId: Long): ContactResponseDto

    @PATCH("contacts/{contactId}/block")
    suspend fun toggleBlock(@Path("contactId") contactId: Long): ContactResponseDto
}
