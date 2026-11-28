package com.umang.chatapp.domain.repository

import com.umang.chatapp.domain.model.Contact
import com.umang.chatapp.domain.model.Presence

interface ContactRepository {
    suspend fun addContact(identifier: String): Result<Contact>
    suspend fun getContacts(): Result<List<Contact>>
    suspend fun toggleFavorite(contactId: Long): Result<Contact>
    suspend fun toggleBlock(contactId: Long): Result<Contact>
    suspend fun removeContact(contactId: Long): Result<Unit>

    /** Success(null) when the server won't say (403: [phoneNumber] isn't one of our contacts). */
    suspend fun getPresence(phoneNumber: String): Result<Presence?>
}
