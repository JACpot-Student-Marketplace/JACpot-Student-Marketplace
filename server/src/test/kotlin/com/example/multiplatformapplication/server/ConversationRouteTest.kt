package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.AuthResponse
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.Request
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConversationRouteTest {
    @Test
    fun listingConversationKeepsTheOwnerAsSellerAndDoesNotDuplicate() =
        conversationTest {
            val ada = signIn("ada")
            val bob = signIn("bob")
            val listingId = createListing(ada)
            val first = send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$listingId"}""")
            assertEquals(HttpStatusCode.Created, first.status)
            val created = Json.decodeFromString<Conversation>(first.bodyAsText())
            assertEquals(bob.user.id, created.buyerId)
            assertEquals(ada.user.id, created.sellerId)
            assertEquals(listingId, created.listingId)

            val again = send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$listingId"}""")
            assertEquals(HttpStatusCode.OK, again.status)
            assertEquals(created.id, Json.decodeFromString<Conversation>(again.bodyAsText()).id)
        }

    @Test
    fun requestConversationKeepsTheRequesterAsBuyer() =
        conversationTest {
            val ada = signIn("ada")
            val bob = signIn("bob")
            val requestId = createRequest(ada.token)
            val response = send(HttpCall.Post, "/conversations", bob.token, """{"requestId":"$requestId"}""")
            val conversation = Json.decodeFromString<Conversation>(response.bodyAsText())
            assertEquals(ada.user.id, conversation.buyerId)
            assertEquals(bob.user.id, conversation.sellerId)
            assertEquals(requestId, conversation.requestId)
        }

    @Test
    fun participantsCanLoadAndSendButAThirdStudentAndAnonymousCannot() =
        conversationTest {
            val ada = signIn("ada")
            val bob = signIn("bob")
            val cara = signIn("cara")
            val listingId = createListing(ada)
            val opened = send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$listingId"}""")
            val conversation = Json.decodeFromString<Conversation>(opened.bodyAsText())
            val sent =
                send(
                    HttpCall.Post,
                    "/conversations/${conversation.id}/messages",
                    bob.token,
                    """{"body":"Is it still available?"}""",
                )
            assertEquals(HttpStatusCode.Created, sent.status)
            val message = Json.decodeFromString<Message>(sent.bodyAsText())
            assertEquals(bob.user.id, message.senderId)
            assertEquals("Is it still available?", message.body)
            assertTrue(message.createdAt > 0)

            assertEquals(HttpStatusCode.OK, send(HttpCall.Get, "/conversations/${conversation.id}", ada.token).status)
            val loaded = send(HttpCall.Get, "/conversations/${conversation.id}/messages", ada.token)
            assertEquals(message.id, Json.decodeFromString<List<Message>>(loaded.bodyAsText()).single().id)
            assertTrue(send(HttpCall.Get, "/conversations", ada.token).bodyAsText().contains(conversation.id))

            assertEquals(HttpStatusCode.Forbidden, send(HttpCall.Get, "/conversations/${conversation.id}", cara.token).status)
            assertEquals(
                HttpStatusCode.Forbidden,
                send(HttpCall.Get, "/conversations/${conversation.id}/messages", cara.token).status,
            )
            assertEquals(
                HttpStatusCode.Forbidden,
                send(HttpCall.Post, "/conversations/${conversation.id}/messages", cara.token, """{"body":"Hello"}""").status,
            )
            assertEquals(HttpStatusCode.Unauthorized, client.get("/conversations/${conversation.id}").status)
            assertEquals(HttpStatusCode.Unauthorized, client.post("/conversations/${conversation.id}/messages").status)
        }

    @Test
    fun blankMessageAndSelfOpenAreRejected() =
        conversationTest {
            val ada = signIn("ada")
            val bob = signIn("bob")
            val listingId = createListing(ada)
            val opened = send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$listingId"}""")
            val conversation = Json.decodeFromString<Conversation>(opened.bodyAsText())
            assertEquals(
                HttpStatusCode.BadRequest,
                send(HttpCall.Post, "/conversations/${conversation.id}/messages", bob.token, """{"body":"  "}""").status,
            )
            assertEquals(
                HttpStatusCode.BadRequest,
                send(HttpCall.Post, "/conversations", ada.token, """{"listingId":"$listingId"}""").status,
            )
            val requestId = createRequest(ada.token)
            assertEquals(
                HttpStatusCode.BadRequest,
                send(HttpCall.Post, "/conversations", ada.token, """{"requestId":"$requestId"}""").status,
            )
        }

    @Test
    fun inactiveItemsCannotStartAConversation() =
        conversationTest { store ->
            val ada = signIn("ada")
            val bob = signIn("bob")
            val soldId = createListing(ada)
            store.setListingStatus(soldId, ListingStatus.SOLD)
            assertEquals(HttpStatusCode.Conflict, send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$soldId"}""").status)

            val deletedId = createListing(ada)
            store.setListingStatus(deletedId, ListingStatus.DELETED)
            assertEquals(
                HttpStatusCode.Conflict,
                send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$deletedId"}""").status,
            )

            val closedId = createRequest(ada.token)
            send(HttpCall.Put, "/requests/$closedId/status", ada.token, """{"status":"CLOSED"}""")
            assertEquals(
                HttpStatusCode.Conflict,
                send(HttpCall.Post, "/conversations", bob.token, """{"requestId":"$closedId"}""").status,
            )

            val fulfilledId = createRequest(ada.token)
            send(HttpCall.Put, "/requests/$fulfilledId/status", ada.token, """{"status":"FULFILLED"}""")
            assertEquals(
                HttpStatusCode.Conflict,
                send(HttpCall.Post, "/conversations", bob.token, """{"requestId":"$fulfilledId"}""").status,
            )

            val expired =
                Json.decodeFromString<Request>(
                    send(
                        HttpCall.Post,
                        "/requests",
                        ada.token,
                        """{"title":"Old","description":"d","neededBy":1}""",
                    ).bodyAsText(),
                )
            assertEquals(
                HttpStatusCode.Conflict,
                send(HttpCall.Post, "/conversations", bob.token, """{"requestId":"${expired.id}"}""").status,
            )
        }
}

