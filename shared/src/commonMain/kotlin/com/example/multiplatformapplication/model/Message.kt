package com.example.multiplatformapplication.model

import kotlinx.serialization.Serializable

@Serializable
data class Message(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val body: String,
    val createdAt: Long,
)

/** Body of send-message. The server sets the sender and the time. */
@Serializable
data class NewMessage(
    val body: String,
)
