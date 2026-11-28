package com.umang.chatapp.data.call

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import com.umang.chatapp.R
import com.umang.chatapp.data.push.NotificationChannels
import com.umang.chatapp.domain.model.CallDirection
import com.umang.chatapp.domain.model.CallInfo
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.presentation.call.CallActivity

/** The call notifications. CallStyle requires a foreground service or a full-screen intent; these have both. */
object CallNotifications {
    const val NOTIFICATION_ID = 7001

    fun incoming(context: Context, call: CallInfo, callerName: String): Notification {
        val person = Person.Builder().setName(callerName).setImportant(true).build()
        val fullScreen = activityIntent(context, CallActivity.ACTION_SHOW, REQUEST_SHOW)
        return NotificationCompat.Builder(context, NotificationChannels.INCOMING_CALLS)
            .setSmallIcon(R.drawable.chaticon)
            .setContentTitle(callerName)
            .setContentText(if (call.isVideo) "Incoming video call" else "Incoming voice call")
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    person,
                    CallActionReceiver.pendingIntent(context, CallActionReceiver.ACTION_DECLINE),
                    activityIntent(context, CallActivity.ACTION_ACCEPT, REQUEST_ACCEPT)
                )
            )
            .setFullScreenIntent(fullScreen, true)
            .setContentIntent(fullScreen)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .build()
    }

    fun ongoing(context: Context, state: CallState.WithCall, peerName: String): Notification {
        val person = Person.Builder().setName(peerName).setImportant(true).build()
        val open = activityIntent(context, CallActivity.ACTION_SHOW, REQUEST_SHOW)
        val text = when (state) {
            is CallState.Ringing -> if (state.call.direction == CallDirection.OUTGOING) "Calling…" else "Ringing…"
            is CallState.Connecting -> "Connecting…"
            is CallState.Active -> if (state.call.isVideo) "Video call" else "Voice call"
            is CallState.Ended -> "Call ended"
        }
        return NotificationCompat.Builder(context, NotificationChannels.ONGOING_CALLS)
            .setSmallIcon(R.drawable.chaticon)
            .setContentTitle(peerName)
            .setContentText(text)
            .setStyle(
                NotificationCompat.CallStyle.forOngoingCall(
                    person,
                    CallActionReceiver.pendingIntent(context, CallActionReceiver.ACTION_HANG_UP)
                )
            )
            .apply {
                if (state is CallState.Active) {
                    setUsesChronometer(true)
                    setWhen(state.connectedAtMillis)
                }
            }
            .setContentIntent(open)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun activityIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, CallActivity::class.java)
                .setAction(action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private const val REQUEST_SHOW = 1
    private const val REQUEST_ACCEPT = 2
}
