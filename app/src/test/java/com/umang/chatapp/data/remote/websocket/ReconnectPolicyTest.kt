package com.umang.chatapp.data.remote.websocket

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ReconnectPolicyTest {

    @Test
    fun `delay doubles per attempt and stays within the equal-jitter band`() {
        val policy = ReconnectPolicy(baseDelayMillis = 1_000, maxDelayMillis = 30_000, random = Random(42))
        val caps = listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L)
        caps.forEachIndexed { attempt, cap ->
            repeat(50) {
                val delay = policy.delayMillis(attempt)
                assertTrue("attempt $attempt: $delay not in [${cap / 2}, $cap]", delay in cap / 2..cap)
            }
        }
    }

    @Test
    fun `huge attempt counts are capped instead of overflowing`() {
        val policy = ReconnectPolicy(baseDelayMillis = 1_000, maxDelayMillis = 30_000, random = Random(1))
        val delay = policy.delayMillis(10_000)
        assertTrue(delay in 15_000L..30_000L)
    }

    @Test
    fun `jitter actually varies between clients`() {
        val a = ReconnectPolicy(random = Random(1)).delayMillis(4)
        val b = ReconnectPolicy(random = Random(2)).delayMillis(4)
        assertTrue(a != b)
    }
}
