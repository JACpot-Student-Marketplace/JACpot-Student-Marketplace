package com.example.multiplatformapplication.api

import com.example.multiplatformapplication.model.ApiError
import com.example.multiplatformapplication.model.AuthResponse
import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.ChangePasswordRequest
import com.example.multiplatformapplication.model.ChatEvent
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.ListingStatusUpdate
import com.example.multiplatformapplication.model.LoginRequest
import com.example.multiplatformapplication.model.MarkReadRequest
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.NewBuyRequest
import com.example.multiplatformapplication.model.NewConversation
import com.example.multiplatformapplication.model.NewListing
import com.example.multiplatformapplication.model.NewMessage
import com.example.multiplatformapplication.model.NewRequest
import com.example.multiplatformapplication.model.PhotoFolder
import com.example.multiplatformapplication.model.RegisterRequest
import com.example.multiplatformapplication.model.Request
import com.example.multiplatformapplication.model.RequestStatus
import com.example.multiplatformapplication.model.RequestStatusUpdate
import com.example.multiplatformapplication.model.UpdateNameRequest
import com.example.multiplatformapplication.model.UpdatePhotoRequest
import com.example.multiplatformapplication.model.UploadedPhoto
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.model.decodeChatFrame
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.delete
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class ApiException(
    message: String,
) : RuntimeException(message)

