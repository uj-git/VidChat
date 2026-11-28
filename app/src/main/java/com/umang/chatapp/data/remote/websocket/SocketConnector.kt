package com.umang.chatapp.data.remote.websocket

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import javax.inject.Inject

/** Callbacks for one socket. `httpCode` is the handshake's HTTP status when the upgrade was refused. */
interface SocketListener {
    fun onOpen()
    fun onMessage(text: String)
    fun onClosed(code: Int, reason: String)
    fun onFailure(error: Throwable, httpCode: Int?)
}

interface SocketHandle {
    fun send(text: String): Boolean
    fun close(code: Int, reason: String)

    /** Drops the connection immediately, without a close handshake. */
    fun cancel()
}

/**
 * The seam between [WebSocketManager]'s connection logic and OkHttp, so the reconnect and
 * single-connection rules can be unit-tested against a fake transport.
 */
fun interface SocketConnector {
    fun open(url: String, listener: SocketListener): SocketHandle
}

class OkHttpSocketConnector @Inject constructor(
    private val okHttpClient: OkHttpClient,
) : SocketConnector {

    override fun open(url: String, listener: SocketListener): SocketHandle {
        val socket = okHttpClient.newWebSocket(
            Request.Builder().url(url).build(),
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) = listener.onOpen()
                override fun onMessage(webSocket: WebSocket, text: String) = listener.onMessage(text)

                // The server started a close handshake; finish it so onClosed follows promptly.
                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) =
                    listener.onClosed(code, reason)

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) =
                    listener.onFailure(t, response?.code)
            }
        )
        return object : SocketHandle {
            override fun send(text: String) = socket.send(text)
            override fun close(code: Int, reason: String) {
                socket.close(code, reason)
            }
            override fun cancel() = socket.cancel()
        }
    }
}
