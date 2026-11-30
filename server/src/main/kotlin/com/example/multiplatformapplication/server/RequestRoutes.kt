package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.ApiError
import com.example.multiplatformapplication.model.NewRequest
import com.example.multiplatformapplication.model.Request
import com.example.multiplatformapplication.model.RequestStatus
import com.example.multiplatformapplication.model.RequestStatusUpdate
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put

private const val REQUEST_TTL_MILLIS: Long = 30L * 24 * 60 * 60 * 1000

/** Expires at the needed-by date, or 30 days after posting when that is later or unset. */
internal fun expiryFor(
    request: NewRequest,
    postedAt: Long,
): Long = minOf(request.neededBy ?: Long.MAX_VALUE, postedAt + REQUEST_TTL_MILLIS)

/** Browse is open to every signed-in student; every change is owner-only. */
fun Route.requestRoutes(
    store: StudentStore,
    clock: () -> Long,
) {
    get("/requests") { call.respond(store.requests()) }

    post("/requests") {
        val student = call.principal<StudentPrincipal>() ?: return@post call.respond(HttpStatusCode.Unauthorized)
        val body = call.receive<NewRequest>().trimmed()
        requestError(body)?.let { return@post call.respond(HttpStatusCode.BadRequest, ApiError(it)) }
        val now = clock()
        call.respond(HttpStatusCode.Created, store.createRequest(student.userId, body, expiryFor(body, now)))
    }

    put("/requests/{id}") {
        val existing = ownedRequest(store) ?: return@put
        val body = call.receive<NewRequest>().trimmed()
        requestError(body)?.let { return@put call.respond(HttpStatusCode.BadRequest, ApiError(it)) }
        respondUpdated(store.updateRequest(existing.id, body, expiryFor(body, existing.createdAt)))
    }

    put("/requests/{id}/status") {
        val existing = ownedRequest(store) ?: return@put
        val status = call.receive<RequestStatusUpdate>().status
        // Expiry belongs to the expiry job, not to the owner.
        if (status == RequestStatus.EXPIRED) {
            return@put call.respond(HttpStatusCode.BadRequest, ApiError("Requests expire on their own."))
        }
        respondUpdated(store.setRequestStatus(existing.id, status))
    }

    delete("/requests/{id}") {
        val existing = ownedRequest(store) ?: return@delete
        store.deleteRequest(existing.id)
        call.respond(HttpStatusCode.NoContent)
    }
}

/** The request in the path if the caller owns it; otherwise responds 401/404/403 and returns null. */
private suspend fun RoutingContext.ownedRequest(store: StudentStore): Request? {
    val student = call.principal<StudentPrincipal>()
    if (student == null) {
        call.respond(HttpStatusCode.Unauthorized)
        return null
    }
    val existing = call.parameters["id"]?.let { store.request(it) }
    if (existing == null) {
        call.respond(HttpStatusCode.NotFound, ApiError("Request not found."))
        return null
    }
    if (existing.ownerId != student.userId) {
        call.respond(HttpStatusCode.Forbidden, ApiError("Only the owner can change this request."))
        return null
    }
    return existing
}

private suspend fun RoutingContext.respondUpdated(updated: Request?) {
    if (updated == null) call.respond(HttpStatusCode.NotFound, ApiError("Request not found.")) else call.respond(updated)
}

private fun NewRequest.trimmed() =
    copy(title = title.trim(), description = description.trim(), courseCode = courseCode?.trim()?.ifEmpty { null })

private fun requestError(request: NewRequest): String? =
    when {
        request.title.isEmpty() -> "Title is required."
        request.description.isEmpty() -> "Description is required."
        request.maxBudgetCents?.let { it < 0 } == true -> "Budget cannot be negative."
        else -> null
    }
