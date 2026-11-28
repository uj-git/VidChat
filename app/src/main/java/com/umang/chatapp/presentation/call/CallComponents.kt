package com.umang.chatapp.presentation.call

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import com.umang.chatapp.domain.model.CallEndReason
import com.umang.chatapp.ui.theme.ComponentSize
import com.umang.chatapp.ui.theme.IconSize
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme

/** Round call button with its label underneath; the in-call and incoming screens share it. */
@Composable
fun CallControlButton(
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

fun CallEndReason.label(detail: String?): String = when (this) {
    CallEndReason.HUNG_UP -> "Call ended"
    CallEndReason.REMOTE_HUNG_UP -> "Call ended"
    CallEndReason.DECLINED -> "Call declined"
    CallEndReason.REJECTED -> "Call declined"
    CallEndReason.BUSY -> "Busy on another call"
    CallEndReason.MISSED -> "No answer"
    CallEndReason.PEER_DISCONNECTED -> "Connection to the other side was lost"
    CallEndReason.CONNECTION_LOST -> if (detail == "offline") "You're offline" else "You lost your connection"
    CallEndReason.MEDIA_FAILED -> "Couldn't connect the call"
    CallEndReason.ERROR -> "Call failed" + (detail?.let { " ($it)" } ?: "")
}
