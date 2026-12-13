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
import com.example.multiplatformapplication.model.buyRequestPreview
import com.example.multiplatformapplication.model.messagePreview
import java.util.UUID

class InMemoryStudentStore : StudentStore {
    val students = mutableListOf<StoredStudent>()
    val sessions = mutableListOf<StoredSession>()
    private val listings = mutableListOf<Listing>()
    private val lock = Any()

    val savedPhotos = mutableMapOf<String, ByteArray>()

    override suspend fun savePhoto(
        path: String,
        jpeg: ByteArray,
    ): String =
        synchronized(lock) {
            savedPhotos[path] = jpeg
            "https://photos.test/$path"
        }

    override fun photoBaseUrl(): String = "https://photos.test/"

    override suspend fun users(): List<User> = synchronized(lock) { students.map { it.user } }

    override suspend fun listings(): List<Listing> =
        synchronized(lock) { listings.filter { it.status != ListingStatus.DELETED }.sortedByDescending { it.createdAt } }

    override suspend fun createListing(
        ownerId: String,
        listing: NewListing,
    ): Listing {
        val now = System.currentTimeMillis()
        val created =
            Listing(
                id = UUID.randomUUID().toString(),
                ownerId = ownerId,
                title = listing.title,
                description = listing.description,
                category = listing.category,
                condition = listing.condition,
                priceCents = listing.priceCents,
                courseCode = listing.courseCode,
                author = listing.author,
                releaseDate = listing.releaseDate,
                accessCodeUsed = listing.accessCodeUsed,
                photoUrls = listing.photoUrls,
                status = ListingStatus.ACTIVE,
                createdAt = now,
                updatedAt = now,
            )
        synchronized(lock) { listings += created }
        return created
    }

    override suspend fun listing(id: String): Listing? = synchronized(lock) { listings.find { it.id == id } }

    override suspend fun updateListing(
        id: String,
        listing: NewListing,
    ): Listing? =
        changeListing(id) {
            it.copy(
                title = listing.title,
                description = listing.description,
                category = listing.category,
                condition = listing.condition,
                priceCents = listing.priceCents,
                courseCode = listing.courseCode,
                author = listing.author,
                releaseDate = listing.releaseDate,
                accessCodeUsed = listing.accessCodeUsed,
                photoUrls = listing.photoUrls,
            )
        }

    override suspend fun setListingStatus(
        id: String,
        status: ListingStatus,
    ): Listing? = changeListing(id) { it.copy(status = status) }

    private fun changeListing(
        id: String,
        edit: (Listing) -> Listing,
    ): Listing? =
        synchronized(lock) {
            val index = listings.indexOfFirst { it.id == id }
            if (index < 0) return null
            edit(listings[index]).copy(updatedAt = System.currentTimeMillis()).also { listings[index] = it }
        }

    private val requestRows = mutableListOf<Request>()

    override suspend fun requests(): List<Request> = synchronized(lock) { requestRows.toList() }

    override suspend fun request(id: String): Request? = synchronized(lock) { requestRows.find { it.id == id } }

    override suspend fun createRequest(
        ownerId: String,
        request: NewRequest,
        expiresAt: Long,
    ): Request {
        val now = System.currentTimeMillis()
        val created =
            Request(
                id = UUID.randomUUID().toString(),
                ownerId = ownerId,
                title = request.title,
                description = request.description,
                courseCode = request.courseCode,
                maxBudgetCents = request.maxBudgetCents,
                neededBy = request.neededBy,
                expiresAt = expiresAt,
                createdAt = now,
                updatedAt = now,
            )
        synchronized(lock) { requestRows += created }
        return created
    }

    override suspend fun updateRequest(
        id: String,
        request: NewRequest,
        expiresAt: Long,
    ): Request? =
        change(id) {
            it.copy(
                title = request.title,
                description = request.description,
                courseCode = request.courseCode,
                maxBudgetCents = request.maxBudgetCents,
                neededBy = request.neededBy,
                expiresAt = expiresAt,
            )
        }

    override suspend fun expireRequests(nowMillis: Long): Int =
        synchronized(lock) {
            var changed = 0
            requestRows.replaceAll {
                if (it.status == RequestStatus.ACTIVE && it.expiresAt <= nowMillis) {
                    changed++
                    it.copy(status = RequestStatus.EXPIRED)
                } else {
                    it
                }
            }
            changed
        }

