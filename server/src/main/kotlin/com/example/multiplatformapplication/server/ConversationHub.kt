package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.readBroadcastFrame
import com.example.multiplatformapplication.model.typingFrame
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.send
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/** Sockets currently open on one conversation. Only participants are added. */
class ConversationHub {
    private val mutex = Mutex()
    private val sessions = mutableMapOf<String, MutableSet<WebSocketSession>>()

    suspend fun join(
        conversationId: String,
        session: WebSocketSession,
    ) {
        mutex.withLock {
            sessions.getOrPut(conversationId) { mutableSetOf() }.add(session)
        }
    }

    suspend fun leave(
        conversationId: String,
        session: WebSocketSession,
    ) {
        mutex.withLock {
            val room = sessions[conversationId] ?: return
            room.remove(session)
            if (room.isEmpty()) sessions.remove(conversationId)
        }
    }

    suspend fun publish(message: Message) {
        send(message.conversationId, Json.encodeToString(Message.serializer(), message))
    }

    suspend fun publish(buyRequest: BuyRequest) {
        send(buyRequest.conversationId, Json.encodeToString(BuyRequest.serializer(), buyRequest))
    }

    suspend fun publishTypingExcept(
        conversationId: String,
        sender: WebSocketSession,
        active: Boolean,
    ) {
        send(conversationId, typingFrame(active), except = sender)
    }

    suspend fun publishRead(
        conversationId: String,
        userId: String,
        at: Long,
    ) {
        send(conversationId, readBroadcastFrame(userId, at))
    }

    private suspend fun send(
        conversationId: String,
        text: String,
        except: WebSocketSession? = null,
    ) {
        val targets =
            mutex.withLock {
                sessions[conversationId]?.filter { it !== except }.orEmpty()
            }
        if (targets.isEmpty()) return
        val failed = mutableListOf<WebSocketSession>()
        for (session in targets) {
            try {
                session.send(Frame.Text(text))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed += session
            }
        }
        if (failed.isEmpty()) return
        mutex.withLock {
            val room = sessions[conversationId] ?: return
            room.removeAll(failed.toSet())
            if (room.isEmpty()) sessions.remove(conversationId)
        }
    }
}
