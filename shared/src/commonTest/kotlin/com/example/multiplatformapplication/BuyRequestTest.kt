package com.example.multiplatformapplication

import com.example.multiplatformapplication.data.chatPreview
import com.example.multiplatformapplication.data.conversationsByRecentMessage
import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.ChatEvent
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.MeetupZone
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.OfferStatus
import com.example.multiplatformapplication.model.buyRequestActivityAt
import com.example.multiplatformapplication.model.buyRequestPreview
import com.example.multiplatformapplication.model.decodeChatFrame
import com.example.multiplatformapplication.state.mergeBuyRequest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BuyRequestTest {
    @Test
    fun mergeSortsByTimeAndADecisionReplacesTheSameOffer() {
        val later = offer("b", createdAt = 20)
        val earlier = offer("a", createdAt = 10)
        val sorted = mergeBuyRequest(listOf(later), earlier)
        assertEquals(listOf(earlier, later), sorted)

        val accepted = earlier.copy(status = OfferStatus.ACCEPTED, decidedAt = 30)
        val replaced = mergeBuyRequest(sorted, accepted)
        assertEquals(listOf(accepted, later), replaced)
        assertEquals(listOf(accepted, later), mergeBuyRequest(replaced, accepted))
    }

    @Test
    fun aFrameWithoutAMeetupZoneIsAMessage() {
        val message = Message("m", "c", "s", "Hi", 1)
        val decoded = decodeChatFrame(Json.encodeToString(message))
        assertEquals(ChatEvent.Text(message), decoded)
        val read = assertIs<ChatEvent.Read>(decodeChatFrame("""{"type":"read","userId":"ada","at":50}"""))
        assertEquals("ada", read.userId)
        assertEquals(50L, read.at)
        assertEquals(
            50L,
            assertIs<ChatEvent.Read>(decodeChatFrame("""{"type":"read","userId":"ada","at":"50"}""")).at,
        )
    }

    @Test
    fun aFrameWithAMeetupZoneIsAnOffer() {
        val raw =
            """
            {"id":"o","conversationId":"c","buyerId":"b","priceCents":100,
            "meetupZone":"AME_ENTRANCE","createdAt":3,"note":"ignored"}
            """.trimIndent().replace("\n", "")
        val decoded = assertIs<ChatEvent.Offer>(decodeChatFrame(raw))
        assertEquals(MeetupZone.AME_ENTRANCE, decoded.buyRequest.meetupZone)
        assertEquals(OfferStatus.PENDING, decoded.buyRequest.status)
        assertEquals(100L, decoded.buyRequest.priceCents)
    }

    @Test
    fun aPendingPreviewNamesTheSpotAndADecisionNamesTheOutcome() {
        val spots =
            listOf(
                MeetupZone.LIBRARY_ENTRANCE to "Library Entrance",
                MeetupZone.STEWART_CAFETERIA to "Cafeteria",
                MeetupZone.AME_ENTRANCE to "AME Entrance",
                MeetupZone.CASGRAIN_LOUNGE to "Casgrain Student Lounge",
            )
        spots.forEach { (zone, label) ->
            assertEquals(
                "Buy request · \$15 · $label",
                buyRequestPreview(offer("o", zone = zone, priceCents = 1_500L)),
            )
        }
        assertEquals(
            "Offer accepted · \$15",
            buyRequestPreview(offer("o", status = OfferStatus.ACCEPTED, priceCents = 1_500L)),
        )
        assertEquals(
            "Offer declined · \$12.50",
            buyRequestPreview(offer("o", status = OfferStatus.DECLINED, priceCents = 1_250L)),
        )
    }

    @Test
    fun aLaterDecisionIsTheOfferActivityTime() {
        val sent = offer("o", createdAt = 10)
        assertEquals(10L, buyRequestActivityAt(sent))
        assertEquals(40L, buyRequestActivityAt(sent.copy(decidedAt = 40)))
        assertEquals(40L, buyRequestActivityAt(sent.copy(createdAt = 40, decidedAt = 10)))
    }

    @Test
    fun aNewerOfferSortsAheadOfAnOlderMessageAndTheReverse() {
        val thread = conversation("c")
        val message = Message("m", "c", "s", "Hello", createdAt = 10)
        val newerOffer = offer("o", createdAt = 20)
        assertEquals("Buy request · \$15 · Library Entrance", chatPreview(thread, listOf(message), listOf(newerOffer)).text)
        assertEquals(20L, chatPreview(thread, listOf(message), listOf(newerOffer)).at)

        val newerMessage = message.copy(createdAt = 30, body = "Later")
        assertEquals("Later", chatPreview(thread, listOf(newerMessage), listOf(newerOffer)).text)

        val quiet = conversation("quiet", lastMessageAt = 5)
        val byOffer =
            conversationsByRecentMessage(
                listOf(quiet, thread),
                mapOf("c" to listOf(message)),
                mapOf("c" to listOf(newerOffer)),
            )
        assertEquals(listOf("c", "quiet"), byOffer.map { it.id })

        val byMessage =
            conversationsByRecentMessage(
                listOf(thread, quiet),
                mapOf("c" to listOf(newerMessage)),
                mapOf("c" to listOf(newerOffer)),
            )
        assertEquals(listOf("c", "quiet"), byMessage.map { it.id })
    }

    @Test
    fun aNewerSummaryReplacesAStaleLoadedPreview() {
        val thread = conversation("c", lastMessageAt = 30).copy(lastMessageBody = "New text")
        val message = Message("m", "c", "s", "Hello", createdAt = 10)
        val preview = chatPreview(thread, listOf(message), emptyList())
        assertEquals("New text", preview.text)
        assertEquals(30L, preview.at)
    }

    @Test
    fun aPhotoWithoutTextPreviewsAsPhoto() {
        val thread = conversation("c")
        val photo =
            Message(
                "m",
                "c",
                "s",
                "",
                createdAt = 10,
                imageUrl = "https://photos.test/chat/s/11111111-1111-1111-1111-111111111111.jpg",
            )
        assertEquals("Photo", chatPreview(thread, listOf(photo), emptyList()).text)
        assertEquals("Look", chatPreview(thread, listOf(photo.copy(body = "Look")), emptyList()).text)
    }
}

private fun offer(
    id: String,
    createdAt: Long = 10L,
    zone: MeetupZone = MeetupZone.LIBRARY_ENTRANCE,
    priceCents: Long = 1_500L,
    status: OfferStatus = OfferStatus.PENDING,
) = BuyRequest(
    id = id,
    conversationId = "c",
    buyerId = "buyer",
    priceCents = priceCents,
    meetupZone = zone,
    status = status,
    createdAt = createdAt,
)

private fun conversation(
    id: String,
    lastMessageAt: Long = 1L,
) = Conversation(
    id = id,
    listingId = "listing",
    buyerId = "buyer",
    sellerId = "seller",
    createdAt = 1L,
    lastMessageAt = lastMessageAt,
)
