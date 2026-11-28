package com.umang.chatapp.di

import com.squareup.moshi.Moshi
import com.umang.chatapp.data.call.AndroidCallAudio
import com.umang.chatapp.data.call.CallManager
import com.umang.chatapp.data.call.RestIceServerProvider
import com.umang.chatapp.data.call.webrtc.WebRtcCallMediaFactory
import com.umang.chatapp.data.local.SessionEvents
import com.umang.chatapp.data.remote.WS_URL
import com.umang.chatapp.data.remote.websocket.ChatOutbox
import com.umang.chatapp.data.remote.websocket.OkHttpSocketConnector
import com.umang.chatapp.data.remote.websocket.SocketSession
import com.umang.chatapp.data.remote.websocket.TokenSocketSession
import com.umang.chatapp.data.remote.websocket.WebSocketManager
import com.umang.chatapp.domain.repository.CallRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RealtimeModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun provideSocketSession(impl: TokenSocketSession): SocketSession = impl

    // Built here rather than by @Inject so tests can hand the manager a fake connector, a test scope
    // and a deterministic backoff policy.
    @Provides
    @Singleton
    fun provideWebSocketManager(
        connector: OkHttpSocketConnector,
        session: SocketSession,
        moshi: Moshi,
        @ApplicationScope scope: CoroutineScope,
    ): WebSocketManager = WebSocketManager(connector, session, moshi, scope, WS_URL)

    @Provides
    @Singleton
    fun provideChatOutbox(
        webSocketManager: WebSocketManager,
        sessionEvents: SessionEvents,
        @ApplicationScope scope: CoroutineScope,
    ): ChatOutbox = ChatOutbox(webSocketManager, scope, sessionEvents.ended)

    @Provides
    @Singleton
    fun provideCallManager(
        webSocketManager: WebSocketManager,
        sessionEvents: SessionEvents,
        @ApplicationScope scope: CoroutineScope,
        iceServers: RestIceServerProvider,
        mediaFactory: WebRtcCallMediaFactory,
        audio: AndroidCallAudio,
    ): CallManager = CallManager(webSocketManager, scope, sessionEvents.ended, iceServers, mediaFactory, audio)

    @Provides
    fun provideCallRepository(manager: CallManager): CallRepository = manager
}
