package com.example.multiplatformapplication.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

sealed interface ChatEvent {
    data class Text(
        val message: Message,
    ) : ChatEvent

    data class Offer(
        val buyRequest: BuyRequest,
    ) : ChatEvent

    data class Typing(
        val active: Boolean,
    ) : ChatEvent

    data class Read(
        val userId: String,
        val at: Long,
    ) : ChatEvent
}

private val chatFrameJson = Json { ignoreUnknownKeys = true }

private fun jsonLong(value: JsonElement?): Long? {
    val primitive = value as? JsonPrimitive ?: return null
    return primitive.longOrNull
        ?: primitive.contentOrNull?.toLongOrNull()
        ?: primitive.doubleOrNull?.toLong()
}

/** Message frames stay a plain [Message]. An offer frame is a plain [BuyRequest], told apart by meetupZone. */
fun decodeChatFrame(text: String): ChatEvent {
    val element = chatFrameJson.parseToJsonElement(text)
    val obj = element as? JsonObject ?: error("Chat frame was not an object")
    return when ((obj["type"] as? JsonPrimitive)?.contentOrNull) {
        "typing" ->
            ChatEvent.Typing(
                active = (obj["active"] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() ?: true,
            )
        "read" ->
            ChatEvent.Read(
                userId = (obj["userId"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                at = jsonLong(obj["at"]) ?: error("Read frame needs at"),
            )
        else ->
            if ("meetupZone" in obj) {
                ChatEvent.Offer(chatFrameJson.decodeFromJsonElement(element))
            } else {
                ChatEvent.Text(chatFrameJson.decodeFromJsonElement(element))
            }
    }
}

fun typingFrame(active: Boolean = true): String =
    chatFrameJson.encodeToString(TypingWire(type = "typing", active = active))

fun readRequestFrame(at: Long): String = chatFrameJson.encodeToString(ReadRequestWire(type = "read", at = at))

fun readBroadcastFrame(
    userId: String,
    at: Long,
): String = chatFrameJson.encodeToString(ReadBroadcastWire(type = "read", userId = userId, at = at))

@Serializable
private data class TypingWire(
    val type: String,
    val active: Boolean,
)

@Serializable
private data class ReadRequestWire(
    val type: String,
    val at: Long,
)

@Serializable
private data class ReadBroadcastWire(
    val type: String,
    val userId: String,
    val at: Long,
)
