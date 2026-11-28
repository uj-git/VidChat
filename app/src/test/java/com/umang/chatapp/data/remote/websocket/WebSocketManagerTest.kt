package com.umang.chatapp.data.remote.websocket

import com.umang.chatapp.domain.model.MessageType
import com.umang.chatapp.domain.model.SocketMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class WebSocketManagerTest {

    private val connector = FakeConnector()
    private val session = FakeSession()

    // Zero jitter range is impossible with equal jitter, so pin the random source: with a seeded
    // Random the delays are deterministic and we read them back from an identical policy.
    private fun policy() = ReconnectPolicy(baseDelayMillis = 1_000, maxDelayMillis = 8_000, random = Random(7))
    private val expectedDelays = policy().let { p -> (0..5).map { p.delayMillis(it) } }

    private fun TestScope.manager() =
        WebSocketManager(connector, session, testMoshi, backgroundScope, "ws://test/ws/chat", policy())

    @Test
    fun `acquire opens exactly one socket with the token in the url`() = runTest {
        val ws = manager()
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        ws.acquire(WebSocketManager.REASON_CALL)
        runCurrent()

        assertEquals(1, connector.sockets.size)
        assertEquals("ws://test/ws/chat?token=jwt", connector.last.url)
        assertEquals(SocketConnectionState.CONNECTING, ws.connectionState.value)

        connector.last.listener.onOpen()
        runCurrent()
        assertEquals(SocketConnectionState.CONNECTED, ws.connectionState.value)
    }

    @Test
    fun `a dropped connection is retried with growing backoff`() = runTest {
        val ws = manager()
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()

        for (attempt in 0..3) {
            val before = connector.sockets.size
            connector.last.listener.onFailure(RuntimeException("network"), httpCode = null)
            runCurrent()
            assertEquals(SocketConnectionState.WAITING_TO_RECONNECT, ws.connectionState.value)

            advanceTimeBy(expectedDelays[attempt] - 1)
            runCurrent()
            assertEquals("reconnected too early on attempt $attempt", before, connector.sockets.size)

            advanceTimeBy(1)
            runCurrent()
            assertEquals(before + 1, connector.sockets.size)
            assertEquals(SocketConnectionState.CONNECTING, ws.connectionState.value)
        }
    }

    @Test
    fun `a successful connect resets the backoff`() = runTest {
        val ws = manager()
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        repeat(3) {
            connector.last.listener.onFailure(RuntimeException(), null)
            runCurrent()
            advanceTimeBy(60_000)
            runCurrent()
        }
        connector.last.listener.onOpen()
        runCurrent()

        val before = connector.sockets.size
        connector.last.listener.onClosed(1006, "")
        runCurrent()
        advanceTimeBy(expectedDelays[0])
        runCurrent()
        assertEquals(before + 1, connector.sockets.size)
    }

    @Test
    fun `retryNow skips the backoff wait`() = runTest {
        val ws = manager()
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        connector.last.listener.onFailure(RuntimeException(), null)
        runCurrent()

        ws.retryNow()
        runCurrent()
        assertEquals(2, connector.sockets.size)

        // ...and the stale backoff timer must not open a third socket later.
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(2, connector.sockets.size)
    }

    @Test
    fun `retryNow does nothing while connected, so a call is never torn down by a network blip`() = runTest {
        val ws = manager()
        ws.acquire(WebSocketManager.REASON_CALL)
        runCurrent()
        connector.last.listener.onOpen()
        runCurrent()

        ws.retryNow()
        runCurrent()
        assertEquals(1, connector.sockets.size)
        assertTrue(connector.last.live)
    }

    @Test
    fun `never two live sockets, and callbacks from a superseded socket are ignored`() = runTest {
        val ws = manager()
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        val first = connector.last
        first.listener.onFailure(RuntimeException(), null)
        runCurrent()
        ws.retryNow()
        runCurrent()
        val second = connector.last

        assertEquals(1, connector.sockets.count { it.live })
        assertTrue(second.live)

        // The first socket reporting late must not flip state or schedule anything.
        first.listener.onOpen()
        first.listener.onClosed(1000, "")
        runCurrent()
        assertEquals(SocketConnectionState.CONNECTING, ws.connectionState.value)
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(2, connector.sockets.size)
    }

    @Test
    fun `releasing the last reason closes the socket and stops reconnecting`() = runTest {
        val ws = manager()
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        ws.acquire(WebSocketManager.REASON_CALL)
        runCurrent()
        connector.last.listener.onOpen()
        runCurrent()

        ws.release(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        assertTrue("still held by the call", connector.last.live)

        ws.release(WebSocketManager.REASON_CALL)
        runCurrent()
        assertTrue(connector.last.closed)
        assertEquals(SocketConnectionState.DISCONNECTED, ws.connectionState.value)

        connector.last.listener.onClosed(1000, "")
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(1, connector.sockets.size)
    }

    @Test
    fun `a 401 handshake ends the session instead of retrying`() = runTest {
        val ws = manager()
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        connector.last.listener.onFailure(RuntimeException("401"), httpCode = 401)
        runCurrent()

        assertEquals(1, session.unauthorizedCalls)
        assertEquals(SocketConnectionState.DISCONNECTED, ws.connectionState.value)
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(1, connector.sockets.size)
    }

    @Test
    fun `no token means no connection attempt`() = runTest {
        session.token = null
        val ws = manager()
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        assertTrue(connector.sockets.isEmpty())
        assertEquals(SocketConnectionState.DISCONNECTED, ws.connectionState.value)
    }

    @Test
    fun `incoming CHAT is de-duplicated by id but other frames are not`() = runTest {
        val ws = manager()
        val received = mutableListOf<SocketMessage>()
        backgroundScope.launch { ws.incoming.toList(received) }
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        val listener = connector.last.listener
        listener.onOpen()
        runCurrent()

        val chat = """{"id":"m1","type":"CHAT","senderPhoneNumber":"1","recipientPhoneNumber":"2","payload":"hi"}"""
        listener.onMessage(chat)
        listener.onMessage(chat)
        listener.onMessage("""{"id":"m2","type":"CHAT","payload":"again"}""")
        listener.onMessage("""{"type":"TYPING","senderPhoneNumber":"1","payload":"true"}""")
        listener.onMessage("""{"type":"TYPING","senderPhoneNumber":"1","payload":"true"}""")
        listener.onMessage("""{"type":"ERROR","id":"x","payload":"INVALID_ID"}""")
        listener.onMessage("""not json""")
        listener.onMessage("""{"type":"NOT_A_TYPE"}""")
        runCurrent()

        assertEquals(
            listOf(MessageType.CHAT, MessageType.CHAT, MessageType.TYPING, MessageType.TYPING, MessageType.ERROR),
            received.map { it.type }
        )
        assertEquals("INVALID_ID", received.last().payload)
    }

    @Test
    fun `send only writes while connected`() = runTest {
        val ws = manager()
        val frame = SocketMessage(id = "m1", type = MessageType.CHAT, recipientPhoneNumber = "2", payload = "hi")
        assertFalse(ws.send(frame))

        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        assertFalse("connecting is not connected", ws.send(frame))

        connector.last.listener.onOpen()
        runCurrent()
        assertTrue(ws.send(frame))
        assertTrue(connector.last.sent.single().contains("\"id\":\"m1\""))
    }
}
