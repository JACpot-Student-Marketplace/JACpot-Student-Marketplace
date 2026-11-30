package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.ApiError
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.NewConversation
import com.example.multiplatformapplication.model.NewMessage
import com.example.multiplatformapplication.model.RequestStatus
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

    get("/conversations/{id}/messages") {
        val conversation = participantConversation(store) ?: return@get
        call.respond(store.messages(conversation.id))
    }

    post("/conversations/{id}/messages") {
        val conversation = participantConversation(store) ?: return@post
        val body = call.receive<NewMessage>().body
        if (body.isBlank()) return@post call.respond(HttpStatusCode.BadRequest, ApiError("Message text is required."))
        val student = call.principal<StudentPrincipal>() ?: return@post call.respond(HttpStatusCode.Unauthorized)
        val saved = store.addMessage(conversation.id, student.userId, body, clock())
        if (saved == null) {
            call.respond(HttpStatusCode.NotFound, ApiError("Conversation not found."))
        } else {
            hub.publish(saved)
            call.respond(HttpStatusCode.Created, saved)
        }
    }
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
        try {
            for (frame in incoming) {
                if (frame !is Frame.Text) continue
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
