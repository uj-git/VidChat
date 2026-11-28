package com.umang.chatapp.data.call

import com.umang.chatapp.data.remote.websocket.FakeConnector
import com.umang.chatapp.data.remote.websocket.FakeSession
import com.umang.chatapp.data.remote.websocket.FakeSocket
import com.umang.chatapp.data.remote.websocket.WebSocketManager
import com.umang.chatapp.data.remote.websocket.testMoshi
import com.umang.chatapp.domain.model.CallDirection
import com.umang.chatapp.domain.model.CallEndReason
import com.umang.chatapp.domain.model.CallState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeMedia(val isVideo: Boolean) : CallMedia {
    val channel = Channel<MediaEvent>(Channel.UNLIMITED)
    override val events: Flow<MediaEvent> = channel.receiveAsFlow()
    val log = mutableListOf<String>()
    val remoteIce = mutableListOf<String>()
    var closed = false
    override suspend fun createOffer(): String { log += "offer"; return "OFFER-SDP" }
    override suspend fun acceptOffer(offerSdp: String): String { log += "accept:$offerSdp"; return "ANSWER-SDP" }
    override suspend fun applyAnswer(answerSdp: String) { log += "answer:$answerSdp" }
    override fun addRemoteIceCandidate(payload: String) { remoteIce += payload }
    override fun setMicrophoneEnabled(enabled: Boolean) { log += "mic:$enabled" }
    override fun setCameraEnabled(enabled: Boolean) { log += "cam:$enabled" }
    override fun switchCamera() { log += "switch" }
    override fun close() { closed = true }
}

private class FakeAudio : CallAudio {
    var started = false
    var speaker = false
    var ringbackPlaying = false
    override fun start(isVideo: Boolean) { started = true; speaker = isVideo }
    override fun setSpeakerOn(on: Boolean) { speaker = on }
    override fun setRingback(playing: Boolean) { ringbackPlaying = playing }
    override fun stop() { started = false; ringbackPlaying = false }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CallManagerTest {

    private val connector = FakeConnector()
    private val audio = FakeAudio()
    private val medias = mutableListOf<FakeMedia>()
    private val iceRequests = mutableListOf<Unit>()
    private val sessionEnded = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private lateinit var ws: WebSocketManager
    private lateinit var calls: CallManager

    private fun TestScope.setUp(connected: Boolean = true) {
        ws = WebSocketManager(connector, FakeSession(), testMoshi, backgroundScope, "ws://t")
        calls = CallManager(
            webSocketManager = ws,
            scope = backgroundScope,
            sessionEnded = sessionEnded,
            iceServers = { iceRequests += Unit; listOf(IceServer(listOf("stun:x"), null, null)) },
            mediaFactory = { _, isVideo -> FakeMedia(isVideo).also { medias += it } },
            audio = audio,
            newCallId = { "call-1" },
            clock = { 1_000L },
            ringTimeoutMillis = 45_000,
            endedLingerMillis = 2_000,
        )
        runCurrent()
        if (connected) connect()
    }

    private fun TestScope.connect() {
        ws.acquire(WebSocketManager.REASON_FOREGROUND)
        runCurrent()
        connector.last.listener.onOpen()
        runCurrent()
    }

    private val socket: FakeSocket get() = connector.last
    private fun sentTypes() = socket.sent.map { Regex("\"type\":\"([A-Z_]+)\"").find(it)!!.groupValues[1] }
    private fun lastSent() = socket.sent.last()

    private fun TestScope.receive(json: String) {
        socket.listener.onMessage(json)
        runCurrent()
    }

    private fun TestScope.ringIncoming(callId: String = "in-1", payload: String = "video") =
        receive("""{"type":"CALL_REQUEST","callId":"$callId","senderPhoneNumber":"caller","payload":"$payload"}""")

    // ---- caller ----

    @Test
    fun `caller happy path follows the README flow`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = true)
        runCurrent()

        val ringing = calls.state.value as CallState.Ringing
        assertEquals(CallDirection.OUTGOING, ringing.call.direction)
        assertEquals("ICE servers fetched right before the call", 1, iceRequests.size)
        assertTrue(lastSent().contains("\"type\":\"CALL_REQUEST\"") && lastSent().contains("\"payload\":\"video\"") &&
            lastSent().contains("\"callId\":\"call-1\"") && lastSent().contains("\"recipientPhoneNumber\":\"peer\""))
        assertTrue(audio.ringbackPlaying)

        receive("""{"type":"CALL_ACCEPT","callId":"call-1"}""")
        assertTrue(calls.state.value is CallState.Connecting)
        assertFalse(audio.ringbackPlaying)
        assertEquals("OFFER", sentTypes().last())
        assertTrue(lastSent().contains("OFFER-SDP"))

        receive("""{"type":"ANSWER","callId":"call-1","payload":"ANSWER-SDP"}""")
        assertEquals(listOf("offer", "answer:ANSWER-SDP"), medias.single().log)