private enum class HttpCall { Get, Post, Put }

private fun conversationTest(block: suspend ApplicationTestBuilder.(InMemoryStudentStore) -> Unit) {
    val store = InMemoryStudentStore()
    testApplication {
        application { module(store, PasswordHasher(cost = 4)) }
        block(store)
    }
}

private suspend fun ApplicationTestBuilder.signIn(name: String): AuthResponse {
    val email = "$name@johnabbottcollege.net"
    client.post("/register") {
        contentType(ContentType.Application.Json)
        setBody("""{"firstName":"$name","lastName":"L","email":"$email","password":"pw-$name"}""")
    }
    val login =
        client.post("/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"$email","password":"pw-$name"}""")
        }
    return Json.decodeFromString(login.bodyAsText())
}

private suspend fun ApplicationTestBuilder.createListing(owner: AuthResponse): String {
    val response =
        send(
            HttpCall.Post,
            "/listings",
            owner.token,
            """{"ownerId":"${owner.user.id}","title":"Calc","description":"Book","category":"TEXTBOOKS","condition":"GOOD","priceCents":4000}""",
        )
    return Json.decodeFromString<Listing>(response.bodyAsText()).id
}

private suspend fun ApplicationTestBuilder.createRequest(token: String): String {
    val response =
        send(
            HttpCall.Post,
            "/requests",
            token,
            """{"title":"Calc textbook","description":"Any edition","maxBudgetCents":4000}""",
        )
    return Json.decodeFromString<Request>(response.bodyAsText()).id
}

private suspend fun ApplicationTestBuilder.send(
    method: HttpCall,
    path: String,
    token: String,
    json: String? = null,
): HttpResponse {
    val config: io.ktor.client.request.HttpRequestBuilder.() -> Unit = {
        header(HttpHeaders.Authorization, "Bearer $token")
        if (json != null) {
            contentType(ContentType.Application.Json)
            setBody(json)
        }
    }
    return when (method) {
        HttpCall.Get -> client.get(path, config)
        HttpCall.Post -> client.post(path, config)
        HttpCall.Put -> client.put(path, config)
    }
}
