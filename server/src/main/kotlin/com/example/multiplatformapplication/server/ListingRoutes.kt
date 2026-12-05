package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.ApiError
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.ListingStatusUpdate
import com.example.multiplatformapplication.model.NewListing
import com.example.multiplatformapplication.model.validateNewListing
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

/** Browse is open to every signed-in student; every change is owner-only. The owner always comes from the session. */
fun Route.listingRoutes(store: StudentStore) {
    get("/listings") { call.respond(store.listings()) }

    get("/listings/{id}") {
        val listing =
            call.parameters["id"]?.let { store.listing(it) }?.takeIf { it.status != ListingStatus.DELETED }
                ?: return@get call.respond(HttpStatusCode.NotFound, ApiError("Listing not found."))
        call.respond(listing)
    }

    post("/listings") {
        val student = call.principal<StudentPrincipal>() ?: return@post call.respond(HttpStatusCode.Unauthorized)
        val body = call.receive<NewListing>().trimmed()
        listingError(body)?.let { return@post call.respond(HttpStatusCode.BadRequest, ApiError(it)) }
        call.respond(HttpStatusCode.Created, store.createListing(student.userId, body))
    }

    put("/listings/{id}") {
        val existing = ownedListing(store) ?: return@put
        if (existing.status != ListingStatus.ACTIVE) {
            return@put call.respond(HttpStatusCode.Conflict, ApiError("Sold listings cannot be edited."))
        }
        val body = call.receive<NewListing>().trimmed()
        listingError(body)?.let { return@put call.respond(HttpStatusCode.BadRequest, ApiError(it)) }
        respondUpdated(store.updateListing(existing.id, body))
    }

    put("/listings/{id}/status") {
        val existing = ownedListing(store) ?: return@put
        val status = call.receive<ListingStatusUpdate>().status
        // Removing goes through DELETE so there is one way to do it.
        if (status == ListingStatus.DELETED) {
            return@put call.respond(HttpStatusCode.BadRequest, ApiError("Use delete to remove a listing."))
        }
        respondUpdated(store.setListingStatus(existing.id, status))
    }

    // Soft delete: the row stays so conversations about it still load.
    delete("/listings/{id}") {
        val existing = ownedListing(store) ?: return@delete
        store.setListingStatus(existing.id, ListingStatus.DELETED)
        call.respond(HttpStatusCode.NoContent)
    }
}

/** The listing in the path if the caller owns it; otherwise responds 401/404/403 and returns null. Deleted counts as not found. */
private suspend fun RoutingContext.ownedListing(store: StudentStore): Listing? {
    val student = call.principal<StudentPrincipal>()
    if (student == null) {
        call.respond(HttpStatusCode.Unauthorized)
        return null
    }
    val existing = call.parameters["id"]?.let { store.listing(it) }?.takeIf { it.status != ListingStatus.DELETED }
    if (existing == null) {
        call.respond(HttpStatusCode.NotFound, ApiError("Listing not found."))
        return null
    }
    if (existing.ownerId != student.userId) {
        call.respond(HttpStatusCode.Forbidden, ApiError("Only the owner can change this listing."))
        return null
    }
    return existing
}

private suspend fun RoutingContext.respondUpdated(updated: Listing?) {
    if (updated == null) call.respond(HttpStatusCode.NotFound, ApiError("Listing not found.")) else call.respond(updated)
}

private fun NewListing.trimmed() =
    copy(
        title = title.trim(),
        description = description.trim(),
        courseCode = courseCode?.trim()?.ifEmpty { null },
        author = author?.trim()?.ifEmpty { null },
        releaseDate = releaseDate?.trim()?.ifEmpty { null },
        photoUrls = photoUrls.map { it.trim() }.filter { it.isNotEmpty() },
    )

private fun listingError(listing: NewListing): String? = validateNewListing(listing).firstOrNull()
