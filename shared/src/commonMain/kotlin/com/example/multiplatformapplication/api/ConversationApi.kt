package com.example.multiplatformapplication.api

import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.NewConversation
import com.example.multiplatformapplication.model.NewMessage
import com.example.multiplatformapplication.model.User
import kotlinx.coroutines.flow.Flow

/** The conversation calls the chat screen makes. */
interface ConversationApi {
    suspend fun users(): List<User>

    suspend fun conversations(): List<Conversation>

    suspend fun openConversation(request: NewConversation): Conversation

    suspend fun messages(conversationId: String): List<Message>

    fun liveMessages(conversationId: String): Flow<Message>

    suspend fun sendMessage(
        conversationId: String,
        message: NewMessage,
    ): Message
}
