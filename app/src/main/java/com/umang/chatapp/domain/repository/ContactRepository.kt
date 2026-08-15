package com.umang.chatapp.domain.repository

import com.umang.chatapp.domain.model.Contact

interface ContactRepository {
    suspend fun addContact(identifier: String): Result<Contact>
    suspend fun getContacts(): Result<List<Contact>>
    suspend fun toggleFavorite(contactId: Long): Result<Contact>
    suspend fun toggleBlock(contactId: Long): Result<Contact>
    suspend fun removeContact(contactId: Long): Result<Unit>
}
