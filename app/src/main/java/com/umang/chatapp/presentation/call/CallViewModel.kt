package com.umang.chatapp.presentation.call

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.umang.chatapp.data.call.webrtc.WebRtcEnvironment
import com.umang.chatapp.domain.model.CallControls
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.domain.model.displayLabel
import com.umang.chatapp.domain.repository.CallRepository
import com.umang.chatapp.domain.repository.ContactRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.VideoTrack
import javax.inject.Inject

/**
 * Reads [WebRtcEnvironment] directly for the video tracks and EGL context: the renderers are libwebrtc
 * views, so there's no meaningful domain abstraction to put between them and the tracks they draw.
 */
@HiltViewModel
class CallViewModel @Inject constructor(
    private val callRepository: CallRepository,
    private val contactRepository: ContactRepository,
    webRtc: WebRtcEnvironment,
) : ViewModel() {

    val state: StateFlow<CallState> = callRepository.state
    val controls: StateFlow<CallControls> = callRepository.controls
    val localVideo: StateFlow<VideoTrack?> = webRtc.localVideo
    val remoteVideo: StateFlow<VideoTrack?> = webRtc.remoteVideo
    val eglContext: EglBase.Context by lazy { webRtc.eglBase.eglBaseContext }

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
    fun toggleMicrophone() = callRepository.toggleMicrophone()
    fun toggleCamera() = callRepository.toggleCamera()
    fun switchCamera() = callRepository.switchCamera()
    fun toggleSpeaker() = callRepository.toggleSpeaker()
}