    override suspend fun setRequestStatus(
        id: String,
        status: RequestStatus,
    ): Request? = change(id) { it.copy(status = status) }

    override suspend fun deleteRequest(id: String) {
        synchronized(lock) { requestRows.removeAll { it.id == id } }
    }

    private val conversationRows = mutableListOf<Conversation>()
    private val messageRows = mutableListOf<Message>()
    private val buyRequestRows = mutableListOf<BuyRequest>()

    override suspend fun openConversation(
        listingId: String?,
        requestId: String?,
        buyerId: String,
        sellerId: String,
        now: Long,
    ): OpenedConversation =
        synchronized(lock) {
            val existing =
                conversationRows.find {
                    it.listingId == listingId &&
                        it.requestId == requestId &&
                        it.buyerId == buyerId &&
                        it.sellerId == sellerId
                }
            if (existing != null) return OpenedConversation.Existing(existing)
            val created =
                Conversation(
                    id = UUID.randomUUID().toString(),
                    listingId = listingId,
                    requestId = requestId,
                    buyerId = buyerId,
                    sellerId = sellerId,
                    createdAt = now,
                    lastMessageAt = now,
                )
            conversationRows += created
            OpenedConversation.Created(created)
        }

    override suspend fun conversationsFor(userId: String): List<Conversation> =
        synchronized(lock) {
            conversationRows
                .filter { it.buyerId == userId || it.sellerId == userId }
                .sortedByDescending { it.lastMessageAt }
        }

    override suspend fun conversation(id: String): Conversation? = synchronized(lock) { conversationRows.find { it.id == id } }

    override suspend fun markRead(
        conversationId: String,
        userId: String,
        at: Long,
    ): Conversation? =
        synchronized(lock) {
            val index = conversationRows.indexOfFirst { it.id == conversationId }
            if (index < 0) return null
            val current = conversationRows[index]
            val updated =
                when (userId) {
                    current.buyerId -> {
                        val seen = current.buyerLastReadAt ?: Long.MIN_VALUE
                        if (at <= seen) current else current.copy(buyerLastReadAt = at)
                    }
                    current.sellerId -> {
                        val seen = current.sellerLastReadAt ?: Long.MIN_VALUE
                        if (at <= seen) current else current.copy(sellerLastReadAt = at)
                    }
                    else -> return null
                }
            conversationRows[index] = updated
            updated
        }

    override suspend fun messages(conversationId: String): List<Message> =
        synchronized(lock) {
            messageRows.filter { it.conversationId == conversationId }.sortedBy { it.createdAt }
        }

    override suspend fun addMessage(
        conversationId: String,
        senderId: String,
        body: String,
        createdAt: Long,
        imageUrl: String?,
    ): Message? =
        synchronized(lock) {
            val index = conversationRows.indexOfFirst { it.id == conversationId }
            if (index < 0) return null
            val message =
                Message(
                    id = UUID.randomUUID().toString(),
                    conversationId = conversationId,
                    senderId = senderId,
                    body = body,
                    createdAt = createdAt,
                    imageUrl = imageUrl,
                )
            messageRows += message
            conversationRows[index] =
                conversationRows[index].copy(
                    lastMessageAt = createdAt,
                    lastMessageBody = messagePreview(body, imageUrl),
                )
            message
        }

    override suspend fun buyRequests(conversationId: String): List<BuyRequest> =
        synchronized(lock) {
            buyRequestRows.filter { it.conversationId == conversationId }.sortedBy { it.createdAt }
        }

    override suspend fun buyRequest(
        conversationId: String,
        id: String,
    ): BuyRequest? =
        synchronized(lock) {
            buyRequestRows.find { it.conversationId == conversationId && it.id == id }
        }

