package com.example.multiplatformapplication.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

sealed interface ChatEvent {
    data class Text(
        val message: Message,
    ) : ChatEvent

    data class Offer(
        val buyRequest: BuyRequest,
    ) : ChatEvent
}

private val chatFrameJson = Json { ignoreUnknownKeys = true }

/** Message frames stay a plain [Message]. An offer frame is a plain [BuyRequest], told apart by meetupZone. */
fun decodeChatFrame(text: String): ChatEvent {
    val element = chatFrameJson.parseToJsonElement(text)
    val obj = element as? JsonObject ?: error("Chat frame was not an object")
    return if ("meetupZone" in obj) {
        ChatEvent.Offer(chatFrameJson.decodeFromJsonElement(element))
    } else {
        ChatEvent.Text(chatFrameJson.decodeFromJsonElement(element))
    }
}
