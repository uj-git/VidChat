package com.umang.chatapp.presentation.contacts

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.umang.chatapp.domain.model.Contact
import com.umang.chatapp.domain.model.Event
import com.umang.chatapp.domain.repository.ContactRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ContactsViewModel @Inject constructor(
    private val contactRepository: ContactRepository,
) : ViewModel() {

    val contacts = mutableStateOf<List<Contact>>(emptyList())
    val inProgress = mutableStateOf(false)
    val event = mutableStateOf<Event<String>?>(null)

    fun loadContacts() {
        viewModelScope.launch {
            inProgress.value = true
            contactRepository.getContacts()
                .onSuccess { contacts.value = it }
                .onFailure { event.value = Event(it.message ?: "Failed to load contacts") }
            inProgress.value = false
        }
    }

    fun addContact(identifier: String) {
        viewModelScope.launch {
            inProgress.value = true
            contactRepository.addContact(identifier)
                .onSuccess { contacts.value = contacts.value + it }
                .onFailure { event.value = Event(it.message ?: "Failed to add contact") }
            inProgress.value = false
        }
    }

    fun toggleFavorite(contactId: Long) {
        viewModelScope.launch {
            contactRepository.toggleFavorite(contactId)
                .onSuccess { updated -> replaceContact(updated) }
                .onFailure { event.value = Event(it.message ?: "Failed to update favorite") }
        }
    }

    fun toggleBlock(contactId: Long) {
        viewModelScope.launch {
            contactRepository.toggleBlock(contactId)
                .onSuccess { updated -> replaceContact(updated) }
                .onFailure { event.value = Event(it.message ?: "Failed to update block") }
        }
    }

    fun removeContact(contactId: Long) {
        viewModelScope.launch {
            contactRepository.removeContact(contactId)
                .onSuccess { contacts.value = contacts.value.filterNot { it.contactId == contactId } }
                .onFailure { event.value = Event(it.message ?: "Failed to remove contact") }
        }
    }

    private fun replaceContact(updated: Contact) {
        contacts.value = contacts.value.map { if (it.contactId == updated.contactId) updated else it }
    }
}
