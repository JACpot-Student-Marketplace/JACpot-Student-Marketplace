package com.example.multiplatformapplication

import com.example.multiplatformapplication.api.ApiException
import com.example.multiplatformapplication.api.ConversationApi
import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.ChatEvent
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.MAX_OFFER_CENTS
import com.example.multiplatformapplication.model.MeetupZone
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.NewBuyRequest
import com.example.multiplatformapplication.model.NewConversation
import com.example.multiplatformapplication.model.NewMessage
import com.example.multiplatformapplication.model.OfferStatus
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.state.ChatViewModel
import com.example.multiplatformapplication.state.MemoryChatReadStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    @Test
    fun openSortsHistoryAndADroppedSocketReloadsWithoutAnError() =
        runTest {
            val api = FakeConversationApi()
            val first = message("1", "first", 1)
            val second = message("2", "second", 2)
            api.history = listOf(second, first)
            var sockets = 0
            api.live =
                flow {
                    sockets += 1
                    if (sockets == 1) throw RuntimeException("dropped")
                    awaitCancellation()
                }
            val viewModel = ChatViewModel(api, this)
            viewModel.open("c")
            advanceUntilIdle()
            assertEquals(listOf(first, second), viewModel.messages["c"])
            assertNull(viewModel.error)

            api.history = listOf(first, second)
            advanceTimeBy(1_000)
            advanceUntilIdle()
            assertTrue(api.historyLoads >= 2)
            assertNull(viewModel.error)
            viewModel.close("c")
        }

    @Test
    fun aLiveFrameIsAppendedAndTheEchoIsNotDuplicated() =
        runTest {
            val api = FakeConversationApi()
            val first = message("1", "first", 1)
            val second = message("2", "second", 2)
            api.history = listOf(first)
            val incoming = Channel<Message>()
            api.live =
                flow {
                    emit(incoming.receive())
                    emit(incoming.receive())
                    awaitCancellation()
                }
            val viewModel = ChatViewModel(api, this)
            viewModel.open("c")
            advanceUntilIdle()
            incoming.send(second)
            advanceUntilIdle()
            assertEquals(listOf(first, second), viewModel.messages["c"])
            incoming.send(second)
            advanceUntilIdle()
            assertEquals(listOf(first, second), viewModel.messages["c"])
            viewModel.close("c")
        }

    @Test
    fun sendAppendsTheStoredMessageAndIgnoresABlankOne() =
        runTest {
            val api = FakeConversationApi()
            api.live = flow { awaitCancellation() }
            val viewModel = ChatViewModel(api, this)
            viewModel.open("c")
            advanceUntilIdle()
            viewModel.send("c", "Hello")
            advanceUntilIdle()
            assertEquals("Hello", viewModel.messages["c"]?.single()?.body)
            assertNull(viewModel.error)
            viewModel.send("c", "  ")
            advanceUntilIdle()
            assertEquals(1, viewModel.messages["c"]?.size)
            val photo = "https://photos.test/chat/me/11111111-1111-1111-1111-111111111111.jpg"
            viewModel.send("c", "", photo)
            advanceUntilIdle()
            assertEquals(photo, viewModel.messages["c"]?.last()?.imageUrl)
            viewModel.send("c", "", "https://example.com/a.png")
            advanceUntilIdle()
            assertEquals(2, viewModel.messages["c"]?.size)
            assertTrue(api.sentBodies == listOf("Hello", ""))
            viewModel.close("c")
        }

    @Test
    fun aFailedHistoryLoadSetsAnErrorButStillSubscribesToRealtime() =
        runTest {
            val api = FakeConversationApi()
            api.historyError = ApiException("Conversation not found.")
            var subscribed = false
            api.live =
                flow {
                    subscribed = true
                    awaitCancellation()
                }
            val viewModel = ChatViewModel(api, this)
            viewModel.open("c")
            advanceUntilIdle()
            assertEquals("Conversation not found.", viewModel.error)
            assertTrue(subscribed)
            assertTrue(viewModel.messages["c"].isNullOrEmpty())
            viewModel.close("c")
        }

    @Test
    fun startStoresTheConversationAndReportsIt() =
        runTest {
            val api = FakeConversationApi()
            api.opened = conversation("c1", listingId = "listing-1")
            api.directory = listOf(User("seller", "Ada", "Lovelace", "ada@johnabbottcollege.net", createdAt = 1L))
            val viewModel = ChatViewModel(api, this)
            val opened = mutableListOf<String>()
            viewModel.start(NewConversation(listingId = "listing-1")) { opened += it.id }
            advanceUntilIdle()
            assertEquals(listOf("c1"), opened)
            assertEquals(listOf("c1"), viewModel.conversations.map { it.id })
            assertEquals("Ada", viewModel.users.single().firstName)
            assertFalse(viewModel.opening)
            assertNull(viewModel.error)
        }

    @Test
    fun startReusesTheSameConversation() =
        runTest {
            val api = FakeConversationApi()
            api.opened = conversation("c1", requestId = "request-1")
            api.directory = listOf(User("seller", "Ada", "Lovelace", "ada@johnabbottcollege.net", createdAt = 1L))
            val viewModel = ChatViewModel(api, this)
            val opened = mutableListOf<String>()
            viewModel.start(NewConversation(requestId = "request-1")) { opened += it.id }
            advanceUntilIdle()
            viewModel.start(NewConversation(requestId = "request-1")) { opened += it.id }
            advanceUntilIdle()
            assertEquals(listOf("c1", "c1"), opened)
            assertEquals(listOf("c1"), viewModel.conversations.map { it.id })
            assertEquals(2, api.openCalls)
            assertEquals(1, api.userLoads)
        }

    @Test
    fun aFailedStartSetsAnErrorAndDoesNotOpen() =
        runTest {
            val api = FakeConversationApi()
            api.openError = ApiException("A conversation cannot be created from a sold or deleted listing.")
            val viewModel = ChatViewModel(api, this)
            var opened = false
            viewModel.start(NewConversation(listingId = "listing-1")) { opened = true }
            advanceUntilIdle()
            assertFalse(opened)
            assertTrue(viewModel.conversations.isEmpty())
            assertEquals("A conversation cannot be created from a sold or deleted listing.", viewModel.error)
            assertFalse(viewModel.opening)
        }

    @Test
    fun openStoresOffersOldestFirst() =
        runTest {
            val api = FakeConversationApi()
            val later = buyRequest("b", createdAt = 20)
            val earlier = buyRequest("a", createdAt = 10)
            api.offers = listOf(later, earlier)
            api.live = flow { awaitCancellation() }
            val viewModel = ChatViewModel(api, this)
            viewModel.open("c")
            advanceUntilIdle()
            assertEquals(listOf(earlier, later), viewModel.buyRequests["c"])
            assertNull(viewModel.error)
            viewModel.close("c")
        }

    @Test
    fun aFailedOfferLoadKeepsTheMessagesAndDoesNotSetAnError() =
        runTest {
            val api = FakeConversationApi()
            val hello = message("1", "Hello", 1)
            api.history = listOf(hello)
            api.offerError = RuntimeException("buy requests missing")
            api.live = flow { awaitCancellation() }
            val viewModel = ChatViewModel(api, this)
            viewModel.open("c")
            advanceUntilIdle()
            assertEquals(listOf(hello), viewModel.messages["c"])
            assertEquals(emptyList(), viewModel.buyRequests["c"])
            assertNull(viewModel.error)
            viewModel.close("c")
        }

    @Test
    fun sendBuyRequestStoresTheSavedOfferAndSkipsAnIllegalPrice() =
        runTest {
            val api = FakeConversationApi()
            api.live = flow { awaitCancellation() }
            val viewModel = ChatViewModel(api, this)
            viewModel.open("c")
            advanceUntilIdle()
            viewModel.sendBuyRequest("c", -1L, MeetupZone.LIBRARY_ENTRANCE)
            viewModel.sendBuyRequest("c", MAX_OFFER_CENTS + 1, MeetupZone.LIBRARY_ENTRANCE)
            advanceUntilIdle()
            assertTrue(api.sentOffers.isEmpty())
            assertNull(viewModel.error)

            viewModel.sendBuyRequest("c", 1_500L, MeetupZone.CASGRAIN_LOUNGE)
            advanceUntilIdle()
            val saved = viewModel.buyRequests["c"]?.single()
            assertEquals(1_500L, saved?.priceCents)
            assertEquals(MeetupZone.CASGRAIN_LOUNGE, saved?.meetupZone)
            assertEquals(1, api.sentOffers.size)
            assertNull(viewModel.error)
            viewModel.close("c")
        }

    @Test
    fun aFailedSendSetsAnErrorAndDoesNotAddACard() =
        runTest {
            val api = FakeConversationApi()
            api.sendOfferError = ApiException("Only the buyer can send a Buy Request.")
            val viewModel = ChatViewModel(api, this)
            viewModel.sendBuyRequest("c", 100L, MeetupZone.LIBRARY_ENTRANCE)
            advanceUntilIdle()
            assertEquals("Only the buyer can send a Buy Request.", viewModel.error)
            assertTrue(viewModel.buyRequests["c"].isNullOrEmpty())
            assertEquals(1, api.sentOffers.size)
        }

    @Test
    fun acceptAndRejectReplaceAPendingOfferAndIgnoreOneThatCannotChange() =
        runTest {
            val api = FakeConversationApi()
            val pending = buyRequest("offer", createdAt = 10)
            api.offers = listOf(pending)
            api.live = flow { awaitCancellation() }
            val viewModel = ChatViewModel(api, this)
            viewModel.open("c")
            advanceUntilIdle()

            viewModel.acceptBuyRequest("c", "missing")
            advanceUntilIdle()
            assertEquals(0, api.acceptCalls)

            viewModel.acceptBuyRequest("c", "offer")
            advanceUntilIdle()
            assertEquals(OfferStatus.ACCEPTED, viewModel.buyRequests["c"]?.single()?.status)
            assertEquals(1, api.acceptCalls)

            viewModel.acceptBuyRequest("c", "offer")
            advanceUntilIdle()
            assertEquals(1, api.acceptCalls)

            viewModel.rejectBuyRequest("c", "offer")
            advanceUntilIdle()
            assertEquals(0, api.rejectCalls)
            assertEquals(OfferStatus.ACCEPTED, viewModel.buyRequests["c"]?.single()?.status)
            viewModel.close("c")
        }

    @Test
    fun rejectReplacesThePendingCard() =
        runTest {
            val api = FakeConversationApi()
            api.offers = listOf(buyRequest("offer", createdAt = 10))
            api.live = flow { awaitCancellation() }
            val viewModel = ChatViewModel(api, this)
            viewModel.open("c")
            advanceUntilIdle()
            viewModel.rejectBuyRequest("c", "offer")
            advanceUntilIdle()
            assertEquals(OfferStatus.DECLINED, viewModel.buyRequests["c"]?.single()?.status)
            assertEquals(1, api.rejectCalls)
            viewModel.close("c")
        }

    @Test
    fun aLiveOfferIsMergedOnce() =
        runTest {
            val api = FakeConversationApi()
            val offer = buyRequest("offer", createdAt = 5)
            val incoming = Channel<ChatEvent>()
            api.events =
                flow {
                    emit(incoming.receive())
                    emit(incoming.receive())
                    awaitCancellation()
                }
            val viewModel = ChatViewModel(api, this)
            viewModel.open("c")
            advanceUntilIdle()
            incoming.send(ChatEvent.Offer(offer))
            advanceUntilIdle()
            assertEquals(listOf(offer), viewModel.buyRequests["c"])
            incoming.send(ChatEvent.Offer(offer.copy(status = OfferStatus.ACCEPTED, decidedAt = 9)))
            advanceUntilIdle()
            assertEquals(OfferStatus.ACCEPTED, viewModel.buyRequests["c"]?.single()?.status)
            assertEquals(1, viewModel.buyRequests["c"]?.size)
            viewModel.close("c")
        }

    @Test
    fun markReadMovesForwardAndSendingDoesTheSameForTheSignedInViewer() =
        runTest {
            val store = MemoryChatReadStore()
            store.save("ada", mapOf("seen" to 4L))
            store.save("bob", mapOf("other" to 7L))
            val api = FakeConversationApi()
            api.live = flow { awaitCancellation() }
            val viewModel = ChatViewModel(api, this, store)

            viewModel.markRead("", "seen", 20L)
            assertTrue(viewModel.readThrough.isEmpty())

            viewModel.ensureReads("ada")
            assertEquals(4L, viewModel.readThrough["seen"])
            viewModel.markRead("ada", "seen", 2L)
            assertEquals(4L, viewModel.readThrough["seen"])
            viewModel.markRead("ada", "seen", 9L)
            assertEquals(9L, viewModel.readThrough["seen"])
            viewModel.ensureReads("ada")
            assertEquals(9L, viewModel.readThrough["seen"])
            assertEquals(7L, store.load("bob")["other"])

            viewModel.open("c")
            advanceUntilIdle()
            viewModel.send("c", "Hello")
            advanceUntilIdle()
            assertEquals(1L, viewModel.readThrough["c"])
            assertEquals(1L, store.load("ada")["c"])
            assertEquals(9L, store.load("ada")["seen"])
            viewModel.close("c")
        }

    @Test
    fun anExistingReadCursorWaitsForTheSocketSender() =
        runTest {
            val store = MemoryChatReadStore()
            store.save("ada", mapOf("c" to 40L))
            val api = FakeConversationApi()
            api.events = flow { awaitCancellation() }
            api.outgoingSubscriptionDelayMs = 1_000L
            val viewModel = ChatViewModel(api, this, store)
            viewModel.ensureReads("ada")
            viewModel.open("c")
            runCurrent()
            assertTrue(api.capturedOutgoing.isEmpty())
            advanceTimeBy(1_000)
            runCurrent()
            assertTrue(api.capturedOutgoing.any { it.contains("\"at\":40") })
            viewModel.close("c")
            advanceUntilIdle()
        }

    @Test
    fun liveActivityIsMarkedReadWhileTheThreadStaysOpen() =
        runTest {
            val api = FakeConversationApi()
            val incoming = Channel<ChatEvent>(Channel.UNLIMITED)
            api.events =
                flow {
                    while (true) emit(incoming.receive())
                }
            val viewModel = ChatViewModel(api, this)
            viewModel.ensureReads("ada")
            viewModel.open("c")
            advanceUntilIdle()

            incoming.send(ChatEvent.Text(message("live", "Hello", 10L)))
            runCurrent()
            assertEquals(10L, viewModel.readThrough["c"])
            assertTrue(api.capturedOutgoing.any { it.contains("\"at\":10") })

            incoming.send(ChatEvent.Offer(buyRequest("offer", createdAt = 20L)))
            runCurrent()
            assertEquals(20L, viewModel.readThrough["c"])
            assertTrue(api.capturedOutgoing.any { it.contains("\"at\":20") })
            viewModel.close("c")
            advanceUntilIdle()
        }

    @Test
    fun inboundPeerReadUpdatesImmediatelyAndIgnoresSelfAndOlderCursors() =
        runTest {
            val api = FakeConversationApi()
            val incoming = Channel<ChatEvent>(Channel.UNLIMITED)
            api.events =
                flow {
                    while (true) emit(incoming.receive())
                }
            val viewModel = ChatViewModel(api, this)
            viewModel.ensureReads("ada")
            viewModel.open("c")
            advanceUntilIdle()

            incoming.send(ChatEvent.Read(userId = "bob", at = 50L))
            runCurrent()
            assertEquals(50L, viewModel.peerReadAt)
            incoming.send(ChatEvent.Read(userId = "bob", at = 40L))
            incoming.send(ChatEvent.Read(userId = "ada", at = 70L))
            runCurrent()
            assertEquals(50L, viewModel.peerReadAt)
            viewModel.close("c")
            advanceUntilIdle()
        }

    @Test
    fun watchInboxReplacesTheListAndAFailedPollLeavesItAlone() =
        runTest {
            val api = FakeConversationApi()
            api.sendOfferError = ApiException("Only the buyer can send a Buy Request.")
            val viewModel = ChatViewModel(api, this)
            viewModel.sendBuyRequest("c", 100L, MeetupZone.LIBRARY_ENTRANCE)
            advanceUntilIdle()
            assertEquals("Only the buyer can send a Buy Request.", viewModel.error)

            val first = conversation("c").copy(lastMessageBody = "Hello", lastMessageAt = 10L)
            api.inbox = listOf(first)
            viewModel.watchInbox()
            runCurrent()
            assertEquals(listOf(first), viewModel.conversations)
            assertEquals("Only the buyer can send a Buy Request.", viewModel.error)

            api.inboxError = RuntimeException("down")
            advanceTimeBy(2_000)
            assertEquals(listOf(first), viewModel.conversations)
            assertEquals("Only the buyer can send a Buy Request.", viewModel.error)
            viewModel.stopInboxWatch()
            advanceUntilIdle()
        }
}

