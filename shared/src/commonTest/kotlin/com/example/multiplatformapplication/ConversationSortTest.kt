package com.example.multiplatformapplication

import com.example.multiplatformapplication.data.conversationsByRecentMessage
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Message
import kotlin.test.Test
import kotlin.test.assertEquals

class ConversationSortTest {
    @Test
    fun aNewerLastMessageComesFirst() {
        val older = conversation("older", lastMessageAt = 10)
        val newer = conversation("newer", lastMessageAt = 20)
        val sorted = conversationsByRecentMessage(listOf(older, newer), emptyMap())
        assertEquals(listOf("newer", "older"), sorted.map { it.id })
    }

    @Test
    fun aLoadedMessageNewerThanLastMessageAtWins() {
        val quiet = conversation("quiet", lastMessageAt = 50)
        val active = conversation("active", lastMessageAt = 10)
        val messages =
            mapOf(
                "active" to listOf(Message("m", "active", "buyer", "Hello", createdAt = 60)),
            )
        val sorted = conversationsByRecentMessage(listOf(quiet, active), messages)
        assertEquals(listOf("active", "quiet"), sorted.map { it.id })
    }

    @Test
    fun equalTimesKeepTheInputOrder() {
        val first = conversation("first", lastMessageAt = 10)
        val second = conversation("second", lastMessageAt = 10)
        val sorted = conversationsByRecentMessage(listOf(first, second), emptyMap())
        assertEquals(listOf("first", "second"), sorted.map { it.id })
    }
}

private fun conversation(
    id: String,
    lastMessageAt: Long,
) = Conversation(
    id = id,
    listingId = "listing",
    buyerId = "buyer",
    sellerId = "seller",
    createdAt = 1L,
    lastMessageAt = lastMessageAt,
)
