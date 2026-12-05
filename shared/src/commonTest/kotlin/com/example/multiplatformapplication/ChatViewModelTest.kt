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
}

private fun message(
    id: String,
    body: String,
    createdAt: Long,
) = Message(id, "c", "student", body, createdAt)

private class FakeConversationApi : ConversationApi {
    var history: List<Message> = emptyList()
    var historyError: Throwable? = null
    var historyLoads: Int = 0
    var live: Flow<Message> = flow { awaitCancellation() }
    val sentBodies = mutableListOf<String>()

    override suspend fun users(): List<User> = emptyList()

    override suspend fun conversations(): List<Conversation> = emptyList()

    override suspend fun openConversation(request: NewConversation): Conversation = error("Not used")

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
