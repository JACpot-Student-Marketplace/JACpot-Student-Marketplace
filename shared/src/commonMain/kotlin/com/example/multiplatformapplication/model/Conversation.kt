package com.example.multiplatformapplication.model

import kotlinx.serialization.Serializable

@Serializable
data class Conversation(
    val id: String,
    val listingId: String? = null,
    val requestId: String? = null,
    val buyerId: String,
    val sellerId: String,
    val createdAt: Long,
    val lastMessageAt: Long,
    val lastMessageBody: String? = null,
    val buyerLastReadAt: Long? = null,
    val sellerLastReadAt: Long? = null,
)

/** Body of open-conversation. Exactly one of the two ids is set. The server assigns buyer and seller. */
@Serializable
data class NewConversation(
    val listingId: String? = null,
    val requestId: String? = null,
)

/** How far this student has read in a conversation. */
@Serializable
data class MarkReadRequest(
    val at: Long,
)
