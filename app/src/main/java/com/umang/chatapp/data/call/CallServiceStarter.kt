package com.umang.chatapp.data.call

import android.app.NotificationManager
import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.umang.chatapp.di.ApplicationScope
import com.umang.chatapp.domain.model.CallDirection
import com.umang.chatapp.presentation.call.CallActivity
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.domain.repository.CallRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Starts [CallService] whenever a call comes into existence, however it started, and opens the call
 * screen for an incoming call while the app is on screen. (In the background the full-screen intent
 * does that; in the foreground the system only shows a heads-up, which is easy to miss mid-chat.)
 */
@Singleton
class CallServiceStarter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val callRepository: CallRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    fun install() {
        scope.launch(Dispatchers.Main) {
            callRepository.state
                .distinctUntilChangedBy { (it as? CallState.WithCall)?.call?.callId }
                .collect { state ->
                    if (state is CallState.WithCall && state !is CallState.Ended) {
                        CallService.startForCurrentCall(context, state)
                        val appVisible = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                        if (appVisible && state is CallState.Ringing && state.call.direction == CallDirection.INCOMING) {
                            CallActivity.show(context)
                        }
                    } else if (state is CallState.Idle) {
                        context.getSystemService(NotificationManager::class.java).cancel(CallNotifications.NOTIFICATION_ID)
                    }
                }
        }
    }

}
