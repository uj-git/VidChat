package com.umang.chatapp.data.remote.websocket

import com.umang.chatapp.data.local.SessionEvents
import com.umang.chatapp.data.local.TokenManager
import javax.inject.Inject

/** A 401 at the WebSocket handshake ends the session exactly like a 401 from REST does. */
class TokenSocketSession @Inject constructor(
    private val tokenManager: TokenManager,
    private val sessionEvents: SessionEvents,
) : SocketSession {
    override val token: String? get() = tokenManager.token

    override fun onUnauthorized() {
        if (tokenManager.token == null) return
        tokenManager.clearSession()
        sessionEvents.notifyExpired()
    }
}
