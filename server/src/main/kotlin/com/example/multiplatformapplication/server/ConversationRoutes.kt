package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.ApiError
import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.ChatEvent
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.MarkReadRequest
import com.example.multiplatformapplication.model.NewBuyRequest
import com.example.multiplatformapplication.model.NewConversation
import com.example.multiplatformapplication.model.NewMessage
import com.example.multiplatformapplication.model.OfferStatus
import com.example.multiplatformapplication.model.RequestStatus
import com.example.multiplatformapplication.model.decodeChatFrame
import com.example.multiplatformapplication.model.isOwnChatUpload
import com.example.multiplatformapplication.model.readBroadcastFrame
import com.example.multiplatformapplication.model.validateBuyRequest
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException

fun Route.conversationRoutes(
    store: StudentStore,
    clock: () -> Long,
    hub: ConversationHub,
) {
    post("/conversations") {
        val student = call.principal<StudentPrincipal>() ?: return@post call.respond(HttpStatusCode.Unauthorized)
        val body = call.receive<NewConversation>()
        val listingId = body.listingId?.takeIf { it.isNotBlank() }
        val requestId = body.requestId?.takeIf { it.isNotBlank() }
        if ((listingId == null) == (requestId == null)) {
            return@post call.respond(
                HttpStatusCode.BadRequest,
                ApiError("A conversation belongs to one listing or one request."),
            )
        }
        val buyerId: String
        val sellerId: String
        if (listingId != null) {
            val listing = store.listing(listingId)
            if (listing == null) return@post call.respond(HttpStatusCode.NotFound, ApiError("Listing not found."))
            if (listing.status != ListingStatus.ACTIVE) {
                return@post call.respond(
                    HttpStatusCode.Conflict,
                    ApiError("A conversation cannot be created from a sold or deleted listing."),
                )
            }
            if (listing.ownerId == student.userId) {
                return@post call.respond(HttpStatusCode.BadRequest, ApiError("Buyer and seller must be different students."))
            }
            buyerId = student.userId
            sellerId = listing.ownerId
        } else {
            val request = store.request(requestId!!)
            if (request == null) return@post call.respond(HttpStatusCode.NotFound, ApiError("Request not found."))
            val unavailable = request.status != RequestStatus.ACTIVE || request.expiresAt <= clock()
            if (unavailable) {
                return@post call.respond(
                    HttpStatusCode.Conflict,
                    ApiError("A conversation cannot be created from a closed, fulfilled, or expired request."),
                )
            }
            if (request.ownerId == student.userId) {
                return@post call.respond(HttpStatusCode.BadRequest, ApiError("Buyer and seller must be different students."))
            }
            buyerId = request.ownerId
            sellerId = student.userId
        }
        when (val opened = store.openConversation(listingId, requestId, buyerId, sellerId, clock())) {
            is OpenedConversation.Created -> call.respond(HttpStatusCode.Created, opened.conversation)
            is OpenedConversation.Existing -> call.respond(opened.conversation)
        }
    }

    get("/conversations") {
        val student = call.principal<StudentPrincipal>() ?: return@get call.respond(HttpStatusCode.Unauthorized)
        call.respond(store.conversationsFor(student.userId))
    }

    get("/conversations/{id}") {
        val conversation = participantConversation(store) ?: return@get
        call.respond(conversation)
    }

    post("/conversations/{id}/read") {
        val conversation = participantConversation(store) ?: return@post
        val student = call.principal<StudentPrincipal>() ?: return@post call.respond(HttpStatusCode.Unauthorized)
        val body = call.receive<MarkReadRequest>()
        if (body.at <= 0L) {
            return@post call.respond(HttpStatusCode.BadRequest, ApiError("Read cursor needs a time."))
        }
        val saved =
            runCatching { store.markRead(conversation.id, student.userId, body.at) }.getOrNull()
                ?: conversation
        val stored =
            if (student.userId == saved.buyerId) saved.buyerLastReadAt else saved.sellerLastReadAt
        hub.publishRead(conversation.id, student.userId, stored ?: body.at)
        call.respond(saved)
    }

    get("/conversations/{id}/messages") {
        val conversation = participantConversation(store) ?: return@get
        call.respond(store.messages(conversation.id))
    }

    post("/conversations/{id}/messages") {
        val conversation = participantConversation(store) ?: return@post
        val incoming = call.receive<NewMessage>()
        val student = call.principal<StudentPrincipal>() ?: return@post call.respond(HttpStatusCode.Unauthorized)
        val image = incoming.imageUrl?.takeIf { it.isNotBlank() }
        if (image != null && !isOwnChatUpload(store.photoBaseUrl(), student.userId, image)) {
            return@post call.respond(HttpStatusCode.BadRequest, ApiError("Send a photo from your camera or gallery."))
        }
        if (incoming.body.isBlank() && image == null) {
            return@post call.respond(HttpStatusCode.BadRequest, ApiError("Message text is required."))
        }
        val saved =
            try {
                store.addMessage(conversation.id, student.userId, incoming.body, clock(), image)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val message = if (image != null) "Could not save the photo." else "Could not send the message."
                return@post call.respond(HttpStatusCode.InternalServerError, ApiError(message))
            }
        if (saved == null) {
            call.respond(HttpStatusCode.NotFound, ApiError("Conversation not found."))
        } else {
            hub.publish(saved)
            call.respond(HttpStatusCode.Created, saved)
        }
    }

    get("/conversations/{id}/buy-requests") {
        val conversation = participantConversation(store) ?: return@get
        call.respond(store.buyRequests(conversation.id))
    }

    post("/conversations/{id}/buy-requests") {
        val conversation = participantConversation(store) ?: return@post
        val student = call.principal<StudentPrincipal>() ?: return@post call.respond(HttpStatusCode.Unauthorized)
        val body = call.receive<NewBuyRequest>()
        val draft =
            BuyRequest(
                id = "draft",
                conversationId = conversation.id,
                buyerId = student.userId,
                priceCents = body.priceCents,
                meetupZone = body.meetupZone,
                createdAt = 0L,
            )
        val invalid = validateBuyRequest(draft)
        if (invalid != null) return@post call.respond(HttpStatusCode.BadRequest, ApiError(invalid))
        val saved =
            store.addBuyRequest(
                conversationId = conversation.id,
                buyerId = student.userId,
                priceCents = body.priceCents,
                meetupZone = body.meetupZone,
                createdAt = clock(),
            )
        if (saved == null) {
            call.respond(HttpStatusCode.NotFound, ApiError("Conversation not found."))
        } else {
            hub.publish(saved)
            call.respond(HttpStatusCode.Created, saved)
        }
    }

    post("/conversations/{id}/buy-requests/{offerId}/accept") {
        decideBuyRequest(store, clock, hub, OfferStatus.ACCEPTED)
    }

    post("/conversations/{id}/buy-requests/{offerId}/reject") {
        decideBuyRequest(store, clock, hub, OfferStatus.DECLINED)
    }
}

