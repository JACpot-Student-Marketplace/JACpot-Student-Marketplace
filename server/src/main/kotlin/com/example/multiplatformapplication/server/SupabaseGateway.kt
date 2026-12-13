package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.ItemCondition
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingCategory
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
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.util.UUID

class SupabaseGateway(
    supabaseUrl: String,
    secret: String,
) : StudentStore {
    private val rest = supabaseUrl.trimEnd('/') + "/rest/v1"
    private val storage = supabaseUrl.trimEnd('/') + "/storage/v1"
    private val http =
        HttpClient(CIO) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            defaultRequest {
                header(HttpHeaders.Authorization, "Bearer $secret")
                header("apikey", secret)
            }
        }

    override suspend fun users(): List<User> {
        val rows: List<UserRow> =
            http
                .get("$rest/users") {
                    parameter("select", PUBLIC_USER_COLUMNS)
                }.body()
        return rows.map { it.toUser() }
    }

    override suspend fun findByEmail(email: String): StoredStudent? {
        val response =
            http.get("$rest/users") {
                parameter("select", CREDENTIAL_COLUMNS)
                parameter("email", "eq.$email")
                parameter("limit", "1")
            }
        if (!response.status.isSuccess()) error("Could not look up user (${response.status.value})")
        val rows: List<CredentialRow> = response.body()
        return rows.firstOrNull()?.toStored()
    }

    override suspend fun insertStudent(
        firstName: String,
        lastName: String,
        email: String,
        passwordHash: String,
    ): User {
        val response =
            http.post("$rest/users") {
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(
                    UserInsert(
                        id = UUID.randomUUID().toString(),
                        firstName = firstName,
                        lastName = lastName,
                        email = email,
                        passwordHash = passwordHash,
                        createdAt = Instant.now().toString(),
                    ),
                )
            }
        if (response.status == HttpStatusCode.Conflict) {
            response.bodyAsText()
            throw DuplicateEmailException()
        }
        if (!response.status.isSuccess()) {
            val duplicate = response.bodyAsText().contains("23505")
            if (duplicate) throw DuplicateEmailException()
            error("Could not create user (${response.status.value})")
        }
        val rows: List<UserRow> = response.body()
        return rows.first().toUser()
    }

    override suspend fun saveSession(
        tokenHash: String,
        userId: String,
        expiresAt: Long,
    ) {
        val response =
            http.post("$rest/sessions") {
                contentType(ContentType.Application.Json)
                setBody(
                    SessionInsert(
                        tokenHash = tokenHash,
                        userId = userId,
                        expiresAt = Instant.ofEpochMilli(expiresAt).toString(),
                    ),
                )
            }
        response.bodyAsText()
        if (!response.status.isSuccess()) error("Could not save session (${response.status.value})")
    }

    override suspend fun findValidSession(
        tokenHash: String,
        nowMillis: Long,
    ): StudentPrincipal? {
        val response =
            http.get("$rest/sessions") {
                parameter("select", "user_id,expires_at")
                parameter("token_hash", "eq.$tokenHash")
                parameter("limit", "1")
            }
        if (!response.status.isSuccess()) error("Could not look up session (${response.status.value})")
        val row = response.body<List<SessionRow>>().firstOrNull() ?: return null
        val expiresMillis = runCatching { Instant.parse(row.expiresAt).toEpochMilli() }.getOrNull() ?: return null
        if (expiresMillis <= nowMillis) return null
        val user = findPublicUser(row.userId) ?: return null
        return StudentPrincipal(userId = user.id, user = user)
    }

    override suspend fun updatePassword(
        userId: String,
        passwordHash: String,
    ) {
        val response =
            http.patch("$rest/users") {
                parameter("id", "eq.$userId")
                contentType(ContentType.Application.Json)
                setBody(PasswordUpdate(passwordHash))
            }
        response.bodyAsText()
        if (!response.status.isSuccess()) error("Could not update password (${response.status.value})")
    }

    override suspend fun updateName(
        userId: String,
        firstName: String,
        lastName: String,
    ): User? {
        val response =
            http.patch("$rest/users") {
                parameter("id", "eq.$userId")
                parameter("select", PUBLIC_USER_COLUMNS)
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(NameUpdate(firstName, lastName))
            }
        if (!response.status.isSuccess()) error("Could not update name (${response.status.value})")
        return response.body<List<UserRow>>().firstOrNull()?.toUser()
    }

    override suspend fun updatePhoto(
        userId: String,
        photoUrl: String?,
    ): User? {
        val response =
            http.patch("$rest/users") {
                parameter("id", "eq.$userId")
                parameter("select", PUBLIC_USER_COLUMNS)
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(PhotoUpdate(photoUrl))
            }
        if (!response.status.isSuccess()) error("Could not update photo (${response.status.value})")
        return response.body<List<UserRow>>().firstOrNull()?.toUser()
    }

    override suspend fun deleteSession(tokenHash: String) {
        val response =
            http.delete("$rest/sessions") {
                parameter("token_hash", "eq.$tokenHash")
            }
        response.bodyAsText()
        if (!response.status.isSuccess()) error("Could not delete session (${response.status.value})")
    }

    override suspend fun listings(): List<Listing> {
        val response =
            http.get("$rest/listings") {
                parameter("select", LISTING_COLUMNS)
                parameter("status", "neq.DELETED")
                parameter("order", "created_at.desc")
            }
        if (!response.status.isSuccess()) error("Could not load listings (${response.status.value})")
        return response.body<List<ListingRow>>().map { it.toListing() }
    }

    override suspend fun createListing(
        ownerId: String,
        listing: NewListing,
    ): Listing {
        val response =
            http.post("$rest/listings") {
                parameter("select", "id")
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(listing.toInsert(ownerId))
            }
        if (!response.status.isSuccess()) error("Could not create listing (${response.status.value})")
        val id =
            response
                .body<List<JsonObject>>()
                .first()["id"]!!
                .toString()
                .trim('"')
        savePhotos(id, listing.photoUrls)
        return listing(id) ?: error("Could not load the new listing")
    }

    override suspend fun savePhoto(
        path: String,
        jpeg: ByteArray,
    ): String {
        val response =
            http.post("$storage/object/$PHOTO_BUCKET/$path") {
                contentType(ContentType.Image.JPEG)
                setBody(jpeg)
            }
        response.bodyAsText()
        if (!response.status.isSuccess()) error("Could not save photo (${response.status.value})")
        return "$storage/object/public/$PHOTO_BUCKET/$path"
    }

    override fun photoBaseUrl(): String = "$storage/object/public/$PHOTO_BUCKET/"

    override suspend fun updateListing(
        id: String,
        listing: NewListing,
    ): Listing? {
        val found =
            patchListing(
                id,
                buildJsonObject {
                    put("title", listing.title)
                    put("description", listing.description)
                    put("category", listing.category.name)
                    put("condition", listing.condition.name)
                    put("price_cents", listing.priceCents)
                    put("course_code", listing.courseCode)
                    put("author", listing.author)
                    put("release_date", listing.releaseDate)
                    put("access_code_used", listing.accessCodeUsed)
                },
            )
        if (!found) return null
        http.delete("$rest/listing_photos") { parameter("listing_id", "eq.$id") }.let {
            it.bodyAsText()
            if (!it.status.isSuccess()) error("Could not clear listing photos (${it.status.value})")
        }
        savePhotos(id, listing.photoUrls)
        return listing(id)
    }

    override suspend fun setListingStatus(
        id: String,
        status: ListingStatus,
    ): Listing? = if (patchListing(id, buildJsonObject { put("status", status.name) })) listing(id) else null

    private suspend fun patchListing(
        id: String,
        fields: JsonObject,
    ): Boolean {
        val response =
            http.patch("$rest/listings") {
                parameter("id", "eq.$id")
                parameter("select", "id")
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(JsonObject(fields + ("updated_at" to JsonPrimitive(Instant.now().toString()))))
            }
        if (!response.status.isSuccess()) error("Could not update listing (${response.status.value})")
        return response.body<List<JsonObject>>().isNotEmpty()
    }

    private suspend fun savePhotos(
        listingId: String,
        urls: List<String>,
    ) {
        if (urls.isEmpty()) return
        val response =
            http.post("$rest/listing_photos") {
                contentType(ContentType.Application.Json)
                setBody(urls.mapIndexed { index, url -> PhotoInsert(listingId, url, index + 1) })
            }
        response.bodyAsText()
        if (!response.status.isSuccess()) error("Could not save listing photos (${response.status.value})")
    }

    override suspend fun requests(): List<Request> {
        val response =
            http.get("$rest/requests") {
                parameter("select", REQUEST_COLUMNS)
                parameter("order", "created_at.desc")
            }
        if (!response.status.isSuccess()) error("Could not load requests (${response.status.value})")
        return response.body<List<RequestRow>>().map { it.toRequest() }
    }

    override suspend fun request(id: String): Request? {
        val response =
            http.get("$rest/requests") {
                parameter("select", REQUEST_COLUMNS)
                parameter("id", "eq.$id")
                parameter("limit", "1")
            }
        // A malformed id is a 400 from Postgres (invalid uuid); treat it as not found.
        if (response.status == HttpStatusCode.BadRequest) return null
        if (!response.status.isSuccess()) error("Could not load request (${response.status.value})")
        return response.body<List<RequestRow>>().firstOrNull()?.toRequest()
    }

    override suspend fun createRequest(
        ownerId: String,
        request: NewRequest,
        expiresAt: Long,
    ): Request {
        val response =
            http.post("$rest/requests") {
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(
                    RequestInsert(
                        ownerId = ownerId,
                        title = request.title,
                        description = request.description,
                        courseCode = request.courseCode,
                        maxBudgetCents = request.maxBudgetCents,
                        neededBy = request.neededBy?.let { Instant.ofEpochMilli(it).toString() },
                        expiresAt = Instant.ofEpochMilli(expiresAt).toString(),
                    ),
                )
            }
        if (!response.status.isSuccess()) error("Could not create request (${response.status.value})")
        return response.body<List<RequestRow>>().first().toRequest()
    }

    override suspend fun updateRequest(
        id: String,
        request: NewRequest,
        expiresAt: Long,
    ): Request? =
        patchRequest(
            id,
            // Explicit nulls so clearing course code, budget or date really clears the column.
            buildJsonObject {
                put("title", request.title)
                put("description", request.description)
                put("course_code", request.courseCode)
                put("max_budget_cents", request.maxBudgetCents)
                put("needed_by", request.neededBy?.let { Instant.ofEpochMilli(it).toString() })
                put("expires_at", Instant.ofEpochMilli(expiresAt).toString())
            },
        )

    override suspend fun setRequestStatus(
        id: String,
        status: RequestStatus,
    ): Request? = patchRequest(id, buildJsonObject { put("status", status.name) })

    override suspend fun expireRequests(nowMillis: Long): Int {
        val response =
            http.patch("$rest/requests") {
                parameter("status", "eq.ACTIVE")
                parameter("expires_at", "lte.${Instant.ofEpochMilli(nowMillis)}")
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(
                    buildJsonObject {
                        put("status", RequestStatus.EXPIRED.name)
                        put("updated_at", Instant.ofEpochMilli(nowMillis).toString())
                    },
                )
            }
        if (!response.status.isSuccess()) error("Could not expire requests (${response.status.value})")
        return response.body<List<RequestRow>>().size
    }

    override suspend fun deleteRequest(id: String) {
        val response = http.delete("$rest/requests") { parameter("id", "eq.$id") }
        response.bodyAsText()
        if (!response.status.isSuccess()) error("Could not delete request (${response.status.value})")
    }

    private suspend fun patchRequest(
        id: String,
        fields: JsonObject,
    ): Request? {
        val response =
            http.patch("$rest/requests") {
                parameter("id", "eq.$id")
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(JsonObject(fields + ("updated_at" to JsonPrimitive(Instant.now().toString()))))
            }
        if (!response.status.isSuccess()) error("Could not update request (${response.status.value})")
        return response.body<List<RequestRow>>().firstOrNull()?.toRequest()
    }

    private suspend fun findPublicUser(id: String): User? {
        val response =
            http.get("$rest/users") {
                parameter("select", PUBLIC_USER_COLUMNS)
                parameter("id", "eq.$id")
                parameter("limit", "1")
            }
        if (!response.status.isSuccess()) error("Could not look up user (${response.status.value})")
        return response.body<List<UserRow>>().firstOrNull()?.toUser()
    }

    override suspend fun listing(id: String): Listing? {
        val response =
            http.get("$rest/listings") {
                parameter("select", LISTING_COLUMNS)
                parameter("id", "eq.$id")
                parameter("limit", "1")
            }
        if (response.status == HttpStatusCode.BadRequest) return null
        if (!response.status.isSuccess()) error("Could not load listing (${response.status.value})")
        return response.body<List<ListingRow>>().firstOrNull()?.toListing()
    }

    override suspend fun openConversation(
        listingId: String?,
        requestId: String?,
        buyerId: String,
        sellerId: String,
        now: Long,
    ): OpenedConversation {
        findConversation(listingId, requestId, buyerId, sellerId)?.let { return OpenedConversation.Existing(it) }
        val response =
            http.post("$rest/conversations") {
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(
                    ConversationInsert(
                        listingId = listingId,
                        requestId = requestId,
                        buyerId = buyerId,
                        sellerId = sellerId,
                        createdAt = Instant.ofEpochMilli(now).toString(),
                        lastMessageAt = Instant.ofEpochMilli(now).toString(),
                    ),
                )
            }
        if (response.status == HttpStatusCode.Conflict) {
            val existing =
                findConversation(listingId, requestId, buyerId, sellerId)
                    ?: error("Could not load the conversation that already exists")
            return OpenedConversation.Existing(existing)
        }
        if (!response.status.isSuccess()) error("Could not create conversation (${response.status.value})")
        return OpenedConversation.Created(response.body<List<ConversationRow>>().first().toConversation())
    }

    override suspend fun conversationsFor(userId: String): List<Conversation> {
        val response =
            http.get("$rest/conversations") {
                parameter("select", CONVERSATION_COLUMNS)
                parameter("or", "(buyer_id.eq.$userId,seller_id.eq.$userId)")
                parameter("order", "last_message_at.desc")
            }
        if (!response.status.isSuccess()) error("Could not load conversations (${response.status.value})")
        return response.body<List<ConversationRow>>().map { it.toConversation() }
    }

    override suspend fun markRead(
        conversationId: String,
        userId: String,
        at: Long,
    ): Conversation? {
        val current = conversation(conversationId) ?: return null
        val column =
            when (userId) {
                current.buyerId -> "buyer_last_read_at"
                current.sellerId -> "seller_last_read_at"
                else -> return null
            }
        val seen = if (userId == current.buyerId) current.buyerLastReadAt else current.sellerLastReadAt
        if (seen != null && at <= seen) return current
        val response =
            http.patch("$rest/conversations") {
                parameter("id", "eq.$conversationId")
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put(column, Instant.ofEpochMilli(at).toString()) })
            }
        if (!response.status.isSuccess()) error("Could not update read cursor (${response.status.value})")
        return response.body<List<ConversationRow>>().firstOrNull()?.toConversation() ?: current
    }

    override suspend fun conversation(id: String): Conversation? {
        val response =
            http.get("$rest/conversations") {
                parameter("select", CONVERSATION_COLUMNS)
                parameter("id", "eq.$id")
                parameter("limit", "1")
            }
        if (response.status == HttpStatusCode.BadRequest) return null
        if (!response.status.isSuccess()) error("Could not load conversation (${response.status.value})")
        return response.body<List<ConversationRow>>().firstOrNull()?.toConversation()
    }

    override suspend fun messages(conversationId: String): List<Message> {
        val response =
            http.get("$rest/messages") {
                parameter("select", MESSAGE_COLUMNS)
                parameter("conversation_id", "eq.$conversationId")
                parameter("order", "created_at.asc")
            }
        if (!response.status.isSuccess()) error("Could not load messages (${response.status.value})")
        return response.body<List<MessageRow>>().map { it.toMessage() }
    }

    override suspend fun addMessage(
        conversationId: String,
        senderId: String,
        body: String,
        createdAt: Long,
        imageUrl: String?,
    ): Message? {
        if (conversation(conversationId) == null) return null
        val createdAtText = Instant.ofEpochMilli(createdAt).toString()
        val response =
            http.post("$rest/messages") {
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(MessageInsert(conversationId, senderId, body, createdAtText, imageUrl))
            }
        if (!response.status.isSuccess()) error("Could not send message (${response.status.value})")
        val saved = response.body<List<MessageRow>>().first().toMessage()
        touchConversation(conversationId, createdAtText, messagePreview(body, imageUrl))
        return saved
    }

    override suspend fun buyRequests(conversationId: String): List<BuyRequest> {
        val response =
            http.get("$rest/buy_requests") {
                parameter("select", BUY_REQUEST_COLUMNS)
                parameter("conversation_id", "eq.$conversationId")
                parameter("order", "created_at.asc")
            }
        if (!response.status.isSuccess()) error("Could not load buy requests (${response.status.value})")
        return response.body<List<BuyRequestRow>>().map { it.toBuyRequest() }
    }

    override suspend fun buyRequest(
        conversationId: String,
        id: String,
    ): BuyRequest? {
        val response =
            http.get("$rest/buy_requests") {
                parameter("select", BUY_REQUEST_COLUMNS)
                parameter("conversation_id", "eq.$conversationId")
                parameter("id", "eq.$id")
                parameter("limit", "1")
            }
        if (response.status == HttpStatusCode.BadRequest) return null
        if (!response.status.isSuccess()) error("Could not load buy request (${response.status.value})")
        return response.body<List<BuyRequestRow>>().firstOrNull()?.toBuyRequest()
    }

    override suspend fun addBuyRequest(
        conversationId: String,
        buyerId: String,
        priceCents: Long,
        meetupZone: MeetupZone,
        createdAt: Long,
    ): BuyRequest? {
        if (conversation(conversationId) == null) return null
        val createdAtText = Instant.ofEpochMilli(createdAt).toString()
        val response =
            http.post("$rest/buy_requests") {
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(
                    BuyRequestInsert(
                        conversationId = conversationId,
                        buyerId = buyerId,
                        priceCents = priceCents,
                        meetupZone = meetupZone,
                        createdAt = createdAtText,
                    ),
                )
            }
        if (!response.status.isSuccess()) error("Could not send buy request (${response.status.value})")
        val saved = response.body<List<BuyRequestRow>>().first().toBuyRequest()
        touchConversation(conversationId, createdAtText, buyRequestPreview(saved))
        return saved
    }

    override suspend fun decideBuyRequest(
        conversationId: String,
        id: String,
        status: OfferStatus,
        decidedAt: Long,
    ): BuyRequest? {
        val decidedAtText = Instant.ofEpochMilli(decidedAt).toString()
        val response =
            http.patch("$rest/buy_requests") {
                parameter("id", "eq.$id")
                parameter("conversation_id", "eq.$conversationId")
                parameter("status", "eq.${OfferStatus.PENDING.name}")
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(
                    buildJsonObject {
                        put("status", status.name)
                        put("decided_at", decidedAtText)
                    },
                )
            }
        if (!response.status.isSuccess()) error("Could not update buy request (${response.status.value})")
        val saved = response.body<List<BuyRequestRow>>().firstOrNull()?.toBuyRequest() ?: return null
        touchConversation(conversationId, decidedAtText, buyRequestPreview(saved))
        return saved
    }

    private suspend fun touchConversation(
        conversationId: String,
        atText: String,
        body: String,
    ) {
        val stamp =
            http.patch("$rest/conversations") {
                parameter("id", "eq.$conversationId")
                contentType(ContentType.Application.Json)
                setBody(
                    buildJsonObject {
                        put("last_message_at", atText)
                        put("last_message_body", body)
                    },
                )
            }
        if (!stamp.status.isSuccess()) error("Could not update conversation (${stamp.status.value})")
    }

    private suspend fun findConversation(
        listingId: String?,
        requestId: String?,
        buyerId: String,
        sellerId: String,
    ): Conversation? {
        val response =
            http.get("$rest/conversations") {
                parameter("select", CONVERSATION_COLUMNS)
                if (listingId != null) {
                    parameter("listing_id", "eq.$listingId")
                } else {
                    parameter("request_id", "eq.$requestId")
                }
                parameter("buyer_id", "eq.$buyerId")
                parameter("seller_id", "eq.$sellerId")
                parameter("limit", "1")
            }
        if (response.status == HttpStatusCode.BadRequest) return null
        if (!response.status.isSuccess()) error("Could not look up conversation (${response.status.value})")
        return response.body<List<ConversationRow>>().firstOrNull()?.toConversation()
    }
}

