package com.umang.chatapp.domain.repository

import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val isSignedIn: Boolean
    val currentPhoneNumber: String?

    /** Fires when the backend rejects the stored token; the session has already been cleared. */
    val sessionExpired: Flow<Unit>

    suspend fun register(phoneNumber: String, username: String, password: String): Result<Unit>
    suspend fun login(identifier: String, password: String): Result<Unit>
    fun logout()
}
