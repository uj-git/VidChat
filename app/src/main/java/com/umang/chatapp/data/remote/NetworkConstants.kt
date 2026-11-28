package com.umang.chatapp.data.remote

import com.umang.chatapp.BuildConfig

/**
 * Both come from the build type (see `app/build.gradle.kts`): debug defaults to `http://localhost:8080`,
 * which a physical device reaches through `adb reverse tcp:8080 tcp:8080`; release must be HTTPS.
 */
internal const val BASE_URL = BuildConfig.BASE_URL

/** Raw WebSocket endpoint — not STOMP. JWT is appended as a `?token=` query param at connect time. */
internal const val WS_URL = BuildConfig.WS_URL
