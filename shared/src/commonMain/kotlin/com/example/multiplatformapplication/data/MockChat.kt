package com.example.multiplatformapplication.data

import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.Request
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.model.buyRequestActivityAt
import com.example.multiplatformapplication.model.buyRequestPreview
import com.example.multiplatformapplication.model.messagePreview

private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS

data class ChatHeader(
    val itemTitle: String,
    val itemKind: String,
    val otherStudentName: String,
)

fun mockConversations(now: Long): List<Conversation> =
    listOf(
        Conversation(
            id = "conv-mock-1",
            listingId = "mock-1",
            buyerId = MOCK_CURRENT_USER_ID,
            sellerId = "user-luca",
            createdAt = now - 5 * HOUR_MS,
            lastMessageAt = now - 30 * MINUTE_MS,
        ),
        Conversation(
            id = "conv-mock-req-1",
            requestId = "mock-req-1",
            buyerId = "user-chris",
            sellerId = MOCK_CURRENT_USER_ID,
            createdAt = now - 4 * HOUR_MS,
            lastMessageAt = now - 2 * HOUR_MS,
        ),
        Conversation(
            id = "conv-mock-4",
            listingId = "mock-4",
            buyerId = "user-talib",
            sellerId = MOCK_CURRENT_USER_ID,
            createdAt = now - 1 * HOUR_MS,
            lastMessageAt = now - 10 * MINUTE_MS,
        ),
    )

fun mockChatMessages(now: Long): List<Message> =
    listOf(
        message("msg-1", "conv-mock-1", MOCK_CURRENT_USER_ID, "Is the 8th edition still available?", now - 50 * MINUTE_MS),
        message("msg-2", "conv-mock-1", "user-luca", "Yes. Pickup at the library works for me.", now - 30 * MINUTE_MS),
        message("msg-3", "conv-mock-req-1", "user-chris", "Do you have a recent edition?", now - 3 * HOUR_MS),
        message("msg-4", "conv-mock-req-1", MOCK_CURRENT_USER_ID, "I do. The access code is already used.", now - 2 * HOUR_MS),
        message("msg-5", "conv-mock-4", "user-talib", "Is the lab coat still available?", now - 20 * MINUTE_MS),
        message("msg-6", "conv-mock-4", MOCK_CURRENT_USER_ID, "Yes, size M, worn for one semester.", now - 10 * MINUTE_MS),
    )

fun otherStudentId(
    conversation: Conversation,
    viewerId: String,
): String = if (conversation.buyerId == viewerId) conversation.sellerId else conversation.buyerId

fun studentName(
    userId: String,
    users: List<User>,
): String {
    val user = users.firstOrNull { it.id == userId } ?: return "Student"
    return "${user.firstName} ${user.lastName}"
}

fun chatHeader(
    conversation: Conversation,
    viewerId: String,
    users: List<User>,
    listings: List<Listing>,
    requests: List<Request>,
): ChatHeader {
    val listing = conversation.listingId?.let { id -> listings.firstOrNull { it.id == id } }
    val request = conversation.requestId?.let { id -> requests.firstOrNull { it.id == id } }
    val (title, kind) =
        when {
            listing != null -> listing.title to "Listing"
            request != null -> request.title to "Request"
            conversation.listingId != null -> "Listing" to "Listing"
            else -> "Request" to "Request"
        }
    return ChatHeader(
        itemTitle = title,
        itemKind = kind,
        otherStudentName = studentName(otherStudentId(conversation, viewerId), users),
    )
}

fun chatListingPhotoUrl(
    conversation: Conversation,
    listings: List<Listing>,
): String? {
    val listingId = conversation.listingId ?: return null
    return listings
        .firstOrNull { it.id == listingId }
        ?.photoUrls
        ?.firstOrNull()
        ?.takeIf { it.isNotBlank() }
}

data class ChatPreview(
    val text: String?,
    val at: Long,
)

/**
 * A thread with no preview is seen. A missing cursor counts as unseen, so a thread stays
 * dotted until it is opened.
 */
fun isUnseen(
    hasPreview: Boolean,
    activityAt: Long,
    readThrough: Long?,
): Boolean {
    if (!hasPreview) return false
    val seenThrough = readThrough ?: return true
    return activityAt > seenThrough
}

/**
 * The latest line in a thread, counting a loaded offer ahead of older text.
 * A server summary newer than that loaded line wins, so the inbox can show a message
 * that arrived after the thread was opened.
 */
fun chatPreview(
    conversation: Conversation,
    messages: List<Message>,
    buyRequests: List<BuyRequest>,
): ChatPreview {
    val latestMessage = messages.maxByOrNull { it.createdAt }
    val latestOffer = buyRequests.maxByOrNull { buyRequestActivityAt(it) }
    val messageAt = latestMessage?.createdAt
    val offerAt = latestOffer?.let { buyRequestActivityAt(it) }
    val loaded =
        when {
            latestMessage == null && latestOffer == null -> null
            latestOffer != null && (messageAt == null || offerAt!! >= messageAt) ->
                ChatPreview(buyRequestPreview(latestOffer), offerAt!!)
            else -> ChatPreview(messagePreview(latestMessage!!.body, latestMessage.imageUrl), messageAt!!)
        }
    val summaryBody = conversation.lastMessageBody?.takeIf { it.isNotBlank() }
    if (loaded == null) return ChatPreview(conversation.lastMessageBody, conversation.lastMessageAt)
    if (summaryBody != null && conversation.lastMessageAt > loaded.at) {
        return ChatPreview(summaryBody, conversation.lastMessageAt)
    }
    return loaded
}

/** Newest activity first. A message or offer loaded in this session counts even before the next refresh. */
fun conversationsByRecentMessage(
    conversations: List<Conversation>,
    messages: Map<String, List<Message>>,
    buyRequests: Map<String, List<BuyRequest>> = emptyMap(),
): List<Conversation> =
    conversations.sortedByDescending { conversation ->
        val latestMessage = messages[conversation.id]?.maxOfOrNull { it.createdAt }
        val latestOffer = buyRequests[conversation.id]?.maxOfOrNull { buyRequestActivityAt(it) }
        maxOf(conversation.lastMessageAt, latestMessage ?: 0L, latestOffer ?: 0L)
    }

private fun message(
    id: String,
    conversationId: String,
    senderId: String,
    body: String,
    createdAt: Long,
) = Message(
    id = id,
    conversationId = conversationId,
    senderId = senderId,
    body = body,
    createdAt = createdAt,
)