class JacpotApi(
    private val http: HttpClient,
    private val token: () -> String? = { null },
) : ConversationApi,
    ListingApi {
    override suspend fun users(): List<User> = http.get("/users").bodyOrThrow()

    override suspend fun listings(): List<Listing> = http.get("/listings").bodyOrThrow()

    override suspend fun createListing(listing: NewListing): Listing =
        http
            .post("/listings") {
                contentType(ContentType.Application.Json)
                setBody(listing)
            }.bodyOrThrow()

    override suspend fun updateListing(
        id: String,
        listing: NewListing,
    ): Listing =
        http
            .put("/listings/$id") {
                contentType(ContentType.Application.Json)
                setBody(listing)
            }.bodyOrThrow()

    override suspend fun setListingStatus(
        id: String,
        status: ListingStatus,
    ): Listing =
        http
            .put("/listings/$id/status") {
                contentType(ContentType.Application.Json)
                setBody(ListingStatusUpdate(status))
            }.bodyOrThrow()

    override suspend fun deleteListing(id: String) {
        http.delete("/listings/$id").requireSuccess()
    }

    suspend fun uploadPhoto(
        bytes: ByteArray,
        fileName: String,
        folder: PhotoFolder,
    ): String {
        val safeName = fileName.filter { it.isLetterOrDigit() || it in "._-" }.ifEmpty { "photo" }
        return http
            .submitFormWithBinaryData(
                url = "/uploads/${folder.path}",
                formData =
                    formData {
                        append("photo", bytes, Headers.build { append(HttpHeaders.ContentDisposition, "filename=\"$safeName\"") })
                    },
            ).bodyOrThrow<UploadedPhoto>()
            .url
    }

    suspend fun requests(): List<Request> = http.get("/requests").bodyOrThrow()

    suspend fun createRequest(request: NewRequest): Request =
        http
            .post("/requests") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.bodyOrThrow()

    suspend fun updateRequest(
        id: String,
        request: NewRequest,
    ): Request =
        http
            .put("/requests/$id") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.bodyOrThrow()

    suspend fun setRequestStatus(
        id: String,
        status: RequestStatus,
    ): Request =
        http
            .put("/requests/$id/status") {
                contentType(ContentType.Application.Json)
                setBody(RequestStatusUpdate(status))
            }.bodyOrThrow()

    suspend fun deleteRequest(id: String) {
        http.delete("/requests/$id").requireSuccess()
    }

    override suspend fun openConversation(request: NewConversation): Conversation =
        http
            .post("/conversations") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.bodyOrThrow()

    override suspend fun conversations(): List<Conversation> = http.get("/conversations").bodyOrThrow()

    suspend fun conversation(id: String): Conversation = http.get("/conversations/$id").bodyOrThrow()

    override suspend fun messages(conversationId: String): List<Message> = http.get("/conversations/$conversationId/messages").bodyOrThrow()

    override suspend fun sendMessage(
        conversationId: String,
        message: NewMessage,
    ): Message =
        http
            .post("/conversations/$conversationId/messages") {
                contentType(ContentType.Application.Json)
                setBody(message)
            }.bodyOrThrow()

    override suspend fun buyRequests(conversationId: String): List<BuyRequest> =
        http.get("/conversations/$conversationId/buy-requests").bodyOrThrow()

    override suspend fun sendBuyRequest(
        conversationId: String,
        request: NewBuyRequest,
    ): BuyRequest =
        http
            .post("/conversations/$conversationId/buy-requests") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.bodyOrThrow()

    override suspend fun acceptBuyRequest(
        conversationId: String,
        offerId: String,
    ): BuyRequest = http.post("/conversations/$conversationId/buy-requests/$offerId/accept").bodyOrThrow()

    override suspend fun rejectBuyRequest(
        conversationId: String,
        offerId: String,
    ): BuyRequest = http.post("/conversations/$conversationId/buy-requests/$offerId/reject").bodyOrThrow()

    /** Messages stored after this socket connects. Offer frames on the same socket are ignored here. */
    override fun liveMessages(conversationId: String): Flow<Message> =
        chatFrames(conversationId, emptyFlow()).mapNotNull { event -> (event as? ChatEvent.Text)?.message }

    override fun liveEvents(
        conversationId: String,
        outgoing: Flow<String>,
    ): Flow<ChatEvent> = chatFrames(conversationId, outgoing)

    override suspend fun markConversationRead(
        conversationId: String,
        at: Long,
    ) {
        http
            .post("/conversations/$conversationId/read") {
                contentType(ContentType.Application.Json)
                setBody(MarkReadRequest(at))
            }.requireSuccess()
    }

    private fun chatFrames(
        conversationId: String,
        framesToSend: Flow<String>,
    ): Flow<ChatEvent> =
        flow {
            val sessionToken = token()?.takeIf { it.isNotBlank() } ?: return@flow
            http.webSocket(
                path = "/conversations/$conversationId/live",
                request = { url.parameters.append("token", sessionToken) },
            ) {
                val sending =
                    launch {
                        framesToSend.collect { text -> send(Frame.Text(text)) }
                    }
                try {
                    for (frame in incoming) {
                        if (frame is Frame.Text) {
                            val event = runCatching { decodeChatFrame(frame.readText()) }.getOrNull() ?: continue
                            emit(event)
                        }
                    }
                } finally {
                    sending.cancel()
                }
            }
        }

    suspend fun register(request: RegisterRequest): User =
        http
            .post("/register") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.bodyOrThrow()

    suspend fun login(request: LoginRequest): AuthResponse =
        http
            .post("/login") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.bodyOrThrow()

    suspend fun changePassword(request: ChangePasswordRequest) {
        http
            .post("/password") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.requireSuccess()
    }

    suspend fun updateName(request: UpdateNameRequest): User =
        http
            .put("/me") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.bodyOrThrow()

    suspend fun updatePhoto(request: UpdatePhotoRequest): User =
        http
            .put("/me/photo") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.bodyOrThrow()

    suspend fun logout() {
        http.delete("/session").requireSuccess()
    }
}

fun createApiClient(
    baseUrl: String = apiBaseUrl(),
    token: () -> String? = { null },
    http: HttpClient = createPlatformHttpClient(),
): JacpotApi {
    val configured =
        http.config {
            install(WebSockets)
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            defaultRequest {
                url(baseUrl)
                token()?.let { header(HttpHeaders.Authorization, "Bearer $it") }
            }
        }
    return JacpotApi(configured, token)
}

private suspend inline fun <reified T> HttpResponse.bodyOrThrow(): T {
    requireSuccess()
    return body()
}

private suspend fun HttpResponse.requireSuccess() {
    if (status.isSuccess()) return
    val message =
        runCatching { Json.decodeFromString<ApiError>(bodyAsText()).error }.getOrNull()
            ?: "Could not reach JACpot. Try again."
    throw ApiException(message)
}
