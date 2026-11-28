package com.umang.chatapp.presentation.call

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.domain.model.displayLabel
import com.umang.chatapp.domain.repository.CallRepository
import com.umang.chatapp.domain.repository.ContactRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CallViewModel @Inject constructor(
    private val callRepository: CallRepository,
    private val contactRepository: ContactRepository,
) : ViewModel() {

    val state: StateFlow<CallState> = callRepository.state

    /** Contact labels by phone number, filled in once; the UI falls back to the number. */
    val names = mutableStateOf<Map<String, String>>(emptyMap())

    init {
        viewModelScope.launch {
            contactRepository.getContacts().onSuccess { contacts ->
                names.value = contacts.associate { it.phoneNumber to it.displayLabel }
            }
        }
    }

    fun accept() = callRepository.accept()
    fun reject() = callRepository.reject()
    fun hangUp() = callRepository.hangUp()
}
