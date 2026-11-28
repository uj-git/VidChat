package com.umang.chatapp

import android.app.Application
import com.umang.chatapp.data.remote.websocket.ConnectionLifecycle
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class LCApplication : Application() {

    @Inject lateinit var connectionLifecycle: ConnectionLifecycle

    override fun onCreate() {
        super.onCreate()
        connectionLifecycle.install()
    }
}
