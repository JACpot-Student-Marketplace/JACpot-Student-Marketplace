package com.example.multiplatformapplication

import com.example.multiplatformapplication.data.MOCK_CURRENT_USER_ID
import com.example.multiplatformapplication.data.chatHeader
import com.example.multiplatformapplication.data.mockChatMessages
import com.example.multiplatformapplication.data.mockConversations
import com.example.multiplatformapplication.data.mockListings
import com.example.multiplatformapplication.data.mockRequests
import com.example.multiplatformapplication.data.mockUsers
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.validateConversation
import com.example.multiplatformapplication.ui.screens.shouldShowSoldListingNotice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChatHeaderTest {
    private val now = 1_700_000_000_000L
    private val conversations = mockConversations(now)
    private val messages = mockChatMessages(now)
    private val listings = mockListings(now)
    private val requests = mockRequests(now)

    @Test
    fun openingEachSampleConversationShowsItsMessagesAndHeader() {
        assertThread(
            conversationId = "conv-mock-1",
            itemTitle = "Calculus Textbook",
            itemKind = "Listing",
            otherStudent = "Luca M.",
            firstMessage = "Is the 8th edition still available?",
        )
        assertThread(
            conversationId = "conv-mock-req-1",
            itemTitle = "Calculus I textbook",
            itemKind = "Request",
            otherStudent = "Chris C.",
            firstMessage = "Do you have a recent edition?",
        )
        assertThread(
            conversationId = "conv-mock-4",
            itemTitle = "Lab Coat",
            itemKind = "Listing",
            otherStudent = "Talib A.",
            firstMessage = "Is the lab coat still available?",
        )
    }

    @Test
    fun soldNoticeOnlyShowsForASoldListing() {
        assertTrue(shouldShowSoldListingNotice(listings.first { it.status == ListingStatus.SOLD }))
        assertFalse(shouldShowSoldListingNotice(listings.first { it.status == ListingStatus.ACTIVE }))
        assertFalse(shouldShowSoldListingNotice(null))
    }

    private fun assertThread(
        conversationId: String,
        itemTitle: String,
        itemKind: String,
        otherStudent: String,
        firstMessage: String,
    ) {
        val conversation = conversations.first { it.id == conversationId }
        assertTrue(validateConversation(conversation).isEmpty())
        val header = chatHeader(conversation, MOCK_CURRENT_USER_ID, mockUsers, listings, requests)
        assertEquals(itemTitle, header.itemTitle)
        assertEquals(itemKind, header.itemKind)
        assertEquals(otherStudent, header.otherStudentName)
        val thread = messages.filter { it.conversationId == conversationId }
        assertTrue(thread.size >= 2)
        assertEquals(firstMessage, thread.first().body)
        assertTrue(thread.all { it.conversationId == conversationId })
    }
}
