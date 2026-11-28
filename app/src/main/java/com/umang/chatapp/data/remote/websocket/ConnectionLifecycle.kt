package com.umang.chatapp.data.remote.websocket

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.umang.chatapp.data.local.TokenManager
import com.umang.chatapp.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ties the socket to the app being visible, plus a network-change nudge.
 *
 * The socket is held while any activity is started, and released [BACKGROUND_GRACE_MILLIS] after the
 * app leaves the foreground, unless something else (a call, an incoming-call push) still holds it.
 * Closing it in the background is deliberate: once the OS freezes the process or Doze cuts the
 * network, the server can keep a half-open socket for minutes and keep "delivering" messages and
 * calls into it instead of pushing. A clean close makes the server fall back to FCM straight away.
 */
@Singleton
class ConnectionLifecycle @Inject constructor(
    @ApplicationContext private val context: Context,
    private val webSocketManager: WebSocketManager,
    private val tokenManager: TokenManager,
    @ApplicationScope private val scope: CoroutineScope,
) : DefaultLifecycleObserver {

    @Volatile private var inForeground = false
    private var backgroundRelease: Job? = null

    fun install() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        connectivity.registerNetworkCallback(
            NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = webSocketManager.retryNow()
            }
        )
    }

    override fun onStart(owner: LifecycleOwner) {
        inForeground = true
        backgroundRelease?.cancel()
        if (tokenManager.token != null) webSocketManager.acquire(WebSocketManager.REASON_FOREGROUND)
        webSocketManager.retryNow()
    }

    override fun onStop(owner: LifecycleOwner) {
        inForeground = false
        backgroundRelease?.cancel()
        backgroundRelease = scope.launch {
            delay(BACKGROUND_GRACE_MILLIS)
            webSocketManager.release(WebSocketManager.REASON_FOREGROUND)
        }
    }

    fun onSignedIn() {
        if (inForeground) webSocketManager.acquire(WebSocketManager.REASON_FOREGROUND)
    }

    fun onSignedOut() {
        backgroundRelease?.cancel()
        webSocketManager.releaseAll()
    }

    private companion object {
        // Long enough to survive a quick app switch or the share sheet; short enough that the
        // server learns we're gone well before Doze would freeze the socket.
        const val BACKGROUND_GRACE_MILLIS = 15_000L
    }
}
