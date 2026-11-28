package com.umang.chatapp.presentation.call

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.umang.chatapp.domain.model.CallControls
import com.umang.chatapp.domain.model.CallDirection
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.ui.theme.VidChatTheme
import org.webrtc.EglBase
import org.webrtc.VideoTrack

@Composable
fun CallScreen(
    state: CallState,
    names: Map<String, String>,
    controls: CallControls,
    localVideo: VideoTrack?,
    remoteVideo: VideoTrack?,
    eglContext: EglBase.Context,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onHangUp: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleSpeaker: () -> Unit
) {
    if (state !is CallState.WithCall) {
        Box(modifier = Modifier.fillMaxSize().background(VidChatTheme.colors.callBackdrop))
        return
    }
    val name = names[state.call.peerPhoneNumber] ?: state.call.peerPhoneNumber
    if (state is CallState.Ringing && state.call.direction == CallDirection.INCOMING) {
        IncomingCallScreen(name = name, isVideo = state.call.isVideo, onAccept = onAccept, onDecline = onDecline)
    } else {
        InCallScreen(
            state = state,
            name = name,
            controls = controls,
            localVideo = localVideo,
            remoteVideo = remoteVideo,
            eglContext = eglContext,
            onToggleMic = onToggleMic,
            onToggleCamera = onToggleCamera,
            onSwitchCamera = onSwitchCamera,
            onToggleSpeaker = onToggleSpeaker,
            onHangUp = onHangUp
        )
    }
}
