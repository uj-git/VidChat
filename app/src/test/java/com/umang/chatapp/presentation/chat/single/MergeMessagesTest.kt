package com.umang.chatapp.presentation.chat.single

import com.umang.chatapp.domain.model.ChatMessage
import com.umang.chatapp.domain.model.DeliveryStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class MergeMessagesTest {

    private fun msg(id: String, at: Long, status: DeliveryStatus) =
        ChatMessage(id, "me", "peer", "text $id", Instant.ofEpochSecond(at), status)

    @Test
    fun `history and live copies of the same id collapse into one, status only moves forward`() {
        val optimistic = msg("a", at = 100, DeliveryStatus.PENDING)
        val seenLive = msg("a", at = 100, DeliveryStatus.SEEN)
        val staleHistory = msg("a", at = 99, DeliveryStatus.DELIVERED)

        val merged = mergeMessages(listOf(optimistic), listOf(seenLive, staleHistory))

        assertEquals(1, merged.size)
        assertEquals(DeliveryStatus.SEEN, merged.single().status)
        assertEquals("server timestamp wins over the optimistic one", Instant.ofEpochSecond(99), merged.single().sentAt)
    }

    @Test
    fun `an older page prepends in time order`() {
        val current = listOf(msg("c", 30, DeliveryStatus.SEEN), msg("d", 40, DeliveryStatus.SENT))
        val olderPageNewestFirst = listOf(msg("b", 20, DeliveryStatus.SEEN), msg("a", 10, DeliveryStatus.SEEN))

        assertEquals(listOf("a", "b", "c", "d"), mergeMessages(current, olderPageNewestFirst).map { it.id })
    }
}