        medias.single().channel.trySend(MediaEvent.LocalIceCandidate("cand-local"))
        medias.single().channel.trySend(MediaEvent.Connected)
        runCurrent()
        assertEquals("ICE_CANDIDATE", sentTypes().last())
        assertEquals(CallState.Active(ringing.call, connectedAtMillis = 1_000L), calls.state.value)
    }

    @Test
    fun `audio calls say so in the payload`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = false)
        runCurrent()
        assertTrue(lastSent().contains("\"payload\":\"audio\""))
        assertFalse(medias.single().isVideo)
        assertFalse("voice calls start on the earpiece", audio.speaker)
    }

    @Test
    fun `ICE arriving before the remote description is buffered, then applied`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = true)
        runCurrent()
        receive("""{"type":"CALL_ACCEPT","callId":"call-1"}""")
        receive("""{"type":"ICE_CANDIDATE","callId":"call-1","payload":"early-1"}""")
        receive("""{"type":"ICE_CANDIDATE","callId":"call-1","payload":"early-2"}""")
        assertTrue(medias.single().remoteIce.isEmpty())

        receive("""{"type":"ANSWER","callId":"call-1","payload":"ANSWER-SDP"}""")
        assertEquals(listOf("early-1", "early-2"), medias.single().remoteIce)

        receive("""{"type":"ICE_CANDIDATE","callId":"call-1","payload":"late"}""")
        assertEquals(listOf("early-1", "early-2", "late"), medias.single().remoteIce)
    }

    @Test
    fun `server busy reject ends the call as BUSY`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = false)
        runCurrent()
        receive("""{"type":"CALL_REJECT","callId":"call-1","senderPhoneNumber":"peer","payload":"busy"}""")
        val ended = calls.state.value as CallState.Ended
        assertEquals(CallEndReason.BUSY, ended.reason)
        assertTrue(medias.single().closed)
        assertFalse(audio.started)
    }

    @Test
    fun `a plain reject is REJECTED`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = false)
        runCurrent()
        receive("""{"type":"CALL_REJECT","callId":"call-1"}""")
        assertEquals(CallEndReason.REJECTED, (calls.state.value as CallState.Ended).reason)
    }

    @Test
    fun `server CALL_END reasons map to MISSED and PEER_DISCONNECTED`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = false)
        runCurrent()
        receive("""{"type":"CALL_END","callId":"call-1","payload":"missed"}""")
        assertEquals(CallEndReason.MISSED, (calls.state.value as CallState.Ended).reason)

        advanceTimeBy(2_001)
        runCurrent()
        assertEquals(CallState.Idle, calls.state.value)

        calls.startCall("peer", isVideo = false)
        runCurrent()
        receive("""{"type":"CALL_ACCEPT","callId":"call-1"}""")
        receive("""{"type":"CALL_END","callId":"call-1","payload":"peer disconnected"}""")
        assertEquals(CallEndReason.PEER_DISCONNECTED, (calls.state.value as CallState.Ended).reason)
    }

    @Test
    fun `nobody answering in 45s ends it as MISSED even if the server's frame is lost`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = true)
        runCurrent()
        advanceTimeBy(44_999)
        runCurrent()
        assertTrue(calls.state.value is CallState.Ringing)
        advanceTimeBy(2)
        runCurrent()
        assertEquals(CallEndReason.MISSED, (calls.state.value as CallState.Ended).reason)
        assertEquals("CALL_END", sentTypes().last())
    }

    @Test
    fun `an ERROR naming our callId ends the call with the code`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = false)
        runCurrent()
        receive("""{"type":"ERROR","callId":"call-1","payload":"CALL_ID_IN_USE"}""")
        val ended = calls.state.value as CallState.Ended
        assertEquals(CallEndReason.ERROR, ended.reason)
        assertEquals("CALL_ID_IN_USE", ended.detail)
    }

    @Test
    fun `frames for another callId are ignored`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = false)
        runCurrent()
        receive("""{"type":"CALL_END","callId":"someone-else"}""")
        receive("""{"type":"ERROR","callId":"someone-else","payload":"CALL_NOT_FOUND"}""")
        assertTrue(calls.state.value is CallState.Ringing)
    }

    @Test
    fun `starting a call while offline fails fast instead of ringing into nothing`() = runTest {
        setUp(connected = false)
        calls.startCall("peer", isVideo = false)
        runCurrent()
        assertEquals(CallEndReason.CONNECTION_LOST, (calls.state.value as CallState.Ended).reason)
        assertTrue(medias.isEmpty())
    }

    @Test
    fun `hanging up sends CALL_END and releases media and audio`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = true)
        runCurrent()
        receive("""{"type":"CALL_ACCEPT","callId":"call-1"}""")
        calls.hangUp()
        runCurrent()
        assertEquals("CALL_END", sentTypes().last())
        assertEquals(CallEndReason.HUNG_UP, (calls.state.value as CallState.Ended).reason)
        assertTrue(medias.single().closed)
        assertFalse(audio.started)
    }

    // ---- callee ----

    @Test
    fun `callee happy path answers the offer and flushes buffered ICE`() = runTest {
        setUp()
        ringIncoming()
        val ringing = calls.state.value as CallState.Ringing
        assertEquals(CallDirection.INCOMING, ringing.call.direction)
        assertTrue(ringing.call.isVideo)
        assertTrue("no media before the user answers", medias.isEmpty())

        calls.accept()
        runCurrent()
        assertEquals("CALL_ACCEPT", sentTypes().last())
        assertEquals(1, iceRequests.size)

        receive("""{"type":"ICE_CANDIDATE","callId":"in-1","payload":"early"}""")
        receive("""{"type":"OFFER","callId":"in-1","payload":"OFFER-SDP"}""")
        assertEquals("ANSWER", sentTypes().last())
        assertTrue(lastSent().contains("ANSWER-SDP"))
        assertEquals(listOf("accept:OFFER-SDP"), medias.single().log)
        assertEquals(listOf("early"), medias.single().remoteIce)
    }

    @Test
    fun `declining sends CALL_REJECT and ends as DECLINED`() = runTest {
        setUp()
        ringIncoming()
        calls.reject()
        runCurrent()
        assertEquals("CALL_REJECT", sentTypes().last())
        assertEquals(CallEndReason.DECLINED, (calls.state.value as CallState.Ended).reason)
    }

    @Test
    fun `a second call while busy is rejected as busy and the first is untouched`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = false)
        runCurrent()
        ringIncoming(callId = "other")
        assertTrue(lastSent().contains("\"type\":\"CALL_REJECT\"") && lastSent().contains("\"callId\":\"other\"") &&
            lastSent().contains("\"payload\":\"busy\""))
        assertEquals("call-1", (calls.state.value as CallState.Ringing).call.callId)
    }

    @Test
    fun `push rings before the socket is up, the replay fills in video, and an early accept is sent on connect`() = runTest {
        setUp(connected = false)
        calls.onCallPush("in-1", "caller")
        runCurrent()
        assertFalse((calls.state.value as CallState.Ringing).call.isVideo)

        calls.accept()
        runCurrent()
        assertTrue(calls.state.value is CallState.Connecting)

        // The push acquired the socket; it connects, and the server replays the CALL_REQUEST.
        socket.listener.onOpen()
        runCurrent()
        assertEquals(listOf("CALL_ACCEPT"), sentTypes())
        ringIncoming(callId = "in-1", payload = "video")
        assertTrue((calls.state.value as CallState.Connecting).call.isVideo)
        assertEquals("accept sent once", 1, sentTypes().count { it == "CALL_ACCEPT" })
    }

    @Test
    fun `a socket drop before connecting doesn't kill a push-rung call, but a drop mid-call does`() = runTest {
        setUp(connected = false)
        calls.onCallPush("in-1", "caller")
        runCurrent()
        socket.listener.onFailure(RuntimeException(), null)
        runCurrent()
        assertTrue("never live on the server yet", calls.state.value is CallState.Ringing)

        ws.retryNow()
        runCurrent()
        socket.listener.onOpen()
        runCurrent()
        calls.accept()
        runCurrent()
        socket.listener.onFailure(RuntimeException(), null)
        runCurrent()
        assertEquals(CallEndReason.CONNECTION_LOST, (calls.state.value as CallState.Ended).reason)
    }

    @Test
    fun `logout during a call hangs it up`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = false)
        runCurrent()
        sessionEnded.emit(Unit)
        runCurrent()
        assertEquals("CALL_END", sentTypes().last())
        assertTrue(calls.state.value is CallState.Ended)
    }

    // ---- controls ----

    @Test
    fun `controls drive media and audio`() = runTest {
        setUp()
        calls.startCall("peer", isVideo = true)
        runCurrent()
        assertTrue("video starts on the speaker", calls.controls.value.speakerOn)

        calls.toggleMicrophone(); calls.toggleCamera(); calls.toggleSpeaker(); runCurrent()
        assertTrue(calls.controls.value.microphoneMuted)
        assertFalse(calls.controls.value.cameraOn)
        assertFalse(audio.speaker)
        assertEquals(listOf("mic:false", "cam:false"), medias.single().log)

        calls.switchCamera(); runCurrent()
        assertEquals("no switching with the camera off", listOf("mic:false", "cam:false"), medias.single().log)
        calls.toggleCamera(); calls.switchCamera(); runCurrent()
        assertEquals(listOf("mic:false", "cam:false", "cam:true", "switch"), medias.single().log)
        assertFalse(calls.controls.value.frontCamera)
    }
}
