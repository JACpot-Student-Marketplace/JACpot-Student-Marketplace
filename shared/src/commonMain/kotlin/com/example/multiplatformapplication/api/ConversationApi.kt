package com.example.multiplatformapplication.api

import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.ChatEvent
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.NewBuyRequest
import com.example.multiplatformapplication.model.NewConversation
import com.example.multiplatformapplication.model.NewMessage
import com.example.multiplatformapplication.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map

/** The conversation calls the chat screen makes. */
interface ConversationApi {
    suspend fun users(): List<User>

    suspend fun conversations(): List<Conversation>

    suspend fun openConversation(request: NewConversation): Conversation

    suspend fun messages(conversationId: String): List<Message>

    fun liveMessages(conversationId: String): Flow<Message>

    /**
     * Text, offer, typing, and read frames on the same socket.
     * [outgoing] is sent on that socket while it is open. Defaults to text frames from [liveMessages].
     */
    fun liveEvents(
        conversationId: String,
        outgoing: Flow<String> = emptyFlow(),
    ): Flow<ChatEvent> = liveMessages(conversationId).map { ChatEvent.Text(it) }

    /** Tells the server this student has read through [at]. Missing on older servers is ignored. */
    suspend fun markConversationRead(
        conversationId: String,
        at: Long,
    ) {
    }

    suspend fun sendMessage(
        conversationId: String,
        message: NewMessage,
    ): Message

    suspend fun buyRequests(conversationId: String): List<BuyRequest> = emptyList()

    suspend fun sendBuyRequest(
        conversationId: String,
        request: NewBuyRequest,
    ): BuyRequest = error("sendBuyRequest is not implemented")

    suspend fun acceptBuyRequest(
        conversationId: String,
        offerId: String,
    ): BuyRequest = error("acceptBuyRequest is not implemented")

    suspend fun rejectBuyRequest(
        conversationId: String,
        offerId: String,
    ): BuyRequest = error("rejectBuyRequest is not implemented")
}
