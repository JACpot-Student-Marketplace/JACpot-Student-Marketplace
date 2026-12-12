package com.example.multiplatformapplication.state

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Read cursors for one signed-in student, kept on this device. */
interface ChatReadStore {
    fun load(viewerId: String): Map<String, Long>

    fun save(
        viewerId: String,
        readThrough: Map<String, Long>,
    )
}

/** Used by tests, and by Android before the activity installs a disk store. */
class MemoryChatReadStore : ChatReadStore {
    private val byViewer = mutableMapOf<String, Map<String, Long>>()

    override fun load(viewerId: String): Map<String, Long> = byViewer[viewerId].orEmpty()

    override fun save(
        viewerId: String,
        readThrough: Map<String, Long>,
    ) {
        byViewer[viewerId] = readThrough
    }
}

internal class StringChatReadStore(
    private val read: () -> String?,
    private val write: (String) -> Unit,
) : ChatReadStore {
    override fun load(viewerId: String): Map<String, Long> = decodeChatReads(read())[viewerId].orEmpty()

    override fun save(
        viewerId: String,
        readThrough: Map<String, Long>,
    ) {
        val next = decodeChatReads(read()).toMutableMap()
        next[viewerId] = readThrough
        write(encodeChatReads(next))
    }
}

@Serializable
private data class ChatReadFile(
    val byViewer: Map<String, Map<String, Long>> = emptyMap(),
)

private val chatReadJson = Json { ignoreUnknownKeys = true }

private fun encodeChatReads(byViewer: Map<String, Map<String, Long>>): String = chatReadJson.encodeToString(ChatReadFile(byViewer))

private fun decodeChatReads(raw: String?): Map<String, Map<String, Long>> {
    if (raw.isNullOrBlank()) return emptyMap()
    return try {
        chatReadJson.decodeFromString<ChatReadFile>(raw).byViewer
    } catch (_: Throwable) {
        emptyMap()
    }
}

expect fun createChatReadStore(): ChatReadStore
