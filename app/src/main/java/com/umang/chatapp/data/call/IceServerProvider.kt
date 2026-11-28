package com.umang.chatapp.data.call

import android.util.Log
import com.umang.chatapp.data.remote.api.CallApi
import javax.inject.Inject
import javax.inject.Singleton

data class IceServer(val urls: List<String>, val username: String?, val credential: String?)

fun interface IceServerProvider {
    /** The ICE servers to use for a call that is starting now. Never throws. */
    suspend fun forNewCall(): List<IceServer>
}

/**
 * Fetches `GET /calls/ice-servers` right before every call: TURN credentials are minted per request
 * and expire after `ttlSeconds`, so a list from an earlier call may already be dead. If that fetch
 * fails, the previous list is reused only while its TTL says it is still valid (a STUN-only list has
 * no TTL and never expires); otherwise the call goes ahead with no servers, which still connects two
 * phones on the same network through host candidates.
 */
@Singleton
class RestIceServerProvider @Inject constructor(
    private val callApi: CallApi,
) : IceServerProvider {

    var clock: () -> Long = System::currentTimeMillis

    private var cached: List<IceServer> = emptyList()
    private var expiresAtMillis: Long? = null

    override suspend fun forNewCall(): List<IceServer> {
        val fetched = runCatching { callApi.getIceServers() }
        fetched.onSuccess { response ->
            cached = response.iceServers.map { IceServer(it.urls, it.username, it.credential) }
            // A little margin so a call doesn't start on credentials that die during the handshake.
            expiresAtMillis = response.ttlSeconds?.let { clock() + (it * 1_000) - EXPIRY_MARGIN_MILLIS }
            return cached
        }
        val expiry = expiresAtMillis
        val stillValid = cached.isNotEmpty() && (expiry == null || clock() < expiry)
        Log.w(TAG, "ice-servers fetch failed (${fetched.exceptionOrNull()}); reusing cached=$stillValid")
        return if (stillValid) cached else emptyList()
    }

    private companion object {
        const val TAG = "VidChatCall"
        const val EXPIRY_MARGIN_MILLIS = 60_000L
    }
}
