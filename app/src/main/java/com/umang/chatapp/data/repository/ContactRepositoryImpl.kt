package com.umang.chatapp.data.repository

import com.squareup.moshi.Moshi
import com.umang.chatapp.data.remote.api.ChatApi
import com.umang.chatapp.data.remote.api.ContactApi
import com.umang.chatapp.data.remote.dto.AddContactRequestDto
import com.umang.chatapp.data.remote.dto.ContactResponseDto
import com.umang.chatapp.data.remote.toReadableMessage
import com.umang.chatapp.domain.model.Contact
import com.umang.chatapp.domain.model.Presence
import com.umang.chatapp.domain.repository.ContactRepository
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactRepositoryImpl @Inject constructor(
    private val contactApi: ContactApi,
    private val chatApi: ChatApi,
    private val moshi: Moshi,
) : ContactRepository {

    override suspend fun addContact(identifier: String): Result<Contact> = runCatching {
        contactApi.addContact(AddContactRequestDto(identifier)).toDomain()
    }.recoverCatching { e -> throw mapError(e) }

    override suspend fun getContacts(): Result<List<Contact>> = runCatching {
        contactApi.getContacts().map { it.toDomain() }
    }.recoverCatching { e -> throw mapError(e) }

    override suspend fun toggleFavorite(contactId: Long): Result<Contact> = runCatching {
        contactApi.toggleFavorite(contactId).toDomain()
    }.recoverCatching { e -> throw mapError(e) }

    override suspend fun toggleBlock(contactId: Long): Result<Contact> = runCatching {
        contactApi.toggleBlock(contactId).toDomain()
    }.recoverCatching { e -> throw mapError(e) }

    override suspend fun removeContact(contactId: Long): Result<Unit> = runCatching {
        contactApi.removeContact(contactId)
    }.recoverCatching { e -> throw mapError(e) }

    override suspend fun getPresence(phoneNumber: String): Result<Presence?> = runCatching {
        try {
            chatApi.getPresence(phoneNumber).let { Presence(it.online, it.lastSeenAt) }
        } catch (e: HttpException) {
            if (e.code() == HTTP_FORBIDDEN) null else throw e
        }
    }.recoverCatching { e -> throw mapError(e) }

    private fun mapError(e: Throwable): Throwable =
        if (e is HttpException) Exception(e.toReadableMessage(moshi)) else e
}

private const val HTTP_FORBIDDEN = 403

private fun ContactResponseDto.toDomain() = Contact(
    contactId = contactId,
    userId = userId,
    username = username,
    displayName = displayName,
    phoneNumber = phoneNumber,
    nickname = nickname,
    blocked = blocked,
    favorite = favorite,
    addedAt = addedAt
)
