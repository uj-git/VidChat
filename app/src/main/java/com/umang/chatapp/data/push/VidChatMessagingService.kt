package com.umang.chatapp.data.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Chat pushes carry a notification part, so while the app is in the background the system shows them
 * itself and this is only called in the foreground. Call pushes are data-only and high priority, so
 * this is called even when the app was dead: it is what wakes us to ring.
 */
@AndroidEntryPoint
class VidChatMessagingService : FirebaseMessagingService() {

    @Inject lateinit var pushHandler: PushHandler
    @Inject lateinit var deviceTokenRegistrar: DeviceTokenRegistrar

    override fun onMessageReceived(message: RemoteMessage) {
        pushHandler.handle(message.data, message.notification?.title, message.notification?.body)
    }

    override fun onNewToken(token: String) {
        deviceTokenRegistrar.onNewToken(token)
    }
}
