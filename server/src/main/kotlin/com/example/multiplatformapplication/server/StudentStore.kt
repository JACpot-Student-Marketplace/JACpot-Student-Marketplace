package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.MeetupZone
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.NewListing
import com.example.multiplatformapplication.model.NewRequest
import com.example.multiplatformapplication.model.OfferStatus
import com.example.multiplatformapplication.model.Request
import com.example.multiplatformapplication.model.RequestStatus
import com.example.multiplatformapplication.model.User

data class StoredStudent(
    val user: User,
    val passwordHash: String?,
)

data class StudentPrincipal(
    val userId: String,
    val user: User,
)

class DuplicateEmailException : RuntimeException()

/** Created means this call inserted the row. Existing means that item and pair were already stored. */
sealed interface OpenedConversation {
    val conversation: Conversation

    data class Created(
        override val conversation: Conversation,
    ) : OpenedConversation

    data class Existing(
        override val conversation: Conversation,
    ) : OpenedConversation
}

interface StudentStore {
    suspend fun users(): List<User>

    suspend fun listings(): List<Listing>

    suspend fun createListing(
        ownerId: String,
        listing: NewListing,
    ): Listing

    suspend fun listing(id: String): Listing?

    suspend fun updateListing(
        id: String,
        listing: NewListing,
    ): Listing?

    suspend fun setListingStatus(
        id: String,
        status: ListingStatus,
    ): Listing?

    suspend fun openConversation(
        listingId: String?,
        requestId: String?,
        buyerId: String,
        sellerId: String,
        now: Long,
    ): OpenedConversation

    suspend fun conversationsFor(userId: String): List<Conversation>

    suspend fun conversation(id: String): Conversation?

    /** Moves this student's read cursor forward. Returns null when they are not in the conversation. */
    suspend fun markRead(
        conversationId: String,
        userId: String,
        at: Long,
    ): Conversation?

    suspend fun messages(conversationId: String): List<Message>

    suspend fun addMessage(
        conversationId: String,
        senderId: String,
        body: String,
        createdAt: Long,
        imageUrl: String? = null,
    ): Message?

    suspend fun buyRequests(conversationId: String): List<BuyRequest>

    suspend fun buyRequest(
        conversationId: String,
        id: String,
    ): BuyRequest?

    suspend fun addBuyRequest(
        conversationId: String,
        buyerId: String,
        priceCents: Long,
        meetupZone: MeetupZone,
        createdAt: Long,
    ): BuyRequest?

    /** Updates a pending offer. Returns null when it is missing or already decided. */
    suspend fun decideBuyRequest(
        conversationId: String,
        id: String,
        status: OfferStatus,
        decidedAt: Long,
    ): BuyRequest?

    suspend fun requests(): List<Request>

    suspend fun request(id: String): Request?

    suspend fun createRequest(
        ownerId: String,
        request: NewRequest,
        expiresAt: Long,
    ): Request

    suspend fun updateRequest(
        id: String,
        request: NewRequest,
        expiresAt: Long,
    ): Request?

    /** Marks active requests whose expiry has passed as expired; returns how many changed. */
    suspend fun expireRequests(nowMillis: Long): Int

    suspend fun setRequestStatus(
        id: String,
        status: RequestStatus,
    ): Request?

    suspend fun deleteRequest(id: String)

    suspend fun findByEmail(email: String): StoredStudent?

    suspend fun insertStudent(
        firstName: String,
        lastName: String,
        email: String,
        passwordHash: String,
    ): User

    suspend fun saveSession(
        tokenHash: String,
        userId: String,
        expiresAt: Long,
    )

    suspend fun findValidSession(
        tokenHash: String,
        nowMillis: Long,
    ): StudentPrincipal?

    suspend fun updatePassword(
        userId: String,
        passwordHash: String,
    )

    suspend fun deleteSession(tokenHash: String)

    suspend fun updateName(
        userId: String,
        firstName: String,
        lastName: String,
    ): User?

    suspend fun updatePhoto(
        userId: String,
        photoUrl: String?,
    ): User?

    suspend fun savePhoto(
        path: String,
        jpeg: ByteArray,
    ): String

    /** Public URL prefix for [savePhoto], with a trailing slash. Chat files sit under `chat/{userId}/`. */
    fun photoBaseUrl(): String
}
