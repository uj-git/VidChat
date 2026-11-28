package com.umang.chatapp.data.local

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionEvents @Inject constructor() {
    private val _expired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /**
     * Raised when the backend rejects our token (a 401 on an authenticated call). The session is
     * already cleared by the time this fires; listeners only have to leave the authenticated UI.
     */
    val expired: SharedFlow<Unit> = _expired.asSharedFlow()

    private val _ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Any end of the session, logout included: per-account state (queued messages, calls) must go. */
    val ended: SharedFlow<Unit> = _ended.asSharedFlow()

    fun notifyExpired() {
        _expired.tryEmit(Unit)
        _ended.tryEmit(Unit)
    }

    fun notifyLoggedOut() {
        _ended.tryEmit(Unit)
    }
}