private const val PHOTO_BUCKET = "photos"

private const val PUBLIC_USER_COLUMNS =
    "id,first_name,last_name,email,profile_photo_url,created_at"

private const val CREDENTIAL_COLUMNS = "$PUBLIC_USER_COLUMNS,password_hash"

private const val LISTING_COLUMNS =
    "id,owner_id,title,description,category,condition,price_cents," +
        "course_code,author,release_date,access_code_used," +
        "status,created_at,updated_at,listing_photos(url,position)"

@Serializable
private data class UserRow(
    val id: String,
    @SerialName("first_name") val firstName: String,
    @SerialName("last_name") val lastName: String,
    val email: String,
    @SerialName("profile_photo_url") val profilePhotoUrl: String? = null,
    @SerialName("created_at") val createdAt: String,
) {
    fun toUser(): User =
        User(
            id = id,
            firstName = firstName,
            lastName = lastName,
            email = email,
            profilePhotoUrl = profilePhotoUrl,
            createdAt = Instant.parse(createdAt).toEpochMilli(),
        )
}

@Serializable
private data class CredentialRow(
    val id: String,
    @SerialName("first_name") val firstName: String,
    @SerialName("last_name") val lastName: String,
    val email: String,
    @SerialName("profile_photo_url") val profilePhotoUrl: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("password_hash") val passwordHash: String? = null,
) {
    fun toStored(): StoredStudent =
        StoredStudent(
            user =
                UserRow(
                    id = id,
                    firstName = firstName,
                    lastName = lastName,
                    email = email,
                    profilePhotoUrl = profilePhotoUrl,
                    createdAt = createdAt,
                ).toUser(),
            passwordHash = passwordHash,
        )
}