    override suspend fun addBuyRequest(
        conversationId: String,
        buyerId: String,
        priceCents: Long,
        meetupZone: MeetupZone,
        createdAt: Long,
    ): BuyRequest? =
        synchronized(lock) {
            val index = conversationRows.indexOfFirst { it.id == conversationId }
            if (index < 0) return null
            val created =
                BuyRequest(
                    id = UUID.randomUUID().toString(),
                    conversationId = conversationId,
                    buyerId = buyerId,
                    priceCents = priceCents,
                    meetupZone = meetupZone,
                    status = OfferStatus.PENDING,
                    createdAt = createdAt,
                )
            buyRequestRows += created
            stamp(index, createdAt, buyRequestPreview(created))
            created
        }

    override suspend fun decideBuyRequest(
        conversationId: String,
        id: String,
        status: OfferStatus,
        decidedAt: Long,
    ): BuyRequest? =
        synchronized(lock) {
            val index = buyRequestRows.indexOfFirst { it.conversationId == conversationId && it.id == id }
            if (index < 0) return null
            val current = buyRequestRows[index]
            if (current.status != OfferStatus.PENDING) return null
            val updated = current.copy(status = status, decidedAt = decidedAt)
            buyRequestRows[index] = updated
            val conversationIndex = conversationRows.indexOfFirst { it.id == conversationId }
            if (conversationIndex >= 0) stamp(conversationIndex, decidedAt, buyRequestPreview(updated))
            updated
        }

    private fun stamp(
        conversationIndex: Int,
        at: Long,
        body: String,
    ) {
        conversationRows[conversationIndex] =
            conversationRows[conversationIndex].copy(
                lastMessageAt = at,
                lastMessageBody = body,
            )
    }

    private fun change(
        id: String,
        edit: (Request) -> Request,
    ): Request? =
        synchronized(lock) {
            val index = requestRows.indexOfFirst { it.id == id }
            if (index < 0) return null
            edit(requestRows[index]).also { requestRows[index] = it }
        }

    override suspend fun findByEmail(email: String): StoredStudent? = synchronized(lock) { students.find { it.user.email == email } }

    override suspend fun insertStudent(
        firstName: String,
        lastName: String,
        email: String,
        passwordHash: String,
    ): User =
        synchronized(lock) {
            if (students.any { it.user.email == email }) throw DuplicateEmailException()
            val user =
                User(
                    id = UUID.randomUUID().toString(),
                    firstName = firstName,
                    lastName = lastName,
                    email = email,
                    createdAt = System.currentTimeMillis(),
                )
            students += StoredStudent(user, passwordHash)
            user
        }

    override suspend fun saveSession(
        tokenHash: String,
        userId: String,
        expiresAt: Long,
    ) {
        synchronized(lock) {
            sessions += StoredSession(tokenHash = tokenHash, userId = userId, expiresAt = expiresAt)
        }
    }

    override suspend fun findValidSession(
        tokenHash: String,
        nowMillis: Long,
    ): StudentPrincipal? =
        synchronized(lock) {
            val session = sessions.find { it.tokenHash == tokenHash } ?: return null
            if (session.expiresAt <= nowMillis) return null
            val student = students.find { it.user.id == session.userId } ?: return null
            StudentPrincipal(userId = student.user.id, user = student.user)
        }

    override suspend fun updateName(
        userId: String,
        firstName: String,
        lastName: String,
    ): User? =
        synchronized(lock) {
            val index = students.indexOfFirst { it.user.id == userId }
            if (index < 0) return@synchronized null
            val user = students[index].user.copy(firstName = firstName, lastName = lastName)
            students[index] = students[index].copy(user = user)
            user
        }

    override suspend fun updatePhoto(
        userId: String,
        photoUrl: String?,
    ): User? =
        synchronized(lock) {
            val index = students.indexOfFirst { it.user.id == userId }
            if (index < 0) return@synchronized null
            val user = students[index].user.copy(profilePhotoUrl = photoUrl)
            students[index] = students[index].copy(user = user)
            user
        }

    override suspend fun updatePassword(
        userId: String,
        passwordHash: String,
    ) {
        synchronized(lock) {
            val index = students.indexOfFirst { it.user.id == userId }
            if (index >= 0) students[index] = students[index].copy(passwordHash = passwordHash)
        }
    }

    override suspend fun deleteSession(tokenHash: String) {
        synchronized(lock) {
            sessions.removeAll { it.tokenHash == tokenHash }
        }
    }
}

data class StoredSession(
    val tokenHash: String,
    val userId: String,
    val expiresAt: Long,
)
