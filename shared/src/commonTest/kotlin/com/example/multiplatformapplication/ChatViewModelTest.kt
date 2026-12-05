package com.example.multiplatformapplication

import com.example.multiplatformapplication.api.ApiException
import com.example.multiplatformapplication.api.ConversationApi
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.NewConversation
import com.example.multiplatformapplication.model.NewMessage
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.state.ChatViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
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
            assertTrue(api.sentBodies == listOf("Hello"))
            viewModel.close("c")
        }

    @Test
    fun aFailedHistoryLoadSetsAnErrorAndDoesNotSubscribe() =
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
            assertFalse(subscribed)
            assertTrue(viewModel.messages["c"].isNullOrEmpty())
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
}

private fun message(
    id: String,
    body: String,
    createdAt: Long,
) = Message(id, "c", "student", body, createdAt)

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

    override suspend fun users(): List<User> {
        userLoads += 1
        return directory
    }

    override suspend fun conversations(): List<Conversation> = emptyList()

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

    override suspend fun sendMessage(
        conversationId: String,
        message: NewMessage,
    ): Message {
        sentBodies += message.body
        return Message("saved-${sentBodies.size}", conversationId, "me", message.body, sentBodies.size.toLong())
    }
}