private fun message(
    id: String,
    body: String,
    createdAt: Long,
) = Message(id, "c", "student", body, createdAt)

private fun buyRequest(
    id: String,
    createdAt: Long,
) = BuyRequest(
    id = id,
    conversationId = "c",
    buyerId = "buyer",
    priceCents = 1_500L,
    meetupZone = MeetupZone.LIBRARY_ENTRANCE,
    createdAt = createdAt,
)

private fun conversation(
    id: String,
    listingId: String? = null,
    requestId: String? = null,
) = Conversation(
    id = id,
    listingId = listingId,
    requestId = requestId,
    buyerId = "buyer",
    sellerId = "seller",
    createdAt = 1L,
    lastMessageAt = 1L,
)

private class FakeConversationApi : ConversationApi {
    var history: List<Message> = emptyList()
    var historyError: Throwable? = null
    var historyLoads: Int = 0
    var live: Flow<Message> = flow { awaitCancellation() }
    val sentBodies = mutableListOf<String>()
    var opened: Conversation = conversation("c")
    var openError: Throwable? = null
    var openCalls: Int = 0
    var directory: List<User> = emptyList()
    var userLoads: Int = 0
    var offers: List<BuyRequest> = emptyList()
    var offerError: Throwable? = null
    var sendOfferError: Throwable? = null
    val sentOffers = mutableListOf<NewBuyRequest>()
    var acceptCalls: Int = 0
    var rejectCalls: Int = 0
    var events: Flow<ChatEvent>? = null
    val capturedOutgoing = mutableListOf<String>()
    var outgoingSubscriptionDelayMs: Long = 0L
    var inbox: List<Conversation> = emptyList()
    var inboxError: Throwable? = null

