package com.umang.chatapp.data.remote

import com.umang.chatapp.data.local.SessionEvents
import com.umang.chatapp.data.local.TokenManager
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

private val NO_AUTH_PATHS = setOf("auth/register", "auth/login")
private const val HTTP_UNAUTHORIZED = 401

class AuthInterceptor @Inject constructor(
    private val tokenManager: TokenManager,
    private val sessionEvents: SessionEvents,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath.removePrefix("/")

        // A caller that set its own credentials (logout's device-token delete) keeps them.
        if (path in NO_AUTH_PATHS || request.header("Authorization") != null) return chain.proceed(request)

        val token = tokenManager.token
            ?: return chain.proceed(request)

        val authenticated = request.newBuilder()
            .header("Authorization", "Bearer $token")
            .build()
        val response = chain.proceed(authenticated)

        // The backend only answers 401 for a missing/invalid/expired token (server errors are 500 now),
        // so a 401 here means this session is over. Only clear it if it is still the token we sent:
        // a login that raced this request must not be wiped out by the old token's rejection.
        if (response.code == HTTP_UNAUTHORIZED && tokenManager.token == token) {
            tokenManager.clearSession()
            sessionEvents.notifyExpired()
        }
        return response
    }
}
