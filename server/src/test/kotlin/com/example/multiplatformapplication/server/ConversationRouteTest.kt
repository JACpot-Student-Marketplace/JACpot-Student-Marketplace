package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.api.JacpotApi
import com.example.multiplatformapplication.model.ApiError
import com.example.multiplatformapplication.model.AuthResponse
import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.ChatEvent
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.MAX_OFFER_CENTS
import com.example.multiplatformapplication.model.MeetupZone
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.NewMessage
import com.example.multiplatformapplication.model.OfferStatus
import com.example.multiplatformapplication.model.Request
import com.example.multiplatformapplication.model.buyRequestPreview
import com.example.multiplatformapplication.model.decodeChatFrame
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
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
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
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
            assertEquals(HttpStatusCode.Created, response.status)
            assertEquals(ada.user.id, conversation.buyerId)
            assertEquals(bob.user.id, conversation.sellerId)
            assertEquals(requestId, conversation.requestId)

            val again = send(HttpCall.Post, "/conversations", bob.token, """{"requestId":"$requestId"}""")
            assertEquals(HttpStatusCode.OK, again.status)
            assertEquals(conversation.id, Json.decodeFromString<Conversation>(again.bodyAsText()).id)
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
            val listed =
                Json.decodeFromString<List<Conversation>>(
                    send(HttpCall.Get, "/conversations", ada.token).bodyAsText(),
                )
            assertEquals("Is it still available?", listed.single { it.id == conversation.id }.lastMessageBody)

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
    fun aChatUploadIsStoredAndAPastedLinkIsRejected() =
        conversationTest {
            val ada = signIn("ada")
            val bob = signIn("bob")
            val listingId = createListing(ada)
            val opened = send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$listingId"}""")
            val conversation = Json.decodeFromString<Conversation>(opened.bodyAsText())
            val upload = "https://photos.test/chat/${bob.user.id}/11111111-1111-1111-1111-111111111111.jpg"
            val saved =
                send(
                    HttpCall.Post,
                    "/conversations/${conversation.id}/messages",
                    bob.token,
                    """{"body":"","imageUrl":"$upload"}""",
                )
            assertEquals(HttpStatusCode.Created, saved.status)
            val message = Json.decodeFromString<Message>(saved.bodyAsText())
            assertEquals("", message.body)
            assertEquals(upload, message.imageUrl)
            assertEquals("Photo", apiFor(bob.token).conversation(conversation.id).lastMessageBody)

            val pasted =
                send(
                    HttpCall.Post,
                    "/conversations/${conversation.id}/messages",
                    bob.token,
                    """{"body":"","imageUrl":"https://example.com/a.png"}""",
                )
            assertEquals(HttpStatusCode.BadRequest, pasted.status)
            assertEquals(
                "Send a photo from your camera or gallery.",
                Json.decodeFromString<ApiError>(pasted.bodyAsText()).error,
            )
            val someoneElse = "https://photos.test/chat/${ada.user.id}/11111111-1111-1111-1111-111111111111.jpg"
            assertEquals(
                HttpStatusCode.BadRequest,
                send(
                    HttpCall.Post,
                    "/conversations/${conversation.id}/messages",
                    bob.token,
                    """{"body":"","imageUrl":"$someoneElse"}""",
                ).status,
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

    @Test
    fun participantsReceiveTheStoredMessageLiveAndHistoryIsOldestFirst() {
        var now = 1_700_000_000_000L
        val store = InMemoryStudentStore()
        testApplication {
            application {
                module(store, PasswordHasher(cost = 4)) {
                    now += 1_000
                    now
                }
            }
            val sockets = createClient { install(WebSockets) }
            val ada = signIn("ada")
            val bob = signIn("bob")
            val listingId = createListing(ada)
            val opened = send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$listingId"}""")
            val conversation = Json.decodeFromString<Conversation>(opened.bodyAsText())
            val adaSocket = sockets.webSocketSession("/conversations/${conversation.id}/live?token=${ada.token}")
            val bobSocket = sockets.webSocketSession("/conversations/${conversation.id}/live?token=${bob.token}")

            assertEquals(
                HttpStatusCode.BadRequest,
                send(HttpCall.Post, "/conversations/${conversation.id}/messages", bob.token, """{"body":"  "}""").status,
            )
            val first =
                Json.decodeFromString<Message>(
                    send(
                        HttpCall.Post,
                        "/conversations/${conversation.id}/messages",
                        bob.token,
                        """{"body":"Is it still available?"}""",
                    ).bodyAsText(),
                )
            val second =
                Json.decodeFromString<Message>(
                    send(
                        HttpCall.Post,
                        "/conversations/${conversation.id}/messages",
                        ada.token,
                        """{"body":"Yes."}""",
                    ).bodyAsText(),
                )

            val adaFrames = listOf(receiveMessage(adaSocket), receiveMessage(adaSocket))
            val bobFrames = listOf(receiveMessage(bobSocket), receiveMessage(bobSocket))
            assertEquals(listOf(first, second), adaFrames)
            assertEquals(listOf(first, second), bobFrames)

            val loaded =
                Json.decodeFromString<List<Message>>(
                    send(HttpCall.Get, "/conversations/${conversation.id}/messages", ada.token).bodyAsText(),
                )
            assertEquals(listOf(first.body, second.body), loaded.map { it.body })
            assertTrue(loaded[0].createdAt < loaded[1].createdAt)
            adaSocket.close()
            bobSocket.close()
        }
    }

    @Test
    fun aReadFrameIsStoredAndBroadcast() {
        val store = InMemoryStudentStore()
        testApplication {
            application { module(store, PasswordHasher(cost = 4)) }
            val sockets = createClient { install(WebSockets) }
            val ada = signIn("ada")
            val bob = signIn("bob")
            val listingId = createListing(ada)
            val opened = send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$listingId"}""")
            val conversation = Json.decodeFromString<Conversation>(opened.bodyAsText())
            val adaSocket = sockets.webSocketSession("/conversations/${conversation.id}/live?token=${ada.token}")
            val bobSocket = sockets.webSocketSession("/conversations/${conversation.id}/live?token=${bob.token}")

            bobSocket.send(Frame.Text("""{"type":"read","at":50}"""))
            val read =
                assertIs<ChatEvent.Read>(
                    decodeChatFrame(withTimeout(5_000) { (adaSocket.incoming.receive() as Frame.Text).readText() }),
                )
            assertEquals(bob.user.id, read.userId)
            assertEquals(50L, read.at)
            val stored =
                Json.decodeFromString<Conversation>(
                    send(HttpCall.Get, "/conversations/${conversation.id}", ada.token).bodyAsText(),
                )
            assertEquals(50L, stored.buyerLastReadAt)
            adaSocket.close()
            bobSocket.close()
        }
    }

    @Test
    fun aReadPostIsStoredAndBroadcast() {
        val store = InMemoryStudentStore()
        testApplication {
            application { module(store, PasswordHasher(cost = 4)) }
            val sockets = createClient { install(WebSockets) }
            val ada = signIn("ada")
            val bob = signIn("bob")
            val listingId = createListing(ada)
            val opened = send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$listingId"}""")
            val conversation = Json.decodeFromString<Conversation>(opened.bodyAsText())
            val adaSocket = sockets.webSocketSession("/conversations/${conversation.id}/live?token=${ada.token}")

            val marked =
                send(
                    HttpCall.Post,
                    "/conversations/${conversation.id}/read",
                    bob.token,
                    """{"at":80}""",
                )
            assertEquals(HttpStatusCode.OK, marked.status)
            val read =
                assertIs<ChatEvent.Read>(
                    decodeChatFrame(withTimeout(5_000) { (adaSocket.incoming.receive() as Frame.Text).readText() }),
                )
            assertEquals(bob.user.id, read.userId)
            assertEquals(80L, read.at)
            adaSocket.close()
        }
    }

    @Test
    fun aThirdStudentCannotReceiveLiveMessages() {
        val store = InMemoryStudentStore()
        testApplication {
            application { module(store, PasswordHasher(cost = 4)) }
            val sockets = createClient { install(WebSockets) }
            val ada = signIn("ada")
            val bob = signIn("bob")
            val cara = signIn("cara")
            val listingId = createListing(ada)
            val opened = send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$listingId"}""")
            val conversation = Json.decodeFromString<Conversation>(opened.bodyAsText())

            val adaSocket = sockets.webSocketSession("/conversations/${conversation.id}/live?token=${ada.token}")
            val caraSocket = sockets.webSocketSession("/conversations/${conversation.id}/live?token=${cara.token}")
            val missing = sockets.webSocketSession("/conversations/missing-conversation/live?token=${ada.token}")
            val anonymous = sockets.webSocketSession("/conversations/${conversation.id}/live")

            val rejected = caraSocket.closeReason.await()
            assertEquals("Forbidden", rejected?.message)
            assertEquals(CloseReason.Codes.VIOLATED_POLICY.code, rejected?.code)
            assertEquals("Conversation not found.", missing.closeReason.await()?.message)
            assertEquals("Unauthorized", anonymous.closeReason.await()?.message)

            send(
                HttpCall.Post,
                "/conversations/${conversation.id}/messages",
                bob.token,
                """{"body":"Hello"}""",
            )
            assertEquals("Hello", receiveMessage(adaSocket).body)
            adaSocket.close()
        }
    }

    @Test
    fun jacpotApiLoadsHistoryAndDecodesLiveFramesForParticipantsOnly() {
        var now = 1_700_000_000_000L
        val store = InMemoryStudentStore()
        testApplication {
            application {
                module(store, PasswordHasher(cost = 4)) {
                    now += 1_000
                    now
                }
            }
            val ada = signIn("ada")
            val bob = signIn("bob")
            val cara = signIn("cara")
            val listingId = createListing(ada)
            val opened = send(HttpCall.Post, "/conversations", bob.token, """{"listingId":"$listingId"}""")
            val conversation = Json.decodeFromString<Conversation>(opened.bodyAsText())
            val adaApi = apiFor(ada.token)
            val bobApi = apiFor(bob.token)
            val caraApi = apiFor(cara.token)

            val first = bobApi.sendMessage(conversation.id, NewMessage("Is it still available?"))
            val loaded = adaApi.messages(conversation.id)
            assertEquals(listOf(first), loaded)

            val received = mutableListOf<Message>()
            val outsider = mutableListOf<Message>()
            coroutineScope {
                val listening =
                    launch {
                        adaApi.liveMessages(conversation.id).collect { received += it }
                    }
                val rejected =
                    launch {
                        try {
                            caraApi.liveMessages(conversation.id).collect { outsider += it }
                        } catch (_: Throwable) {
                        }
                    }
                delay(300)
                val second = adaApi.sendMessage(conversation.id, NewMessage("Yes."))
                withTimeout(5_000) {
                    while (received.none { it.id == second.id }) delay(20)
                }
                assertEquals(second, received.single { it.id == second.id })
                delay(300)
                assertTrue(outsider.isEmpty())
                val history = adaApi.messages(conversation.id)
                assertEquals(listOf(first.body, second.body), history.map { it.body })
                assertTrue(history[0].createdAt < history[1].createdAt)
                listening.cancel()
                rejected.cancel()
            }
        }
    }

    @Test
    fun theBuyerCanSendEveryMeetupZoneIncludingFreeAndTheCeiling() =
        timedConversationTest {
            val ada = signIn("ada")
            val bob = signIn("bob")
            val conversation = openedListingChat(ada, bob)
            val zones =
                listOf(
                    MeetupZone.LIBRARY_ENTRANCE to 0L,
                    MeetupZone.STEWART_CAFETERIA to MAX_OFFER_CENTS,
                    MeetupZone.AME_ENTRANCE to 150L,
                    MeetupZone.CASGRAIN_LOUNGE to 1_250L,
                )
            val saved =
                zones.map { (zone, cents) ->
                    val response = send(HttpCall.Post, offers(conversation.id), bob.token, offerJson(cents, zone))
                    assertEquals(HttpStatusCode.Created, response.status)
                    Json.decodeFromString<BuyRequest>(response.bodyAsText())
                }
            assertEquals(zones.map { it.first }, saved.map { it.meetupZone })
            assertEquals(zones.map { it.second }, saved.map { it.priceCents })
            assertTrue(saved.all { it.buyerId == bob.user.id && it.status == OfferStatus.PENDING && it.decidedAt == null })
            val listed =
                Json.decodeFromString<List<Conversation>>(
                    send(HttpCall.Get, "/conversations", bob.token).bodyAsText(),
                )
            assertEquals(buyRequestPreview(saved.last()), listed.single { it.id == conversation.id }.lastMessageBody)
        }

    @Test
    fun eitherParticipantCanSendAndAThirdStudentOrAnonymousCallerCannot() =
        timedConversationTest {
            val ada = signIn("ada")
            val bob = signIn("bob")
            val cara = signIn("cara")
            val conversation = openedListingChat(ada, bob)
            val library = offerJson(100L, MeetupZone.LIBRARY_ENTRANCE)
            val fromSeller = send(HttpCall.Post, offers(conversation.id), ada.token, library)
            assertEquals(HttpStatusCode.Created, fromSeller.status)
            assertEquals(ada.user.id, Json.decodeFromString<BuyRequest>(fromSeller.bodyAsText()).buyerId)
            assertEquals(
                HttpStatusCode.Forbidden,
                send(HttpCall.Post, offers(conversation.id), cara.token, library).status,
            )
            assertEquals(
                HttpStatusCode.Unauthorized,
                client
                    .post(offers(conversation.id)) {
                        contentType(ContentType.Application.Json)
                        setBody(library)
                    }.status,
            )
            assertEquals(
                "Offer price must be zero or greater.",
                errorOf(send(HttpCall.Post, offers(conversation.id), bob.token, offerJson(-1L, MeetupZone.LIBRARY_ENTRANCE))),
            )
            assertEquals(
                "Price must be $10,000 or less.",
                errorOf(
                    send(
                        HttpCall.Post,
                        offers(conversation.id),
                        bob.token,
                        offerJson(MAX_OFFER_CENTS + 1, MeetupZone.LIBRARY_ENTRANCE),
                    ),
                ),
            )
        }

    @Test
    fun onARequestThePosterIsTheBuyerAndTheOtherStudentIsTheSeller() =
        timedConversationTest {
            val ada = signIn("ada")
            val bob = signIn("bob")
            val requestId = createRequest(ada.token)
            val opened = send(HttpCall.Post, "/conversations", bob.token, """{"requestId":"$requestId"}""")
            val conversation = Json.decodeFromString<Conversation>(opened.bodyAsText())
            assertEquals(ada.user.id, conversation.buyerId)
            assertEquals(bob.user.id, conversation.sellerId)
            val library = offerJson(500L, MeetupZone.LIBRARY_ENTRANCE)
            val fromSeller = send(HttpCall.Post, offers(conversation.id), bob.token, library)
            assertEquals(HttpStatusCode.Created, fromSeller.status)
            assertEquals(bob.user.id, Json.decodeFromString<BuyRequest>(fromSeller.bodyAsText()).buyerId)
            val sent = send(HttpCall.Post, offers(conversation.id), ada.token, library)
            assertEquals(HttpStatusCode.Created, sent.status)
            assertEquals(ada.user.id, Json.decodeFromString<BuyRequest>(sent.bodyAsText()).buyerId)
        }

    @Test
    fun onlyTheTwoParticipantsLoadOffersOldestFirst() =
        timedConversationTest {
            val ada = signIn("ada")
            val bob = signIn("bob")
            val cara = signIn("cara")
            val conversation = openedListingChat(ada, bob)
            val first = postOffer(conversation.id, bob.token, 100L, MeetupZone.LIBRARY_ENTRANCE)
            val second = postOffer(conversation.id, bob.token, 200L, MeetupZone.AME_ENTRANCE)
            val loaded =
                Json.decodeFromString<List<BuyRequest>>(
                    send(HttpCall.Get, offers(conversation.id), ada.token).bodyAsText(),
                )
            assertEquals(listOf(first.id, second.id), loaded.map { it.id })
            assertTrue(loaded[0].createdAt < loaded[1].createdAt)
            assertEquals(
                HttpStatusCode.Forbidden,
                send(HttpCall.Get, offers(conversation.id), cara.token).status,
            )
            assertEquals(HttpStatusCode.Unauthorized, client.get(offers(conversation.id)).status)
        }

    @Test
    fun theSellerCanDecideAndASecondDecisionIsRejected() =
        timedConversationTest {
            val ada = signIn("ada")
            val bob = signIn("bob")
            val cara = signIn("cara")
            val conversation = openedListingChat(ada, bob)
            val offer = postOffer(conversation.id, bob.token, 1_500L, MeetupZone.STEWART_CAFETERIA)
            assertEquals(
                "Only the other student can accept or reject a Buy Request.",
                errorOf(send(HttpCall.Post, decide(conversation.id, offer.id, "accept"), bob.token)),
            )
            assertEquals(
                HttpStatusCode.Forbidden,
                send(HttpCall.Post, decide(conversation.id, offer.id, "accept"), cara.token).status,
            )
            assertEquals(
                "Buy Request not found.",
                errorOf(send(HttpCall.Post, decide(conversation.id, "missing", "accept"), ada.token)),
            )
            val accepted =
                Json.decodeFromString<BuyRequest>(
                    send(HttpCall.Post, decide(conversation.id, offer.id, "accept"), ada.token).bodyAsText(),
                )
            assertEquals(OfferStatus.ACCEPTED, accepted.status)
            assertTrue(accepted.decidedAt != null && accepted.decidedAt!! > offer.createdAt)
            assertEquals(
                "This offer has already been decided.",
                errorOf(send(HttpCall.Post, decide(conversation.id, offer.id, "reject"), ada.token)),
            )

            val another = postOffer(conversation.id, bob.token, 900L, MeetupZone.CASGRAIN_LOUNGE)
            val declined =
                Json.decodeFromString<BuyRequest>(
                    send(HttpCall.Post, decide(conversation.id, another.id, "reject"), ada.token).bodyAsText(),
                )
            assertEquals(OfferStatus.DECLINED, declined.status)
            val fromSeller = postOffer(conversation.id, ada.token, 400L, MeetupZone.LIBRARY_ENTRANCE)
            assertEquals(
                "Only the other student can accept or reject a Buy Request.",
                errorOf(send(HttpCall.Post, decide(conversation.id, fromSeller.id, "accept"), ada.token)),
            )
            val acceptedByBuyer =
                Json.decodeFromString<BuyRequest>(
                    send(HttpCall.Post, decide(conversation.id, fromSeller.id, "accept"), bob.token).bodyAsText(),
                )
            assertEquals(OfferStatus.ACCEPTED, acceptedByBuyer.status)
            assertEquals(ada.user.id, acceptedByBuyer.buyerId)
            val listed =
                Json.decodeFromString<List<Conversation>>(
                    send(HttpCall.Get, "/conversations", ada.token).bodyAsText(),
                )
            assertEquals(buyRequestPreview(acceptedByBuyer), listed.single { it.id == conversation.id }.lastMessageBody)
        }

    @Test
    fun bothParticipantsReceiveTheOfferLiveAndAThirdStudentDoesNot() {
        var now = 1_700_000_000_000L
        val store = InMemoryStudentStore()
        testApplication {
            application {
                module(store, PasswordHasher(cost = 4)) {
                    now += 1_000
                    now
                }
            }
            val sockets = createClient { install(WebSockets) }
            val ada = signIn("ada")
            val bob = signIn("bob")
            val cara = signIn("cara")
            val conversation = openedListingChat(ada, bob)
            val adaSocket = sockets.webSocketSession("/conversations/${conversation.id}/live?token=${ada.token}")
            val bobSocket = sockets.webSocketSession("/conversations/${conversation.id}/live?token=${bob.token}")
            val caraSocket = sockets.webSocketSession("/conversations/${conversation.id}/live?token=${cara.token}")
            val rejected = caraSocket.closeReason.await()
            assertEquals("Forbidden", rejected?.message)

            val saved = postOffer(conversation.id, bob.token, 1_500L, MeetupZone.LIBRARY_ENTRANCE)
            assertEquals(saved, receiveOffer(adaSocket))
            assertEquals(saved, receiveOffer(bobSocket))
            adaSocket.close()
            bobSocket.close()
        }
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

private fun timedConversationTest(block: suspend ApplicationTestBuilder.(InMemoryStudentStore) -> Unit) {
    var now = 1_700_000_000_000L
    val store = InMemoryStudentStore()
    testApplication {
        application {
            module(store, PasswordHasher(cost = 4)) {
                now += 1_000
                now
            }
        }
        block(store)
    }
}

private suspend fun ApplicationTestBuilder.openedListingChat(
    seller: AuthResponse,
    buyer: AuthResponse,
): Conversation {
    val listingId = createListing(seller)
    val opened = send(HttpCall.Post, "/conversations", buyer.token, """{"listingId":"$listingId"}""")
    return Json.decodeFromString(opened.bodyAsText())
}

private fun offers(conversationId: String) = "/conversations/$conversationId/buy-requests"

private fun decide(
    conversationId: String,
    offerId: String,
    action: String,
) = "/conversations/$conversationId/buy-requests/$offerId/$action"

private fun offerJson(
    cents: Long,
    zone: MeetupZone,
) = """{"priceCents":$cents,"meetupZone":"${zone.name}"}"""

private suspend fun ApplicationTestBuilder.postOffer(
    conversationId: String,
    token: String,
    cents: Long,
    zone: MeetupZone,
): BuyRequest {
    val response = send(HttpCall.Post, offers(conversationId), token, offerJson(cents, zone))
    assertEquals(HttpStatusCode.Created, response.status)
    return Json.decodeFromString(response.bodyAsText())
}

private suspend fun errorOf(response: HttpResponse): String {
    assertTrue(response.status.value >= 400)
    return Json.decodeFromString<ApiError>(response.bodyAsText()).error
}

private suspend fun receiveOffer(socket: WebSocketSession): BuyRequest =
    withTimeout(5_000) {
        val frame = socket.incoming.receive() as Frame.Text
        Json.decodeFromString(frame.readText())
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

private fun ApplicationTestBuilder.apiFor(token: String): JacpotApi =
    JacpotApi(
        createClient {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            install(WebSockets)
            defaultRequest {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        },
        token = { token },
    )

private suspend fun receiveMessage(socket: WebSocketSession): Message =
    withTimeout(5_000) {
        val frame = socket.incoming.receive() as Frame.Text
        Json.decodeFromString(frame.readText())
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
