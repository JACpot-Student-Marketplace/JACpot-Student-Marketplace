package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.ApiError
import com.example.multiplatformapplication.model.MAX_PHOTO_BYTES
import com.example.multiplatformapplication.model.PhotoFolder
import com.example.multiplatformapplication.model.UploadedPhoto
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.auth.principal
import io.ktor.server.request.contentLength
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.post
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray
import java.util.UUID

// Room for the multipart wrapper around the photo itself.
private const val FORM_OVERHEAD = 64 * 1024
private const val TOO_BIG = "Photos must be 10 MB or smaller."

/** Signed-in students upload one photo per call; the server shrinks it, stores it, and answers with its link. */
fun Route.uploadRoutes(store: StudentStore) {
    post("/uploads/{folder}") {
        val student = call.principal<StudentPrincipal>() ?: return@post call.respond(HttpStatusCode.Unauthorized)
        val folder =
            PhotoFolder.entries.firstOrNull { it.path == call.parameters["folder"] }
                ?: return@post call.respond(HttpStatusCode.NotFound, ApiError("Unknown upload folder."))
        if ((call.request.contentLength() ?: 0) > MAX_PHOTO_BYTES + FORM_OVERHEAD) {
            return@post call.respond(HttpStatusCode.PayloadTooLarge, ApiError(TOO_BIG))
        }
        val bytes = receivePhoto() ?: return@post call.respond(HttpStatusCode.BadRequest, ApiError("Attach a photo."))
        if (bytes.size > MAX_PHOTO_BYTES) return@post call.respond(HttpStatusCode.PayloadTooLarge, ApiError(TOO_BIG))
        // shortcut: iPhone HEIC and WebP photos are refused because Java's ImageIO only reads JPEG and PNG.
        val jpeg =
            shrinkPhoto(bytes)
                ?: return@post call.respond(HttpStatusCode.BadRequest, ApiError("Use a JPEG or PNG photo."))
        // The server names the file, so students can never overwrite someone else's photo.
        val url = store.savePhoto("${folder.path}/${student.userId}/${UUID.randomUUID()}.jpg", jpeg)
        call.respond(HttpStatusCode.Created, UploadedPhoto(url))
    }
}

/** The first file in the form, read up to one byte past the limit so an oversize file is caught. */
private suspend fun RoutingContext.receivePhoto(): ByteArray? {
    var photo: ByteArray? = null
    call.receiveMultipart(formFieldLimit = (MAX_PHOTO_BYTES + FORM_OVERHEAD).toLong()).forEachPart { part ->
        if (part is PartData.FileItem && photo == null) {
            photo = part.provider().readRemaining(MAX_PHOTO_BYTES + 1L).readByteArray()
        }
        part.dispose()
    }
    return photo
}