@Serializable
private data class UserInsert(
    val id: String,
    @SerialName("first_name") val firstName: String,
    @SerialName("last_name") val lastName: String,
    val email: String,
    @SerialName("password_hash") val passwordHash: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
private data class SessionInsert(
    @SerialName("token_hash") val tokenHash: String,
    @SerialName("user_id") val userId: String,
    @SerialName("expires_at") val expiresAt: String,
)

@Serializable
private data class SessionRow(
    @SerialName("user_id") val userId: String,
    @SerialName("expires_at") val expiresAt: String,
)

@Serializable
private data class NameUpdate(
    @SerialName("first_name") val firstName: String,
    @SerialName("last_name") val lastName: String,
)

@Serializable
private data class PhotoUpdate(
    @SerialName("profile_photo_url") val profilePhotoUrl: String?,
)

@Serializable
private data class PasswordUpdate(
    @SerialName("password_hash") val passwordHash: String,
)

private const val REQUEST_COLUMNS =
    "id,owner_id,title,description,course_code,max_budget_cents,needed_by,expires_at,status,created_at,updated_at"

@Serializable
private data class RequestInsert(
    @SerialName("owner_id") val ownerId: String,
    val title: String,
    val description: String,
    @SerialName("course_code") val courseCode: String? = null,
    @SerialName("max_budget_cents") val maxBudgetCents: Long? = null,
    @SerialName("needed_by") val neededBy: String? = null,
    @SerialName("expires_at") val expiresAt: String,
)

@Serializable
private data class RequestRow(
    val id: String,
    @SerialName("owner_id") val ownerId: String,
    val title: String,
    val description: String,
    @SerialName("course_code") val courseCode: String? = null,
    @SerialName("max_budget_cents") val maxBudgetCents: Long? = null,
    @SerialName("needed_by") val neededBy: String? = null,
    @SerialName("expires_at") val expiresAt: String,
    val status: RequestStatus,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
) {
    fun toRequest(): Request =
        Request(
            id = id,
            ownerId = ownerId,
            title = title,
            description = description,
            courseCode = courseCode,
            maxBudgetCents = maxBudgetCents,
            neededBy = neededBy?.let { Instant.parse(it).toEpochMilli() },
            expiresAt = Instant.parse(expiresAt).toEpochMilli(),
            status = status,
            createdAt = Instant.parse(createdAt).toEpochMilli(),
            updatedAt = Instant.parse(updatedAt).toEpochMilli(),
        )
}

@Serializable
private data class ListingInsert(
    @SerialName("owner_id") val ownerId: String,
    val title: String,
    val description: String,
    val category: ListingCategory,
    val condition: ItemCondition,
    @SerialName("price_cents") val priceCents: Long,
    @SerialName("course_code") val courseCode: String? = null,
    val author: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("access_code_used") val accessCodeUsed: Boolean? = null,
)

@Serializable
private data class ListingRow(
    val id: String,
    @SerialName("owner_id") val ownerId: String,
    val title: String,
    val description: String,
    val category: ListingCategory,
    val condition: ItemCondition,
    @SerialName("price_cents") val priceCents: Long,
    @SerialName("course_code") val courseCode: String? = null,
    val author: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("access_code_used") val accessCodeUsed: Boolean? = null,
    val status: ListingStatus,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("listing_photos") val photos: List<PhotoRow> = emptyList(),
) {
    fun toListing(): Listing =
        Listing(
            id = id,
            ownerId = ownerId,
            title = title,
            description = description,
            category = category,
            condition = condition,
            priceCents = priceCents,
            courseCode = courseCode,
            author = author,
            releaseDate = releaseDate,
            accessCodeUsed = accessCodeUsed,
            status = status,
            createdAt = Instant.parse(createdAt).toEpochMilli(),
            updatedAt = Instant.parse(updatedAt).toEpochMilli(),
            photoUrls = photos.sortedBy { it.position }.map { it.url },
        )
}

private fun NewListing.toInsert(ownerId: String): ListingInsert =
    ListingInsert(
        ownerId = ownerId,
        title = title,
        description = description,
        category = category,
        condition = condition,
        priceCents = priceCents,
        courseCode = courseCode,
        author = author,
        releaseDate = releaseDate,
        accessCodeUsed = accessCodeUsed,
    )

@Serializable
private data class PhotoRow(
    val url: String,
    val position: Int,
)

@Serializable
private data class PhotoInsert(
    @SerialName("listing_id") val listingId: String,
    val url: String,
    val position: Int,
)

private const val CONVERSATION_COLUMNS =
    "id,listing_id,request_id,buyer_id,seller_id,created_at,last_message_at,last_message_body,buyer_last_read_at,seller_last_read_at"

private const val MESSAGE_COLUMNS =
    "id,conversation_id,sender_id,body,created_at,image_url"

@Serializable
private data class ConversationInsert(
    @SerialName("listing_id") val listingId: String? = null,
    @SerialName("request_id") val requestId: String? = null,
    @SerialName("buyer_id") val buyerId: String,
    @SerialName("seller_id") val sellerId: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("last_message_at") val lastMessageAt: String,
)

@Serializable
private data class ConversationRow(
    val id: String,
    @SerialName("listing_id") val listingId: String? = null,
    @SerialName("request_id") val requestId: String? = null,
    @SerialName("buyer_id") val buyerId: String,
    @SerialName("seller_id") val sellerId: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("last_message_at") val lastMessageAt: String,
    @SerialName("last_message_body") val lastMessageBody: String? = null,
    @SerialName("buyer_last_read_at") val buyerLastReadAt: String? = null,
    @SerialName("seller_last_read_at") val sellerLastReadAt: String? = null,
) {
    fun toConversation(): Conversation =
        Conversation(
            id = id,
            listingId = listingId,
            requestId = requestId,
            buyerId = buyerId,
            sellerId = sellerId,
            createdAt = Instant.parse(createdAt).toEpochMilli(),
            lastMessageAt = Instant.parse(lastMessageAt).toEpochMilli(),
            lastMessageBody = lastMessageBody,
            buyerLastReadAt = buyerLastReadAt?.let { Instant.parse(it).toEpochMilli() },
            sellerLastReadAt = sellerLastReadAt?.let { Instant.parse(it).toEpochMilli() },
        )
}

@Serializable
private data class MessageInsert(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("image_url") val imageUrl: String? = null,
)

private const val BUY_REQUEST_COLUMNS =
    "id,conversation_id,buyer_id,price_cents,meetup_zone,status,created_at,decided_at"

@Serializable
private data class BuyRequestInsert(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("buyer_id") val buyerId: String,
    @SerialName("price_cents") val priceCents: Long,
    @SerialName("meetup_zone") val meetupZone: MeetupZone,
    val status: OfferStatus = OfferStatus.PENDING,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
private data class BuyRequestRow(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("buyer_id") val buyerId: String,
    @SerialName("price_cents") val priceCents: Long,
    @SerialName("meetup_zone") val meetupZone: MeetupZone,
    val status: OfferStatus,
    @SerialName("created_at") val createdAt: String,
    @SerialName("decided_at") val decidedAt: String? = null,
) {
    fun toBuyRequest(): BuyRequest =
        BuyRequest(
            id = id,
            conversationId = conversationId,
            buyerId = buyerId,
            priceCents = priceCents,
            meetupZone = meetupZone,
            status = status,
            createdAt = Instant.parse(createdAt).toEpochMilli(),
            decidedAt = decidedAt?.let { Instant.parse(it).toEpochMilli() },
        )
}

@Serializable
private data class MessageRow(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("image_url") val imageUrl: String? = null,
) {
    fun toMessage(): Message =
        Message(
            id = id,
            conversationId = conversationId,
            senderId = senderId,
            body = body,
            createdAt = Instant.parse(createdAt).toEpochMilli(),
            imageUrl = imageUrl,
        )
}
