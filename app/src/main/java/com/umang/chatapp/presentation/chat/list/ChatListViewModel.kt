package com.umang.chatapp.presentation.chat.list

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.umang.chatapp.domain.model.Contact
import com.umang.chatapp.domain.model.Event
import com.umang.chatapp.domain.repository.ContactRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The backend has no separate "conversations" endpoint — only `GET /messages/{peerPhoneNumber}`
 * for a specific peer. Contacts (Phase B1) is the only backend-provided concept of "people you
 * can talk to," so the chat list is the contacts list; tapping one opens that conversation.
 * See `Decisions.md` for the full reasoning.
 */
@HiltViewModel
class ChatListViewModel @Inject constructor(
    private val contactRepository: ContactRepository,
) : ViewModel() {

    val chats = mutableStateOf<List<Contact>>(emptyList())
    val inProcessChats = mutableStateOf(false)
    val event = mutableStateOf<Event<String>?>(null)

    // Not loaded from init: this ViewModel is created at the NavGraph root before login,
    // so an init-time call would always 401. ChatListScreen triggers loadChats() itself
    // via LaunchedEffect each time it's actually entered (same pattern as ContactsScreen).
    fun loadChats() {
        viewModelScope.launch {
            inProcessChats.value = true
            contactRepository.getContacts()
                .onSuccess { chats.value = it }
                .onFailure { event.value = Event(it.message ?: "Failed to load chats") }
            inProcessChats.value = false
        }
    }
}
