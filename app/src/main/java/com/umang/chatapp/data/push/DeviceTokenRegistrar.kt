package com.umang.chatapp.data.push

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.umang.chatapp.data.local.TokenManager
import com.umang.chatapp.data.remote.api.UserApi
import com.umang.chatapp.data.remote.dto.DeviceTokenRequestDto
import com.umang.chatapp.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the backend's copy of this device's FCM token current: after every login, on app start
 * while signed in (a token can rotate while the app is dead), and on [onNewToken]. Logout deletes it
 * so a signed-out phone stops getting the previous account's pushes. All best effort and off the
 * caller's thread: a failed registration must never block login or logout.
 */
@Singleton
class DeviceTokenRegistrar @Inject constructor(
    private val userApi: UserApi,
    private val tokenManager: TokenManager,
    @ApplicationScope private val scope: CoroutineScope,
) {
    fun registerCurrentToken() {
        scope.launch {
            runCatching { upload(FirebaseMessaging.getInstance().token.await()) }
                .onFailure { Log.w(TAG, "device token registration failed: $it") }
        }
    }

    fun onNewToken(fcmToken: String) {
        if (tokenManager.token == null) return
        scope.launch {
            runCatching { upload(fcmToken) }.onFailure { Log.w(TAG, "device token update failed: $it") }
        }
    }

    /** Takes the JWT explicitly: by the time this runs the session has already been cleared locally. */
    fun unregister(jwt: String) {
        scope.launch {
            runCatching { userApi.deleteDeviceToken("Bearer $jwt") }
                .onSuccess { Log.i(TAG, "device token removed from backend") }
                .onFailure { Log.w(TAG, "device token removal failed: $it") }
        }
    }

    private suspend fun upload(fcmToken: String) {
        if (tokenManager.token == null) return
        userApi.updateDeviceToken(DeviceTokenRequestDto(fcmToken))
        Log.i(TAG, "device token registered with backend")
    }

    private companion object {
        const val TAG = "VidChatPush"
    }
}
