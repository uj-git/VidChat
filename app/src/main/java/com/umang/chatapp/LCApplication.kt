package com.umang.chatapp

import android.app.Application
import com.umang.chatapp.data.call.CallServiceStarter
import com.umang.chatapp.data.local.TokenManager
import com.umang.chatapp.data.push.DeviceTokenRegistrar
import com.umang.chatapp.data.push.NotificationChannels
import com.umang.chatapp.data.remote.websocket.ConnectionLifecycle
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class LCApplication : Application() {

    @Inject lateinit var connectionLifecycle: ConnectionLifecycle
    @Inject lateinit var callServiceStarter: CallServiceStarter
    @Inject lateinit var deviceTokenRegistrar: DeviceTokenRegistrar
    @Inject lateinit var tokenManager: TokenManager

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.create(this)
        connectionLifecycle.install()
        callServiceStarter.install()
        // The FCM token can rotate while the app is dead; onNewToken only covers it while alive.
        if (tokenManager.token != null) deviceTokenRegistrar.registerCurrentToken()
    }
}
