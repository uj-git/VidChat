package com.umang.chatapp.data.call

import android.app.NotificationManager
import android.content.Context
import com.umang.chatapp.di.ApplicationScope
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.domain.repository.CallRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Starts [CallService] whenever a call comes into existence, however it started. */
@Singleton
class CallServiceStarter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val callRepository: CallRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    fun install() {
        scope.launch {
            callRepository.state
                .distinctUntilChangedBy { (it as? CallState.WithCall)?.call?.callId }
                .collect { state ->
                    if (state is CallState.WithCall && state !is CallState.Ended) {
                        CallService.startForCurrentCall(context, state)
                    } else if (state is CallState.Idle) {
                        context.getSystemService(NotificationManager::class.java).cancel(CallNotifications.NOTIFICATION_ID)
                    }
                }
        }
    }

}