    override suspend fun users(): List<User> {
        userLoads += 1
        return directory
    }

    override suspend fun conversations(): List<Conversation> {
        inboxError?.let { throw it }
        return inbox
    }

    override suspend fun openConversation(request: NewConversation): Conversation {
        openCalls += 1
        openError?.let { throw it }
        return opened
    }

    override suspend fun messages(conversationId: String): List<Message> {
        historyLoads += 1
        historyError?.let { throw it }
        return history
    }

    override fun liveMessages(conversationId: String): Flow<Message> = live

    override fun liveEvents(
        conversationId: String,
        outgoing: Flow<String>,
    ): Flow<ChatEvent> =
        channelFlow {
            launch {
                if (outgoingSubscriptionDelayMs > 0L) delay(outgoingSubscriptionDelayMs)
                outgoing.collect { capturedOutgoing += it }
            }
            val source = events ?: live.map { ChatEvent.Text(it) }
            source.collect { send(it) }
        }

    override suspend fun buyRequests(conversationId: String): List<BuyRequest> {
        offerError?.let { throw it }
        return offers
    }

    override suspend fun sendBuyRequest(
        conversationId: String,
        request: NewBuyRequest,
    ): BuyRequest {
        sentOffers += request
        sendOfferError?.let { throw it }
        return BuyRequest(
            id = "saved-${sentOffers.size}",
            conversationId = conversationId,
            buyerId = "me",
            priceCents = request.priceCents,
            meetupZone = request.meetupZone,
            createdAt = sentOffers.size.toLong(),
        )
    }

    override suspend fun acceptBuyRequest(
        conversationId: String,
        offerId: String,
    ): BuyRequest {
        acceptCalls += 1
        return offers.single { it.id == offerId }.copy(status = OfferStatus.ACCEPTED, decidedAt = 50)
    }

    override suspend fun rejectBuyRequest(
        conversationId: String,
        offerId: String,
    ): BuyRequest {
        rejectCalls += 1
        return offers.single { it.id == offerId }.copy(status = OfferStatus.DECLINED, decidedAt = 50)
    }

    override suspend fun sendMessage(
        conversationId: String,
        message: NewMessage,
    ): Message {
        sentBodies += message.body
        return Message(
            "saved-${sentBodies.size}",
            conversationId,
            "me",
            message.body,
            sentBodies.size.toLong(),
            imageUrl = message.imageUrl,
        )
    }
}
