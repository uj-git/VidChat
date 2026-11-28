package com.umang.chatapp.data.remote.websocket

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatOutboxTest {

    private val connector = FakeConnector()
    private var ids = 0

    private val sessionEnded = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private fun TestScope.setUp(): Pair<WebSocketManager, ChatOutbox> {
        val ws = WebSocketManager(connector, FakeSession(), testMoshi, backgroundScope, "ws://t")
        val outbox = ChatOutbox(ws, backgroundScope, sessionEnded, resendIntervalMillis = 10_000, newId = { "id-${++ids}" })
        return ws to outbox
    }

    private fun FakeSocket.sentIds() = sent.map { Regex("\"id\":\"([^\"]+)\"").find(it)!!.groupValues[1] }

    @Test
    fun `messages queued while disconnected are sent on connect, keeping their ids`() = runTest {
        val (ws, outbox) = setUp()
        val first = outbox.enqueue("2", "one")
        val second = outbox.enqueue("2", "two")
        assertEquals("id-1", first.id)

        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        connector.last.listener.onOpen()
        runCurrent()

        assertEquals(listOf("id-1", "id-2"), connector.last.sentIds())
        assertEquals(setOf("id-1", "id-2"), outbox.pendingIds())
        assertEquals("id-2", second.id)
    }

    @Test
    fun `an unacked message is resent with the same id, and SENT stops it`() = runTest {
        val (ws, outbox) = setUp()
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        connector.last.listener.onOpen()
        runCurrent()

        outbox.enqueue("2", "hi")
        assertEquals(listOf("id-1"), connector.last.sentIds())

        // First tick only marks it stale; the second resends it.
        advanceTimeBy(10_001)
        runCurrent()
        assertEquals(listOf("id-1"), connector.last.sentIds())
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(listOf("id-1", "id-1"), connector.last.sentIds())

        connector.last.listener.onMessage("""{"type":"SENT","id":"id-1"}""")
        runCurrent()
        assertTrue(outbox.pendingIds().isEmpty())
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(2, connector.last.sent.size)
    }

    @Test
    fun `a reconnect resends everything still unacked on the new socket`() = runTest {
        val (ws, outbox) = setUp()
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        connector.last.listener.onOpen()
        runCurrent()
        outbox.enqueue("2", "lost in flight")

        connector.last.listener.onFailure(RuntimeException(), null)
        runCurrent()
        ws.retryNow()
        runCurrent()
        connector.last.listener.onOpen()
        runCurrent()

        assertEquals(2, connector.sockets.size)
        assertEquals(listOf("id-1"), connector.last.sentIds())
    }

    @Test
    fun `an ERROR for a queued id drops it and reports the code`() = runTest {
        val (ws, outbox) = setUp()
        val failures = mutableListOf<OutboxFailure>()
        backgroundScope.launch { outbox.failures.collect { failures += it } }
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        connector.last.listener.onOpen()
        runCurrent()
        outbox.enqueue("2", "x")

        connector.last.listener.onMessage("""{"type":"ERROR","id":"id-1","payload":"UNKNOWN_RECIPIENT"}""")
        runCurrent()

        assertTrue(outbox.pendingIds().isEmpty())
        assertEquals(listOf(OutboxFailure("id-1", "UNKNOWN_RECIPIENT")), failures)
    }

    @Test
    fun `ending the session drops the queue so the next account never sends it`() = runTest {
        val (ws, outbox) = setUp()
        runCurrent()
        outbox.enqueue("2", "written by the previous account")

        sessionEnded.emit(Unit)
        runCurrent()
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        connector.last.listener.onOpen()
        runCurrent()

        assertTrue(outbox.pendingIds().isEmpty())
        assertTrue(connector.last.sent.isEmpty())
    }
}
