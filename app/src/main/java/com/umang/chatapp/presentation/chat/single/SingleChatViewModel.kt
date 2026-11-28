package com.umang.chatapp.presentation.chat.single

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.umang.chatapp.domain.model.ChatMessage
import com.umang.chatapp.domain.model.Event
import com.umang.chatapp.domain.model.displayLabel
import com.umang.chatapp.domain.repository.AuthRepository
import com.umang.chatapp.domain.repository.ChatRepository
import com.umang.chatapp.domain.repository.ContactRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@HiltViewModel
class SingleChatViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val chatRepository: ChatRepository,
    private val contactRepository: ContactRepository,
) : ViewModel() {

    /** The peer's contact label; null until loaded, or if they aren't a contact (the screen falls back to the number). */
    val peerName = mutableStateOf<String?>(null)

    val chatMessages = mutableStateOf<List<ChatMessage>>(emptyList())
    val inProgressChatMessage = mutableStateOf(false)
    val event = mutableStateOf<Event<String>?>(null)
    private var incomingJob: Job? = null

    /**
     * `WebSocketManager.incoming` carries every live CHAT for this session, not just this
     * conversation — filtered here by peer, since the manager itself is generic and shared
     * (see `Decisions.md`).
     */
    fun populateMessages(peerPhoneNumber: String) {
        viewModelScope.launch {
            contactRepository.getContacts().onSuccess { contacts ->
                peerName.value = contacts.firstOrNull { it.phoneNumber == peerPhoneNumber }?.displayLabel
            }
        }
        inProgressChatMessage.value = true
        viewModelScope.launch {
            chatRepository.getConversation(peerPhoneNumber)
                .onSuccess { chatMessages.value = it }
                .onFailure { event.value = Event(it.message ?: "Failed to load messages") }
            inProgressChatMessage.value = false
        }

        incomingJob?.cancel()
        incomingJob = viewModelScope.launch {
            chatRepository.observeIncomingMessages()
                .filter { it.senderPhoneNumber == peerPhoneNumber }
                .collect { message -> chatMessages.value = chatMessages.value + message }
        }
    }

    fun onSendReply(peerPhoneNumber: String, text: String) {
        if (text.isBlank()) return
        val self = authRepository.currentPhoneNumber ?: return

        chatRepository.sendMessage(peerPhoneNumber, text)
            .onSuccess {
                // The server never echoes a CHAT back to its own sender (only a DELIVERED ack,
                // wired in Phase C4) — append optimistically so the sender sees their own message.
                chatMessages.value = chatMessages.value + ChatMessage(
                    senderPhoneNumber = self,
                    recipientPhoneNumber = peerPhoneNumber,
                    payload = text,
                    sentAt = Instant.now()
                )
            }
            .onFailure { event.value = Event(it.message ?: "Failed to send message") }
    }
}
