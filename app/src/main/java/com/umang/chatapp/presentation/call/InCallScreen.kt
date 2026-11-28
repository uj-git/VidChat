package com.umang.chatapp.presentation.call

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.umang.chatapp.domain.model.CallControls
import com.umang.chatapp.domain.model.CallDirection
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.presentation.common.components.UserAvatar
import com.umang.chatapp.ui.theme.BorderWidth
import com.umang.chatapp.ui.theme.ComponentSize
import com.umang.chatapp.ui.theme.IconSize
import com.umang.chatapp.ui.theme.Opacity
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme
import kotlinx.coroutines.delay
import org.webrtc.EglBase
import org.webrtc.VideoTrack

/*
 * The in-call surface is deliberately dark in both themes — video reads better against it, and it
 * matches how every other calling app behaves. Colours come from the `call*` roles in VidChatColors.
 */

@Composable
fun InCallScreen(
    state: CallState.WithCall,
    name: String,
    controls: CallControls,
    localVideo: VideoTrack?,
    remoteVideo: VideoTrack?,
    eglContext: EglBase.Context,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onHangUp: () -> Unit
) {
    val isVideo = state.call.isVideo
    val status = callStatus(state)
    val showRemoteVideo = isVideo && remoteVideo != null && state is CallState.Active

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VidChatTheme.colors.callBackdrop)
    ) {
        if (showRemoteVideo) {
            VideoRenderer(
                track = remoteVideo!!,
                eglContext = eglContext,
                mirror = false,
                overlay = false,
                modifier = Modifier.fillMaxSize()
            )
            // On a scrim: bright video would otherwise swallow the name and the timer.
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(Spacing.Default)
                    .clip(MaterialTheme.shapes.medium)
                    .background(VidChatTheme.colors.callOverlayScrim.copy(alpha = Opacity.Scrim))
                    .padding(horizontal = Spacing.Medium, vertical = Spacing.Small)
            ) {
                Text(text = name, style = MaterialTheme.typography.titleMedium, color = VidChatTheme.colors.onCallBackdrop)
                Text(text = status, style = MaterialTheme.typography.labelMedium, color = VidChatTheme.colors.onCallBackdrop)
            }
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(name = name, size = ComponentSize.AvatarHero)
                Spacer(modifier = Modifier.height(Spacing.Large))
                Text(text = name, style = MaterialTheme.typography.headlineMedium, color = VidChatTheme.colors.onCallBackdrop)
                Spacer(modifier = Modifier.height(Spacing.ExtraSmall))
                Text(text = status, style = MaterialTheme.typography.bodyMedium, color = VidChatTheme.colors.onCallBackdropMuted)
            }
        }

        if (isVideo) {
            LocalPreview(
                track = localVideo?.takeIf { controls.cameraOn },
                eglContext = eglContext,
                mirror = controls.frontCamera,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(Spacing.Default)
            )
        }

        if (state !is CallState.Ended) CallControlsRow(
            isVideo = isVideo,
            controls = controls,
            onToggleMic = onToggleMic,
            onToggleCamera = onToggleCamera,
            onSwitchCamera = onSwitchCamera,
            onToggleSpeaker = onToggleSpeaker,
            onHangUp = onHangUp,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun callStatus(state: CallState.WithCall): String {
    if (state is CallState.Active) {
        val elapsed by produceState(initialValue = 0L, state.connectedAtMillis) {
            while (true) {
                value = (System.currentTimeMillis() - state.connectedAtMillis) / 1_000
                delay(1_000)
            }
        }
        return "%d:%02d".format(elapsed / 60, elapsed % 60)
    }
    return when (state) {
        is CallState.Ringing -> if (state.call.direction == CallDirection.OUTGOING) "Ringing…" else "Incoming call"
        is CallState.Connecting -> "Connecting…"
        is CallState.Ended -> state.reason.label(state.detail)
        is CallState.Active -> ""
    }
}

@Composable
private fun LocalPreview(track: VideoTrack?, eglContext: EglBase.Context, mirror: Boolean, modifier: Modifier) {
    Box(
        modifier = modifier
            .size(width = ComponentSize.PipWidth, height = ComponentSize.PipHeight)
            .clip(MaterialTheme.shapes.medium)
            .background(VidChatTheme.colors.callSurface)
            .border(BorderWidth.Thin, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center
    ) {
        if (track != null) {
            VideoRenderer(track = track, eglContext = eglContext, mirror = mirror, overlay = true, modifier = Modifier.fillMaxSize())
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.VideocamOff,
                    contentDescription = null,
                    tint = VidChatTheme.colors.onCallBackdropMuted,
                    modifier = Modifier.size(IconSize.Large)
                )
                Spacer(modifier = Modifier.height(Spacing.ExtraSmall))
                Text(text = "Camera off", style = MaterialTheme.typography.labelSmall, color = VidChatTheme.colors.onCallBackdropMuted)
            }
        }
    }
}

@Composable
private fun CallControlsRow(
    isVideo: Boolean,
    controls: CallControls,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onHangUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = VidChatTheme.colors.callControlActive
    val idle = VidChatTheme.colors.callControlIdle
    fun toggled(on: Boolean) = if (on) active else idle
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(VidChatTheme.colors.callOverlayScrim.copy(alpha = Opacity.HeavyScrim))
            .navigationBarsPadding()
            .padding(vertical = Spacing.ExtraLarge, horizontal = Spacing.Small),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CallControlButton(
            icon = if (controls.microphoneMuted) Icons.Default.MicOff else Icons.Default.Mic,
            label = if (controls.microphoneMuted) "Unmute" else "Mute",
            containerColor = toggled(controls.microphoneMuted),
            onClick = onToggleMic
        )
        if (isVideo) {
            CallControlButton(
                icon = if (controls.cameraOn) Icons.Default.Videocam else Icons.Default.VideocamOff,
                label = if (controls.cameraOn) "Camera" else "Cam off",
                containerColor = toggled(!controls.cameraOn),
                onClick = onToggleCamera
            )
            CallControlButton(
                icon = Icons.Default.FlipCameraAndroid,
                label = "Flip",
                containerColor = VidChatTheme.colors.callControlIdle,
                onClick = onSwitchCamera
            )
        }
        CallControlButton(
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            label = if (controls.speakerOn) "Speaker" else "Earpiece",
            containerColor = toggled(controls.speakerOn),
            onClick = onToggleSpeaker
        )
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
