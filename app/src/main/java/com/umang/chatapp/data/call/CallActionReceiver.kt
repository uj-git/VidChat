package com.umang.chatapp.data.call

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.umang.chatapp.domain.repository.CallRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Decline / hang up from the notification, without opening any UI. */
@AndroidEntryPoint
class CallActionReceiver : BroadcastReceiver() {

    @Inject lateinit var callRepository: CallRepository

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_DECLINE -> callRepository.reject()
            ACTION_HANG_UP -> callRepository.hangUp()
        }
    }

    companion object {
        const val ACTION_DECLINE = "com.umang.chatapp.call.DECLINE"
        const val ACTION_HANG_UP = "com.umang.chatapp.call.HANG_UP"

        fun pendingIntent(context: Context, action: String): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                action.hashCode(),
                Intent(context, CallActionReceiver::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }
}
