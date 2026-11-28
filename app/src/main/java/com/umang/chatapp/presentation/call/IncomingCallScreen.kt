package com.umang.chatapp.presentation.call

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.umang.chatapp.presentation.common.components.UserAvatar
import com.umang.chatapp.ui.theme.ComponentSize
import com.umang.chatapp.ui.theme.IconSize
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme

@Composable
fun IncomingCallScreen(
    name: String,
    isVideo: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VidChatTheme.colors.callBackdrop)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            UserAvatar(name = name, size = ComponentSize.AvatarHero)
            Spacer(modifier = Modifier.height(Spacing.Large))
            Text(
                text = name,
                style = MaterialTheme.typography.headlineMedium,
                color = VidChatTheme.colors.onCallBackdrop
            )
            Spacer(modifier = Modifier.height(Spacing.ExtraSmall))
            Text(
                text = if (isVideo) "Incoming video call" else "Incoming voice call",
                style = MaterialTheme.typography.bodyMedium,
                color = VidChatTheme.colors.onCallBackdropMuted
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = Spacing.Massive),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CallControlButton(
                icon = Icons.Default.CallEnd,
                label = "Decline",
                containerColor = VidChatTheme.colors.callEndAction,
                contentColor = VidChatTheme.colors.onCallEndAction,
                iconSize = IconSize.Medium,
                buttonSize = ComponentSize.CallControlPrimary,
                onClick = onDecline
            )
            CallControlButton(
                icon = Icons.Default.Call,
                label = "Accept",
                containerColor = VidChatTheme.colors.success,
                contentColor = VidChatTheme.colors.onSuccess,
                iconSize = IconSize.Medium,
                buttonSize = ComponentSize.CallControlPrimary,
                onClick = onAccept
            )
        }
    }
}
