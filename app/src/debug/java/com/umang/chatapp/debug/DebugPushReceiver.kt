package com.umang.chatapp.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.umang.chatapp.data.push.PushHandler
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Debug-only stand-in for FCM delivery. Feeds the same data map the backend's push carries into the
 * same [PushHandler] that VidChatMessagingService uses:
 *
 *   adb shell am broadcast -a com.umang.chatapp.DEBUG_PUSH -p com.umang.chatapp \
 *     --es type CALL_REQUEST --es callId <uuid> --es callerPhoneNumber <phone>
 *
 * One difference from a real high-priority FCM message: a broadcast doesn't grant the background
 * foreground-service-start exemption, so on Android 12+ the service start falls back to posting the
 * notification directly unless the app is on the battery-optimisation allowlist.
 */
@AndroidEntryPoint
class DebugPushReceiver : BroadcastReceiver() {

    @Inject lateinit var pushHandler: PushHandler

    override fun onReceive(context: Context, intent: Intent) {
        val extras = intent.extras ?: return
        val data = extras.keySet().mapNotNull { key -> extras.getString(key)?.let { key to it } }.toMap()
        Log.i("VidChatPush", "debug push: $data")
        pushHandler.handle(data, extras.getString("title"), extras.getString("body"))
    }
}
