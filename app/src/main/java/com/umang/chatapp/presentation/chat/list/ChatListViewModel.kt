package com.umang.chatapp.presentation.chat.list

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.umang.chatapp.domain.model.Conversation
import com.umang.chatapp.domain.model.Event
import com.umang.chatapp.domain.repository.AuthRepository
import com.umang.chatapp.domain.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * `GET /conversations` is the source of truth (last message, unread count, order); live frames only
 * tell us *when* to re-ask. Re-fetching instead of patching rows locally keeps unread counts exactly
 * what the server computes, and the debounce folds a burst (offline replay) into one request.
 */
@OptIn(FlowPreview::class)
@HiltViewModel
class ChatListViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    authRepository: AuthRepository,
) : ViewModel() {

    val myPhoneNumber: String? = authRepository.currentPhoneNumber
    val conversations = mutableStateOf<List<Conversation>>(emptyList())
    val loaded = mutableStateOf(false)
    val event = mutableStateOf<Event<String>?>(null)

    private val refreshRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    init {
        viewModelScope.launch {
            merge(
                refreshRequests,
                chatRepository.observeIncomingMessages().map { },
                chatRepository.observeReceipts().map { },
                chatRepository.observeReconnects(),
            ).debounce(REFRESH_DEBOUNCE_MILLIS).collect { load() }
        }
    }

    /** The screen calls this on every resume, which is also how returning from a chat clears its badge. */
    fun refresh() {
        refreshRequests.tryEmit(Unit)
    }

    private suspend fun load() {
        chatRepository.getConversations()
            .onSuccess { conversations.value = it }
            .onFailure { event.value = Event(it.message ?: "Failed to load chats") }
        loaded.value = true
    }

    private companion object {
        const val REFRESH_DEBOUNCE_MILLIS = 300L
    }
}
