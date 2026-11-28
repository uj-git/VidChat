package com.umang.chatapp.presentation.chat.single

import android.os.SystemClock
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.domain.model.ChatMessage
import com.umang.chatapp.domain.model.DeliveryStatus
import com.umang.chatapp.domain.model.Event
import com.umang.chatapp.domain.model.Presence
import com.umang.chatapp.domain.model.displayLabel
import com.umang.chatapp.domain.repository.AuthRepository
import com.umang.chatapp.domain.repository.CallRepository
import com.umang.chatapp.domain.repository.ChatRepository
import com.umang.chatapp.domain.repository.ContactRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One conversation. History comes from paged `GET /messages/{peer}`; live CHATs, receipts and typing
 * from the shared socket, filtered to this peer. Every message is keyed by its id (client-minted for
 * ours), so history, live frames and our own optimistic copies merge instead of duplicating.
 */
@HiltViewModel
class SingleChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val chatRepository: ChatRepository,
    private val contactRepository: ContactRepository,
    private val callRepository: CallRepository,
) : ViewModel() {

    val peerPhoneNumber: String = checkNotNull(savedStateHandle["peerPhoneNumber"])
    val myPhoneNumber: String? = authRepository.currentPhoneNumber

    /** Oldest first, the order they're drawn in. */
    val chatMessages = mutableStateOf<List<ChatMessage>>(emptyList())
    val peerName = mutableStateOf<String?>(null)
    val presence = mutableStateOf<Presence?>(null)
    val peerTyping = mutableStateOf(false)
    val loadingOlder = mutableStateOf(false)
    val event = mutableStateOf<Event<String>?>(null)

    private var nextPage = 0
    private var hasMore = true
    private val seenSent = mutableSetOf<String>()
    private var typingClear: Job? = null
    private var lastTypingSentAt = 0L
    private var typingAnnounced = false

    init {
        viewModelScope.launch {
            contactRepository.getContacts().onSuccess { contacts ->
                peerName.value = contacts.firstOrNull { it.phoneNumber == peerPhoneNumber }?.displayLabel
            }
        }
        loadOlder()
        observeLive()
        pollPresence()
    }

    fun loadOlder() {
        if (loadingOlder.value || !hasMore) return
        loadingOlder.value = true
        viewModelScope.launch {
            chatRepository.getMessages(peerPhoneNumber, page = nextPage)
                .onSuccess { page ->
                    nextPage++
                    hasMore = page.size == ChatRepository.DEFAULT_PAGE_SIZE
                    merge(page)
                }
                .onFailure { event.value = Event(it.message ?: "Failed to load messages") }
            loadingOlder.value = false
        }
    }

    private fun observeLive() {
        viewModelScope.launch {
            chatRepository.observeIncomingMessages()
                .filter { it.senderPhoneNumber == peerPhoneNumber }
                .collect { message ->
                    peerTyping.value = false
                    merge(listOf(message))
                }
        }
        viewModelScope.launch {
            chatRepository.observeReceipts().collect { receipt ->
                val status = receipt.status
                if (status == null) {
                    chatMessages.value = chatMessages.value.filterNot { it.id == receipt.messageId }
                    event.value = Event("Message not sent (${receipt.errorCode ?: "rejected"})")
                } else {
                    advanceStatus(receipt.messageId, status)
                }
            }
        }
        viewModelScope.launch {
            chatRepository.observeTyping()
                .filter { it.peerPhoneNumber == peerPhoneNumber }
                .collect { typing ->
                    typingClear?.cancel()
                    peerTyping.value = typing.isTyping
                    // A "stopped" frame can be lost with the connection; never show typing forever.
                    if (typing.isTyping) {
                        typingClear = launch {
                            delay(TYPING_DISPLAY_MILLIS)
                            peerTyping.value = false
                        }
                    }
                }
        }
        viewModelScope.launch {
            chatRepository.observeReconnects().collect { catchUp() }
        }
    }

    /**
     * After a reconnect: anything newer than what we hold (`since=`), and a fresh first page so ticks
     * on our own messages catch up too. A SEEN that happened while we were offline isn't replayed by
     * the server, only the stored status is.
     */
    private fun catchUp() {
        viewModelScope.launch {
            val newest = chatMessages.value.lastOrNull { it.status != DeliveryStatus.PENDING }?.sentAt
            if (newest != null) {
                chatRepository.getMessages(peerPhoneNumber, size = MAX_PAGE_SIZE, since = newest)
                    .onSuccess { merge(it) }
            }
            chatRepository.getMessages(peerPhoneNumber, page = 0).onSuccess { merge(it) }
        }
    }

    private fun pollPresence() {
        viewModelScope.launch {
            while (isActive) {
                contactRepository.getPresence(peerPhoneNumber).onSuccess { presence.value = it }
                delay(PRESENCE_POLL_MILLIS)
            }
        }
    }

    /** Called with the ids currently on screen while the screen is resumed: those are the ones actually read. */
    fun onMessagesVisible(visibleIds: Collection<String>) {
        val unseen = chatMessages.value.filter {
            it.id in visibleIds && it.senderPhoneNumber == peerPhoneNumber &&
                it.status != DeliveryStatus.SEEN && it.id !in seenSent
        }
        for (message in unseen) {
            val id = message.id ?: continue
            if (chatRepository.markSeen(id)) {
                seenSent += id
                advanceStatus(id, DeliveryStatus.SEEN)
            }
        }
    }

    /** Throttled: at most one "typing" frame per [TYPING_RESEND_MILLIS], and one "stopped" when cleared. */
    fun onDraftChanged(text: String) {
        val now = SystemClock.elapsedRealtime()
        if (text.isBlank()) {
            stopTyping()
        } else if (!typingAnnounced || now - lastTypingSentAt >= TYPING_RESEND_MILLIS) {
            chatRepository.sendTyping(peerPhoneNumber, isTyping = true)
            lastTypingSentAt = now
            typingAnnounced = true
        }
    }

    fun onSendReply(text: String) {
        if (text.isBlank()) return
        val self = myPhoneNumber ?: return
        stopTyping()
        // The server never echoes a CHAT back to its sender, so show it now as PENDING; receipts
        // move it forward by id.
        merge(listOf(chatRepository.sendMessage(self, peerPhoneNumber, text.trim())))
    }

    /** Returns false if a call is already in progress (the screen then just shows that call). */
    fun startCall(isVideo: Boolean): Boolean {
        if (callRepository.state.value is CallState.WithCall &&
            callRepository.state.value !is CallState.Ended
        ) return false
        callRepository.startCall(peerPhoneNumber, isVideo)
        return true
    }

    override fun onCleared() {
        stopTyping()
    }

    private fun stopTyping() {
        if (!typingAnnounced) return
        chatRepository.sendTyping(peerPhoneNumber, isTyping = false)
        typingAnnounced = false
    }

    private fun advanceStatus(id: String, status: DeliveryStatus) {
        chatMessages.value = chatMessages.value.map {
            if (it.id == id && status > it.status) it.copy(status = status) else it
        }
    }

    private fun merge(incoming: List<ChatMessage>) {
        chatMessages.value = mergeMessages(chatMessages.value, incoming)
    }

    private companion object {
        const val TYPING_RESEND_MILLIS = 3_000L
        const val TYPING_DISPLAY_MILLIS = 6_000L
        const val PRESENCE_POLL_MILLIS = 20_000L
        const val MAX_PAGE_SIZE = 200
    }
}

/**
 * Union by id, oldest first. A receipt can only move a message forward, so the copy with the more
 * advanced status wins; the server's timestamp beats our optimistic local one.
 */
internal fun mergeMessages(existing: List<ChatMessage>, incoming: List<ChatMessage>): List<ChatMessage> {
    val byId = LinkedHashMap<String, ChatMessage>()
    val withoutId = mutableListOf<ChatMessage>()
    for (message in existing + incoming) {
        val id = message.id ?: run { withoutId += message; null } ?: continue
        val current = byId[id]
        byId[id] = when {
            current == null -> message
            else -> current.copy(
                status = maxOf(current.status, message.status),
                sentAt = if (message.status != DeliveryStatus.PENDING) message.sentAt ?: current.sentAt else current.sentAt
            )
        }
    }
    return (byId.values + withoutId).sortedBy { it.sentAt }
}
