package com.umang.chatapp.presentation.videocall

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavController
import com.umang.chatapp.domain.model.displayLabel
import com.umang.chatapp.presentation.chat.list.ChatListViewModel
import com.umang.chatapp.presentation.common.components.UserAvatar
import com.umang.chatapp.ui.theme.BorderWidth
import com.umang.chatapp.ui.theme.ComponentSize
import com.umang.chatapp.ui.theme.IconSize
import com.umang.chatapp.ui.theme.Opacity
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme

/*
 * The in-call surface is deliberately dark in both themes — video reads better
 * against it, and it matches how every other calling app behaves. The colours
 * come from the `call*` roles in VidChatColors rather than MaterialTheme, which
 * is exactly why those roles exist.
 */

@Composable
fun VideoCallScreen(
    chatListViewModel: ChatListViewModel,
    navController: NavController,
    peerPhoneNumber: String
) {
    val peer = chatListViewModel.chats.value.firstOrNull { it.phoneNumber == peerPhoneNumber }
    val peerName = peer?.displayLabel ?: peerPhoneNumber

    var isMuted by remember { mutableStateOf(false) }
    var isCameraOn by remember { mutableStateOf(true) }
    var isFrontCamera by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VidChatTheme.colors.callBackdrop)
    ) {
        RemoteUserView(name = peerName)

        IconButton(
            onClick = { isFrontCamera = !isFrontCamera },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(Spacing.Default)
                .size(ComponentSize.IconButton)
                .background(
                    VidChatTheme.colors.callOverlayScrim.copy(alpha = Opacity.Scrim),
                    CircleShape
                )
        ) {
            Icon(
                imageVector = Icons.Default.FlipCameraAndroid,
                contentDescription = "Switch camera",
                tint = VidChatTheme.colors.onCallBackdrop,
                modifier = Modifier.size(IconSize.Default)
            )
        }

        LocalUserPiPView(
            isCameraOn = isCameraOn,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(Spacing.Default)
        )

        BottomCallControls(
            isMuted = isMuted,
            isCameraOn = isCameraOn,
            onMuteToggle = { isMuted = !isMuted },
            onCameraToggle = { isCameraOn = !isCameraOn },
            onEndCall = { navController.popBackStack() },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun RemoteUserView(name: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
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
                text = "Connecting…",
                style = MaterialTheme.typography.bodyMedium,
                color = VidChatTheme.colors.onCallBackdropMuted
            )
        }
    }
}

@Composable
private fun LocalUserPiPView(isCameraOn: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = ComponentSize.PipWidth, height = ComponentSize.PipHeight)
            .clip(MaterialTheme.shapes.medium)
            .background(VidChatTheme.colors.callSurface)
            .border(
                width = BorderWidth.Thin,
                color = MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.medium
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isCameraOn) {
            UserAvatar(name = "You", size = ComponentSize.AvatarLarge)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.VideocamOff,
                    contentDescription = null,
                    tint = VidChatTheme.colors.onCallBackdropMuted,
                    modifier = Modifier.size(IconSize.Large)
                )
                Spacer(modifier = Modifier.height(Spacing.ExtraSmall))
                Text(
                    text = "Camera off",
                    style = MaterialTheme.typography.labelSmall,
                    color = VidChatTheme.colors.onCallBackdropMuted
                )
            }
        }
        Text(
            text = "You",
            style = MaterialTheme.typography.labelSmall,
            color = VidChatTheme.colors.onCallBackdrop,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(VidChatTheme.colors.callOverlayScrim.copy(alpha = Opacity.Scrim))
                .padding(vertical = Spacing.Tiny),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BottomCallControls(
    isMuted: Boolean,
    isCameraOn: Boolean,
    onMuteToggle: () -> Unit,
    onCameraToggle: () -> Unit,
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(VidChatTheme.colors.callOverlayScrim.copy(alpha = Opacity.HeavyScrim))
            .navigationBarsPadding()
            .padding(vertical = Spacing.ExtraLarge, horizontal = Spacing.Default),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CallControlButton(
            icon = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
            label = if (isMuted) "Unmute" else "Mute",
            containerColor = if (isMuted) {
                VidChatTheme.colors.callControlActive
            } else {
                VidChatTheme.colors.callControlIdle
            },
            onClick = onMuteToggle
        )
        CallControlButton(
            icon = Icons.Default.CallEnd,
            label = "End",
            containerColor = VidChatTheme.colors.callEndAction,
            contentColor = VidChatTheme.colors.onCallEndAction,
            iconSize = IconSize.Medium,
            buttonSize = ComponentSize.CallControlPrimary,
            onClick = onEndCall
        )
        CallControlButton(
            icon = if (isCameraOn) Icons.Default.Videocam else Icons.Default.VideocamOff,
            label = if (isCameraOn) "Camera" else "Cam off",
            containerColor = if (isCameraOn) {
                VidChatTheme.colors.callControlIdle
            } else {
                VidChatTheme.colors.callControlActive
            },
            onClick = onCameraToggle
        )
    }
}

@Composable
private fun CallControlButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color = VidChatTheme.colors.onCallBackdrop,
    iconSize: Dp = IconSize.Default,
    buttonSize: Dp = ComponentSize.CallControl,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(buttonSize)
                .background(containerColor, CircleShape)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(iconSize)
            )
        }
        Spacer(modifier = Modifier.height(Spacing.Small))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = VidChatTheme.colors.onCallBackdrop
        )
    }
}
