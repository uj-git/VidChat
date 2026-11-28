package com.umang.chatapp.domain.repository

import com.umang.chatapp.domain.model.CallControls
import com.umang.chatapp.domain.model.CallState
import kotlinx.coroutines.flow.StateFlow

interface CallRepository {
    val state: StateFlow<CallState>
    val controls: StateFlow<CallControls>

    /** Rings [peerPhoneNumber]. Ignored if a call is already in progress. */
    fun startCall(peerPhoneNumber: String, isVideo: Boolean)

    /**
     * An incoming-call push arrived (the app may have been dead until now). Rings immediately and
     * connects the socket, so the server's replay of the CALL_REQUEST can fill in the details.
     */
    fun onCallPush(callId: String, callerPhoneNumber: String)

    fun accept()
    fun reject()
    fun hangUp()

    fun toggleMicrophone()
    fun toggleCamera()
    fun switchCamera()
    fun toggleSpeaker()
}
