package com.umang.chatapp.data.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object NotificationChannels {
    /** Chat message pushes; also the FCM default channel (see the manifest meta-data). */
    const val MESSAGES = "messages"

    /** Ringing. Silent at the channel level: CallService plays the ringtone itself, looping. */
    const val INCOMING_CALLS = "incoming_calls"

    /** The foreground-service notification for a call in progress. */
    const val ONGOING_CALLS = "ongoing_calls"

    fun create(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(MESSAGES, "Messages", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(INCOMING_CALLS, "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                },
                NotificationChannel(ONGOING_CALLS, "Ongoing calls", NotificationManager.IMPORTANCE_LOW),
            )
        )
    }
}
