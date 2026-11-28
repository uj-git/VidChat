package com.umang.chatapp.data.remote.websocket

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.umang.chatapp.data.remote.InstantJsonAdapter

val testMoshi: Moshi = Moshi.Builder()
    .add(InstantJsonAdapter())
    .add(KotlinJsonAdapterFactory())
    .build()

class FakeSocket(val url: String, val listener: SocketListener) : SocketHandle {
    val sent = mutableListOf<String>()
    var closed = false
    var cancelled = false
    val live get() = !closed && !cancelled

    override fun send(text: String): Boolean {
        if (!live) return false
        sent += text
        return true
    }

    override fun close(code: Int, reason: String) {
        closed = true
    }

    override fun cancel() {
        cancelled = true
    }
}

class FakeConnector : SocketConnector {
    val sockets = mutableListOf<FakeSocket>()
    val last get() = sockets.last()

    override fun open(url: String, listener: SocketListener): SocketHandle =
        FakeSocket(url, listener).also { sockets += it }
}

class FakeSession(override var token: String? = "jwt") : SocketSession {
    var unauthorizedCalls = 0
    override fun onUnauthorized() {
        unauthorizedCalls++
        token = null
    }
}
