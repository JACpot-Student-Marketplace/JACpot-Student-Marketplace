package com.example.multiplatformapplication.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.multiplatformapplication.api.ApiException
import com.example.multiplatformapplication.api.ConversationApi
import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.ChatEvent
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.MeetupZone
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.NewBuyRequest
import com.example.multiplatformapplication.model.NewConversation
import com.example.multiplatformapplication.model.NewMessage
import com.example.multiplatformapplication.model.OfferStatus
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.model.readRequestFrame
import com.example.multiplatformapplication.model.typingFrame
import com.example.multiplatformapplication.model.validateBuyRequest
import com.example.multiplatformapplication.model.validateMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ChatViewModel(
    private val api: ConversationApi,
    scope: CoroutineScope? = null,
    private val readStore: ChatReadStore = MemoryChatReadStore(),
) : ViewModel() {
    private val workScope = scope ?: viewModelScope
    var conversations: List<Conversation> by mutableStateOf(emptyList())
        private set

    var users: List<User> by mutableStateOf(emptyList())
        private set

    var messages: Map<String, List<Message>> by mutableStateOf(emptyMap())
        private set

    var buyRequests: Map<String, List<BuyRequest>> by mutableStateOf(emptyMap())
        private set

    var error: String? by mutableStateOf(null)
        private set

    var opening: Boolean by mutableStateOf(false)
        private set

    /** Latest activity time this viewer has already seen, per conversation. */
    var readThrough: Map<String, Long> by mutableStateOf(emptyMap())
        private set

    var peerTyping: Boolean by mutableStateOf(false)
        private set

    /** How far the other student has read in the open thread. */
    var peerReadAt: Long? by mutableStateOf(null)
        private set

    private var liveJob: Job? = null
    private var inboxJob: Job? = null
    private var typingHeartbeat: Job? = null
    private var typingSilence: Job? = null
    private var openConversationId: String? = null
    private var liveOut: MutableSharedFlow<String>? = null
    private var composing = false
    private var boundViewerId: String? = null
    private var loadedFor: String? = null

    /** Loads this viewer's cursors once. A later call for the same id keeps newer in-memory marks. */
    fun ensureReads(viewerId: String) {
        if (viewerId.isBlank()) return
        boundViewerId = viewerId
        if (loadedFor == viewerId) return
        loadedFor = viewerId
        readThrough = readStore.load(viewerId)
    }

    /** Moves the cursor forward and saves it. An older time, or a blank viewer, is ignored. */
    fun markRead(
        viewerId: String,
        conversationId: String,
        at: Long,
    ) {
        if (viewerId.isBlank() || conversationId.isBlank() || at <= 0L) return
        ensureReads(viewerId)
        val current = readThrough[conversationId]
        if (current != null && at <= current) return
        val next = readThrough + (conversationId to at)
        readThrough = next
        readStore.save(viewerId, next)
        notifyPeerRead(conversationId, at)
    }

    /** Keeps the other student's indicator alive while this viewer has a non-empty draft. */
    fun noteTyping(active: Boolean) {
        if (active == composing) return
        composing = active
        typingHeartbeat?.cancel()
        typingHeartbeat = null
        if (!active) {
            liveOut?.tryEmit(typingFrame(active = false))
            return
        }
        typingHeartbeat =
            workScope.launch {
                while (isActive && composing) {
                    liveOut?.emit(typingFrame(active = true))
                    delay(TYPING_GAP_MS)
                }
            }
    }

    fun refresh() =
        call {
            conversations = api.conversations()
            users = api.users()
        }

    /** Reloads the list while it is on screen. A failed poll keeps the rows and does not touch [error]. */
    fun watchInbox() {
        inboxJob?.cancel()
        inboxJob =
            workScope.launch {
                while (isActive) {
                    try {
                        conversations = api.conversations()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        // The list already on screen stays up.
                    }
                    delay(INBOX_POLL_MS)
                }
            }
    }

    fun stopInboxWatch() {
        inboxJob?.cancel()
        inboxJob = null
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
        typingSilence?.cancel()
        openConversationId = conversationId
        peerTyping = false
        peerReadAt = null
        typingHeartbeat?.cancel()
        typingHeartbeat = null
        composing = false
        val outgoing =
            MutableSharedFlow<String>(
                extraBufferCapacity = 64,
                onBufferOverflow = BufferOverflow.DROP_OLDEST,
            )
        liveOut = outgoing
        liveJob =
            workScope.launch {
                error = null
                launch {
                    try {
                        showHistory(conversationId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: ApiException) {
                        error = e.message
                    } catch (_: Throwable) {
                        error = "Could not reach JACpot. Try again."
                    }
                }
                while (isActive) {
                    readThrough[conversationId]?.let { outgoing.tryEmit(readRequestFrame(it)) }
                    try {
                        api.liveEvents(conversationId, outgoing).collect { incoming ->
                            when (incoming) {
                                is ChatEvent.Text -> {
                                    if (incoming.message.senderId != boundViewerId) {
                                        peerTyping = false
                                        typingSilence?.cancel()
                                    }
                                    val merged = mergeMessage(messages[conversationId].orEmpty(), incoming.message)
                                    messages = messages + (conversationId to merged)
                                }
                                is ChatEvent.Offer -> {
                                    val merged = mergeBuyRequest(buyRequests[conversationId].orEmpty(), incoming.buyRequest)
                                    buyRequests = buyRequests + (conversationId to merged)
                                }
                                is ChatEvent.Typing -> {
                                    if (incoming.active) showPeerTyping() else hidePeerTyping()
                                }
                                is ChatEvent.Read -> {
                                    if (incoming.userId.isNotEmpty() && incoming.userId != boundViewerId) {
                                        val seen = peerReadAt ?: Long.MIN_VALUE
                                        if (incoming.at > seen) peerReadAt = incoming.at
                                    }
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        // The browser socket can drop after a frame. History is still on screen.
                    }
                    if (!isActive) break
                    delay(1_000)
                    launch {
                        try {
                            showHistory(conversationId)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Throwable) {
                            // Keep the messages already shown while the socket reconnects.
                        }
                    }
                }
            }
    }

    private fun showPeerTyping() {
        peerTyping = true
        typingSilence?.cancel()
        typingSilence =
            workScope.launch {
                delay(TYPING_HOLD_MS)
                peerTyping = false
            }
    }

    private fun hidePeerTyping() {
        typingSilence?.cancel()
        typingSilence = null
        peerTyping = false
    }

    private fun notifyPeerRead(
        conversationId: String,
        at: Long,
    ) {
        if (conversationId != openConversationId) return
        liveOut?.tryEmit(readRequestFrame(at))
        workScope.launch {
            runCatching { api.markConversationRead(conversationId, at) }
        }
    }

    private suspend fun showHistory(conversationId: String) {
        if (users.isEmpty()) {
            try {
                users = api.users()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Receipts can still use a generated glyph from the other student's id.
            }
        }
        val history = api.messages(conversationId).sortedBy { it.createdAt }
        val mergedMessages =
            history.fold(messages[conversationId].orEmpty()) { current, incoming ->
                mergeMessage(current, incoming)
            }
        messages = messages + (conversationId to mergedMessages)
        try {
            val offers = api.buyRequests(conversationId).sortedBy { it.createdAt }
            val mergedOffers =
                offers.fold(buyRequests[conversationId].orEmpty()) { current, incoming ->
                    mergeBuyRequest(current, incoming)
                }
            buyRequests = buyRequests + (conversationId to mergedOffers)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // The deployed server may not have offers yet. Messages stay on screen.
            if (conversationId !in buyRequests) {
                buyRequests = buyRequests + (conversationId to emptyList())
            }
        }
    }

    /** Ignores a dispose from the thread we have already left. */
    fun close(conversationId: String) {
        if (openConversationId != conversationId) return
        liveJob?.cancel()
        liveJob = null
        typingHeartbeat?.cancel()
        typingHeartbeat = null
        typingSilence?.cancel()
        typingSilence = null
        liveOut = null
        openConversationId = null
        peerTyping = false
        composing = false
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
        noteOwnActivity(conversationId, saved.createdAt)
    }

    fun sendBuyRequest(
        conversationId: String,
        priceCents: Long,
        meetupZone: MeetupZone,
    ) = call {
        val candidate =
            BuyRequest(
                id = "draft",
                conversationId = conversationId,
                buyerId = "",
                priceCents = priceCents,
                meetupZone = meetupZone,
                createdAt = 0L,
            )
        if (validateBuyRequest(candidate) != null) return@call
        val saved = api.sendBuyRequest(conversationId, NewBuyRequest(priceCents, meetupZone))
        buyRequests = buyRequests + (conversationId to mergeBuyRequest(buyRequests[conversationId].orEmpty(), saved))
        noteOwnActivity(conversationId, saved.createdAt)
    }

    fun acceptBuyRequest(
        conversationId: String,
        offerId: String,
    ) = decide(conversationId, offerId) { api.acceptBuyRequest(conversationId, offerId) }

    fun rejectBuyRequest(
        conversationId: String,
        offerId: String,
    ) = decide(conversationId, offerId) { api.rejectBuyRequest(conversationId, offerId) }

    private fun decide(
        conversationId: String,
        offerId: String,
        request: suspend () -> BuyRequest,
    ) = call {
        val current = buyRequests[conversationId].orEmpty().find { it.id == offerId } ?: return@call
        if (current.status != OfferStatus.PENDING) return@call
        val saved = request()
        buyRequests = buyRequests + (conversationId to mergeBuyRequest(buyRequests[conversationId].orEmpty(), saved))
    }

    private fun noteOwnActivity(
        conversationId: String,
        at: Long,
    ) {
        val viewerId = boundViewerId ?: return
        markRead(viewerId, conversationId, at)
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

private const val INBOX_POLL_MS = 2_000L
private const val TYPING_GAP_MS = 2_000L
private const val TYPING_HOLD_MS = 3_000L

/** The POST response and the socket echo are the same stored row. */
fun mergeMessage(
    messages: List<Message>,
    incoming: Message,
): List<Message> {
    if (messages.any { it.id == incoming.id }) return messages
    return (messages + incoming).sortedBy { it.createdAt }
}

/** A decision replaces the pending card with the same id. */
fun mergeBuyRequest(
    offers: List<BuyRequest>,
    incoming: BuyRequest,
): List<BuyRequest> {
    val rest = offers.filter { it.id != incoming.id }
    return (rest + incoming).sortedBy { it.createdAt }
}
