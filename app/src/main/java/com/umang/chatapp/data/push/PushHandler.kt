package com.umang.chatapp.data.push

import android.util.Log
import com.umang.chatapp.data.call.CallService
import com.umang.chatapp.data.local.TokenManager
import com.umang.chatapp.domain.repository.CallRepository
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** One entry point for every push's data map, whether it came from FCM or (debug builds) adb. */
@Singleton
class PushHandler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tokenManager: TokenManager,
    private val callRepository: CallRepository,
    private val messageNotifier: MessageNotifier,
) {
    fun handle(data: Map<String, String>, title: String? = null, body: String? = null) {
        if (tokenManager.token == null) {
            Log.i(TAG, "push ignored: signed out")
            return
        }
        when (data[PushIntents.KEY_TYPE]) {
            PushIntents.TYPE_CALL_REQUEST -> {
                val callId = data[PushIntents.KEY_CALL_ID] ?: return
                val caller = data[PushIntents.KEY_CALLER] ?: return
                Log.i(TAG, "call push $callId from $caller")
                callRepository.onCallPush(callId, caller)
                // Started here, synchronously, while the high-priority push still exempts us from the
                // background foreground-service start restriction.
                CallService.startForIncoming(context, callId, caller)
            }
            PushIntents.TYPE_CHAT -> {
                val sender = data[PushIntents.KEY_SENDER] ?: return
                messageNotifier.show(sender, title, body)
            }
            else -> Log.w(TAG, "unknown push type ${data[PushIntents.KEY_TYPE]}")
        }
    }

    private companion object {
        const val TAG = "VidChatPush"
    }
}
