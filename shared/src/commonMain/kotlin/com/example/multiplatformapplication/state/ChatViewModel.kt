package com.example.multiplatformapplication.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.multiplatformapplication.api.ApiException
import com.example.multiplatformapplication.api.ConversationApi
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.NewConversation
import com.example.multiplatformapplication.model.NewMessage
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.model.validateMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ChatViewModel(
    private val api: ConversationApi,
    scope: CoroutineScope? = null,
) : ViewModel() {
    private val workScope = scope ?: viewModelScope
    var conversations: List<Conversation> by mutableStateOf(emptyList())
        private set

    var users: List<User> by mutableStateOf(emptyList())
        private set

    var messages: Map<String, List<Message>> by mutableStateOf(emptyMap())
        private set

    var error: String? by mutableStateOf(null)
        private set

    var opening: Boolean by mutableStateOf(false)
        private set

    private var liveJob: Job? = null
    private var openConversationId: String? = null

    fun refresh() =
        call {
            conversations = api.conversations()
            users = api.users()
        }

    /**
     * Creates the conversation for this listing or request, or reuses the one the
     * server already has for that item and the two students. [onOpened] runs only
     * after the conversation is in [conversations].
     */
    fun start(
        request: NewConversation,
        onOpened: (Conversation) -> Unit,
    ) {
        if (opening) return
        opening = true
        workScope.launch {
            error = null
            try {
                val opened = api.openConversation(request)
                conversations =
                    if (conversations.any { it.id == opened.id }) {
                        conversations.map { if (it.id == opened.id) opened else it }
                    } else {
                        conversations + opened
                    }
                if (users.isEmpty()) users = api.users()
                onOpened(opened)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                error = e.message
            } catch (_: Throwable) {
                error = "Could not reach JACpot. Try again."
            } finally {
                opening = false
            }
        }
    }

    fun open(conversationId: String) {
        liveJob?.cancel()
        openConversationId = conversationId
        liveJob =
            workScope.launch {
                error = null
                try {
                    showHistory(conversationId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiException) {
                    error = e.message
                    return@launch
                } catch (_: Throwable) {
                    error = "Could not reach JACpot. Try again."
                    return@launch
                }
                while (isActive) {
                    try {
                        api.liveMessages(conversationId).collect { incoming ->
                            val merged = mergeMessage(messages[conversationId].orEmpty(), incoming)
                            messages = messages + (conversationId to merged)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        // The browser socket can drop after a frame. History is still on screen.
                    }
                    if (!isActive) break
                    delay(1_000)
                    try {
                        showHistory(conversationId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        // Keep the messages already shown and try the socket again.
                    }
                }
            }
    }

    private suspend fun showHistory(conversationId: String) {
        val history = api.messages(conversationId).sortedBy { it.createdAt }
        messages = messages + (conversationId to history)
    }

    /** Ignores a dispose from the thread we have already left. */
    fun close(conversationId: String) {
        if (openConversationId != conversationId) return
        liveJob?.cancel()
        liveJob = null
        openConversationId = null
    }

    fun send(
        conversationId: String,
        body: String,
    ) = call {
        val candidate =
            Message(
                id = "draft",
                conversationId = conversationId,
                senderId = "",
                body = body,
                createdAt = 0L,
            )
        if (validateMessage(candidate) != null) return@call
        val saved = api.sendMessage(conversationId, NewMessage(body))
        messages = messages + (conversationId to mergeMessage(messages[conversationId].orEmpty(), saved))
    }

    private fun call(block: suspend () -> Unit) {
        workScope.launch {
            error = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                error = e.message
            } catch (_: Throwable) {
                error = "Could not reach JACpot. Try again."
            }
        }
    }
}

/** The POST response and the socket echo are the same stored row. */
fun mergeMessage(
    messages: List<Message>,
    incoming: Message,
): List<Message> {
    if (messages.any { it.id == incoming.id }) return messages
    return (messages + incoming).sortedBy { it.createdAt }
}
