package com.umang.chatapp.data.remote.websocket

import kotlin.math.min
import kotlin.random.Random

/**
 * Exponential backoff with "equal jitter": attempt n waits a random time in [cap/2, cap], where
 * cap = min(maxDelay, baseDelay * 2^n). The fixed half keeps a flapping server from being hammered;
 * the random half stops every client that lost the same server from reconnecting in lockstep.
 */
class ReconnectPolicy(
    private val baseDelayMillis: Long = 1_000,
    private val maxDelayMillis: Long = 30_000,
    private val random: Random = Random.Default,
) {
    fun delayMillis(attempt: Int): Long {
        val exponent = attempt.coerceIn(0, MAX_EXPONENT)
        val cap = min(maxDelayMillis, baseDelayMillis shl exponent)
        val half = cap / 2
        return half + random.nextLong(cap - half + 1)
    }

    private companion object {
        // 2^20 seconds is far past any sane max delay; the clamp only stops the shift overflowing.
        const val MAX_EXPONENT = 20
    }
}
