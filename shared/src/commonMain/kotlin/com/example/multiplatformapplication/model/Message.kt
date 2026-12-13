package com.example.multiplatformapplication.model

import kotlinx.serialization.Serializable

@Serializable
data class Message(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val body: String,
    val createdAt: Long,
    val imageUrl: String? = null,
)

/** Body of send-message. The server sets the sender and the time. A photo is an uploaded [imageUrl], not a typed link. */
@Serializable
data class NewMessage(
    val body: String,
    val imageUrl: String? = null,
)