private suspend fun RoutingContext.decideBuyRequest(
    store: StudentStore,
    clock: () -> Long,
    hub: ConversationHub,
    status: OfferStatus,
) {
    val conversation = participantConversation(store) ?: return
    val student = call.principal<StudentPrincipal>() ?: return call.respond(HttpStatusCode.Unauthorized)
    val offerId = call.parameters["offerId"]
    if (offerId.isNullOrBlank()) {
        return call.respond(HttpStatusCode.NotFound, ApiError("Buy Request not found."))
    }
    val existing = store.buyRequest(conversation.id, offerId)
    if (existing == null) {
        return call.respond(HttpStatusCode.NotFound, ApiError("Buy Request not found."))
    }
    if (student.userId == existing.buyerId) {
        return call.respond(
            HttpStatusCode.Forbidden,
            ApiError("Only the other student can accept or reject a Buy Request."),
        )
    }
    if (existing.status != OfferStatus.PENDING) {
        return call.respond(HttpStatusCode.Conflict, ApiError("This offer has already been decided."))
    }
    val saved = store.decideBuyRequest(conversation.id, offerId, status, clock())
    if (saved == null) {
        return call.respond(HttpStatusCode.Conflict, ApiError("This offer has already been decided."))
    }
    hub.publish(saved)
    call.respond(saved)
}

fun Route.conversationLiveRoute(
    store: StudentStore,
    clock: () -> Long,
    hub: ConversationHub,
) {
    webSocket("/conversations/{id}/live") {
        val token = call.request.queryParameters["token"]?.takeIf { it.isNotBlank() }
        val student = token?.let { store.findValidSession(hashSessionToken(it), clock()) }
        if (student == null) {
            close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Unauthorized"))
            return@webSocket
        }
        val conversation = call.parameters["id"]?.let { store.conversation(it) }
        if (conversation == null) {
            close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Conversation not found."))
            return@webSocket
        }
        if (conversation.buyerId != student.userId && conversation.sellerId != student.userId) {
            close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Forbidden"))
            return@webSocket
        }
        hub.join(conversation.id, this)
        val joined = store.conversation(conversation.id)
        if (joined != null) {
            val peerId = if (student.userId == joined.buyerId) joined.sellerId else joined.buyerId
            val peerRead = if (student.userId == joined.buyerId) joined.sellerLastReadAt else joined.buyerLastReadAt
            if (peerRead != null) send(Frame.Text(readBroadcastFrame(peerId, peerRead)))
        }
        try {
            for (frame in incoming) {
                if (frame !is Frame.Text) continue
                when (val event = runCatching { decodeChatFrame(frame.readText()) }.getOrNull()) {
                    is ChatEvent.Read -> {
                        val saved =
                            runCatching { store.markRead(conversation.id, student.userId, event.at) }.getOrNull()
                        val stored =
                            when {
                                saved == null -> event.at
                                student.userId == saved.buyerId -> saved.buyerLastReadAt ?: event.at
                                else -> saved.sellerLastReadAt ?: event.at
                            }
                        hub.publishRead(conversation.id, student.userId, stored)
                    }
                    else -> Unit
                }
            }
        } finally {
            hub.leave(conversation.id, this)
        }
    }
}

/** The conversation when the caller is one of its two students. Otherwise this responds and returns null. */
private suspend fun RoutingContext.participantConversation(store: StudentStore): Conversation? {
    val student = call.principal<StudentPrincipal>()
    if (student == null) {
        call.respond(HttpStatusCode.Unauthorized)
        return null
    }
    val existing = call.parameters["id"]?.let { store.conversation(it) }
    if (existing == null) {
        call.respond(HttpStatusCode.NotFound, ApiError("Conversation not found."))
        return null
    }
    if (existing.buyerId != student.userId && existing.sellerId != student.userId) {
        call.respond(
            HttpStatusCode.Forbidden,
            ApiError("Only the two students in this conversation can read or send messages."),
        )
        return null
    }
    return existing
}
