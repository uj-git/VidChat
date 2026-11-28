package com.umang.chatapp.presentation.call

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.umang.chatapp.domain.model.CallDirection
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.presentation.common.components.UserAvatar
import com.umang.chatapp.ui.theme.ComponentSize
import com.umang.chatapp.ui.theme.IconSize
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme

@Composable
fun CallScreen(
    state: CallState,
    names: Map<String, String>,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onHangUp: () -> Unit
) {
    val call = (state as? CallState.WithCall)?.call
    val name = call?.let { names[it.peerPhoneNumber] ?: it.peerPhoneNumber }.orEmpty()
    when {
        state is CallState.Ringing && state.call.direction == CallDirection.INCOMING ->
            IncomingCallScreen(name = name, isVideo = state.call.isVideo, onAccept = onAccept, onDecline = onDecline)

        state is CallState.WithCall -> CallStatusScreen(
            name = name,
            status = when (state) {
                is CallState.Ringing -> "Calling…"
                is CallState.Connecting -> "Connecting…"
                is CallState.Active -> "Connected"
                is CallState.Ended -> state.reason.label(state.detail)
            },
            showHangUp = state !is CallState.Ended,
            onHangUp = onHangUp
        )

        else -> Box(modifier = Modifier.fillMaxSize().background(VidChatTheme.colors.callBackdrop))
    }
}

/** Avatar, name and a status line on the dark call backdrop, with a hang-up button. */
@Composable
fun CallStatusScreen(name: String, status: String, showHangUp: Boolean, onHangUp: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VidChatTheme.colors.callBackdrop)
    ) {
        Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            UserAvatar(name = name, size = ComponentSize.AvatarHero)
            Spacer(modifier = Modifier.height(Spacing.Large))
            Text(text = name, style = MaterialTheme.typography.headlineMedium, color = VidChatTheme.colors.onCallBackdrop)
            Spacer(modifier = Modifier.height(Spacing.ExtraSmall))
            Text(text = status, style = MaterialTheme.typography.bodyMedium, color = VidChatTheme.colors.onCallBackdropMuted)
        }
        if (showHangUp) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(vertical = Spacing.Massive)
            ) {
                CallControlButton(
                    icon = Icons.Default.CallEnd,
                    label = "End",
                    containerColor = VidChatTheme.colors.callEndAction,
                    contentColor = VidChatTheme.colors.onCallEndAction,
                    iconSize = IconSize.Medium,
                    buttonSize = ComponentSize.CallControlPrimary,
                    onClick = onHangUp
                )
            }
        }
    }
}
